package cz.lootcompass;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Passive observations never call run, inventory or recording code. Client thread only. */
final class DungeonScout implements ClientboundBossEventPacket.Handler {
    private static final BlockPos GATE=new BlockPos(286,15,254);
    private static final BlockPos SEARCH=new BlockPos(268,38,287);
    private final BlockPos[] levers={new BlockPos(278,28,262),null,new BlockPos(279,30,200),new BlockPos(202,24,271)};
    private final List<BlockPos> lights=GateCraftRoutes.bridges().stream().map(s->new BlockPos(s.x,s.y,s.z)).toList();
    private final FieldNotes bridges=new FieldNotes(),wither=new FieldNotes();
    private final WitherEncounter encounter=new WitherEncounter(wither);
    private final Map<UUID,String> bars=new HashMap<>();
    private int ticks;
    private long nextSearch;

    static boolean inferno(String address,String dimension) {
        return "minecraft:world_inferno_2".equals(dimension) && GateCraftRoutes.isServer(address);
    }
    static boolean inDungeon(BlockPos p) {
        return p.getX()>=100 && p.getX()<=345 && p.getZ()>=140 && p.getZ()<=370 && p.getY()>=-20 && p.getY()<=95;
    }
    void reset() {
        bridges.clear();
        wither.clear();
        encounter.clear();
        bars.clear();
        ticks=0;
        nextSearch=0;
        levers[1]=null;
    }
    private FieldNotes route(String id) {return FieldNotes.BRIDGES.equals(id)?bridges:wither;}
    String value(String id,String key) {return route(id).value(key,System.currentTimeMillis());}
    FieldNotes.View view(String id,Community community) {
        return route(id).view(System.currentTimeMillis(),community==null?null:community.readings(id),
                community==null?0:community.trackerNow());
    }
    private static BlockState loaded(ClientLevel level,BlockPos pos) {
        return pos!=null && level.hasChunkAt(pos)?level.getBlockState(pos):null;
    }
    private static BlockPos findLever(ClientLevel level) {
        // Only a player waypoint is known here. Require a fully loaded search
        // area and a unique lever instead of treating a guessed block as off.
        BlockPos found=null;
        for (BlockPos p:BlockPos.betweenClosed(SEARCH.offset(-5,-5,-5),SEARCH.offset(5,5,5))) {
            var state=loaded(level,p);
            if (state==null) return null;
            if (state.is(Blocks.LEVER)) {
                if (found!=null) return null;
                found=p.immutable();
            }
        }
        return found;
    }
    void tick(Minecraft mc,Community community,boolean share) {
        if (ticks++%10!=0) return;
        long now=System.currentTimeMillis();
        var level=mc.level;
        var blocks=new HashMap<String,String>();
        for (int i=0;i<lights.size();i++) {
            var state=loaded(level,lights.get(i));
            if (state==null) continue;
            if (state.is(Blocks.GLOWSTONE)) blocks.put("g"+(i+1),"glowstone");
            else if (state.is(Blocks.BEDROCK)) blocks.put("g"+(i+1),"bedrock");
        }
        bridges.sample(blocks,now);
        blocks.clear();
        var gate=loaded(level,GATE);
        if (gate!=null) {
            if (gate.is(Blocks.BARRIER) || gate.is(Blocks.IRON_BARS)) blocks.put("gate","closed");
            else if (gate.isAir()) blocks.put("gate","open");
        }
        if (now>=nextSearch && loaded(level,SEARCH)!=null) {
            levers[1]=findLever(level);
            nextSearch=now+5000;
        }
        for (int i=0;i<levers.length;i++) {
            var lever=loaded(level,levers[i]);
            if (lever!=null && lever.is(Blocks.LEVER))
                blocks.put("lever"+(i+1),lever.getValue(LeverBlock.POWERED)?"on":"off");
        }
        wither.sample(blocks,now);
        if (inDungeon(mc.player.blockPosition())) {
            for (String key:bars.values()) encounter.alive(key,now);
            for (Mob mob:level.getEntitiesOfClass(Mob.class,mc.player.getBoundingBox().inflate(48))) {
                Component label=mob.getCustomName();
                if (label!=null && mob.isAlive() && !mob.isDeadOrDying() && inDungeon(mob.blockPosition()))
                    encounter.alive(WitherEncounter.named(label.getString()),now);
            }
        } else bars.clear();
        if (share && community.supportsObservations()) {
            bridges.flush(community,FieldNotes.BRIDGES,now);
            wither.flush(community,FieldNotes.WITHER,now);
        }
    }
    void system(String line) {
        encounter.system(line,System.currentTimeMillis());
        bars.values().removeIf(k->"dead".equals(value(FieldNotes.WITHER,k)));
    }
    @Override public void add(UUID id,Component name,float progress,BossEvent.BossBarColor color,
                              BossEvent.BossBarOverlay overlay,boolean darken,boolean music,boolean fog) {
        if (progress>0) updateName(id,name);
        else remove(id);
    }
    @Override public void updateName(UUID id,Component name) {
        String key=WitherEncounter.named(name.getString());
        if (key==null) bars.remove(id);
        else {
            bars.put(id,key);
            encounter.alive(key,System.currentTimeMillis());
        }
    }
    @Override public void remove(UUID id) {bars.remove(id);}
    @Override public void updateProgress(UUID id,float progress) {
        if (progress<=0) remove(id);
    }
}

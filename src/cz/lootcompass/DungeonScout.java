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
import net.minecraft.world.level.material.Fluids;

/** Passive observations never call run, inventory or recording code. Client thread only. */
final class DungeonScout implements ClientboundBossEventPacket.Handler {
    static final int SCAN_TICKS=40;
    final TrackerLog log=new TrackerLog();
    private static final BlockPos GATE=new BlockPos(286,15,254);
    private static final BlockPos ARENA_GATE=new BlockPos(215,28,283);
    private static final BlockPos LOOT_GATE=new BlockPos(209,28,311);
    static final BlockPos LAVA_POOL=new BlockPos(60,8,173);
    private static final BlockPos SEARCH=new BlockPos(268,38,287);
    private final BlockPos[] levers={new BlockPos(278,28,262),null,new BlockPos(279,30,200),new BlockPos(202,24,271)};
    private final List<BlockPos> lights=GateCraftRoutes.bridges().stream().map(s->new BlockPos(s.x,s.y,s.z)).toList();
    private final FieldNotes bridges=new FieldNotes(),wither=new FieldNotes();
    private final WitherEncounter encounter=new WitherEncounter(wither);
    private final Map<UUID,String> bars=new HashMap<>();
    private int ticks;
    private long nextSearch,nextChestSearch;
    private BlockPos chest;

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
        nextSearch=nextChestSearch=0;
        chest=null;
        levers[1]=null;
    }
    private FieldNotes route(String id) {return FieldNotes.BRIDGES.equals(id)?bridges:wither;}
    String value(String id,String key) {return route(id).value(key,System.currentTimeMillis());}
    FieldNotes.View view(String id,Community community) {
        return route(id).view(System.currentTimeMillis(),community==null?null:community.readings(id),
                community==null?0:community.trackerNow());
    }
    static BlockState loaded(ClientLevel level,BlockPos pos) {
        if (pos==null || level.isOutsideBuildHeight(pos)) return null;
        // ClientLevel.hasChunk always returns true in 26.3. Never ask Minecraft
        // for its fallback EmptyLevelChunk, whose void air looks like an open gate.
        var chunk=level.getChunkSource().getChunk(pos.getX()>>4,pos.getZ()>>4,false);
        return chunk==null?null:chunk.getBlockState(pos);
    }
    // A direct visit can begin and end between two passive scans.
    void bridgeBedrock(Book.Route route,String dimension,BlockPos pos,Community community) {
        int index=lights.indexOf(pos);
        if (index<0 || !FieldNotes.BRIDGES.equals(GateCraftRoutes.identify(route,dimension))) return;
        long now=System.currentTimeMillis();
        bridges.see("g"+(index+1),"bedrock",now);
        if (community!=null && community.supportsObservations())
            bridges.flush(community,FieldNotes.BRIDGES,now,log);
    }
    BlockPos bossChest() {return chest;}
    boolean bossChestAt(ClientLevel level,BlockPos pos) {
        if (pos.getX()<202 || pos.getX()>207 || pos.getY()<26 || pos.getY()>30 ||
                pos.getZ()<309 || pos.getZ()>313) return false;
        // A click can arrive before the first scheduled scan, or after a reset.
        chest=findReward(level);
        return pos.equals(chest);
    }
    BlockPos leverPosition(int number) {return levers[number-1];}
    private static BlockPos findReward(ClientLevel level) {
        // The F3 target is the bar in front of the chest. Confirm a unique
        // chest on the gold pedestal behind it. Never add a required spot.
        BlockPos found=null;
        for (BlockPos p:BlockPos.betweenClosed(202,26,309,207,30,313)) {
            var state=loaded(level,p);
            if (state==null) return null;
            if (!state.is(Blocks.CHEST) && !state.is(Blocks.TRAPPED_CHEST)) continue;
            var base=loaded(level,p.below());
            if (base==null || !base.is(Blocks.GOLD_BLOCK)) continue;
            if (found!=null) return null;
            found=p.immutable();
        }
        return found;
    }
    private static void gate(Map<String,String> blocks,String key,BlockState state) {
        if (state==null) return;
        if (state.is(Blocks.BARRIER) || state.is(Blocks.IRON_BARS)) blocks.put(key,"closed");
        else if (state.isAir()) blocks.put(key,"open");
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
    void tick(Minecraft mc,Community community) {
        if (ticks++%SCAN_TICKS!=0) return;
        long now=System.currentTimeMillis();
        var level=mc.level;
        boolean verbose=log.enabled();
        var blocks=new HashMap<String,String>();
        int loadedLights=0;
        for (int i=0;i<lights.size();i++) {
            var state=loaded(level,lights.get(i));
            if (state==null) continue;
            loadedLights++;
            if (state.is(Blocks.GLOWSTONE)) blocks.put("g"+(i+1),"glowstone");
            else if (state.is(Blocks.BEDROCK)) blocks.put("g"+(i+1),"bedrock");
        }
        bridges.sample(blocks,now);
        int glow=verbose?Collections.frequency(blocks.values(),"glowstone"):0;
        int rock=verbose?blocks.size()-glow:0;
        blocks.clear();
        gate(blocks,"gate",loaded(level,GATE));
        gate(blocks,"arenaGate",loaded(level,ARENA_GATE));
        gate(blocks,"finalGate",loaded(level,LOOT_GATE));
        // The pool is outside the boss sighting area. It is only a reset clue.
        var pool=loaded(level,LAVA_POOL);
        if (pool!=null) {
            var fluid=pool.getFluidState().getType();
            if (fluid==Fluids.LAVA || fluid==Fluids.FLOWING_LAVA) blocks.put("lava","filled");
            else if (pool.isAir()) blocks.put("lava","dry");
        }
        if (now>=nextChestSearch && loaded(level,LOOT_GATE)!=null) {
            chest=findReward(level);
            nextChestSearch=now+3000;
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
        boolean inside=inDungeon(mc.player.blockPosition());
        var recognized=verbose?new TreeSet<>(bars.values()):null;
        int unmatched=0;
        if (inside) {
            for (String key:bars.values()) encounter.alive(key,now);
            for (Mob mob:level.getEntitiesOfClass(Mob.class,mc.player.getBoundingBox().inflate(48))) {
                Component label=mob.getCustomName();
                if (label!=null && mob.isAlive() && !mob.isDeadOrDying() && inDungeon(mob.blockPosition())) {
                    var key=WitherEncounter.named(label.getString());
                    encounter.alive(key,now);
                    if (verbose) {
                        if (key==null) unmatched++;
                        else recognized.add(key);
                    }
                }
            }
            String lootDoor=blocks.get("finalGate");
            // Ignore an unstable reading, but break continuity if the chunk
            // unloaded. A gate already open on arrival cannot date the kill.
            if (lootDoor==null || lootDoor.equals(wither.value("finalGate",now)))
                encounter.lootGate(lootDoor,now);
        } else {
            bars.clear();
            encounter.lootGate(null,now);
        }
        boolean upload=community.supportsObservations();
        if (verbose) {
            log.scan("Blazing Bridges loaded="+loadedLights+"/"+lights.size()+" glowstone="+glow+" bedrock="+rock
                    +" | Wither Dungeon blocks="+new TreeMap<>(blocks)
                    +(inside?" mobs="+recognized+" unmatchedNames="+unmatched:" mobs=outside")
                    +" recentBoss="+Objects.toString(wither.value("boss",now),"unknown")
                    +" | sharing="+(upload?"enabled":"tracker unavailable"));
        }
        if (upload) {
            bridges.flush(community,FieldNotes.BRIDGES,now,log);
            wither.flush(community,FieldNotes.WITHER,now,log);
        }
    }
    void system(String line) {
        encounter.system(line,System.currentTimeMillis());
        bars.values().removeIf(k->"dead".equals(value(FieldNotes.WITHER,WitherEncounter.finalBoss(k)?"boss":k)));
    }
    @Override public void add(UUID id,Component name,float progress,BossEvent.BossBarColor color,
                              BossEvent.BossBarOverlay overlay,boolean darken,boolean music,boolean fog) {
        if (progress>0) updateName(id,name);
        else remove(id);
    }
    @Override public void updateName(UUID id,Component name) {
        String key=WitherEncounter.named(name.getString());
        log.bossBar(key);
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

package cz.lootcompass;

import java.util.*;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CopperChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;

/** Client-thread observations for one announced Frost spawn. Never reads player inventory. */
final class FrostScout implements ClientboundBossEventPacket.Handler {
    private static final int RADIUS=56, TREE_RADIUS=16, MAX_CHESTS=32;
    private static final Pattern NAME=Pattern.compile(
            "^(grandfather elsa|christmas warden(?: boss)?|pine monster(?: boss)?|saint nicholas)"
            +"(?:\\s*[-|•:·(\\[]?\\s*(?:lv\\.?|level)?\\s*\\d[\\d /.,%k❤♥)\\]]*)?$");
    private final Map<UUID,String> bars=new HashMap<>();
    private final Set<BlockPos> discovered=new HashSet<>();
    private final Map<BlockPos,Map<Label,Integer>> originals=new HashMap<>();
    private final List<Opened> menus=new ArrayList<>();
    private Frost.Event active;
    private UUID mob;
    private boolean defeated;
    private Chest pending;
    private int ticks,deadline;

    void reset() {
        active=null;
        ticks=0;
        bars.clear();
        mob=null;
        defeated=false;
        discovered.clear();
        originals.clear();
        menus.clear();
        pending=null;
    }
    static boolean near(Frost.Event event,BlockPos pos) {
        long x=pos.getX()-event.x(),y=pos.getY()-event.y(),z=pos.getZ()-event.z();
        return x*x+y*y+z*z<=RADIUS*RADIUS;
    }
    static boolean atTree(Frost.Event event,BlockPos pos) {
        long x=pos.getX()-event.x(),z=pos.getZ()-event.z();
        return "tree".equals(event.type()) && Math.abs(pos.getY()-event.y())<=12 && x*x+z*z<=TREE_RADIUS*TREE_RADIUS;
    }
    void tick(Minecraft mc,Frost.Event event,Frost.Sink sink) {
        if (event==null || event.defeatedAt()!=null || mc.level==null || mc.player==null ||
                !mc.player.isAlive() || mc.player.isSpectator()) {
            reset();
            return;
        }
        if (active!=null && active.at()!=event.at()) reset();
        active=event;
        if (!near(event,mc.player.blockPosition())) {
            bars.clear();
            pending=null;
            menus.clear();
            mob=null;
            return;
        }
        if ("tree".equals(event.type())) {
            if (pending!=null && ticks>=deadline) pending=null;
            menus.removeIf(open->open.sample(mc.player.containerMenu!=open.menu,sink,originals));
            if (ticks%100==0) discover(mc.level,sink);
        } else if (!defeated && ticks%10==0) {
            scanMob(mc.level,sink);
        }
        ticks++;
    }

    static String named(String title) {
        if (title==null || title.length()>160) return null;
        String cleaned=title.replaceAll("(?i)§[0-9a-fk-orx]","").replace('\u00a0',' ')
                .strip().toLowerCase(Locale.ROOT).replaceAll("\\s+"," ");
        var match=NAME.matcher(cleaned);
        if (!match.matches()) return null;
        return switch (match.group(1)) {
            case "saint nicholas" -> "nicholas";
            case "pine monster","pine monster boss" -> "pine";
            default -> "elsa";
        };
    }
    private void scanMob(ClientLevel level,Frost.Sink sink) {
        boolean merchant="nicholas".equals(active.type());
        boolean present=bars.containsValue(active.type());
        var bounds=new AABB(new BlockPos(active.x(),active.y(),active.z())).inflate(RADIUS);
        for (var entity:level.getEntitiesOfClass(LivingEntity.class,bounds)) {
            if ((!merchant && !(entity instanceof Mob)) || entity.isRemoved() || !near(active,entity.blockPosition())) continue;
            if (!entity.getUUID().equals(mob)) {
                var name=entity.getCustomName();
                if (name==null || !active.type().equals(named(name.getString()))) continue;
            }
            if (entity.isDeadOrDying() || entity.deathTime>0) {
                if (!merchant) {
                    defeated=true;
                    sink.record("defeated",null);
                    return;
                }
            } else if (entity.isAlive()) {
                mob=entity.getUUID();
                present=true;
            }
        }
        if (present) sink.record(merchant?"present":"alive",null);
    }
    void boss(ClientboundBossEventPacket packet) {packet.dispatch(this);}
    @Override public void add(UUID id,Component name,float progress,BossEvent.BossBarColor color,
                              BossEvent.BossBarOverlay overlay,boolean darken,boolean music,boolean fog) {
        if (progress>0) updateName(id,name);
        else remove(id);
    }
    @Override public void updateName(UUID id,Component name) {
        String key=named(name.getString());
        if (key==null) remove(id);
        else bars.put(id,key);
    }
    // A boss bar may disappear simply because the player left its range.
    @Override public void remove(UUID id) {bars.remove(id);}
    @Override public void updateProgress(UUID id,float progress) {if (progress<=0) remove(id);}

    private record Chest(BlockPos pos,int slots) {}
    static BlockPos canonical(BlockPos first,BlockPos second) {
        return (first.compareTo(second)<=0?first:second).immutable();
    }
    private Chest chest(ClientLevel level,BlockPos pos) {
        if (!atTree(active,pos)) return null;
        var state=DungeonScout.loaded(level,pos);
        if (state==null || !(state.getBlock() instanceof CopperChestBlock)) return null;
        if (state.getValue(ChestBlock.TYPE)==ChestType.SINGLE) return new Chest(pos.immutable(),27);
        BlockPos other=ChestBlock.getConnectedBlockPos(pos,state);
        var half=DungeonScout.loaded(level,other);
        // Wait for both halves, including when a double chest straddles a chunk boundary.
        if (half==null || !(half.getBlock() instanceof CopperChestBlock) || !atTree(active,other) ||
                half.getValue(ChestBlock.TYPE)==ChestType.SINGLE ||
                !ChestBlock.getConnectedBlockPos(other,half).equals(pos)) return null;
        return new Chest(canonical(pos,other),54);
    }
    private void discover(ClientLevel level,Frost.Sink sink) {
        int x=active.x(),z=active.z();
        for (int cx=(x-TREE_RADIUS)>>4;cx<=(x+TREE_RADIUS)>>4;cx++) {
            for (int cz=(z-TREE_RADIUS)>>4;cz<=(z+TREE_RADIUS)>>4;cz++) {
                var chunk=level.getChunkSource().getChunk(cx,cz,false);
                if (chunk==null) continue;
                for (BlockPos pos:chunk.getBlockEntities().keySet()) {
                    if (discovered.size()>=MAX_CHESTS) return;
                    Chest chest=chest(level,pos);
                    if (chest!=null && discovered.add(chest.pos)) sink.record("found",chest.pos);
                }
            }
        }
    }
    void click(BlockPos pos,Minecraft mc) {
        pending=null;
        if (active==null || mc.player==null || mc.level==null || mc.player.containerMenu!=mc.player.inventoryMenu) return;
        pending=chest(mc.level,pos);
        deadline=ticks+40;
    }
    void synced(Minecraft mc,ClientboundContainerSetContentPacket packet) {
        if (pending==null || mc.player==null || mc.level==null ||
                !(mc.player.containerMenu instanceof ChestMenu menu) || menu.containerId!=packet.containerId()) return;
        Chest clicked=pending;
        pending=null;
        if (ticks>=deadline || !clicked.equals(chest(mc.level,clicked.pos)) ||
                !validSlots(clicked.slots,menu.getContainer().getContainerSize(),packet.items().size())) return;
        if (discovered.size()>=MAX_CHESTS && !discovered.contains(clicked.pos)) return;
        discovered.add(clicked.pos);
        // Snapshot immediately. A shift-click can remove items before the next tick.
        var first=stock(menu);
        if (!first.isEmpty()) originals.putIfAbsent(clicked.pos,first);
        menus.add(new Opened(clicked.pos,menu,new Contents()));
    }
    static boolean validSlots(int expected,int storage,int supplied) {
        return (expected==27 || expected==54) && storage==expected && supplied==storage+36;
    }
    record Label(String name,int color) {}
    private static Map<Label,Integer> stock(ChestMenu menu) {
        var container=menu.getContainer();
        var counts=new LinkedHashMap<Label,Integer>();
        for (int i=0;i<container.getContainerSize();i++) {
            var stack=container.getItem(i);
            if (stack.isEmpty()) continue;
            var label=new Label(Community.displayName(stack.getHoverName().getString()),LootItems.color(stack)&0xffffff);
            counts.merge(label,Math.min(128,stack.getCount()),Integer::sum);
        }
        return counts;
    }
    // Retain the synced chest menu through close, including a same-tick switch.
    private record Opened(BlockPos pos,ChestMenu menu,Contents contents) {
        boolean sample(boolean closed,Frost.Sink sink,Map<BlockPos,Map<Label,Integer>> originals) {
            var current=stock(menu);
            // An empty opening must never start exporting the player's own deposits.
            var next=contents.change(originals.getOrDefault(pos,Map.of()),current,closed);
            if (next!=null) sink.record(next.state,pos,next.items);
            return closed;
        }
    }
    record Reading(String state,List<Frost.Item> items) {}
    static final class Contents {
        private Reading last,candidate;
        private int changed;
        Reading change(Map<Label,Integer> first,Map<Label,Integer> current,boolean closed) {
            var items=new ArrayList<Frost.Item>();
            boolean reduced=false;
            // Keep the original quantities across reopens. Ignore deposits and slot moves.
            for (var entry:first.entrySet()) {
                var label=entry.getKey();
                int left=Math.min(entry.getValue(),current.getOrDefault(label,0));
                if (left<entry.getValue()) reduced=true;
                if (left>0) items.add(new Frost.Item(label.name,left,label.color));
            }
            var next=new Reading(current.isEmpty()?"empty":reduced?"partial":"stocked",
                    items.isEmpty()?null:List.copyOf(items));
            if (!next.equals(candidate)) {
                candidate=next;
                changed=0;
            }
            if (next.equals(last) || last!=null && !closed && ++changed<4) return null;
            changed=0;
            last=next;
            return next;
        }
    }
}

package cz.lootcompass;

import cz.lootcompass.Book.*;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundTakeItemEntityPacket;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.block.AbstractChestBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import com.mojang.blaze3d.platform.InputConstants;

public final class LootCompass {
    private static LootCompass active;
    private final GroundDrops ground=new GroundDrops();
    private final Path file = Platform.configDir().resolve("lootcompass.json");
    private Community community;
    final DungeonScout scout=new DungeonScout();
    private final Frost frost=new Frost();
    final UpdateChecker updates=new UpdateChecker(Platform.versionOf("lootcompass"),Platform.versionOf("minecraft"));
    private boolean prompted;
    private ChestMenu watching;
    private ChestMenu stockMenu;
    private Evidence.ContainerCheck contents;
    private Spot watchedSpot;
    private Book book;
    private KeyMapping menu, add, done, roomKey, pauseKey, endKey;
    private LocalPlayer player;
    private Object level;
    private Map<String,Integer> previous;
    private int saveDelay, ending, suppressAuto;
    private boolean failed,finishingAtGate;
    private final Gates gates = new Gates();
    private final DimensionExit dimensionExit=new DimensionExit();
    private final HudRenderer hud = new HudRenderer();
    private final LootItems items=new LootItems();
    private Report pendingReport;
    private String pendingName;
    private final CombatGuard guard=new CombatGuard();
    private ReportScreen automaticScreen;
    private SimpleSoundInstance fanfare;
    private static final SoundEvent FANFARE=SoundEvent.createVariableRangeEvent(id("fanfare"));
    String dimension;
    private String routeServer;
    Zone zone;
    Route running;
    private Route recording;
    private Room recordingRoom, activeRoom, lastRoom;
    private final Set<Room> inDoors=new HashSet<>();
    private int roomGrace;
    private BlockPos pendingChest, pendingOther;
    private boolean pendingBoss;
    private ChestMenu bossMenu;
    private BossLoot bossLoot;
    private int bossCloseTicks;
    private Route pendingStart;
    private Spot pickupSpot;
    private ChestMenu pickupMenu;
    private DropSource pickupSource;
    private int glowWindow;
    private int pickupGrace;
    private Kind pendingKind;
    private Spot openStandard;
    private int pendingTicks, recorded;

    void initialize(KeyMapping.Category category,Consumer<KeyMapping> registerKey) {
        try { book = Book.read(file); }
        catch (Exception e) { e.printStackTrace(); }
        if (book!=null && book.hudLayout==null) book.hudLayout=new HudLayout(book.hud);
        scout.log.enable(verboseLogging());
        menu = key("menu", InputConstants.KEY_J,category);
        add = key("add", InputConstants.UNKNOWN.getValue(),category);
        done = key("done", InputConstants.KEY_V,category);
        roomKey = key("room", InputConstants.KEY_H,category);
        pauseKey = key("pause",InputConstants.KEY_PAUSE,category);
        endKey = key("end",InputConstants.KEY_END,category);
        for (var mapping:List.of(menu,add,done,roomKey,pauseKey,endKey)) registerKey.accept(mapping);
        guard.register();
        active=this;
    }
    private boolean scouting() {
        return book!=null && player!=null && player.isAlive() && !player.isSpectator() && DungeonScout.inferno(routeServer,dimension);
    }
    private boolean inFrost() {
        return Frost.WORLD.equals(dimension) && trackerConnected() && player!=null && player.isAlive() && !player.isSpectator();
    }
    private static boolean currentConnection(ClientPacketListener source) {
        var mc=Minecraft.getInstance();
        return mc.isSameThread() && active!=null && mc.getConnection()==source && mc.player!=null &&
                active.player==mc.player && active.level==mc.level;
    }
    private static DungeonScout encounter(ClientPacketListener source) {
        return currentConnection(source) && active.scouting() && DungeonScout.inDungeon(active.player.blockPosition())?active.scout:null;
    }
    public static void dungeonSystem(ClientPacketListener source,Component line) {
        if (currentConnection(source) && active.trackerConnected())
            active.frost.system(line.getString(),active.inFrost()?active.player.blockPosition():null,active.scout.log);
        var scout=encounter(source);
        if (scout!=null) scout.system(line.getString());
    }
    public static void dungeonBoss(ClientPacketListener source,net.minecraft.network.protocol.game.ClientboundBossEventPacket packet) {
        if (currentConnection(source) && active.inFrost()) active.frost.scout.boss(packet);
        var scout=encounter(source);
        if (scout!=null) packet.dispatch(scout);
    }
    private static LootCompass collecting(ClientPacketListener source) {
        var mc=Minecraft.getInstance();
        // The take handler runs on the network thread first and then again on the client thread.
        if (!mc.isSameThread() || active==null || active.running==null || mc.getConnection()!=source ||
                mc.player==null || active.player!=mc.player || active.level!=mc.level) return null;
        return active;
    }
    public static void containerSynced(ClientPacketListener source,ClientboundContainerSetContentPacket packet) {
        var client=Minecraft.getInstance();
        if (currentConnection(source) && active.inFrost()) active.frost.scout.synced(client,packet);
        if (client.isSameThread() && client.getConnection()==source && active!=null && active.bossMenu!=null &&
                client.player==active.player && client.level==active.level && active.player.containerMenu==active.bossMenu &&
                packet.containerId()==active.bossMenu.containerId && !active.bossLoot.hasStock())
            active.bossLoot.opened(active.containerItems(active.bossMenu));
        var mod=collecting(source);
        if (mod==null || mod.watching==null || mod.player.containerMenu!=mod.watching ||
                packet.containerId()!=mod.watching.containerId || !mod.shareContents()) return;
        if (mod.running.evidence.snapshot(mod.watchedSpot,mod.watching.getContainer().getContainerSize(),
                packet.items().size(),i->stock(packet.items().get(i)))) mod.stockMenu=mod.watching;
    }
    private static Evidence.Stock stock(ItemStack stack) {
        return stack.isEmpty()?null:new Evidence.Stock(stack.getHoverName().getString(),stack.getCount(),LootItems.color(stack));
    }
    private void closeStock() {
        if (stockMenu==null) return;
        // Keep the original menu through a rapid switch. Never read the next menu's inventory.
        if (running!=null && running.evidence!=null) {
            if (player!=null && player.containerMenu!=stockMenu && shareContents()) {
                var storage=stockMenu.getContainer();
                running.evidence.closeContents(storage.getContainerSize(),i->stock(storage.getItem(i)));
            } else running.evidence.discardOpening();
        }
        stockMenu=null;
    }
    public static void itemSpawned(ClientPacketListener source,ClientboundAddEntityPacket packet) {
        var mod=collecting(source);
        if (mod==null || !mod.ground.listening()) return;
        if (mod.ground.spawn(packet.getUUID(),packet.getX(),packet.getY(),packet.getZ()) &&
                mod.pickupMenu==null) mod.pickupSource=null;
    }
    public static void itemTaken(ClientPacketListener source,ClientboundTakeItemEntityPacket packet) {
        var mod=collecting(source);
        if (mod==null || !(mod.player.level().getEntity(packet.getItemId()) instanceof ItemEntity item) ||
                !mod.ground.watching(item.getUUID())) return;
        ItemStack stack=item.getItem();
        boolean ours=packet.getPlayerId()==mod.player.getId() && !stack.isEmpty() && !(item.getOwner() instanceof Player);
        mod.ground.take(mod.running,item.getUUID(),ours?mod.items.key(stack):null,Math.min(packet.getAmount(),stack.getCount()));
    }
    void blockClick(Player who,BlockPos pos) {
        if (who==player && who.level()==level && inFrost()) frost.scout.click(pos,Minecraft.getInstance());
        if (who==player && who.level()==level && !who.isSpectator() &&
                (recording!=null || running!=null || hasGateCraftRoutes())) observeClick(pos);
    }
    void attack(Player who,Entity target) {
        if (who==Minecraft.getInstance().player && target instanceof net.minecraft.world.entity.LivingEntity)
            guard.attacked();
    }
    void screenReady(Minecraft mc,Screen screen) {
        if (pendingChest!=null && screen instanceof ContainerScreen && mc.level==level && mc.player==player)
            confirmChest();
    }
    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath("lootcompass",path); }
    private static KeyMapping key(String action, int code, KeyMapping.Category category) {
        return new KeyMapping("key.lootcompass."+action,code,category);
    }
    private void tell(String text) {
        if (player != null) player.sendOverlayMessage(Component.literal(text));
    }
    void save() { saveDelay = 1; flush(); }
    void flush() {
        if (saveDelay == 0 || book == null) return;
        try {
            book.save(file);
            saveDelay = 0;
            failed = false;
        } catch (Exception e) {
            if (!failed) e.printStackTrace();
            failed = true;
            saveDelay = 200;
            tell("Loot Compass • Could not save config/lootcompass.json");
        }
    }
    boolean saveFailed() { return failed; }
    boolean verboseLogging() {return book!=null && book.verboseLogging;}
    boolean autoUpdates() {return !book.disableUpdateChecks;}
    void toggleUpdates() {
        book.disableUpdateChecks=!book.disableUpdateChecks;
        save();
        if (failed) book.disableUpdateChecks=!book.disableUpdateChecks;
    }
    Component updateMessage(String version) {
        var link=Component.literal(JarUpdate.SUPPORTED?"[View release]":"[CurseForge]").withStyle(s->s.withColor(0x55ff55)
                .withBold(true).withUnderlined(true)
                .withClickEvent(new ClickEvent.OpenUrl(UpdateChecker.releaseUrl(version)))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal(JarUpdate.SUPPORTED?
                        "Open Loot Compass "+version+" on GitHub":"View files on CurseForge"))));
        var message=Component.literal("Loot Compass • ").withColor(0xffdd88)
                .append(Component.literal("Version "+version+(JarUpdate.SUPPORTED?" is available. ":" is on GitHub. ")).withColor(0xffffff));
        if (updates.download()!=null && version.equals(updates.available()))
            message.append(ReportLinks.update(this,version)).append(" ");
        return message.append(link);
    }
    void startUpdate(UpdateChecker.Download confirmed) {
        updates.install(Minecraft.getInstance()::execute,confirmed,text->{
            if (player!=null) player.sendSystemMessage(Component.literal("Loot Compass • "+text));
        });
    }
    HudLayout editHud() { return book.hudLayout.copy(); }
    boolean saveHud(HudLayout draft) {
        var old=book.hudLayout;
        book.hudLayout=draft.copy();
        save();
        if(failed) book.hudLayout=old;
        return !failed;
    }
    void previewHud(GuiGraphicsExtractor g,HudLayout layout,HudLayout.Part part) {
        hud.preview(g,layout,part,doneKey(),roomButton(),menu.getTranslatedKeyMessage().getString());
    }
    boolean allPins() {return book.showAllPins;}
    void togglePins() {book.showAllPins=!book.showAllPins;save();}
    void pause() {
        if (zone!=null && player!=null) {
            BlockPos p=player.blockPosition();
            gates.occupy(p.getX(),p.getY(),p.getZ());
        }
        if (running!=null && !finishingAtGate) scout.log.progress("Saving checkpoint",running);
        closeStock();
        ground.clear(running);
        pickupSource=null;
        glowWindow=0;
        pickupSpot=null;
        pickupMenu=null;
        pickupGrace=0;
        watching=null;
        watchedSpot=null;
        contents=null;
        if (running!=null) saveDelay=1;
        recordingRoom=activeRoom=lastRoom=null;
        openStandard=null;
        inDoors.clear();
        roomGrace=0;
        recording = null;
        clearPending();
        running = null;
        previous = null;
        ending = 0;
        finishingAtGate=false;
        suppressAuto = 0;
        flush();
    }
    boolean recording() { return recording!=null; }
    String doneKey() {return done.getTranslatedKeyMessage().getString();}
    private String roomButton() {return "["+roomKey.getTranslatedKeyMessage().getString()+"]";}
    void beginRecording() {
        pause();
        pendingReport=null;
        recording=zone.route();
        recorded=0;
        scout.log.event("Recording started");
        tell("Recording • Open barrels or chests and right-click glowstone");
    }
    void stopRecording() {
        scout.log.event("Recording stopped, spots added="+recorded);
        pause();
        tell("Recording stopped • Spots added "+recorded);
    }
    private void clearPending() {
        pendingBoss=false;
        pendingStart=null;
        pendingChest=null;
        pendingOther=null;
        pendingKind=null;
        pendingTicks=0;
    }
    private void observeClick(BlockPos p) {
        if (bossMenu!=null && player.containerMenu!=bossMenu) closeBossChest();
        clearPending();
        openStandard=null;
        var state=player.level().getBlockState(p);
        if (player.containerMenu==player.inventoryMenu && scouting() && state.getBlock() instanceof ChestBlock
                && scout.bossChestAt(Minecraft.getInstance().level,p)) {
            pendingChest=p.immutable();
            pendingBoss=true;
            pendingTicks=60;
            return;
        }
        if (running!=null) {
            // A second interaction can make a delayed glowstone reward ambiguous.
            boolean ambiguous=pickupSource!=null && pickupSource.waitingForGlowstone() && glowWindow>0 && !matches(pickupSpot,p);
            pickupSource=null;
            clicked(p);
            if (ambiguous && pickupMenu==null) pickupSource=null;
        }
        if (recording!=null && state.is(Blocks.GLOWSTONE)) {
            addSpot(recording,p,Kind.GLOW,Trigger.ENTRY,true);
        } else if (!state.is(Blocks.ENDER_CHEST) && (state.is(Blocks.BARREL) || state.getBlock() instanceof AbstractChestBlock<?>)) {
            // A click alone does not prove a chest opened. Wait for a new chest menu.
            if (player.containerMenu!=player.inventoryMenu) return;
            pendingChest=p.immutable();
            pendingKind=state.is(Blocks.BARREL)?Kind.BARREL:Kind.CHEST;
            pendingTicks=60;
            if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE)!=ChestType.SINGLE)
                pendingOther=ChestBlock.getConnectedBlockPos(p,state);
            if (running==null && recording==null) {
                if (pendingKind==Kind.CHEST) pendingStart=chestRoute(p,pendingOther);
                if (pendingStart==null) clearPending();
            }
        }
    }
    boolean chestStart(Route r) {
        return hasGateCraftRoutes() && GateCraftRoutes.chestStart(r,dimension);
    }
    private Route chestRoute(BlockPos p,BlockPos other) {
        if (!hasGateCraftRoutes()) return null;
        for (int i=0;i<zone.routes.size();i++) {
            Route candidate=zone.routes.get((zone.selected+i)%zone.routes.size());
            if (GateCraftRoutes.startsAt(candidate,dimension,s->matches(s,p) || matches(s,other))) {
                // A deliberate pause lasts until Resume or Reset, even if the chest is reopened.
                return candidate.hasProgress() && candidate.evidence!=null?null:candidate;
            }
        }
        return null;
    }
    private void confirmChest() {
        if (stockMenu!=player.containerMenu) closeStock();
        BlockPos p=pendingChest, other=pendingOther;
        Kind kind=pendingKind;
        Route candidate=pendingStart;
        boolean reward=pendingBoss;
        clearPending();
        if (reward) {
            if (player.containerMenu instanceof ChestMenu menu) {
                var before=inventory();
                if (before!=null) {
                    bossMenu=menu;
                    bossLoot=new BossLoot(p.getX(),p.getY(),p.getZ(),before);
                    bossCloseTicks=0;
                    bossLoot.opened(containerItems(menu));
                    scout.log.event("Wither Boss chest opened");
                }
            }
            return;
        }
        if (candidate!=null && running==null && recording==null &&
            player.containerMenu instanceof ChestMenu && chestRoute(p,other)==candidate) {
            zone.selected=zone.routes.indexOf(candidate);
            start(candidate,false);
            tell("Start • "+candidate.name);
        }
        Route route=recording!=null?recording:running;
        if (route==null) return;
        for (Spot s:route.spots) {
            if (!matches(s,p) && !matches(s,other)) continue;
            scout.log.event("Opened "+kind+" at route spot "+(route.spots.indexOf(s)+1));
            if (recording!=null) {
                if (recordingRoom!=null && s.owner==null) {
                    s.roomId=recordingRoom.id;
                    s.kind=kind;
                    edited();
                    tell("Assigned • "+s.name+" → "+recordingRoom.door.name);
                }
            } else {
                if (player.containerMenu instanceof ChestMenu menu && s.trigger==Trigger.OPEN && s.type()==kind) {
                    watching=menu;
                    watchedSpot=s;
                    pickupSpot=s;
                    pickupMenu=menu;
                    pickupSource=null;
                    pickupGrace=2;
                    contents=new Evidence.ContainerCheck();
                    checkContents();
                }
                if (s.owner!=null && s.owner.pending()) enter(s.owner);
                openStandard=s.owner==null && s.trigger==Trigger.NORMAL?s:null;
                suppressAuto=openStandard==null?40:0;
                roomGrace=0;
                if (!s.done && (s.owner==null || !s.owner.quick) &&
                        (s.trigger==Trigger.OPEN || (s.owner!=null && s.trigger==Trigger.NORMAL))) {
                    s.kind=kind;
                    toggle(s);
                }
            }
            return;
        }
        if (recording!=null) addSpot(recording,p,kind,Trigger.OPEN,true);
    }
    private void closeBossChest() {
        var now=inventory();
        boolean saved=bossLoot.close(zone,now,containerItems(bossMenu),items,publicAlias());
        if (running!=null && now!=null) previous=now;
        bossLoot=null;
        bossMenu=null;
        if (saved) {
            save();
            scout.log.event("Wither Boss loot recorded, items="+count(zone.bossLoot.loot));
            if (!failed && connected()) {
                var pickup=zone.bossLoot.history.getFirst();
                if (book.publishAutomatically(publicAlias())) shareBoss(pickup,true);
                else tell("Wither Boss • Saved locally. Share in J → All worlds → Wither Dungeon → Boss loot.");
            }
        } else scout.log.event("Wither Boss chest closed without verified pickups");
    }
    boolean canShareBoss(Report run) {
        return connected() && run.boss()!=null && run.boss().eligible(run,book,publicAlias(),System.currentTimeMillis());
    }
    void shareBoss(Report run,boolean automatic) {
        if (!canShareBoss(run) || bossHistory().stream().noneMatch(r->r==run)) return;
        var state=run.boss();
        var upload=state.prepare(run,book,publicAlias(),System.currentTimeMillis(),automatic);
        if (upload==null) return;
        // Persist the receipt and disclosure choice before any request can leave.
        save();
        if (failed) {state.error="Save failed";return;}
        state.busy=true;
        scout.log.event("Wither Boss loot upload queued");
        community.shareBoss(upload).whenCompleteAsync((reply,error)->{
            state.complete(error==null?reply:"offline");
            scout.log.result("wither-boss",error==null?reply:"offline");
            save();
            if (!state.shared && automatic && player!=null && trackerConnected())
                tell("Wither Boss • Upload failed. Retry in Boss loot.");
        },community.gameThread());
    }
    private void sampleBossChest() {
        if (player.containerMenu==bossMenu) {
            bossLoot.tick();
            if (!bossLoot.hasStock()) bossLoot.opened(containerItems(bossMenu));
        } else if (++bossCloseTicks>=2 || player.containerMenu!=player.inventoryMenu) {
            // Let the server return the carried stack before computing net pickups.
            closeBossChest();
        }
    }
    private void checkContents() {
        if (stockMenu!=player.containerMenu) closeStock();
        if (watching==null || running==null) return;
        if (player.containerMenu==watching) {
            contents.sample(!watching.getContainer().isEmpty(),watching.getStateId()>0);
            if (!contents.found()) return;
            running.evidence.found(watchedSpot);
            if (watching==pickupMenu && watchedSpot==pickupSpot)
                pickupSource=DropSource.container(containerItems(watching));
        } else if (contents.empty()) {
            unavailable(watchedSpot,"empty");
        }
        watching=null;
        watchedSpot=null;
        contents=null;
    }
    private void unavailable(Spot s,String kind) {
        boolean first=running.evidence.unavailable(s);
        if (!s.unavailable) return;
        if (first) {
            scout.log.event("Spot unavailable, reason="+kind);
            player.sendSystemMessage(Component.literal("Loot Compass • "+s.name+
                ("empty".equals(kind)?" is empty":" is bedrock")+" • Possibly already looted. Reset unknown."));
            if (connected()) community.warn(running.evidence,kind);
        }
        saveDelay=1;
    }
    private boolean matches(Spot s,BlockPos p) {
        return p!=null && s.x==p.getX() && s.y==p.getY() && s.z==p.getZ();
    }
    Room room() {return recording!=null?recordingRoom:activeRoom;}
    void recordRoom(Room next) {
        if (recording==null) return;
        Room old=recordingRoom;
        recordingRoom=next;
        if (next!=null) tell("Recording • "+next.door.name);
        else if (old!=null) tell(old.door.name+" • Spots saved "+old.members.size());
    }
    private void roomShortcut(Minecraft mc) {
        if (recording!=null) {
            if (recordingRoom!=null) {recordRoom(null);return;}
            BlockPos p=player.blockPosition();
            recordRoom(recording.createRoom(recording.nextRoomName(),p.getX(),p.getY(),p.getZ(),false));
            edited();
        } else if (activeRoom!=null) leave(true);
        else if (running!=null) {
            Room closest=null;
            double distance=36.01;
            for (Room r:running.rooms) if (r.pending() && distanceSq(r.door)<distance) {
                closest=r;distance=distanceSq(r.door);
            }
            if (closest!=null) enter(closest);
            else tell("Move within 6 blocks of the entrance.");
        } else mc.gui.setScreen(new RoomScreen(this,new RunScreen(this)));
    }
    private void enter(Room next) {
        if (activeRoom==next || !next.pending()) return;
        String warning=activeRoom!=null && activeRoom.pending()?missing(activeRoom)+"  •  ":"";
        activeRoom=next;
        scout.log.event("Entered room "+next.id);
        running.visit(next.door.name);
        saveDelay=1;
        roomGrace=0;
        for (Spot s:next.members) s.inside=false;
        tell(warning+"Entered • "+next.door.name);
    }
    private String missing(Room r) {
        return r.door.name+" • Still missing "+(r.total()-r.done())+" of "+r.total();
    }
    private void leave(boolean warn) {
        scout.log.event("Left room "+activeRoom.id+" progress="+activeRoom.progress());
        if (activeRoom==null) return;
        if (activeRoom.pending()) {
            if (warn) tell(missing(activeRoom));
        } else {
            tell("Complete • "+activeRoom.door.name);
            lastRoom=activeRoom;
            roomGrace=20;
        }
        activeRoom=null;
    }
    private void updateRooms() {
        if (roomGrace>0) roomGrace--;
        BlockPos p=player.blockPosition();
        if (activeRoom!=null && !activeRoom.nearby(p.getX(),p.getY(),p.getZ())) leave(true);
        if (running.rooms.isEmpty()) return;
        inDoors.removeIf(r->!r.door.contains(p.getX(),p.getY(),p.getZ()));
        if (activeRoom!=null) return;
        Room next=running.entrance(running.nextStage());
        if (next!=null && next.door.contains(p.getX(),p.getY(),p.getZ()) && inDoors.add(next)) enter(next);
    }
    void start(Route route,boolean resume) {
        if (route == null || !route.hasTarget()) return;
        pause();
        pendingReport=null;
        items.clear();
        boolean keepSession=resume && !route.finished && route.evidence!=null;
        route.begin(resume,hasGateCraftRoutes()?dimension:null);
        running = route;
        scout.log.progress(resume?"Resumed":"Started",route);
        previous = inventory();
        if (route.readyToFinish() && route.finishPoint==null) ending=60;
        save();
        if (!keepSession && connected()) community.begin(route.evidence,this::tell);
    }
    void resumeReport(Route route,Report report) {
        if (recording!=null || !route.canResume(report)) return;
        pause();
        if (route.restore(report)) start(route,true);
    }
    boolean canEnd(Route r) {
        return r!=null && !recording() && (running==r || (running==null && r.hasProgress()));
    }
    void endEarly(Route r) {
        if (zone==null || zone.route()!=r || !canEnd(r)) return;
        if (running==r) {checkContents();sample();}
        if (r.evidence==null) r.evidence=new Evidence(r,hasGateCraftRoutes()?dimension:null);
        finishRun(r,true);
    }
    private void finishRun() {finishRun(running,false);}
    private void finishRun(Route r,boolean early) {
        pause();
        r.finish(early);
        scout.log.progress(early?"Ended early":"Finished",r);
        Report result=r.history.getFirst();
        pendingReport=manualReports()?null:result;
        pendingName=r.name;
        save();
        if (player!=null) player.sendSystemMessage(ReportLinks.message(this,r.name,result));
        if (result.alreadyLooted()) return;
        if (result.status()!=null && !r.evidence.started && result.status().reason==null) {
            result.status().reason="No online start";
            save();
        } else if (connected()) submit(result,false,true);
    }
    List<RunHistory.Entry> allHistory() {return RunHistory.all(book,zone);}
    boolean bossRoute(Route candidate) {
        return candidate!=null && book.zones.values().stream().anyMatch(z->z.bossLoot==candidate);
    }
    List<Report> bossHistory() {
        return allHistory().stream().filter(entry->bossRoute(entry.route())).map(RunHistory.Entry::report).toList();
    }
    boolean inHistory(Report selected) {
        return book.zones.values().stream().anyMatch(z->(z.bossLoot!=null && z.bossLoot.history.stream().anyMatch(r->r==selected))
                || z.routes.stream().flatMap(r->r.history.stream()).anyMatch(r->r==selected));
    }
    void showReport(String name,Report report,RunScreen parent) {
        if ("Wither Boss".equals(name)) {
            var history=bossHistory();
            for (int i=0;i<history.size();i++) if (history.get(i)==report) {
                Minecraft.getInstance().gui.setScreen(new BossLootScreen(this,parent,history,i));
                return;
            }
        }
        if (report==pendingReport) pendingReport=null;
        Minecraft.getInstance().gui.setScreen(new ReportScreen(name,report,parent,this));
        scout.log.event("Report opened manually");
    }
    private boolean updateReport(Minecraft mc) {
        if (automaticScreen!=null) {
            if (mc.gui.screen()!=automaticScreen) automaticScreen=null;
            else if (guard.unsafe(mc)) {
                if (fanfare!=null) mc.getSoundManager().stop(fanfare);
                automaticScreen.onClose();
                automaticScreen=null;
            }
            if (automaticScreen==null) fanfare=null;
        }
        if (pendingReport==null) return false;
        if (manualReports() || player==null || !player.isAlive() || player.isSpectator()) {
            pendingReport=null;
            return false;
        }
        if (guard.unsafe(mc) || mc.gui.screen()!=null || mc.gui.overlay()!=null ||
                player.containerMenu!=player.inventoryMenu) return false;
        var result=pendingReport;
        pendingReport=null;
        automaticScreen=new ReportScreen(pendingName,result,null,this);
        mc.gui.setScreen(automaticScreen);
        scout.log.event("Report opened after safety checks");
        if (!muteFanfare() && !result.alreadyLooted() && !result.partial() && result.done()==result.total()) {
            fanfare=SimpleSoundInstance.forUI(FANFARE,1f,.85f);
            mc.getSoundManager().play(fanfare);
        }
        return true;
    }
    // Saving or sharing an existing report also works in the lobby after a world transfer.
    boolean overworldTracker() {return GateCraftRoutes.isServer(routeServer) && "minecraft:overworld".equals(dimension);}
    boolean trackerConnected() {return GateCraftRoutes.isServer(routeServer) && community!=null && community.enabled();}
    boolean trackerUnavailable() {return community!=null && community.unavailable();}
    boolean connected() {return trackerConnected() && book!=null && book.choseSharing(publicAlias());}
    Map<String,Community.Availability> allRouteStatuses() {
        return trackerConnected()?community.allRouteStatuses():Map.of();
    }
    Community.Availability dungeonAvailability(String id) {
        return trackerConnected()?community.availability(id):null;
    }
    Community.Availability routeStatus(Route route) {
        String id=hasGateCraftRoutes()?GateCraftRoutes.identify(route,dimension):null;
        if (id==null) return new Community.Availability("Local route","Only matching GateCraft routes have shared timers.",0xffbbbbbb);
        if (!trackerConnected()) return new Community.Availability("Offline","Connect to GateCraft to see shared timers.",0xffbbbbbb);
        return community.availability(id);
    }
    String publicAlias() {return community.alias();}
    boolean suggestedSharing() {
        return book.choseSharing(publicAlias())?Boolean.TRUE.equals(book.autoShare):JarUpdate.SUPPORTED;
    }
    boolean anonymousSharing() {return book.anonymousShare;}
    boolean shareDrops() {return book.sharesDrops(publicAlias());}
    boolean suggestedContents() {return book.suggestsContents(publicAlias());}
    FieldNotes.View dungeonStatus(String id) {return scout.view(id,trackerConnected()?community:null);}
    boolean liveObservations() {return trackerConnected() && community.supportsObservations();}
    boolean shareContents() {return book!=null && book.sharesContents(publicAlias());}
    String sharingName(Evidence.Result result) {
        return result.anonymous || (!result.shared && anonymousSharing()) ? "Anonymous" : publicAlias();
    }
    boolean manualReports() {return book.manualReports;}
    boolean muteFanfare() {return book.muteFanfare;}
    boolean chooseSharing(boolean automatic) {return chooseSharing(automatic,manualReports(),muteFanfare());}
    boolean chooseSharing(boolean automatic,boolean manual,boolean muted) {
        return chooseSharing(automatic,manual,muted,anonymousSharing());
    }
    boolean chooseSharing(boolean automatic,boolean manual,boolean muted,boolean anonymous) {
        return chooseSharing(automatic,manual,muted,anonymous,shareDrops());
    }
    boolean chooseSharing(boolean automatic,boolean manual,boolean muted,boolean anonymous,boolean shareDrops) {
        return chooseSharing(automatic,manual,muted,anonymous,shareDrops,shareContents());
    }
    boolean chooseSharing(boolean automatic,boolean manual,boolean muted,boolean anonymous,boolean shareDrops,boolean shareContents) {
        return chooseSharing(automatic,manual,muted,anonymous,shareDrops,shareContents,verboseLogging());
    }
    boolean chooseSharing(boolean automatic,boolean manual,boolean muted,boolean anonymous,boolean shareDrops,boolean shareContents,boolean verbose) {
        Boolean old=book.autoShare;
        String oldAlias=book.shareAlias;
        boolean oldDrops=book.shareDrops;
        Boolean oldContents=book.shareContents;
        boolean oldVerbose=book.verboseLogging;
        boolean oldManual=manualReports(),oldMuted=muteFanfare(),oldAnonymous=anonymousSharing();
        book.autoShare=automatic;
        book.shareAlias=publicAlias();
        book.anonymousShare=anonymous;
        book.shareDrops=shareDrops;
        book.shareContents=shareContents;
        book.verboseLogging=verbose;
        book.manualReports=manual;
        book.muteFanfare=muted;
        save();
        if (failed) {
            book.autoShare=old;book.shareAlias=oldAlias;
            book.anonymousShare=oldAnonymous;
            book.shareDrops=oldDrops;
            book.shareContents=oldContents;
            book.verboseLogging=oldVerbose;
            book.manualReports=oldManual;book.muteFanfare=oldMuted;
        } else {
            scout.log.enable(verbose);
            if (manual) pendingReport=null;
            if (!shareContents && running!=null && running.evidence!=null) running.evidence.clearContents();
        }
        return !failed;
    }
    void submit(Report report,boolean publish) {
        submit(report,publish,false);
    }
    void submit(Report report,boolean publish,boolean justFinished) {
        if (!connected()) return;
        var status=report.status();
        if (status==null || status.shared || status.busy || status.reason!=null) return;
        boolean anonymous=anonymousSharing();
        boolean drops=shareDrops();
        boolean containers=shareContents();
        if (publish && status.accepted && !status.partial || !publish && !status.accepted && status.partial) {
            if (status.includeContents==null || !containers)
                status.includeContents=containers && community.supportsContents() && status.contents!=null && !status.contents.isEmpty();
        }
        if (publish && status.accepted && !status.partial) {
            // Freeze disclosure before sending. Retrying a failed upload cannot add new fields.
            status.anonymous|=anonymous;
            if(status.includeDrops==null) status.includeDrops=drops && Community.canShareDrops(report);
            save();
            if (failed) {status.error="Could not save privacy choice";return;}
        }
        boolean automatic=justFinished && !report.partial() && !publish && !failed && book.publishAutomatically(publicAlias());
        community.submit(report,publish,()->{
            save();
            // A change of publication mode while the timer was being sent requires manual confirmation.
            if (automatic && status.accepted && connected() && !failed && book.publishAutomatically(publicAlias())
                      && anonymous==anonymousSharing() && drops==shareDrops() && containers==shareContents()) submit(report,true);
        });
    }
    private void sync(Minecraft mc) {
        if (mc.level == level && mc.player == player) return;
        if (bossMenu!=null) closeBossChest();
        community.cancelObservations();
        scout.reset();
        frost.scout.reset();
        if (mc.getCurrentServer()==null || !GateCraftRoutes.isServer(mc.getCurrentServer().ip)) frost.disconnect();
        if (player!=null) dimensionExit.leave(running,routeServer,dimension,player.connection.getConnection());
        pause();
        pendingReport=null;
        gates.reset();
        level = mc.level;
        player = mc.player;
        zone = null;
        routeServer = null;
        if (level == null || player == null || book == null) return;
        String destination=mc.level.dimension().identifier().toString();
        var old=dimensionExit.arrive(destination,player.connection.getConnection());
        if (old!=null) {
            // Notify the arriving player, but submit the old route without sampling the new inventory.
            routeServer=old.server();
            finishRun(old.route(),true);
        }
        var server = mc.getCurrentServer();
        var local = mc.getSingleplayerServer();
        String world = local != null ? "local:"+local.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName()
            : server != null ? "server:"+server.ip.toLowerCase(Locale.ROOT) : "remote:"+player.getUUID();
        dimension = destination;
        scout.log.event(GateCraftRoutes.isServer(server==null?null:server.ip)?"Entered GateCraft dimension":"Entered local or other world");
        zone = book.zones.computeIfAbsent(world+"|"+dimension,_ -> new Zone());
        routeServer=local==null && server!=null ? server.ip : null;
        if (hasGateCraftRoutes()) importGateCraftRoutes(false);
    }
    boolean hasGateCraftRoutes() {
        return zone!=null && GateCraftRoutes.available(routeServer,dimension);
    }
    void importGateCraftRoutes(boolean restore) {
        if (!hasGateCraftRoutes()) return;
        int known=zone.importedPresets.size();
        try {
            int added=GateCraftRoutes.install(zone,routeServer,dimension,restore);
            if (added>0 || known!=zone.importedPresets.size()) save();
            if (failed) return;
            if (added>0) tell("Loot Compass • Added "+added+" GateCraft "+(added==1?"route":"routes")+" • "+menu.getTranslatedKeyMessage().getString());
            else if (restore) tell("Loot Compass • All routes for this dimension are already saved.");
        } catch (java.io.IOException | RuntimeException e) {
            e.printStackTrace();
            tell("Loot Compass • Could not load bundled GateCraft routes.");
        }
    }
    void tick(Minecraft mc) {
        guard.tick(mc);
        if (community==null) community=Community.create(mc);
        sync(mc);
        if (scouting()) scout.tick(mc,community);
        else if (!inFrost()) scout.log.idle();
        if (!prompted && book!=null && book.needsSharingChoice(publicAlias()) && mc.gui.overlay()==null &&
                (mc.gui.screen() instanceof TitleScreen || (mc.gui.screen()==null && GateCraftRoutes.isServer(routeServer)))) {
            prompted=true;
            mc.gui.setScreen(new SharingScreen(this,mc.gui.screen(),true));
            return;
        }
        if (trackerConnected()) {
            frost.tick(mc,inFrost(),community,scout.log,shareContents());
            community.poll(scout.log,msg->{
                if (GateCraftRoutes.isServer(routeServer) && player!=null) player.sendSystemMessage(Component.literal("Loot Compass • "+msg));
            });
            if (connected() && autoUpdates() && mc.getCurrentServer()!=null && player!=null && player.tickCount>40 && mc.gui.screen()==null) {
                updates.checkAutomatically(mc::execute,community.releaseHint());
                String version=updates.takeNotice();
                if (version!=null) player.sendSystemMessage(updateMessage(version));
            }
        }
        if (saveDelay == 1) flush();
        else if (saveDelay > 1) saveDelay--;
        if (recording!=null || running!=null || pendingStart!=null || pendingBoss) {
            checkContents();
            if (!player.isAlive() || (recording!=null && zone.route()!=recording)) pause();
            else if (pendingChest!=null) {
                if (player.containerMenu instanceof ChestMenu) confirmChest();
                else if (--pendingTicks<=0 || mc.gui.screen()!=null) clearPending();
            }
        }
        boolean trackingReward=bossMenu!=null;
        if (trackingReward) sampleBossChest();
        Gates.Action action=Gates.Action.NONE;
        if (zone!=null) {
            BlockPos p=player.blockPosition();
            if (recording!=null || finishingAtGate || !player.isAlive() || player.isSpectator())
                gates.occupy(p.getX(),p.getY(),p.getZ());
            else action=gates.update(zone,running,p.getX(),p.getY(),p.getZ(),
                    mc.gui.screen()==null && mc.gui.overlay()==null && player.containerMenu==player.inventoryMenu);
            if (action==Gates.Action.START) {
                scout.log.event("Automatic start at route entrance");
                start(running!=null?running:zone.route(),false);
                tell("Start • "+running.name);
            }
        }
        if (zone != null && running != null) {
            if (!player.isAlive()) pause();
            else {
                boolean busy=player.containerMenu!=player.inventoryMenu;
                // Delayed pickups count, but waiting for their packets is not another leg of play.
                boolean advancing=!mc.isPaused() && (ending==0 || busy);
                if (advancing) running.ticks++;
                updateRooms();
                if (advancing && activeRoom!=null) activeRoom.ticks++;
                if (suppressAuto>0) suppressAuto--;
                checkZones();
                if (!trackingReward) sample();
                if (!busy && activeRoom!=null && !activeRoom.pending()) leave(false);
                if (action==Gates.Action.FINISH && !busy && running.evidence.alreadyLooted(running)) finishRun();
                else if (action==Gates.Action.FINISH && running.evidence.route!=null) {
                    finishingAtGate=true;
                    ending=20;
                }
                else if (action==Gates.Action.FINISH || (!busy && ending > 0 && --ending == 0)) finishRun();
            }
        }
        boolean open=menu.consumeClick(), insert=add.consumeClick(), mark=done.consumeClick(), room=roomKey.consumeClick();
        boolean pausePressed=pauseKey.consumeClick(),endPressed=endKey.consumeClick();
        if (updateReport(mc)) return;
        if (mc.gui.screen() != null || player == null || (!open && !insert && !mark && !room && !pausePressed && !endPressed)) return;
        if (zone == null) { tell("Loot Compass • Could not load config/lootcompass.json"); return; }
        if (endPressed) {
            if (canEnd(zone.route())) mc.gui.setScreen(new RunScreen(this,true));
            else tell("No run to end.");
        } else if (pausePressed) {
            if (running!=null) {pause();tell("Paused • "+zone.route().name);}
            else if (!recording() && zone.route()!=null && zone.route().hasProgress() && zone.route().hasTarget()) {
                start(zone.route(),true);
                tell("Resumed • "+running.name);
            } else tell("No paused run.");
        } else if (open || zone.route() == null) mc.gui.setScreen(new RunScreen(this));
        else if (room) roomShortcut(mc);
        else if (insert) quickAdd(mc);
        else if (mark) {
            if (running == null) { tell("Start a run first • "+menu.getTranslatedKeyMessage().getString()); return; }
            if (activeRoom!=null && activeRoom.quick) {
                activeRoom.confirmed=true;
                running.visit(activeRoom.door.name+" cleared");
                edited();leave(false);return;
            }
            Spot s = nearest(running);
            if (s == null) return;
            if (distanceSq(s) > 36) { tell("Get within 6 blocks or use the checklist."); return; }
            Room door=running.entrance(s);
            if (door!=null) enter(door);
            else toggle(s);
        }
    }
    BlockPos target(Minecraft mc) {
        return mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
            ? hit.getBlockPos() : player.blockPosition();
    }
    Trigger suggested(Minecraft mc, BlockPos p) {
        return switch (kindAt(mc,p)) {
            case GLOW -> Trigger.ENTRY;
            case BARREL,CHEST -> Trigger.OPEN;
            case OTHER -> Trigger.NORMAL;
        };
    }
    Kind kindAt(Minecraft mc,BlockPos p) {
        var state=mc.level.getBlockState(p);
        if (state.is(Blocks.BARREL)) return Kind.BARREL;
        if (state.is(Blocks.GLOWSTONE)) return Kind.GLOW;
        return state.getBlock() instanceof AbstractChestBlock<?>?Kind.CHEST:Kind.OTHER;
    }
    private void clicked(BlockPos p) {
        for (Spot s : running.spots) {
            if (s.x!=p.getX() || s.y!=p.getY() || s.z!=p.getZ()) continue;
            if (s.owner!=null && (s.trigger==Trigger.ENTRY || s.trigger==Trigger.CLICK)) enter(s.owner);
            if (s.owner!=null && s.owner.quick) return;
            if (s.type()==Kind.GLOW && player.level().getBlockState(p).is(Blocks.GLOWSTONE)) {
                running.evidence.found(s);
                ground.click(s);
                pickupSpot=s;
                pickupMenu=null;
                pickupGrace=40;
                glowWindow=12;
                // Custom routes may pay directly. Bridges drops physical items on the ground.
                pickupSource=running.evidence.route==null?DropSource.glowstone():null;
            }
            if (s.trigger!=Trigger.NORMAL) suppressAuto=40;
            else suppressAuto=0;
            if (!s.done && s.trigger==Trigger.CLICK) toggle(s);
            return;
        }
    }
    private void checkZones() {
        BlockPos p=player.blockPosition();
        int changed=0;
        Spot last=null;
        for (Spot s : running.spots) {
            if (s.owner!=activeRoom || (activeRoom!=null && activeRoom.quick)) continue;
            if (s.trigger==Trigger.ENTRY && s.entered(p.getX(),p.getY(),p.getZ())) {
                if (s.type()==Kind.GLOW) {
                    var pos=new BlockPos(s.x,s.y,s.z);
                    var state=DungeonScout.loaded(Minecraft.getInstance().level,pos);
                    if (state!=null && state.is(Blocks.BEDROCK)) {
                        unavailable(s,"bedrock");
                        if (scouting()) scout.bridgeBedrock(running,dimension,pos,community);
                    }
                }
                s.done=true;
                running.visit(s.name);
                changed++;
                last=s;
            }
        }
        if (changed>0) {
            suppressAuto=40;
            edited();
            tell(last.unavailable?"Already looted? • "+last.name:"Zone • "+(changed==1 ? last.name : "Visited "+changed));
        }
    }
    private void quickAdd(Minecraft mc) {
        BlockPos p = target(mc);
        addSpot(zone.route(),p,kindAt(mc,p),suggested(mc,p),false);
    }
    private void addSpot(Route r, BlockPos p, Kind kind, Trigger trigger, boolean automatic) {
        String prefix=kind.label;
        if (r.exists(p.getX(),p.getY(),p.getZ(),null)) {
            if (automatic && recordingRoom!=null) for (Spot old:r.spots) {
                if (!matches(old,p) || old.owner!=null) continue;
                old.kind=kind;
                old.roomId=recordingRoom.id;
                edited();
                tell("Assigned • "+old.name+" → "+recordingRoom.door.name);
                return;
            }
            if (!automatic) tell("This spot is already on the route.");
            return;
        }
        int index = r.spots.size()+1;
        HashSet<String> names = new HashSet<>();
        for (Spot old : r.spots) names.add(old.name);
        while (names.contains(prefix+" "+index)) index++;
        Spot s = new Spot(prefix+" "+index,p.getX(),p.getY(),p.getZ());
        s.trigger = trigger;
        s.kind=kind;
        if (recordingRoom!=null) s.roomId=recordingRoom.id;
        r.spots.add(s);
        scout.log.event("Spot added, type="+kind+" automatic="+automatic);
        if (r==recording) recorded++;
        edited();
        if (!failed) tell(r.name+" • + "+s.name+"  ("+s.coords()+") • "+s.trigger.title);
    }
    void edited() {
        Route r=zone.route();
        r.linkRooms();
        if (recordingRoom!=null && !r.rooms.contains(recordingRoom)) recordingRoom=null;
        if (activeRoom!=null && !r.rooms.contains(activeRoom)) activeRoom=null;
        if (running != null) {
            if (!running.hasTarget()) pause();
            else if (!finishingAtGate) {
                if (running.finishPoint!=null || !running.readyToFinish()) ending=0;
                else if (ending==0) ending=60;
            }
        }
        save();
    }
    void toggle(Spot s) {
        s.done = !s.done;
        if (running!=null) scout.log.progress(s.done?"Spot complete":"Spot unchecked",running);
        if (running!=null && s.done) running.visit(s.name);
        edited();
        if (s.done) tell("Checked • "+s.name);
    }
    Spot nearest(Route r) { return r.nearest(player.getX(),player.getY(),player.getZ(),r==running?activeRoom:null); }
    double distanceSq(Spot s) { return s.distanceSq(player.getX(),player.getY(),player.getZ()); }
    static int count(Map<String,Integer> loot) { return loot.values().stream().mapToInt(Integer::intValue).sum(); }
    static String itemCount(Map<String,Integer> loot) {
        int n=count(loot);
        return n+(n==1?" item":" items");
    }

    // Wait until the cursor is empty so moving a stack via the mouse is not a pickup.
    private Map<String,Integer> inventory() {
        if (!player.containerMenu.getCarried().isEmpty()) return null;
        this.items.beginSample();
        var inv = player.getInventory();
        Map<String,Integer> items = new HashMap<>();
        for (int i=0; i<inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty()) continue;
            String key = this.items.key(stack);
            items.merge(key,stack.getCount(),Integer::sum);
        }
        return items;
    }
    private Map<String,Integer> containerItems(ChestMenu menu) {
        var storage=menu.getContainer();
        Map<String,Integer> result=new HashMap<>();
        for (int i=0;i<storage.getContainerSize();i++) {
            ItemStack stack=storage.getItem(i);
            if (!stack.isEmpty()) result.merge(items.key(stack),stack.getCount(),Integer::sum);
        }
        return result;
    }
    private void recordDrops(Map<String,Integer> now) {
        Map<String,Integer> gains=new LinkedHashMap<>();
        now.forEach((key,count)->{
            int delta=count-previous.getOrDefault(key,0);
            if (delta>0) delta=ground.gain(running,key,delta,pickupSource==null && player.containerMenu==player.inventoryMenu);
            if (delta>0) gains.put(key,delta);
        });
        if (gains.isEmpty()) return;
        if (pickupSource==null || pickupSpot==null || !running.evidence.confirmed(pickupSpot)) {
            gains.forEach((key,count)->running.recordDrop(0,key,count));
            return;
        }
        int number=running.evidence.number(pickupSpot,running);
        if (pickupSource.record(running,number,gains,pickupMenu==null?Map.of():containerItems(pickupMenu)))
            running.evidence.pickup(pickupSpot);
    }
    private void sample() {
        ground.advance(running);
        if(player.containerMenu==player.inventoryMenu) openStandard=null;
        if (pickupMenu==null && glowWindow>0 && --glowWindow==0) pickupSource=null;
        if (pickupSpot!=null && player.containerMenu!=pickupMenu &&
                (player.containerMenu!=player.inventoryMenu || --pickupGrace<0)) {
            pickupSpot=null;
            pickupMenu=null;
            pickupSource=null;
        }
        var now = inventory();
        if (now == null) return;
        if (previous != null && Book.gain(previous,now,running.loot,activeRoom!=null?activeRoom:roomGrace>0?lastRoom:null)>0) {
            items.capture(running);
            scout.log.progress("Inventory gain",running);
            recordDrops(now);
            if (saveDelay == 0) saveDelay = 20;
            if (running.auto && activeRoom==null && ending == 0 && suppressAuto==0) {
                Spot s = player.containerMenu==player.inventoryMenu?nearest(running):openStandard;
                if (s != null && !s.done && running.entrance(s)==null && s.trigger==Trigger.NORMAL && distanceSq(s) <= 16) toggle(s);
            }
        }
        previous = now;
    }

    // Chat frees the cursor without taking a key or intercepting normal gameplay clicks.
    private static LootCompass chatRun(ChatScreen screen) {
        var mc=Minecraft.getInstance();
        var mod=active;
        if (mod==null || mod.running==null || mod.recording!=null || mod.zone==null || mod.zone.route()!=mod.running ||
                mc.player==null || mc.player!=mod.player || mc.level!=mod.level || !mc.player.isAlive() ||
                mc.gui.screen()!=screen || mc.gui.hud.isHidden() || mc.gui.overlay()!=null) return null;
        return mod;
    }
    public static void drawRunStatus(ChatScreen screen, GuiGraphicsExtractor g, int mx, int my) {
        var mod=chatRun(screen);
        if (mod==null) return;
        var box=mod.book.hudLayout.chatStatus(screen.width,screen.height);
        var r=mod.running;
        g.nextStratum();
        mod.hud.status(g,box,r.name,r.done(),r.total(),r.ticks,itemCount(r.loot),HudLayout.endHit(box,mx,my));
    }
    public static boolean clickRunStatus(ChatScreen screen, double x, double y) {
        var mod=chatRun(screen);
        if (mod==null || !HudLayout.endHit(mod.book.hudLayout.chatStatus(screen.width,screen.height),x,y)) return false;
        Minecraft.getInstance().gui.setScreen(new RunScreen(mod,true));
        return true;
    }

    void draw(GuiGraphicsExtractor g, DeltaTracker time) {
        var mc = Minecraft.getInstance();
        if ((running==null && recording==null) || mc.player != player || mc.level != level || mc.gui.hud.isHidden() || mc.gui.screen()!=null) return;
        var layout=book.hudLayout;
        int w=g.guiWidth(),h=g.guiHeight();
        if (recording!=null) {
            String roomText=roomButton()+" "+(recordingRoom==null?"Start room":"End • "+recordingRoom.door.name+" ("+recordingRoom.members.size()+")");
            hud.recording(g,layout.box(HudLayout.Part.RECORDING,w,h,0),recording.name,recording.spots.size(),
                    recorded,failed,menu.getTranslatedKeyMessage().getString(),roomText);
            return;
        }
        var summary=layout.box(HudLayout.Part.STATUS,w,h,0);
        int doneNow=running.done(),totalNow=running.total();
        hud.status(g,summary,running.name,doneNow,totalNow,running.ticks,null,false);
        if (activeRoom!=null && activeRoom.quick) {
            hud.quick(g,layout.box(HudLayout.Part.QUICK,w,h,0),activeRoom.door.name,doneKey(),roomButton());
            return;
        }
        List<Room.Count> rows=activeRoom==null?List.of():activeRoom.breakdown();
        var panels=layout.panels(w,h,rows.size());
        Spot s=nearest(running);
        if (s==null) s=running.finishPoint;
        String loot=itemCount(running.loot);
        HudRenderer.Target target=null;
        if (s!=null) {
            var obstacles=new ArrayList<>(panels);
            obstacles.add(summary);
            Markers.draw(mc,g,running,activeRoom,s,obstacles,doneKey(),allPins());
            var camera=mc.gameRenderer.mainCamera();
            var pos=player.getPosition(time.getGameTimeDeltaPartialTick(false));
            double d=Math.sqrt(distanceSq(s));
            boolean finish=s==running.finishPoint;
            String hint=running.entrance(s)!=null?"Entrance":!finish && d<=6 ? "["+doneKey()+"]" : "+"+loot;
            target=new HudRenderer.Target(finish?"Finish":s.name,hint,s.x+.5-pos.x,s.y-pos.y,s.z+.5-pos.z,
                    camera.yRot(),camera.xRot(),d,s.y-player.blockPosition().getY(),d<=6 || finish);
        }
        hud.navigation(g,panels,target,doneNow,totalNow,loot,
                activeRoom==null?"":activeRoom.door.name,activeRoom==null?"":activeRoom.progress(),rows);
    }
}

package cz.lootcompass;

import cz.lootcompass.Book.*;
import cz.lootcompass.CompassButton.Tone;
import com.mojang.blaze3d.platform.InputConstants;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;


final class RunScreen extends Screen {
    private static final int GREEN=0xff80e880, GOLD=0xffffcc66, LIGHT=0xffffffff, MUTED=0xffbbbbbb, RED=0xffff7777;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM HH:mm",java.util.Locale.ENGLISH).withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("dd MMM yyyy  HH:mm:ss",Locale.ENGLISH).withZone(ZoneId.systemDefault());
    private enum View { PLAYER, TRACKER, UPDATES, BAG, SPOTS, LOOT, HISTORY, ROUTE, SPOT, CONFIRM, GATES, END }
    private UpdateChecker.State displayedCheck;
    private UpdateChecker.Download confirmDownload;
    private Button checkNow;
    private final boolean fromShortcut;
    private final EditBox[][] gateFields=new EditBox[2][3];
    private final LootCompass mod;
    private final Zone zone;
    private View view = View.PLAYER, beforePrompt;
    private int routePage=-1;
    private Map<String,Community.Availability> tracker=Map.of();
    private int trackerTicks,trackerRow,extraRows;
    private boolean trackerRoot;
    private View menuParent=View.PLAYER;
    private int menuPage;
    private int left,top,w,h,rows,page,pages,report;
    private Route route;
    private Spot spot, nearest;
    private Trigger trigger;
    private Button triggerButton;
    private boolean create;
    private EditBox name,x,y,z;
    private String error="",question,detail;
    private Runnable confirm;
    private int lootCount, checked;
    private int returnPage;
    private View returnView;
    private Report mostRecent;
    private boolean allRuns;
    private List<RunHistory.Entry> historyRows=List.of();
    private record Label(String text,int x,int y,int color) {}
    private final List<Label> labels = new ArrayList<>();
    private final List<LootItems.Display> itemTips = new ArrayList<>();

    RunScreen(LootCompass mod) {
        this(mod,false);
    }
    static RunScreen forUpdate(LootCompass mod,String version) {
        var screen=new RunScreen(mod);
        screen.view=View.UPDATES;
        var checker=mod.updates;
        if (version.equals(checker.available()) && !checker.pending() &&
                checker.state()!=UpdateChecker.State.CHECKING && checker.download().installable(checker.minecraft))
            screen.confirmDownload=checker.download();
        return screen;
    }
    RunScreen(LootCompass mod,boolean end) {
        super(Component.literal("Loot Compass"));
        this.mod = mod;
        zone = mod.zone;
        fromShortcut=end;
        if (end) view=View.END;
        else if (mod.recording()) view=View.SPOTS;
        else if (mod.overworldTracker()) {view=View.TRACKER;trackerRoot=true;}
    }
    private String fit(String text,int width) {
        return font.width(text)<=width ? text : font.plainSubstrByWidth(text,Math.max(1,width-8))+"…";
    }
    private void label(String text,int x,int y,int color) { labels.add(new Label(text,x,y,color)); }
    private void center(String text,int y,int color) { label(text,(w-font.width(text))/2,y,color); }
    private Button btn(String text,int x,int y,int width,Runnable action) {
        return btn(text,x,y,width,action,Tone.PLAIN);
    }
    private Button btn(String text,int x,int y,int width,Runnable action,Tone tone) {
        var b = new CompassButton(fit(text,width-6),left+x,top+y,width,18,action,tone);
        if (font.width(text)>width-6) tip(b,text);
        return addRenderableWidget(b);
    }
    private void tip(Button b,String text) { b.setTooltip(Tooltip.create(Component.literal(text))); }
    private EditBox field(String value,int x,int y,int width,int limit,String title) {
        var box = new EditBox(font,left+x,top+y,width,18,Component.literal(title));
        box.setMaxLength(limit);
        box.setHint(Component.literal(title));
        box.setValue(value);
        return addRenderableWidget(box);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() {
        if (zone!=mod.zone || minecraft.player==null) { onClose(); return; }
        if (view==View.UPDATES) {
            if (confirmDownload!=null) return;
            if (displayedCheck!=mod.updates.state()) init();
            else refreshCheckButton();
            return;
        }
        if ((view==View.PLAYER || view==View.TRACKER) && displayedCheck!=mod.updates.state()) init();
        if (view==View.TRACKER && ++trackerTicks>=5) {
            trackerTicks=0;
            var updated=mod.allRouteStatuses();
            if (updated.size()!=tracker.size() || sightingRows(updated)!=extraRows) init();
            else tracker=updated;
        }
        if (view==View.END && !mod.canEnd(route)) {onClose();return;}
        if (view==View.HISTORY && (route!=zone.route() || mostRecent!=latestReport())) init();
        if (route!=null && (view==View.SPOTS || view==View.LOOT || view==View.PLAYER || view==View.BAG) &&
                (nearest!=mod.nearest(route) || checked!=route.done() ||
                        lootCount!=LootCompass.count(route.loot) || wasRunning!=(mod.running!=null))) init();
    }
    private boolean wasRunning;
    @Override protected void init() {
        clearFocus();
        clearWidgets();
        labels.clear();
        itemTips.clear();
        w = Math.min(390,width-24);
        rows = Math.max(2,Math.min(11,(height-148)/21));
        h = 132+21*rows;
        left=(width-w)/2;
        top=(height-h)/2;
        route=zone.route();
        nearest=route==null?null:mod.nearest(route);
        lootCount=route==null?0:LootCompass.count(route.loot);
        checked=route==null?0:route.done();
        wasRunning=mod.running!=null;
        if (view==View.PLAYER) { playerMenu(); return; }
        if (view==View.UPDATES) { updatesMenu(); return; }
        if (view==View.TRACKER) { trackerMenu(); return; }
        label(view==View.HISTORY?"Run history":view==View.BAG?"Run loot":"Loot Compass",21,4,LIGHT);
        boolean settings=view==View.SPOTS || view==View.LOOT;
        String context=mod.dimension.replace("minecraft:","");
        if (settings && route!=null) {
            if (mod.recording()) context="Recording";
            else if (mod.running!=null) context=nearest==null && route.finishPoint!=null?"To finish":"Running";
            else if (route.hasProgress()) context="Paused";
            else if (mod.chestStart(route)) context="Open any route chest";
        }
        String dim=fit(context,w-(settings?182:110));
        label(dim,w-font.width(dim)-(settings?72:0),3,mod.recording()?RED:mod.running!=null?GOLD:MUTED);
        if (settings) tip(btn("Settings",w-66,0,66,()->minecraft.gui.setScreen(new SharingScreen(mod,this,false))),
                "HUD layout, sharing, privacy, reports and sound");
        if (view==View.END) {
            endForm();
        } else if (view==View.GATES) {
            gatesForm();
        } else if (view==View.CONFIRM) {
            center(fit(question,w),h/2-26,GOLD);
            center(fit(detail,w),h/2-10,MUTED);
            btn("Cancel",w/2-102,h/2+14,98,this::dismissPrompt);
            btn("Confirm",w/2+4,h/2+14,98,confirm);
        } else if (view==View.ROUTE || view==View.SPOT) form();
        else if (view==View.HISTORY) history();
        else if (route==null) {
            center("No routes in this dimension yet.",h/2-34,LIGHT);
            center("Create a route and record it as you go.",h/2-19,MUTED);
            btn("+ New route",w/2-68,h/2+4,136,()->editRoute(true));
            btn("Back",w/2-45,h-18,90,this::menuBack);
        } else if (view==View.BAG) {
            label(fit(route.name,w),0,23,LIGHT);
            label("Hover over an item for details.",0,42,MUTED);
            rewards();
            listControls();
            btn("Back",w-79,h-18,79,this::playerHome);
        }
        else dashboard();
    }
    private void home() { view=View.SPOTS; error=""; report=0; init(); }
    private void playerHome() { view=View.PLAYER;error="";page=report=0;routePage=-1;init(); }
    private void menuBack() {
        if (menuParent==View.PLAYER) {playerHome();return;}
        view=View.TRACKER;page=menuPage;error="";report=0;init();
    }
    private void advanced() {
        menuParent=view;menuPage=page;page=0;home();
    }
    private void playerMenu() {
        int count=zone.routes.size();
        rows=Math.min(Math.max(count,2),Math.clamp((height-131)/27,2,10));
        h=110+27*rows;
        top=(height-h)/2;
        pages=Math.max(1,(count+rows-1)/rows);
        routePage=Math.clamp(routePage<0?zone.selected/rows:routePage,0,pages-1);
        String world=switch (mod.dimension) {
            case "minecraft:world_inferno_2" -> "Inferno";
            case "minecraft:world_chaos" -> "Chaosphere";
            case "minecraft:world_mines" -> "Mining";
            case Frost.WORLD -> "Snowy Land";
            case "minecraft:overworld" -> "Overworld";
            case "minecraft:the_nether" -> "Nether";
            case "minecraft:the_end" -> "The End";
            default -> mod.dimension.replace("minecraft:","").replace('_',' ');
        };
        menuHeader("Loot Compass");
        label(fit(world+"   •   "+count+(count==1?" route":" routes"),w-105),0,24,LIGHT);
        if (pages>1) {
            btn("<",w-78,19,19,()->{routePage--;init();}).active=routePage>0;
            btn(">",w-19,19,19,()->{routePage++;init();}).active=routePage+1<pages;
            String pg=(routePage+1)+"/"+pages;
            label(pg,w-39-font.width(pg)/2,24,MUTED);
        } else {
            String status="Community status";
            label(status,w-font.width(status),24,MUTED);
        }
        for (int i=routePage*rows;i<Math.min(count,(routePage+1)*rows);i++) {
            addRenderableWidget(new RouteButton(i,top+40+i%rows*27));
        }
        if (route==null) {
            center("No saved routes in this world.",56,LIGHT);
            center("Open Advanced to create a route.",72,MUTED);
            btn("Close",w/2-55,h-43,110,this::onClose);
        } else {
            String hint;
            if (zone.selected/rows!=routePage) hint="Selected: "+route.name;
            else if (mod.recording()) hint="Recording • Open Advanced to manage spots.";
            else if (wasRunning) hint=nearest!=null?"Next: "+nearest.name+"   •   "+nearest.coords():
                    route.finishPoint!=null?"Finish at "+route.finishPoint.coords():"Finishing run…";
            else if (!route.hasTarget()) hint="Add spots in Advanced to start a run.";
            else if (route.hasProgress()) hint="Resume to continue your saved run.";
            else if (mod.chestStart(route)) hint="Open any chest on this route to start.";
            else if (route.startPoint!=null) hint="Walk to "+route.startPoint.coords()+" to start a new run.";
            else hint="Choose "+(route.finished?"New run":"Start")+" to follow this route.";
            center(fit(hint,w-4),h-56,LIGHT);
            if (mod.recording()) {
                btn("Stop",0,h-43,w/2-2,()->{mod.stopRecording();playerHome();},Tone.RED);
                btn("Close",w/2+2,h-43,w/2-2,this::onClose);
            } else runControls(mod.canEnd(route)?(w-9)/4:(w-6)/3,false,false);
        }
        int col=(w-12)/4;
        tip(btn("History",0,h-18,col,this::openHistory),"Browse saved runs across all dimensions here.");
        btn("Loot",col+4,h-18,col,()->{view=View.BAG;page=report=0;init();}).active=route!=null;
        tip(btn("All worlds",2*col+8,h-18,col,()->{trackerRoot=false;page=0;view=View.TRACKER;init();},Tone.GOLD),
                "Check community reset estimates for all GateCraft dungeons.");
        tip(btn("Advanced",3*col+12,h-18,w-3*col-12,this::advanced),
                "Record or edit routes, manage rooms, spots and markers.");
    }
    private void menuHeader(String heading) {
        label(heading,21,5,LIGHT);
        displayedCheck=mod.updates.state();
        boolean found=mod.updates.available()!=null;
        boolean ready=displayedCheck==UpdateChecker.State.READY;
        String title=ready?"Ready":mod.updates.pending()?"Updating":found?"Update!":"Updates";
        tip(btn(title,w-134,0,64,()->{menuParent=view;menuPage=page;view=View.UPDATES;init();},ready?Tone.MINT:found?Tone.GOLD:Tone.PLAIN),
                ready?"Quit Minecraft to install.":mod.updates.pending()?"Downloading and verifying the update.":
                found?"Loot Compass "+mod.updates.available()+" is available.":"Check for new versions on GitHub.");
        tip(btn("Settings",w-66,0,66,()->minecraft.gui.setScreen(new SharingScreen(mod,this,false))),
                "HUD layout, sharing, privacy, reports and sound");
    }
    private void updatesMenu() {
        var checker=mod.updates;
        displayedCheck=checker.state();
        w=Math.min(w,340);
        h=176;
        left=(width-w)/2;
        top=(height-h)/2;
        label("Loot Compass",21,4,LIGHT);
        String context=UpdateChecker.LOADER+" • Minecraft "+checker.minecraft;
        label(context,w-font.width(context),3,MUTED);
        int half=(w-4)/2;
        if (confirmDownload!=null) {
            var selected=confirmDownload;
            center("Update to "+selected.version()+"?",28,GOLD);
            center(fit(selected.name()+"  •  "+((selected.size()+1023)/1024)+" KiB",w),46,LIGHT);
            center("Download from GitHub and verify now.",68,MUTED);
            center("Install after Minecraft closes.",82,LIGHT);
            center("Your current JAR will be backed up.",105,MUTED);
            center("Your routes and settings stay in place.",119,MUTED);
            btn("Cancel",0,h-18,half,()->{confirmDownload=null;init();});
            btn("Install on exit",half+4,h-18,half,()->{
                confirmDownload=null;
                mod.startUpdate(selected);
                init();
            },Tone.GOLD);
            return;
        }
        label(fit("Installed version   "+checker.installed,w-94),2,27,LIGHT);
        tip(btn("Changelog",w-88,22,88,()->minecraft.gui.setScreen(new ChangelogScreen(this,checker.installed))),
                "Read changes in this version and earlier releases.");
        boolean found=checker.available()!=null;
        boolean installable=found && checker.download().installable(checker.minecraft);
        String status=switch (displayedCheck) {
            case READY -> "Version "+checker.available()+" is ready";
            case DOWNLOADING -> "Downloading and verifying "+checker.available()+"…";
            case INSTALL_FAILED -> "Update stopped";
            case CHECKING -> "Checking GitHub…";
            case CURRENT -> "You're up to date";
            case LIMITED -> "GitHub rate limit reached";
            case FAILED -> "Could not verify the latest release";
            default -> found?"Version "+checker.available()+" available":"No checks this session";
        };
        center(fit(status,w),46,switch (displayedCheck) {
            case READY,CURRENT -> GREEN;
            case INSTALL_FAILED -> RED;
            default -> found?GOLD:LIGHT;
        });
        String detail=switch (displayedCheck) {
            case DOWNLOADING -> "Keep Minecraft open. You can keep playing.";
            case READY -> "Quit Minecraft to install, then launch it again.";
            case INSTALL_FAILED -> checker.failure();
            case FAILED -> "Check your connection and try again later.";
            case LIMITED -> "Try again in an hour.";
            case CHECKING -> "Looking for a compatible "+UpdateChecker.LOADER+" JAR.";
            default -> installable?"Install on exit or read the release notes.":
                    found?(JarUpdate.SUPPORTED?"Manual download only. Open View release.":"On GitHub now. CurseForge approval may take longer."):
                            "Only stable releases for this Minecraft version.";
        };
        center(fit(detail,w),61,MUTED);
        boolean enabled=mod.autoUpdates();
        btn("Auto checks • "+(enabled?"On":"Off"),0,85,half,()->{mod.toggleUpdates();init();},enabled?Tone.MINT:Tone.PLAIN);
        checkNow=btn("Check now",half+4,85,half,()->{checker.check(minecraft::execute,true);init();});
        refreshCheckButton();
        center(fit(enabled?"Checks on GateCraft after saving a sharing choice.":"Automatic checks are off.",w),114,MUTED);
        center(fit("GitHub receives no player or run data.",w),128,MUTED);
        boolean offer=installable && !checker.pending() && displayedCheck!=UpdateChecker.State.CHECKING;
        boolean showGithub=found && !JarUpdate.SUPPORTED;
        int col=offer || showGithub?(w-8)/3:found?half:w;
        btn("Back",0,h-18,col,this::menuBack);
        if (found) btn(JarUpdate.SUPPORTED?"View release":"CurseForge",col+4,h-18,col,()->ConfirmLinkScreen.confirmLinkNow(this,checker.releaseUrl()));
        if (showGithub) {
            var release=UpdateChecker.githubRelease(checker.available());
            tip(btn("GitHub release",2*col+8,h-18,w-2*col-8,()->ConfirmLinkScreen.confirmLinkNow(this,release),Tone.GOLD),
                    "Open the release page in your browser. This build cannot install updates in-game.");
        }
        if (offer) btn("Update",2*col+8,h-18,w-2*col-8,()->{confirmDownload=checker.download();init();},Tone.GOLD);
    }
    private void refreshCheckButton() {
        boolean busy=displayedCheck==UpdateChecker.State.CHECKING;
        int seconds=mod.updates.waitSeconds();
        checkNow.active=!busy && seconds==0 && !mod.updates.pending();
        String label=mod.updates.pending()?"Check now":busy?"Checking…":seconds>0?"Check in "+(seconds>=60?(seconds+59)/60+"m":seconds+"s"):"Check now";
        if (!checkNow.getMessage().getString().equals(label)) checkNow.setMessage(Component.literal(label));
    }
    private static int sightingRows(Map<String,Community.Availability> data) {
        return (int)data.values().stream().filter(a->!a.sighting().isEmpty()).count();
    }
    private void trackerMenu() {
        tracker=mod.allRouteStatuses();
        extraRows=sightingRows(tracker);
        int room=height-115-extraRows*10;
        trackerRow=Math.clamp(room/Math.max(4,tracker.size()),13,15);
        rows=Math.min(Math.max(4,tracker.size()),Math.clamp(room/trackerRow,4,16));
        paginate(tracker.size());
        h=97+trackerRow*rows+extraRows*10;
        top=(height-h)/2;
        menuHeader("All worlds");
        label("Dungeon",6,24,MUTED);
        label("World",w/2-24,24,MUTED);
        String status="Respawn estimate";
        label(status,w-6-font.width(status),24,MUTED);
        if (pages>1) {
            btn("<",0,h-61,19,()->{page--;init();}).active=page>0;
            btn(">",64,h-61,19,()->{page++;init();}).active=page+1<pages;
            String pg=(page+1)+"/"+pages;
            label(pg,42-font.width(pg)/2,h-56,MUTED);
        }
        int details=font.width("Dungeon status")+10;
        label("Dungeon status",2,h-35,LIGHT);
        int half=(w-details-4)/2;
        btn("Wither Dungeon",details,h-40,half,()->minecraft.gui.setScreen(new DungeonScreen(mod,this,FieldNotes.WITHER)));
        btn("Blaze Bridges",details+half+4,h-40,w-details-half-4,()->minecraft.gui.setScreen(new DungeonScreen(mod,this,FieldNotes.BRIDGES)));
        int col=(w-12)/4;
        btn("Routes",0,h-18,col,this::playerHome);
        btn("History",col+4,h-18,col,this::openHistory);
        btn("Advanced",2*col+8,h-18,col,this::advanced);
        btn("Close",3*col+12,h-18,w-3*col-12,this::onClose);
    }
    private void drawTracker(GuiGraphicsExtractor g,int mx,int my) {
        if (tracker.isEmpty()) {
            CompassButton.slot(g,left,top+36,w,rows*15-2);
            boolean connected=mod.trackerConnected();
            boolean unavailable=connected && mod.trackerUnavailable();
            String title=!connected?"Tracker offline":unavailable?"Tracker unavailable":"Waiting for GateCraft data…";
            String hint=!connected?"Join GateCraft to see dungeon timers.":
                    unavailable?"Retrying automatically.":"Timers appear when reports arrive.";
            g.centeredText(font,title,width/2,top+51,LIGHT);
            g.centeredText(font,hint,width/2,top+68,MUTED);
            return;
        }
        int i=0;
        int y=top+36;
        String hint="Respawn times come from player reports.";
        for (var entry:tracker.entrySet()) {
            int row=i++-page*rows;
            if (row<0) continue;
            if (row>=rows) break;
            var state=entry.getValue();
            int rh=trackerRow+(state.sighting().isEmpty()?0:10);
            boolean hover=mx>=left && mx<left+w && my>=y && my<y+rh-1;
            CompassButton.slot(g,left,y,w,rh-1);
            if (hover) g.fill(left+1,y+1,left+w-1,y+rh-2,0x33ffffff);
            int baseline=y+(trackerRow-9)/2;
            String status=fit(state.label(),104);
            int sx=left+w-6-font.width(status);
            int world=left+w/2-24;
            g.text(font,fit(entry.getKey(),world-left-10),left+6,baseline,LIGHT,true);
            g.text(font,fit(state.world(),sx-world-6),world,baseline,MUTED,true);
            g.text(font,status,sx,baseline,state.color(),true);
            if (!state.sighting().isEmpty())
                g.text(font,fit(state.sighting(),w-12),left+6,baseline+10,MUTED,true);
            y+=rh;
            if (hover) {
                hint=state.detail().replace('\n',' ');
                if (!state.sighting().isEmpty() || font.width(hint)>w-(pages>1?92:0))
                    g.setTooltipForNextFrame(font.split(Component.literal(state.detail()),w-40),mx,my);
            }
        }
        int inset=pages>1?92:0;
        g.centeredText(font,fit(hint,w-inset),(width+inset)/2,top+h-56,MUTED);
    }
    private void chooseRoute(int index) {
        if (index==zone.selected || mod.running!=null || mod.recording()) return;
        zone.selected=index;
        mod.save();
        init();
    }
    private final class RouteButton extends Button {
        private final Route entry;
        private final boolean selected,locked;
        private final String info;
        private Community.Availability status;
        private long refreshAt;
        RouteButton(int index,int y) {
            super(RunScreen.this.left,y,RunScreen.this.w,25,Component.literal(zone.routes.get(index).name),
                    _ -> chooseRoute(index),DEFAULT_NARRATION);
            entry=zone.routes.get(index);
            selected=entry==route;
            locked=!selected && (wasRunning || mod.recording());
            String mode=mod.running==entry?"Running":selected && mod.recording()?"Recording":entry.finished?finishLabel():
                    entry.hasProgress()?"Paused":mod.chestStart(entry)?"Chest start":entry.startPoint!=null?"Start zone":"Manual start";
            info=mode+"   •   "+entry.done()+"/"+entry.total()+" spots";
        }
        private String finishLabel() {
            if (!entry.history.isEmpty()) {
                var report=entry.history.getFirst();
                if (report.partial()) return report.status().atFinish?"Partial clear":"Ended early";
                if (report.alreadyLooted()) return "Already looted";
            }
            return "Finished";
        }
        @Override protected void extractContents(GuiGraphicsExtractor g,int mx,int my,float delta) {
            long now=net.minecraft.util.Util.getMillis();
            if (status==null || now>=refreshAt) {
                refreshAt=now+250;
                status=mod.routeStatus(entry);
            }
            int x=getX(),y=getY(),r=getRight(),b=getBottom();
            boolean hot=isHoveredOrFocused();
            if (selected || hot) {
                g.fill(x,y,r,b,hot?LIGHT:0xffaaaaaa);
                g.fill(x+1,y+1,r-1,b-1,hot?0xff505050:0xff373737);
            } else CompassButton.slot(g,x,y,r-x,b-y);
            g.item(Items.CHEST.getDefaultInstance(),x+5,y+4);
            int textX=x+27;
            String state=fit(status.label(),104);
            int stateX=r-8-font.width(state);
            g.text(font,fit(entry.name,stateX-textX-16),textX,y+3,selected?GOLD:LIGHT,true);
            g.text(font,fit(info,stateX-textX-16),textX,y+14,MUTED,true);
            g.fill(stateX-8,y+10,stateX-4,y+14,status.color());
            g.text(font,state,stateX,y+8,status.color(),true);
            if (isHovered() || (isFocused() || selected) && hoverDetail==null) {
                hoverDetail=locked?(mod.recording()?"Stop recording":"Pause your run")+" to switch routes.":
                        status.sighting().isEmpty()?status.detail().replace('\n',' '):status.sighting();
                if (isHovered() && !status.sighting().isEmpty())
                    g.setTooltipForNextFrame(font.split(Component.literal(status.detail()),w-40),mx,my);
                hoverColor=locked?GOLD:status.color();
            }
        }
    }
    private String hoverDetail;
    private int hoverColor;
    private void dismissPrompt() {view=beforePrompt;error="";init();}
    private void cancelEnd() {if (fromShortcut) onClose(); else dismissPrompt();}
    private void endForm() {
        int y=h/2;
        center("End run early?",y-69,GOLD);
        center(fit(route.name,w-12),y-51,LIGHT);
        center(route.done()+" / "+route.total()+" visited    •    "+LootCompass.itemCount(route.loot),y-35,GREEN);
        Evidence evidence=route.evidence;
        var partial=evidence==null?null:evidence.partial(route);
        if (partial!=null && partial.reason==null && mod.connected() && evidence.started) {
            int n=partial.missing.size();
            center("Report "+n+" unlooted "+(n==1?"spot":"spots")+" and start the timer.",y-12,LIGHT);
            center("No name, coordinates or leaderboard score.",y+2,MUTED);
        } else {
            String reason=partial!=null && partial.reason!=null?partial.reason:"No online start";
            center("Local report only • "+reason,y-12,GOLD);
            center("The community timer will stay unchanged.",y+2,MUTED);
        }
        center("You cannot resume an ended run.",y+23,RED);
        int col=Math.min(110,(w-20)/2);
        btn("Cancel",w/2-col-4,y+43,col,this::cancelEnd);
        btn("Confirm end",w/2+4,y+43,col,()->{
            mod.endEarly(route);
            onClose();
        },Tone.RED);
    }
    private void select(int delta) {
        if (mod.running!=null || mod.recording()) return;
        zone.selected=Math.floorMod(zone.selected+delta,zone.routes.size());
        mod.save();
        page=0;
        home();
    }
    private void dashboard() {
        boolean canSwitch=zone.routes.size()>1 && mod.running==null && !mod.recording();
        btn("<",0,19,19,()->select(-1)).active=canSwitch;
        tip(btn((zone.selected+1)+"/"+zone.routes.size()+"   "+route.name,22,19,w-176,()->editRoute(false)),
                route.name+" • Edit route");
        btn(">",w-151,19,19,()->select(1)).active=canSwitch;
        tip(btn("History",w-129,19,61,this::openHistory),"View the last "+Route.HISTORY_LIMIT+" runs on this route");
        btn("+ Route",w-65,19,65,()->editRoute(true));

        boolean end=mod.canEnd(route);
        boolean five=end && mod.running==null;
        int col=five?(w-12)/5:(w-9)/4;
        int tab=(w-12)/5;
        btn("Spots "+route.done()+"/"+route.total(),0,42,tab+5,()->{page=0; home();}).active=view!=View.SPOTS;
        btn("Loot +"+lootCount,tab+8,42,tab,()->{view=View.LOOT;page=report=0;init();}).active=view!=View.LOOT;
        btn("+ Spot",2*tab+11,42,tab-10,()->editSpot(null));
        btn("Rooms",3*tab+4,42,tab+4,()->minecraft.gui.setScreen(new RoomScreen(mod,this)));
        tip(btn("Start / End",4*tab+11,42,w-4*tab-11,()->{view=View.GATES;init();}),
                "Start  "+(route.startPoint==null?"—":route.startPoint.coords())+"  •  End  "+(route.finishPoint==null?"—":route.finishPoint.coords()));

        if (view==View.SPOTS) checklist();
        else rewards();
        listControls();
        runControls(col,five,true);
    }
    private void openHistory() {
        returnView=view;returnPage=page;
        allRuns=view==View.TRACKER || route==null || (view==View.PLAYER && route.history.isEmpty());
        view=View.HISTORY;page=0;init();
    }
    private Report latestReport() {
        return route==null || route.history.isEmpty()?null:route.history.getFirst();
    }
    private void listControls() {
        int foot=h-41;
        btn("<",0,foot,19,()->{page--; init();}).active=page>0;
        btn(">",64,foot,19,()->{page++; init();}).active=page+1<pages;
        String pg=(page+1)+"/"+pages;
        label(pg,42-font.width(pg)/2,foot+5,MUTED);
        if (view==View.SPOTS) {
            int ctl=(w-96)/3;
            tip(btn(mod.allPins()?"Pins • All":"Pins • 1",89,foot,ctl,()->{mod.togglePins();init();}),
                    "Show only the target or all available markers. Room navigation follows recording order.");
            tip(btn(route.auto ? "Auto • On" : "Auto • Off",97+ctl*2,foot,w-97-ctl*2,()->{route.auto=!route.auto;mod.save();init();}),
                "When you gain an item, check off the nearest standard spot within 4 blocks. Any source can trigger this.");
            tip(btn("Edit HUD",93+ctl,foot,ctl,()->minecraft.gui.setScreen(new HudEditorScreen(mod,this))),
                    "Move and resize Loot Compass panels over the game.");
        } else {
            var scroll=btn("Report",87,foot,Math.min(79,w-237),()->{
                Report result=report==0?route.history.getFirst():route.history.get(report-1);
                mod.showReport(route.name,result,this);
            });
            scroll.active=report>0 || (route.finished && !route.history.isEmpty());
            btn("<",w-146,foot,19,()->{report--;page=0;init();}).active=report>0;
            btn(">",w-19,foot,19,()->{report++;page=0;init();}).active=report<route.history.size();
            String txt=report==0?"This run":DATE.format(Instant.ofEpochMilli(route.history.get(report-1).time()));
            label(txt,w-73-font.width(txt)/2,foot+5,LIGHT);
        }
    }
    private void runControls(int col,boolean five,boolean advanced) {
        boolean end=mod.canEnd(route);
        boolean resume=route.hasProgress();
        boolean chest=mod.running==null && !resume && mod.chestStart(route);
        int y=advanced?h-18:h-43;
        var start=btn(mod.running!=null?"Pause":chest?"Auto start":route.finished?"New run":resume?"Resume":"Start",0,y,col,()->{
            if (mod.running!=null) { mod.pause(); init(); }
            else { mod.start(route,resume); onClose(); }
        },Tone.MINT);
        start.active=!chest && !mod.recording() && route.hasTarget();
        if (chest) tip(start,"Open any chest on this route to start. Close the last remaining chest to finish.");
        if (end) tip(btn("End early",col+3,y,col,()->{beforePrompt=view;view=View.END;init();},Tone.RED),
                "Review missing spots and confirm before ending this attempt.");
        if (advanced && mod.running==null) {
            var rec=btn(mod.recording()?"Stop":"Record",(five?2:1)*(col+3),h-18,col,()->{
                if (mod.recording()) { mod.stopRecording();page=Math.max(0,(route.spots.size()-1)/rows);home(); }
                else { mod.beginRecording();onClose(); }
            },mod.recording()?Tone.RED:Tone.GOLD);
            tip(rec,mod.recording()?"Stop recording. All spots are already saved.":
                    "Record barrels and chests when opened, and glowstone on right-click.");
        }
        int reset=(five?3:advanced || end?2:1)*(col+3);
        btn("Reset",reset,y,col,()->ask("Reset route "+route.name+"?",
                "Keep all spots and save this run to history.",()->{
                    mod.pause();route.reset();mod.save();page=0;
                    if (advanced) home(); else playerHome();
                })).active=!mod.recording();
        if (advanced) btn("Back",reset+col+3,y,w-reset-col-3,this::menuBack);
        else btn("Close",reset+col+3,y,w-reset-col-3,this::onClose);
    }
    private void paginate(int n) { pages=Math.max(1,(n+rows-1)/rows);page=Math.clamp(page,0,pages-1); }
    private void backFromHistory() {
        view=returnView;page=returnPage;init();
    }
    private void history() {
        if (route==null) allRuns=true;
        mostRecent=latestReport();
        historyRows=allRuns?mod.allHistory():route.history.stream().map(r->new RunHistory.Entry(route,r)).toList();
        var saved=historyRows;
        paginate(saved.size());
        label(allRuns?"All dimensions":fit(route.name,w-112),0,22,LIGHT);
        String limit=allRuns?"Latest "+Route.HISTORY_LIMIT+" per route":"Latest "+Route.HISTORY_LIMIT+" runs";
        label(limit,w-font.width(limit),22,MUTED);
        int full=0;
        long items=0;
        for(var row:saved) {
            Report entry=row.report();
            if(entry.checkpoint()==null && !entry.partial() && !entry.alreadyLooted() && entry.done()==entry.total())full++;
            items+=LootCompass.count(entry.loot());
        }
        label(saved.size()+" saved   •   "+full+" complete   •   "+items+" "+(items==1?"item":"items"),0,42,GOLD);
        boolean resumable=!allRuns && route.history.stream().anyMatch(route::canResume);
        int dateWidth=w>=365?121:85;
        int column=(w-dateWidth-(resumable?103:53))/3;
        int routeWidth=w-54-85-48;
        if (allRuns) {
            label("ROUTE",5,67,MUTED);
            label("SAVED",routeWidth,67,MUTED);
            label("SPOTS",routeWidth+85,67,MUTED);
        } else {
            label("SAVED",5,67,MUTED);
            label(column>=56?"DURATION":"TIME",dateWidth,67,MUTED);
            label("SPOTS",dateWidth+column,67,MUTED);
            label("ITEMS",dateWidth+2*column,67,MUTED);
        }
        if(saved.isEmpty()) center("Finish a run to see its report here.",h/2,LIGHT);
        for (int i=page*rows; i<Math.min(saved.size(),(page+1)*rows); i++) {
            var row=saved.get(i);
            Report entry=row.report();
            int y=81+i%rows*21;
            String stamp=STAMP.format(Instant.ofEpochMilli(entry.time()));
            String progress=entry.done()+"/"+entry.total();
            tip(btn(mod.bossRoute(row.route())?"Loot":"Report",w-50,y,50,()->mod.showReport(row.route().name,entry,this)),
                    row.route().name+" • "+stamp+" • "+progress+" spots • "+(entry.alreadyLooted()?"Already looted":LootCompass.itemCount(entry.loot())));
            if (allRuns) {
                label(fit(row.route().name,routeWidth-9),5,y+5,LIGHT);
                label(fit(DATE.format(Instant.ofEpochMilli(entry.time())),81),routeWidth,y+5,LIGHT);
                label(fit(progress,46),routeWidth+85,y+5,entry.done()==entry.total() && !entry.partial() && !entry.alreadyLooted()?GREEN:GOLD);
                continue;
            }
            String savedAt=font.width(stamp)<=dateWidth-11?stamp:DATE.format(Instant.ofEpochMilli(entry.time()));
            label(fit(savedAt,dateWidth-7),5,y+5,LIGHT);
            label(fit(ReportScreen.duration(entry.ticks()),column-3),dateWidth,y+5,LIGHT);
            if (entry.alreadyLooted()) {
                label(fit(column>=46?"Already looted":"Looted",2*column-3),dateWidth+column,y+5,GOLD);
            } else {
                label(fit(entry.partial()?"Partial":progress,column-3),dateWidth+column,y+5,entry.done()==entry.total() && !entry.partial()?GREEN:GOLD);
                label(fit(""+LootCompass.count(entry.loot()),column-3),dateWidth+2*column,y+5,LIGHT);
            }
            if (route.canResume(entry)) {
                var resume=btn("Resume",w-101,y,48,()->ask("Resume this attempt?",
                        "Save current progress and continue locally.",()->{
                            mod.resumeReport(route,entry);onClose();
                        }),Tone.MINT);
                resume.active=!mod.recording();
                tip(resume,"Continue from the saved checklist, loot and time. This run will stay local.");
            }
        }
        label("Newest first",0,h-37,MUTED);
        btn("<",0,h-18,19,()->{page--;init();}).active=page>0;
        btn(">",64,h-18,19,()->{page++;init();}).active=page+1<pages;
        String pg=(page+1)+"/"+pages;
        label(pg,42-font.width(pg)/2,h-13,MUTED);
        if (route!=null) tip(btn(allRuns?"This route":"All runs",88,h-18,Math.min(w-172,102),()->{
            allRuns=!allRuns;page=0;init();
        }),allRuns?"Show "+route.name:"Show all routes across dimensions here.");
        btn("Back",w-79,h-18,79,this::backFromHistory);
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice) {
        if (view==View.HISTORY && e.button()==InputConstants.MOUSE_BUTTON_LEFT && e.x()>=left && e.x()<left+w-50) {
            double offset=e.y()-top-81;
            int i=page*rows+(int)(offset/21);
            if (offset>=0 && offset<rows*21 && offset%21<18 && i<historyRows.size()) {
                var row=historyRows.get(i);
                if (allRuns || e.x()<left+w-101 || !route.canResume(row.report())) {
                    mod.showReport(row.route().name,row.report(),this);
                    return true;
                }
            }
        }
        return super.mouseClicked(e,twice);
    }
    private void checklist() {
        paginate(route.spots.size());
        label("SPOT",27,67,MUTED);
        label("X",w-176,67,MUTED);label("Y",w-117,67,MUTED);label("Z",w-86,67,MUTED);
        if (route.spots.isEmpty()) center(mod.recording()?"Open a barrel or chest, or right-click glowstone.":route.hasTarget()?"Select Rooms above to see your rooms.":"Choose Record or add a spot with + Spot.",93,LIGHT);
        for (int i=page*rows; i<Math.min(route.spots.size(),(page+1)*rows); i++) {
            Spot s=route.spots.get(i);
            int yy=81+i%rows*21;
            boolean quick=s.owner!=null && s.owner.quick;
            boolean checked=quick?s.owner.confirmed:s.done;
            var check=btn(s.unavailable?"!":checked?"✓":" ",0,yy,21,()->{mod.toggle(s);init();});
            check.active=!quick;
            tip(check,s.unavailable?"Empty or bedrock • Skipped for navigation":quick?"Confirm the entire Quick room.":s.done?"Mark incomplete":"Mark complete");
            String mode=s.trigger==Trigger.ENTRY?"[Z] ":s.trigger==Trigger.CLICK?"[R] ":s.trigger==Trigger.OPEN?"[O] ":"";
            String group=s.owner==null?"":fit(s.owner.door.name,Math.min(61,(w-207)/3))+" / ";
            label(fit((s==nearest?"> ":"")+group+mode+s.name,w-207),27,yy+5,checked?GREEN:s==nearest?GOLD:LIGHT);
            label(""+s.x,w-176,yy+5,MUTED);
            label(""+s.y,w-117,yy+5,MUTED);
            label(""+s.z,w-86,yy+5,MUTED);
            tip(btn("...",w-28,yy,28,()->editSpot(s)),(s.owner==null?"":s.owner.door.name+" / ")+s.name+" • "+s.trigger.title+" • Edit");
        }
    }
    private void rewards() {
        Report old=report==0 ? null : route.history.get(report-1);
        var loot=old==null ? route.loot : old.loot();
        String title=old==null?(route.finished?"Finished run":"This run"):"History  "+report+"/"+route.history.size()+"   •   "+old.done()+"/"+old.total()+" spots";
        label(title,3,67,LIGHT);
        String sum=LootCompass.itemCount(loot);
        label(sum,w-4-font.width(sum),67,GOLD);
        var items=new ArrayList<>(loot.entrySet());
        items.sort(Map.Entry.<String,Integer>comparingByValue().reversed());
        paginate(items.size());
        if (items.isEmpty()) center("No items collected yet.",93,MUTED);
        for (int i=page*rows; i<Math.min(items.size(),(page+1)*rows); i++) {
            var entry=items.get(i);
            String key=entry.getKey();
            var display=LootItems.display(key,old==null?route.images:old.images());
            itemTips.add(display);
            int yy=81+i%rows*21;
            label(fit(display.name(),w-96),26,yy+5,LIGHT);
            String n="+"+entry.getValue();
            label(n,w-6-font.width(n),yy+5,GOLD);
        }
    }

    private void gatesForm() {
        label(fit(route.name+"  •  Start and end",w),0,22,LIGHT);
        for (int i=0;i<2;i++) {
            int row=i, yy=36+47*i, col=(w-106)/3;
            Spot point=i==0?route.startPoint:route.finishPoint;
            label(i==0?"START   •   Always begin a fresh run":"END   •   Finish the run and save the report",0,yy,i==0?GREEN:GOLD);
            for (int k=0;k<3;k++) {
                String axis="XYZ".substring(k,k+1);
                int xx=(col+2)*k;
                label(axis,xx,yy+17,MUTED);
                String value=point==null?"":Integer.toString(k==0?point.x:k==1?point.y:point.z);
                gateFields[i][k]=field(value,xx+9,yy+12,col-11,10,axis);
            }
            tip(btn("Here",w-98,yy+12,44,()->{
                var p=minecraft.player.blockPosition();
                gateFields[row][0].setValue(""+p.getX());
                gateFields[row][1].setValue(""+p.getY());
                gateFields[row][2].setValue(""+p.getZ());
            }),"Use my current position");
            btn("Delete",w-51,yy+12,51,()->{ for (EditBox b:gateFields[row]) b.setValue(""); });
        }
        label("5×5×3 zone • Leave a row blank to disable it.",0,124,MUTED);
        if (h>=210) label("Same point? Leave and return to finish.",0,138,GOLD);
        btn("Cancel",0,h-18,86,this::home);
        btn("Save",w-86,h-18,86,this::saveGates);
    }
    private Spot readGate(int row) {
        EditBox[] fields=gateFields[row];
        if (Arrays.stream(fields).allMatch(b->b.getValue().isBlank())) return null;
        int[] p=readPosition(fields[0],fields[1],fields[2]);
        return new Spot(row==0?"Start":"Finish",p[0],p[1],p[2]);
    }
    private int[] readPosition(EditBox x,EditBox y,EditBox z) {
        int a=Integer.parseInt(x.getValue().strip()),b=Integer.parseInt(y.getValue().strip()),c=Integer.parseInt(z.getValue().strip());
        if (Math.abs((long)a)>30000000 || Math.abs((long)c)>30000000 || b< -2048 || b>2047) throw new NumberFormatException();
        return new int[]{a,b,c};
    }
    private void saveGates() {
        try {
            Spot start=readGate(0),finish=readGate(1);
            route.startPoint=start;route.finishPoint=finish;
            mod.edited();home();
        } catch (NumberFormatException e) {error="Enter X, Y and Z or clear the entire row.";}
    }
    private void ask(String title,String help,Runnable yes) {
        beforePrompt=view;
        question=title;detail=help;confirm=yes;view=View.CONFIRM;error="";init();
    }
    private void editRoute(boolean fresh) { create=fresh;view=View.ROUTE;init(); }
    private void editSpot(Spot s) {
        spot=s;create=s==null;view=View.SPOT;
        trigger=create?mod.suggested(minecraft,mod.target(minecraft)):s.trigger;
        init();
    }
    private void setTrigger(Trigger t) {
        trigger=t;
        triggerButton.setMessage(Component.literal("Trigger • "+trigger.title+"   >"));
        tip(triggerButton,trigger.hint);
    }
    private void form() {
        boolean isSpot=view==View.SPOT;
        label(isSpot ? create?"New spot":"Edit spot" : create?"New route":"Edit route",0,25,GOLD);
        name=field(create?"":isSpot?spot.name:route.name,0,42,w,48,isSpot?"Spot name":"Route name");
        setInitialFocus(name);
        if (isSpot) {
            int col=(w-8)/3;
            label("X",0,69,MUTED);label("Y",col+4,69,MUTED);label("Z",2*col+8,69,MUTED);
            x=field("",0,81,col,10,"X");y=field("",col+4,81,col,10,"Y");z=field("",2*col+8,81,col,10,"Z");
            if (create) coords(mod.target(minecraft));
            else coords(new BlockPos(spot.x,spot.y,spot.z));
            btn("My position",0,106,w/2-2,()->coords(minecraft.player.blockPosition()));
            btn("Target block",w/2+2,106,w/2-2,()->{
                var p=mod.target(minecraft);coords(p);setTrigger(mod.suggested(minecraft,p));
            });
            triggerButton=btn("",0,131,w,()->setTrigger(trigger.next()));
            setTrigger(trigger);
        } else {
            label("For this server and dimension.",0,76,MUTED);
            if (create && mod.running!=null) label("Creating a route pauses your current run.",0,93,GOLD);
            if (create && mod.recording()) label("Creating a route stops the current recording.",0,93,GOLD);
            if (create) tip(btn("Save and record",0,111,w,()->{
                submit();
                if (view==View.SPOTS) {mod.beginRecording();onClose();}
            }),"Record opened barrels, chests and right-clicked glowstone.");
            if (create && mod.hasGateCraftRoutes()) {
                tip(btn("Restore missing GateCraft routes",0,135,w,()->{
                    mod.importGateCraftRoutes(true);page=0;home();
                }),"Restore the missing presets for this world. Existing routes stay unchanged.");
            }
        }
        btn("Cancel",0,h-18,80,this::home);
        if (!create) btn("Delete",w/2-39,h-18,78,()->ask(isSpot?"Delete this spot?":"Delete this route and its history?",
                isSpot?spot.name:route.name,()->{
                    if (isSpot) {route.spots.remove(spot);mod.edited();}
                    else {
                        mod.pause();zone.routes.remove(route);zone.selected=Math.max(0,zone.selected-1);mod.save();
                    }
                    page=0;home();
                }));
        btn("Save",w-80,h-18,80,this::submit);
    }
    private void coords(BlockPos p) {
        x.setValue(""+p.getX());y.setValue(""+p.getY());z.setValue(""+p.getZ());
    }
    private void submit() {
        String title=name.getValue().strip();
        if (title.isBlank()) {error="Enter a name.";return;}
        if (view==View.ROUTE) {
            for (Route other : zone.routes) if ((create || other!=route) && other.name.equalsIgnoreCase(title)) {
                error="A route with this name already exists.";return;
            }
            if (create) {mod.pause();zone.create(title);page=0;}
            else route.name=title;
        } else {
            int a,b,c;
            try {
                int[] pos=readPosition(x,y,z);
                a=pos[0];b=pos[1];c=pos[2];
            } catch (NumberFormatException e) {error="Enter valid whole numbers for coordinates.";return;}
            if (route.exists(a,b,c,spot)) {error="A spot already exists here.";return;}
            if (create) {
                spot=new Spot(title,a,b,c);
                if (mod.recording() && mod.room()!=null) spot.roomId=mod.room().id;
                route.spots.add(spot);
                page=(route.spots.size()-1)/rows;
            } else {
                if (spot.x!=a || spot.y!=b || spot.z!=c || spot.trigger!=trigger) spot.inside=false;
                spot.name=title;spot.x=a;spot.y=b;spot.z=c;
            }
            spot.trigger=trigger;
            Kind detected=mod.kindAt(minecraft,new net.minecraft.core.BlockPos(a,b,c));
            if(detected!=Kind.OTHER) spot.kind=detected;
        }
        mod.edited();home();
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if(view==View.END && event.isEscape()){cancelEnd();return true;}
        if(view==View.HISTORY && event.isEscape()){backFromHistory();return true;}
        if(view==View.CONFIRM && event.isEscape()){dismissPrompt();return true;}
        if(view==View.UPDATES && confirmDownload!=null && event.isEscape()){confirmDownload=null;init();return true;}
        if (event.isEscape() && view==View.TRACKER) {
            if (trackerRoot) onClose(); else playerHome();
            return true;
        }
        if (event.isEscape() && view==View.BAG) {playerHome();return true;}
        if (event.isEscape() && (view==View.SPOTS || view==View.LOOT || view==View.UPDATES)) {menuBack();return true;}
        if (view==View.GATES && event.isConfirmation()) {saveGates();return true;}
        if (view==View.SPOT || view==View.ROUTE) {
            if (event.isConfirmation()) {submit();return true;}
        }
        if (event.isEscape() && view!=View.PLAYER) {home();return true;}
        return super.keyPressed(event);
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical) {
        if (view==View.PLAYER && pages>1 && vertical!=0) {routePage+=vertical<0?1:-1;init();return true;}
        if ((view!=View.SPOTS && view!=View.LOOT && view!=View.HISTORY && view!=View.BAG && view!=View.TRACKER) || pages<=1 || vertical==0) return false;
        page+=vertical<0?1:-1;init();return true;
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta) {
        CompassButton.panel(g,left,top,w,h);
        g.item((view==View.TRACKER?Items.CLOCK:view==View.HISTORY?Items.BOOK:
                view==View.BAG?Items.CHEST:Items.COMPASS).getDefaultInstance(),left+1,top+1);
        if (view==View.TRACKER) drawTracker(g,mx,my);
        if (view==View.HISTORY || route!=null && (view==View.SPOTS || view==View.LOOT || view==View.BAG)) {
            for (int i=0;i<rows;i++) {
                if (view==View.HISTORY && page*rows+i>=historyRows.size()) break;
                int row=top+81+i*21;
                CompassButton.slot(g,left,row,w,18);
                if (i<itemTips.size()) itemTips.get(i).draw(g,left+4,row+1,w-5,net.minecraft.util.Util.getMillis());
            }
        }
        for (var l:labels) g.text(font,l.text(),left+l.x(),top+l.y(),l.color(),true);
        if (view==View.SPOT && h>=210) g.centeredText(font,trigger.hint,width/2,top+157,MUTED);
        if (!error.isBlank()) g.centeredText(font,error,width/2,top+h-35,RED);
        if (mod.saveFailed()) g.centeredText(font,"Save failed!",width/2,top+3,RED);
        hoverDetail=null;
        super.extractRenderState(g,mx,my,delta);
        if (view==View.PLAYER && hoverDetail!=null) {
            g.centeredText(font,fit(hoverDetail,w-4),width/2,top+h-68,hoverColor);
        }
        int offset=my-top-81;
        if (mx>=left && mx<left+w && offset>=0 && offset/21<itemTips.size() && offset%21<18)
            itemTips.get(offset/21).tooltip(g,mx,my);
    }
}

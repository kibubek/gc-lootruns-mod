package cz.lootcompass;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

final class SharingScreen extends Screen {
    private static final int WHITE=0xffffffff,MUTED=0xffbbbbbb,OK=0xff88dd88,ERROR=0xffff7777;
    private final LootCompass mod;
    private final Screen previous;
    private final boolean first;
    private boolean automatic,failed,manual,muted,anonymous,shareDrops,shareContents,verbose;
    private int x,y,w;
    private CompassButton auto,ask,reports,fanfare,privacy,details,containers,logging;

    SharingScreen(LootCompass mod,Screen previous,boolean first) {
        super(Component.literal(first?"Loot Compass • GateCraft sharing":"Loot Compass • Settings"));
        this.mod=mod;
        this.previous=previous;
        this.first=first;
        automatic=mod.suggestedSharing();
        anonymous=mod.anonymousSharing();
        shareDrops=mod.shareDrops();
        shareContents=mod.suggestedContents();
        verbose=mod.verboseLogging();
        manual=mod.manualReports();
        muted=mod.muteFanfare();
    }
    private void updateReportOptions() {
        reports.setMessage(Component.literal(manual?"Reports • Manual":"Reports • Safe"));
        reports.setTooltip(Tooltip.create(Component.literal(manual
                ?"Open reports from the chat link or J > History. Click to open automatically when safe."
                :"Reports open automatically when combat has ended and nearby threats are gone. Click for manual mode.")));
        fanfare.setMessage(Component.literal(muted?"Fanfare • Off":"Fanfare • On"));
        fanfare.setTooltip(Tooltip.create(Component.literal(
                "Play a short victory tune when a successful report opens automatically. Manual reports and History are silent.")));
    }
    private void select(boolean value) {
        automatic=value;
        auto.choose(value);
        ask.choose(!value);
    }
    @Override protected void init() {
        clearWidgets();
        w=Math.min(width-32,342);
        x=(width-w)/2;
        y=(height-216)/2;
        if (!first) {
            reports=addRenderableWidget(new CompassButton("",x+w-184,y+4,96,20,()->{
                manual=!manual;
                updateReportOptions();
            }));
            fanfare=addRenderableWidget(new CompassButton("",x+w-84,y+4,80,20,()->{
                muted=!muted;
                updateReportOptions();
            }));
            updateReportOptions();
        }
        int half=(w-12)/2;
        auto=addRenderableWidget(new CompassButton("Automatic",x+4,y+108,half,20,()->select(true)));
        ask=addRenderableWidget(new CompassButton("Ask each run",x+w-4-half,y+108,half,20,()->select(false)));
        var runInfo=Tooltip.create(Component.literal("Also applies to Wither Boss pickups. In Ask each run mode, open Boss loot to share manually. Regular timers use spot numbers, pickup times and misses."));
        auto.setTooltip(runInfo);
        ask.setTooltip(runInfo);
        select(automatic);
        privacy=addRenderableWidget(new CompassButton("Share anonymously",x+4,y+131,half,20,()->{
            anonymous=!anonymous;
            privacy.choose(anonymous);
        }));
        privacy.choose(anonymous);
        privacy.setTooltip(Tooltip.create(Component.literal(
                "The tracker still verifies your account. Your public name becomes Anonymous and you skip the player leaderboard. Earlier shares stay unchanged.")));
        details=addRenderableWidget(new CompassButton("Share loot details",x+w-4-half,y+131,half,20,()->{
            shareDrops=!shareDrops;
            details.choose(shareDrops);
        }));
        details.choose(shareDrops);
        details.setTooltip(Tooltip.create(Component.literal(
                "Share item names, colors and quantities on regular runs and Boss Loot, including anonymous runs. When off, Boss Loot shows only totals. Custom names may identify you.")));
        containers=addRenderableWidget(new CompassButton("Share chest stats",x+4,y+154,first?w-8:half,20,()->{
            shareContents=!shareContents;
            containers.choose(shareContents);
        }));
        containers.choose(shareContents);
        containers.setTooltip(Tooltip.create(Component.literal(
                "Share item names, colors and counts per chest or barrel with public runs and partial timers. Also publish remaining items at the Christmas Tree automatically, even outside runs. Chest stats omit your nickname. Custom names may identify you.")));
        if (!first) {
            logging=addRenderableWidget(new CompassButton("Verbose logging",x+w-4-half,y+154,half,20,()->{
                verbose=!verbose;
                logging.choose(verbose);
            }));
            logging.choose(verbose);
            logging.setTooltip(Tooltip.create(Component.literal(
                    "Log scans, boss bars, runs, rooms, pickups and uploads to the console and logs/latest.log. Stays on this computer.")));
        }
        int actionWidth=first?half:(w-16)/3;
        if (!first) {
            var edit=addRenderableWidget(new CompassButton("Edit HUD",x+4,y+192,actionWidth,20,
                    ()->minecraft.gui.setScreen(new HudEditorScreen(mod,this))));
            edit.setTooltip(Tooltip.create(Component.literal(
                    "Move and resize Loot Compass panels over the game. Your HUD layout saves separately.")));
        }
        int cancelX=first?x+4:x+(w-actionWidth)/2;
        var cancel=addRenderableWidget(new CompassButton(first?"Decide later":"Cancel",cancelX,y+192,actionWidth,20,this::onClose));
        if (first) cancel.setTooltip(Tooltip.create(Component.literal(
                "Keep current run and loot choices. Dungeon and Snowy Land sightings continue. Review choices in J > Settings.")));
        addRenderableWidget(new CompassButton("Save choice",x+w-4-actionWidth,y+192,actionWidth,20,()->{
            if (mod.chooseSharing(automatic,manual,muted,anonymous,shareDrops,shareContents,verbose)) onClose();
            else failed=true;
        }));
    }
    @Override public boolean isPauseScreen() {return false;}
    @Override public void onClose() {minecraft.gui.setScreen(previous);}
    private void row(GuiGraphicsExtractor g,int offset,String text,int color) {
        g.text(font,text,x+9,y+offset,color,true);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta) {
        g.fill(0,0,width,height,0x99000000);
        CompassButton.panel(g,x,y,w,216);
        // Item components are not bound yet when setup opens on the title screen.
        int titleX=minecraft.level==null?x+6:x+26;
        if (minecraft.level!=null) g.item(Items.COMPASS.getDefaultInstance(),x+5,y+6);
        g.text(font,first?"GateCraft sharing":"Settings",titleX,y+4,WHITE,true);
        String alias=mod.publicAlias();
        int space=first?w-32:w-214;
        String identity=alias.isEmpty()?"Offline":alias;
        if (font.width(identity)>space) identity=font.plainSubstrByWidth(identity,space-font.width("..."))+"...";
        g.text(font,identity,titleX,y+16,alias.isEmpty()?MUTED:OK,true);
        CompassButton.slot(g,x+4,y+29,w-8,62);
        row(g,34,"On GateCraft, Loot Compass always shares",WHITE);
        row(g,45,"dungeon sightings and Snowy Land event updates.",WHITE);
        row(g,56,"The tracker verifies your Minecraft account.",WHITE);
        row(g,67,"Sightings and starts outside Chaosphere",MUTED);
        row(g,78,"are public without your name.",MUTED);
        String who=anonymous?"Anonymous": "Your name";
        row(g,96,"Public runs • "+who+(automatic?" • Automatic":" • Ask each run"),WHITE);
        row(g,179,failed?"Save failed. Try again.":"Runs include dungeon, times, counts and warnings.",failed?ERROR:MUTED);
        super.extractRenderState(g,mx,my,delta);
    }
}

package cz.lootcompass;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import cz.lootcompass.CompassButton.Tone;

final class SharingScreen extends Screen {
    private static final int MINT=0xff72f1c8,GOLD=0xffffd177,WHITE=0xffeef4ff,MUTED=0xffb7c8db;
    private final LootCompass mod;
    private final Screen previous;
    private final boolean first;
    private boolean automatic,failed,manual,muted,anonymous,shareDrops,shareContents,shareObservations;
    private int x,y,w;
    private CompassButton auto,ask,reports,fanfare,privacy,details,containers,observations;

    SharingScreen(LootCompass mod,Screen previous,boolean first) {
        super(Component.literal(first?"Loot Compass • GateCraft sharing":"Loot Compass • Settings"));
        this.mod=mod;
        this.previous=previous;
        this.first=first;
        automatic=mod.suggestedSharing();
        anonymous=mod.anonymousSharing();
        shareDrops=mod.shareDrops();
        shareContents=mod.suggestedContents();
        shareObservations=mod.suggestedObservations();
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
        w=Math.min(width-24,342);
        x=(width-w)/2;
        y=(height-224)/2;
        if (!first) {
            reports=addRenderableWidget(new CompassButton("",x+w-188,y+7,96,22,()->{
                manual=!manual;
                updateReportOptions();
            },Tone.MINT));
            fanfare=addRenderableWidget(new CompassButton("",x+w-88,y+7,78,22,()->{
                muted=!muted;
                updateReportOptions();
            },Tone.GOLD));
            updateReportOptions();
        }
        int half=(w-30)/2;
        auto=addRenderableWidget(new CompassButton("Automatic",x+12,y+64,half,20,()->select(true)));
        ask=addRenderableWidget(new CompassButton("Ask each run",x+w-12-half,y+64,half,20,()->select(false)));
        select(automatic);
        privacy=addRenderableWidget(new CompassButton("Share anonymously",x+12,y+88,half,21,()->{
            anonymous=!anonymous;
            privacy.choose(anonymous);
        }));
        privacy.choose(anonymous);
        privacy.setTooltip(Tooltip.create(Component.literal(
                "The tracker still verifies your account. Your public name becomes Anonymous and you skip the player leaderboard. Earlier shares stay unchanged.")));
        details=addRenderableWidget(new CompassButton("Share loot details",x+w-12-half,y+88,half,21,()->{
            shareDrops=!shareDrops;
            details.choose(shareDrops);
        }));
        details.choose(shareDrops);
        details.setTooltip(Tooltip.create(Component.literal(
                "Publish item names, colors, quantities and spot numbers with named or anonymous runs. Custom names may identify you. Your inventory, item models and coordinates stay local.")));
        containers=addRenderableWidget(new CompassButton("Share chest stats",x+12,y+112,half,20,()->{
            shareContents=!shareContents;
            containers.choose(shareContents);
        }));
        containers.choose(shareContents);
        containers.setTooltip(Tooltip.create(Component.literal(
                "Contribute item names, colors, opening and remaining counts and preset spot numbers for chests and barrels. Sent with shared runs and automatically with partial timers. Public totals omit your nickname. Custom names may identify you.")));
        observations=addRenderableWidget(new CompassButton("Share observations",x+w-12-half,y+112,half,20,()->{
            shareObservations=!shareObservations;
            observations.choose(shareObservations);
        }));
        observations.choose(shareObservations);
        observations.setTooltip(Tooltip.create(Component.literal(
                "Automatically share Blazing Bridges block states and Wither Dungeon gate, lever and boss status, even outside runs. The tracker verifies your account and publishes the dungeon, marker, status and time without your name. Coordinates and chat stay local.")));
        var cancel=addRenderableWidget(new CompassButton(first?"Decide later":"Cancel",x+12,y+192,half,21,this::onClose));
        if (first) cancel.setTooltip(Tooltip.create(Component.literal("Keep existing choices. New sharing options stay off until you save. Review later in J > Settings.")));
        addRenderableWidget(new CompassButton("Save choice",x+w-12-half,y+192,half,21,()->{
            if (mod.chooseSharing(automatic,manual,muted,anonymous,shareDrops,shareContents,shareObservations)) onClose();
            else failed=true;
        },Tone.GOLD));
    }
    @Override public boolean isPauseScreen() {return false;}
    @Override public void onClose() {minecraft.gui.setScreen(previous);}
    private void row(GuiGraphicsExtractor g,int offset,String text,int color) {
        g.text(font,text,x+14,y+offset,color,false);
    }
    // A brass compass with a split needle, drawn on the same pixel grid as the frame.
    private void compass(GuiGraphicsExtractor g,int cx,int cy) {
        for (int d=-10;d<=10;d++) {
            int r=Math.min(10,15-Math.abs(d));
            g.fill(cx-r,cy+d,cx+r+1,cy+d+1,d<0?GOLD:0xffb57937);
            if (Math.abs(d)<9) g.fill(cx-r+2,cy+d,cx+r-1,cy+d+1,0xff0a1726);
        }
        for (int d=0;d<6;d++) {
            int r=(5-d)/2;
            g.fill(cx+d-r,cy-d-r,cx+d+r+1,cy-d+r+1,MINT);
            g.fill(cx-d-r,cy+d-r,cx-d+r+1,cy+d+r+1,0xffdf8d53);
        }
        g.fill(cx-1,cy-1,cx+2,cy+2,0xfffff1c4);
    }
    private void heading(GuiGraphicsExtractor g,int offset,String title,int color) {
        row(g,offset,title,color);
        int end=x+w-16,mid=y+offset+4;
        g.fill(x+font.width(title)+21,mid,end,mid+1,0xff3d5369);
        g.fill(end-1,mid-1,end+2,mid+2,color);
    }
    private static void corner(GuiGraphicsExtractor g,int x,int y) {
        g.fill(x,y,x+7,y+5,GOLD);
        g.fill(x+2,y+1,x+5,y+4,0xff764425);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta) {
        g.fill(0,0,width,height,0x99050d18);
        g.fill(x-4,y-4,x+w+4,y+228,0xff080e16);
        g.fill(x-2,y-2,x+w+2,y+226,0xff916338);
        g.fillGradient(x,y,x+w,y+224,0xff172638,0xff101c2c);
        g.fillGradient(x,y,x+w,y+36,0xff263d50,0xff1a3043);
        g.fill(x,y+36,x+w,y+37,0xff475e6c);
        g.fill(x,y+182,x+w,y+224,0xff0d1826);
        corner(g,x-2,y-2);
        corner(g,x+w-5,y-2);
        corner(g,x-2,y+221);
        corner(g,x+w-5,y+221);
        compass(g,x+21,y+18);
        String alias=mod.publicAlias();
        String identity=alias.isEmpty()?"Offline":alias;
        if (first) {
            g.text(font,"GateCraft sharing",x+40,y+8,GOLD,false);
            g.text(font,"gatecraft.chillenzie.cz",x+40,y+21,MUTED,false);
            g.text(font,identity,x+w-14-font.width(identity),y+8,alias.isEmpty()?MUTED:MINT,false);
            String shortcut="J > Settings";
            g.text(font,shortcut,x+w-14-font.width(shortcut),y+21,MUTED,false);
        } else {
            g.text(font,"Settings",x+40,y+8,GOLD,false);
            int space=w-234;
            if (font.width(identity)>space) identity=font.plainSubstrByWidth(identity,space-font.width("..."))+"...";
            g.text(font,identity,x+40,y+21,alias.isEmpty()?MUTED:MINT,false);
        }
        heading(g,42,"Public runs",MINT);
        String what=anonymous?" as Anonymous.":" with your name.";
        row(g,53,failed?"Save failed. Try again.":(automatic?"Auto-share":"Confirm")+" time and item count"+what,
                failed?0xffff887a:WHITE);
        row(g,137,shareObservations?"Auto-share unnamed block & boss data outside runs."
                :"Block and boss observations stay local.",shareObservations?MINT:MUTED);
        row(g,148,"Both send run ID, dungeon, start, end and warnings.",WHITE);
        row(g,159,"Timers use spot numbers, pickup times and misses.",WHITE);
        row(g,170,"Inferno and Mining starts are public and unnamed.",GOLD);
        row(g,181,alias.isEmpty()?"Sign in to Minecraft to share runs.":"Minecraft name and UUID verify your account.",MUTED);
        super.extractRenderState(g,mx,my,delta);
    }
}

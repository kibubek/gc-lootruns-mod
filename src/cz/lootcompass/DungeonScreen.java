package cz.lootcompass;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Combines fresh local and tracker sightings without changing run selection. */
final class DungeonScreen extends Screen {
    private static final int GOLD=0xffffd177,MINT=0xff72f1c8,INK=0xffeef4ff,MUTED=0xffa3b7d0,RED=0xffff9783;
    private final LootCompass mod;
    private final Screen parent;
    private int x,y,w;
    private CompassButton verbose;

    DungeonScreen(LootCompass mod,Screen parent) {
        super(Component.literal("Dungeon status"));
        this.mod=mod;
        this.parent=parent;
    }
    @Override public boolean isPauseScreen() {return false;}
    @Override public void onClose() {minecraft.gui.setScreen(parent);}
    @Override protected void init() {
        w=Math.min(width-26,346);
        x=(width-w)/2;
        y=(height-212)/2;
        verbose=addRenderableWidget(new CompassButton("Verbose logging",x,y+193,112,19,()->{
            mod.toggleVerboseLogging();
            verbose.choose(mod.verboseLogging());
        }));
        verbose.choose(mod.verboseLogging());
        verbose.setTooltip(Tooltip.create(Component.literal(
                "Write each Inferno scan, tracker check and upload result to the Minecraft console and logs/latest.log. Local only.")));
        addRenderableWidget(new CompassButton("Back",x+w-50,y+193,50,19,this::onClose,CompassButton.Tone.GOLD));
    }
    private void label(GuiGraphicsExtractor g,int dx,int dy,String text,int color) {
        g.text(font,text,x+dx,y+dy,color,false);
    }
    private void right(GuiGraphicsExtractor g,int edge,int dy,String text,int color) {
        label(g,edge-font.width(text),dy,text,color);
    }
    private void tile(GuiGraphicsExtractor g,int left,int top,int size,String name,String value) {
        int color=stateColor(value);
        int start=x+left,end=start+size-1;
        g.fill(start,y+top,end,y+top+15,value==null?0xff26364a:color==MINT?0xff164940:0xff4b3036);
        g.fill(start,y+top+14,end,y+top+15,color);
        label(g,left+(size-font.width(name))/2,top+3,name,color);
    }
    private static int stateColor(String value) {
        if (value==null) return MUTED;
        return switch (value) {
            case "off","bedrock","closed","dead" -> RED;
            default -> MINT;
        };
    }
    private static String display(String value) {
        return value==null?"Unknown":Character.toUpperCase(value.charAt(0))+value.substring(1);
    }
    private void mob(GuiGraphicsExtractor g,int left,int edge,String name,String value) {
        label(g,left,89,name,INK);
        right(g,edge,89,display(value),stateColor(value));
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta) {
        CompassButton.panel(g,x,y,w,212);
        label(g,2,2,"DUNGEON STATUS",GOLD);
        right(g,w-2,2,mod.liveObservations()?"Local + community":"Local sightings",MUTED);
        var b=mod.dungeonStatus(FieldNotes.BRIDGES);
        int available=b.count("glowstone"),taken=b.count("bedrock");
        label(g,2,21,"Blazing Bridges",GOLD);
        right(g,w-2,21,available+taken==0?"No recent scan":available+"/20 glowstone ("+(available*5)+"%)",available>0?MINT:MUTED);
        int step=w/20;
        for (int i=1;i<=20;i++) tile(g,(w-step*20)/2+(i-1)*step,35,step,String.valueOf(i),b.value("g"+i));
        label(g,2,55,available+" glowstone",MINT);
        label(g,w/2-29,55,taken+" bedrock",RED);
        right(g,w-2,55,(20-taken-available)+" unknown",MUTED);
        g.fill(x,y+68,x+w,y+69,0xff435972);

        var d=mod.dungeonStatus(FieldNotes.WITHER);
        label(g,2,74,"Wither Dungeon",GOLD);
        String entry=d.value("entryCount");
        right(g,w-2,74,entry==null?"Entry bosses":entry+"/2 entry bosses defeated",MUTED);
        mob(g,2,w/2-10,"Witherflame",d.value("witherflame"));
        mob(g,w/2+10,w-2,"Lavafang",d.value("lavafang"));
        label(g,2,103,"First gate",INK);
        right(g,w/2-10,103,display(d.value("gate")),stateColor(d.value("gate")));
        label(g,w/2+10,103,"Levers",INK);
        right(g,w-2,103,d.levers(),GOLD);
        String leverHint=null;
        for (int i=1;i<=4;i++) {
            var v=d.value("lever"+i);
            int dx=(i-1)*(w/4);
            tile(g,dx,116,w/4,i+"  "+(v==null?"?":display(v)),v);
            if (mx>=x+dx && mx<x+dx+w/4 && my>=y+116 && my<y+131) {
                var pos=mod.scout.leverPosition(i);
                leverHint=pos==null?"Lever "+i+"  •  Search near 268, 38, 287":"Lever "+i+"  •  "+pos.toShortString();
            }
        }
        label(g,2,137,"Arena barrier",INK);
        right(g,w/2-10,137,display(d.value("arenaGate")),stateColor(d.value("arenaGate")));
        label(g,w/2+10,137,"Loot gate",INK);
        right(g,w-2,137,display(d.value("finalGate")),stateColor(d.value("finalGate")));
        String boss=d.value("boss");
        label(g,2,153,"Wither Boss",GOLD);
        long seconds=d.bossReady()==null?0:(d.bossReady()-System.currentTimeMillis()+999)/1000;
        right(g,w-2,153,seconds>0?"Est. "+Community.resetLabel(seconds):display(boss),seconds>0?GOLD:stateColor(boss));
        String hint=seconds>0?"Four hours from the observed kill. Chest timers differ.":
                FieldNotes.living(boss)?"A player recently saw the boss.":
                "open".equals(d.value("finalGate"))?"Loot gate open. Time of defeat unknown.":
                "4/4".equals(d.levers())?"Four levers active. Boss sighting unconfirmed.":
                "open".equals(d.value("gate"))?"Gate open. Check the levers before entering.":
                "closed".equals(d.value("gate"))?"Defeat both entry bosses to open the gate.":
                "Missing sightings stay unknown.";
        label(g,2,171,font.plainSubstrByWidth(leverHint==null?hint:leverHint,w-4),leverHint==null?MUTED:GOLD);
        g.fill(x,y+187,x+w,y+188,0xff435972);
        var reward=mod.scout.bossChest();
        String info=reward==null?"Blocks 5m • Mobs 45s":"Boss chest "+reward.toShortString();
        if (font.width(info)>w-170) info=reward==null?"5m • 45s":"Chest "+reward.toShortString();
        label(g,112+(w-162-font.width(info))/2,198,info,reward==null?MUTED:GOLD);
        super.extractRenderState(g,mx,my,delta);
    }
}

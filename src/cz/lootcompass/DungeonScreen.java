package cz.lootcompass;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Combines fresh local and tracker sightings without changing run selection. */
final class DungeonScreen extends Screen {
    private static final int GOLD=0xffffd177,MINT=0xff72f1c8,INK=0xffeef4ff,MUTED=0xffa3b7d0,RED=0xffff9783;
    private final LootCompass mod;
    private final Screen parent;
    private int x,y,w;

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
        addRenderableWidget(new CompassButton("Back",x+w-70,y+193,70,19,this::onClose,CompassButton.Tone.GOLD));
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
        label(g,left,102,name,INK);
        right(g,edge,102,display(value),stateColor(value));
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta) {
        CompassButton.panel(g,x,y,w,212);
        label(g,2,2,"DUNGEON STATUS",GOLD);
        right(g,w-2,2,mod.liveObservations()?"Local + community":"Local sightings",MUTED);
        var b=mod.dungeonStatus(FieldNotes.BRIDGES);
        int available=b.count("glowstone"),taken=b.count("bedrock");
        label(g,2,23,"Blazing Bridges",GOLD);
        right(g,w-2,23,available+taken==0?"No recent scan":available+"/20 glowstone ("+(available*5)+"%)",available>0?MINT:MUTED);
        int step=w/20;
        for (int i=1;i<=20;i++) tile(g,(w-step*20)/2+(i-1)*step,38,step,String.valueOf(i),b.value("g"+i));
        label(g,2,60,available+" glowstone",MINT);
        label(g,w/2-29,60,taken+" bedrock",RED);
        right(g,w-2,60,(20-taken-available)+" unknown",MUTED);
        g.fill(x,y+76,x+w,y+77,0xff435972);

        var d=mod.dungeonStatus(FieldNotes.WITHER);
        label(g,2,84,"Wither Dungeon",GOLD);
        String entry=d.value("entryCount");
        right(g,w-2,84,entry==null?"Entry bosses":entry+"/2 entry bosses defeated",MUTED);
        mob(g,2,w/2-10,"Witherflame",d.value("witherflame"));
        mob(g,w/2+10,w-2,"Lavafang",d.value("lavafang"));
        label(g,2,119,"First gate",INK);
        right(g,w/2-10,119,display(d.value("gate")),stateColor(d.value("gate")));
        label(g,w/2+10,119,"Levers",INK);
        right(g,w-2,119,d.levers(),GOLD);
        for (int i=1;i<=4;i++) {
            var v=d.value("lever"+i);
            tile(g,(i-1)*(w/4),133,w/4,i+"  "+(v==null?"?":display(v)),v);
        }
        String boss=d.value("boss");
        label(g,2,157,"Wither Boss",GOLD);
        long seconds=d.bossReady()==null?0:(d.bossReady()-System.currentTimeMillis()+999)/1000;
        right(g,w-2,157,seconds>0?"Est. "+Community.resetLabel(seconds):display(boss),seconds>0?GOLD:stateColor(boss));
        String hint=seconds>0?"Four hours from the observed kill. Chest timers differ.":
                "alive".equals(boss)?"A player recently saw the boss.":
                "4/4".equals(d.levers())?"Four levers active. Boss sighting unconfirmed.":
                "open".equals(d.value("gate"))?"Gate open. Check the levers before entering.":
                "closed".equals(d.value("gate"))?"Defeat both entry bosses to open the gate.":
                "Missing sightings stay unknown.";
        label(g,2,173,font.plainSubstrByWidth(hint,w-4),MUTED);
        g.fill(x,y+187,x+w,y+188,0xff435972);
        label(g,2,198,"Blocks 5 min  •  Live mobs 45 sec",MUTED);
        super.extractRenderState(g,mx,my,delta);
    }
}

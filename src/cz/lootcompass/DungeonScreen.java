package cz.lootcompass;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Read-only detail tabs. Switching tabs never changes the active run. */
final class DungeonScreen extends Screen {
    private static final int WHITE=0xffffffff,GRAY=0xffbbbbbb,GOLD=0xffffcc66,GREEN=0xff55ff55,RED=0xffff5555;
    private static final int HEIGHT=226;
    private final LootCompass mod;
    private final Screen parent;
    private final ItemStack glowstone=new ItemStack(Items.GLOWSTONE),bedrock=new ItemStack(Items.BEDROCK);
    private final ItemStack chest=new ItemStack(Items.CHEST),skull=new ItemStack(Items.WITHER_SKELETON_SKULL);
    private int x,y,w;
    private boolean bridges;
    private CompassButton witherTab,bridgesTab,bossLoot;
    private Community.Availability status;
    private FieldNotes.View notes;
    private int refreshTicks;

    DungeonScreen(LootCompass mod,Screen parent) {
        this(mod,parent,FieldNotes.WITHER);
    }
    DungeonScreen(LootCompass mod,Screen parent,String routeId) {
        super(Component.literal("Dungeon status"));
        this.mod=mod;
        this.parent=parent;
        bridges=FieldNotes.BRIDGES.equals(routeId);
    }
    @Override public boolean isPauseScreen() {return false;}
    @Override public void onClose() {minecraft.gui.setScreen(parent);}
    @Override protected void init() {
        w=Math.min(width-32,356);
        x=(width-w)/2;
        y=(height-HEIGHT)/2;
        witherTab=addRenderableWidget(new CompassButton("Wither Dungeon",x,y,w/2-2,20,()->select(false)));
        bridgesTab=addRenderableWidget(new CompassButton("Blazing Bridges",x+w/2+2,y,w-w/2-2,20,()->select(true)));
        var records=mod.bossHistory();
        bossLoot=addRenderableWidget(new CompassButton("Boss loot",x,y+HEIGHT-20,78,20,()->{
            if (!records.isEmpty()) minecraft.gui.setScreen(new BossLootScreen(mod,this,records,0));
        }));
        bossLoot.active=!records.isEmpty();
        bossLoot.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
                records.isEmpty()?"Collect an item from the boss chest to start your local history.":"Browse loot from the last ten boss chests.")));
        select(bridges);
        addRenderableWidget(new CompassButton("Back",x+w-64,y+HEIGHT-20,64,20,this::onClose));
    }
    private void select(boolean showBridges) {
        bridges=showBridges;
        witherTab.active=bridges;
        bossLoot.visible=!bridges;
        bridgesTab.active=!bridges;
        refreshStatus();
    }
    private void refreshStatus() {
        notes=mod.dungeonStatus(bridges?FieldNotes.BRIDGES:FieldNotes.WITHER);
        status=mod.allRouteStatuses().get(bridges?"Blazing Bridges":"Wither Dungeon");
        refreshTicks=20;
    }
    @Override public void tick() {
        super.tick();
        if (--refreshTicks<=0) refreshStatus();
    }
    private void label(GuiGraphicsExtractor g,int dx,int dy,String text,int color) {
        g.text(font,text,x+dx,y+dy,color,true);
    }
    private void right(GuiGraphicsExtractor g,int edge,int dy,String text,int color) {
        label(g,edge-font.width(text),dy,text,color);
    }
    private boolean hovered(int mx,int my,int left,int top,int width,int height) {
        return mx>=x+left && mx<x+left+width && my>=y+top && my<y+top+height;
    }
    private static int stateColor(String value) {
        if (value==null) return GRAY;
        return switch (value) {
            case "off","bedrock","closed","dead" -> RED;
            case "on","glowstone","open","alive","enraged","furious" -> GREEN;
            default -> GRAY;
        };
    }
    private String state(String key) {
        return SightingText.display(notes.seen(key))+(notes.historical(key)?"*":"");
    }
    private int color(String key) {
        return notes.historical(key)?GRAY:stateColor(notes.value(key));
    }
    private void tooltip(GuiGraphicsExtractor g,int mx,int my,String... keys) {
        StringBuilder text=new StringBuilder();
        long now=System.currentTimeMillis();
        for (String key:keys) {
            var r=notes.history().get(key);
            if (r==null) continue;
            if (!text.isEmpty()) text.append("\n");
            text.append(SightingText.label(key,r.value())).append("\n")
                    .append(notes.historical(key)?"Last seen ":"Live · ").append(SightingText.when(r.at(),now));
            String change=SightingText.change(notes,key,now);
            if (!change.isEmpty()) text.append("\n").append(change);
        }
        if (!text.isEmpty()) g.setTooltipForNextFrame(font.split(Component.literal(text.toString()),w-44),mx,my);
    }
    private void pair(GuiGraphicsExtractor g,int top,String left,String a,String right,String b,int mx,int my) {
        label(g,2,top,left,WHITE);
        right(g,w/2-8,top,state(a),color(a));
        label(g,w/2+8,top,right,WHITE);
        right(g,w-2,top,state(b),color(b));
        if (hovered(mx,my,0,top-2,w,12)) tooltip(g,mx,my,mx<x+w/2?a:b);
    }
    private void wither(GuiGraphicsExtractor g,int mx,int my) {
        long now=System.currentTimeMillis();
        String entry=notes.seen("entryCount");
        label(g,2,44,"1. Defeat both entry bosses",WHITE);
        right(g,w-2,44,(entry==null?"?":entry)+"/2"+(notes.historical("entryCount")?"*":"")+"  Gate: "+state("gate"),color("gate"));
        if (hovered(mx,my,0,42,w,13)) tooltip(g,mx,my,"gate","entryCount");
        pair(g,58,"Witherflame","witherflame","Lavafang","lavafang",mx,my);

        label(g,2,74,"2. Activate all four levers",WHITE);
        String tally=notes.levers();
        if ("?/4".equals(tally) && notes.historical("leverCount")) tally=notes.seen("leverCount")+"/4*";
        right(g,w-2,74,tally,GRAY);
        if (hovered(mx,my,0,72,w,13)) tooltip(g,mx,my,"leverCount");
        String hint=SightingText.change(notes,"gate",now);
        if (hint.isEmpty()) hint="Hover over a lever for its coordinates.";
        for (int i=1;i<=4;i++) {
            int left=(i-1)*w/4,size=i*w/4-left-1;
            String key="lever"+i;
            String text=i+"  "+(notes.seen(key)==null?"?":state(key));
            CompassButton.slot(g,x+left,y+86,size,19);
            label(g,left+(size-font.width(text))/2,92,text,color(key));
            if (hovered(mx,my,left,86,size,19)) {
                var pos=mod.scout.leverPosition(i);
                hint="Lever "+i+"  "+(pos==null?"Search near 268, 38, 287":pos.toShortString());
                tooltip(g,mx,my,key);
            }
        }
        label(g,2,109,hint,GRAY);

        g.item(skull,x+1,y+122);
        label(g,21,126,"3. Wither Boss",WHITE);
        String boss=notes.value("boss");
        long seconds=notes.bossReady()==null?0:(notes.bossReady()-now+999)/1000;
        right(g,w-2,126,seconds>0?"Est. "+Community.resetLabel(seconds):state("boss"),seconds>0?GOLD:color("boss"));
        String phase=seconds>0?"4h from defeat. Chests reset separately.":
                notes.historical("boss")?"Last seen "+SightingText.when(notes.history().get("boss").at(),now):
                "dead".equals(boss)?"Defeated. Reset time unknown.":
                "open".equals(notes.value("finalGate")) && boss==null?"Loot gate open. Defeat time unknown.":
                "Phases:  Wither Boss  >  Enraged  >  Furious";
        label(g,2,141,phase,GRAY);
        if (hovered(mx,my,0,121,w,31)) tooltip(g,mx,my,"boss");
        pair(g,155,"Arena barrier","arenaGate","Loot gate","finalGate",mx,my);
        label(g,2,169,"Lava pool: "+state("lava"),"filled".equals(notes.value("lava"))?GOLD:GRAY);
        String pool=SightingText.change(notes,"lava",now);
        if (pool.isEmpty()) pool=notes.seen("lava")==null?DungeonScout.LAVA_POOL.toShortString():
                "Seen "+SightingText.ago(notes.history().get("lava").at(),now);
        right(g,w-2,169,pool,GRAY);
        if (hovered(mx,my,0,167,w,13)) tooltip(g,mx,my,"lava");
        var reward=mod.scout.bossChest();
        g.item(chest,x+1,y+183);
        label(g,21,187,reward==null?"Boss chest: gold pedestal past the loot gate":"Boss chest: "+reward.toShortString(),WHITE);
    }
    private void bridges(GuiGraphicsExtractor g,int mx,int my) {
        long now=System.currentTimeMillis();
        int available=notes.seenCount("glowstone"),taken=notes.seenCount("bedrock");
        label(g,2,46,notes.signals().isEmpty()?"Glowstone spots":notes.count("glowstone")*5+"% fresh glowstone",WHITE);
        right(g,w-2,46,status==null || status.scanAt()==0?"No shared scan":"Web scan "+SightingText.ago(status.scanAt(),now),WHITE);
        String hint="Hover over a spot for its last sighting.";
        for (int i=0;i<20;i++) {
            int col=i%10,left=col*w/10,size=(col+1)*w/10-left-1,top=61+i/10*39;
            String key="g"+(i+1),value=notes.seen(key),number=String.valueOf(i+1);
            CompassButton.slot(g,x+left,y+top,size,36);
            String title=number+(notes.historical(key)?"*":"");
            label(g,left+(size-font.width(title))/2,top+4,title,notes.historical(key)?GRAY:WHITE);
            if (value==null) label(g,left+(size-font.width("?"))/2,top+18,"?",GRAY);
            else {
                g.item("glowstone".equals(value)?glowstone:bedrock,x+left+(size-16)/2,y+top+14);
                g.fill(x+left+3,y+top+31,x+left+size-3,y+top+33,color(key));
            }
            if (hovered(mx,my,left,top,size,36)) {
                hint="Spot "+number+" · "+SightingText.display(value);
                if (value!=null) hint+=" · "+SightingText.when(notes.history().get(key).at(),now);
            }
        }
        label(g,2,145,available+" glowstone",GREEN);
        String rock=taken+" bedrock";
        label(g,(w-font.width(rock))/2,145,rock,RED);
        right(g,w-2,145,(20-taken-available)+" unknown",GRAY);
        label(g,2,163,hint,WHITE);
        String change=SightingText.change(notes,"glowstone",now);
        label(g,2,176,change.isEmpty()?notes.signals().size()+" fresh · 2h history per spot":change,GRAY);
        if (status!=null && !status.report().isEmpty()) label(g,2,189,status.report(),GOLD);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta) {
        CompassButton.panel(g,x,y,w,HEIGHT);
        CompassButton tab=bridges?bridgesTab:witherTab;
        g.fill(tab.getX()+1,y+19,tab.getRight()-1,y+21,GOLD);
        label(g,2,27,mod.liveObservations()?"Local + community":"Local sightings",GRAY);
        right(g,w-2,27,status==null?"No shared timer":status.label(),status!=null && status.label().startsWith("Reset ")?GOLD:GRAY);
        g.fill(x,y+39,x+w,y+40,0xff666666);
        if (bridges) bridges(g,mx,my);
        else wither(g,mx,my);
        g.fill(x,y+HEIGHT-24,x+w,y+HEIGHT-23,0xff666666);
        label(g,bridges?2:85,HEIGHT-14,bridges?"* Last seen · Live for 5 min":"* Last seen · Hover",GRAY);
        super.extractRenderState(g,mx,my,delta);
    }
}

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
    private static String display(String value) {
        return value==null?"Unknown":Character.toUpperCase(value.charAt(0))+value.substring(1);
    }
    private void pair(GuiGraphicsExtractor g,int top,String left,String a,String right,String b) {
        label(g,2,top,left,WHITE);
        right(g,w/2-8,top,display(a),stateColor(a));
        label(g,w/2+8,top,right,WHITE);
        right(g,w-2,top,display(b),stateColor(b));
    }
    private void wither(GuiGraphicsExtractor g,FieldNotes.View d,int mx,int my) {
        String entry=d.value("entryCount"),gate=d.value("gate");
        label(g,2,44,"1. Defeat both entry bosses",WHITE);
        right(g,w-2,44,(entry==null?"?":entry)+"/2   Gate: "+display(gate),stateColor(gate));
        pair(g,58,"Witherflame",d.value("witherflame"),"Lavafang",d.value("lavafang"));

        label(g,2,74,"2. Activate all four levers",WHITE);
        right(g,w-2,74,d.levers(),GRAY);
        String hint="Hover over a lever for its coordinates.";
        for (int i=1;i<=4;i++) {
            int left=(i-1)*w/4,size=i*w/4-left-1;
            String value=d.value("lever"+i);
            String text=i+"  "+(value==null?"?":display(value));
            CompassButton.slot(g,x+left,y+86,size,19);
            label(g,left+(size-font.width(text))/2,92,text,stateColor(value));
            if (hovered(mx,my,left,86,size,19)) {
                var pos=mod.scout.leverPosition(i);
                hint="Lever "+i+"  "+(pos==null?"Search near 268, 38, 287":pos.toShortString());
            }
        }
        label(g,2,109,hint,GRAY);

        g.item(skull,x+1,y+122);
        label(g,21,126,"3. Wither Boss",WHITE);
        String boss=d.value("boss");
        long seconds=d.bossReady()==null?0:(d.bossReady()-System.currentTimeMillis()+999)/1000;
        right(g,w-2,126,seconds>0?"Est. "+Community.resetLabel(seconds):display(boss),seconds>0?GOLD:stateColor(boss));
        String phase=seconds>0?"4h from defeat. Chests reset separately.":
                "dead".equals(boss)?"Defeated. Reset time unknown.":
                "open".equals(d.value("finalGate")) && boss==null?"Loot gate open. Defeat time unknown.":
                "Phases:  Wither Boss  >  Enraged  >  Furious";
        label(g,2,141,phase,GRAY);
        pair(g,155,"Arena barrier",d.value("arenaGate"),"Loot gate",d.value("finalGate"));
        String pool=d.value("lava");
        label(g,2,169,"Lava pool: "+display(pool),"filled".equals(pool)?GOLD:GRAY);
        right(g,w-2,169,"filled".equals(pool)?"Possible encounter reset":DungeonScout.LAVA_POOL.toShortString(),GRAY);
        var reward=mod.scout.bossChest();
        g.item(chest,x+1,y+183);
        label(g,21,187,reward==null?"Boss chest: gold pedestal past the loot gate":"Boss chest: "+reward.toShortString(),WHITE);
    }
    private void bridges(GuiGraphicsExtractor g,FieldNotes.View d,int mx,int my) {
        int available=d.count("glowstone"),taken=d.count("bedrock");
        label(g,2,46,"Glowstone spots",WHITE);
        right(g,w-2,46,available+taken==0?"No recent scan":available+"/20 glowstone ("+(available*5)+"%)",WHITE);
        String hint="Hover over a numbered spot for its status.";
        for (int i=0;i<20;i++) {
            int col=i%10,left=col*w/10,size=(col+1)*w/10-left-1,top=61+i/10*39;
            String value=d.value("g"+(i+1)),number=String.valueOf(i+1);
            CompassButton.slot(g,x+left,y+top,size,36);
            label(g,left+(size-font.width(number))/2,top+4,number,WHITE);
            if (value==null) label(g,left+(size-font.width("?"))/2,top+18,"?",GRAY);
            else {
                g.item("glowstone".equals(value)?glowstone:bedrock,x+left+(size-16)/2,y+top+14);
                g.fill(x+left+3,y+top+31,x+left+size-3,y+top+33,stateColor(value));
            }
            if (hovered(mx,my,left,top,size,36)) hint="Spot "+number+": "+display(value);
        }
        label(g,2,145,available+" glowstone",GREEN);
        String rock=taken+" bedrock";
        label(g,(w-font.width(rock))/2,145,rock,RED);
        right(g,w-2,145,(20-taken-available)+" unknown",GRAY);
        label(g,2,163,hint,WHITE);
        label(g,2,176,"Unknown spots have no recent sighting.",GRAY);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta) {
        CompassButton.panel(g,x,y,w,HEIGHT);
        CompassButton tab=bridges?bridgesTab:witherTab;
        g.fill(tab.getX()+1,y+19,tab.getRight()-1,y+21,GOLD);
        label(g,2,27,mod.liveObservations()?"Local + community":"Local sightings",GRAY);
        right(g,w-2,27,status==null?"No shared timer":status.label(),status!=null && status.label().startsWith("Reset ")?GOLD:GRAY);
        g.fill(x,y+39,x+w,y+40,0xff666666);
        if (bridges) bridges(g,mod.dungeonStatus(FieldNotes.BRIDGES),mx,my);
        else wither(g,mod.dungeonStatus(FieldNotes.WITHER),mx,my);
        g.fill(x,y+HEIGHT-24,x+w,y+HEIGHT-23,0xff666666);
        label(g,bridges?2:85,HEIGHT-14,bridges?"Block sightings last 5 min":"Blocks 5m • Mobs 45s",GRAY);
        super.extractRenderState(g,mx,my,delta);
    }
}

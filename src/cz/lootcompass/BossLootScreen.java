package cz.lootcompass;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

/** Manual review only. The pickup itself never opens a screen. */
final class BossLootScreen extends Screen {
    private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("dd MMM yyyy  HH:mm",Locale.ENGLISH)
            .withZone(ZoneId.systemDefault());
    private record Stack(LootItems.Display item,int count) {}
    private final Screen parent;
    private final LootCompass mod;
    private CompassButton publish;
    private boolean confirming,hasDetails;
    private final List<Book.Report> records;
    private List<Stack> stacks;
    private int index,x,y;
    BossLootScreen(LootCompass mod,Screen parent,List<Book.Report> records,int index) {
        super(Component.literal("Wither Boss"));
        this.mod=mod;
        this.parent=parent;
        this.records=List.copyOf(records);
        this.index=index;
    }
    @Override public boolean isPauseScreen() {return false;}
    @Override public void onClose() {minecraft.gui.setScreen(parent);}
    @Override protected void init() {
        clearWidgets();
        x=(width-240)/2;
        y=(height-210)/2;
        var run=records.get(index);
        hasDetails=Community.canShareDrops(run);
        confirming=false;
        publish=addRenderableWidget(new CompassButton("Share run",x+162,y+166,78,20,()->{
            if (!mod.canShareBoss(run)) return;
            if (confirming) {
                confirming=false;
                mod.shareBoss(run,false);
            } else confirming=true;
            updateShare();
        }));
        updateShare();
        stacks=run.loot().entrySet().stream().map(e->new Stack(LootItems.display(e.getKey(),run.images()),e.getValue()))
                .sorted(Comparator.comparing((Stack s)->s.item.rarity())
                        .thenComparing(Comparator.comparingInt(Stack::count).reversed()).thenComparing(s->s.item.name())).toList();
        addRenderableWidget(new CompassButton("< Newer",x,y+190,74,20,()->{index--;init();})).active=index>0;
        addRenderableWidget(new CompassButton("Older >",x+78,y+190,74,20,()->{index++;init();})).active=index+1<records.size();
        addRenderableWidget(new CompassButton("Back",x+162,y+190,78,20,this::onClose));
    }
    @Override public void tick() {updateShare();}
    private void updateShare() {
        var run=records.get(index);
        var state=run.boss();
        publish.visible=mod.canShareBoss(run);
        if (!publish.visible) confirming=false;
        String text=confirming?"Publish":state!=null && state.error!=null?"Retry":"Share run";
        if (!publish.getMessage().getString().equals(text)) publish.setMessage(Component.literal(text));
        publish.active=publish.visible;
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta) {
        var run=records.get(index);
        CompassButton.panel(g,x,y,240,210);
        g.item(Items.CHEST.getDefaultInstance(),x+2,y+2);
        g.text(font,"Wither Boss",x+23,y+6,0xffffffff,true);
        String date=DATE.format(Instant.ofEpochMilli(run.time()));
        g.text(font,date,x+238-font.width(date),y+6,0xffcccccc,true);
        g.text(font,LootCompass.itemCount(run.loot())+" collected",x+2,y+25,0xffffffff,true);
        String page=(index+1)+" / "+records.size();
        g.text(font,page,x+238-font.width(page),y+25,0xffcccccc,true);
        int rows=stacks.size()<=27?3:6,step=21;
        int top=y+37+(6-rows)*step/2;
        for(int i=0;i<9*rows;i++) {
            int left=x+(240-9*step)/2+i%9*step,row=top+i/9*step;
            CompassButton.slot(g,left,row,step,step);
            if(i>=stacks.size()) continue;
            var stack=stacks.get(i);
            stack.item.draw(g,left+3,row+3,17,net.minecraft.util.Util.getMillis());
            if(stack.count>1) {
                String count=String.valueOf(stack.count);
                g.text(font,count,left+20-font.width(count),row+12,0xffffffff,true);
            }
            if(mx>=left && mx<left+step && my>=row && my<row+step) {
                g.fill(left+1,row+1,left+step-1,row+step-1,0x55ffffff);
                stack.item.tooltip(g,mx,my);
            }
        }
        var state=run.boss();
        String status="Saved on this device";
        String detail="";
        if (state!=null) {
            if (state.shared) {
                status=state.anonymous(false)?"Shared as Anonymous":"Published on Boss Loot";
                detail=state.details(false)?"Item details shared":"Total only";
            } else if (state.busy) status="Sharing…";
            else if (publish.visible) {
                String as=state.anonymous(mod.anonymousSharing())?"Anonymous":mod.publicAlias();
                status=!confirming && state.error!=null?state.error:(confirming?"Publish as ":"Share as ")+as;
                detail=state.details(mod.shareDrops()) && hasDetails?"Item names and counts":"Total only";
            } else if (state.belongsTo(mod.publicAlias()) && System.currentTimeMillis()-run.time()>BossShare.MAX_AGE)
                status="Saved locally • Sharing expired";
        }
        int limit=publish.visible?156:236;
        g.text(font,font.plainSubstrByWidth(status,limit),x+2,y+(detail.isEmpty()?172:166),0xffffffff,true);
        g.text(font,detail,x+2,y+177,0xffbbbbbb,true);
        super.extractRenderState(g,mx,my,delta);
    }
}

package cz.lootcompass;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

/** Read-only chest history. This screen is never opened by the pickup itself. */
final class BossLootScreen extends Screen {
    private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("dd MMM yyyy  HH:mm",Locale.ENGLISH)
            .withZone(ZoneId.systemDefault());
    private record Stack(LootItems.Display item,int count) {}
    private final Screen parent;
    private final List<Book.Report> records;
    private List<Stack> stacks;
    private int index,x,y;
    BossLootScreen(Screen parent,List<Book.Report> records,int index) {
        super(Component.literal("Wither Boss"));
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
        stacks=run.loot().entrySet().stream().map(e->new Stack(LootItems.display(e.getKey(),run.images()),e.getValue()))
                .sorted(Comparator.comparing((Stack s)->s.item.rarity())
                        .thenComparing(Comparator.comparingInt(Stack::count).reversed()).thenComparing(s->s.item.name())).toList();
        addRenderableWidget(new CompassButton("< Newer",x,y+190,74,20,()->{index--;init();})).active=index>0;
        addRenderableWidget(new CompassButton("Older >",x+78,y+190,74,20,()->{index++;init();})).active=index+1<records.size();
        addRenderableWidget(new CompassButton("Back",x+162,y+190,78,20,this::onClose));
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
        int rows=stacks.size()<=27?3:6,step=22;
        int top=y+39+(6-rows)*step/2;
        for(int i=0;i<9*rows;i++) {
            int left=x+21+i%9*step,row=top+i/9*step;
            CompassButton.slot(g,left,row,step,step);
            if(i>=stacks.size()) continue;
            var stack=stacks.get(i);
            stack.item.draw(g,left+3,row+3,17,net.minecraft.util.Util.getMillis());
            if(stack.count>1) {
                String count=String.valueOf(stack.count);
                g.text(font,count,left+20-font.width(count),row+12,0xffffffff,true);
            }
            if(mx>=left && mx<left+step && my>=row && my<row+step) {
                g.fill(left+1,row+1,left+21,row+21,0x55ffffff);
                stack.item.tooltip(g,mx,my);
            }
        }
        g.text(font,"Saved on this device",x+2,y+175,0xffbbbbbb,true);
        super.extractRenderState(g,mx,my,delta);
    }
}

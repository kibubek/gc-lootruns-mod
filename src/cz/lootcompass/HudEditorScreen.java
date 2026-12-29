package cz.lootcompass;

import com.mojang.blaze3d.platform.InputConstants;
import cz.lootcompass.HudLayout.Box;
import cz.lootcompass.HudLayout.Part;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import static cz.lootcompass.HudLayout.Part.*;

final class HudEditorScreen extends Screen {
    private static final int GOLD=0xffffd66b,WHITE=0xffffffff;
    private static final int W=300,H=39;
    private final LootCompass mod;
    private final Screen previous;
    private final Book.Zone zone;
    private HudLayout draft;
    private Part selected;
    private boolean top,preview,dragging,dragMoved,quickPreview,failed;
    private int left,bar;
    private double grabX,grabY;
    private CompassButton selector,split,smaller,larger;

    HudEditorScreen(LootCompass mod,Screen previous) {
        super(Component.literal("Loot Compass • HUD editor"));
        this.mod=mod;
        this.previous=previous;
        zone=mod.zone;
        draft=mod.editHud();
        selected=draft.split?ARROW:RUN;
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void extractBackground(GuiGraphicsExtractor g,int mx,int my,float delta){}
    @Override public void onClose(){minecraft.gui.setScreen(previous);}
    @Override public void tick(){
        if(minecraft.player==null || mod.zone!=zone) minecraft.gui.setScreen(null);
    }
    private CompassButton button(String text,int x,int y,int w,Runnable action,String tip) {
        var b=addRenderableWidget(new CompassButton(text,left+x,bar+y,w,18,action));
        b.setTooltip(Tooltip.create(Component.literal(tip)));
        return b;
    }
    @Override protected void init(){
        clearWidgets();
        dragging=false;
        left=(width-W)/2;
        bar=top?10:height-H-10;
        if(preview)return;
        button("Preview",189,0,49,()->setPreview(true),"Hide tools and keep dragging. Click or press H to return.");
        button("Move bar",240,0,60,()->{top=!top;init();},"Move the controls to the opposite edge. Shortcut: T");
        selector=button("",0,21,72,this::cycle,"Cycle through navigation, active run, quick rooms and recording. Drag each panel or nudge it with arrow keys.");
        split=button("",74,21,40,()->{
            draft.toggleSplit(width,height);
            select(draft.split?ARROW:RUN);
        },"Split the arrow, target and room into independent panels. Group joins them at the arrow.");
        smaller=button("-",116,21,18,()->resizeBy(-10),"Shrink selected panel");
        larger=button("+",169,21,18,()->resizeBy(10),"Enlarge selected panel");
        button("Reset",189,21,36,()->{
            draft=new HudLayout(0);
            select(RUN);
        },"Restore the default layout for all panels. Save to keep it.");
        button("Cancel",227,21,39,this::onClose,"Discard layout changes");
        button("Save",268,21,32,()->{
            if(mod.saveHud(draft))onClose();
            else failed=true;
        },"Save the layout for all worlds on this device");
        select(selected);
    }
    private void setPreview(boolean value){
        preview=value;
        init();
    }
    private boolean runMode(){return !quickPreview && selected!=RECORDING;}
    private void select(Part part){
        selected=part;
        if(part!=STATUS)quickPreview=part==QUICK;
        if(preview)return;
        selector.setMessage(Component.literal(part.label+" >"));
        split.setMessage(Component.literal(draft.split?"Group":"Split"));
        split.active=runMode() && selected!=STATUS;
        smaller.active=draft.percent(part)>HudLayout.MIN;
        larger.active=draft.percent(part)<HudLayout.MAX;
    }
    private void cycle(){
        select(switch(selected){
            case RUN,ROOM -> STATUS;
            case STATUS -> quickPreview?RECORDING:QUICK;
            case QUICK -> RECORDING;
            case RECORDING -> draft.split?ARROW:RUN;
            case ARROW -> TARGET;
            case TARGET -> ROOM;
        });
    }
    private Box box(Part part){return draft.box(part,width,height,HudLayout.ROWS);}
    private Part hit(double x,double y){
        if(box(selected).contains(x,y))return selected;
        if(selected!=RECORDING && box(STATUS).contains(x,y))return STATUS;
        if(quickPreview && box(QUICK).contains(x,y))return QUICK;
        if(runMode() && !draft.split && box(RUN).contains(x,y))return RUN;
        if(runMode() && draft.split){
            if(box(TARGET).contains(x,y))return TARGET;
            if(box(ARROW).contains(x,y))return ARROW;
            if(box(ROOM).contains(x,y))return ROOM;
        }
        return null;
    }
    private void resizeBy(int step){
        draft.resize(selected,width,height,step);
        select(selected);
    }
    private boolean tools(double x,double y){
        return x>=left-9 && x<left+W+9 && y>=bar-9 && y<bar+H+9;
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        if(!preview && tools(e.x(),e.y()))return super.mouseClicked(e,twice);
        var part=hit(e.x(),e.y());
        if(preview && part==null){setPreview(false);return true;}
        if(e.button()!=InputConstants.MOUSE_BUTTON_LEFT || part==null)return false;
        clearFocus();
        select(part);
        var b=box(part);
        grabX=e.x()-b.x();
        grabY=e.y()-b.y();
        dragging=true;
        dragMoved=false;
        return true;
    }
    private void move(int x,int y){
        var old=box(selected);
        if(x==old.x() && y==old.y())return;
        dragMoved=true;
        draft.place(selected,width,height,x,y,draft.percent(selected));
    }
    private void follow(MouseButtonEvent e){
        move((int)Math.round(e.x()-grabX),(int)Math.round(e.y()-grabY));
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){
        if(!dragging || e.button()!=InputConstants.MOUSE_BUTTON_LEFT)return super.mouseDragged(e,dx,dy);
        follow(e);
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent e){
        if(!dragging || e.button()!=InputConstants.MOUSE_BUTTON_LEFT)return super.mouseReleased(e);
        follow(e);
        dragging=false;
        if(preview){
            if(!dragMoved)setPreview(false);
            return true;
        }
        var b=box(selected);
        if(b.overlaps(left-9,bar-9,W+18,H+18) && !b.overlaps(left-9,height-bar-H-9,W+18,H+18)){
            top=!top;
            init();
        }
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        if(dragging || vertical==0)return false;
        var part=!preview && tools(x,y)?null:hit(x,y);
        if(preview && part==null)return false;
        if(part!=null)select(part);
        resizeBy(vertical>0?10:-10);
        return true;
    }
    @Override public boolean keyPressed(KeyEvent key){
        if(preview){
            if(key.isEscape() || key.key()==InputConstants.KEY_H || key.isConfirmation())setPreview(false);
            return true;
        }
        if(key.key()==InputConstants.KEY_H){setPreview(true);return true;}
        if(key.key()==InputConstants.KEY_T){top=!top;init();return true;}
        if(key.isLeft() || key.isRight() || key.isUp() || key.isDown()){
            int step=key.hasShiftDown()?10:1;
            var b=box(selected);
            move(b.x()+(key.isLeft()?-step:key.isRight()?step:0),
                 b.y()+(key.isUp()?-step:key.isDown()?step:0));
            return true;
        }
        if(key.key()==InputConstants.KEY_EQUALS||key.key()==InputConstants.KEY_ADD){resizeBy(10);return true;}
        if(key.key()==InputConstants.KEY_MINUS){resizeBy(-10);return true;}
        return super.keyPressed(key);
    }
    private static void outline(GuiGraphicsExtractor g,Box b,int color){
        int l=b.x(),t=b.y(),r=l+b.w(),end=t+b.h();
        g.fill(l,t,r,t+1,color);
        g.fill(l,end-1,r,end,color);
        g.fill(l,t,l+1,end,color);
        g.fill(r-1,t,r,end,color);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        if(dragging){
            g.fill(width/2,0,width/2+1,height,0x55ffffff);
            g.fill(0,height/2,width,height/2+1,0x55ffffff);
        }
        mod.previewHud(g,draft,quickPreview?QUICK:selected);
        if(preview)return;
        if(!dragging && !tools(mx,my)){
            var hover=hit(mx,my);
            if(hover!=null && hover!=selected)outline(g,box(hover),WHITE);
        }
        outline(g,box(selected),GOLD);
        if(dragging)return;
        CompassButton.panel(g,left,bar,W,H);
        g.text(font,"HUD editor",left+3,bar+5,GOLD,true);
        g.text(font,failed?"Save failed. Try again.":"Drag • Scroll to resize",left+66,bar+5,failed?0xffff7777:WHITE,true);
        g.centeredText(font,draft.percent(selected)+"%",left+151,bar+26,WHITE);
        super.extractRenderState(g,mx,my,delta);
    }
}

package cz.lootcompass;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Use the active resource pack's vanilla buttons, highlight, focus and check marks. */
final class CompassButton extends Button {
    enum Tone { PLAIN, MINT, GOLD, RED }
    private static final Identifier CHECK=Identifier.withDefaultNamespace("widget/checkbox_selected");
    private static final Identifier BOX=Identifier.withDefaultNamespace("widget/checkbox");
    private String option;
    private boolean checked;

    CompassButton(String text,int x,int y,int width,int height,Runnable action) {
        this(text,x,y,width,height,action,Tone.PLAIN);
    }
    CompassButton(String text,int x,int y,int width,int height,Runnable action,Tone tone) {
        super(x,y,width,height,Component.literal(text),_ -> action.run(),DEFAULT_NARRATION);
    }

    // Inventory-style frame with a recessed menu surface.
    static void panel(GuiGraphicsExtractor g,int x,int y,int w,int h) {
        int l=x-9,t=y-9,r=x+w+9,b=y+h+9;
        g.fill(l+2,t,r-2,b,0xff101010);
        g.fill(l,t+2,r,b-2,0xff101010);
        g.fill(l+2,t+1,r-2,b-1,0xffffffff);
        g.fill(l+1,t+2,r-1,b-2,0xffffffff);
        g.fill(l+3,t+3,r-1,b-2,0xff555555);
        g.fill(l+3,t+3,r-2,b-1,0xff555555);
        g.fill(l+3,t+3,r-3,b-3,0xffc6c6c6);
        g.fill(x-4,y-4,x+w+4,y+h+4,0xff555555);
        g.fill(x-3,y-3,x+w+4,y+h+4,0xffeeeeee);
        g.fill(x-3,y-3,x+w+3,y+h+3,0xff323232);
    }
    static void slot(GuiGraphicsExtractor g,int x,int y,int width,int height) {
        g.fill(x,y,x+width,y+height,0xff696969);
        g.fill(x,y,x+width-1,y+height-1,0xff0a0a0a);
        g.fill(x+1,y+1,x+width-1,y+height-1,0xff1c1c1c);
    }
    void choose(boolean selected) {
        if (option==null) option=getMessage().getString();
        checked=selected;
        setMessage(Component.literal((selected?"[x] ":"[ ] ")+option));
    }
    @Override protected void extractContents(GuiGraphicsExtractor g,int mx,int my,float delta) {
        extractDefaultSprite(g);
        if (option==null) {
            extractDefaultLabel(g.textRendererForWidget(this,GuiGraphicsExtractor.HoveredTextEffects.NONE));
            return;
        }
        var font=Minecraft.getInstance().font;
        int left=getX()+(width-font.width(option)-17)/2,cy=getY()+height/2;
        g.blitSprite(RenderPipelines.GUI_TEXTURED,checked?CHECK:BOX,left,cy-7,14,14);
        g.text(font,option,left+17,cy-4,active?0xffffffff:0xffa0a0a0,true);
    }
}

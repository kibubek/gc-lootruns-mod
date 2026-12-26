package cz.lootcompass;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Custom face on the native button, preserving its focus, tooltip and activation behavior. */
final class CompassButton extends Button {
    enum Tone {
        PLAIN(0xff42576f,0xff25374c,0xff1a293c,0xffe6effc),
        MINT(0xff5bdbb7,0xff185950,0xff103f40,0xffb5ffe5),
        GOLD(0xffedb760,0xff815324,0xff573217,0xffffedb6),
        RED(0xffbb6965,0xff653037,0xff422734,0xffffc3ba);
        final int edge,top,base,ink;
        Tone(int edge,int top,int base,int ink) {
            this.edge=edge; this.top=top; this.base=base; this.ink=ink;
        }
    }

    private Tone tone;
    private String option;

    CompassButton(String text,int x,int y,int width,int height,Runnable action) {
        this(text,x,y,width,height,action,Tone.PLAIN);
    }
    CompassButton(String text,int x,int y,int width,int height,Runnable action,Tone tone) {
        super(x,y,width,height,Component.literal(text),_ -> action.run(),DEFAULT_NARRATION);
        this.tone=tone;
    }
    static void panel(GuiGraphicsExtractor g,int x,int y,int w,int h) {
        g.fill(x-10,y-9,x+w+10,y+h+9,0xff080e16);
        g.fill(x-9,y-8,x+w+9,y+h+8,0xff916338);
        g.fillGradient(x-8,y-7,x+w+8,y+h+7,0xff172638,0xff101c2c);
        g.fillGradient(x-8,y-7,x+w+8,y+16,0xff263d50,0xff1a3043);
        for (int dx=x-9;dx<=x+w+3;dx+=w+12) for(int dy=y-8;dy<=y+h+3;dy+=h+11) {
            g.fill(dx,dy,dx+6,dy+5,0xffffd177);
            g.fill(dx+2,dy+1,dx+4,dy+4,0xff764425);
        }
    }
    void choose(boolean selected) {
        if (option==null) option=getMessage().getString();
        tone=selected?Tone.MINT:Tone.PLAIN;
        setMessage(Component.literal((selected?"[x] ":"[ ] ")+option));
    }
    @Override protected void extractContents(GuiGraphicsExtractor g,int mx,int my,float delta) {
        int x=getX(),y=getY(),r=getRight(),b=getBottom();
        boolean hot=active && isHoveredOrFocused();
        int edge=!active?0xff29384b:hot?0xffffdc90:tone.edge;
        g.fill(x+1,y,r-1,b,edge);
        g.fill(x,y+1,r,b-1,edge);
        g.fillGradient(x+1,y+1,r-1,b-1,active?tone.top:0xff162230,active?tone.base:0xff131e2d);
        g.fill(x+1,y+1,r-1,y+2,hot?0x48fff6cc:0x17ffffff);
        g.fill(x+1,b-2,r-1,b-1,0x50000915);
        if (hot) g.fill(x+1,y+1,r-1,b-1,0x16fff9d6);

        var font=Minecraft.getInstance().font;
        String text=option==null?getMessage().getString():option;
        int marker=option==null?0:15;
        int left=x+(width-font.width(text)-marker)/2;
        int cy=y+height/2;
        if (option!=null) {
            g.fill(left,cy-4,left+9,cy+5,tone==Tone.MINT?0xff76f6cd:0xff889fb9);
            g.fill(left+1,cy-3,left+8,cy+4,0xff102130);
            if (tone==Tone.MINT) {
                for (int i=0;i<3;i++) g.fill(left+1+i,cy+i-1,left+2+i,cy+i+1,0xff73f3ca);
                for (int i=0;i<4;i++) g.fill(left+4+i,cy-i,left+5+i,cy+2-i,0xff73f3ca);
            }
        }
        g.text(font,text,left+marker,cy-4,!active?0xff92a6bd:hot?0xfffff3cc:tone.ink,false);
    }
}

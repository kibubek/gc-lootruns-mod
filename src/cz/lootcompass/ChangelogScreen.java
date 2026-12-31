package cz.lootcompass;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Items;

final class ChangelogScreen extends Screen {
    private static final int LIGHT=0xffffffff, MUTED=0xffbbbbbb, GOLD=0xffffcc66;
    private record Line(FormattedCharSequence text,int offset,boolean bullet) {}
    private final Screen parent;
    private final String installed;
    private final List<ReleaseNotes> notes=ReleaseNotes.bundled();
    private final List<List<Line>> pages=new ArrayList<>();
    private int release,page,x,y,w,h;
    private CompassButton previous,next;

    ChangelogScreen(Screen parent,String installed) {
        super(Component.literal("Changelog"));
        this.parent=parent;
        this.installed=installed;
        for (int i=0;i<notes.size();i++) if (notes.get(i).version().equals(installed)) release=i;
    }

    @Override public boolean isPauseScreen() {return false;}
    @Override public void onClose() {minecraft.gui.setScreen(parent);}
    @Override protected void init() {
        clearWidgets();
        w=Math.min(404,width-24);
        h=Math.min(260,height-24);
        x=(width-w)/2;
        y=(height-h)/2;
        addRenderableWidget(new CompassButton("Back",x+w-76,y+h-20,76,20,this::onClose));
        if (notes.isEmpty()) return;
        addRenderableWidget(new CompassButton("< Newer",x,y+22,76,20,()->select(release-1))).active=release>0;
        addRenderableWidget(new CompassButton("Older >",x+w-76,y+22,76,20,()->select(release+1))).active=release+1<notes.size();
        previous=addRenderableWidget(new CompassButton("Previous",x,y+h-20,64,20,()->turn(-1)));
        next=addRenderableWidget(new CompassButton("Next",x+144,y+h-20,64,20,()->turn(1)));
        paginate();
        turn(0);
    }
    private void select(int index) {
        release=index;
        page=0;
        init();
    }
    private void paginate() {
        // Keep each change together unless it is taller than an entire page.
        pages.clear();
        int offset=0,limit=h-86,step=font.lineHeight+2;
        List<Line> lines=new ArrayList<>();
        for (String item:notes.get(release).items()) {
            var text=font.split(Component.literal(item),w-27);
            if (!lines.isEmpty() && offset+4+text.size()*step>limit) {
                pages.add(lines);
                lines=new ArrayList<>();
                offset=0;
            }
            if (!lines.isEmpty()) offset+=4;
            boolean first=true;
            for (var line:text) {
                if (!lines.isEmpty() && offset+step>limit) {
                    pages.add(lines);
                    lines=new ArrayList<>();
                    offset=0;
                }
                lines.add(new Line(line,offset,first));
                first=false;
                offset+=step;
            }
        }
        pages.add(lines);
    }
    private void turn(int by) {
        page=Math.clamp(page+by,0,pages.size()-1);
        previous.active=page>0;
        next.active=page+1<pages.size();
    }
    @Override public boolean mouseScrolled(double mx,double my,double dx,double dy) {
        if (dy==0 || pages.size()<2) return false;
        turn(dy<0?1:-1);
        return true;
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (!pages.isEmpty()) {
            if (event.key()==InputConstants.KEY_PAGEUP) {turn(-1);return true;}
            if (event.key()==InputConstants.KEY_PAGEDOWN) {turn(1);return true;}
        }
        return super.keyPressed(event);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta) {
        CompassButton.panel(g,x,y,w,h);
        g.item(Items.BOOK.getDefaultInstance(),x+1,y+1);
        g.text(font,"Changelog",x+22,y+5,LIGHT,true);
        String current="Installed "+installed;
        g.text(font,current,x+w-2-font.width(current),y+5,MUTED,true);
        if (notes.isEmpty()) {
            g.centeredText(font,"No release notes in this build.",width/2,height/2,MUTED);
        } else {
            g.centeredText(font,"Version "+notes.get(release).version(),width/2,y+28,GOLD);
            CompassButton.slot(g,x,y+47,w,h-72);
            for (var line:pages.get(page)) {
                int top=y+54+line.offset;
                if (line.bullet) g.text(font,"•",x+7,top,GOLD,true);
                g.text(font,line.text,x+18,top,LIGHT,true);
            }
            g.centeredText(font,"Page "+(page+1)+" / "+pages.size(),x+104,y+h-14,MUTED);
        }
        super.extractRenderState(g,mx,my,delta);
    }
}

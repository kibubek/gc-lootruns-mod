package cz.lootcompass;

import cz.lootcompass.Book.Route;
import cz.lootcompass.Book.Room;
import cz.lootcompass.Book.Spot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Matrix4f;
import org.joml.Vector4f;

final class Markers {
    private static final int GOLD=0xffffc34f, MINT=0xff66f8d3, INK=0xec101924;

    // Project the saved block centers once per frame. HUD geometry deliberately has no world depth test.
    static void draw(Minecraft mc, GuiGraphicsExtractor g, Route route,Room active, Spot nearest,int hudX,int hudY,int hudHeight,String doneKey,boolean showAll) {
        var camera=mc.gameRenderer.mainCamera();
        var origin=camera.position();
        var matrix=camera.getViewRotationProjectionMatrix(new Matrix4f());
        var v=new Vector4f();
        int width=g.guiWidth(), height=g.guiHeight();
        int tx=-1,ty=-1;
        var spots=active==null?route.spots:active.members;
        int doors=active==null?route.rooms.size():0;
        int size=showAll?spots.size()+doors+(active==null && route.finishPoint!=null?1:0):1;
        for (int i=0;i<size;i++) {
            Room room=showAll && i>=spots.size() && i<spots.size()+doors ? route.rooms.get(i-spots.size()) : null;
            if (room!=null && !room.pending()) continue;
            Spot s=!showAll?nearest:i<spots.size()?spots.get(i):room!=null?room.door:route.finishPoint;
            if (s.done || (showAll && i<spots.size() && s.owner!=active)) continue;
            v.set((float)(s.x+.5-origin.x),(float)(s.y+.5-origin.y),(float)(s.z+.5-origin.z),1f);
            matrix.transform(v);
            if (v.w<=0.05f || Math.abs(v.x)>v.w || Math.abs(v.y)>v.w) continue;
            int x=Math.round((1+v.x/v.w)*width*.5f);
            int y=Math.round((1-v.y/v.w)*height*.5f);
            if (s==nearest) {tx=x;ty=y;}
            else if (s==route.finishPoint) flag(g,x,y);
            else if (room!=null) door(g,mc,room,x,y,MINT,doneKey);
            else pin(g,x,y,4,MINT);
        }
        if (tx<0) return;
        Room entrance=route.entrance(nearest);
        if (entrance!=null) door(g,mc,entrance,tx,ty,GOLD,doneKey);
        else if (nearest==route.finishPoint) flag(g,tx,ty);
        else pin(g,tx,ty,6,GOLD);
        long meters=Math.round(Math.sqrt(nearest.distanceSq(mc.player.getX(),mc.player.getY(),mc.player.getZ())));
        String text=mc.font.plainSubstrByWidth(nearest==route.finishPoint?"Finish":nearest.name,98)+"  •  "+meters+" m";
        int tw=mc.font.width(text);
        int x=Math.clamp(tx-tw/2,5,width-tw-5);
        int y=ty>=30?ty-26:ty+13;
        if (x+tw+4>hudX && x-4<hudX+156 && y-3<hudY+hudHeight && y+11>hudY)
            y=ty+25<height ? ty+14:ty-29;
        g.fill(x-4,y-3,x+tw+4,y+11,INK);
        g.fill(x-4,y-3,x-2,y+11,GOLD);
        g.text(mc.font,text,x,y,GOLD,false);
    }

    private static void door(GuiGraphicsExtractor g,Minecraft mc,Room r,int x,int y,int color,String doneKey) {
        String left=r.quick?doneKey:""+(r.total()-r.done());
        int w=mc.font.width(left)/2+4;
        g.fill(x-w-1,y-9,x+w+1,y+7,INK);
        g.fill(x-w,y-8,x+w,y-6,color);
        g.fill(x-w,y-6,x-w+1,y+6,color);
        g.fill(x+w-1,y-6,x+w,y+6,color);
        g.text(mc.font,left,x-mc.font.width(left)/2,y-4,color,false);
    }

    private static void flag(GuiGraphicsExtractor g,int x,int y) {
        g.fill(x-2,y-13,x+1,y+2,INK);
        g.fill(x-1,y-12,x,y+1,0xffffffff);
        g.fill(x,y-13,x+10,y-5,INK);
        for(int i=0;i<3;i++) for(int j=0;j<2;j++)
            if ((i+j)%2==0) g.fill(x+i*3,y-12+j*3,x+i*3+3,y-9+j*3,0xffffffff);
    }
    private static void pin(GuiGraphicsExtractor g,int x,int y,int radius,int color) {
        var pose=g.pose();
        pose.pushMatrix();
        pose.translate(x+.5f,y+.5f);
        pose.rotate((float)(Math.PI/4));
        frame(g,radius+1,4,INK);
        frame(g,radius,2,color);
        pose.popMatrix();
    }
    private static void frame(GuiGraphicsExtractor g,int r,int t,int color) {
        g.fill(-r,-r,r,-r+t,color);
        g.fill(-r,r-t,r,r,color);
        g.fill(-r,-r+t,-r+t,r-t,color);
        g.fill(r-t,-r+t,r,r-t,color);
    }
}

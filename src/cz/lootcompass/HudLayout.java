package cz.lootcompass;

import java.util.List;

/** Positions are fractions of the available travel, independent of resolution and GUI scale. */
final class HudLayout {
    static final int MIN=50, MAX=200;
    static final int ROWS=Book.Kind.values().length;
    enum Part {
        RUN("Run HUD",156), ARROW("Arrow",42), TARGET("Target",114),
        ROOM("Room",156), QUICK("Quick room",156), RECORDING("Recording",156),
        STATUS("Active run",144);
        final String label;
        final int width;
        Part(String label,int width){this.label=label;this.width=width;}
        int height(int rows) {
            int room=rows<=0?0:18+11*Math.min(rows,ROWS);
            return switch(this){
                case RUN -> 44+room;
                case ROOM -> room;
                case RECORDING -> 46;
                case STATUS -> 54;
                case QUICK -> 43;
                default -> 44;
            };
        }
    }
    record Box(int x,int y,int w,int h,float scale) {
        boolean contains(double mx,double my){return mx>=x && mx<x+w && my>=y && my<y+h;}
        boolean overlaps(int l,int t,int width,int height){return x<l+width && x+w>l && y<t+height && y+h>t;}
    }
    private record Placement(double left,double top,int percent) {
        Placement {
            left=unit(left);
            top=unit(top);
            percent=Math.clamp(percent,MIN,MAX);
        }
        private static double unit(double value){return Double.isFinite(value)?Math.clamp(value,0,1):0;}
    }
    private int preset;
    boolean split;
    private Placement run,arrow,target,room,quick,recording,status;
    HudLayout(int preset){this.preset=preset;}
    HudLayout copy(){
        var other=new HudLayout(preset);
        other.split=split;
        other.run=run;other.arrow=arrow;other.target=target;
        other.room=room;other.quick=quick;other.recording=recording;other.status=status;
        return other;
    }
    private Placement placement(Part part) {
        return switch(part){
            case RUN -> run;
            case ARROW -> arrow;
            case TARGET -> target;
            case ROOM -> room;
            case QUICK -> quick;
            case RECORDING -> recording;
            case STATUS -> status;
        };
    }
    private void set(Part part,Placement p){
        switch(part){
            case RUN -> run=p;
            case ARROW -> arrow=p;
            case TARGET -> target=p;
            case ROOM -> room=p;
            case QUICK -> quick=p;
            case RECORDING -> recording=p;
            case STATUS -> status=p;
        }
    }
    int percent(Part part){
        var p=placement(part);
        if(p==null && part!=Part.STATUS)p=run;
        return p==null?100:p.percent;
    }
    private static int scaled(int n,float scale){return Math.round(n*scale);}
    Box box(Part part,int width,int height,int rows){
        var p=placement(part);
        if(p==null && run!=null && (part==Part.QUICK || part==Part.RECORDING)){
            var group=box(Part.RUN,width,height,ROWS);
            return new Box(group.x,group.y,group.w,scaled(part.height(rows),group.scale),group.scale);
        }
        // Until dragged separately, keep adjoining edges together across GUI scale changes.
        if(split && p==null && (part==Part.ARROW || part==Part.TARGET || part==Part.ROOM)){
            var group=box(Part.RUN,width,height,ROWS);
            int cutX=scaled(42,group.scale),cutY=scaled(44,group.scale);
            if(part==Part.ARROW)return new Box(group.x,group.y,cutX,cutY,group.scale);
            if(part==Part.TARGET)return new Box(group.x+cutX,group.y,group.w-cutX,cutY,group.scale);
            return new Box(group.x,group.y+cutY,group.w,Math.min(group.h-cutY,scaled(part.height(rows),group.scale)),group.scale);
        }
        int baseH=part.height(rows);
        float scale=Math.min(percent(part)/100f,Math.min((float)width/part.width,(float)height/Math.max(1,baseH)));
        int w=scaled(part.width,scale),h=scaled(baseH,scale);
        int dx=width-w,dy=height-h;
        int x,y;
        if(p==null && part==Part.STATUS){
            // Only the unplaced panel yields to an existing layout. Use the full room
            // height so the panel stays put as rooms or chat open and close.
            int right=Math.max(0,dx-6),bottom=Math.max(0,dy-60);
            var nav=panels(width,height,ROWS);
            var prompt=box(Part.QUICK,width,height,0);
            if(clear(nav,prompt,right,bottom,w,h))return new Box(right,bottom,w,h,scale);
            int left=Math.min(6,dx);
            if(clear(nav,prompt,left,bottom,w,h))return new Box(left,bottom,w,h,scale);
            // A single boss bar occupies the first 17 pixels on the smallest GUI.
            for(int top:new int[]{24,18,8}){
                if(top>dy)continue;
                if(clear(nav,prompt,right,top,w,h))return new Box(right,top,w,h,scale);
                if(clear(nav,prompt,left,top,w,h))return new Box(left,top,w,h,scale);
            }
            return new Box(right,bottom,w,h,scale);
        }else if(p==null){
            // Preserve all four old positions, including the bottom hotbar margin.
            x=switch(preset){case 1->6;case 2->dx-6;default->dx/2;};
            y=preset==3?dy-60:8;
        }else{
            x=(int)Math.round(p.left*dx);
            // Reserve room for the full breakdown so crossing a doorway never moves the arrow.
            int travel=height-scaled(part.height(ROWS),scale);
            y=(int)Math.round(p.top*Math.max(0,travel));
        }
        return new Box(Math.clamp(x,0,dx),Math.clamp(y,0,dy),w,h,scale);
    }
    private static boolean clear(List<Box> nav,Box prompt,int x,int y,int w,int h){
        if(prompt.overlaps(x,y,w,h))return false;
        for(var b:nav)if(b.overlaps(x,y,w,h))return false;
        return true;
    }
    Box chatStatus(int width,int height){
        Box b=box(Part.STATUS,width,height,0);
        // Keep Minecraft's chat input available even with a custom bottom-edge position.
        return new Box(b.x,Math.clamp(b.y,0,Math.max(0,height-20-b.h)),b.w,b.h,b.scale);
    }
    static final int END_X=77,END_Y=33,END_W=62,END_H=18;
    static boolean endHit(Box b,double mx,double my){
        double x=(mx-b.x)/b.scale,y=(my-b.y)/b.scale;
        return x>=END_X && x<END_X+END_W && y>=END_Y && y<END_Y+END_H;
    }
    List<Box> panels(int width,int height,int rows){
        if(!split)return List.of(box(Part.RUN,width,height,rows));
        var a=box(Part.ARROW,width,height,rows);
        var t=box(Part.TARGET,width,height,rows);
        return rows>0?List.of(a,t,box(Part.ROOM,width,height,rows)):List.of(a,t);
    }
    void place(Part part,int width,int height,int x,int y,int percent){
        int size=Math.clamp(percent,MIN,MAX);
        int dx=width-scaled(part.width,size/100f),dy=height-scaled(part.height(ROWS),size/100f);
        set(part,new Placement(dx>0?(double)x/dx:.5,dy>0?(double)y/dy:.5,size));
    }
    void resize(Part part,int width,int height,int step){
        var b=box(part,width,height,ROWS);
        int next=Math.clamp(percent(part)+step,MIN,MAX);
        if(next==percent(part))return;
        int x=b.x+(b.w-scaled(part.width,next/100f))/2;
        int y=b.y+(b.h-scaled(part.height(ROWS),next/100f))/2;
        place(part,width,height,x,y,next);
    }
    void toggleSplit(int width,int height){
        if(split){
            var a=box(Part.ARROW,width,height,ROWS);
            place(Part.RUN,width,height,a.x,a.y,percent(Part.TARGET));
        }
        arrow=target=room=null;
        split=!split;
    }
}

package cz.lootcompass;

import cz.lootcompass.Book.Kind;
import cz.lootcompass.Book.Room.Count;
import cz.lootcompass.HudLayout.Box;
import cz.lootcompass.HudLayout.Part;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;

import static cz.lootcompass.HudLayout.END_H;
import static cz.lootcompass.HudLayout.END_W;
import static cz.lootcompass.HudLayout.END_X;
import static cz.lootcompass.HudLayout.END_Y;

/** Same panels for the live HUD and the editor. No route or inventory is needed to preview them. */
final class HudRenderer {
    private static final int PANEL=0xb3000000,WHITE=0xffffffff,LIGHT=0xffcccccc,GREEN=0xffaaff88;
    private static final Identifier BUTTON=Identifier.withDefaultNamespace("widget/button");
    private static final Identifier HOVER=Identifier.withDefaultNamespace("widget/button_highlighted");
    private static final List<Count> EXAMPLE=List.of(new Count(Kind.BARREL,9,20),
            new Count(Kind.CHEST,3,3),new Count(Kind.GLOW,1,2),new Count(Kind.OTHER,0,1));
    private final Arrow3D arrow=new Arrow3D();
    private long displayedSecond=-1;
    private String elapsed;
    record Target(String name,String hint,double dx,double dy,double dz,float yaw,float pitch,
                  double distance,int elevation,boolean near) {}
    void preview(GuiGraphicsExtractor g,HudLayout layout,Part selected,String done,String roomKey,String menu) {
        int w=g.guiWidth(),h=g.guiHeight();
        if(selected!=Part.RECORDING)
            status(g,layout.box(Part.STATUS,w,h,0),"Wither Dungeon",38,107,287*20,null,false);
        switch(selected){
            case RECORDING -> recording(g,layout.box(selected,w,h,0),"Wither Dungeon",107,8,false,menu,roomKey+" End • Room 4 (8)");
            case QUICK -> quick(g,layout.box(selected,w,h,0),"Room 4",done,roomKey);
            default -> navigation(g,layout.panels(w,h,EXAMPLE.size()),
                    new Target("Barrel 12","+23 items",-9,4,11,0,0,14.76,4,false),
                    38,107,"23 items","Room 4","13/26",EXAMPLE);
        }
    }
    // The editor and gameplay show a hint until the player frees the cursor with chat.
    void status(GuiGraphicsExtractor g,Box box,String name,int done,int total,long ticks,String loot,boolean hover){
        var mc=Minecraft.getInstance();
        var f=mc.font;
        begin(g,box);
        g.fill(0,0,Part.STATUS.width,Part.STATUS.height(0),0xcc080808);
        g.item(Items.CHEST.getDefaultInstance(),4,3);
        String title=f.width(name)<=113?name:f.plainSubstrByWidth(name,113-f.width("…"))+"…";
        g.text(f,title,24,7,WHITE);
        if(displayedSecond!=ticks/20){
            displayedSecond=ticks/20;
            elapsed=ticks<20?"00:00":ReportScreen.duration(ticks);
        }
        g.text(f,elapsed,138-f.width(elapsed),20,0xffffdd88);
        String progress=done+"/"+total;
        String unit=total==1?" spot":" spots";
        if(f.width(progress+unit)+f.width(elapsed)<125)progress+=unit;
        g.text(f,progress,6,20,GREEN);
        g.fill(5,30,139,32,0xff555555);
        if(total>0 && done>0)g.fill(5,30,5+134*done/total,32,0xff80ff20);
        String hint=loot;
        if(hint==null){
            var chat=mc.options.keyChat;
            hint="["+chat.getTranslatedKeyMessage().getString()+"] to click";
            if(chat.isUnbound() || f.width(hint)>67)hint="Open chat";
        }
        g.text(f,f.plainSubstrByWidth(hint,67),6,38,LIGHT);
        g.blitSprite(RenderPipelines.GUI_TEXTURED,hover?HOVER:BUTTON,END_X,END_Y,END_W,END_H);
        g.centeredText(f,"End early",END_X+END_W/2,END_Y+5,hover?0xffffdd88:WHITE);
        g.pose().popMatrix();
    }
    private static void begin(GuiGraphicsExtractor g,Box box) {
        var p=g.pose();
        p.pushMatrix();
        p.translate(box.x(),box.y());
        p.scale(box.scale(),box.scale());
    }
    void recording(GuiGraphicsExtractor g,Box box,String name,int size,int recorded,boolean failed,String key,String roomText) {
        var f=Minecraft.getInstance().font;
        begin(g,box);
        g.fill(0,0,156,46,PANEL);
        g.fill(0,0,2,46,0xffff6767);
        g.fill(8,7,14,13,0xffff6767);
        g.text(f,failed?"Save failed":"RECORDING  +"+recorded,19,6,0xffff8787);
        String hint=f.plainSubstrByWidth("["+key+"]",42);
        g.text(f,hint,150-f.width(hint),6,0xffbbbbbb);
        String total=size+(size==1?" spot":" spots");
        g.text(f,f.plainSubstrByWidth(name,136-f.width(total)),8,19,WHITE);
        g.text(f,total,150-f.width(total),19,GREEN);
        g.text(f,f.plainSubstrByWidth(roomText,142),8,32,WHITE);
        g.pose().popMatrix();
    }
    void quick(GuiGraphicsExtractor g,Box box,String name,String done,String roomKey) {
        var f=Minecraft.getInstance().font;
        begin(g,box);
        g.fill(0,0,156,43,PANEL);
        g.fill(0,0,2,43,0xffaaaaaa);
        g.centeredText(f,f.plainSubstrByWidth(name,143),78,5,GREEN);
        g.centeredText(f,f.plainSubstrByWidth("["+done+"] Confirm room",143),78,17,WHITE);
        g.centeredText(f,f.plainSubstrByWidth(roomKey+" Leave without marking",143),78,29,LIGHT);
        g.pose().popMatrix();
    }
    private static void room(GuiGraphicsExtractor g,int y,String name,String progress,List<Count> rows) {
        var f=Minecraft.getInstance().font;
        g.fill(0,y,156,y+Part.ROOM.height(rows.size()),PANEL);
        int right=150-f.width(progress);
        g.text(f,f.plainSubstrByWidth(name,right-9),6,y+4,WHITE);
        g.text(f,progress,right,y+4,GREEN);
        y+=16;
        for(var row:rows) {
            int fg=row.taken()==row.total()?GREEN:LIGHT;
            String count=row.taken()+"/"+row.total();
            g.text(f,row.kind().category,6,y,fg);
            g.text(f,count,150-f.width(count),y,fg);
            int bar=77-f.width(count);
            if(bar>0) {
                g.fill(66,y+3,66+bar,y+5,0xff555555);
                if(row.taken()>0)g.fill(66,y+3,66+bar*row.taken()/row.total(),y+5,0xff80ff20);
            }
            y+=11;
        }
    }
    void navigation(GuiGraphicsExtractor g,List<Box> panels,Target target,int n,int total,String loot,
                    String roomName,String roomProgress,List<Count> rows) {
        boolean split=panels.size()>1;
        var f=Minecraft.getInstance().font;
        if(!rows.isEmpty()) {
            begin(g,split?panels.get(2):panels.getFirst());
            room(g,split?0:44,roomName,roomProgress,rows);
            g.pose().popMatrix();
        }
        begin(g,panels.getFirst());
        boolean behind=false;
        if(target!=null){
            g.fill(0,0,42,split?44:42,PANEL);
            if(!split)g.fill(41,5,42,37,0xff777777);
            behind=arrow.draw(g,21,21,target.dx,target.dy,target.dz,target.yaw,target.pitch,target.near);
        }else if(!split)g.fill(0,0,42,42,PANEL);
        if(split){
            g.pose().popMatrix();
            begin(g,panels.get(1));
        }
        int width=split?114:156;
        int offset=split?0:42;
        g.fill(offset,0,width,42,PANEL);
        g.fill(0,42,width,44,0xff555555);
        if(n>0 && total>0)g.fill(0,42,width*n/total,44,0xff80ff20);
        if(target==null){
            g.centeredText(f,"Route complete",width/2,10,GREEN);
            g.centeredText(f,f.plainSubstrByWidth("Loot  +"+loot,width-8),width/2,23,WHITE);
        }else{
            int left=offset+5;
            String progress=total==0?"":n+"/"+total;
            int right=width-6-f.width(progress);
            g.text(f,f.plainSubstrByWidth(target.name,Math.max(1,right-left-5)),left,5,WHITE);
            g.text(f,progress,right,5,GREEN);
            String dist=Math.round(target.distance)+" m  Y "+(target.elevation>0?"+":"")+target.elevation;
            g.text(f,f.plainSubstrByWidth(dist,103),left,17,target.near?GREEN:0xffffdd88);
            String heading=target.distance<.7?"Here":behind?"Behind":"Ahead";
            g.text(f,heading,left,29,behind?0xffff7777:LIGHT);
            if(f.width(heading)+f.width(target.hint)<100)g.text(f,target.hint,width-6-f.width(target.hint),29,LIGHT);
        }
        g.pose().popMatrix();
    }
}

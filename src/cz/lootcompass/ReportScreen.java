package cz.lootcompass;

import cz.lootcompass.Book.Report;
import cz.lootcompass.Book.RoomResult;
import com.mojang.blaze3d.platform.InputConstants;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

final class ReportScreen extends Screen {
    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath("lootcompass","textures/gui/"+name+".png");
    }
    private static final Identifier PAPER=texture("vellum"),ROLL=texture("roller"),
            SEAL=texture("seal"),BANNER=texture("banner");
    private static final Identifier BUTTON=Identifier.fromNamespaceAndPath("minecraft","widget/button"),
            HOVER=Identifier.fromNamespaceAndPath("minecraft","widget/button_highlighted");
    private static final int INK=0xff412318, WINE=0xff7c241d, CREAM=0xffffe7a5, LINE=0x90764623;
    private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("dd MMM HH:mm",java.util.Locale.ENGLISH).withZone(ZoneId.systemDefault());
    record Row(String name,int count,LootItems.Display item,LootRarity rarity) {
        static final Comparator<Row> ORDER=Comparator.comparing(Row::rarity)
                .thenComparing(Comparator.comparingInt(Row::count).reversed()).thenComparing(Row::name);
    }
    private final String route;
    private final Report result;
    private final Screen parent;
    private final LootCompass mod;
    private boolean confirming;
    private Boolean canShareDrops;
    private int bar;
    private final List<Row> rows=new ArrayList<>();
    private int total,section;
    private int w,h,l,t,cx,perCol,pages,page;
    private long started,turned;
    private boolean skip;
    private boolean trail;
    private int lootPage,trailPage;

    private boolean moved;
    private int initialX=-1,initialY=-1;
    ReportScreen(String route, Report report, Screen parent,LootCompass mod) {
        super(Component.literal("Run report • "+route));
        this.mod=mod;
        this.route=route;this.result=report;this.parent=parent;
        loadRows(report.loot());
    }
    private void loadRows(Map<String,Integer> loot) {
        rows.clear();
        total=LootCompass.count(loot);
        for (var entry:loot.entrySet()) {
            var item=LootItems.display(entry.getKey(),result.images());
            rows.add(new Row(item.name(),entry.getValue(),item,item.rarity()));
        }
        rows.sort(Row.ORDER);
    }
    private RoomResult selectedRoom() {return trail || section==0?null:result.rooms().get(section-1);}
    private boolean hasTrail() {return !result.legs().isEmpty();}
    private void toggleTrail() {
        if (trail) trailPage=page;
        else lootPage=page;
        trail=!trail;
        page=trail?trailPage:lootPage;
        confirming=false;
        skip=true;turned=Util.getMillis();init();
    }
    static String duration(long ticks) {
        long seconds=ticks/20;
        return ticks==0?"—":String.format(Locale.ROOT,"%02d:%02d",seconds/60,seconds%60);
    }
    private void switchSection(int by) {
        section=Math.floorMod(section+by,result.rooms().size()+1);
        loadRows(section==0?result.loot():selectedRoom().loot());
        page=0;skip=true;turned=Util.getMillis();init();
    }
    @Override public boolean isPauseScreen() {return false;}
    @Override public void onClose() {minecraft.gui.setScreen(parent);}
    @Override protected void init() {
        int extra=result.status()!=null || result.checkpoint()==null?28:0;
        w=Math.min(384,width-42);h=Math.min(282,height-36-extra);
        cx=width/2;l=cx-w/2;t=(height-extra-h)/2;
        bar=t+h+13;
        perCol=trail?Math.max(1,(h-107)/16):Math.max(1,(h-126)/21);
        int capacity=trail?perCol:2*perCol;
        pages=Math.max(1,((trail?result.legs().size():rows.size())+capacity-1)/capacity);
        page=Math.min(page,pages-1);
        if (started==0) started=Util.getMillis();
    }
    private void turn(int by) {
        if (pages==1) return;
        page=Math.floorMod(page+by,pages);
        skip=true;turned=Util.getMillis();
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy) {
        if (dy!=0) turn(dy<0?1:-1);
        return true;
    }
    @Override public boolean keyPressed(KeyEvent key) {
        if (hasTrail() && key.key()==InputConstants.KEY_R) {toggleTrail();return true;}
        if (key.isLeft() || key.isRight()) {
            int by=key.isLeft()?-1:1;
            if (!trail && !result.rooms().isEmpty() && (key.hasShiftDown() || pages==1)) switchSection(by);
            else turn(by);
            return true;
        }
        if (key.isConfirmation()) {onClose();return true;}
        return super.keyPressed(key);
    }
    @Override public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        if (e.button()!=InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(e,twice);
        var s=result.status();
        if (s!=null && e.y()>=bar && e.y()<bar+18 && e.x()>=l+w-82 && e.x()<l+w &&
                mod.connected() && !s.busy && !s.shared && s.reason==null && !(s.partial && s.accepted)) {
            if (!s.accepted) mod.submit(result,false);
            else if (!confirming) confirming=true;
            else if (!twice) {confirming=false;mod.submit(result,true);}
            return true;
        }
        confirming=false;
        if (!trail && !result.rooms().isEmpty() && e.y()>=t+29 && e.y()<t+47) {
            if(e.x()>=l+22 && e.x()<l+42) {switchSection(-1);return true;}
            if(e.x()>=l+w-42 && e.x()<l+w-22) {switchSection(1);return true;}
        }
        int y=t+h-35;
        if (e.y()>=y && e.y()<y+18) {
            if (hasTrail() && e.x()>=cx+30 && e.x()<cx+76) {toggleTrail();return true;}
            if (e.x()>=closeLeft() && e.x()<closeLeft()+closeWidth()) {onClose();return true;}
            if (e.x()>=l+20 && e.x()<l+39) {turn(-1);return true;}
            if (e.x()>=l+77 && e.x()<l+96) {turn(1);return true;}
        }
        skip=true;
        return true;
    }
    private int closeLeft() {return cx-(hasTrail()?31:41);}
    private int closeWidth() {return hasTrail()?57:82;}
    private void image(GuiGraphicsExtractor g,Identifier id,int x,int y,int width,int height) {
        g.blit(RenderPipelines.GUI_TEXTURED,id,x,y,0f,0f,width,height,width,height);
    }
    private String fit(String s,int px) {
        return font.width(s)<=px?s:font.plainSubstrByWidth(s,Math.max(1,px-8))+"…";
    }
    private void center(GuiGraphicsExtractor g,String s,int x,int y,int color) {
        g.text(font,s,x-font.width(s)/2,y,color,false);
    }
    private static float smooth(double f) {
        float a=(float)Math.clamp(f,0,1);
        return a*a*(3-2*a);
    }
    private void stat(GuiGraphicsExtractor g,int x,int y,String label,String value) {
        center(g,label,x,y,0xff83532d);
        center(g,value,x,y+11,INK);
    }
    private void button(GuiGraphicsExtractor g,int x,int y,int width,String label,int mx,int my) {
        boolean hover=mx>=x && mx<x+width && my>=y && my<y+18;
        g.blitSprite(RenderPipelines.GUI_TEXTURED,hover?HOVER:BUTTON,x,y,width,18);
        g.text(font,label,x+(width-font.width(label))/2,y+5,0xffffffff,true);
    }
    private void sparkle(GuiGraphicsExtractor g,int x,int y,int r) {
        if (r<1) return;
        g.fill(x-r,y,x+r+1,y+1,0xffffc45e);
        g.fill(x,y-r,x+1,y+r+1,0xffffdf7e);
        g.fill(x-1,y-1,x+2,y+2,0xfffff5c2);
    }
    private static String clock(long ticks) {
        return String.format(Locale.ROOT,"%02d:%02d.%02d",ticks/1200,ticks/20%60,ticks%20*5);
    }
    private static String split(long ticks) {
        if (ticks>=1200) return clock(ticks);
        return String.format(Locale.ROOT,"%.2fs",ticks/20.0);
    }
    private void drawTrail(GuiGraphicsExtractor g,int a,int b,int mx,int my,long now) {
        int timeWidth=Math.max(38,font.width(clock(result.ticks()))+6);
        int totalX=b-timeWidth/2,splitX=totalX-timeWidth;
        int left=a+Math.max(23,font.width(Integer.toString(result.legs().size()))+5);
        int right=b-2*timeWidth,mid=(left+right)/2;
        int labelY=t+54;
        center(g,"#",a+(left-a)/2,labelY,WINE);
        g.text(font,"FROM",left,labelY,WINE,false);
        g.text(font,"TO",mid+7,labelY,WINE,false);
        center(g,"SPLIT",splitX,labelY,WINE);
        center(g,"TOTAL",totalX,labelY,WINE);
        g.fill(a,t+65,b,t+66,LINE);
        int first=page*perCol,shown=Math.min(perCol,result.legs().size()-first);
        for (int i=0;i<shown;i++) {
            float reveal=smooth(((now-turned)*.001-i*.027)/.14);
            if (reveal<=0) break;
            int y=t+67+i*16+Math.round((1-reveal)*3);
            var leg=result.legs().get(first+i);
            boolean hot=moved && mx>=a && mx<b && my>=y && my<y+15;
            g.fill(a,y,b,y+15,hot?0x37a05a20:i%2==0?0x1ca06a33:0x0aa06a33);
            center(g,Integer.toString(first+i+1),a+(left-a)/2,y+4,0xff83532d);
            g.text(font,fit(leg.from(),mid-left-7),left,y+4,INK,false);
            g.fill(mid-5,y+7,mid+4,y+8,WINE);
            for (int k=1;k<=3;k++) {
                g.fill(mid+3-k,y+7-k,mid+5-k,y+8-k,WINE);
                g.fill(mid+3-k,y+7+k,mid+5-k,y+8+k,WINE);
            }
            g.text(font,fit(leg.to(),right-mid-9),mid+7,y+4,INK,false);
            center(g,split(leg.ticks()),splitX,y+4,WINE);
            center(g,clock(leg.at()),totalX,y+4,INK);
            if (hot && reveal==1 && (font.width(leg.from())>mid-left-7 || font.width(leg.to())>right-mid-9))
                g.setTooltipForNextFrame(Component.literal(leg.from()+" → "+leg.to()+" • "+split(leg.ticks())),mx,my);
        }
    }
    private Row drawLoot(GuiGraphicsExtractor g,RoomResult room,int a,int b,int mx,int my,long now,double time) {
        int stride=(b-a)/3;
        g.fill(a,t+75,b,t+76,LINE);
        for(int i=1;i<=2;i++)g.fill(a+i*stride,t+53,a+i*stride+1,t+72,LINE);
        long ticks=room==null?result.ticks():room.ticks();
        String elapsed=duration(ticks);
        stat(g,a+stride/2,t+53,"TIME",elapsed);
        if (room!=null && room.quick()) stat(g,cx,t+53,"VISIT",room.done()>0?"Done":"Unconfirmed");
        else stat(g,cx,t+53,"SPOTS",room==null?result.done()+" / "+result.total():room.done()+" / "+room.total());
        stat(g,b-stride/2,t+53,"ITEMS",Long.toString(Math.round(total*smooth((time-.3)/.72))));
        int begin=page*2*perCol, shown=Math.min(rows.size()-begin,perCol*2);
        int cols=shown>perCol?2:1, cw=(b-a)/cols;
        int nrows=(shown+cols-1)/cols;
        int first=t+80+Math.max(0,(h-121-nrows*21)/2);
        if (shown==0) center(g,result.alreadyLooted() && room==null?"No loot found. Respawn time unknown.":"No items collected.",cx,t+(h+33)/2,INK);
        Row hover=null;
        for (int i=0;i<shown;i++) {
            double since=turned==0?time-.32:(now-turned)*.001;
            float reveal=smooth((since-i*.047)/.20);
            if (reveal<=0) continue;
            Row row=rows.get(begin+i);
            int x=a+cw*(i%cols)+2,y=first+(i/cols)*21+Math.round((1-reveal)*5);
            int right=x+cw-4;
            boolean hot=moved && mx>=x && mx<right && my>=y && my<y+19;
            if (hot && reveal==1) hover=row;
            g.fill(x,y,right,y+19,hot?0x37a05a20:0x13a06a33);
            g.fill(x,y+18,right,y+19,0x32a46a30);
            row.item().draw(g,x+2,y+1,right-x-2,now);
            String count="+"+Math.round(row.count()*reveal);
            int countX=right-5-font.width(count);
            g.text(font,fit(row.name(),countX-x-25),x+21,y+6,INK,false);
            g.text(font,count,countX,y+6,WINE,false);
        }
        return hover;
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta) {
        long now=Util.getMillis();
        if (initialX==-1) {initialX=mx;initialY=my;}
        if (initialX!=mx || initialY!=my) moved=true;
        double time=skip?4:(now-started)*.001;
        float open=1-(float)Math.pow(1-Math.clamp(time/.58,0,1),3);
        int cut=Math.round((h/2-9)*(1-open));
        int top=t+cut, bottom=t+h-cut;
        g.fill(0,0,width,height,0x51000000);
        g.fill(l+3,top+6,l+w+1,bottom+7,0x70000000);
        g.enableScissor(l-3,top,l+w+3,bottom);
        image(g,PAPER,l,t,w,h);
        image(g,BANNER,cx-90,t+5,180,26);
        var room=selectedRoom();
        boolean grouped=!trail && !result.rooms().isEmpty();
        String title=result.alreadyLooted()?"ALREADY LOOTED":result.partial()?
                (result.status().atFinish?"PARTIAL CLEAR":"ENDED EARLY"):result.checkpoint()!=null?"PAUSED RUN":"RUN REPORT";
        center(g,trail?"ROUTE SPLITS":room==null?title:"ROOM "+section+"/"+result.rooms().size(),cx,t+12,CREAM);
        if(grouped) {
            button(g,l+22,t+29,20,"<",mx,my);
            button(g,l+w-42,t+29,20,">",mx,my);
        }
        var pose=g.pose();
        pose.pushMatrix();
        pose.translate(cx,t+33);
        pose.scale(1.5f,1.5f);
        center(g,fit(room==null?route:room.name(),(w-(grouped?94:54))*2/3),0,0,INK);
        pose.popMatrix();
        int a=l+23,b=l+w-23;
        g.fill(a,t+49,b,t+50,LINE);
        Row hover=null;
        if (trail) drawTrail(g,a,b,mx,my,now);
        else hover=drawLoot(g,room,a,b,mx,my,now,time);
        int foot=t+h-35;
        if (pages>1) {
            button(g,l+20,foot,19,"<",mx,my);
            center(g,(page+1)+"/"+pages,l+58,foot+5,INK);
            button(g,l+77,foot,19,">",mx,my);
        } else g.text(font,fit(DATE.format(Instant.ofEpochMilli(result.time())),closeLeft()-a-4),a+1,foot+5,0xff79451f,false);
        button(g,closeLeft(),foot,closeWidth(),"Close",mx,my);
        if (hasTrail()) {
            button(g,cx+30,foot,46,trail?"Loot":"Route",mx,my);
            if (mx>=cx+30 && mx<cx+76 && my>=foot && my<foot+18)
                g.setTooltipForNextFrame(Component.literal(trail?"[R] Return to loot":"[R] Visit order and split times"),mx,my);
        }
        g.disableScissor();
        image(g,ROLL,l-17,top-10,w+34,20);
        image(g,ROLL,l-17,bottom-10,w+34,20);
        if (time>.78) {
            float k=smooth((time-.78)/.18);
            float scale=k+.21f*(float)Math.sin(k*Math.PI);
            pose.pushMatrix();pose.translate(b-16,foot+14);pose.scale(scale,scale);
            pose.rotate((1-k)*.32f);
            image(g,SEAL,-18,-20,36,43);
            pose.popMatrix();
        }
        for (int i=0;i<26;i++) {
            double p=(time-.15-(i%7)*.09)/1.32;
            if (p<=0 || p>=1) continue;
            double angle=i*2.39996;
            int x=cx+(int)((w*.36+p*60)*Math.cos(angle));
            int y=t+h/2+(int)((h*.34+p*27)*Math.sin(angle)-p*26);
            sparkle(g,x,y,(int)(Math.sin(p*Math.PI)*(3+i%3)));
        }
        var state=result.status();
        if (state==null && result.checkpoint()==null) {
            CompassButton.slot(g,l-4,bar-3,w+8,24);
            g.text(font,fit("Local only • No verified online run",w),l+1,bar+5,0xffc0c0c0,true);
        } else if (state!=null) {
            boolean actionable=mod.connected() && !state.busy && !state.shared && state.reason==null && !(state.partial && state.accepted);
            boolean overShare=mx>=l+w-82 && mx<l+w && my>=bar && my<bar+18;
            boolean preview=actionable && state.accepted && (confirming || overShare);
            boolean wantsDrops=state.includeDrops!=null?state.includeDrops:mod.shareDrops();
            if (preview && wantsDrops && canShareDrops==null) canShareDrops=Community.canShareDrops(result);
            boolean withDrops=wantsDrops && Boolean.TRUE.equals(canShareDrops);
            int tracked=Community.publicCount(result);
            String coverage=state.pickups==null || state.presetSpots==0?"":
                    " • "+state.pickups.size()+"/"+state.presetSpots+" loot spots";
            String note=state.alreadyLooted?"No score • Respawn timer unchanged":state.reason!=null?"Local only • "+state.reason:
                    state.shared?(state.anonymous?"Shared as Anonymous":"Shared")+" • "+tracked+" items"+coverage:
                    state.partial && state.accepted?"Timer updated • "+state.missing.size()+" unconfirmed • Unranked":
                    !mod.connected()?"Local only • J > Settings":state.busy?"Sending…":
                    confirming?"Publish "+tracked+" items as "+mod.sharingName(state)+"?":state.error!=null?state.error:
                    !state.accepted?"Status not sent":"Private • Timer updated"+coverage;
            CompassButton.slot(g,l-4,bar-3,w+8,24);
            boolean reviewing=confirming && preview;
            g.text(font,fit(note,actionable?w-88:w),l+1,bar+(reviewing?0:5),state.shared?0xff55ff55:0xffffffff,true);
            if (reviewing) {
                boolean stats=mod.shareContents() && state.contents!=null && !Boolean.FALSE.equals(state.includeContents);
                String scope=stats?(withDrops?"Loot details + chest stats":"Totals + chest stats"):
                        withDrops?"Item names, counts and spot numbers":wantsDrops?"Totals only • Details unavailable":"Time and item count only";
                g.text(font,fit(scope,w-88),l+1,bar+10,0xffc0c0c0,true);
            }
            if (actionable) button(g,l+w-82,bar,82,!state.accepted?"Retry timer":confirming?"Publish":"Share run",mx,my);
            if (preview && overShare) {
                String scope=withDrops?"Includes item names, colors, quantities and spot numbers. Only preset pickups count for new runs.":
                    wantsDrops?"No breakdown available for this run. Only totals will be shared.":"Loot details stay private.";
                if (mod.shareContents() && state.contents!=null && !Boolean.FALSE.equals(state.includeContents))
                    scope+=" Chest statistics include initial and remaining item counts on supported trackers.";
                String message="Public • "+mod.sharingName(state)+" • "+duration(result.ticks())+" • "+
                    tracked+" tracked items"+coverage+"\n"+scope;
                g.setTooltipForNextFrame(font.split(Component.literal(message),Math.min(230,width-48)),mx,my);
            }
        }
        if (grouped && my>=t+29 && my<t+47 && (Math.abs(mx-l-32)<11 || Math.abs(mx-l-w+32)<11))
            g.setTooltipForNextFrame(Component.literal("Switch between the run and its rooms"),mx,my);
        else if (hover!=null) hover.item().tooltip(g,mx,my);
    }
}

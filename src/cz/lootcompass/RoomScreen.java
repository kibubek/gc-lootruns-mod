package cz.lootcompass;

import cz.lootcompass.Book.*;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class RoomScreen extends Screen {
    private static final int GREEN=0xff55ff55,GOLD=0xffffaa00,LIGHT=0xffffffff,MUTED=0xffc0c0c0,RED=0xffff6666;
    private final ItemStack doorIcon=Items.OAK_DOOR.getDefaultInstance();
    private enum View { LIST, EDIT, ASSIGN, DELETE, MOVE }
    private final LootCompass mod;
    private final RunScreen parent;
    private final Route route;
    private final Set<Spot> selected=new HashSet<>();
    private final List<Spot> order=new ArrayList<>();
    private record Label(String text,int x,int y,int color) {}
    private final List<Label> labels=new ArrayList<>();
    private View view=View.LIST;
    private int w,h,l,t,rows,page,pages,listPage;
    private Room room;
    private boolean quick,byDistance;
    private EditBox name,x,y,z;
    private Button mode;
    private String error="";
    RoomScreen(LootCompass mod,RunScreen parent) {
        super(Component.literal("Loot Compass • Rooms"));
        this.mod=mod;this.parent=parent;this.route=mod.zone.route();
    }
    private String fit(String text,int width) {
        return font.width(text)<=width?text:font.plainSubstrByWidth(text,Math.max(1,width-8))+"…";
    }
    private void label(String text,int x,int y,int color) {labels.add(new Label(text,x,y,color));}
    private void center(String text,int y,int color) {
        String s=fit(text,w-4);
        label(s,(w-font.width(s))/2,y,color);
    }
    private Button btn(String text,int x,int y,int width,Runnable action) {
        Button b=new CompassButton(fit(text,width-6),l+x,t+y,width,18,action);
        if (font.width(text)>width-6) tip(b,text);
        return addRenderableWidget(b);
    }
    private void tip(Button b,String text){b.setTooltip(Tooltip.create(Component.literal(text)));}
    private EditBox field(String value,int x,int y,int width,String hint,int max) {
        var box=new EditBox(font,l+x,t+y,width,18,Component.literal(hint));
        box.setMaxLength(max);box.setHint(Component.literal(hint));box.setValue(value);
        return addRenderableWidget(box);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){
        if(mod.zone==null || mod.zone.route()!=route || minecraft.player==null) minecraft.gui.setScreen(null);
    }
    @Override public void onClose(){
        switch(view) {
            case LIST -> minecraft.gui.setScreen(parent);
            case MOVE -> {view=View.ASSIGN;init();}
            default -> list();
        }
    }
    private void list(){view=View.LIST;page=listPage;error="";init();}
    @Override protected void init(){
        clearFocus();clearWidgets();labels.clear();
        w=Math.min(426,width-24);h=Math.min(356,height-22);l=(width-w)/2;t=(height-h)/2;
        String head=switch(view){
            case LIST -> "ROOMS";
            case EDIT -> room==null?"NEW ROOM":"EDIT ROOM";
            case ASSIGN,MOVE -> "ASSIGN SPOTS";
            case DELETE -> "UNGROUP ROOM";
        };
        label(head,20,4,LIGHT);
        String subtitle=fit(view==View.ASSIGN?room.door.name:route.name,w-font.width(head)-34);
        label(subtitle,w-font.width(subtitle),4,MUTED);
        switch(view){
            case LIST -> roomList();
            case EDIT -> editor();
            case ASSIGN -> assignList();
            case DELETE,MOVE -> confirm();
        }
    }
    private void paginate(int count,int perPage){
        rows=Math.max(1,perPage);
        pages=Math.max(1,(count+rows-1)/rows);
        page=Math.clamp(page,0,pages-1);
        btn("<",0,h-18,20,()->{page--;init();}).active=page>0;
        btn(">",64,h-18,20,()->{page++;init();}).active=page<pages-1;
        String n=(page+1)+"/"+pages;
        label(n,42-font.width(n)/2,h-13,MUTED);
    }
    private void roomList(){
        paginate(route.rooms.size(),(h-72)/35);
        listPage=page;
        btn("+ Room",0,21,91,()->edit(null));
        int loose=0;
        for (Spot s:route.spots) if (s.owner==null) loose++;
        label("Unassigned  "+loose,99,26,MUTED);
        if(mod.recording() && mod.room()!=null) btn("End room",w-94,21,94,()->{mod.recordRoom(null);init();});
        if(route.rooms.isEmpty()){
            center("Create a room at its entrance.",h/2-12,LIGHT);
            center("Then select spots from your existing route.",h/2+4,MUTED);
        }
        for(int i=page*rows;i<Math.min(route.rooms.size(),(page+1)*rows);i++) {
            Room r=route.rooms.get(i);
            int yy=46+i%rows*35;
            boolean current=mod.room()==r;
            String progress=r.quick?(r.confirmed?"done":"quick"):r.progress();
            String title=(current?(mod.recording()?"REC  ":"> "):"")+r.door.name;
            int edge=w-(mod.recording()?166:120);
            label(fit(title,edge-12),6,yy+5,current?GOLD:r.pending()?LIGHT:GREEN);
            label(fit(progress+"   •   "+r.door.coords(),edge-8),6,yy+18,MUTED);
            tip(btn("Spots "+r.members.size(),edge,yy+7,60,()->pick(r)),"Choose spots for "+r.door.name);
            btn("Edit",edge+63,yy+7,54,()->edit(r));
            if(mod.recording()) tip(btn(current?"Stop":"REC",w-46,yy+7,42,()->{
                mod.recordRoom(current?null:r);minecraft.gui.setScreen(null);
            }),"Start or stop recording spots in this room");
        }
        if (mod.saveFailed()) label("Save failed",91,h-13,RED);
        btn("Back",w-74,h-18,74,this::onClose);
    }
    private void edit(Room r){room=r;quick=r!=null && r.quick;view=View.EDIT;init();}
    private void editor(){
        var pos=minecraft.player.blockPosition();
        label("Name",0,21,MUTED);
        name=field(room==null?route.nextRoomName():room.door.name,0,33,w, "Room name",40);
        setInitialFocus(name);
        label("Entrance   •   X / Y / Z",0,58,MUTED);
        int s=(w-77)/3;
        x=field(""+(room==null?pos.getX():room.door.x),0,70,s,"X",10);
        y=field(""+(room==null?pos.getY():room.door.y),s+3,70,s,"Y",10);
        z=field(""+(room==null?pos.getZ():room.door.z),2*s+6,70,s,"Z",10);
        btn("Here",3*s+9,70,w-3*s-9,()->coords(minecraft.player.blockPosition()));
        mode=btn("",0,95,w,()->{quick=!quick;updateMode();});
        updateMode();
        if(room!=null && room.quick && room.confirmed && h>=195) {
            btn("Mark incomplete",w/2-75,138,150,()->{room.confirmed=false;mod.edited();list();});
        }
        btn("Cancel",0,h-18,65,this::list);
        if(room!=null) btn("Ungroup",w/2-39,h-18,78,()->{view=View.DELETE;init();});
        btn(room==null?"Create":"Save",w-79,h-18,79,this::submit);
    }
    private void updateMode(){
        mode.setMessage(Component.literal("Mode • "+(quick?"Quick":"Detailed")+"   >"));
    }
    private void coords(BlockPos p){
        x.setValue(""+p.getX());y.setValue(""+p.getY());z.setValue(""+p.getZ());
    }
    private void submit(){
        String title=name.getValue().strip();
        if(title.isEmpty()){error="Enter a name.";return;}
        for(Room r:route.rooms) if(r!=room && r.door.name.equalsIgnoreCase(title)){
            error="A room with this name already exists.";return;
        }
        int a,b,c;
        try {
            a=Integer.parseInt(x.getValue().strip());b=Integer.parseInt(y.getValue().strip());c=Integer.parseInt(z.getValue().strip());
            if(Math.abs((long)a)>30000000 || Math.abs((long)c)>30000000 || b< -2048 || b>2047)throw new NumberFormatException();
        } catch(NumberFormatException e) {error="Check the entrance coordinates.";return;}
        boolean fresh=room==null;
        if(fresh) room=route.createRoom(title,a,b,c,quick);
        else {
            room.door=new Spot(title,a,b,c);
            if(room.quick!=quick) room.confirmed=false;
            room.quick=quick;
        }
        error="";
        mod.edited();
        if(fresh) {
            listPage=(route.rooms.size()-1)/Math.max(1,(h-72)/35);
            if(mod.recording()) {mod.recordRoom(room);minecraft.gui.setScreen(null);return;}
            if(!route.spots.isEmpty()) {pick(room);return;}
        }
        list();
    }
    private void pick(Room r){
        view=View.ASSIGN;room=r;page=0;byDistance=true;
        selected.clear();selected.addAll(room.members);sort();init();
    }
    private void sort(){
        order.clear();order.addAll(route.spots);
        if(byDistance) order.sort(Comparator.comparingDouble(s->s.distanceSq(room.door.x+.5,room.door.y,room.door.z+.5)));
    }
    private void assignList(){
        paginate(order.size(),(h-84)/21);
        tip(btn(byDistance?"By distance":"Route order",0,20,72,()->{byDistance=!byDistance;page=0;sort();init();}),
                "Sort by distance from the entrance or by route order");
        tip(btn("Unassigned",75,20,70,()->{for(Spot s:order) if(s.owner==null)selected.add(s);init();}),
                "Add all unassigned spots on the entire route");
        var slice=order.subList(page*rows,Math.min(order.size(),(page+1)*rows));
        boolean full=selected.containsAll(slice);
        tip(btn(full?"− Page":"+ Page",148,20,56,()->{
            if(full) selected.removeAll(slice); else selected.addAll(slice);init();
        }),"Toggle selection on this page");
        btn("Clear all",w-79,20,79,()->{selected.clear();init();});
        label("SPOT",29,45,MUTED);
        boolean coordinates=w>=364;
        if(coordinates) label("X / Y / Z",w-265,45,MUTED);
        label("ROOM",w-165,45,MUTED);
        label("DISTANCE",w-68,45,MUTED);
        if(slice.isEmpty()) center("There are no spots on this route yet.",h/2,MUTED);
        for(int i=0;i<slice.size();i++){
            Spot s=slice.get(i);
            boolean on=selected.contains(s);
            int yy=58+i*21;
            String group=s.owner==null?"—":s.owner.door.name;
            String d=Math.round(Math.sqrt(s.distanceSq(room.door.x+.5,room.door.y,room.door.z+.5)))+" m";
            tip(btn(on?"✓":" ",0,yy,22,()->toggle(s)),s.name+" • "+s.coords());
            label(fit(s.name,w-(coordinates?298:198)),29,yy+5,on?GREEN:LIGHT);
            if(coordinates) label(fit(s.coords(),96),w-265,yy+5,MUTED);
            label(fit(group,89),w-165,yy+5,s.owner==null?MUTED:s.owner==room?GREEN:GOLD);
            label(d,w-8-font.width(d),yy+5,MUTED);
        }
        btn("Cancel",w-165,h-18,64,this::list);
        btn("Save ("+selected.size()+")",w-98,h-18,98,()->{
            if(selected.stream().anyMatch(s->s.owner!=null && s.owner!=room)) {view=View.MOVE;init();}
            else applySelection();
        });
    }
    private void toggle(Spot s){if(!selected.add(s))selected.remove(s);init();}
    private void applySelection(){
        route.assign(room,selected);mod.edited();list();
    }
    private void confirm(){
        boolean move=view==View.MOVE;
        long other=selected.stream().filter(s->s.owner!=null && s.owner!=room).count();
        center(move?"Move spots from other rooms?":"Ungroup "+room.door.name+"?",h/2-28,GOLD);
        center(move?"Spots to move  "+other:"All spots will stay on the route.",h/2-11,MUTED);
        btn("Cancel",w/2-91,h/2+14,88,this::onClose);
        btn("Confirm",w/2+3,h/2+14,88,()->{
            if(move) applySelection();
            else {route.ungroup(room);mod.edited();list();}
        });
    }
    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event,boolean twice){
        int offset=(int)event.y()-t-58;
        if(view==View.ASSIGN && event.button()==InputConstants.MOUSE_BUTTON_LEFT && event.x()>=l+23 && event.x()<l+w && offset>=0 &&
                offset<rows*21 && offset%21<18 && page*rows+offset/21<order.size()){
            toggle(order.get(page*rows+offset/21));return true;
        }
        return super.mouseClicked(event,twice);
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if((view!=View.LIST && view!=View.ASSIGN)||pages<=1||dy==0)return false;
        page=Math.clamp(page+(dy<0?1:-1),0,pages-1);init();return true;
    }
    @Override public boolean keyPressed(KeyEvent event){
        if(view==View.EDIT && event.isConfirmation()){submit();return true;}
        return super.keyPressed(event);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float dt){
        CompassButton.panel(g,l,t,w,h);
        g.item(doorIcon,l,t);
        if(view==View.LIST || view==View.ASSIGN){
            boolean assign=view==View.ASSIGN;
            int n=assign?order.size():route.rooms.size();
            for(int i=0;i<rows && page*rows+i<n;i++){
                int yy=t+(assign?58+i*21:46+i*35);
                boolean on=assign && selected.contains(order.get(page*rows+i));
                CompassButton.slot(g,l,yy,w,assign?18:32);
                if(assign && mx>=l && mx<l+w && my>=yy && my<yy+18)
                    g.outline(l,yy,w,18,LIGHT);
                if(on) g.fill(l+23,yy+2,l+25,yy+16,GREEN);
            }
        }
        for(var a:labels)g.text(font,a.text(),l+a.x(),t+a.y(),a.color(),true);
        if(view==View.EDIT) {
            String hint=quick?"Enter the room and confirm it with "+mod.doneKey()+".":"Check off each spot inside the room.";
            g.centeredText(font,fit(hint,w-8),width/2,t+120,MUTED);
        }
        if (!error.isBlank()) g.centeredText(font,error,width/2,t+h-32,RED);
        super.extractRenderState(g,mx,my,dt);
    }
}

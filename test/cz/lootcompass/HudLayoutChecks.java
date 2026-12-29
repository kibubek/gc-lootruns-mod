package cz.lootcompass;

import cz.lootcompass.HudLayout.Box;
import cz.lootcompass.HudLayout.Part;
import java.nio.file.Files;
import java.util.List;
import static cz.lootcompass.HudLayout.Part.*;
import static cz.lootcompass.HudLayout.ROWS;

final class HudLayoutChecks {
    static void run() throws Exception {
        int w=320,h=240;
        // Existing presets should still fit around the hotbar and keep their original margins.
        assert new HudLayout(0).box(RUN,w,h,0).equals(new Box(82,8,156,44,1f));
        assert new HudLayout(1).box(RUN,w,h,0).x()==6;
        assert new HudLayout(2).box(RUN,w,h,0).x()==158;
        var old=new HudLayout(3);
        assert old.box(RUN,w,h,0).equals(new Box(82,136,156,44,1f));
        assert old.box(RUN,w,h,2).equals(new Box(82,96,156,84,1f));
        var fallback=old.box(STATUS,w,h,0);
        assert fallback.y()>=18 && !fallback.overlaps(82,74,156,106);
        assert fallback.equals(old.chatStatus(w,h));

        var layout=new HudLayout(0);
        assert layout.box(STATUS,w,h,0).equals(new Box(170,126,144,54,1f));
        var moved=layout.copy();
        moved.place(RUN,w,h,15,72,110);
        var clear=moved.box(STATUS,w,h,0);
        assert clear.y()>=18 && !clear.overlaps(15,72,172,117);
        layout.place(STATUS,w,h,66,159,150);
        var status=layout.box(STATUS,w,h,0);
        assert status.equals(new Box(66,159,216,81,1.5f));
        var chat=layout.chatStatus(w,h);
        assert chat.equals(new Box(66,139,216,81,1.5f));
        assert HudLayout.endHit(chat,chat.x()+116,chat.y()+50);
        assert HudLayout.endHit(chat,chat.x()+208,chat.y()+76);
        assert !HudLayout.endHit(chat,chat.x()+115,chat.y()+51);
        assert !HudLayout.endHit(chat,chat.x()+209,chat.y()+51);
        assert !HudLayout.endHit(chat,chat.x()+116,chat.y()+77);
        assert !HudLayout.endHit(chat,chat.x()+116,chat.y()+49);
        layout.place(RUN,w,h,40,52,100);
        var original=layout.box(RUN,w,h,ROWS);
        assert original.x()==40 && original.y()==52;
        for(var panel:List.of(QUICK,RECORDING)){
            var inherited=layout.box(panel,w,h,0);
            assert inherited.x()==original.x() && inherited.y()==original.y();
        }
        // Moving through a doorway changes the number of visible rows, never the chosen anchor.
        for(int rows=0;rows<ROWS;rows++) {
            var shorter=layout.box(RUN,w,h,rows);
            assert shorter.x()==original.x() && shorter.y()==original.y() && shorter.h()<original.h();
        }
        var draft=layout.copy();
        draft.resize(RUN,w,h,10);
        var larger=draft.box(RUN,w,h,ROWS);
        assert larger.scale()==1.1f && larger.w()>original.w() && larger.h()>original.h();
        assert Math.abs(2*(larger.x()-original.x())+larger.w()-original.w())<=1;
        assert Math.abs(2*(larger.y()-original.y())+larger.h()-original.h())<=1;
        draft.toggleSplit(w,h);
        assert draft.box(STATUS,w,h,0).equals(status);
        draft.resize(STATUS,w,h,-20);
        assert draft.percent(STATUS)==130 && layout.percent(STATUS)==150 && draft.percent(ARROW)==110;
        assert !layout.split && layout.box(RUN,w,h,ROWS).equals(original);

        layout.toggleSplit(w,h);
        assert layout.split && layout.panels(w,h,0).size()==2;
        var arrow=layout.box(ARROW,w,h,ROWS);
        var target=layout.box(TARGET,w,h,ROWS);
        var room=layout.box(ROOM,w,h,ROWS);
        assert layout.panels(w,h,ROWS).equals(List.of(arrow,target,room));
        assert arrow.x()==original.x() && target.x()==arrow.x()+arrow.w();
        assert room.x()==arrow.x() && room.y()==target.y()+target.h();
        var shrinking=new HudLayout(0);
        shrinking.toggleSplit(430,260);
        var smaller=shrinking.panels(w,h,ROWS);
        assert smaller.get(0).x()+smaller.get(0).w()==smaller.get(1).x();
        assert smaller.get(1).y()+smaller.get(1).h()==smaller.get(2).y();
        shrinking.place(ARROW,w,h,4,43,160);
        var changed=shrinking.panels(680,340,2);
        assert changed.get(1).y()+changed.get(1).h()==changed.get(2).y();
        for(int rows=1;rows<ROWS;rows++) {
            var shorter=layout.box(ROOM,w,h,rows);
            assert shorter.x()==room.x() && shorter.y()==room.y() && shorter.h()<room.h();
        }
        assert arrow.contains(arrow.x(),arrow.y()) && !arrow.contains(target.x(),target.y());
        assert !target.overlaps(arrow.x(),arrow.y(),arrow.w(),arrow.h());
        layout.place(ARROW,w,h,-20,500,500);
        assert layout.percent(ARROW)==HudLayout.MAX;
        assert layout.box(TARGET,w,h,ROWS).equals(target) && layout.box(ROOM,w,h,ROWS).equals(room);
        layout.place(QUICK,w,h,136,60,125);
        layout.place(RECORDING,w,h,100,95,95);
        layout.resize(RECORDING,w,h,-200);
        assert layout.percent(RECORDING)==HudLayout.MIN && layout.percent(QUICK)==125;

        // Changing resolution or GUI scale must keep every widget on screen without rewriting preferences.
        for(int[] size:new int[][]{{320,240},{1280,720},{160,82}}) {
            int width=size[0],height=size[1];
            var corner=layout.box(ARROW,width,height,ROWS);
            assert corner.x()==0 && corner.y()+corner.h()==height;
            for(Part part:Part.values()) {
                var b=layout.box(part,width,height,ROWS);
                assert b.x()>=0 && b.y()>=0 && b.x()+b.w()<=width && b.y()+b.h()<=height : part;
            }
        }
        assert layout.percent(ARROW)==HudLayout.MAX;
        var discarded=layout.copy();
        discarded.place(ARROW,w,h,2,3,100);
        discarded.toggleSplit(w,h);
        assert !discarded.split && discarded.panels(w,h,ROWS).size()==1;
        assert layout.split && layout.percent(ARROW)==HudLayout.MAX;

        var file=Files.createTempFile("loot-hud",".json");
        try {
            Files.writeString(file,"{\"zones\":{},\"hud\":3}");
            var book=Book.read(file);
            assert book.hud==3 && book.hudLayout==null;
            book.hudLayout=layout;
            book.save(file);
            var saved=Book.read(file).hudLayout;
            assert saved.split;
            for(Part part:Part.values()) {
                assert saved.box(part,w,h,ROWS).equals(layout.box(part,w,h,ROWS)) : part;
                assert saved.box(part,854,480,ROWS).equals(layout.box(part,854,480,ROWS)) : part;
            }
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(file.resolveSibling(file.getFileName()+".bak"));
        }
        System.out.println("OK: HUD presets, separate panels, scaling, active run button, screen bounds, isolated drafts and persistence");
    }
}

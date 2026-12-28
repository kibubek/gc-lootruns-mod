package cz.lootcompass;

import cz.lootcompass.Book.*;
import static cz.lootcompass.Book.Gates.Action.*;

final class GateStartChecks {
    static void run() throws Exception {
        var gates=new Gates();
        var zone=new Zone();
        String chaos="minecraft:world_chaos";
        GateCraftRoutes.install(zone,"gatecraft.cz",chaos,false);
        Route chest=zone.route();
        assert GateCraftRoutes.chestStart(chest,chaos);
        // Arrive directly in Pale Cave, with a different preset selected and a screen open.
        assert gates.update(zone,null,-77,82,-236,false)==NONE && zone.route()==chest;
        assert gates.update(zone,null,-77,82,-236,true)==START;
        Route cave=zone.route();
        assert "pale-cave".equals(GateCraftRoutes.identify(cave,chaos));
        assert gates.update(zone,cave,-77,82,-236,true)==NONE;
        assert gates.update(zone,cave,-80,82,-236,true)==NONE;
        assert gates.update(zone,cave,-77,82,-236,false)==NONE;
        assert gates.update(zone,cave,-77,82,-236,true)==FINISH;
        assert gates.update(zone,null,-77,82,-236,true)==NONE;
        zone.selected=0;
        assert gates.update(zone,null,-77,82,-236,true)==NONE && zone.route()==chest;
        gates.reset(); // Dimension change clears the old position, even at identical coordinates.
        assert gates.update(zone,null,-77,82,-236,true)==START && zone.route()==cave;

        zone=new Zone();
        Route other=zone.create("Other");
        other.startPoint=new Spot("Start",30,10,0);
        other.finishPoint=new Spot("End",40,10,0);
        Route local=zone.create("Local");
        local.startPoint=new Spot("Start",0,10,0);
        local.spots.add(new Spot("Target",7,10,0));
        Route empty=zone.create("No targets");
        empty.startPoint=new Spot("Start",0,10,0);
        gates.reset();
        assert gates.update(zone,null,3,10,0,true)==NONE;
        assert gates.update(zone,null,2,11,-2,false)==NONE && zone.route()==empty;
        assert gates.update(zone,null,2,11,-2,true)==START && zone.route()==local;
        local.begin(false,null);
        local.ticks=120;
        assert gates.update(zone,local,30,10,0,true)==NONE && zone.route()==local;
        assert gates.update(zone,null,30,10,0,true)==NONE; // Pausing inside another start.
        gates.occupy(0,10,0); // Manual Resume while a menu has deferred entry.
        local.begin(true,null);
        assert gates.update(zone,local,0,10,0,true)==NONE && local.ticks==120;
        assert gates.update(zone,null,0,10,0,true)==NONE;
        assert gates.update(zone,null,3,10,0,true)==NONE;
        assert gates.update(zone,null,0,10,0,true)==START;
        local.begin(false,null);
        assert local.ticks==0 && local.history.getFirst().ticks()==120;

        // Stopping a recording doesn't start a run underfoot. An overlapping selection wins on re-entry.
        gates.occupy(30,10,0);
        assert gates.update(zone,null,30,10,0,true)==NONE;
        local.startPoint=new Spot("Start",30,10,0);
        assert gates.update(zone,null,30,10,0,true)==NONE;
        assert gates.update(zone,null,35,10,0,true)==NONE;
        assert gates.update(zone,null,30,10,0,true)==START && zone.route()==local;
        System.out.println("OK: automatic route selection, dimension arrival, menus, pause, Resume and loop finish");
    }
}

package cz.lootcompass;

import cz.lootcompass.Book.*;
import java.util.*;

final class DimensionExitChecks {
    static void run() throws Exception {
        String server="play.gatecraft.cz",from="minecraft:world_chaos",to="minecraft:lobby";
        Object session=new Object();
        var exit=new DimensionExit();
        var zone=new Zone();
        GateCraftRoutes.install(zone,server,from,false);
        Route route=zone.route();
        route.begin(false,from);
        route.ticks=120;
        Spot spot=route.spots.getFirst();
        spot.done=true;
        route.evidence.found(spot);
        route.evidence.pickup(spot);
        route.evidence.started=true;
        route.loot.put("Coin",3);
        route.recordDrop(1,"Coin",3);
        exit.leave(null,server,from,session); // paused or recording
        assert exit.arrive(to,session)==null;
        exit.leave(route,server,from,session);
        assert exit.arrive(from,session)==null; // respawn in the same dimension
        assert exit.arrive(to,session)==null;
        exit.leave(route,server,from,session);
        assert exit.arrive(null,null)==null;
        assert exit.arrive(to,new Object())==null; // reconnect, even under the same server address
        assert exit.arrive(to,session)==null && route.history.isEmpty();

        exit.leave(route,server,from,session);
        assert exit.arrive(null,null)==null;
        exit.leave(null,null,null,null); // transient world-loading tick
        var old=exit.arrive(to,session);
        assert old.route()==route && old.server().equals(server);
        old.route().finish(true);
        assert exit.arrive(to,session)==null;
        exit.leave(route,server,from,session);
        assert exit.arrive(to,session)==null;
        assert route.finished && route.history.size()==1;
        Report report=route.history.getFirst();
        assert report.partial() && report.status().id.equals(route.evidence.id) && !report.status().shared;
        assert report.status().missing.size()==route.spots.size()-1 && !report.status().missing.contains(1);
        assert report.status().pickups.keySet().equals(Set.of(1));
        assert report.loot().equals(Map.of("Coin",3)) && report.ticks()==120 && !route.canResume(report);
        assert report.legs().getLast().to().equals("Ended early");
        System.out.println("OK: dimension transfer ends one active run, same-world respawn and reconnect stay paused");
    }
}

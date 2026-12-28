package cz.lootcompass;

import cz.lootcompass.Book.*;
import java.util.*;
import java.nio.file.Files;

final class PresetExtrasChecks {
    static void run() throws Exception {
        var book=new Book();
        var zone=new Zone();
        book.zones.put("test",zone);
        String inferno="minecraft:world_inferno_2";
        GateCraftRoutes.install(zone,"gatecraft.cz",inferno,false);
        Route route=zone.routes.getLast();
        Spot extra=new Spot("My extra",12,34,56);
        extra.kind=Kind.CHEST;
        extra.trigger=Trigger.OPEN;
        route.spots.addFirst(extra);
        Spot last=route.spots.getLast();
        route.begin(false,inferno);
        Evidence e=route.evidence;
        assert e.spots==107 && e.route.equals("wither-dungeon") && e.number(extra,route)==0;
        assert !e.unavailable(extra);
        e.found(extra); e.pickup(extra);
        route.loot.put("Private",20);
        route.recordDrop(0,"Private",15);
        route.recordDrop(111,"Private",5);
        assert e.partial(route).reason.equals("No verified pickups");
        for (Spot s:e.required) {s.done=true;e.found(s);}
        e.pickup(last);
        route.loot.put("Gold",4);
        route.recordDrop(107,"Gold",4);
        route.ticks=12000;
        assert route.readyToFinish() && !route.complete() && e.result(route).id!=null;
        route.finish();
        var report=route.history.getFirst();
        assert Community.publicCount(report)==4 && report.loot().size()==2;
        assert Community.publicDrops(report).equals(List.of(new Drop(107,"Gold",4,0xffffff)));
        assert report.status().pickups.keySet().equals(Set.of(107));
        long first=report.status().pickups.get(107);
        assert report.status().ages(first+8500).equals(Map.of(107,8500L));
        var path=Files.createTempFile("extra-spots",".json");
        try {
            book.save(path);
            var history=Book.read(path).zones.get("test").routes.getLast().history;
            assert Community.publicCount(history.getFirst())==4;
            assert history.getFirst().status().ages(first+9000).equals(Map.of(107,9000L));
        } finally {Files.deleteIfExists(path);Files.deleteIfExists(path.resolveSibling(path.getFileName()+".bak"));}
        route.begin(false,inferno);
        e=route.evidence;
        Spot firstSpot=e.required.getFirst();
        e.found(firstSpot);e.pickup(firstSpot);
        firstSpot.done=true;
        route.ticks=400;
        route.loot.put("Gold",1);
        route.recordDrop(1,"Gold",1);
        assert e.unavailable(last);
        var partial=e.result(route);
        assert partial.atFinish && partial.partial && partial.id!=null && partial.missing.size()==106;
        assert partial.missing.getFirst()==2 && partial.missing.getLast()==107;
        route.spots.remove(last);
        assert e.result(route).id==null;
        route.spots.add(last);
        route.spots.add(last);
        assert GateCraftRoutes.identify(route,inferno)==null;

        var chaos=new Zone();
        String dim="minecraft:world_chaos";
        GateCraftRoutes.install(chaos,"gatecraft.cz",dim,false);
        var maze=chaos.routes.stream().filter(r->r.name.equals("Chaos Maze")).findFirst().orElseThrow();
        maze.spots.addFirst(extra);
        assert !GateCraftRoutes.startsAt(maze,dim,s->s==extra);
        assert GateCraftRoutes.startsAt(maze,dim,s->s==maze.spots.getLast());
        maze.begin(false,dim);
        assert maze.evidence.spots==45;
        maze.evidence.required.forEach(s->s.done=true);
        assert maze.readyToFinish();
        maze.spots.addAll(chaos.routes.getFirst().spots);
        assert GateCraftRoutes.identify(maze,dim)==null;
        System.out.println("OK: optional waypoints, canonical loot only, partial finishes, pickup times and mixed presets");
    }
}

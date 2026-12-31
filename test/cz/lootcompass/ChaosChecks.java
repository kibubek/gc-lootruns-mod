package cz.lootcompass;

import com.google.gson.JsonParser;
import cz.lootcompass.Book.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class ChaosChecks {
    private static final String SERVER="gatecraft.cz:27770",CHAOS="minecraft:world_chaos",INFERNO="minecraft:world_inferno_2";
    private static final String MINES="minecraft:world_mines";

    static void run() throws Exception {
        assert Community.resetLabel(7200).equals("Reset 2:00:00");
        assert Community.resetLabel(3661).equals("Reset 1:01:01");
        assert Community.resetLabel(3599).equals("Reset 59:59");
        checkPack("gatecraft-chaos.json",CHAOS);
        checkPack("gatecraft-mining.json",MINES);
        checkPack("gatecraft-frost.json",Frost.WORLD);
        checkFrost();
        checkCopper();
        checkChaos();
    }

    // Check the actual distributed files. Gson ignores unknown fields when reading a Route.
    private static void checkPack(String file,String dimension) throws Exception {
        try (var in=ChaosChecks.class.getResourceAsStream("/assets/lootcompass/"+file)) {
            assert in!=null;
            var pack=JsonParser.parseString(new String(in.readAllBytes(),StandardCharsets.UTF_8)).getAsJsonObject();
            assert pack.keySet().equals(Set.of("dimension","presets"));
            assert dimension.equals(pack.get("dimension").getAsString());
            for (var element:pack.getAsJsonArray("presets")) {
                var preset=element.getAsJsonObject();
                var route=preset.getAsJsonObject("route");
                if (preset.get("id").getAsString().equals("pale-cave")) {
                    assert preset.keySet().equals(Set.of("id","route"));
                    assert route.keySet().equals(Set.of("name","spots","rooms","startPoint","finishPoint"));
                    for (String gate:List.of("startPoint","finishPoint"))
                        assert route.getAsJsonObject(gate).keySet().equals(Set.of("name","x","y","z"));
                } else {
                    assert preset.keySet().equals(Set.of("id","route","chestStart"));
                    assert preset.get("chestStart").getAsBoolean();
                    assert route.keySet().equals(Set.of("name","spots","rooms"));
                }
                assert route.getAsJsonArray("rooms").size()==0;
                for (var spot:route.getAsJsonArray("spots"))
                    assert spot.getAsJsonObject().keySet().equals(Set.of("name","x","y","z","kind","trigger","roomId"));
            }
        }
    }

    private static void checkChaos() throws Exception {
        var zone=new Zone();
        assert GateCraftRoutes.available(SERVER,CHAOS) && !GateCraftRoutes.available(SERVER,null);
        assert GateCraftRoutes.install(zone,"gatecraft.cz.example",CHAOS,false)==0;
        assert GateCraftRoutes.install(zone,SERVER,"minecraft:world_chaosphere",false)==0;
        assert GateCraftRoutes.install(zone,SERVER,CHAOS,false)==5;
        assert GateCraftRoutes.install(zone,SERVER,CHAOS,false)==0;
        var ids=List.of("enderie","marshes-of-oblivion","skeledar","chaos-maze","pale-cave");
        var names=List.of("Enderia","Marshes of Oblivion","Skeledar","Chaos Maze","Pale Cave");
        assert zone.importedPresets.size()==ids.size()+1 && zone.importedPresets.containsAll(ids)
                && zone.importedPresets.contains("chaos-maze@45");
        checkMazeUpgrade();
        assert zone.routes.stream().map(r->r.name).toList().equals(names);
        // Earlier installs should gain only the routes added since they were last used.
        for (int known:List.of(2,3,4)) {
            var upgrade=new Zone();
            upgrade.importedPresets.addAll(ids.subList(0,known));
            upgrade.routes.addAll(zone.routes.subList(0,known));
            upgrade.selected=known-1;
            var previous=upgrade.route();
            String original=previous.name;
            previous.name="My "+original;
            previous.spots.getFirst().done=true;
            assert GateCraftRoutes.install(upgrade,SERVER,CHAOS,false)==names.size()-known;
            assert upgrade.routes.size()==names.size() && upgrade.route()==previous && previous.done()==1 && previous.name.equals("My "+original);
            assert upgrade.routes.subList(known,names.size()).stream().map(r->r.name).toList().equals(names.subList(known,names.size()));
            assert GateCraftRoutes.install(upgrade,SERVER,CHAOS,false)==0;
            previous.spots.getFirst().done=false;
            previous.name=original;
        }
        for (Route r:zone.routes) {
            if (r.name.equals("Pale Cave")) {
                checkPale(r);
                continue;
            }
            boolean enderia=r.name.equals("Enderia");
            boolean skeledar=r.name.equals("Skeledar");
            boolean maze=r.name.equals("Chaos Maze");
            String id=ids.get(names.indexOf(r.name));
            int n=enderia?10:skeledar?15:maze?45:46;
            assert r.total()==n && r.spots.size()==n && r.done()==0 && r.history.isEmpty() && r.loot.isEmpty();
            assert r.startPoint==null && r.finishPoint==null && GateCraftRoutes.chestStart(r,CHAOS);
            assert GateCraftRoutes.identify(r,INFERNO)==null && GateCraftRoutes.identify(r,null)==null;
            assert !GateCraftRoutes.chestStart(r,INFERNO) && GateCraftRoutes.missing(r,INFERNO,_->false).isEmpty();
            for (int i=0;i<n;i++) {
                var s=r.spots.get(i);
                assert s.name.equals("Chest "+(i+1)) && s.type()==Kind.CHEST && s.trigger==Trigger.OPEN && !s.unavailable;
            }
            Spot first=r.spots.getFirst();
            if (skeledar) {
                // Public numbering from https://vlkodlak148.github.io/Gatecraft-Coords/chaosphere/Skeledar.html
                int[][] expected={{878,76,1897},{828,73,1948},{917,30,1948},{889,84,1967},{889,84,1929},
                        {889,105,1931},{889,105,1965},{787,65,1981},{787,65,1987},{734,107,2061},
                        {658,88,2016},{689,107,2045},{689,107,1987},{698,73,1948},{767,113,1874}};
                for (int i=0;i<expected.length;i++) {
                    Spot chest=r.spots.get(i);
                    assert chest.x==expected[i][0] && chest.y==expected[i][1] && chest.z==expected[i][2];
                }
                assert !GateCraftRoutes.startsAt(r,CHAOS,s->s.x==767 && s.y==73 && s.z==1872);
            } else if (maze) {
                // Preserve the published numbering for 1–43, then append the two new chests.
                int[][] expected={{-247,78,329},{-373,79,281},{-411,80,344},{-393,80,448},{-347,79,407},
                        {-315,80,451},{-14,78,54},{-50,80,1},{-174,79,46},{-211,78,39},
                        {-241,78,73},{-275,77,13},{-271,78,146},{-190,79,104},{-150,80,155},
                        {-171,107,190},{-183,105,196},{-186,105,201},{-164,108,198},{-152,81,211},
                        {-215,80,447},{-158,79,468},{2,80,503},{-14,79,315},{-60,79,226},
                        {-126,80,191},{-133,73,274},{-173,81,269},{-34,79,167},{-362,89,351},
                        {-380,89,351},{-374,110,354},{-264,78,579},{-457,78,219},{-529,83,93},
                        {-508,82,0},{-414,85,64},{-414,85,128},{-414,112,96},{-385,100,79},
                        {-443,100,113},{-414,136,79},{-414,86,103},{-180,72,-68},{-166,72,-40}};
                assert expected.length==r.spots.size();
                for (int i=0;i<expected.length;i++) {
                    Spot chest=r.spots.get(i);
                    assert chest.x==expected[i][0] && chest.y==expected[i][1] && chest.z==expected[i][2] : chest.name;
                }
                assert !GateCraftRoutes.startsAt(r,CHAOS,s->s.x==-438 && s.y==71 && s.z==413);
                assert !GateCraftRoutes.startsAt(r,CHAOS,s->s.x==-14 && s.y==76 && s.z==381);
            } else assert first.x==(enderia?-1808:-1543) && first.y==(enderia?92:85) && first.z==(enderia?-1329:-105);
            first.name="Private spot";
            r.name="Renamed "+id;
            r.spots.get(1).unavailable=true;
            r.spots.getLast().unavailable=true;
            Collections.reverse(r.spots);
            assert id.equals(GateCraftRoutes.identify(r,CHAOS));
            for (Spot chest:r.spots) assert GateCraftRoutes.startsAt(r,CHAOS,s->s==chest);
            assert !GateCraftRoutes.startsAt(r,CHAOS,s->s.x==0 && s.y==0 && s.z==0);
            assert GateCraftRoutes.missing(r,CHAOS,s->!s.unavailable).equals(List.of(2,n));
            assert GateCraftRoutes.missing(r,CHAOS,_->true).isEmpty();
            r.startPoint=new Spot("Start",1,2,3);
            assert !GateCraftRoutes.chestStart(r,CHAOS);
            r.finishPoint=r.startPoint;
            r.startPoint=null;
            assert !GateCraftRoutes.chestStart(r,CHAOS);
            r.finishPoint=null;
            first.x++;
            assert GateCraftRoutes.identify(r,CHAOS)==null && !GateCraftRoutes.startsAt(r,CHAOS,s->s==first);
            first.x--;
            Spot replaced=r.spots.set(0,first);
            assert GateCraftRoutes.identify(r,CHAOS)==null;
            r.spots.set(0,replaced);
            var room=r.createRoom("Room",1,2,3,false);
            r.assign(room,Set.of(first));
            assert GateCraftRoutes.startsAt(r,CHAOS,s->s==first);
            room.quick=true;
            assert GateCraftRoutes.identify(r,CHAOS)==null;
            room.quick=false;
        }
        var existing=new Zone();
        var personal=zone.routes.getFirst();
        existing.routes.add(personal);
        assert GateCraftRoutes.install(existing,SERVER,CHAOS,false)==4;
        assert existing.route()==personal && existing.routes.size()==5;
        existing.routes.removeLast();
        assert GateCraftRoutes.install(existing,SERVER,CHAOS,false)==0;
        assert GateCraftRoutes.install(existing,SERVER,CHAOS,true)==2;
        assert existing.route()==personal && existing.routes.size()==6;
        assert existing.routes.getLast().name.equals("Pale Cave");
        for (Route restored:existing.routes.subList(1,existing.routes.size())) {
            assert restored.spots.getFirst().name.equals(restored.name.equals("Pale Cave")?"Barrel 1":"Chest 1") && restored.rooms.isEmpty();
            assert restored.spots.stream().noneMatch(s->s.done || s.unavailable);
        }
        assert GateCraftRoutes.install(existing,SERVER,CHAOS,true)==0;
        var inferno=new Zone();
        assert GateCraftRoutes.install(inferno,SERVER,INFERNO,false)==2;
        for (Route r:inferno.routes) {
            assert GateCraftRoutes.identify(r,CHAOS)==null && !GateCraftRoutes.chestStart(r,INFERNO);
        }
        System.out.println("OK: Chaosphere chests and Pale Cave loop, Mining chests, preset upgrades, dimension isolation, missing IDs and restore");
    }

    private static void checkCopper() throws Exception {
        var zone=new Zone();
        assert GateCraftRoutes.install(zone,"other.example",MINES,false)==0;
        assert GateCraftRoutes.install(zone,SERVER,MINES,false)==1;
        assert GateCraftRoutes.install(zone,SERVER,MINES,false)==0;
        Route r=zone.route();
        assert r.name.equals("Copper Dungeon") && r.startPoint==null && r.finishPoint==null;
        assert GateCraftRoutes.chestStart(r,MINES) && GateCraftRoutes.identify(r,CHAOS)==null;
        int[][] points={{-230,58,-202},{-220,47,-203},{-226,43,-227},{-221,38,-211},
                {-198,59,-235},{-197,56,-212},{-226,52,-236}};
        checkRecorded(r,MINES,"copper-dungeon",Kind.CHEST,points);
    }

    private static void checkFrost() throws Exception {
        var zone=new Zone();
        String world=Frost.WORLD;
        assert GateCraftRoutes.install(zone,"example.org",world,false)==0;
        assert GateCraftRoutes.install(zone,SERVER,world,false)==3;
        assert GateCraftRoutes.install(zone,SERVER,world,false)==0;
        var seen=new HashSet<String>();
        for (var r:zone.routes) {
            assert GateCraftRoutes.chestStart(r,world);
            assert GateCraftRoutes.identify(r,MINES)==null;
            assert StartNotices.supported(GateCraftRoutes.identify(r,world));
            for (Spot s:r.spots) assert seen.add(s.x+"/"+s.y+"/"+s.z);
            assert !GateCraftRoutes.startsAt(r,world,s->s.x==533 && s.y==68 && s.z==-869);
        }
        assert seen.size()==17;
        assert zone.routes.get(0).name.equals("Pillager Village");
        checkRecorded(zone.routes.get(0),world,"pillager-village",Kind.CHEST,
                new int[][]{{250,71,-497},{218,70,-467},{210,72,-407},{305,72,-454},
                        {368,70,-369},{336,72,-370},{315,71,-392},{288,72,-418},{295,72,-424}});
        assert zone.routes.get(1).name.equals("Pillager Tree");
        checkRecorded(zone.routes.get(1),world,"pillager-tree",Kind.CHEST,
                new int[][]{{273,70,-456},{274,70,-452},{278,70,-451},{279,70,-455}});
        assert zone.routes.get(2).name.equals("Christmas Village Tree");
        checkRecorded(zone.routes.get(2),world,"christmas-village-tree",Kind.CHEST,
                new int[][]{{701,72,-684},{702,72,-680},{706,72,-679},{707,72,-683}});
        System.out.println("OK: 17 Frost chests start only their own route, separate from the event");
    }

    private static void checkPale(Route r) throws Exception {
        assert r.loop() && !GateCraftRoutes.chestStart(r,CHAOS) && GateCraftRoutes.identify(r,MINES)==null;
        for (Spot gate:List.of(r.startPoint,r.finishPoint))
            assert gate.x==-77 && gate.y==82 && gate.z==-236;
        var gates=new Gates();
        assert gates.update(r,-81,82,-236,false,true)==Gates.Action.NONE;
        assert gates.update(r,-77,82,-236,false,true)==Gates.Action.START;
        assert gates.update(r,-77,82,-236,true,true)==Gates.Action.NONE;
        int[][] points={{-26,88,-236},{-8,88,-252},{3,88,-216},{-2,87,-188},{-22,87,-174},
                {-41,87,-264},{-41,106,-298},{-48,93,-325},{-18,103,-341}};
        checkRecorded(r,CHAOS,"pale-cave",Kind.BARREL,points);
        assert gates.update(r,-81,82,-236,true,true)==Gates.Action.NONE;
        assert gates.update(r,-77,82,-236,true,true)==Gates.Action.FINISH;
    }

    private static void checkRecorded(Route r,String dim,String id,Kind kind,int[][] points) throws Exception {
        assert id.equals(GateCraftRoutes.identify(r,dim));
        assert r.spots.size()==points.length && r.done()==0 && r.loot.isEmpty() && r.history.isEmpty();
        for (int i=0;i<points.length;i++) {
            Spot s=r.spots.get(i);
            assert s.x==points[i][0] && s.y==points[i][1] && s.z==points[i][2];
            assert s.name.equals(kind.label+" "+(i+1)) && s.type()==kind && s.trigger==Trigger.OPEN;
            assert GateCraftRoutes.spotNumber(r,dim,s)==i+1;
            assert GateCraftRoutes.startsAt(r,dim,candidate->candidate==s)==(kind==Kind.CHEST);
        }
        // A recorder already has this route. Keep its progress, even after reordering and renaming.
        Collections.reverse(r.spots);
        r.name="My "+r.name;
        r.begin(false,dim);
        Spot last=r.spots.getFirst();
        last.done=true;
        r.evidence.found(last);
        r.evidence.pickup(last);
        r.loot.put("Item",1);
        r.ticks=120;
        var existing=new Zone();
        existing.routes.add(r);
        int added=dim.equals(CHAOS)?4:dim.equals(Frost.WORLD)?2:0;
        assert GateCraftRoutes.install(existing,SERVER,dim,false)==added;
        assert GateCraftRoutes.install(existing,SERVER,dim,false)==0;
        assert existing.routes.size()==added+1 && existing.route()==r && last.done;
        var partial=r.evidence.partial(r);
        assert partial.id!=null && id.equals(partial.route) && partial.partial;
        assert partial.missing.size()==points.length-1 && partial.pickups.keySet().equals(Set.of(points.length));
        assert partial.missing.getFirst()==1 && partial.missing.getLast()==points.length-1;
    }

    private static void checkMazeUpgrade() throws Exception {
        for (int x:List.of(190,-190)) {
            Zone zone=new Zone();
            GateCraftRoutes.install(zone,SERVER,CHAOS,false);
            zone.importedPresets.remove("chaos-maze@45");
            zone.selected=3;
            Route maze=zone.route();
            maze.spots.subList(43,45).clear();
            Spot chest=maze.spots.get(13);
            chest.x=x;
            maze.name="Custom maze";
            chest.name="My chest";
            Collections.reverse(maze.spots);
            Room room=maze.createRoom("My room",1,2,3,false);
            maze.assign(room,Set.of(chest));
            maze.finish();
            maze.reset();
            chest.done=true;
            maze.ticks=120;
            assert GateCraftRoutes.install(zone,SERVER,CHAOS,false)==0;
            assert zone.route()==maze && maze.name.equals("Custom maze") && maze.spots.size()==45;
            assert maze.spots.get(29)==chest && chest.name.equals("My chest") && chest.x==-190;
            assert chest.owner==room && chest.done && maze.ticks==120 && maze.history.getFirst().total()==43;
            assert GateCraftRoutes.spotNumber(maze,CHAOS,chest)==14 && GateCraftRoutes.chestStart(maze,CHAOS);
            maze.spots.subList(43,45).clear();
            GateCraftRoutes.install(zone,SERVER,CHAOS,false);
            assert maze.spots.size()==43;
            zone.importedPresets.remove("chaos-maze@45");
            chest.x=190;
            maze.spots.getLast().x++;
            GateCraftRoutes.install(zone,SERVER,CHAOS,false);
            assert maze.spots.size()==43 && chest.x==190;
            zone.importedPresets.remove("chaos-maze@45");
            zone.routes.remove(maze);
            zone.selected=0;
            GateCraftRoutes.install(zone,SERVER,CHAOS,false);
            assert zone.routes.size()==4 && !zone.routes.contains(maze);
        }
    }
}

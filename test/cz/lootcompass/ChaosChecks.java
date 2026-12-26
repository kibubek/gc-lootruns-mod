package cz.lootcompass;

import com.google.gson.JsonParser;
import cz.lootcompass.Book.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class ChaosChecks {
    private static final String SERVER="gatecraft.cz:27770",CHAOS="minecraft:world_chaos",INFERNO="minecraft:world_inferno_2";

    static void run() throws Exception {
        assert Community.resetLabel(7200).equals("Reset 2:00:00");
        assert Community.resetLabel(3661).equals("Reset 1:01:01");
        assert Community.resetLabel(3599).equals("Reset 59:59");
        // Check the actual distributed file. Gson ignores unknown fields when reading a Route.
        try (var in=ChaosChecks.class.getResourceAsStream("/assets/lootcompass/gatecraft-chaos.json")) {
            assert in!=null;
            var pack=JsonParser.parseString(new String(in.readAllBytes(),StandardCharsets.UTF_8)).getAsJsonObject();
            assert pack.keySet().equals(Set.of("dimension","presets"));
            assert CHAOS.equals(pack.get("dimension").getAsString());
            for (var element:pack.getAsJsonArray("presets")) {
                var preset=element.getAsJsonObject();
                assert preset.keySet().equals(Set.of("id","route","chestStart"));
                assert preset.get("chestStart").getAsBoolean();
                var route=preset.getAsJsonObject("route");
                assert route.keySet().equals(Set.of("name","spots","rooms")) && route.getAsJsonArray("rooms").size()==0;
                for (var spot:route.getAsJsonArray("spots"))
                    assert spot.getAsJsonObject().keySet().equals(Set.of("name","x","y","z","kind","trigger","roomId"));
            }
        }
        var zone=new Zone();
        assert GateCraftRoutes.available(SERVER,CHAOS) && !GateCraftRoutes.available(SERVER,null);
        assert GateCraftRoutes.install(zone,"gatecraft.cz.example",CHAOS,false)==0;
        assert GateCraftRoutes.install(zone,SERVER,"minecraft:world_chaosphere",false)==0;
        assert GateCraftRoutes.install(zone,SERVER,CHAOS,false)==4;
        assert GateCraftRoutes.install(zone,SERVER,CHAOS,false)==0;
        var ids=List.of("enderie","marshes-of-oblivion","skeledar","chaos-maze");
        var names=List.of("Enderia","Marshes of Oblivion","Skeledar","Chaos Maze");
        assert zone.importedPresets.size()==5 && zone.importedPresets.containsAll(ids)
                && zone.importedPresets.contains("chaos-maze@45");
        checkMazeUpgrade();
        assert zone.routes.stream().map(r->r.name).toList().equals(names);
        // Beta 4 has two presets and beta 5 has three. Import only unseen routes.
        for (int known:List.of(2,3)) {
            var upgrade=new Zone();
            upgrade.importedPresets.addAll(ids.subList(0,known));
            upgrade.routes.addAll(zone.routes.subList(0,known));
            upgrade.selected=known-1;
            var previous=upgrade.route();
            String original=previous.name;
            previous.name="My "+original;
            previous.spots.getFirst().done=true;
            assert GateCraftRoutes.install(upgrade,SERVER,CHAOS,false)==4-known;
            assert upgrade.routes.size()==4 && upgrade.route()==previous && previous.done()==1 && previous.name.equals("My "+original);
            assert upgrade.routes.subList(known,4).stream().map(r->r.name).toList().equals(names.subList(known,4));
            assert GateCraftRoutes.install(upgrade,SERVER,CHAOS,false)==0;
            previous.spots.getFirst().done=false;
            previous.name=original;
        }
        for (Route r:zone.routes) {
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
        assert GateCraftRoutes.install(existing,SERVER,CHAOS,false)==3;
        assert existing.route()==personal && existing.routes.size()==4;
        existing.routes.removeLast();
        assert GateCraftRoutes.install(existing,SERVER,CHAOS,false)==0;
        assert GateCraftRoutes.install(existing,SERVER,CHAOS,true)==2;
        assert existing.route()==personal && existing.routes.size()==5;
        assert existing.routes.getLast().name.equals("Chaos Maze");
        for (Route restored:existing.routes.subList(1,5)) {
            assert restored.spots.getFirst().name.equals("Chest 1") && restored.rooms.isEmpty();
            assert restored.spots.stream().noneMatch(s->s.done || s.unavailable);
        }
        assert GateCraftRoutes.install(existing,SERVER,CHAOS,true)==0;
        var inferno=new Zone();
        assert GateCraftRoutes.install(inferno,SERVER,INFERNO,false)==2;
        for (Route r:inferno.routes) {
            assert GateCraftRoutes.identify(r,CHAOS)==null && !GateCraftRoutes.chestStart(r,INFERNO);
        }
        System.out.println("OK: Chaosphere 10 + 46 + 15 + 45 chests, preset upgrades, dimension isolation, any chest, missing IDs and restore");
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
            zone.routes.removeLast();
            zone.selected=0;
            GateCraftRoutes.install(zone,SERVER,CHAOS,false);
            assert zone.routes.size()==3;
        }
    }
}

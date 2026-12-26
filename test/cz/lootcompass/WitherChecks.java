package cz.lootcompass;

import cz.lootcompass.Book.*;
import java.util.Collections;

final class WitherChecks {
    private static final String SERVER="gatecraft.cz", DIM="minecraft:world_inferno_2";
    private static final String REV="wither-dungeon@110";

    private static Spot chest8() {
        Spot s=new Spot("Chest 8",-47,14,253);
        s.trigger=Trigger.OPEN;
        s.kind=Kind.CHEST;
        s.roomId=2;
        return s;
    }

    private static Zone oldSave() throws Exception {
        Zone zone=new Zone();
        GateCraftRoutes.install(zone,SERVER,DIM,false);
        assert zone.importedPresets.contains(REV);
        zone.importedPresets.remove(REV);
        zone.selected=zone.routes.size()-1;
        Route route=zone.route();
        route.spots.add(7,chest8());
        route.linkRooms();
        return zone;
    }

    static void run() throws Exception {
        Zone zone=oldSave();
        Route route=zone.route();
        route.name="Renamed";
        Spot ninth=route.spots.get(8),last=route.spots.getLast();
        ninth.roomId=1;
        ninth.done=true;
        route.linkRooms();
        Collections.reverse(route.spots);
        route.finish();
        Report saved=route.history.getFirst();
        int additions=GateCraftRoutes.install(zone,SERVER,DIM,false);
        assert additions==0 && zone.route()==route && route.name.equals("Renamed");
        assert route.finished && route.history.getFirst()==saved && saved.total()==111;
        assert route.total()==110 && route.done()==1 && ninth.owner==route.room(1);
        assert route.room(2).members.size()==38;
        assert route.spots.stream().noneMatch(s->s.x==-47 && s.y==14 && s.z==253);
        assert "wither-dungeon".equals(GateCraftRoutes.identify(route,DIM));
        assert ninth.name.equals("Chest 9") && GateCraftRoutes.spotNumber(route,DIM,ninth)==8;
        assert last.name.equals("Chest 111") && GateCraftRoutes.spotNumber(route,DIM,last)==110;
        route.spots.add(chest8());
        GateCraftRoutes.install(zone,SERVER,DIM,false);
        assert route.spots.size()==111;

        Zone extra=oldSave();
        Spot personal=new Spot("Optional",1,2,3);
        extra.route().spots.addFirst(personal);
        GateCraftRoutes.install(extra,SERVER,DIM,false);
        assert extra.route().spots.size()==111 && extra.route().spots.getFirst()==personal;
        assert extra.route().spots.get(8).name.equals("Chest 9");

        for (int i=0;i<4;i++) {
            Zone custom=oldSave();
            Route r=custom.route();
            switch (i) {
                case 0 -> r.spots.get(8).x+=1000;
                case 1 -> r.spots.add(chest8());
                case 2 -> r.spots.add(r.spots.getFirst());
                case 3 -> r.rooms.getFirst().quick=true;
            }
            var before=java.util.List.copyOf(r.spots);
            GateCraftRoutes.install(custom,SERVER,DIM,false);
            assert r.spots.equals(before);
        }
    }
}

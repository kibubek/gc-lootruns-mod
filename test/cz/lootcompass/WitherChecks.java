package cz.lootcompass;

import cz.lootcompass.Book.*;
import java.util.Collections;

final class WitherChecks {
    private static final String SERVER="gatecraft.cz", DIM="minecraft:world_inferno_2";
    private static final String REV="wither-dungeon@108";

    private static Spot chest8() {
        Spot s=new Spot("Chest 8",-47,14,253);
        s.trigger=Trigger.OPEN;
        s.kind=Kind.CHEST;
        s.roomId=2;
        return s;
    }

    private static Spot chest12() {
        Spot s=new Spot("Chest 12",-45,17,254);
        s.trigger=Trigger.OPEN;
        s.kind=Kind.CHEST;
        s.roomId=2;
        return s;
    }

    private static Zone oldSave(boolean before110) throws Exception {
        Zone zone=new Zone();
        GateCraftRoutes.install(zone,SERVER,DIM,false);
        assert zone.importedPresets.contains(REV);
        zone.importedPresets.remove(REV);
        zone.selected=zone.routes.size()-1;
        Route route=zone.route();
        assert route.suspendedSpots.size()==1 && route.suspendedSpots.getFirst().name.equals("Chest 101");
        route.spots.add(98,route.suspendedSpots.getFirst());
        route.suspendedSpots=null;
        route.spots.add(10,chest12());
        if (before110) {
            zone.importedPresets.remove("wither-dungeon@110");
            route.spots.add(7,chest8());
        }
        route.linkRooms();
        return zone;
    }

    static void run() throws Exception {
        Zone zone=oldSave(true);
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
        assert route.total()==108 && route.done()==1 && ninth.owner==route.room(1);
        assert route.room(2).members.size()==37;
        assert route.spots.stream().noneMatch(s->s.x==-47 && s.y==14 && s.z==253);
        assert "wither-dungeon".equals(GateCraftRoutes.identify(route,DIM));
        assert ninth.name.equals("Chest 9") && GateCraftRoutes.spotNumber(route,DIM,ninth)==8;
        assert last.name.equals("Chest 111") && GateCraftRoutes.spotNumber(route,DIM,last)==108;
        route.spots.add(chest12());
        GateCraftRoutes.install(zone,SERVER,DIM,false);
        assert route.spots.size()==109; // A later personal edit must survive.

        Zone extra=oldSave(false);
        Spot paused=extra.route().spots.get(99);
        assert paused.name.equals("Chest 101");
        paused.name="My future chest";
        paused.roomId=9;
        paused.unavailable=paused.done=true;
        extra.route().spots.get(10).name="Renamed Chest 12";
        extra.route().finish();
        var oldReport=extra.route().history.getFirst();
        Spot personal=new Spot("Optional",1,2,3);
        extra.route().spots.addFirst(personal);
        GateCraftRoutes.install(extra,SERVER,DIM,false);
        assert extra.route().spots.size()==109 && extra.route().spots.getFirst()==personal;
        assert extra.route().spots.get(8).name.equals("Chest 9");
        assert extra.route().spots.get(10).name.equals("Chest 11");
        assert extra.route().spots.get(11).name.equals("Chest 13");
        assert extra.route().spots.get(99).name.equals("Chest 102");
        assert extra.route().suspendedSpots.equals(java.util.List.of(paused));
        assert !extra.route().spots.contains(paused) && !extra.route().room(9).members.contains(paused);
        assert oldReport.total()==110 && extra.route().history.getFirst()==oldReport;
        var enabled=new java.util.ArrayList<>(extra.route().spots);
        enabled.add(99,paused);
        GateCraftRoutes.restoreSuspended(extra.route(),enabled);
        assert extra.route().spots.equals(enabled) && paused.owner==extra.route().room(9);
        assert !paused.done && !paused.unavailable && extra.route().suspendedSpots==null;
        assert paused.name.equals("My future chest");

        for (int i=0;i<4;i++) {
            Zone custom=oldSave(true);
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
        System.out.println("OK: Wither 111 and 110 to 108, Chest 12 retired and Chest 101 reversible, history preserved");
    }
}

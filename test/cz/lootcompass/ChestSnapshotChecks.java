package cz.lootcompass;

import cz.lootcompass.Book.*;
import cz.lootcompass.Evidence.Stock;
import cz.lootcompass.Evidence.Observation;
import java.util.*;

final class ChestSnapshotChecks {
    static void run() throws Exception {
        var zone=new Zone();
        String dimension="minecraft:world_inferno_2";
        GateCraftRoutes.install(zone,"gatecraft.cz",dimension,false);
        Route route=zone.routes.getLast();
        Evidence run=new Evidence(route,dimension);
        Spot chest=run.required.stream().filter(s->s.type()==Kind.CHEST).findFirst().orElseThrow();
        Spot barrel=run.required.stream().filter(s->s.type()==Kind.BARREL).findFirst().orElseThrow();
        int c=run.number(chest,route),b=run.number(barrel,route);
        var slots=new ArrayList<>(Collections.<Stock>nCopies(54+36,null));
        slots.set(54,new Stock("Player item",64,-1));
        assert !run.snapshot(chest,54,slots.size(),slots::get);
        assert run.partial(route).contents==null;
        Stock gem=new Stock("Ruby | III",3,0xffedad13);
        slots.set(0,gem);
        slots.set(53,new Stock(gem.name(),7,gem.color()));
        slots.set(27,new Stock(gem.name(),2,-1));
        assert !run.snapshot(chest,54,53,slots::get);
        run.closeContents(54,slots::get);
        assert run.partial(route).contents==null;
        assert run.snapshot(chest,54,slots.size(),slots::get);
        assert run.partial(route).contents==null;
        slots.set(0,new Stock("Later",1,-1));
        slots.set(27,new Stock(gem.name(),8,-1));
        run.snapshot(chest,54,slots.size(),_->{throw new AssertionError("Repeated sync");});
        run.closeContents(54,slots::get);
        var partial=run.partial(route);
        assert partial.contents.equals(List.of(new Observation(c,gem.name(),10,0xedad13,7),
                new Observation(c,gem.name(),2,0xffffff,2)));
        assert partial.pickups.isEmpty() && partial.id==null && !run.confirmed(chest);
        assert route.loot.isEmpty() && route.drops.isEmpty() && route.images.isEmpty();
        run.snapshot(barrel,27,63,slots::get);
        run.discardOpening();
        assert run.partial(route).contents.equals(partial.contents);
        run.snapshot(barrel,27,63,slots::get);
        run.closeContents(27,slots::get);
        Collections.fill(slots,null);
        assert !run.snapshot(chest,54,53,slots::get);
        run.closeContents(54,slots::get);
        assert run.partial(route).contents.containsAll(partial.contents);
        assert run.snapshot(chest,54,slots.size(),slots::get);
        run.closeContents(54,slots::get);
        run.closeContents(54,_->{throw new AssertionError("Repeated close");});
        route.ticks=100;
        route.loot.put("test|Ruby",1);
        for (Spot spot:run.required) {
            spot.done=true;
            run.found(spot);
            run.pickup(spot);
        }
        var full=run.result(route);
        assert full.id!=null && !full.partial && full.contents.size()==3;
        assert full.contents.contains(new Observation(c,gem.name(),10,0xedad13,0));
        assert full.contents.contains(new Observation(c,gem.name(),2,0xffffff,0));
        assert full.contents.contains(new Observation(b,"Later",1,0xffffff,1));
        assert partial.contents.getFirst().left()==7;
        run.clearContents();
        assert run.result(route).contents==null && full.contents.size()==3;
        Evidence custom=new Evidence(route,null);
        custom.snapshot(chest,54,slots.size(),_->{throw new AssertionError("Custom route");});
        System.out.println("OK: chest and barrel opening stock, last close, duplicate syncs and repeat visits");
        assert custom.partial(route).contents==null;
    }
}

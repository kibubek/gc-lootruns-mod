package cz.lootcompass;

import cz.lootcompass.Book.*;
import java.util.*;

final class GroundDropChecks {
    private static final String DIM="minecraft:world_inferno_2";
    private static final String COAL="minecraft:coal#model|Blazing Coal", DUST="minecraft:glowstone_dust|Glowstone";
    private final GroundDrops ground=new GroundDrops();
    private final Route route;
    private final Spot extra=new Spot("Custom",55,60,55);

    private GroundDropChecks() throws Exception {
        Zone zone=new Zone();
        GateCraftRoutes.install(zone,"gatecraft.cz",DIM,false);
        route=zone.route();
        extra.kind=Kind.GLOW;
        extra.trigger=Trigger.ENTRY;
        route.spots.addFirst(extra);
        route.begin(false,DIM);
        assert route.evidence.spots==20;
    }

    private void tick(int n) {
        for (int i=0;i<n;i++) {route.ticks++;ground.advance(route);}
    }
    private void click(Spot spot) {
        spot.done=true;
        route.evidence.found(spot);
        ground.click(spot);
    }
    private UUID spawn(Spot spot) {
        UUID id=UUID.randomUUID();
        assert ground.spawn(id,spot.x+.5,spot.y+1.4,spot.z+.5);
        assert ground.watching(id);
        return id;
    }
    private void gain(String key,int count) {
        route.loot.merge(key,count,Integer::sum);
        route.recordDrop(0,key,ground.gain(route,key,count,true));
    }
    private int count(int spot,String name) {
        return route.drops.stream().filter(d->d.spot()==spot && d.name().equals(name)).mapToInt(Drop::count).sum();
    }

    private void fullRun() {
        click(extra);
        ground.take(route,spawn(extra),"Private",17);
        gain("Private",17);
        assert count(0,"Private")==17;
        // A delayed second stack must keep its original spot and the time of the first pickup.
        Map<Integer,Long> first=new TreeMap<>();
        for (int n=20;n>0;n--) {
            Spot s=route.evidence.required.get(n-1);
            click(s);
            UUID a=spawn(s),b=spawn(s);
            tick(35);
            ground.take(route,a,COAL,2);
            tick(1);
            gain(COAL,2);
            first.put(n,route.evidence.partial(route).pickups.get(n));
            tick(18);
            assert !ground.listening() && ground.watching(b);
            ground.take(route,b,DUST,9);
            gain(DUST,9);
            assert count(n,"Blazing Coal")==2 && count(n,"Glowstone")==9;
        }
        ground.clear(route);
        route.finish();
        var report=route.history.getFirst();
        var state=report.status();
        assert state.id!=null && !state.partial && state.pickups.size()==20 && state.pickups.equals(first);
        long now=Collections.max(first.values())+5000;
        var ages=state.ages(now);
        assert ages.size()==20 && first.entrySet().stream().allMatch(e->ages.get(e.getKey())==now-e.getValue());
        assert Community.publicCount(report)==220 && report.loot().get("Private")==17;
        var drops=Community.publicDrops(report);
        assert drops.size()==40 && drops.stream().allMatch(d->d.spot()>=1 && d.spot()<=20);
        assert drops.stream().mapToInt(Drop::count).sum()==220;
    }

    private void rejectsUnverified() {
        Spot s=route.evidence.required.getFirst();
        s.done=true; // Entering the zone alone is insufficient.
        UUID old=UUID.randomUUID();
        assert !ground.spawn(old,s.x,s.y,s.z);
        click(s);
        assert !ground.spawn(UUID.randomUUID(),s.x+4,s.y,s.z);
        ground.take(route,old,COAL,8);
        gain(COAL,8);
        UUID stolen=spawn(s),noGain=spawn(s),late=spawn(s);
        assert !ground.spawn(stolen,s.x,s.y,s.z);
        ground.take(route,stolen,null,3);
        ground.take(route,stolen,COAL,3);
        ground.take(route,noGain,DUST,2);
        gain(COAL,3);
        tick(10);
        gain(DUST,2);
        tick(30);
        ground.click(s); // A duplicate interaction must not extend the spawn window.
        tick(11);
        assert !ground.spawn(UUID.randomUUID(),s.x,s.y,s.z);
        tick(1200);
        assert !ground.watching(late);
        ground.take(route,late,DUST,5);
        gain(DUST,5);
        assert count(0,"Blazing Coal")==11 && count(0,"Glowstone")==7;
        assert route.evidence.partial(route).pickups.isEmpty();
        assert route.evidence.partial(route).id==null;
    }

    private void crossedPackets() {
        Spot a=route.evidence.required.getFirst(),b=route.evidence.required.get(1);
        click(a);
        UUID one=spawn(a);
        click(b);
        UUID two=spawn(b);
        gain(COAL,7);
        tick(2);
        ground.take(route,one,COAL,2);
        ground.take(route,one,COAL,2);
        tick(8);
        assert count(1,"Blazing Coal")==2 && count(0,"Blazing Coal")==5;
        ground.take(route,two,COAL,9);
        gain(COAL,3);
        tick(1);
        gain(COAL,7);
        assert count(2,"Blazing Coal")==9 && count(0,"Blazing Coal")==6;
        assert route.evidence.partial(route).pickups.keySet().equals(Set.of(1,2));

        UUID waiting=spawn(a);
        gain("Unrelated",5);
        ground.take(route,spawn(b),DUST,4);
        ground.clear(route); // A pause flushes unmatched gains locally and cancels all claims.
        assert count(0,"Unrelated")==5 && !ground.listening() && !ground.watching(waiting);
        route.begin(false,DIM);
        ground.take(route,waiting,COAL,2);
        gain(COAL,2);
        gain(DUST,4);
        assert count(0,"Blazing Coal")==2 && count(0,"Glowstone")==4;
        assert route.evidence.partial(route).pickups.isEmpty();
    }

    static void run() throws Exception {
        new GroundDropChecks().fullRun();
        new GroundDropChecks().rejectsUnverified();
        new GroundDropChecks().crossedPackets();
        System.out.println("OK: 20 glowstone spots, delayed ground pickups, packet order, stale and unrelated drops");
    }
}

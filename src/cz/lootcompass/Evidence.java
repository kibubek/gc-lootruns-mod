package cz.lootcompass;

import cz.lootcompass.Book.*;
import java.util.*;

final class Evidence {
    final String route;
    final int spots;
    final List<Spot> required;
    private final String dimension;
    final String id=UUID.randomUUID().toString();
    boolean started;
    private final Set<Spot> positive=new HashSet<>();
    private final Map<Integer,Long> pickups=new TreeMap<>();
    private final Map<Integer,List<Observation>> contents=new TreeMap<>();
    private int openSpot;
    private List<Observation> opening;
    private boolean warned;
    final boolean fresh;
    Evidence(Route r,String dimension) {
        this.dimension=dimension;
        route=GateCraftRoutes.identify(r,dimension);
        required=GateCraftRoutes.required(r,dimension);
        spots=required.size();
        fresh=required.stream().noneMatch(s->s.done) && r.loot.isEmpty() && r.ticks==0;
    }
    boolean complete() {return !required.isEmpty() && required.stream().allMatch(s->s.done);}
    int number(Spot s,Route r) {return (route==null?r.spots:required).indexOf(s)+1;}
    private boolean matches(Route r) {
        return route!=null && route.equals(GateCraftRoutes.identify(r,dimension))
                && required.equals(GateCraftRoutes.required(r,dimension));
    }
    void found(Spot s) {
        positive.add(s);
        s.unavailable=false;
    }
    boolean unavailable(Spot s) {
        if (positive.contains(s)) return false; // Reopening our own empty container.
        s.unavailable=true;
        if (route!=null && !required.contains(s)) return false;
        boolean first=!warned;
        warned=true;
        return first;
    }
    boolean confirmed(Spot s) {return positive.contains(s);}
    void pickup(Spot s) {
        int index=required.indexOf(s);
        if (index>=0 && confirmed(s)) pickups.putIfAbsent(index+1,System.currentTimeMillis());
    }
    void clearContents() {contents.clear();discardOpening();}
    void discardOpening() {openSpot=0;opening=null;}
    record Observation(int spot,String name,int count,int color,int left) {}
    record Stock(String name,int count,int color) {}
    private record Label(String name,int color) {}
    private static Map<Label,Integer> totals(int storage,java.util.function.IntFunction<Stock> describe) {
        Map<Label,Integer> totals=new LinkedHashMap<>();
        for (int i=0;i<storage;i++) {
            Stock item=describe.apply(i);
            if (item!=null && item.count()>0)
                totals.merge(new Label(item.name(),item.color()&0xffffff),item.count(),Integer::sum);
        }
        return totals;
    }
    // A full menu packet appends the player's inventory after the storage slots.
    boolean snapshot(Spot s,int storage,int slots,java.util.function.IntFunction<Stock> describe) {
        int number=required.indexOf(s)+1;
        if (number==0 || s.trigger!=Trigger.OPEN || (s.type()!=Kind.CHEST && s.type()!=Kind.BARREL) ||
                storage<=0 || storage>54 || slots!=storage+36) return false;
        if (opening!=null) return number==openSpot;
        opening=contents.get(number);
        if (opening!=null) {
            openSpot=number;
            return true;
        }
        // Some servers send an empty menu before the actual stock.
        var first=totals(storage,describe);
        if (first.isEmpty()) return false;
        openSpot=number;
        opening=new ArrayList<>();
        first.forEach((label,count)->opening.add(new Observation(number,label.name(),count,label.color(),count)));
        return true;
    }
    void closeContents(int storage,java.util.function.IntFunction<Stock> describe) {
        if (opening==null) return;
        var remaining=totals(storage,describe);
        contents.put(openSpot,opening.stream().map(item->new Observation(item.spot(),item.name(),item.count(),
                item.color(),Math.min(item.count(),remaining.getOrDefault(new Label(item.name(),item.color()),0)))).toList());
        discardOpening();
    }
    private Result summary() {
        Result out=new Result();
        out.route=route;
        out.presetSpots=spots;
        out.pickups=Map.copyOf(pickups);
        if (!contents.isEmpty()) out.contents=contents.values().stream().flatMap(List::stream).toList();
        return out;
    }
    // A checkmark or a glance into a stocked chest is not a pickup.
    Result partial(Route r) {
        Result out=summary();
        out.partial=true;
        if (!matches(r)) {
            out.reason="Custom route";
            return out;
        }
        out.missing=GateCraftRoutes.missing(r,dimension,s->pickups.containsKey(required.indexOf(s)+1) && !s.unavailable);
        out.reason=!fresh?"Resume not verified":alreadyLooted(r)?"Already looted":
                r.loot.isEmpty() || out.missing.size()==spots?"No verified pickups":
                r.ticks>1728000?"Invalid duration":null;
        if (out.reason==null) out.id=id;
        return out;
    }
    boolean alreadyLooted(Route r) {
        if (route!=null) return pickups.isEmpty() && required.stream().noneMatch(positive::contains)
                && required.stream().anyMatch(s->s.unavailable);
        return positive.isEmpty() && r.loot.isEmpty() && r.spots.stream().anyMatch(s->s.unavailable);
    }
    Result result(Route r) {
        if (alreadyLooted(r)) {
            Result out=new Result();
            out.alreadyLooted=true;
            out.reason="Already looted";
            return out;
        }
        if (!matches(r)) {
            if (dimension==null) return null;
            Result local=new Result();
            local.reason=route==null?"Custom route":"Preset changed during run";
            return local;
        }
        int missing=0,empty=0;
        for (Spot s:required) {
            if (s.unavailable) empty++;
            else if (!positive.contains(s)) missing++;
        }
        if ((empty>0 || !complete() || missing>0) && !pickups.isEmpty()) {
            Result out=partial(r);
            out.atFinish=true;
            return out;
        }
        Result out=summary();
        out.reason=empty>0?"Unavailable spots: "+empty:!fresh?"Resume not verified":
            !complete()?"Partial route":missing>0?"Unverified spots: "+missing:
            r.loot.isEmpty() || pickups.isEmpty()?"No verified pickups":r.ticks<20||r.ticks>1728000?"Invalid duration":null;
        if(out.reason==null) out.id=id;
        return out;
    }
    static final class Result {
        String route,id,reason;
        boolean accepted,shared,alreadyLooted,partial;
        boolean atFinish;
        int presetSpots;
        Map<Integer,Long> pickups;
        Map<Integer,Long> ages(long now) {
            if (pickups==null || pickups.isEmpty()) return null;
            Map<Integer,Long> elapsed=new TreeMap<>();
            pickups.forEach((spot,at)->{
                if (spot>=1 && spot<=presetSpots && (missing==null || !missing.contains(spot)))
                    elapsed.put(spot,Math.clamp(now-at,0L,86_490_000L));
            });
            return elapsed.isEmpty()?null:elapsed;
        }
        // Once an anonymous share is attempted, even retries after a restart must hide the name.
        boolean anonymous;
        // A retry must respect what the player approved when they first published this report.
        Boolean includeDrops;
        Boolean includeContents;
        List<Observation> contents;
        List<Integer> missing;
        transient boolean busy;
        transient String error;
    }
    static final class ContainerCheck {
        private int synced;
        private boolean filled;
        void sample(boolean hasContents,boolean hasSync) {
            if(hasContents) filled=true;
            if(hasSync) synced++;
        }
        boolean found(){return filled;}
        boolean empty(){return !filled && synced>=8;}
    }
}

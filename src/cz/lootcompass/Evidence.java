package cz.lootcompass;

import cz.lootcompass.Book.*;
import java.util.*;

final class Evidence {
    final String route;
    final int spots;
    private final String dimension;
    final String id=UUID.randomUUID().toString();
    boolean started;
    private final Set<Spot> positive=new HashSet<>();
    private final Set<Spot> taken=new HashSet<>();
    private boolean warned;
    final boolean fresh;
    Evidence(Route r,String dimension) {
        this.dimension=dimension;
        route=GateCraftRoutes.identify(r,dimension);
        spots=r.spots.size();
        fresh=r.done()==0 && r.loot.isEmpty() && r.ticks==0;
    }
    void found(Spot s) {
        positive.add(s);
        s.unavailable=false;
    }
    boolean unavailable(Spot s) {
        if (positive.contains(s)) return false; // Reopening our own empty container.
        s.unavailable=true;
        boolean first=!warned;
        warned=true;
        return first;
    }
    boolean confirmed(Spot s) {return positive.contains(s);}
    void pickup(Spot s) {
        if (confirmed(s)) taken.add(s);
    }
    // A checkmark or a glance into a stocked chest is not a pickup.
    Result partial(Route r) {
        Result out=new Result();
        out.partial=true;
        out.route=route;
        if (route==null || !route.equals(GateCraftRoutes.identify(r,dimension))) {
            out.reason="Custom route";
            return out;
        }
        out.missing=GateCraftRoutes.missing(r,dimension,s->taken.contains(s) && !s.unavailable);
        out.reason=!fresh?"Resume not verified":alreadyLooted(r)?"Already looted":
                r.loot.isEmpty() || out.missing.size()==r.spots.size()?"No verified pickups":
                r.ticks>1728000?"Invalid duration":null;
        if (out.reason==null) out.id=id;
        return out;
    }
    boolean alreadyLooted(Route r) {
        return positive.isEmpty() && r.loot.isEmpty() && r.spots.stream().anyMatch(s->s.unavailable);
    }
    Result result(Route r) {
        if (alreadyLooted(r)) {
            Result out=new Result();
            out.alreadyLooted=true;
            out.reason="Already looted";
            return out;
        }
        if (route==null || !route.equals(GateCraftRoutes.identify(r,dimension))) return null;
        int missing=0,empty=0;
        for (Spot s:r.spots) {
            if (s.unavailable) empty++;
            else if (!positive.contains(s)) missing++;
        }
        Result out=new Result();
        out.route=route;
        out.reason=empty>0?"Unavailable spots: "+empty:!fresh?"Resume not verified":
            !r.complete()?"Partial route":missing>0?"Unverified spots: "+missing:
            r.loot.isEmpty()?"No pickups":r.ticks<20||r.ticks>1728000?"Invalid duration":null;
        if(out.reason==null) out.id=id;
        return out;
    }
    static final class Result {
        String route,id,reason;
        boolean accepted,shared,alreadyLooted,partial;
        // Once an anonymous share is attempted, even retries after a restart must hide the name.
        boolean anonymous;
        // A retry must respect what the player approved when they first published this report.
        Boolean includeDrops;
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

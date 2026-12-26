package cz.lootcompass;

import cz.lootcompass.Book.Route;
import java.util.*;

/** Counts at most the matching stacks observed leaving a specific open chest or barrel. */
final class DropSource {
    private final Map<String,Integer> initial;
    private final Map<String,Integer> assigned=new HashMap<>();
    private DropSource(Map<String,Integer> contents) {initial=contents;}
    static DropSource container(Map<String,Integer> contents) {return new DropSource(Map.copyOf(contents));}
    static DropSource glowstone() {return new DropSource(null);}

    // A glowstone has no inventory to compare. Count one burst immediately after the click.
    boolean waitingForGlowstone() {return initial==null && assigned.isEmpty();}
    boolean record(Route r,int spot,Map<String,Integer> gains,Map<String,Integer> remaining) {
        boolean burst=waitingForGlowstone();
        boolean verified=false;
        for (var entry:gains.entrySet()) {
            String key=entry.getKey();
            int count=entry.getValue();
            int available=burst?count:initial==null?0:
                    initial.getOrDefault(key,0)-remaining.getOrDefault(key,0)-assigned.getOrDefault(key,0);
            int taken=spot==0?0:Math.clamp(available,0,count);
            if (taken>0) {
                verified=true;
                r.recordDrop(spot,key,taken);
                assigned.merge(key,taken,Integer::sum);
            }
            r.recordDrop(0,key,count-taken);
        }
        return verified;
    }
}

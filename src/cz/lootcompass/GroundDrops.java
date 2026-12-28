package cz.lootcompass;

import cz.lootcompass.Book.Route;
import cz.lootcompass.Book.Spot;
import java.util.*;

/** A click identifies nearby new drops. Collection can happen much later, in several batches. */
final class GroundDrops {
    private static final int SPAWN_TICKS=50, LIFETIME=20*60, SYNC_TICKS=8;
    private static final int LIMIT=256;
    private record Spawn(Spot spot,int expires) {}
    private record Transfer(Spot spot,String key,int count,int expires) {}
    private final Map<Spot,Integer> clicks=new HashMap<>();
    private final Map<UUID,Spawn> entities=new HashMap<>();
    private final List<Transfer> taken=new ArrayList<>(),early=new ArrayList<>();
    private int tick;

    void click(Spot spot) {clicks.putIfAbsent(spot,tick+SPAWN_TICKS);}
    boolean listening() {return !clicks.isEmpty();}
    boolean watching(UUID id) {return entities.containsKey(id);}

    boolean spawn(UUID id,double x,double y,double z) {
        if (entities.size()>=LIMIT || entities.containsKey(id)) return false;
        Spot origin=null;
        for (Spot spot:clicks.keySet()) {
            double dx=x-spot.x-.5,dy=y-spot.y-.5,dz=z-spot.z-.5;
            if (dx*dx+dy*dy+dz*dz>9) continue;
            if (origin!=null) return false;
            origin=spot;
        }
        if (origin==null) return false;
        entities.put(id,new Spawn(origin,tick+LIFETIME));
        return true;
    }

    // Consume an entity once, including when a different player picked it up.
    void take(Route r,UUID id,String key,int count) {
        Spawn source=entities.remove(id);
        if (source==null || key==null || count<=0) return;
        int left=match(r,early,source.spot,key,count);
        if (left>0 && taken.size()<LIMIT) taken.add(new Transfer(source.spot,key,left,tick+SYNC_TICKS));
    }

    // The slot update and take animation can arrive on opposite sides of a client tick.
    private int match(Route r,List<Transfer> queue,Spot source,String key,int count) {
        var it=queue.listIterator();
        while (it.hasNext() && count>0) {
            Transfer entry=it.next();
            if (!entry.key.equals(key)) continue;
            Spot spot=source!=null?source:entry.spot;
            int amount=Math.min(count,entry.count);
            int index=r.evidence.number(spot,r);
            r.recordDrop(index,key,amount);
            if (index>0) r.evidence.pickup(spot);
            count-=amount;
            if (amount==entry.count) it.remove();
            else it.set(new Transfer(entry.spot,key,entry.count-amount,entry.expires));
        }
        return count;
    }

    int gain(Route r,String key,int count,boolean allowEarly) {
        int left=match(r,taken,null,key,count);
        if (left>0 && allowEarly && !entities.isEmpty() && early.size()<LIMIT) {
            early.add(new Transfer(null,key,left,tick+SYNC_TICKS));
            return 0;
        }
        return left;
    }
    void advance(Route r) {
        if (clicks.isEmpty() && entities.isEmpty() && taken.isEmpty() && early.isEmpty()) return;
        tick++;
        clicks.values().removeIf(until->until<=tick);
        entities.values().removeIf(e->e.expires<=tick);
        taken.removeIf(e->e.expires<=tick);
        early.removeIf(e->{
            if (e.expires>tick) return false;
            r.recordDrop(0,e.key,e.count);
            return true;
        });
    }
    void clear(Route r) {
        if (r!=null) for (Transfer e:early) r.recordDrop(0,e.key,e.count);
        clicks.clear();
        entities.clear();
        taken.clear();
        early.clear();
        tick=0;
    }
}

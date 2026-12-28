package cz.lootcompass;

import cz.lootcompass.Book.*;
import java.util.*;

/** One chest session, independent of the selected route and its online run. */
final class BossLoot {
    private final Map<String,Integer> before;
    private Map<String,Integer> stock;
    private final Spot chest;
    private long ticks;
    BossLoot(int x,int y,int z,Map<String,Integer> inventory) {
        chest=new Spot("Boss chest",x,y,z);
        chest.kind=Kind.CHEST;
        chest.trigger=Trigger.OPEN;
        before=Map.copyOf(inventory);
    }
    void opened(Map<String,Integer> contents) {
        if (stock==null && !contents.isEmpty()) stock=Map.copyOf(contents);
    }
    void tick() {ticks++;}
    boolean hasStock() {return stock!=null;}

    // Deposits, merely looking inside and unrelated inventory pickups do not
    // count. A reopened chest has a new baseline, never the previous stock.
    boolean close(Zone zone,Map<String,Integer> inventory,Map<String,Integer> left,LootItems items,String owner) {
        if (stock==null || inventory==null) return false;
        Map<String,Integer> taken=new LinkedHashMap<>();
        stock.forEach((key,quantity)->{
            int missing=quantity-left.getOrDefault(key,0);
            int gain=inventory.getOrDefault(key,0)-before.getOrDefault(key,0);
            if (gain>0 && missing>0) taken.put(key,Math.min(missing,gain));
        });
        stock=null;
        if (taken.isEmpty()) return false;
        if (zone.bossLoot==null) zone.bossLoot=new Route();
        var run=zone.bossLoot;
        run.name="Wither Boss";
        run.reset();
        run.spots.clear();
        chest.done=true;
        run.spots.add(chest);
        run.ticks=ticks;
        run.loot.putAll(taken);
        items.capture(run);
        taken.forEach((key,count)->run.recordDrop(1,key,count));
        run.finish(false,new BossShare(owner));
        return true;
    }
}

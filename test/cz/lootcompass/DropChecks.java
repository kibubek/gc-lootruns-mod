package cz.lootcompass;

import cz.lootcompass.Book.*;
import java.nio.file.Files;
import java.util.*;

final class DropChecks {
    static void run() throws Exception {
        Book b=new Book();
        b.autoShare=true;
        b.shareAlias="Scout";
        assert !b.sharesDrops("Scout");
        b.shareDrops=true;
        assert b.sharesDrops("Scout") && !b.sharesDrops("Other") && !b.sharesDrops("");
        Zone z=new Zone();
        b.zones.put("test",z);
        String dimension="minecraft:world_inferno_2";
        GateCraftRoutes.install(z,"gatecraft.cz",dimension,false);
        Route r=z.routes.getLast();
        Spot barrel=r.spots.getFirst(),chest=r.spots.get(1);
        Collections.reverse(r.spots);
        barrel.name="Private name";
        assert GateCraftRoutes.spotNumber(r,dimension,barrel)==1;
        assert GateCraftRoutes.spotNumber(r,dimension,chest)==2;
        assert GateCraftRoutes.spotNumber(r,dimension,null)==0;
        assert GateCraftRoutes.spotNumber(r,dimension,new Spot("Other",barrel.x,barrel.y,barrel.z))==0;

        String gem="minecraft:emerald#private-hash|Royal Gem",coin="minecraft:gold_nugget|Coin";
        r.begin(false,dimension);
        r.images.put(gem,new Appearance("local-stack-data",0x9044ff));
        r.images.put(coin,new Appearance("local-stack-data",-1));
        var source=DropSource.container(Map.of(gem,6,coin,2));
        // A pickup of a different item and gains beyond the observed reduction stay unassigned.
        source.record(r,1,Map.of(gem,3,coin,1),Map.of(gem,4,coin,2));
        source.record(r,1,Map.of(gem,2),Map.of(gem,4,coin,2));
        source.record(r,1,Map.of(gem,4),Map.of(coin,2));
        DropSource.container(Map.of(gem,2)).record(r,2,Map.of(gem,2),Map.of());
        r.loot.put(gem,11);
        r.loot.put(coin,1);
        assert r.drops.contains(new Drop(1,"Royal Gem",6,0x9044ff));
        assert r.drops.contains(new Drop(2,"Royal Gem",2,0x9044ff));
        assert r.drops.contains(new Drop(0,"Royal Gem",3,0x9044ff));
        assert r.drops.contains(new Drop(0,"Coin",1,0xffffff));
        assert r.drops.size()==4 && !r.drops.toString().contains("private");
        r.reset();
        Report checkpoint=r.history.getFirst();
        assert r.drops.isEmpty() && checkpoint.drops().size()==4;
        assert r.restore(checkpoint);
        assert r.drops.equals(checkpoint.drops());
        r.recordDrop(2,gem,1);
        r.loot.merge(gem,1,Integer::sum);
        assert checkpoint.drops().contains(new Drop(2,"Royal Gem",2,0x9044ff));
        r.finish();
        var path=Files.createTempFile("drop-checks",".json");
        try {
            b.save(path);
            var read=Book.read(path);
            var saved=read.zones.get("test").routes.getLast().history.getFirst();
            assert read.sharesDrops("Scout");
            assert saved.drops().equals(r.drops);
            assert saved.drops().stream().mapToInt(Drop::count).sum()==13;
            assert saved.drops().contains(new Drop(2,"Royal Gem",3,0x9044ff));
        } finally {
            Files.deleteIfExists(path);
            Files.deleteIfExists(path.resolveSibling(path.getFileName()+".bak"));
        }
        Route glow=z.route();
        var glowSource=DropSource.glowstone();
        assert glowSource.waitingForGlowstone();
        glowSource.record(glow,3,Map.of("One",2,"Two",1),Map.of());
        assert !glowSource.waitingForGlowstone();
        glowSource.record(glow,3,Map.of("One",4),Map.of());
        assert glow.drops.contains(new Drop(3,"One",2,0xffffff));
        assert glow.drops.contains(new Drop(3,"Two",1,0xffffff));
        assert glow.drops.contains(new Drop(0,"One",4,0xffffff));
        var legacy=new Report(0,0,1,Map.of("Coin",3),0,null,null,null,null,null);
        assert legacy.drops().isEmpty();
        Route resumed=new Route();
        resumed.loot.putAll(legacy.loot());
        resumed.begin(true,null);
        assert resumed.drops.equals(List.of(new Drop(0,"Coin",3,0xffffff)));
        System.out.println("OK: opt-in, assigned loot, uncertain gains, canonical spots, glowstone, checkpoints and persistence");
    }
}

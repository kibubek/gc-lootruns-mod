package cz.lootcompass;

import java.nio.file.Files;
import java.util.Map;

final class BossLootChecks {
    static void run() throws Exception {
        var book=new Book();
        var inferno=new Book.Zone();
        book.zones.put("server:gatecraft.cz|minecraft:world_inferno_2",inferno);
        var lobby=new Book.Zone();
        book.zones.put("server:gatecraft.cz|minecraft:overworld",lobby);
        var route=inferno.create("Wither dungeon");
        route.ticks=120;
        route.loot.put("stone",2);
        var items=new LootItems();
        var loot=new BossLoot(205,27,311,Map.of("diamond",2,"gold",8));
        loot.opened(Map.of());
        loot.opened(Map.of("diamond",6,"gold",3,"redstone",1));
        loot.opened(Map.of("diamond",4));
        loot.tick();
        var inventory=Map.of("diamond",9,"gold",7,"redstone",2,"dirt",60);
        var rest=Map.of("diamond",4);
        assert loot.close(inferno,inventory,rest,items);
        assert !loot.close(inferno,inventory,rest,items);
        var report=inferno.bossLoot.history.getFirst();
        assert report.loot().equals(Map.of("diamond",2,"redstone",1));
        assert report.status()==null && report.total()==1 && report.done()==1 && report.ticks()==1;
        assert report.drops().size()==2 && report.drops().stream().allMatch(d->d.spot()==1);
        assert inferno.route()==route && route.ticks==120 && route.history.isEmpty() && route.loot.equals(Map.of("stone",2));
        var again=new BossLoot(205,27,311,inventory);
        again.opened(rest);
        assert !again.close(inferno,inventory,rest,items);
        assert !new BossLoot(205,27,311,inventory).close(inferno,Map.of(),Map.of(),items);
        assert inferno.bossLoot.history.size()==1;
        assert RunHistory.all(book,lobby).getFirst().report()==report;
        assert RunHistory.all(book,new Book.Zone()).isEmpty();
        var temp=Files.createTempFile("boss-history",".json");
        try {
            book.save(temp);
            var loaded=Book.read(temp);
            var saved=RunHistory.all(loaded,loaded.zones.get("server:gatecraft.cz|minecraft:overworld"));
            assert saved.size()==1 && saved.getFirst().route().name.equals("Wither Boss");
            assert saved.getFirst().report().loot().equals(report.loot());
        } finally {
            Files.deleteIfExists(temp);
            Files.deleteIfExists(temp.resolveSibling(temp.getFileName()+".bak"));
        }
        System.out.println("OK: quiet boss chest history, net gains, no duplicate, isolated from the selected run");
    }
}

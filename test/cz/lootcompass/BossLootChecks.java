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
        assert loot.close(inferno,inventory,rest,items,"PlayerOne");
        assert !loot.close(inferno,inventory,rest,items,"PlayerOne");
        var report=inferno.bossLoot.history.getFirst();
        assert report.loot().equals(Map.of("diamond",2,"redstone",1));
        assert report.status()==null && report.total()==1 && report.done()==1 && report.ticks()==1;
        assert report.drops().size()==2 && report.drops().stream().allMatch(d->d.spot()==1);
        assert inferno.route()==route && route.ticks==120 && route.history.isEmpty() && route.loot.equals(Map.of("stone",2));
        var again=new BossLoot(205,27,311,inventory);
        again.opened(rest);
        assert !again.close(inferno,inventory,rest,items,"PlayerOne");
        assert !new BossLoot(205,27,311,inventory).close(inferno,Map.of(),Map.of(),items,"PlayerOne");
        assert inferno.bossLoot.history.size()==1;
        assert RunHistory.all(book,lobby).getFirst().report()==report;
        assert RunHistory.all(book,new Book.Zone()).isEmpty();
        var share=report.boss();
        long now=report.time();
        String player="PlayerOne";
        assert share.prepare(report,book,player,now,true)==null;
        assert share.prepare(report,book,player,now,false)==null;
        book.shareAlias=player;
        book.autoShare=false;
        book.shareContents=true;
        assert share.prepare(report,book,player,now,true)==null;
        assert share.prepare(report,book,"Other",now,false)==null;
        assert share.prepare(report,book,player,now+BossShare.MAX_AGE+1,false)==null;
        book.anonymousShare=true;
        var upload=share.prepare(report,book,player,now,false);
        assert upload.anonymous() && upload.drops()==null && upload.items()==3 && upload.at()==report.time();
        assert upload.id().matches("[a-f0-9]{32}") && upload.route().equals("wither-boss") && upload.kind().equals("boss-loot");
        share.busy=true;
        assert share.prepare(report,book,player,now,false)==null;
        share.complete("offline");
        book.autoShare=true;
        book.shareDrops=true;
        book.anonymousShare=false;
        assert upload.equals(share.prepare(report,book,player,now,false));
        var other=new BossLoot(205,27,311,Map.of());
        other.opened(Map.of("minecraft:diamond|Diamond",3));
        assert other.close(inferno,Map.of("minecraft:diamond|Diamond",2),Map.of("minecraft:diamond|Diamond",1),items,player);
        var second=inferno.bossLoot.history.getFirst();
        var named=second.boss().prepare(second,book,player,second.time(),true);
        assert !named.anonymous() && !upload.id().equals(named.id()) && named.items()==2;
        assert named.drops().equals(java.util.List.of(new Book.Drop(1,"Diamond",2,0xffffff)));
        second.boss().complete("shared");
        assert !second.boss().eligible(second,book,player,second.time());
        var temp=Files.createTempFile("boss-history",".json");
        try {
            book.save(temp);
            var loaded=Book.read(temp);
            var saved=RunHistory.all(loaded,loaded.zones.get("server:gatecraft.cz|minecraft:overworld"));
            assert saved.size()==2 && saved.getFirst().route().name.equals("Wither Boss");
            var restored=saved.stream().map(RunHistory.Entry::report).filter(r->!r.boss().shared).findFirst().orElseThrow();
            assert restored.loot().equals(report.loot());
            assert restored.boss().prepare(restored,loaded,player,now,false).equals(upload);
        } finally {
            Files.deleteIfExists(temp);
            Files.deleteIfExists(temp.resolveSibling(temp.getFileName()+".bak"));
        }
        System.out.println("OK: quiet boss chest history, net gains, no duplicate, isolated from the selected run");
    }
}

package cz.lootcompass;

import java.util.*;
import java.nio.file.Files;
import cz.lootcompass.Evidence.Observation;

final class ContainerSharingChecks {
    static void run() throws Exception {
        var b=new Book();
        assert b.needsSharingChoice("Runner") && b.suggestsContents("Runner");
        assert !b.sharesContents("Runner") && !b.sharesDrops("Runner");
        var path=Files.createTempFile("chest-choices",".json");
        try {
            // A saved pre-1.6.9 choice covers run sharing only.
            Files.writeString(path,"{\"autoShare\":false,\"shareAlias\":\"Runner\",\"shareDrops\":true}");
            var old=Book.read(path);
            assert old.needsSharingChoice("Runner") && old.suggestsContents("Runner");
            assert !old.sharesContents("Runner") && old.sharesDrops("Runner");
            assert !old.publishAutomatically("Runner");
            old.save(path);
            assert Book.read(path).needsSharingChoice("Runner");
            for (boolean choice:new boolean[]{true,false}) {
                old.shareContents=choice;
                old.save(path);
                // Legacy scanner settings never override a player's loot preferences.
                Files.writeString(path,Files.readString(path).replaceFirst("\\{","{\"shareObservations\":"+!choice+","));
                var saved=Book.read(path);
                assert !saved.needsSharingChoice("Runner");
                saved.save(path);
                assert !Files.readString(path).contains("shareObservations");
                assert saved.sharesDrops("Runner");
                assert saved.suggestsContents("Runner")==choice && saved.sharesContents("Runner")==choice;
                assert saved.needsSharingChoice("Other") && saved.suggestsContents("Other");
                assert !saved.sharesContents("Other") && !saved.publishAutomatically("Runner");
            }
        } finally {
            Files.deleteIfExists(path);
            Files.deleteIfExists(path.resolveSibling(path.getFileName()+".bak"));
        }
        b.shareAlias="Runner";
        b.autoShare=true;
        b.shareDrops=true;
        assert !b.sharesContents("Runner");
        b.shareContents=true;
        assert b.sharesContents("Runner") && !b.sharesContents("Other") && !b.sharesContents("");
        var status=new Evidence.Result();
        status.route="chaos-maze";
        status.presetSpots=45;
        status.contents=List.of(new Observation(3,"§eRuby",10,0xff5577ff,7),
                new Observation(3,"Ruby",2,0x5577ff,1),
                new Observation(4,"A".repeat(43),1,-1,0));
        assert Community.publicContents(status,true)==null;
        status.includeContents=true;
        var valid=List.of(new Observation(3,"Ruby",12,0x5577ff,8),
                new Observation(4,"Unnamed item",1,0xffffff,0));
        assert Community.publicContents(status,true).equals(valid);
        assert Community.publicContents(status,false)==null; // A private full-run timer.
        status.partial=true;
        assert Community.publicContents(status,false).equals(valid);
        assert Community.publicContents(status,true)==null;
        status.includeContents=false;
        assert Community.publicContents(status,false)==null;
        status.includeContents=true;
        for(var bad:List.of(new Observation(0,"Item",1,0,1),new Observation(46,"Item",1,0,1),
                new Observation(1,"Item",1,0,2),new Observation(2,"Item",3,0,-1),
                new Observation(3,"Item",1_000_001,0,0))){
            status.contents=List.of(bad);
            assert Community.publicContents(status,false)==null;
        }
        status.contents=Collections.nCopies(1537,valid.getFirst());
        assert Community.publicContents(status,false)==null;
        System.out.println("OK: independent chest stats and observation choices, migration, saved opt-out, partial vs private, safe labels and bounds");
    }
}

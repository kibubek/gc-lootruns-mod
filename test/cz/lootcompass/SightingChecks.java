package cz.lootcompass;

import com.google.gson.Gson;
import java.util.Map;
import static cz.lootcompass.FieldNotes.*;

final class SightingChecks {
    private static final long MINUTE=60_000, SERVER=1_800_000_000_000L, NOW=SERVER-11*MINUTE;
    private static Sighting marker(String value,int age,int lifetime) {
        long at=SERVER-age*MINUTE;
        return new Sighting(value,at,at+lifetime*MINUTE);
    }
    static void run() {
        var b=new FieldNotes();
        // Historical and live markers are returned in the same response. Never
        // trust a wall clock on the player's machine to expire tracker history.
        var raw=new Gson().fromJson("""
            {"signals":{"g1":{"value":"glowstone","at":%d}},
             "history":{"g1":{"value":"glowstone","at":%d,"until":%d},
                        "g2":{"value":"bedrock","at":%d,"until":%d}},
             "transitions":{"glowstone":{"at":%d,"until":%d}}}
            """.formatted(SERVER,SERVER,SERVER+120*MINUTE,SERVER-38*MINUTE,SERVER+82*MINUTE,
                    SERVER-12*MINUTE,SERVER+108*MINUTE),View.class);
        var mixed=b.view(NOW,raw,SERVER);
        assert mixed.seenCount("bedrock")==1 && mixed.count("bedrock")==0;
        assert mixed.historical("g2") && !mixed.historical("g1");
        assert mixed.latest().equals("g1") && mixed.history().get("g2").at()==NOW-38*MINUTE;
        assert SightingText.change(mixed,"glowstone",NOW).endsWith("12m ago");
        assert b.delta(NOW)==null;
        var old=b.view(NOW+5*MINUTE,raw,SERVER+5*MINUTE);
        assert old.historical("g1") && old.signals().isEmpty();
        assert b.view(NOW+82*MINUTE,raw,SERVER+82*MINUTE).history().size()==1;
        assert b.view(NOW+108*MINUTE,raw,SERVER+108*MINUTE).transitions().isEmpty();
        assert b.view(NOW+120*MINUTE,raw,SERVER+120*MINUTE).history().isEmpty();
        b.see("g1","bedrock",NOW+500);
        var direct=b.view(NOW+1000,raw,SERVER+1000);
        assert direct.seenCount("bedrock")==2 && direct.transitions().isEmpty();
        assert b.delta(NOW+1000).signals().equals(Map.of("g1","bedrock"));
        assert raw.history().get("g1").value().equals("glowstone");
        var newer=b.view(NOW+1000,new View(Map.of("g1",new Reading("glowstone",SERVER+900)),null,null),SERVER+1000);
        assert newer.seen("g1").equals("glowstone"); // legacy tracker
        var w=new FieldNotes();
        var encounter=new View(Map.of("gate",new Reading("open",SERVER)),null,null,Map.of(
                "lava",marker("filled",59,60),"boss",marker("alive",150,240),"lever1",marker("on",12,60),
                "lever2",marker("off",-1,60),"gate",marker("open",60,60)),Map.of());
        var phases=w.view(NOW,encounter,SERVER);
        assert phases.history().size()==3 && phases.seen("gate")==null;
        assert phases.levers().equals("?/4") && phases.seen("lever1").equals("on");
        assert phases.value("boss")==null && phases.bossReady()==null;
        assert w.view(NOW+MINUTE,encounter,SERVER+MINUTE).seen("lava")==null;
        assert w.view(NOW+90*MINUTE,encounter,SERVER+90*MINUTE).history().isEmpty();
        assert w.delta(NOW)==null;
        w.see("boss","dead",NOW-180*MINUTE);
        assert w.view(NOW,encounter,SERVER).bossReady()==null;
        w.see("lever3","on",NOW-30_000);
        w.see("witherflame","dead",NOW-30_000);
        w.see("lavafang","alive",NOW-30_000);
        var reset=new View(Map.of(),null,null,Map.of("lava",marker("filled",0,60)),
                Map.of("lava",new Sighting(null,SERVER-10_000,SERVER+3_590_000)));
        var after=w.view(NOW,reset,SERVER);
        assert after.history().size()==1 && after.signals().isEmpty();
        assert after.bossReady()==NOW+60*MINUTE; // A lava refill does not set a boss timer.
        w.see("lava","dry",NOW+1);
        assert w.view(NOW+1,reset,SERVER+1).transitions().isEmpty();
        w.clear();
        w.see("gate","open",NOW-9000);
        w.see("gate","closed",NOW-5000);
        assert w.view(NOW,encounter,SERVER).seen("lever1")==null;
        System.out.println("OK: J sightings, tracker clock, expiry, resets, priority and read-only history");
    }
}

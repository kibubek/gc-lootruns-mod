package cz.lootcompass;

import java.util.Map;
import static cz.lootcompass.FieldNotes.*;

final class ScoutChecks {
    static void run() {
        assert DungeonScout.SCAN_TICKS==40;
        assert DungeonScout.inferno("play.gatecraft.eu:25565","minecraft:world_inferno_2");
        assert !DungeonScout.inferno("other.example","minecraft:world_inferno_2");
        assert !DungeonScout.inferno("gatecraft.eu","minecraft:world_chaos");
        assert DungeonScout.LAVA_POOL.equals(new net.minecraft.core.BlockPos(60,8,173));
        var lights=GateCraftRoutes.bridges();
        assert lights.size()==20 && lights.getFirst().x==-8 && lights.getFirst().z==-309;
        lights.getFirst().x=100;
        assert GateCraftRoutes.bridges().getFirst().x==-8;

        long t=50_000_000;
        lava(t);
        var b=new FieldNotes();
        var blocks=Map.of("g1","glowstone","g2","bedrock");
        b.sample(blocks,t);
        assert b.delta(t)==null;
        b.sample(Map.of(),t+500); // chunk absent, require a fresh pair
        b.sample(blocks,t+1000);
        assert b.delta(t+1000)==null;
        b.sample(blocks,t+1500);
        assert b.delta(t+2000).signals().equals(blocks) && b.delta(t+2000).age()==500;
        b.sample(Map.of("g1","bedrock"),t+2000);
        assert b.value("g1",t+2000).equals("glowstone");
        b.sample(Map.of("g1","bedrock"),t+2500);
        assert b.value("g1",t+2500).equals("bedrock");
        assert b.delta(t+25_000)==null;
        var other=new View(Map.of("g2",new Reading("glowstone",8000),"g3",new Reading("bedrock",1000)),null,null);
        var merged=b.view(t+3000,other,8100);
        assert merged.count("glowstone")==1 && merged.count("bedrock")==2;
        assert b.value("g3",t+3000)==null && b.delta(t+3000).signals().size()==2;
        assert b.view(t+302_500,null,0).signals().isEmpty();
        b.clear();
        assert b.delta(t+5000)==null;

        var w=new FieldNotes();
        var e=new WitherEncounter(w);
        assert "witherflame".equals(WitherEncounter.named("§4Witherflame"));
        assert "lavafang".equals(WitherEncounter.named("Lavafang"));
        assert "boss".equals(WitherEncounter.named("the Wither Boss"));
        assert "boss".equals(WitherEncounter.named("Wither Boss - 700.0"));
        assert "enraged".equals(WitherEncounter.named("Enraged Wither Boss - 750.0"));
        assert "furious".equals(WitherEncounter.named("Furious Wither Boss - 741.0"));
        assert WitherEncounter.named("Furious Wither Boss Slayer")==null;
        assert WitherEncounter.named("Wither")==null && WitherEncounter.named("Wither Boss Slayer")==null;
        String tomb="[Tomb of Corruption] ";
        e.system("<Other> "+tomb+"Dungeon levers activated: 4/4",t);
        e.system(tomb+"Dungeon levers activated: 5/4",t);
        assert w.delta(t)==null;
        e.system(tomb+"Entry bosses defeated: 1/2. Defeat the remaining bosses to open the gate.",t);
        assert w.value("entryCount",t).equals("1") && w.value("witherflame",t)==null && w.value("lavafang",t)==null;
        e.system(tomb+"All entry bosses defeated (2/2). The gate has opened! Head upstairs to pull levers.",t+1);
        assert "open".equals(w.value("gate",t+1)) && w.view(t+1,null,0).count("dead")==2;
        e.system(tomb+"Dungeon levers activated: 3/4",t+2);
        assert w.view(t+2,null,0).levers().equals("3/4") && w.value("lever1",t+2)==null;
        w.see("lever3","off",t+3);
        w.see("lever4","off",t+3);
        assert !w.view(t+3,null,0).levers().equals("3/4");
        e.system(tomb+"Dungeon levers activated: 4/4",t+4);
        assert w.view(t+4,null,0).levers().equals("4/4") && w.value("boss",t+4)==null;
        String kill="[Wither's Downfall] The Wither has fallen again. King Zac has a reward for you.";
        e.alive("boss",t+5);
        e.system("[GateMobs] The boss is changind stage. Please Wait!",t+6);
        assert w.view(t+6,null,0).bossReady()==null;
        assert w.value("boss",t+45_005)==null && w.view(t+45_005,null,0).bossReady()==null;
        e.alive("boss",t+47_000);
        e.system(kill,t+48_000);
        e.system(kill,t+49_000);
        e.alive("boss",t+50_000);
        long ready=t+48_000+BOSS_RESET;
        assert w.view(t+50_000,null,0).bossReady()==ready;
        assert w.view(t+500_000,null,0).bossReady()==ready && w.value("boss",t+500_000)==null;
        assert w.view(ready,null,0).bossReady()==null;
        w.see("gate","closed",t+60_000);
        assert w.value("entryCount",t+60_000)==null && w.value("leverCount",t+60_000)==null;
        e.alive("boss",t+65_000);
        assert w.view(t+65_000,null,0).bossReady()==null;
        w.clear();
        e.clear();
        e.system(kill,t+70_000);
        assert w.view(t+70_000,null,0).bossReady()==null;
        e.system(tomb+"Dungeon levers activated: 4/4",t+71_000);
        assert w.view(t+71_000,null,0).bossReady()==null;
        e.system(kill,t+73_000);
        assert w.view(t+73_000,null,0).bossReady()==t+73_000+BOSS_RESET;
        assert w.delta(t+80_000).age()==7000;
        lootGate(t);
        System.out.println("OK: passive observations, unloaded spots, TTL, named mobs, gate, lever counts and witnessed four-hour reset");
    }
    private static void lava(long t) {
        var w=new FieldNotes();
        var dry=Map.of("lava","dry");
        var filled=Map.of("lava","filled");
        w.sample(dry,t);
        w.sample(Map.of(),t+2000);
        w.sample(dry,t+4000);
        assert w.delta(t+4000)==null;
        w.sample(dry,t+6000);
        assert w.delta(t+6000).signals().equals(dry);
        w.sample(filled,t+8000);
        assert w.delta(t+8000).signals().equals(dry);
        w.sample(filled,t+10000);
        assert w.delta(t+10000).signals().equals(filled);
        assert w.view(t+10000,null,0).bossReady()==null;
        assert w.view(t+310000,null,0).signals().isEmpty();
        w.see("boss","dead",t+12000);
        var remote=new View(Map.of("lava",new Reading("filled",9000)),null,null);
        var merged=w.view(t+320000,remote,9100);
        assert "filled".equals(merged.value("lava"));
        assert merged.bossReady()==t+12000+BOSS_RESET;
        assert w.delta(t+320000)==null;
    }
    private static void lootGate(long t) {
        var w=new FieldNotes();
        var e=new WitherEncounter(w);
        e.lootGate("open",t);
        e.lootGate("open",t+5000);
        assert w.view(t+5000,null,0).bossReady()==null;
        for(boolean lost:new boolean[]{false,true}) {
            w.clear();
            e.clear();
            e.alive("furious",t);
            e.lootGate("closed",t);
            if(lost) e.lootGate(null,t+2000);
            e.lootGate("open",t+4100);
            e.lootGate("open",t+6200);
            assert (w.view(t+6200,null,0).bossReady()!=null)==!lost;
        }
        for (String phase:new String[]{"boss","enraged","furious"}) {
            w.clear();
            e.clear();
            e.alive(phase,t);
            e.alive("boss",t);
            assert ("boss".equals(phase)?"alive":phase).equals(w.value("boss",t));
            assert w.value("boss",t+45_000)==null;
            e.lootGate("closed",t);
            e.lootGate(null,t+500);
            e.lootGate("open",t+1000);
            e.lootGate("open",t+3500);
            assert w.view(t+3500,null,0).bossReady()==null;
            e.lootGate("closed",t+4000);
            e.lootGate("open",t+5000);
            assert w.view(t+5000,null,0).bossReady()==null;
            e.lootGate("open",t+7000);
            Long ready=w.view(t+7000,null,0).bossReady();
            if ("furious".equals(phase)) {
                assert ready==t+7000+BOSS_RESET;
                assert w.delta(t+7000).age()==0;
            }
            else assert ready==null;
        }
        w.clear();
        e.clear();
        e.alive("furious",t);
        e.lootGate("closed",t);
        for (int i=1;i<=12;i++) {
            e.alive("furious",t+i*1000);
            e.lootGate("open",t+i*1000);
        }
        e.lootGate("open",t+15_000);
        assert w.view(t+15_000,null,0).bossReady()==null;
        e.system("[Wither's Downfall] The Wither is dead. Return to King Zac and tell him you have defeated it.",t+16_000);
        assert w.view(t+16_000,null,0).bossReady()==t+16_000+BOSS_RESET;
        System.out.println("OK: all Wither phases, gate replay, lost chunks, four-hour timer and quest confirmation");
    }
}

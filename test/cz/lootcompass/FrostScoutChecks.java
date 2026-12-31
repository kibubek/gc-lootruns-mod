package cz.lootcompass;

import net.minecraft.core.BlockPos;

final class FrostScoutChecks {
    static void run() {
        assert "elsa".equals(FrostScout.named("§9Grandfather Elsa - 400.0"));
        assert "elsa".equals(FrostScout.named("Christmas Warden Boss"));
        assert "pine".equals(FrostScout.named("Pine Monster - 1200/1500 ❤"));
        assert "pine".equals(FrostScout.named("Pine monster"));
        assert "nicholas".equals(FrostScout.named("Saint\u00a0Nicholas"));
        assert FrostScout.named("Grandfather Elsa Slayer")==null;
        assert FrostScout.named("[Pine Monster Boss] Reward")==null;
        assert FrostScout.named("Saint Nicholas appears at 35, 40, 100")==null;
        assert FrostScout.named("Warden")==null;
        assert FrostScout.named(null)==null;
        var tree=new Frost.Event("tree",814,70,-594,1000L,null);
        var mob=new Frost.Event("pine",814,70,-594,2000L,null);
        var origin=new BlockPos(814,70,-594);
        assert FrostScout.near(mob,origin.offset(56,0,0));
        assert !FrostScout.near(mob,origin.offset(56,1,1));
        assert FrostScout.atTree(tree,origin.offset(-16,-12,0));
        assert FrostScout.atTree(tree,origin.offset(0,12,16));
        assert !FrostScout.atTree(tree,origin.offset(16,0,16));
        assert !FrostScout.atTree(tree,origin.offset(0,13,0));
        assert !FrostScout.atTree(mob,origin);
        assert FrostScout.canonical(origin,origin.east()).equals(FrostScout.canonical(origin.east(),origin));
        assert FrostScout.canonical(origin,origin.north()).equals(FrostScout.canonical(origin.north(),origin));
        assert FrostScout.validSlots(27,27,63);
        assert FrostScout.validSlots(54,54,90);
        assert !FrostScout.validSlots(27,54,90);
        assert !FrostScout.validSlots(54,54,54);
        assert !FrostScout.validSlots(9,9,45);
        var contents=new FrostScout.Contents();
        assert "stocked".equals(contents.change(false,false));
        assert contents.change(true,false)==null;
        assert contents.change(false,false)==null; // temporary cursor swap
        for (int i=0;i<3;i++) assert contents.change(true,false)==null;
        assert "empty".equals(contents.change(true,false));
        assert contents.change(true,true)==null; // no duplicate on close
        var quick=new FrostScout.Contents();
        assert "stocked".equals(quick.change(false,false));
        assert "empty".equals(quick.change(true,true)); // immediate close after pickup
        assert "empty".equals(new FrostScout.Contents().change(true,true));
        System.out.println("OK: Frost names, event radius, copper chest identity, menu validation and close");
    }
}

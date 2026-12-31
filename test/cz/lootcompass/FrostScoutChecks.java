package cz.lootcompass;

import net.minecraft.core.BlockPos;
import java.util.List;
import java.util.Map;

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
        var gem=new FrostScout.Label("Gem",0x112233);
        var gift=new FrostScout.Label("Gift",0xabcdef);
        var first=Map.of(gem,6,gift,1);
        var remaining=Map.of(gem,3);
        var partial=new FrostScout.Reading("partial",List.of(new Frost.Item("Gem",3,0x112233)));
        var empty=new FrostScout.Reading("empty",null);
        assert "stocked".equals(contents.change(first,first,false).state());
        assert contents.change(first,Map.of(),false)==null;
        assert contents.change(first,first,false)==null; // temporary cursor swap
        for (int i=0;i<3;i++) assert contents.change(first,remaining,false)==null;
        assert partial.equals(contents.change(first,remaining,false));
        assert contents.change(first,remaining,true)==null;
        assert partial.equals(new FrostScout.Contents().change(first,remaining,false)); // reopen
        var deposit=new FrostScout.Label("Personal item",0);
        assert new FrostScout.Contents().change(Map.of(),Map.of(deposit,1),true).items()==null;
        assert partial.equals(new FrostScout.Contents().change(first,Map.of(gem,3,deposit,1),true));
        assert empty.equals(contents.change(first,Map.of(),true));
        assert contents.change(first,Map.of(),true)==null; // no duplicate on close
        var quick=new FrostScout.Contents();
        assert "stocked".equals(quick.change(first,first,false).state());
        assert partial.equals(quick.change(first,remaining,true)); // immediate close after pickup
        assert empty.equals(new FrostScout.Contents().change(Map.of(),Map.of(),true));
        System.out.println("OK: Frost names, event radius, copper chest identity, menu validation and close");
    }
}

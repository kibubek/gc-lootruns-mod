package cz.lootcompass;

import cz.lootcompass.Book.*;
import net.minecraft.core.BlockPos;

final class BridgeEntryChecks {
    static void run() throws Exception {
        String dimension="minecraft:world_inferno_2";
        var zone=new Zone();
        GateCraftRoutes.install(zone,"gatecraft.cz",dimension,false);
        var route=zone.routes.getFirst();
        var first=route.spots.getFirst();
        var pos=new BlockPos(first.x,first.y,first.z);
        var extra=new Spot("Custom",first.x,first.y+1,first.z);
        extra.kind=Kind.GLOW;
        extra.trigger=Trigger.ENTRY;
        route.spots.addFirst(extra);
        var scout=new DungeonScout();
        scout.bridgeBedrock(route,dimension,pos.above(),null);
        scout.bridgeBedrock(route,"minecraft:world_chaos",pos,null);
        route.spots.remove(first);
        scout.bridgeBedrock(route,dimension,pos,null);
        assert scout.view(FieldNotes.BRIDGES,null).signals().isEmpty();
        route.spots.addLast(first);
        scout.bridgeBedrock(route,dimension,pos,null);
        var view=scout.view(FieldNotes.BRIDGES,null);
        assert view.signals().size()==1 && "bedrock".equals(view.value("g1"));
        scout.reset();
        assert scout.view(FieldNotes.BRIDGES,null).signals().isEmpty();
    }
}

package cz.lootcompass;

import cz.lootcompass.ReportScreen.Row;
import java.util.*;
import static cz.lootcompass.LootRarity.*;

final class RarityChecks {
    static void run() {
        assert label("Rarity: Epic")==EPIC && label("✦ Rarita: Vzácná ✦")==RARE;
        assert label("[LEGENDARY]")==LEGENDARY && label("Mythic")==MYTHIC;
        assert label("Uncommon")==UNCOMMON && label("common")==COMMON;
        assert label("A rare drop from a boss")==null && label("Tier 7")==null;
        assert fromGlow(0xff55ff,COMMON)==EPIC && fromGlow(0x3dc8ff,COMMON)==RARE;
        assert fromGlow(0x55ffff,COMMON)==RARE && fromGlow(0xffff55,COMMON)==UNCOMMON;
        assert fromGlow(-1,COMMON)==COMMON && fromGlow(0x867641,RARE)==RARE;

        var rows=new ArrayList<>(List.of(new Row("Stone",512,null,COMMON),
                new Row("Zinc",4,null,RARE), new Row("Dust",56,null,UNCOMMON),
                new Row("Gem",1,null,EPIC), new Row("Ash",4,null,RARE), new Row("Rod",8,null,RARE)));
        rows.sort(Row.ORDER);
        assert rows.stream().map(Row::name).toList().equals(List.of("Gem","Rod","Ash","Zinc","Dust","Stone"));
        System.out.println("OK: report rarity before quantity and name, lore labels, GateCraft colors and fallback");
    }
}

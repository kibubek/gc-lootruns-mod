package cz.lootcompass;

import cz.lootcompass.Book.*;
import java.util.*;

final class RunHistory {
    record Entry(Route route, Report report) {}

    // Zone keys are world|dimension. Compare the whole world key, including server port.
    private static String world(String key) {
        int separator=key.lastIndexOf('|');
        return separator>0?key.substring(0,separator):null;
    }

    static List<Entry> all(Book book,Zone current) {
        String scope=null;
        for (var pair:book.zones.entrySet()) {
            if (pair.getValue()==current) {
                scope=world(pair.getKey());
                break;
            }
        }
        List<Entry> runs=new ArrayList<>();
        for (var pair:book.zones.entrySet()) {
            if (pair.getValue()!=current && (scope==null || !scope.equals(world(pair.getKey())))) continue;
            for (Route route:pair.getValue().routes)
                for (Report report:route.history) runs.add(new Entry(route,report));
            Route boss=pair.getValue().bossLoot;
            if (boss!=null) for (Report report:boss.history) runs.add(new Entry(boss,report));
        }
        runs.sort(Comparator.comparingLong((Entry entry)->entry.report().time()).reversed());
        return runs;
    }
}

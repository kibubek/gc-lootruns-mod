package cz.lootcompass;

import cz.lootcompass.Book.*;
import java.util.*;

final class RunHistoryChecks {
    private static Report run(long time) {
        return new Report(time,111,112,Map.of(),42,Map.of(),List.of(),null,List.of(),null);
    }

    static void run() {
        Book book=new Book();
        Zone lobby=new Zone(), dungeon=new Zone(), other=new Zone(), differentPort=new Zone();
        book.zones.put("server:example|minecraft:lobby",lobby);
        book.zones.put("server:example|minecraft:dungeon",dungeon);
        book.zones.put("server:example.org|minecraft:dungeon",other);
        book.zones.put("server:example:25565|minecraft:dungeon",differentPort);
        other.create("Other").history.add(run(400));
        differentPort.create("Different port").history.add(run(500));
        assert RunHistory.all(book,lobby).isEmpty();
        Route wither=dungeon.create("Wither"), second=dungeon.create("Second");
        wither.history.addAll(List.of(run(300),run(100)));
        second.history.add(run(200));
        var rows=RunHistory.all(book,lobby);
        assert rows.stream().map(row->row.report().time()).toList().equals(List.of(300L,200L,100L));
        assert rows.getFirst().route()==wither && rows.getFirst().report()==wither.history.getFirst();
        assert !rows.getFirst().report().partial() && !rows.getFirst().report().alreadyLooted();
        assert lobby.route()==null && dungeon.route()==second;
        Route empty=lobby.create("Empty");
        assert RunHistory.all(book,lobby).equals(rows) && lobby.route()==empty;
        assert RunHistory.all(book,new Zone()).isEmpty();
        System.out.println("OK: lobby history, server isolation, newest first, unchanged route selection");
    }
}

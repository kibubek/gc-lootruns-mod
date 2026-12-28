package cz.lootcompass;

final class StartNoticeChecks {
    static void run() {
        String route="wither-dungeon";
        long at=1_000_000;
        assert StartNotices.recent(route,at,at+119999,"estimated");
        assert StartNotices.recent("blazing-bridges",at,at,"unknown");
        assert !StartNotices.recent(route,at,at+120000,"estimated");
        assert !StartNotices.recent(route,at,at,"cooldown");
        assert !StartNotices.recent(route,at,at-1,"unknown");
        assert !StartNotices.recent(route,null,at,"unknown");
        for (String id:new String[]{"enderia","marshes-of-oblivion","skeledar","chaos-maze","custom"})
            assert !StartNotices.recent(id,at,at,"unknown");
        var notices=new StartNotices();
        notices.pending(route);
        assert !notices.first(route,at);
        notices.remember(route,at);
        notices.settled(route);
        assert !notices.first(route,at);
        assert notices.first(route,at+1);
        assert !notices.first(route,at+1);
        assert !notices.first(route,at);
        assert notices.first("blazing-bridges",at);
        System.out.println("OK: anonymous Inferno starts expire, skip own chat and never announce Chaosphere");
    }
}

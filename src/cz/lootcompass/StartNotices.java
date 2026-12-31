package cz.lootcompass;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** The tracker timestamps both the start acknowledgement and the public snapshot. */
final class StartNotices {
    private final Map<String,Long> seen=new ConcurrentHashMap<>();
    private final Map<String,Integer> sending=new HashMap<>();

    static boolean supported(String route) {
        return switch (route) {
            case "blazing-bridges","wither-dungeon","copper-dungeon",
                 "pillager-village","pillager-tree","christmas-village-tree" -> true;
            case null, default -> false;
        };
    }
    static boolean recent(String route,Long at,long now,String state) {
        return supported(route) && at!=null && at>0 && at<=now && now-at<120_000L
                && !"cooldown".equals(state);
    }
    // A poll can overtake our own acknowledgement. Wait for it before showing a chat message.
    void pending(String route) {sending.merge(route,1,Integer::sum);}
    void settled(String route) {sending.computeIfPresent(route,(_,n)->n==1?null:n-1);}
    void remember(String route,long at) {seen.merge(route,at,Math::max);}
    boolean first(String route,long at) {
        if (sending.containsKey(route) || seen.getOrDefault(route,0L)>=at) return false;
        remember(route,at);
        return true;
    }
}

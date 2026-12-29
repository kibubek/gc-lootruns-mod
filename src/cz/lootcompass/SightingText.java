package cz.lootcompass;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

final class SightingText {
    private static final DateTimeFormatter CLOCK=DateTimeFormatter.ofPattern("HH:mm:ss",Locale.ROOT)
            .withZone(ZoneId.systemDefault());
    static String ago(long at,long now) {
        long seconds=Math.max(0,now-at)/1000;
        if (seconds<10) return "just now";
        if (seconds<60) return seconds+"s ago";
        if (seconds<3600) return seconds/60+"m ago";
        return seconds/3600+"h "+seconds/60%60+"m ago";
    }
    static String when(long at,long now) {
        return CLOCK.format(Instant.ofEpochMilli(at))+" · "+ago(at,now);
    }
    static String display(String value) {
        return value==null?"Unknown":Character.toUpperCase(value.charAt(0))+value.substring(1);
    }
    static String label(String key,String value) {
        if ("leverCount".equals(key)) return value+"/4 levers on";
        if ("entryCount".equals(key)) return value+"/2 minibosses defeated";
        String name=switch (key) {
            case "gate" -> "Iron gate";
            case "arenaGate" -> "Arena barrier";
            case "finalGate" -> "Loot gate";
            case "lava" -> "Lava pool";
            case "boss" -> "Wither Boss";
            case "lever1","lever2","lever3","lever4" -> "Lever "+key.charAt(5);
            default -> display(key);
        };
        return name+" · "+display(value);
    }
    static String summary(FieldNotes.View view,boolean bridges,long now) {
        String key=view.latest();
        if (key==null) return "";
        long at=view.history().get(key).at();
        if (!bridges) return "Last seen "+ago(at,now)+" · "+label(key,view.seen(key));
        int glow=view.seenCount("glowstone"),rock=view.seenCount("bedrock");
        return "Scan "+ago(at,now)+(glow>0?" · "+glow+" glowstone":"")+(rock>0?" · "+rock+" bedrock":"")
                +(glow+rock<20?" · "+(20-glow-rock)+" unknown":"");
    }
    static String change(FieldNotes.View view,String key,long now) {
        var event=view.transitions().get(key);
        if (event==null) return "";
        String title=switch (key) {
            case "gate" -> "Iron gate closed again";
            case "lava" -> "Lava refilled";
            default -> "Glowstone returned";
        };
        return title+" · "+ago(event.at(),now);
    }
}

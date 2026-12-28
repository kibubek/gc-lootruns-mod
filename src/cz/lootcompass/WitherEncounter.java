package cz.lootcompass;

import java.util.Locale;
import java.util.regex.Pattern;

/** Only dungeon system messages and recognised encounter names are evidence. */
final class WitherEncounter {
    private static final String TOMB="[Tomb of Corruption] ";
    private static final Pattern LEVERS=Pattern.compile("Dungeon levers activated: ([1-4])/4[.!]?");
    private static final Pattern NAME=Pattern.compile(
            "^(?:the )?(witherflame|lavafang|(?:enraged |furious )?wither boss)(?:\\s*[-|•:·(\\[]?\\s*(?:phase|stage|lv\\.?|level)?\\s*[0-9ivx]+[%/0-9 .k❤♥)\\]]*)?$");
    private final FieldNotes notes;
    private long killed,lastFurious,lastLive,lastClosed,opened;
    WitherEncounter(FieldNotes notes) {this.notes=notes;}
    void clear() {killed=lastFurious=lastLive=lastClosed=opened=0;}
    private static String clean(String text) {
        return text.replaceAll("(?i)§[0-9a-fk-orx]","").replace('\u00a0',' ').strip().replaceAll("\\s+"," ");
    }
    static String named(String title) {
        if (title==null || title.length()>160) return null;
        var m=NAME.matcher(clean(title).toLowerCase(Locale.ROOT));
        if (!m.matches()) return null;
        return switch (m.group(1)) {
            case "wither boss" -> "boss";
            case "enraged wither boss" -> "enraged";
            case "furious wither boss" -> "furious";
            default -> m.group(1);
        };
    }
    static boolean finalBoss(String key) {
        return "boss".equals(key) || "enraged".equals(key) || "furious".equals(key);
    }
    void alive(String key,long now) {
        if (key==null) return;
        if (finalBoss(key)) {
            if (killed!=0 && now-killed<15_000) return;
            // A plain entity name can accompany a more specific boss bar.
            if (lastLive==now && ("furious".equals(notes.value("boss",now)) || "boss".equals(key))) return;
            lastLive=now;
            if ("furious".equals(key)) lastFurious=now;
            notes.see("boss","boss".equals(key)?"alive":key,now);
            return;
        }
        if ("dead".equals(notes.value(key,now)) && "open".equals(notes.value("gate",now))) return;
        notes.see(key,"alive",now);
    }
    private void defeated(long at) {
        killed=at;
        lastFurious=lastLive=lastClosed=opened=0;
        notes.see("boss","dead",at);
    }
    // The loot gate may stay open for hours. Only a witnessed transition
    // during the last phase, with no remaining boss, can date a kill.
    void lootGate(String block,long now) {
        if (block==null) {
            lastClosed=opened=0;
        } else if ("closed".equals(block)) {
            lastClosed=now;
            opened=0;
        } else if ("open".equals(block)) {
            // Two matching 40-tick samples confirm "open". Allow a second
            // of jitter, but never bridge an explicitly unloaded sample.
            if (lastClosed!=0 && now-lastClosed<=5000 && lastFurious!=0 && now-lastFurious<=15_000
                    && "furious".equals(notes.value("boss",now))) opened=now;
            lastClosed=0;
            if (opened!=0 && now-opened>8000) opened=0;
            // The gate itself may already have been reported. Date the new
            // evidence at confirmation so the two signed events stay ordered.
            if (opened!=0 && now-opened>=2000 && now-lastLive>=2000 && "furious".equals(notes.value("boss",now)))
                defeated(now);
        }
    }
    void system(String message,long now) {
        if (message==null || message.length()>256) return;
        String line=clean(message);
        if (line.startsWith(TOMB)) {
            String text=line.substring(TOMB.length());
            if (text.startsWith("Entry bosses defeated: 1/2.")) {
                notes.see("entryCount","1",now);
            } else if (text.startsWith("All entry bosses defeated (2/2). The gate has opened!")) {
                notes.see("entryCount","2",now);
                notes.see("witherflame","dead",now);
                notes.see("lavafang","dead",now);
                notes.see("gate","open",now);
            } else {
                var m=LEVERS.matcher(text);
                if (m.matches()) notes.see("leverCount",m.group(1),now);
            }
        }
        // Only accept the inbound quest completion while in the dungeon,
        // backed by a sighting or a recent 4/4 activation. Ignore chat redraws.
        if ((FieldNotes.living(notes.value("boss",now)) || "4".equals(notes.value("leverCount",now))) && (
                line.equals("[Wither's Downfall] The Wither has fallen again. King Zac has a reward for you.") ||
                line.equals("[Wither's Downfall] The Wither is dead. Return to King Zac and tell him you have defeated it."))) {
            defeated(now);
        }
    }
}

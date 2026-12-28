package cz.lootcompass;

import java.util.Locale;
import java.util.regex.Pattern;

/** Only dungeon system messages and recognised encounter names are evidence. */
final class WitherEncounter {
    private static final String TOMB="[Tomb of Corruption] ";
    private static final Pattern LEVERS=Pattern.compile("Dungeon levers activated: ([1-4])/4[.!]?");
    private static final Pattern NAME=Pattern.compile(
            "^(?:the )?(witherflame|lavafang|wither boss)(?:\\s*[-|•:·(\\[]?\\s*(?:phase|stage|lv\\.?|level)?\\s*[0-9ivx]+[%/0-9 .k❤♥)\\]]*)?$");
    private final FieldNotes notes;
    private long killed;
    WitherEncounter(FieldNotes notes) {this.notes=notes;}
    void clear() {killed=0;}
    private static String clean(String text) {
        return text.replaceAll("(?i)§[0-9a-fk-orx]","").replace('\u00a0',' ').strip().replaceAll("\\s+"," ");
    }
    static String named(String title) {
        if (title==null || title.length()>160) return null;
        var m=NAME.matcher(clean(title).toLowerCase(Locale.ROOT));
        if (!m.matches()) return null;
        return m.group(1).equals("wither boss")?"boss":m.group(1);
    }
    void alive(String key,long now) {
        if (key==null || ("boss".equals(key) && killed!=0 && now-killed<15_000)) return;
        if (!"boss".equals(key) && "dead".equals(notes.value(key,now)) && "open".equals(notes.value("gate",now))) return;
        notes.see(key,"alive",now);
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
        if (("alive".equals(notes.value("boss",now)) || "4".equals(notes.value("leverCount",now))) && (
                line.equals("[Wither's Downfall] The Wither has fallen again. King Zac has a reward for you.") ||
                line.equals("[Wither's Downfall] The Wither is dead. Return to King Zac and tell him you have defeated it."))) {
            killed=now;
            notes.see("boss","dead",now);
        }
    }
}

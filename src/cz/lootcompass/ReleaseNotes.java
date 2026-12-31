package cz.lootcompass;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Bundled with each build, so the changelog works offline with update checks disabled. */
record ReleaseNotes(String version,List<String> items) {
    private static final Pattern HEADING=Pattern.compile("^#{1,2}\\s+(?:Loot Compass )?(\\d+\\.\\d+\\.\\d+)\\b");
    private static final Pattern LINK=Pattern.compile("\\[([^]]+)]\\([^)]+\\)");

    static List<ReleaseNotes> bundled() {
        try (var in=ReleaseNotes.class.getResourceAsStream("/assets/lootcompass/changelog.md")) {
            if (in!=null) return parse(new String(in.readAllBytes(),StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // Keep the rest of Updates usable if the local resource cannot be read.
        }
        return List.of();
    }

    static List<ReleaseNotes> parse(String markdown) {
        var releases=new ArrayList<ReleaseNotes>();
        var items=new ArrayList<String>();
        String version=null;
        for (String line:markdown.lines().toList()) {
            var heading=HEADING.matcher(line);
            if (heading.find()) {
                if (!items.isEmpty()) releases.add(new ReleaseNotes(version,List.copyOf(items)));
                items.clear();
                version=heading.group(1);
            } else if (version!=null && line.startsWith("- ")) {
                String note=LINK.matcher(line.substring(2)).replaceAll("$1")
                        .replace("**","").replace("`","").strip();
                if (!note.isEmpty()) items.add(note);
            }
        }
        if (!items.isEmpty()) releases.add(new ReleaseNotes(version,List.copyOf(items)));
        return List.copyOf(releases);
    }
}

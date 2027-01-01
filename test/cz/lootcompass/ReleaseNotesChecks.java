package cz.lootcompass;

import java.util.List;

final class ReleaseNotesChecks {
    static void run() {
        var parsed=ReleaseNotes.parse("""
                # Loot Compass 2.1.0 · In development
                For Minecraft Java.
                - Open **J → Updates** for [changes](https://example.invalid/notes).
                - Visit `10, 5, 76` in Snowy Land.

                ## 2.0.9
                ## 2.0.8
                - Earlier change.
                """);
        assert parsed.equals(List.of(
                new ReleaseNotes("2.1.0",List.of("Open J → Updates for changes.","Visit 10, 5, 76 in Snowy Land.")),
                new ReleaseNotes("2.0.8",List.of("Earlier change."))));
        assert ReleaseNotes.parse("# Changelog\n- No version").isEmpty();
        var bundled=ReleaseNotes.bundled();
        assert !bundled.isEmpty() : "Missing packaged changelog";
        assert bundled.stream().anyMatch(n->n.version().equals("1.6.12"));
        assert bundled.stream().anyMatch(n->n.version().equals("1.6.1"));
        for (int i=1;i<bundled.size();i++)
            assert UpdateChecker.compare(bundled.get(i-1).version(),bundled.get(i).version())>0;
        System.out.println("OK: offline changelog, Markdown cleanup and "+bundled.size()+" bundled versions");
    }
}

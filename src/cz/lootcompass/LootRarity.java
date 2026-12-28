package cz.lootcompass;

import java.util.Locale;
import java.util.regex.Pattern;

/** Report order, highest first. The saved glow doubles as a fallback for older reports. */
enum LootRarity {
    MYTHIC, LEGENDARY, EPIC, RARE, UNCOMMON, COMMON;

    // A description such as "A rare drop from a boss" is not a tier label.
    private static final Pattern LABEL=Pattern.compile(
            "(?iuU)^[\\s\\[★✦◆•]*(?:(?:rarity|rarita|tier)\\s*[:=–-]?\\s*)?(\\p{L}+)[\\]\\s★✦◆•]*$");

    static LootRarity label(String line) {
        var m=LABEL.matcher(line);
        if (!m.matches()) return null;
        return switch (m.group(1).toLowerCase(Locale.ROOT)) {
            case "mythic","mythical","divine","mytický","mytická","mytické" -> MYTHIC;
            case "legendary","legendární" -> LEGENDARY;
            case "epic","epický","epická","epické" -> EPIC;
            case "rare","vzácný","vzácná","vzácné" -> RARE;
            case "uncommon","neobvyklý","neobvyklá","neobvyklé" -> UNCOMMON;
            case "common","běžný","běžná","běžné" -> COMMON;
            default -> null;
        };
    }

    static LootRarity fromGlow(int glow,LootRarity fallback) {
        // GateCraft uses #3DC8FF for blue materials in addition to Minecraft's aqua.
        return switch (glow) {
            case 0xff55ff,0xaa00aa -> EPIC;
            case 0x3dc8ff,0x55ffff,0x5555ff -> RARE;
            case 0xffff55,0x55ff55 -> UNCOMMON;
            default -> fallback;
        };
    }
}

package kr.jsp.rpg;

import java.util.List;

record DungeonObjective(String theme, boolean hardOnly) {
    static final List<String> THEMES = List.of("crypt", "grove", "ember");

    static DungeonObjective forQuest(String id, boolean investigate) {
        return switch (id) {
            case "d4", "s7" -> new DungeonObjective("crypt", false);
            case "d5", "s8" -> new DungeonObjective("grove", false);
            case "d6", "s9", "m10" -> new DungeonObjective("ember", false);
            case "m8" -> new DungeonObjective(investigate ? "crypt" : "grove", false);
            case "m9" -> new DungeonObjective(investigate ? "grove" : "crypt", false);
            case "w1" -> new DungeonObjective("all", false);
            case "m11" -> new DungeonObjective("all", true);
            default -> null;
        };
    }

    boolean distinct() { return theme.equals("all"); }

    boolean accepts(String cleared, boolean hard) {
        return (!hardOnly || hard) && THEMES.contains(cleared) && (distinct() || theme.equals(cleared));
    }

    static String title(String theme) {
        return switch (theme) {
            case "crypt" -> "침묵의 지하성";
            case "grove" -> "망각의 숲 성소";
            case "ember" -> "잿불 요새";
            default -> throw new IllegalArgumentException(theme);
        };
    }
}

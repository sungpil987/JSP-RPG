package kr.jsp.rpg;

/** The three bits are stable save identifiers, independent of menu ordering. */
record DungeonCircuit(boolean hard, int mask, int rounds) {
    DungeonCircuit {
        if (mask < 0 || mask >= 7) mask = 0;
        rounds = Math.max(0, rounds);
    }

    private static int bit(String theme) {
        return switch (theme) {
            case "crypt" -> 1;
            case "grove" -> 2;
            case "ember" -> 4;
            default -> throw new IllegalArgumentException(theme);
        };
    }

    int count() { return Integer.bitCount(mask); }
    boolean cleared(String theme) { return (mask & bit(theme)) != 0; }
    int gold() { return hard ? 600 : 300; }
    int shards() { return hard ? 16 : 8; }

    String next() {
        for (String theme : DungeonObjective.THEMES) if (!cleared(theme)) return theme;
        throw new IllegalStateException("Invalid dungeon circuit");
    }

    record Result(DungeonCircuit state, boolean completed, boolean duplicate) {
        DungeonLoot.Reward addTo(DungeonLoot.Reward base) {
            return completed ? new DungeonLoot.Reward(base.xp(), base.gold()+state.gold(),
                base.shards()+state.shards()) : base;
        }
    }

    Result clear(String theme) {
        if (cleared(theme)) return new Result(this,false,true);
        int updated = mask | bit(theme);
        boolean complete = updated == 7;
        int total = complete && rounds < Integer.MAX_VALUE ? rounds+1 : rounds;
        return new Result(new DungeonCircuit(hard, complete ? 0 : updated, total),complete,false);
    }
}

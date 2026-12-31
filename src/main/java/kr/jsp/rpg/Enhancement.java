package kr.jsp.rpg;

record Enhancement(int level, int failures) {
    Enhancement {
        if (level < 0 || level >= 10) throw new IllegalArgumentException("Invalid enhancement level");
        failures = Math.min(4, Math.max(0, failures));
    }

    int gold() { return 30 + level * 20; }
    int shards() { return 2 + level; }
    int chance() { return Math.min(100, Math.max(40, 100 - level * 7) + failures * 15); }
    int attemptsLeft() { return 1 + (100 - chance() + 14) / 15; }

    boolean succeeds(int roll) {
        if (roll < 0 || roll >= 100) throw new IllegalArgumentException("Invalid roll");
        return roll < chance();
    }
}

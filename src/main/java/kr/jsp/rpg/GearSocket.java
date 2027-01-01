package kr.jsp.rpg;

/** Immutable rules for the additive socket bonus on RPG equipment. */
record GearSocket(int capacity, int installed, int gem) {
    static final int MAX_CAPACITY = 2;
    static final int SHARDS = 2;

    GearSocket {
        if (capacity < 0 || capacity > MAX_CAPACITY || installed < 0 || installed > capacity
                || gem < 0 || gem > 3 || (installed == 0 && gem != 0)
                || (installed > 0 && gem == 0)) {
            throw new IllegalArgumentException("Invalid socket state");
        }
    }

    static int capacityForRank(int rank) {
        return rank >= 4 ? 2 : rank >= 2 ? 1 : 0;
    }

    static int goldCost(int gem) {
        return switch (gem) {
            case 1 -> 40;
            case 2 -> 50;
            case 3 -> 60;
            default -> throw new IllegalArgumentException("Unknown gem");
        };
    }

    int attack() { return gem == 1 ? installed * 2 : 0; }
    int defense() { return gem == 2 ? installed * 2 : 0; }
    int critical() { return gem == 3 ? installed * 2 : 0; }
    boolean canInstall(int selectedGem) { return installed < capacity && selectedGem >= 1 && selectedGem <= 3; }
    GearSocket install(int selectedGem) {
        if (!canInstall(selectedGem)) throw new IllegalStateException("No available socket");
        return new GearSocket(capacity, installed + 1, selectedGem);
    }
}

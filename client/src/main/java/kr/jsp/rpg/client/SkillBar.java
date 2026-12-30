package kr.jsp.rpg.client;

final class SkillBar {
    record Slot(int cost, int duration, int remaining) {}
    private final Slot[] slots = new Slot[4];
    private final long received;
    private final int mana, level;
    private final boolean weapon;

    private SkillBar(String[] fields, long now) {
        received = now;
        mana = number(fields[1]);
        level = number(fields[2]);
        weapon = number(fields[3]) == 1;
        for (int i=0; i<slots.length; i++) {
            int offset = 4 + 3*i;
            int cost = number(fields[offset]);
            int duration = number(fields[offset+1]);
            int remaining = number(fields[offset+2]);
            if (duration == 0 || remaining > duration) throw new IllegalArgumentException();
            slots[i] = new Slot(cost, duration, remaining);
        }
    }

    private static int number(String value) {
        int n = Integer.parseInt(value);
        if (n < 0) throw new IllegalArgumentException();
        return n;
    }

    static SkillBar parse(String message, long now) {
        String[] f = message.split("\\|",-1);
        if (f.length != 16 || !"SK1".equals(f[0]) || !("0".equals(f[3]) || "1".equals(f[3]))) return null;
        try { return new SkillBar(f, now); }
        catch (IllegalArgumentException invalid) { return null; }
    }

    boolean fresh(long now) { return now >= received && now - received < 5000; }
    Slot slot(int i) { return slots[i]; }
    int left(int i,long now) {
        return (int)Math.max(0, slots[i].remaining() - Math.max(0,now-received));
    }
    String restriction(int i) {
        if (i==3 && level<10) return "Lv.10";
        if (i!=2 && !weapon) return "무기 필요";
        if (mana<slots[i].cost()) return "마나 부족";
        return "";
    }
}

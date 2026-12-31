package kr.jsp.rpg;

/** Secondary-hit follow-ups. Paired in Job order, offense then sustain. */
enum Awakening {
    BLADE("연속 베기", "1번 즉시 충전 · 신속 I 3초", Reset.PRIMARY, Buff.SPEED, 3, 1, 0, 0),
    GUARD("철벽", "적 약화 I 4초 · 체력 2 회복", Reset.NONE, Buff.WEAKNESS, 4, 1, 2, 0),
    FROST("절대영도", "적 둔화 III 3초 · 1번 즉시 충전", Reset.PRIMARY, Buff.SLOW, 3, 3, 0, 0),
    ELEMENT("원소 순환", "MP 15 회복 · 회피 즉시 충전", Reset.DODGE, Buff.NONE, 0, 0, 0, 15),
    HAWK("매의 눈", "적 발광 6초 · 1번 즉시 충전", Reset.PRIMARY, Buff.GLOW, 6, 1, 0, 0),
    SNARE("덩굴 화살", "적 둔화 II 4초 · MP 10 회복", Reset.NONE, Buff.SLOW, 4, 2, 0, 10),
    SHADOW("잔영", "회피 즉시 충전 · 신속 II 3초", Reset.DODGE, Buff.SPEED, 3, 2, 0, 0),
    VENOM("마비독", "적 둔화 III 3초 · MP 8 회복", Reset.NONE, Buff.SLOW, 3, 3, 0, 8),
    VERDICT("심판의 낙인", "적 약화 II 3초 · 1번 즉시 충전", Reset.PRIMARY, Buff.WEAKNESS, 3, 2, 0, 0),
    LIGHT("여명", "재생 I 6초 · MP 8 회복", Reset.NONE, Buff.REGEN, 6, 1, 0, 8),
    SOUL("영혼 결속", "적 약화 I 5초 · MP 12 회복", Reset.NONE, Buff.WEAKNESS, 5, 1, 0, 12),
    LEGION("망자의 공물", "체력 3 · MP 10 회복", Reset.NONE, Buff.NONE, 0, 0, 3, 10),
    DRAGON("용의 추격", "1번 즉시 충전 · 신속 II 2초", Reset.PRIMARY, Buff.SPEED, 2, 2, 0, 0),
    SPEAR("전열 정비", "회피 즉시 충전 · 저항 I 3초", Reset.DODGE, Buff.RESIST, 3, 1, 0, 0),
    FIST("연격", "1번 즉시 충전 · MP 8 회복", Reset.PRIMARY, Buff.NONE, 0, 0, 0, 8),
    CHI("운기조식", "재생 I 5초 · 회피 즉시 충전", Reset.DODGE, Buff.REGEN, 5, 1, 0, 0);

    enum Reset { NONE, PRIMARY, DODGE }
    enum Buff { NONE, SPEED, WEAKNESS, SLOW, GLOW, REGEN, RESIST }
    final String name, description;
    final Reset reset;
    final Buff buff;
    final int seconds, strength, health, mana;

    Awakening(String name, String description, Reset reset, Buff buff, int seconds, int strength, int health, int mana) {
        this.name=name;
        this.description=description;
        this.reset=reset;
        this.buff=buff;
        this.seconds=seconds;
        this.strength=strength;
        this.health=health;
        this.mana=mana;
    }

    private static final Awakening[] PROFILES=values();

    static Awakening of(int job, int branch) {
        if (job<0 || job>=8 || branch<1 || branch>2) return null;
        return PROFILES[job*2+branch-1];
    }

    boolean targetsEnemies() {
        return buff==Buff.SLOW || buff==Buff.WEAKNESS || buff==Buff.GLOW;
    }

    int applyResources(long[] ready, int current, int maximum) {
        if (reset==Reset.PRIMARY) ready[0]=0;
        if (reset==Reset.DODGE) ready[2]=0;
        return Math.min(maximum,current+mana);
    }
}

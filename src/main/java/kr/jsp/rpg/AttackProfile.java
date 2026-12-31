package kr.jsp.rpg;

import java.util.UUID;

/** Immutable offensive bonuses for a single attack, including piercing arrows. */
record AttackProfile(UUID owner,int attack,double multiplier,int criticalChance) {
    AttackProfile {
        criticalChance=Math.max(0,Math.min(75,criticalChance));
    }

    boolean critical(int roll){return roll<criticalChance;}

    double damage(double base,boolean critical){
        if(base<=0)return 0;
        return (base+attack)*multiplier*(critical?1.5:1);
    }

    boolean belongsTo(UUID shooter){return owner.equals(shooter);}
}

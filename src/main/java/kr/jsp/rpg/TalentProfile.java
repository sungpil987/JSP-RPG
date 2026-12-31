package kr.jsp.rpg;

/** Pure, server-authoritative specialization rules. Slots: primary, secondary, dodge, ultimate. */
final class TalentProfile {
    private static final int[] COST={15,30,12,60};
    private static final int[] COOLDOWN={3000,8000,4000,45000};
    // Order: warrior, mage, archer, assassin, paladin, necromancer, lancer, monk.
    private static final int[] OFFENSE={0,1,3,0,0,1,3,1};
    private static final int[] EFFICIENCY={1,0,1,2,1,3,2,0};
    private TalentProfile(){}
    static int focus(int job,int branch){
        if(job<0||job>=8||branch<1||branch>2)throw new IllegalArgumentException("Invalid specialization");
        return (branch==1?OFFENSE:EFFICIENCY)[job];
    }
    static int cost(int job,int branch,int slot){
        int base=COST[slot];
        return branch==2&&focus(job,2)==slot?(base*4+4)/5:base;
    }
    static int cooldown(int slot){return COOLDOWN[slot];}
    static double damage(int job,int branch,int slot,int rank){
        double base=1+Math.max(0,Math.min(5,rank))*.12;
        if(branch==1&&slot!=2)base+=.15+(focus(job,1)==slot?.15:0);
        return base;
    }
}

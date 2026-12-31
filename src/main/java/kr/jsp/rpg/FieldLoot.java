package kr.jsp.rpg;

/** Equipment drops use per-tier streaks, not a higher rarity guarantee. */
final class FieldLoot {
    private FieldLoot(){}
    static int guarantee(int tier){return switch(tier){case 1->6;case 2->4;case 3->1;default->0;};}
    static int chance(int tier){return switch(tier){case 3->100;case 2->55;case 1->30;default->7;};}
    static int streak(int tier,int misses){return Math.max(0,Math.min(Math.max(0,guarantee(tier)-1),misses));}
    static boolean drops(int tier,int misses,int roll){
        if(roll<0||roll>=100)throw new IllegalArgumentException("roll");
        return roll<chance(tier)||(guarantee(tier)>0&&streak(tier,misses)+1>=guarantee(tier));
    }
    static int rank(int tier,int roll){
        if(roll<0||roll>=1000)throw new IllegalArgumentException("rank roll");
        return switch(tier){
            case 3->roll<20?5:roll<150?4:roll<600?3:2;
            case 2->roll<20?4:roll<180?3:roll<600?2:1;
            case 1->roll<40?3:roll<230?2:roll<600?1:0;
            default->roll<20?2:roll<250?1:0;
        };
    }
}

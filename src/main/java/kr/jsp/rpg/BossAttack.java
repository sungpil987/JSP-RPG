package kr.jsp.rpg;

/** Immutable geometry and damage for a single telegraphed dungeon attack. */
record BossAttack(double inner,double outer,double damage,int warningTicks,boolean phaseTwo,boolean ring) {
    static BossAttack plan(String theme,boolean hard,boolean phaseTwo,boolean followup,int cycle){
        boolean ring=!followup&&Math.floorMod(cycle,2)==1&&("grove".equals(theme)||"ember".equals(theme));
        double outer=phaseTwo?(hard?4.6:4.0):(hard?3.8:3.2);
        double inner=ring?(phaseTwo?1.7:1.9):0;
        if(ring)outer+=1;
        return new BossAttack(inner,outer,phaseTwo?(hard?18:14):(hard?14:10),followup?20:ring?40:30,phaseTwo,ring);
    }
    boolean hits(double dx,double dy,double dz){
        double squared=dx*dx+dz*dz;
        return Math.abs(dy)<2.5&&squared<=outer*outer&&(!ring||squared>=inner*inner);
    }
    String name(){return ring?"충격파":"지면 강타";}
}

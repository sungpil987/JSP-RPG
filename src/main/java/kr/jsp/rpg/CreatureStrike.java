package kr.jsp.rpg;

/** Wind-up and recovery are in server ticks; custom attacks resolve only once. */
record CreatureStrike(int windup,int recovery,double reach,float pitch) {
    static CreatureStrike of(String kind){
        return switch(kind){
            case "crab"->new CreatureStrike(10,20,.60,1.3f);
            case "hornbeast"->new CreatureStrike(20,20,.85,.85f);
            case "treant"->new CreatureStrike(20,30,.95,.65f);
            default->new CreatureStrike(10,20,.65,1.1f);
        };
    }
}

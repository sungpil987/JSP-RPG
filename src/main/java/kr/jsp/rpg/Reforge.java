package kr.jsp.rpg;

/** A permanent range relative to the item's first unenhanced roll, never the last result. */
record Reforge(int stat, int base, int current) {
    static final int GOLD=60, SHARDS=3;

    Reforge {
        if(stat<0 || stat>2 || base<0 || base>10000 || (stat!=2 && base==0))
            throw new IllegalArgumentException("Invalid stat or base");
        if(current<minimum(stat,base) || current>base+radius(stat))
            throw new IllegalArgumentException("Out of range");
    }

    private static int radius(int stat){return stat==2?3:2;}
    private static int minimum(int stat,int base){return Math.max(stat==2?0:1,base-radius(stat));}
    int low(){return minimum(stat,base);}
    int high(){return base+radius(stat);}
    int choices(){return high()-low();}
    int result(int index){
        if(index<0 || index>=choices())throw new IllegalArgumentException("Bad roll");
        int value=low()+index;
        return value<current?value:value+1;
    }
    boolean accepts(int value){return value>=low() && value<=high() && value!=current;}
    int better(){return high()-current;}
}

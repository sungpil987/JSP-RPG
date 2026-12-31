package kr.jsp.rpg;

enum DungeonLoot {
    WEAPON("직업 무기",0,1),
    ARMOR("방어구",1,4),
    ACCESSORY("장신구",5,3);

    final String title;
    final int firstKind;
    final int kinds;

    DungeonLoot(String title,int firstKind,int kinds){
        this.title=title;
        this.firstKind=firstKind;
        this.kinds=kinds;
    }

    static DungeonLoot read(String name){
        try{return valueOf(name);}catch(IllegalArgumentException|NullPointerException invalid){return WEAPON;}
    }

    DungeonLoot next(){return values()[(ordinal()+1)%values().length];}

    int itemKind(int roll){return firstKind+Math.floorMod(roll,kinds);}

    static int rank(boolean hard,int roll){
        if(roll<0||roll>=1000)throw new IllegalArgumentException("roll must be between 0 and 999");
        if(roll<(hard?40:20))return 5;
        if(roll<(hard?260:150))return 4;
        if(hard||roll<600)return 3;
        return 2;
    }

    static String odds(boolean hard){return hard?"영웅 74% · 전설 22% · 신화 4%":"희귀 40% · 영웅 45% · 전설 13% · 신화 2%";}

    record Reward(int xp,int gold,int shards){
        static Reward of(boolean hard,boolean first){
            return new Reward(hard?750:500,(hard?400:100)+(first?150:0),(hard?10:5)+(first?3:0));
        }
    }
}

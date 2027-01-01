package kr.jsp.rpg;

/** Stable claim keys, separate from the existing per-species kill rewards. */
record JournalMedal(int group, int tier) {
    private static final String[] KEYS={"wild","frontier","guardians","crypt","grove","ember","all"};
    private static final String[] GROUP_NAMES={"숲과 폐허","개척지","유적 수호자","지하성","숲 성소","잿불 요새","전체 도감"};
    private static final String[] MEDALS={"동","은","금"};
    private static final int[] GOALS={1,5,15};
    private static final int[] GOLD={100,300,700};
    private static final int[] SHARDS={3,8,18};

    JournalMedal {
        if(group<0||group>=7||tier<0||tier>=3)throw new IllegalArgumentException();
    }
    static JournalMedal at(int slot){
        int column=slot%9;
        return slot>=10&&slot<=34&&column>=1&&column<=7?new JournalMedal(column-1,slot/9-1):null;
    }
    static JournalMedal fromKey(String key){
        if(key==null||key.isEmpty())return null;
        for(int g=0;g<KEYS.length;g++)for(int t=0;t<GOALS.length;t++)
            if((KEYS[g]+"."+GOALS[t]).equals(key))return new JournalMedal(g,t);
        return null;
    }
    String key(){return KEYS[group]+"."+goal();}
    String title(){return GROUP_NAMES[group]+" · "+MEDALS[tier]+"메달";}
    int goal(){return GOALS[tier];}
    int gold(){return GOLD[tier]*(group==6?4:1);}
    int shards(){return SHARDS[tier]*(group==6?4:1);}
    int start(){return group==6?0:Bestiary.GROUPS[group];}
    int end(){return Bestiary.GROUPS[Math.min(6,group+1)];}
    int progress(int[] kills){
        int n=0;
        for(int i=start();i<end();i++)if(kills[i]>=goal())n++;
        return n;
    }
    boolean eligible(int[] kills){return progress(kills)==end()-start();}
}

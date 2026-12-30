package kr.jsp.rpg.client;

record ForgeQuote(int id,String token,int[] stock,int level,int first,int second,int gold,int defense,int crit,String error,String message,int attack,int model,String title,String job,int attackDelta,int defenseDelta,int critDelta,long balance){
    long missingGold(){return Math.max(0,gold-balance);}
    int missing(int row){
        int group=id>=12?id-12:id/4;
        return Math.max(0,(row==0?first:second)-stock[group*2+row]);
    }
    static ForgeQuote parse(String payload){
        String[] f=payload.split("\\|",-1);
        boolean compare=f[0].equals("FORGE2");
        if(f.length<17||(!compare&&!f[0].equals("FORGE1"))||f[2].length()!=36)return null;
        try{
            java.util.UUID.fromString(f[2]);
            int id=Integer.parseInt(f[1]);
            if(id<0||id>=15||f.length!=(id>=12?21:17)+(compare?4:0))return null;
            int[] n=new int[12];
            for(int i=0;i<n.length;i++){
                n[i]=Integer.parseInt(f[i+3]);
                if(n[i]<0||(i>=6&&n[i]==0&&(id<12||i!=10)))return null;
            }
            int attack=0,model=0;
            String title="",job="";
            if(id>=12){
                attack=Integer.parseInt(f[17]);model=Integer.parseInt(f[18]);title=f[19];job=f[20];
                int index=java.util.List.of("WARRIOR","MAGE","ARCHER","ASSASSIN","PALADIN","NECROMANCER","LANCER","MONK").indexOf(job);
                if(index<0||model!=1000+index*10+id-10||attack<=0||n[10]!=0||title.isBlank()||title.length()>32)return null;
            }
            int a=0,d=0,c=0;
            long balance=-1;
            if(compare){
                int start=f.length-4;
                a=Integer.parseInt(f[start]);d=Integer.parseInt(f[start+1]);c=Integer.parseInt(f[start+2]);
                balance=Long.parseLong(f[start+3]);
                if(a<0||d<0||c<0||balance<0)return null;
            }
            return new ForgeQuote(id,f[2],java.util.Arrays.copyOf(n,6),n[6],n[7],n[8],n[9],n[10],n[11],f[15],f[16],attack,model,title,job,attack-a,n[10]-d,n[11]-c,balance);
        }catch(IllegalArgumentException invalid){return null;}
    }
}

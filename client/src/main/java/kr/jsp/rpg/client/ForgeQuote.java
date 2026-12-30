package kr.jsp.rpg.client;

record ForgeQuote(int id,String token,int[] stock,int level,int first,int second,int gold,int defense,int crit,String error,String message,int attack,int model,String title,String job){
    static ForgeQuote parse(String payload){
        String[] f=payload.split("\\|",-1);
        if((f.length!=17&&f.length!=21)||!f[0].equals("FORGE1")||f[2].length()!=36)return null;
        try{
            java.util.UUID.fromString(f[2]);
            int id=Integer.parseInt(f[1]);
            if(id<0||id>=15||f.length!=(id>=12?21:17))return null;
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
            return new ForgeQuote(id,f[2],java.util.Arrays.copyOf(n,6),n[6],n[7],n[8],n[9],n[10],n[11],f[15],f[16],attack,model,title,job);
        }catch(IllegalArgumentException invalid){return null;}
    }
}

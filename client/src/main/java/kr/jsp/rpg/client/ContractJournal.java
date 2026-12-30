package kr.jsp.rpg.client;

record ContractJournal(String title,String state,int done,int goal,int gold,int xp){
    static ContractJournal[] parse(String packet){
        String[] entries=packet.split("\\|",-1);
        if(entries.length!=4||!entries[0].equals("CON1"))return null;
        var journal=new ContractJournal[3];
        try{
            for(int i=0;i<journal.length;i++){
                String[] f=entries[i+1].split("~",-1);
                if(f.length!=6||f[0].isBlank()||f[0].length()>32
                        ||!java.util.Set.of("AVAILABLE","ACTIVE","READY","CLAIMED").contains(f[1]))return null;
                int done=Integer.parseInt(f[2]),goal=Integer.parseInt(f[3]);
                int gold=Integer.parseInt(f[4]),xp=Integer.parseInt(f[5]);
                if(done<0||goal<=0||done>goal||gold<=0||xp<=0)return null;
                journal[i]=new ContractJournal(f[0],f[1],done,goal,gold,xp);
            }
        }catch(NumberFormatException invalid){return null;}
        return journal;
    }
}

package kr.jsp.rpg.client;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

final class RpgData {
    volatile int level=1,hp=20,maxHp=20,mana=0,maxMana=100,xp=0,discoveries=0;
    volatile long gold=0;
    volatile String job="접속 대기",region="wild";
    volatile String[] gear={"미장착","미장착","미장착","미장착","미장착"};
    volatile String[] accessories={"미장착","미장착","미장착"};
    volatile String questTitle="",questGoal="";
    volatile int attack=0,defense=0,critical=5,shards=0,setPieces=0,skillPoints=0;
    volatile String primary="",secondary="",ultimate="";
    volatile int[] skillRanks={0,0,0,0};
    volatile String[] inventoryGear=new String[36];
    volatile GearInfo[] inventoryInfo=new GearInfo[36];
    volatile boolean[] regionAvailable={false,false,false,false,false,false,false};
    volatile boolean[] regionDiscovered={false,false,false,false,false,false,false};
    volatile int[] regionLevels={1,1,5,12,15,18,22};
    volatile boolean travelCooling=false,connected=false;

    record GearInfo(String slot,int rarity,int upgrade,int requiredLevel,int attack,int defense,int critical,String job,boolean locked){}
    RpgData(){for(int i=0;i<inventoryGear.length;i++){inventoryGear[i]="";inventoryInfo[i]=new GearInfo("",0,0,0,0,0,0,"",false);}}

    void accept(String message){
        String[] p=message.split("\\|",-1);
        boolean v1=p.length==18&&p[0].equals("SYNC");
        boolean v2=p[0].equals("SYNC2")&&(p.length==31||p.length==67);
        boolean v3=p.length==80&&p[0].equals("SYNC3");
        boolean v4=p.length==116&&p[0].equals("SYNC4");
        boolean v5=p.length==116&&p[0].equals("SYNC5");
        boolean v6=p.length==125&&p[0].equals("SYNC6");
        boolean v7=p.length==128&&p[0].equals("SYNC7");
        if(!v1&&!v2&&!v3&&!v4&&!v5&&!v6&&!v7)return;
        try{
            level=Integer.parseInt(p[1]);hp=Integer.parseInt(p[2]);maxHp=Integer.parseInt(p[3]);
            mana=Integer.parseInt(p[4]);maxMana=Integer.parseInt(p[5]);xp=Integer.parseInt(p[6]);
            job=p[7];gold=Long.parseLong(p[8]);region=p[9];discoveries=Integer.parseInt(p[10]);
            gear=new String[]{p[11],p[12],p[13],p[14],p[15]};questTitle=p[16];questGoal=p[17];
            if(v2||v3||v4||v5||v6||v7){
                attack=Integer.parseInt(p[18]);defense=Integer.parseInt(p[19]);critical=Integer.parseInt(p[20]);
                shards=Integer.parseInt(p[21]);setPieces=Integer.parseInt(p[22]);
                primary=p[23];secondary=p[24];ultimate=p[25];skillPoints=Integer.parseInt(p[26]);
                skillRanks=new int[]{Integer.parseInt(p[27]),Integer.parseInt(p[28]),Integer.parseInt(p[29]),Integer.parseInt(p[30])};
                if(p.length>=67){
                    String[] items=new String[36];
                    for(int i=0;i<items.length;i++)items[i]=new String(Base64.getUrlDecoder().decode(p[31+i]),StandardCharsets.UTF_8);
                    inventoryGear=items;
                }
            }
            if(v3||v4||v5||v6||v7){
                int count=v6||v7?7:4;
                boolean[] open=regionAvailable.clone(),found=regionDiscovered.clone();int[] levels=regionLevels.clone();
                for(int i=0;i<count;i++)open[i]="1".equals(p[67+i]);
                for(int i=0;i<count;i++)found[i]="1".equals(p[67+count+i]);
                for(int i=0;i<count;i++)levels[i]=Integer.parseInt(p[67+count*2+i]);
                regionAvailable=open;regionDiscovered=found;regionLevels=levels;travelCooling="1".equals(p[67+count*3]);
            }
            if(v4||v5||v6||v7){
                GearInfo[] info=new GearInfo[36];int start=v6||v7?89:80;
                for(int i=0;i<info.length;i++){
                    String encoded=p[start+i];
                    if(encoded.isEmpty()){info[i]=new GearInfo("",0,0,0,0,0,0,"",false);continue;}
                    String[] fields=new String(Base64.getUrlDecoder().decode(encoded),StandardCharsets.UTF_8).split("~",-1);
                    boolean hasLock=v5||v6||v7;
                    if(fields.length!=(hasLock?9:8))throw new IllegalArgumentException("bad gear detail");
                    info[i]=new GearInfo(fields[0],Integer.parseInt(fields[1]),Integer.parseInt(fields[2]),Integer.parseInt(fields[3]),Integer.parseInt(fields[4]),Integer.parseInt(fields[5]),Integer.parseInt(fields[6]),fields[7],hasLock&&"1".equals(fields[8]));
                }
                inventoryInfo=info;
            }
            if(v7)accessories=new String[]{p[125],p[126],p[127]};
            connected=true;
        }catch(RuntimeException ignored){connected=false;}
    }
}

package kr.jsp.rpg.client;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

final class RpgData {
    volatile int level=1,hp=20,maxHp=20,mana=0,maxMana=100,xp=0,discoveries=0;
    volatile long gold=0;
    volatile String job="접속 대기",region="wild";
    volatile String[] gear={"미장착","미장착","미장착","미장착","미장착"};
    volatile String questTitle="",questGoal="";
    volatile int attack=0,defense=0,critical=5,shards=0,setPieces=0,skillPoints=0;
    volatile String primary="",secondary="",ultimate="";
    volatile int[] skillRanks={0,0,0,0};
    volatile String[] inventoryGear=new String[36];
    volatile boolean connected=false;

    RpgData(){for(int i=0;i<inventoryGear.length;i++)inventoryGear[i]="";}

    void accept(String message){
        String[] p=message.split("\\|",-1);
        boolean v1=p.length==18&&p[0].equals("SYNC");
        boolean v2=p[0].equals("SYNC2")&&(p.length==31||p.length==67);
        if(!v1&&!v2)return;
        try{
            level=Integer.parseInt(p[1]);hp=Integer.parseInt(p[2]);maxHp=Integer.parseInt(p[3]);
            mana=Integer.parseInt(p[4]);maxMana=Integer.parseInt(p[5]);xp=Integer.parseInt(p[6]);
            job=p[7];gold=Long.parseLong(p[8]);region=p[9];discoveries=Integer.parseInt(p[10]);
            gear=new String[]{p[11],p[12],p[13],p[14],p[15]};questTitle=p[16];questGoal=p[17];
            if(v2){
                attack=Integer.parseInt(p[18]);defense=Integer.parseInt(p[19]);critical=Integer.parseInt(p[20]);
                shards=Integer.parseInt(p[21]);setPieces=Integer.parseInt(p[22]);
                primary=p[23];secondary=p[24];ultimate=p[25];skillPoints=Integer.parseInt(p[26]);
                skillRanks=new int[]{Integer.parseInt(p[27]),Integer.parseInt(p[28]),Integer.parseInt(p[29]),Integer.parseInt(p[30])};
                if(p.length==67){
                    String[] items=new String[36];
                    for(int i=0;i<items.length;i++)items[i]=new String(Base64.getUrlDecoder().decode(p[31+i]),StandardCharsets.UTF_8);
                    inventoryGear=items;
                }
            }else{
                inventoryGear=new String[36];for(int i=0;i<inventoryGear.length;i++)inventoryGear[i]="";
            }
            connected=true;
        }catch(RuntimeException ignored){connected=false;}
    }
}

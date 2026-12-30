package kr.jsp.rpg.client;

final class RpgData {
    volatile int level=1,hp=20,maxHp=20,mana=0,maxMana=100,xp=0,discoveries=0;
    volatile long gold=0;
    volatile String job="접속 대기",region="wild";
    volatile String[] gear={"미장착","미장착","미장착","미장착","미장착"};
    volatile String questTitle="",questGoal="";
    volatile boolean connected=false;

    void accept(String message){
        String[] parts=message.split("\\|",-1);
        if(parts.length!=18||!parts[0].equals("SYNC"))return;
        try{
            level=Integer.parseInt(parts[1]);hp=Integer.parseInt(parts[2]);maxHp=Integer.parseInt(parts[3]);
            mana=Integer.parseInt(parts[4]);maxMana=Integer.parseInt(parts[5]);xp=Integer.parseInt(parts[6]);
            job=parts[7];gold=Long.parseLong(parts[8]);region=parts[9];discoveries=Integer.parseInt(parts[10]);
            gear=new String[]{parts[11],parts[12],parts[13],parts[14],parts[15]};
            questTitle=parts[16];questGoal=parts[17];
            connected=true;
        }catch(NumberFormatException ignored){connected=false;}
    }
}

package kr.jsp.rpg.client;

final class EffectTiming {
    private EffectTiming(){}
    static int priority(boolean harmful,int ticks){
        if(harmful)return 0;
        return urgent(ticks)?1:2;
    }
    static boolean urgent(int ticks){return ticks>0&&ticks<=100;}
    static String label(int ticks){
        if(ticks<0)return "∞";
        long seconds=(ticks+19L)/20;
        if(seconds<60)return seconds+"s";
        if(seconds>=3600)return seconds/3600+"h"+(seconds/60%60)+"m";
        return seconds/60+":"+(seconds%60<10?"0":"")+seconds%60;
    }
}

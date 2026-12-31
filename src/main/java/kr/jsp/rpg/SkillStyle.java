package kr.jsp.rpg;

/** Shared cast geometry and menu descriptions. Job order matches RpgPlugin.Job. */
record SkillStyle(double primaryRange,boolean primaryRay,double primaryBonus,
                  double secondaryRadius,double secondaryOffset,double secondaryMultiplier,
                  String secondaryEffect) {
    private static final SkillStyle[] PROFILES={
        new SkillStyle(5,false,0,5.0,0,1.10,"넓은 범위 피해"),
        new SkillStyle(13,true,0,4.5,0,1.00,"적 둔화 3초"),
        new SkillStyle(18,true,0,3.8,5,1.12,"전방 지정 범위 피해"),
        new SkillStyle(6,true,2,3.6,0,1.15,"적 약화 3초"),
        new SkillStyle(5,false,0,4.5,0,.85,"체력 5 회복 · 저항 5초"),
        new SkillStyle(12,true,0,4.8,0,.95,"체력 4 회복"),
        new SkillStyle(9,true,2,4.0,2.5,1.08,"전방 폭풍 · 적 둔화 3초"),
        new SkillStyle(4,false,0,3.8,0,1.05,"이동 속도 증가 5초")
    };
    static SkillStyle of(int job){return PROFILES[job];}
    String primaryDescription(){
        return (primaryRay?"직선 관통":"전방 부채꼴")+" · "+format(primaryRange)+"블록";
    }
    String secondaryDescription(){
        return (secondaryOffset>0?"전방 최대 "+format(secondaryOffset)+"블록 · ":"자신 중심 · ")
            +"반경 "+format(secondaryRadius)+"블록";
    }
    private static String format(double n){return n==(int)n?Integer.toString((int)n):Double.toString(n);}
}

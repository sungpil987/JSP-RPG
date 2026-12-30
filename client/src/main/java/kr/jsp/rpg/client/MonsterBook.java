package kr.jsp.rpg.client;

final class MonsterBook {
    record Entry(String id,String name,String region,String habitat,String hint){}
    static final String[] GROUP={"숲과 폐허","개척지","유적 수호자","지하성","숲 성소","잿불 요새"};
    static final int[] START={0,5,9,12,16,20,24};
    static final Entry[] ENTRIES={
        new Entry("sprout","타락한 묘목","woods","안개 숲","근접 공격을 피해 거리를 벌리세요."),
        new Entry("crab","바위 갑각충","woods","안개 숲","이동 속도가 빨라 퇴로를 먼저 확보하세요."),
        new Entry("hornbeast","뿔 야수","ruins","황혼 폐허","정면에서 공격한 뒤 옆으로 회피하세요."),
        new Entry("treant","고목 파수꾼","abyss","잿빛 전장","다른 몬스터와 떨어뜨려 상대하세요."),
        new Entry("forest_lord","고대 숲의 군주","abyss","잿빛 전장","지면 강타와 뿌리 폭발의 붉은 원을 피하세요."),
        new Entry("frost","서리 망령","frost","서리 봉우리","엄폐물로 화살을 막으며 접근하세요."),
        new Entry("dunes","모래 약탈자","dunes","붉은 모래바다","뒤로 물러나며 근접 공격을 유도하세요."),
        new Entry("volcano","잿불 정령","volcano","화염 분화구","화염구가 날아오면 옆으로 이동하세요."),
        new Entry("volcano_lord","화산 군주","volcano","화염 분화구","일반 정령보다 체력이 높아요. 마나를 아끼세요."),
        new Entry("guardian_frost","빙각 파수꾼","frost","서리 봉우리 유적","붉은 원이 생기면 반경 3m 밖으로 이동하세요."),
        new Entry("guardian_dunes","황금 갑각왕","dunes","붉은 모래바다 유적","고리 안쪽 2m 미만 또는 5m 밖이 안전해요."),
        new Entry("guardian_volcano","잿불 고목","volcano","화염 분화구 유적","예고된 폭발 중심에서 4m 넘게 떨어지세요."),
        new Entry("crypt_0","망각의 병사","","침묵의 지하성 · 1구역","입구에서 적을 나눠 상대하세요."),
        new Entry("crypt_1","석실 파수병","","침묵의 지하성 · 2구역","포위되지 않도록 먼저 퇴로를 확인하세요."),
        new Entry("crypt_2","활 파수꾼","","침묵의 지하성 · 3구역","원거리 공격을 피하며 간격을 좁히세요."),
        new Entry("crypt_3","봉인 수호자","","침묵의 지하성 · 보스","보스의 공격 예고를 보고 회피하세요."),
        new Entry("grove_0","숲의 포자병","","망각의 숲 성소 · 1구역","입구에서 적을 나눠 상대하세요."),
        new Entry("grove_1","이끼 사냥꾼","","망각의 숲 성소 · 2구역","포위되지 않도록 먼저 퇴로를 확인하세요."),
        new Entry("grove_2","서리 궁수","","망각의 숲 성소 · 3구역","원거리 공격을 피하며 간격을 좁히세요."),
        new Entry("grove_3","숲의 고대 수호자","","망각의 숲 성소 · 보스","보스의 공격 예고를 보고 회피하세요."),
        new Entry("ember_0","잿불 보병","","잿불 요새 · 1구역","입구에서 적을 나눠 상대하세요."),
        new Entry("ember_1","용암 파수병","","잿불 요새 · 2구역","포위되지 않도록 먼저 퇴로를 확인하세요."),
        new Entry("ember_2","화염 투척병","","잿불 요새 · 3구역","원거리 공격을 피하며 간격을 좁히세요."),
        new Entry("ember_3","잿불 군주","","잿불 요새 · 보스","보스의 공격 예고를 보고 회피하세요.")
    };
    static int[] parse(String packet){
        String[] f=packet.split("\\|",-1);
        if(!f[0].equals("BOOK1")||f.length!=ENTRIES.length+1)return null;
        int[] counts=new int[ENTRIES.length];
        try{
            for(int i=0;i<counts.length;i++){
                counts[i]=Integer.parseInt(f[i+1]);
                if(counts[i]<0)return null;
            }
        }catch(NumberFormatException invalid){return null;}
        return counts;
    }
    static int known(int[] counts,int start,int end){
        int found=0;
        for(int i=start;i<end;i++)if(counts[i]>0)found++;
        return found;
    }
    static int goal(int kills){return kills<1?1:kills<5?5:15;}
}

package kr.jsp.rpg;

import java.util.List;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

/** IDs are stable save keys. BOOK1 uses the same order as the Fabric journal. */
final class Bestiary {
    static final List<String> IDS=List.of(
        "sprout",
        "crab",
        "hornbeast",
        "treant",
        "forest_lord",
        "frost",
        "dunes",
        "volcano",
        "volcano_lord",
        "guardian_frost",
        "guardian_dunes",
        "guardian_volcano",
        "crypt_0",
        "crypt_1",
        "crypt_2",
        "crypt_3",
        "grove_0",
        "grove_1",
        "grove_2",
        "grove_3",
        "ember_0",
        "ember_1",
        "ember_2",
        "ember_3");
    static final int[] GROUPS={0,5,9,12,16,20,24};

    static void mark(RpgPlugin plugin,Monster mob,String id,Player owner){
        if(!IDS.contains(id))throw new IllegalArgumentException(id);
        var data=mob.getPersistentDataContainer();
        data.set(new NamespacedKey(plugin,"journal_species"),PersistentDataType.STRING,id);
        if(owner!=null)data.set(new NamespacedKey(plugin,"journal_owner"),PersistentDataType.STRING,owner.getUniqueId().toString());
    }

    static boolean belongs(RpgPlugin plugin,Monster mob,Player player){
        String owner=mob.getPersistentDataContainer().get(new NamespacedKey(plugin,"journal_owner"),PersistentDataType.STRING);
        return owner==null||owner.equals(player.getUniqueId().toString());
    }

    static void death(RpgPlugin p,Player player,Monster mob){
        String id=mob.getPersistentDataContainer().get(new NamespacedKey(p,"journal_species"),PersistentDataType.STRING);
        if(id!=null)recordKill(p,player,id);
    }

    private static String root(RpgPlugin p,Player player){
        return p.playerPath(player)+".bestiary.v1.";
    }

    static int bonus(int kills){
        return switch(kills){case 1->20;case 5->50;case 15->120;default->0;};
    }

    static boolean completes(int index,int[] counts){
        if(index<0||index>=IDS.size()||counts[index]!=1)return false;
        int group=0;
        while(index>=GROUPS[group+1])group++;
        for(int i=GROUPS[group];i<GROUPS[group+1];i++)if(counts[i]<1)return false;
        return true;
    }

    static int[] counts(RpgPlugin p,Player player){
        int[] result=new int[IDS.size()];
        String root=root(p,player);
        for(int i=0;i<result.length;i++)result[i]=Math.max(0,p.getConfig().getInt(root+IDS.get(i)));
        return result;
    }

    static void recordKill(RpgPlugin p,Player player,String id){
        int index=IDS.indexOf(id);
        if(index<0||!RuinGuardians.playing(player))return;
        String key=root(p,player)+id;
        int old=Math.max(0,p.getConfig().getInt(key));
        if(old==Integer.MAX_VALUE)return;
        int n=old+1;
        p.getConfig().set(key,n);
        p.changed();
        HuntForge.drop(p,player,id);
        int gold=bonus(n);
        if(gold==0)return;
        boolean collection=n==1&&completes(index,counts(p,player));
        if(collection)gold+=150;
        p.equipment().awardGold(player,gold);
        p.saveConfig();
        if(collection||n==5||n==15){
            for(int group=0;group<6;group++){
                var medal=new JournalMedal(group,n==1?0:n==5?1:2);
                if(index>=medal.start()&&index<medal.end()&&medal.eligible(counts(p,player)))
                    player.sendMessage("§b[도감] "+medal.title()+" 달성 · Shift+Q → 몬스터 도감에서 수령");
            }
        }
        player.sendMessage("§6[몬스터 도감] §f"+(n==1?"첫 기록":n+"회 처치")+(collection?" · 분류 완성":"")+" §e+"+gold+" G §7· Shift+Q → 몬스터 도감");
    }

    static final List<String> LABELS=List.of(
        "타락한 묘목 · 안개 숲",
        "바위 갑각충 · 안개 숲",
        "뿔 야수 · 황혼 폐허",
        "고목 파수꾼 · 잿빛 전장",
        "고대 숲의 군주 · 잿빛 전장",
        "서리 망령 · 서리 봉우리",
        "모래 약탈자 · 붉은 모래바다",
        "잿불 정령 · 화염 분화구",
        "화산 군주 · 화염 분화구",
        "빙각 파수꾼 · 서리 봉우리 유적",
        "황금 갑각왕 · 붉은 모래바다 유적",
        "잿불 고목 · 화염 분화구 유적",
        "망각의 병사 · 침묵의 지하성 · 1구역",
        "석실 파수병 · 침묵의 지하성 · 2구역",
        "활 파수꾼 · 침묵의 지하성 · 3구역",
        "봉인 수호자 · 침묵의 지하성 · 보스",
        "숲의 포자병 · 망각의 숲 성소 · 1구역",
        "이끼 사냥꾼 · 망각의 숲 성소 · 2구역",
        "서리 궁수 · 망각의 숲 성소 · 3구역",
        "숲의 고대 수호자 · 망각의 숲 성소 · 보스",
        "잿불 보병 · 잿불 요새 · 1구역",
        "용암 파수병 · 잿불 요새 · 2구역",
        "화염 투척병 · 잿불 요새 · 3구역",
        "잿불 군주 · 잿불 요새 · 보스");

    private static String medalKey(RpgPlugin p,Player player,JournalMedal medal){
        return root(p,player)+"medals."+medal.key();
    }

    static boolean claimed(RpgPlugin p,Player player,JournalMedal medal){
        return p.getConfig().getBoolean(medalKey(p,player,medal));
    }

    static void claim(RpgPlugin p,Player player,JournalMedal medal){
        if(!RuinGuardians.playing(player)||claimed(p,player,medal))return;
        if(!medal.eligible(counts(p,player)))return;
        if(p.equipment().balance(player)>1_000_000_000L-medal.gold()){
            player.sendMessage("§c골드 보유 한도에 도달했습니다. 골드를 사용한 후 다시 수령하세요.");
            return;
        }
        var hunt=JournalHunt.read(p,player,counts(p,player));
        if(hunt!=null&&hunt.medal().equals(medal))JournalHunt.save(p,player,null);
        p.getConfig().set(medalKey(p,player,medal),true);
        p.equipment().awardGold(player,medal.gold());
        var rewards=new java.util.ArrayList<org.bukkit.inventory.ItemStack>();
        for(int left=medal.shards();left>0;left-=64)rewards.add(p.equipment().shards(Math.min(left,64)));
        p.dungeon().inbox().deliver(player,rewards.toArray(org.bukkit.inventory.ItemStack[]::new));
        player.saveData();
        p.saveNow();
        player.sendMessage("§6[도감 보상] "+medal.title()+" §f· "+medal.gold()+" G · 강화 결정 "+medal.shards()+"개");
        player.playSound(player.getLocation(),org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE,.6f,1.15f);
    }

    static String packet(RpgPlugin p,Player player){
        StringBuilder out=new StringBuilder("BOOK1");
        for(int n:counts(p,player))out.append('|').append(n);
        return out.toString();
    }
}

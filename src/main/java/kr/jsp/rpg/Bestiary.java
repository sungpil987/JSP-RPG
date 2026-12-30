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

    private static int[] counts(RpgPlugin p,Player player){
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
        player.sendMessage("§6[몬스터 도감] §f"+(n==1?"첫 기록":n+"회 처치")+(collection?" · 분류 완성":"")+" §e+"+gold+" G §7· J → 도감");
    }

    static String packet(RpgPlugin p,Player player){
        StringBuilder out=new StringBuilder("BOOK1");
        for(int n:counts(p,player))out.append('|').append(n);
        return out.toString();
    }
}

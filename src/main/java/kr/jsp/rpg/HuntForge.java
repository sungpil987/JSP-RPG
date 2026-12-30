package kr.jsp.rpg;

import java.util.*;
import org.bukkit.entity.Player;

/** Six materials earned from marked creatures. Quantities live with the player's RPG data. */
final class HuntForge {
    static final List<String> ZONES=List.of("woods","ruins","abyss","frost","dunes","volcano");
    static final List<String> MATERIALS=List.of("수액 결정","폐허 파편","잿빛 강철","빙정석","태양 사금","용암핵");
    static final List<String> PARTS=List.of("투구","갑옷","각반","장화","무기");
    record Recipe(int id,int group,int part,int level,int rank,int first,int second,int gold,int defense,int crit){
        boolean weapon(){return part==4;}
        int attack(){return weapon()?8+3*group:0;}
        String title(RpgPlugin.Job job){
            String prefix=switch(group){case 0->"새벽숲";case 1->"서리별";default->"태양핵";};
            return prefix+"의 "+switch(job){
                case WARRIOR->"대검";case MAGE->"지팡이";case ARCHER->"장궁";case ASSASSIN->"단검";
                case PALADIN->"성검";case NECROMANCER->"혼령봉";case LANCER->"장창";case MONK->"권갑";
            };
        }
    }
    static Recipe recipe(int id){
        if(id<0||id>=15)return null;
        if(id>=12){
            int g=id-12;
            return new Recipe(id,g,4,new int[]{5,15,22}[g],g+2,8+2*g,6+2*g,180+120*g,0,5+2*g);
        }
        int g=id/4,part=id%4;
        int weight=switch(part){case 1->3;case 2->2;default->1;};
        return new Recipe(id,g,part,new int[]{5,15,22}[g],g+2,3+weight+g,2+weight+g,
                (g+1)*60+weight*20,3+g+weight,2+g+(part==0?1:0));
    }
    static int material(String species){
        return switch(species){
            case "sprout","crab"->0;
            case "hornbeast"->1;
            case "treant","forest_lord"->2;
            case "frost","guardian_frost"->3;
            case "dunes","guardian_dunes"->4;
            case "volcano","volcano_lord","guardian_volcano"->5;
            default->-1;
        };
    }
    static int yieldFor(String id){
        if(material(id)<0)return 0;
        return id.startsWith("guardian_")||id.endsWith("_lord")?3:1;
    }
    private static String path(RpgPlugin p,Player player,int index){
        return p.playerPath(player)+".huntForge.materials."+ZONES.get(index);
    }
    private static int count(RpgPlugin p,Player player,int index){
        return Math.max(0,p.getConfig().getInt(path(p,player,index)));
    }
    static void drop(RpgPlugin p,Player player,String species){
        int index=material(species);
        if(index<0)return;
        int old=count(p,player,index);
        int gained=Math.min(Integer.MAX_VALUE-old,yieldFor(species));
        if(gained<=0)return;
        p.getConfig().set(path(p,player,index),old+gained);
        p.changed();
        if(old==0||gained>1||(old+gained)%5==0)
            player.sendMessage("§b[재료] "+MATERIALS.get(index)+" +"+gained+" §7· 보유 "+(old+gained)+" · J → 제작");
    }

    private record Quote(Recipe recipe,String token,long expires,RpgPlugin.Job job,org.bukkit.inventory.ItemStack weapon,Equipment.ForgeStats baseline){}
    private final Map<UUID,Quote> quotes=new HashMap<>();
    void forget(Player player){quotes.remove(player.getUniqueId());}

    String preview(RpgPlugin p,Player player,int id,String message,boolean compare){
        Recipe r=recipe(id);
        if(r==null)return null;
        String token=UUID.randomUUID().toString();
        var job=RpgPlugin.Job.valueOf(p.playerJob(player));
        var weapon=r.weapon()?p.equipment().forgeWeapon(r,job):null;
        var baseline=compare?p.equipment().forgeBaseline(player,r):null;
        quotes.put(player.getUniqueId(),new Quote(r,token,System.nanoTime()+60_000_000_000L,job,weapon,baseline));
        int first=r.group*2;
        StringBuilder out=new StringBuilder(compare?"FORGE2|":"FORGE1|").append(id).append('|').append(token);
        for(int i=0;i<6;i++)out.append('|').append(count(p,player,i));
        String error=check(r,p.playerLevel(player),p.equipment().balance(player),count(p,player,first),
                count(p,player,first+1),player.getInventory().firstEmpty(),RuinGuardians.playing(player));
        return out+"|"+r.level+"|"+r.first+"|"+r.second+"|"+r.gold+"|"+r.defense+"|"+r.crit+"|"+error+"|"+message
                +(weapon==null?"":"|"+r.attack()+"|"+weapon.getItemMeta().getCustomModelData()+"|"+r.title(job)+"|"+job.name())
                +(compare?"|"+baseline.fields()+"|"+p.equipment().balance(player):"");
    }

    static String check(Recipe r,int level,long gold,int first,int second,int slot,boolean playing){
        if(!playing)return "생존 또는 모험 모드에서 제작 가능";
        if(level<r.level)return "레벨 부족";
        if(first<r.first||second<r.second)return "재료 부족";
        if(gold<r.gold)return "골드 부족";
        if(slot<0||slot>=36)return "가방에 빈칸이 필요합니다";
        return "";
    }
    String craft(RpgPlugin p,Player player,String token){
        Quote quote=quotes.get(player.getUniqueId());
        if(quote==null||!quote.token.equals(token))return null;
        forget(player);
        Recipe r=quote.recipe;
        boolean compare=quote.baseline!=null;
        if(System.nanoTime()-quote.expires>=0)return preview(p,player,r.id,"견적 갱신 · 다시 선택하세요",compare);
        if(r.weapon()&&!quote.job.name().equals(p.playerJob(player)))
            return preview(p,player,r.id,"직업 변경 · 새 무기를 확인하세요",compare);
        if(compare&&!quote.baseline.equals(p.equipment().forgeBaseline(player,r)))
            return preview(p,player,r.id,"장착 수치 변경 · 다시 확인하세요",true);
        int first=r.group*2,second=first+1;
        int a=count(p,player,first),b=count(p,player,second),slot=player.getInventory().firstEmpty();
        String error=check(r,p.playerLevel(player),p.equipment().balance(player),a,b,slot,RuinGuardians.playing(player));
        if(!error.isEmpty())return preview(p,player,r.id,error,compare);
        var item=r.weapon()?quote.weapon:p.equipment().forgeArmor(r);
        if(!p.equipment().pay(player,r.gold))return preview(p,player,r.id,"골드 부족",compare);
        p.getConfig().set(path(p,player,first),a-r.first);
        p.getConfig().set(path(p,player,second),b-r.second);
        player.getInventory().setItem(slot,item);
        p.saveConfig();
        player.playSound(player.getLocation(),org.bukkit.Sound.BLOCK_ANVIL_USE,.55f,1.25f);
        return preview(p,player,r.id,(r.weapon()?r.title(quote.job):PARTS.get(r.part))+" 제작 완료 · 가방에 지급",compare);
    }
}

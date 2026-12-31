package kr.jsp.rpg;

import java.util.*;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;

final class Progression {
    private final RpgPlugin p;
    private static final String[] IDS={"WARRIOR","MAGE","ARCHER","ASSASSIN","PALADIN","NECROMANCER","LANCER","MONK"};
    private static final String[][] BRANCH={{"검성","수호기사"},{"대마법사","원소술사"},{"명사수","마궁사"},{"그림자검객","독살자"},{"심판관","빛의 수호자"},{"영혼술사","사령 군주"},{"용기사","전장의 창"},{"권성","기공사"}};
    private static final String[] ULT={"천공 파쇄","홍련 폭풍","별빛 관통","암월 난무","신성 강림","영혼 폭주","천룡 돌파","천지 기공"};
    Progression(RpgPlugin p){this.p=p;}
    private int job(Player a){return Math.max(0,Arrays.asList(IDS).indexOf(p.playerJob(a)));}
    private String path(Player a){return p.playerPath(a)+".talents."+p.playerJob(a).toLowerCase(Locale.ROOT);}
    int rank(Player a,int i){return Math.max(0,Math.min(5,p.getConfig().getInt(path(a)+".rank"+i,0)));}
    private int branch(Player a){int b=p.getConfig().getInt(path(a)+".branch",0);return p.playerLevel(a)>=10&&b>=1&&b<=2?b:0;}
    int points(Player a){return Math.max(0,p.playerLevel(a)-1-rank(a,0)-rank(a,1)-rank(a,2)-rank(a,3));}
    String title(Player a){int b=branch(a);return b==0?p.baseJobLabel(a):BRANCH[job(a)][b-1];}
    Awakening awakening(Player a){return Awakening.of(job(a),branch(a));}
    private String preview(Player a,int choice){
        Awakening bonus=Awakening.of(job(a),choice);
        return "§b"+bonus.name+" §f· "+bonus.description;
    }
    String ultimate(Player a){return ULT[job(a)];}
    double skillMultiplier(Player a,int i){return TalentProfile.damage(job(a),branch(a),i,rank(a,i==3?2:i));}
    int skillCost(Player a,int i){return TalentProfile.cost(job(a),branch(a),i);}
    int skillCooldown(int i){return TalentProfile.cooldown(i);}
    private String skillName(Player a,int slot){return switch(slot){case 0->p.primary(a);case 1->p.secondary(a);case 2->"회피";case 3->ultimate(a);default->throw new IllegalArgumentException();};}
    private String costLine(Player a,int slot){return "MP "+skillCost(a,slot)+" · "+(skillCooldown(slot)/1000)+"초";}
    private String buildStatus(Player a){
        if(p.dungeon()!=null&&p.dungeon().active(a))return "§c던전 진행 중 · 변경 잠김";
        long wait=p.gearWaitSeconds(a);
        if(wait>0)return "§c전투 중 · 변경까지 "+wait+"초";
        return "§a변경 가능 · 전투 종료 후 자동 보호";
    }
    double attackMultiplier(Player a){return 1+(job(a)==0||job(a)==6?.08:0)+rank(a,3)*.025;}
    int regen(Player a){return 3+(job(a)==1?2:0)+(branch(a)==2?2:0)+(rank(a,3)>=3?1:0);}
    int critBonus(Player a){return (job(a)==2?8:job(a)==3?10:0)+rank(a,3);}
    double defense(Player a){return (job(a)==4?.12:0)+(branch(a)==2?.08:0);}
    private String passive(Player a){return switch(job(a)){case 0,6->"기본 피해량 +8%";case 1->"초당 마나 회복 +2";case 2->"치명타 +8%";case 3->"치명타 +10%";case 4->"받는 전투 피해 추가 감소 12%p";case 5->"공격 적중 시 피해량의 4% 회복";default->"5콤보마다 체력 1 회복";};}
    void onHit(Player a,double damage,int combo){
        double heal=job(a)==5?Math.min(2,damage*.04):job(a)==7&&combo%5==0?1:0;
        if(heal>0&&!a.isDead())a.setHealth(Math.min(Objects.requireNonNull(a.getAttribute(Attribute.GENERIC_MAX_HEALTH)).getValue(),a.getHealth()+heal));
    }
    private ItemStack icon(int id,String title,String... lore){ItemStack i=new ItemStack(Material.PAPER);ItemMeta m=i.getItemMeta();m.setCustomModelData(9100+id);m.setDisplayName(title);m.setLore(List.of(lore));i.setItemMeta(m);return i;}
    void fill(Inventory i,Player a){
        i.setItem(4,icon(0,"§6"+title(a)+" · 스킬 포인트 "+points(a),
            "§7레벨당 1점 · 직업별 독립 성장",
            "§f상태: "+buildStatus(a),
            "§c전투 중에는 강화·전직·초기화를 잠급니다."));
        String[] names={p.primary(a),p.secondary(a),ultimate(a),"직업 숙련"};
        String[] controls={"우클릭 · "+costLine(a,0),"Shift+우클릭 · "+costLine(a,1),"Shift+F · "+costLine(a,3)+" · Lv.10","상시 패시브"};
        SkillStyle style=SkillStyle.of(job(a));
        for(int j=0;j<4;j++){
            var lore=new ArrayList<String>();
            lore.add("§7"+controls[j]);
            if(j==0){lore.add("§f"+style.primaryDescription());if(job(a)==4||job(a)==5)lore.add("§a체력 2 회복");}
            if(j==1){lore.add("§f"+style.secondaryDescription());lore.add("§b"+style.secondaryEffect());}
            if(j==1&&awakening(a)!=null){
                lore.add("§6전직 효과 · 적중 시 한 번 발동");
                lore.add(preview(a,branch(a)));
            }
            if(j==2)lore.add(job(a)==2||job(a)==6?"§f직선 관통 · 20블록":"§f3단계 파동 · 최종 반경 6.6블록");
            lore.add(j==3?"§7"+passive(a):"§7랭크당 스킬 피해 +12%");
            lore.add(j==3?"§7랭크당 피해 +2.5%, 치명타 +1%":"§7클릭하여 강화 · 필요 포인트 1");
            if(j==3)lore.add("§73랭크부터 마나 회복 +1");
            i.setItem(10+j*2,icon(j==0?3:j==1?8:j==2?6:1,"§e"+names[j]+" §f"+rank(a,j)+"/5",lore.toArray(String[]::new)));
        }
        i.setItem(21,icon(2,"§6"+BRANCH[job(a)][0]+(branch(a)==1?" §a[선택]":""),"§7Lv.10 전직 · 스킬 피해 +15%","§e"+skillName(a,TalentProfile.focus(job(a),1))+" 피해 추가 +15%p","§6Shift+우클릭 적중 시",preview(a,1),"§7클릭하여 선택"));
        i.setItem(23,icon(5,"§6"+BRANCH[job(a)][1]+(branch(a)==2?" §a[선택]":""),"§7Lv.10 전직 · 초당 MP +2, 피해 감소 +8%p","§e"+skillName(a,TalentProfile.focus(job(a),2))+" 마나 소모 -20% (올림)","§6Shift+우클릭 적중 시",preview(a,2),"§7클릭하여 선택"));
        i.setItem(31,icon(7,"§e스킬 포인트 초기화","§7무료 · Shift+클릭으로 확인"));
        i.setItem(33,icon(9,"§b회피","§7F / V(Fabric) · "+costLine(a,2),"§7바라보는 수평 방향으로 이동","§a0.45초간 전투 피해 회피"));
    }
    boolean click(Player a,int slot){
        boolean mutation=(slot>=10&&slot<=16&&(slot-10)%2==0)||(slot==21||slot==23||slot==31);
        if(mutation&&!p.canChangeBuild(a))return false;
        if(slot>=10&&slot<=16&&(slot-10)%2==0){
            int n=(slot-10)/2;if(n==2&&p.playerLevel(a)<10){a.sendMessage("§c궁극기는 Lv.10부터 강화 가능합니다.");return false;}
            if(rank(a,n)>=5||points(a)<1){a.sendMessage("§c포인트 부족 또는 최대 랭크");return false;}
            p.getConfig().set(path(a)+".rank"+n,rank(a,n)+1);
        }else if(slot==21||slot==23){
            if(p.playerLevel(a)<10){a.sendMessage("§cLv.10에 전직할 수 있습니다.");return false;}
            p.getConfig().set(path(a)+".branch",slot==21?1:2);a.sendTitle("§6전직",title(a),5,30,10);
        }else if(slot==31){
            for(int n=0;n<4;n++)p.getConfig().set(path(a)+".rank"+n,0);
        }else return false;
        p.saveConfig();a.playSound(a.getLocation(),Sound.ENTITY_EXPERIENCE_ORB_PICKUP,.7f,1.2f);return true;
    }
}

package kr.jsp.rpg;

import java.util.*;
import java.time.*;
import java.time.temporal.WeekFields;
import org.bukkit.*;
import org.bukkit.boss.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;

final class Story implements Listener {
    // A repeatable uses a new counter only after a claim; daily state is keyed by Seoul date.
    private record Quest(String id,String group,String name,String npc,int level,String prerequisite,String region,int tier,int kills,boolean visit,int xp,int gold,int shards,String[] dialogue){}
    private static final List<Quest> DEFAULT_QUESTS=List.of(
        new Quest("m1","main","I. 안개 너머의 소리","엘린",1,"","woods",1,5,true,150,100,3,new String[]{"숲의 새들이 더 이상 노래하지 않아.","안개 속에서 나무가 움직인다는 소문이 있어.","안개 숲을 조사하고 살아 돌아와 줘."}),
        new Quest("m2","main","II. 잊힌 문장","브람",5,"m1","ruins",2,3,true,250,180,5,new String[]{"네가 본 것들은 오래된 왕국의 흔적이다.","황혼 폐허에는 아직도 그 문장을 지키는 괴물들이 있다.","정예를 처치하고 폐허의 진실을 확인해 다오."}),
        new Quest("m3","main","III. 두 갈래의 맹세","로웬",7,"m2","woods",1,8,false,350,240,7,new String[]{"마을을 지킬 것인가, 재앙의 근원을 추적할 것인가?","어느 쪽도 쉬운 길은 아니다.","네 선택이 길드의 기록에 남을 것이다."}),
        new Quest("m4","main","IV. 뿌리 아래의 왕","로웬",12,"m3","abyss",3,1,true,600,500,12,new String[]{"잿빛 전장의 고목은 왕국의 마지막 파수꾼이었다.","그 뿌리에 스며든 어둠이 모든 것을 뒤틀었다.","고대 숲의 군주를 쓰러뜨리고 돌아와라."}),
        new Quest("s1","side","숲길의 수호자","미라",1,"","woods",1,8,false,120,120,3,new String[]{"상인들이 안개 숲을 지나지 못하고 있어.","길을 위협하는 괴물들을 정리해 줘."}),
        new Quest("s2","side","폐허의 잔향","브람",5,"","ruins",2,5,false,200,220,5,new String[]{"오래된 갑옷에서 아직 마력이 느껴진다.","황혼 폐허의 정예를 처치해 줘."}),
        new Quest("s3","side","잿빛 전장의 생존자","엘린",12,"","abyss",2,7,false,350,300,8,new String[]{"전장에서 돌아오는 이들이 점점 줄고 있어.","정예 몬스터를 처치해 길을 열어 줘."}),
        new Quest("m5","main","V. 얼어붙은 봉인","엘린",15,"m4","frost",2,5,true,800,650,12,new String[]{"전장의 어둠이 북쪽 설산까지 번지고 있어.","서리 봉우리의 봉인석을 확인하고 망령을 물리쳐 줘.","돌아오면 다음 길을 열어 주마."}),
        new Quest("m6","main","VI. 모래 아래의 왕관","미라",18,"m5","dunes",2,7,true,1050,850,16,new String[]{"사막 상단이 고대 왕관의 흔적을 찾았어.","붉은 모래바다에서 유적을 조사하고 약탈자를 막아 줘.","왕관의 문장이 마지막 단서를 가리킨다."}),
        new Quest("m7","main","VII. 불꽃의 심장","브람",22,"m6","volcano",3,1,true,1500,1300,24,new String[]{"화염 분화구에서 봉인의 심장박동이 들린다.","화산 군주를 쓰러뜨리고 재앙의 근원을 끊어라.","돌아오면 제2막의 기록을 길드에 남기겠다."}),
        new Quest("s4","side","설산 구조 신호","로웬",15,"","frost",2,6,false,480,450,10,new String[]{"설산 정찰대의 신호가 끊겼다.","서리 망령을 정리하고 길을 확보해 줘."}),
        new Quest("s5","side","사라진 사막 호송대","미라",18,"","dunes",2,7,false,620,600,12,new String[]{"붉은 모래바다에서 호송대가 실종됐어.","모래 약탈자를 처치하고 흔적을 찾아 줘."}),
        new Quest("s6","side","분화구 진압 작전","브람",22,"","volcano",2,8,false,750,780,16,new String[]{"화염 분화구의 열기가 길드까지 번진다.","잿불 정령을 처치해 분화구 주변을 안정시켜 줘."}),
        new Quest("m8","main","VIII. 돌아온 맹세","로웬",22,"m7","any",1,1,false,1600,1350,25,new String[]{"화산이 잠잠해지자 네가 서약한 날의 종소리가 들렸다.","성소와 지하성에서 동시에 구조 신호가 왔어.","그날의 맹세에 따라 먼저 갈 곳을 정하자."}),
        new Quest("m9","main","IX. 종지기의 이름","엘린",22,"m8","any",1,1,false,1700,1450,26,new String[]{"구조 신호는 백 년 전에 죽은 종지기의 것이야.","그가 남긴 명부에는 마을 아이들의 이름이 적혀 있어.","남은 봉인에서 명부의 뒷장을 찾아 줘."}),
        new Quest("m10","main","X. 불 속의 명부","브람",22,"m9","any",1,1,false,1800,1550,28,new String[]{"명부 뒷장에 내 이름도 있더군. 이건 희생자 명단이 아니야.","종지기는 마을 사람들의 이름을 불러 집으로 이끌었어.","잿불 요새의 군주가 삼킨 종을 되찾아 다오."}),
        new Quest("m11","main","XI. 새벽의 세 번의 종","로웬",22,"m10","any",1,3,false,3000,2500,45,new String[]{"종은 돌아왔지만 아직 소리가 나지 않는다.","세 수호자의 가장 강한 모습을 꺾고 봉인을 하나씩 풀어라.","그때는 나도 종지기의 이름을 불러 주마."}),
        new Quest("s7","side","배달되지 않은 편지","미라",1,"","any",1,1,false,180,120,3,new String[]{"지하성으로 떠난 우편 배달부가 돌아오지 않아.","마지막 편지의 수신인은 나야. 길을 열어 줄래?"}),
        new Quest("s8","side","이끼 묻은 소인","미라",1,"s7","any",1,1,false,240,180,4,new String[]{"편지에는 글 대신 이끼로 찍힌 지도가 들어 있었어.","성소의 길을 따라가면 배달부를 찾을 수 있을 거야."}),
        new Quest("s9","side","마지막 배달","엘린",1,"s8","any",1,1,false,320,240,6,new String[]{"배달부는 요새에 갇힌 사람들에게 약을 전하고 있었어.","요새를 돌파해 줘. 이번에는 우리가 그를 데리러 가자."}),
        new Quest("d1","daily","오늘의 토벌","로웬",1,"","any",1,10,false,100,150,4,new String[]{"오늘도 길드가 사냥 의뢰를 접수한다."}),
        new Quest("d2","daily","정예 추적","로웬",5,"","any",2,4,false,180,200,5,new String[]{"정예급 위협을 제거하는 특별 의뢰다."}),
        new Quest("d3","daily","위험 개체 현상 수배","로웬",12,"","any",3,1,false,300,350,8,new String[]{"오늘의 위험 개체를 찾아 토벌하라."}),
        new Quest("d4","daily","침묵 석실의 봉인","로웬",1,"","any",1,1,false,180,220,6,new String[]{"침묵하는 석실의 봉인을 한 번 정화하라."}),
        new Quest("d5","daily","이끼 성소의 정화","로웬",1,"","any",1,1,false,220,250,7,new String[]{"이끼 성소의 수호자를 쓰러뜨려 성소를 정화하라."}),
        new Quest("d6","daily","잿불 요새 토벌","로웬",1,"","any",1,1,false,260,300,8,new String[]{"잿불 요새의 군주를 쓰러뜨리고 돌아와라."}),
        new Quest("w1","weekly","삼중 봉인의 정복","로웬",1,"","any",1,3,false,900,1200,30,new String[]{"침묵 석실, 이끼 성소, 잿불 요새의 봉인을 각각 한 번씩 정복하라.","세 테마를 모두 공략해야 주간 보상을 받을 수 있다."}),
        new Quest("r1","repeat","끝없는 경계","로웬",1,"","any",1,15,false,80,100,2,new String[]{"경계를 늦출 수는 없다. 언제든 다시 의뢰를 받아라."})
    );
    private final RpgPlugin p;
    private final Map<UUID,BossBar> bars=new HashMap<>();
    private final List<Quest> Q;
    Story(RpgPlugin p){
        this.p=p;
        Q=DEFAULT_QUESTS.stream().map(this::applyText).toList();
    }
    private Quest applyText(Quest q){
        var config=p.getConfig();
        String key="story.text."+q.id;
        List<String> lines=config.getStringList(key+".dialogue").stream()
            .filter(line->!line.isBlank()).limit(8).map(line->safeText(line,112)).toList();
        return new Quest(q.id,q.group,
            safeText(config.getString(key+".title",q.name),54),
            safeText(config.getString(key+".speaker",q.npc),30),
            q.level,q.prerequisite,q.region,q.tier,q.kills,q.visit,q.xp,q.gold,q.shards,
            lines.isEmpty()?q.dialogue:lines.toArray(String[]::new));
    }
    private static String safeText(String text,int length){
        String cleaned=text.replace('|','/').replace('\n',' ').replace('\r',' ').strip();
        return cleaned.length()>length?cleaned.substring(0,length):cleaned;
    }
    private Quest find(String id){return Q.stream().filter(q->q.id.equals(id)).findFirst().orElse(null);}
    private String root(Player a){return p.playerPath(a)+".story";}
    private String base(Player a,Quest q){return root(a)+".quests."+q.id;}
    private String date(){return LocalDate.now(ZoneId.of("Asia/Seoul")).toString();}
    private String week(){
        LocalDate today=LocalDate.now(ZoneId.of("Asia/Seoul"));
        return today.get(WeekFields.ISO.weekBasedYear())+"-W"+String.format(Locale.ROOT,"%02d",today.get(WeekFields.ISO.weekOfWeekBasedYear()));
    }
    private String key(Player a,Quest q){return base(a,q)+(q.group.equals("daily")?"."+date():q.group.equals("weekly")?"."+week():"");}
    private String state(Player a,Quest q){return p.getConfig().getString(key(a,q)+".state","new");}
    private boolean claimed(Player a,String id){Quest q=find(id);return q!=null&&state(a,q).equals("claimed");}
    private boolean available(Player a,Quest q){return p.playerLevel(a)>=q.level&&(q.prerequisite.isEmpty()||claimed(a,q.prerequisite));}
    boolean regionUnlocked(Player a,String region){
        // Opt-in for existing worlds to avoid unexpectedly locking destinations.
        if(!p.getConfig().getBoolean("story.require-region-unlocks",false))return true;
        return switch(region){case "ruins"->claimed(a,"m1");case "abyss"->claimed(a,"m3");case "frost"->claimed(a,"m4");case "dunes"->claimed(a,"m5");case "volcano"->claimed(a,"m6");default->true;};
    }
    private boolean investigation(Player a,Quest q){return q.id.equals("m3")&&p.getConfig().getString(key(a,q)+".choice","protect").equals("investigate");}
    private String region(Player a,Quest q){return investigation(a,q)?"ruins":q.region;}
    private int tier(Player a,Quest q){return investigation(a,q)?2:q.tier;}
    private int needed(Player a,Quest q){return investigation(a,q)?4:q.kills;}
    private DungeonObjective objective(Player a,Quest q){
        boolean branch=q.id.equals("m8")||q.id.equals("m9");
        return DungeonObjective.forQuest(q.id,branch&&investigation(a,find("m3")));
    }
    private int count(Player a,Quest q){
        var target=objective(a,q);
        if(target!=null&&target.distinct()){
            int themes=0;for(String id:DungeonObjective.THEMES)if(p.getConfig().getBoolean(key(a,q)+".themes."+id,false))themes++;
            return themes;
        }
        return Math.max(0,Math.min(needed(a,q),p.getConfig().getInt(key(a,q)+".kills",0)));
    }
    private boolean visited(Player a,Quest q){return !q.visit||p.getConfig().getBoolean(key(a,q)+".visited",false);}
    private boolean done(Player a,Quest q){return state(a,q).equals("active")&&visited(a,q)&&count(a,q)>=needed(a,q);}
    private String regionName(String id){return switch(id){case "woods"->"안개 숲";case "ruins"->"황혼 폐허";case "abyss"->"잿빛 전장";case "frost"->"서리 봉우리";case "dunes"->"붉은 모래바다";case "volcano"->"화염 분화구";default->"모든 지역";};}
    private String goal(Player a,Quest q){
        var target=objective(a,q);
        if(target!=null){
            String label=target.distinct()?"서로 다른 테마":DungeonObjective.title(target.theme());
            return (target.hardOnly()?"고난도 ":"")+label+" 클리어 "+count(a,q)+"/"+needed(a,q);
        }
        return regionName(region(a,q))+" "+(tier(a,q)==3?"보스":tier(a,q)==2?"정예 이상":"RPG 몬스터")+" "+count(a,q)+"/"+needed(a,q);
    }
    private String summary(Player a,Quest q){return done(a,q)?"§a보상 수령 가능":switch(state(a,q)){case "active"->"§b진행 중";case "claimed"->"§8완료";default->available(a,q)?"§e수락 가능":"§c잠김";};}
    private boolean playing(Player a){return a.getGameMode()==GameMode.SURVIVAL||a.getGameMode()==GameMode.ADVENTURE;}
    void kill(Player a,int tier,String region,String model){
        if(!playing(a)||tier<1)return;
        for(Quest q:Q){
            if(objective(a,q)!=null||!state(a,q).equals("active")||done(a,q)||tier<tier(a,q))continue;
            String wanted=region(a,q);
            if(!wanted.equals("any")&&!wanted.equals(region))continue;
            if(q.id.equals("m4")&&!model.equals("treant")&&!model.equals("JSPGuardian"))continue;
            if(count(a,q)>=needed(a,q))continue;
            p.getConfig().set(key(a,q)+".kills",count(a,q)+1);p.changed();
            if(done(a,q)){a.sendMessage("§6[의뢰 완료] "+q.name+" · 일지에서 보상 수령");a.playSound(a.getLocation(),Sound.UI_TOAST_CHALLENGE_COMPLETE,.5f,1.2f);}
            else if(tracked(a).equals(q.id))a.sendMessage("§e[퀘스트] "+goal(a,q));
        }
    }
    String dungeonQuestSummary(Player a,String theme){
        String id=switch(theme){case "grove"->"d5";case "ember"->"d6";default->"d4";};
        Quest q=find(id);if(q==null)return "의뢰 없음";
        return switch(state(a,q)){
            case "active"->done(a,q)?"보상 수령 가능":"진행 중 "+count(a,q)+"/"+needed(a,q);
            case "claimed"->"오늘 완료";
            default->"수락 가능";
        };
    }
    void dungeonClear(Player a,String theme,boolean hard){
        if(!playing(a))return;
        for(Quest q:Q){
            var target=objective(a,q);
            if(target==null||!target.accepts(theme,hard)||!state(a,q).equals("active")||done(a,q))continue;
            if(target.distinct()){
                String path=key(a,q)+".themes."+theme;
                if(p.getConfig().getBoolean(path,false))continue;
                p.getConfig().set(path,true);
            }else p.getConfig().set(key(a,q)+".kills",count(a,q)+1);
            p.changed();
            if(done(a,q)){
                a.sendMessage("§6[던전 의뢰 완료] "+q.name+" · 일지에서 보상을 수령하세요.");
                a.playSound(a.getLocation(),Sound.UI_TOAST_CHALLENGE_COMPLETE,.65f,1.25f);
            }else a.sendMessage("§d["+q.name+"] "+goal(a,q));
        }
    }
    void visit(Player a,String id){
        if(!playing(a))return;
        for(Quest q:Q)if(q.visit&&state(a,q).equals("active")&&!visited(a,q)&&region(a,q).equals(id)){
            p.getConfig().set(key(a,q)+".visited",true);p.changed();a.sendMessage("§b[탐험] "+regionName(id)+" 도착");
            if(done(a,q))a.sendMessage("§6[의뢰 완료] "+q.name);
        }
    }
    private String tracked(Player a){return p.getConfig().getString(root(a)+".tracked","");}
    private void track(Player a,String id){p.getConfig().set(root(a)+".tracked",id);p.changed();}
    private void accept(Player a,Quest q,String choice){
        if(!available(a,q)||!state(a,q).equals("new"))return;
        p.getConfig().set(key(a,q)+".state","active");p.getConfig().set(key(a,q)+".kills",0);p.getConfig().set(key(a,q)+".visited",false);
        if(q.id.equals("m3"))p.getConfig().set(key(a,q)+".choice",choice);
        track(a,q.id);p.saveConfig();
        String here=p.regions().idAt(a.getLocation());visit(a,here);
        a.sendTitle("§6퀘스트 수락","§f"+q.name,5,30,10);
    }
    private void claim(Player a,Quest q){
        if(!done(a,q)||!playing(a))return;
        // Persist the claimed state before granting rewards to prevent a second GUI click.
        p.getConfig().set(key(a,q)+".state","claimed");p.saveConfig();
        p.awardExperience(a,q.xp);p.equipment().awardGold(a,q.gold);p.equipment().awardShards(a,q.shards);
        if(tracked(a).equals(q.id))track(a,"");
        if(q.group.equals("repeat")){p.getConfig().set(key(a,q)+".state","new");p.getConfig().set(key(a,q)+".kills",0);}
        a.saveData();p.saveNow();
        a.sendTitle("§6퀘스트 완료","§f"+q.name,5,40,10);
        a.playSound(a.getLocation(),Sound.ENTITY_PLAYER_LEVELUP,.8f,1);
        a.sendMessage("§6보상: 경험치 "+q.xp+" / 골드 "+q.gold+" / 강화 결정 "+q.shards);
        if(q.id.equals("m11"))a.sendMessage("§6[제3막 완료] 종이 세 번 울리고, 숲의 새들이 다시 노래하기 시작했다.");
        if(q.id.equals("s9"))a.sendMessage("§a[미라] 배달부가 무사히 돌아왔어. 이번 편지는 네게 썼어. 고마워!");
        for(Quest next:Q)if(next.prerequisite.equals(q.id))
            a.sendMessage("§e[다음 이야기] "+next.name+" · Lv."+next.level+" · 일지에서 수락");

    }
    String[] clientTrack(Player a){
        Quest q=find(tracked(a));
        if(!p.getConfig().getBoolean(root(a)+".hud",true))return new String[]{"",""};
        if(q==null||!state(a,q).equals("active")){
            return p.town()!=null&&p.town().firstHuntTracked(a)?new String[]{"첫 번째 사냥",p.town().firstHuntGoal(a)}:new String[]{"",""};
        }
        String target=done(a,q)?"보상 수령 가능":goal(a,q)+(q.visit&&!visited(a,q)?" · 지역 방문 필요":"");
        return new String[]{q.name.replace('|','/'),target.replace('|','/')};
    }
    void hud(Player a){
        Quest q=find(tracked(a));BossBar b=bars.get(a.getUniqueId());
        if(!p.getConfig().getBoolean(root(a)+".hud",true)){if(b!=null)b.setVisible(false);return;}
        if(q==null||!state(a,q).equals("active")){
            if(p.town()!=null&&p.town().firstHuntTracked(a)){
                if(b==null){b=Bukkit.createBossBar("",BarColor.YELLOW,BarStyle.SEGMENTED_10);b.addPlayer(a);bars.put(a.getUniqueId(),b);}
                b.setTitle("§e◆ 첫 번째 사냥 · "+p.town().firstHuntGoal(a));
                b.setProgress(p.town().firstHuntProgress(a)/5.0);b.setVisible(true);
            }else if(b!=null)b.setVisible(false);
            return;
        }
        if(b==null){b=Bukkit.createBossBar("",BarColor.YELLOW,BarStyle.SEGMENTED_10);b.addPlayer(a);bars.put(a.getUniqueId(),b);}
        b.setTitle(done(a,q)?"§a◆ "+q.name+" · 보상 수령 가능":"§e◆ "+goal(a,q)+(q.visit&&!visited(a,q)?" §7· 지역 방문 필요":""));
        b.setProgress((count(a,q)+(q.visit&&visited(a,q)?1:0))/(double)(needed(a,q)+(q.visit?1:0)));b.setVisible(true);
    }
    void stop(){bars.values().forEach(BossBar::removeAll);bars.clear();}
    @EventHandler public void quit(PlayerQuitEvent e){BossBar b=bars.remove(e.getPlayer().getUniqueId());if(b!=null)b.removeAll();}
    private static final class Menu implements InventoryHolder{
        Inventory inv;final String page,id;Menu(String page,String id){this.page=page;this.id=id;}public Inventory getInventory(){return inv;}
    }
    private ItemStack icon(int cmd,String title,String... lore){
        ItemStack i=new ItemStack(Material.PAPER);ItemMeta m=i.getItemMeta();m.setCustomModelData(cmd);m.setDisplayName(title);m.setLore(List.of(lore));i.setItemMeta(m);return i;
    }
    private Inventory menu(Menu h,String title){
        Inventory inv=Bukkit.createInventory(h,54,title);h.inv=inv;
        ItemStack pane=new ItemStack(Material.BLACK_STAINED_GLASS_PANE);ItemMeta m=pane.getItemMeta();m.setDisplayName(" ");pane.setItemMeta(m);
        for(int i=0;i<54;i++)inv.setItem(i,pane);return inv;
    }
    private List<Quest> group(String id){return Q.stream().filter(q->q.group.equals(id)).toList();}
    void open(Player a,String page){
        Menu h=new Menu(page,"");Inventory inv=menu(h,"§8JSP ◆ 퀘스트 일지");
        inv.setItem(4,icon(9113,"§6메인 스토리 · 제1~3막","§7"+group("main").stream().filter(q->claimed(a,q.id)).count()+"/"+group("main").size()+" 챕터 완료"));
        String[] groups={"main","side","daily","weekly","repeat"};String[] names={"메인 스토리","서브 퀘스트","일일 의뢰","주간 의뢰","반복 의뢰"};
        for(int j=0;j<groups.length;j++)inv.setItem(10+j*2,icon(9113+(j%4),(page.equals(groups[j])?"§e":"§7")+names[j],groups[j].equals("daily")?"§7매일 00:00 한국 시간 갱신":"§7클릭하여 목록 보기"));
        List<Quest> list=group(page);
        for(int j=0;j<list.size();j++){
            Quest q=list.get(j);inv.setItem(19+j*2,icon(9113,q.name,summary(a,q),"§7담당: "+q.npc+" · Lv."+q.level,"§f"+goal(a,q),"§7클릭하여 상세 정보"));
        }
        inv.setItem(40,icon(9116,"§e퀘스트 추적 HUD "+(p.getConfig().getBoolean(root(a)+".hud",true)?"§aON":"§cOFF")));
        inv.setItem(45,icon(9107,"§e통합 메뉴"));
        inv.setItem(49,icon(9115,"§7기존 길드 의뢰","§7첫 번째 사냥 진행도 유지"));
        inv.setItem(53,icon(9107,"§c닫기"));
        a.openInventory(inv);
    }
    private void detail(Player a,Quest q){
        Menu h=new Menu("detail",q.id);Inventory inv=menu(h,"§8"+q.name);
        List<String> lore=new ArrayList<>();lore.add("§7"+q.npc+" · "+summary(a,q));for(String line:q.dialogue)lore.add("§f"+line);
        var target=objective(a,q);
        if(target!=null&&target.distinct()){
            for(String theme:DungeonObjective.THEMES)
                lore.add((p.getConfig().getBoolean(key(a,q)+".themes."+theme,false)?"§a✔ ":"§7□ ")+DungeonObjective.title(theme));
        }
        if(q.id.equals("m8")||q.id.equals("m9"))
            lore.add(!claimed(a,"m3")?"§7III장의 맹세에 따라 순서 결정":investigation(a,find("m3"))?"§b조사 · 지하성 → 성소":"§a수호 · 성소 → 지하성");
        inv.setItem(4,icon(9114,"§6"+q.name,lore.toArray(String[]::new)));
        inv.setItem(20,icon(9113,"§e목표",goal(a,q),target!=null?"§7수락 후 "+(target.hardOnly()?"고난도만 인정":"일반·고난도 인정"):q.visit?"§7지역 방문 "+(visited(a,q)?"완료":"필요"):"§7처치 목표","§7필요 Lv."+q.level,q.prerequisite.isEmpty()?"§7선행 퀘스트 없음":"§7선행: "+find(q.prerequisite).name));
        inv.setItem(24,icon(9115,"§6보상","§e경험치 "+q.xp,"§6골드 "+q.gold,"§d강화 결정 "+q.shards));
        if(q.id.equals("m3")&&state(a,q).equals("new")){
            inv.setItem(30,icon(9114,"§a마을을 지키겠다","§7안개 숲 몬스터 8마리","§7이 챕터의 선택은 저장됩니다."));
            inv.setItem(32,icon(9114,"§b진실을 조사하겠다","§7황혼 폐허 정예 4마리","§7이 챕터의 선택은 저장됩니다."));
        }else inv.setItem(31,icon(9115,done(a,q)?"§a보상 수령":state(a,q).equals("new")?"§a퀘스트 수락":summary(a,q)));
        inv.setItem(39,icon(9116,tracked(a).equals(q.id)?"§e추적 해제":"§e퀘스트 추적"));
        inv.setItem(41,icon(9111,target!=null?"§b던전 메뉴 · 테마와 난이도 확인":"§b지역 지도"));
        inv.setItem(45,icon(9107,"§e일지로 돌아가기"));inv.setItem(53,icon(9107,"§c닫기"));
        a.openInventory(inv);
    }
    @EventHandler public void click(InventoryClickEvent e){
        if(!(e.getView().getTopInventory().getHolder() instanceof Menu h))return;e.setCancelled(true);
        if(!(e.getWhoClicked() instanceof Player a)||e.getRawSlot()<0||e.getRawSlot()>=54)return;
        int slot=e.getRawSlot();
        Bukkit.getScheduler().runTask(p,()->{
            if(!a.isOnline()||a.getOpenInventory().getTopInventory().getHolder()!=h)return;
            if(slot==53){a.closeInventory();return;}
            if(h.page.equals("detail")){
                Quest q=find(h.id);if(q==null)return;
                if(slot==45){open(a,q.group);return;}
                if(slot==41){if(objective(a,q)!=null)p.dungeon().open(a);else p.visuals().open(a,"world");return;}
                if(slot==39&&state(a,q).equals("active")){track(a,tracked(a).equals(q.id)?"":q.id);}
                else if(slot==31&&done(a,q)){claim(a,q);}
                else if(slot==31&&state(a,q).equals("new")&&!q.id.equals("m3")){if(available(a,q))accept(a,q,"");else a.sendMessage("§c선행 퀘스트 및 레벨 조건을 확인하세요.");}
                else if((slot==30||slot==32)&&q.id.equals("m3")&&state(a,q).equals("new")){if(available(a,q))accept(a,q,slot==30?"protect":"investigate");else a.sendMessage("§c선행 퀘스트 및 레벨 조건을 확인하세요.");}
                else return;
                detail(a,q);return;
            }
            if(slot==45){p.visuals().open(a,"main");return;}
            if(slot==49){p.town().open(a,"guild");return;}
            if(slot==40){p.getConfig().set(root(a)+".hud",!p.getConfig().getBoolean(root(a)+".hud",true));p.changed();open(a,h.page);return;}
            if(slot>=10&&slot<=18&&(slot-10)%2==0){open(a,new String[]{"main","side","daily","weekly","repeat"}[(slot-10)/2]);return;}
            List<Quest> list=group(h.page);int n=(slot-19)/2;
            if(slot>=19&&(slot-19)%2==0&&n<list.size())detail(a,list.get(n));
        });
    }
    @EventHandler public void drag(InventoryDragEvent e){if(e.getView().getTopInventory().getHolder() instanceof Menu)e.setCancelled(true);}
}

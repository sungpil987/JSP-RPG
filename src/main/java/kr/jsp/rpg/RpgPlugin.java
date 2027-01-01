package kr.jsp.rpg;

import java.util.*;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import org.bukkit.potion.PotionEffectType;

public final class RpgPlugin extends JavaPlugin implements Listener {
    enum Job {
        WARRIOR("전사", Material.IRON_SWORD, "회전 검기", "지면 강타", 100),
        MAGE("마법사", Material.BLAZE_ROD, "화염탄", "서리 폭발", 150),
        ARCHER("궁수", Material.BOW, "관통 사격", "화살 폭풍", 110),
        ASSASSIN("암살자", Material.IRON_SWORD, "그림자 베기", "독무", 100),
        PALADIN("성기사", Material.IRON_SWORD, "신성 참격", "수호의 빛", 120),
        NECROMANCER("강령술사", Material.BLAZE_ROD, "영혼 수확", "망자의 고리", 160),
        LANCER("창술사", Material.IRON_SWORD, "나선 찌르기", "폭풍 창격", 110),
        MONK("무투가", Material.IRON_SWORD, "연환권", "기공파", 100);
        final String name, primary, secondary; final Material weapon; final int max;
        Job(String n, Material w, String a, String b, int m) {name=n;weapon=w;primary=a;secondary=b;max=m;}
    }
    private static final class State {
        long nextSkillInput;
        long castEpoch;
        int mana; final long[] ready = new long[4]; long evadeUntil; int combo; long lastHit; long combatUntil;
        State(int m) {mana=m;}
    }
    private final Map<UUID,State> states=new HashMap<>();
    private record SkillHit(UUID player,UUID target){}
    private final Set<SkillHit> resolvingSkills=new HashSet<>(),confirmedSkills=new HashSet<>();
    private NamespacedKey mobKey, weaponKey;
    private boolean dirty;
    private Equipment gear;
    private Visuals visuals;
    private Regions regions;
    private Town town;
    private Creatures creatures;
    private Progression progression;
    private Story story;
    private DataBackups dataBackups;
    private Dungeon dungeon;
    private ClientBridge clientBridge;
    Story story(){return story;}
    Progression progression(){return progression;}
    String baseJobLabel(Player p){return job(p).name;}
    Creatures creatures(){return creatures;}
    Town town(){return town;}
    Regions regions(){return regions;}
    Equipment equipment(){return gear;}
    Visuals visuals(){return visuals;}
    Dungeon dungeon(){return dungeon;}
    int mana(Player p){return state(p).mana;}
    void restAtLodge(Player player){
        long now=System.currentTimeMillis();
        String key=playerPath(player)+".lodge.readyAt";
        long wait=getConfig().getLong(key)-now;
        if(wait>0){player.sendMessage("§e다음 휴식까지 "+((wait+999)/1000)+"초");return;}
        if(player.getHealth()>=getMaxHealth(player)&&mana(player)>=maxMana(player)){
            player.sendMessage("§7생명력과 마나가 이미 가득 찼습니다.");return;
        }
        player.setHealth(getMaxHealth(player));
        state(player).mana=maxMana(player);
        getConfig().set(key,now+120000L);
        saveConfig();
        player.playSound(player.getLocation(),Sound.BLOCK_AMETHYST_BLOCK_CHIME,.7f,1.2f);
        player.sendMessage("§a휴식 완료 · 생명력과 마나 회복 §7· 재사용 120초");
    }
    int maxMana(Player p){return job(p).max;}
    double getMaxHealth(Player p){return Objects.requireNonNull(p.getAttribute(Attribute.GENERIC_MAX_HEALTH)).getValue();}
    int experience(Player p){return xp(p);}
    String cooldownLabel(Player p,int i){return ready(state(p),i,System.currentTimeMillis());}
    private final Set<UUID> rewarded=new HashSet<>();
    int playerLevel(Player p){return level(p);}
    String playerJob(Player p){return job(p).name();}
    Material jobWeapon(Player p){return job(p).weapon;}
    String jobLabel(Player p){return progression==null?job(p).name:progression.title(p);}
    String primary(Player p){return job(p).primary;}
    String secondary(Player p){return job(p).secondary;}
    void changed(){dirty=true;}
    void saveNow(){dirty=true;flush();}
    void syncAmmo(Player p){if(clientBridge!=null)clientBridge.sendAmmo(p);}
    long gearWaitSeconds(Player p){
        long remaining=state(p).combatUntil-System.currentTimeMillis();
        return remaining<=0?0:Math.min(5,(remaining+999)/1000);
    }
    void clearCombat(Player p){if(p!=null)state(p).combatUntil=0;}
    private void markCombat(Player p){if(p!=null)state(p).combatUntil=Math.max(state(p).combatUntil,System.currentTimeMillis()+5000L);}
    String playerPath(Player p){return path(p);}
    private String path(Player p) {return "players."+p.getUniqueId();}
    private Job job(Player p) {
        try {return Job.valueOf(getConfig().getString(path(p)+".class","warrior").toUpperCase(Locale.ROOT));}
        catch(IllegalArgumentException e){return Job.WARRIOR;}
    }
    private int xp(Player p){return Math.max(0,getConfig().getInt(path(p)+".xp",0));}
    private int level(Player p){return 1+xp(p)/100;}
    private State state(Player p){return states.computeIfAbsent(p.getUniqueId(),id->new State(job(p).max));}
    private void flush(){if(dirty){saveConfig();dirty=false;}}
    @Override public void onEnable(){
        dataBackups=new DataBackups(this);
        dataBackups.snapshotIfDue();
        dungeon=new Dungeon(this);
        dungeon.start();
        getServer().getPluginManager().registerEvents(dungeon,this);
        mobKey=new NamespacedKey(this,"test_mob");weaponKey=new NamespacedKey(this,"combat_weapon");
        getServer().getPluginManager().registerEvents(this,this);
        progression=new Progression(this);
        gear=new Equipment(this,weaponKey);
        getServer().getPluginManager().registerEvents(gear,this);
        story=new Story(this);
        getServer().getPluginManager().registerEvents(story,this);
        hookMythic();
        regions=new Regions(this,mobKey);
        getServer().getPluginManager().registerEvents(regions,this);
        regions.start();
        visuals=new Visuals(this,weaponKey);
        getServer().getPluginManager().registerEvents(visuals,this);
        visuals.start();
        town=new Town(this);
        getServer().getPluginManager().registerEvents(town,this);
        town.start();
        creatures=new Creatures(this,mobKey);
        getServer().getPluginManager().registerEvents(creatures,this);
        creatures.start();
        if(Boolean.getBoolean("jsp.rpg.verify-trails")){regions.verifyGuardians();gear.verifyForge();gear.verifyBatch();gear.verifyTransfer();gear.verifySockets();getLogger().info("Enhancement transfer verified for eight classes and serialized equipment");getLogger().info("Bulk cleanup verified protected gear, stale selection and shard placement");getLogger().info("Selective reforge verified weapon and armor choices, retention and serialization");DungeonInbox.verify();getLogger().info("Dungeon inbox verified partial delivery, full capacity and YAML metadata");}
        clientBridge=new ClientBridge(this);clientBridge.register();
        getServer().getScheduler().runTaskTimer(this,()->{
            for(Player p:Bukkit.getOnlinePlayers()){
                State s=state(p); Job j=job(p); s.mana=Math.min(j.max,s.mana+progression.regen(p));
                long now=System.currentTimeMillis(); if(now-s.lastHit>3500)s.combo=0;
                visuals.hud(p);
                if(story!=null)story.hud(p);
            }
        },20L,20L);
        getServer().getScheduler().runTaskTimer(this,this::flush,200L,200L);
    }
    private String ready(State s,int i,long now){return s.ready[i]<=now?"§a✓":"§c"+((s.ready[i]-now+999)/1000)+"s";}
    @Override public void onDisable(){if(dungeon!=null)dungeon.stop();if(regions!=null)regions.stop();if(clientBridge!=null)clientBridge.unregister();if(story!=null)story.stop();if(creatures!=null)creatures.stop();if(visuals!=null)visuals.stop();flush();}
    @EventHandler public void onQuit(PlayerQuitEvent e){if(clientBridge!=null)clientBridge.forget(e.getPlayer());states.remove(e.getPlayer().getUniqueId());flush();}
    @EventHandler public void onJoin(PlayerJoinEvent e){
        Player player=e.getPlayer();
        String onboarding=path(player)+".onboarding";
        String pending=onboarding+".town-pending";
        if(!player.hasPlayedBefore()&&!getConfig().getBoolean(onboarding+".town-complete",false)){
            getConfig().set(pending,true);
            dirty=true;
            flush();
        }
        if(!getConfig().getBoolean(pending,false))return;
        getServer().getScheduler().runTaskLater(this,()->{
            if(!player.isOnline())return;
            String starter=onboarding+".starter-granted";
            if(!getConfig().getBoolean(starter,false)){
                giveWeapon(player);
                getConfig().set(starter,true);
                dirty=true;
                flush();
            }
            Location arrival=town==null?null:town.arrival();
            if(arrival==null||!player.teleport(arrival)){
                player.sendMessage("§6[JSP] §f마을 이동을 기다리는 중입니다. Shift+Q → 첫 모험 안내에서 사냥을 시작할 수 있습니다.");
                return;
            }
            getConfig().set(pending,false);
            getConfig().set(onboarding+".town-complete",true);
            dirty=true;
            flush();
            player.sendTitle("§6은빛 쉼터","§fShift+Q → 첫 모험 안내",10,60,15);
        },40L);
    }
    @EventHandler public void onDeath(PlayerDeathEvent e){State s=state(e.getEntity());s.castEpoch++;s.evadeUntil=0;s.combo=0;}
    @EventHandler(ignoreCancelled=true,priority=EventPriority.MONITOR) public void onSkillTeleport(PlayerTeleportEvent e){State s=states.get(e.getPlayer().getUniqueId());if(s!=null){s.castEpoch++;s.evadeUntil=0;}}
    @EventHandler(ignoreCancelled=true,priority=EventPriority.MONITOR) public void onSkillMode(PlayerGameModeChangeEvent e){State s=states.get(e.getPlayer().getUniqueId());if(s!=null){s.castEpoch++;s.evadeUntil=0;}}
    @SuppressWarnings("unchecked")
    private void hookMythic(){
        var plugin=getServer().getPluginManager().getPlugin("MythicMobs");
        if(plugin==null||!plugin.isEnabled())return;
        try{
            Class<? extends Event> event=Class.forName("io.lumine.mythic.bukkit.events.MythicMobDeathEvent",true,plugin.getClass().getClassLoader()).asSubclass(Event.class);
            var killer=event.getMethod("getKiller");
            var entity=event.getMethod("getEntity");
            var mobType=event.getMethod("getMobType");
            var name=mobType.getReturnType().getMethod("getInternalName");
            getServer().getPluginManager().registerEvent(event,this,EventPriority.MONITOR,(listener,e)->{
                try{
                    if(!(killer.invoke(e) instanceof Player p)||!(entity.invoke(e) instanceof LivingEntity mob))return;
                    String id=String.valueOf(name.invoke(mobType.invoke(e)));
                    int tier=switch(id){case "JSPGuardian"->3;case "JSPBandit"->2;default->1;};
                    reward(p,mob.getUniqueId(),tier,mobRegion(mob),id);
                }catch(ReflectiveOperationException ex){getLogger().warning("Mythic reward hook: "+ex.getMessage());}
            },this);
            getLogger().info("MythicMobs loot integration enabled.");
        }catch(ReflectiveOperationException|LinkageError ex){getLogger().warning("MythicMobs hook unavailable; regular mob rewards remain active: "+ex);}
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void onDeath(EntityDeathEvent e){
        Player p=e.getEntity().getKiller(); if(p==null||!(e.getEntity() instanceof Monster))return;
        Monster slain=(Monster)e.getEntity();
        if(!Bestiary.belongs(this,slain,p))return;
        Bestiary.death(this,p,slain);
        if(regions!=null)regions.contractKill(p,slain);
        UUID id=e.getEntity().getUniqueId();
        Byte type=e.getEntity().getPersistentDataContainer().get(mobKey,PersistentDataType.BYTE);
        int tier=type==null?0:type==3?3:type==2?2:1;
        String region=mobRegion(e.getEntity());
        String model=e.getEntity().getPersistentDataContainer().getOrDefault(new NamespacedKey(this,"creature_model"),PersistentDataType.STRING,"");
        getServer().getScheduler().runTask(this,()->reward(p,id,tier,region,model));
    }
    private String mobRegion(LivingEntity mob){return mob.getPersistentDataContainer().getOrDefault(new NamespacedKey(this,"region_mob"),PersistentDataType.STRING,regions==null?"wild":regions.idAt(mob.getLocation()));}
    private void reward(Player p,UUID id,int tier,String region,String model){
        if(!rewarded.add(id))return;
        getServer().getScheduler().runTaskLater(this,()->rewarded.remove(id),100L);
        int reward=switch(tier){case 3->200;case 2->80;case 1->50;default->15;};
        awardExperience(p,reward);
        gear.reward(p,tier);
        if(town!=null)town.onKill(p,tier);
        if(story!=null)story.kill(p,tier,region,model);
        if(dungeon!=null)dungeon.killed(p,id);
    }
    void awardExperience(Player p,int reward){
        if(reward<=0)return;int old=level(p);
        getConfig().set(path(p)+".xp",Math.min(Integer.MAX_VALUE-100L,(long)xp(p)+reward));dirty=true;
        p.sendMessage("§a+"+reward+" RPG 경험치");
        if(level(p)>old){p.sendMessage("§b스킬 포인트 +"+(level(p)-old)+" · 스킬 메뉴에서 투자하세요.");p.sendTitle("§6LEVEL UP","§f레벨 "+level(p),5,40,10);p.playSound(p.getLocation(),Sound.ENTITY_PLAYER_LEVELUP,1,1);}
    }
    @EventHandler(ignoreCancelled=true,priority=EventPriority.MONITOR)
    public void markCombatDamage(EntityDamageByEntityEvent e){
        if(e.getFinalDamage()<=0)return;
        if(e.getEntity() instanceof Player victim)markCombat(victim);
        if(e.getDamager() instanceof Player attacker){markCombat(attacker);return;}
        if(e.getDamager() instanceof Projectile projectile&&projectile.getShooter() instanceof Player shooter)markCombat(shooter);
    }
    @EventHandler(ignoreCancelled=true,priority=EventPriority.HIGH)
    public void onEvade(EntityDamageByEntityEvent e){
        if(e.getEntity() instanceof Player p && state(p).evadeUntil>System.currentTimeMillis()){e.setCancelled(true);p.getWorld().spawnParticle(Particle.CLOUD,p.getLocation().add(0,1,0),8,.3,.4,.3,.03);}
    }
    @EventHandler(ignoreCancelled=true,priority=EventPriority.HIGHEST)
    public void onHit(EntityDamageByEntityEvent e){
        Player p=e.getDamager() instanceof Player melee?melee:e.getDamager() instanceof Projectile a&&a.getShooter() instanceof Player shooter?shooter:null;
        if(p==null||e.getFinalDamage()<=0)return;
        if(e.getEntity() instanceof Player victim){
            boolean critical=gear.consumeCritical(e);
            if(visuals!=null){visuals.markCritical(e,critical);visuals.damage(p,victim,e.getFinalDamage(),critical);}
            return;
        }
        if(!(e.getEntity() instanceof Monster))return;
        SkillHit hit=new SkillHit(p.getUniqueId(),e.getEntity().getUniqueId());
        if(resolvingSkills.contains(hit))confirmedSkills.add(hit);
        if(creatures!=null)creatures.recordHit(p);
        State s=state(p);long now=System.currentTimeMillis();s.combo=now-s.lastHit>3500?1:s.combo+1;s.lastHit=now;
        Location loc=e.getEntity().getLocation().add(0,e.getEntity().getHeight()+.2,0);
        World w=loc.getWorld();
        if(w!=null)w.spawnParticle(Particle.CRIT,loc,4,.25,.15,.25,.05);
        if(visuals!=null)visuals.damage(p,e.getEntity(),e.getFinalDamage(),gear.consumeCritical(e));
        if(e.getFinalDamage()>0)progression.onHit(p,e.getFinalDamage(),s.combo);
        if(s.combo%5==0)p.sendMessage("§6"+s.combo+" COMBO! §f"+String.format(Locale.ROOT,"%.1f",e.getFinalDamage())+" 피해");
    }
    private boolean weapon(ItemStack item,Player p){
        if(item==null||!item.hasItemMeta())return false;
        String id=item.getItemMeta().getPersistentDataContainer().get(weaponKey,PersistentDataType.STRING);
        return job(p).name().equals(id);
    }
    private boolean drawingBow(Player player){
        if(player.isSneaking()||job(player)!=Job.ARCHER
                ||player.getInventory().getItemInMainHand().getType()!=Material.BOW)return false;
        return switch(player.getInventory().getItemInOffHand().getType()){
            case ARROW,SPECTRAL_ARROW,TIPPED_ARROW -> true;
            default -> false;
        };
    }

    @EventHandler
    public void onClick(PlayerInteractEvent e){
        if(e.isCancelled() && e.getAction()!=Action.RIGHT_CLICK_AIR)return;
        if(e.getHand()!=EquipmentSlot.HAND||!weapon(e.getItem(),e.getPlayer()))return;
        if(e.getAction()!=Action.RIGHT_CLICK_AIR&&e.getAction()!=Action.RIGHT_CLICK_BLOCK)return;
        if(drawingBow(e.getPlayer()))return;
        e.setCancelled(true);cast(e.getPlayer(),e.getPlayer().isSneaking()?1:0);
    }
    @EventHandler(ignoreCancelled=true)
    public void onEntityClick(PlayerInteractEntityEvent e){
        if(e.getHand()!=EquipmentSlot.HAND||!weapon(e.getPlayer().getInventory().getItemInMainHand(),e.getPlayer()))return;
        if(!(e.getRightClicked() instanceof Monster)||drawingBow(e.getPlayer()))return;
        e.setCancelled(true);cast(e.getPlayer(),e.getPlayer().isSneaking()?1:0);
    }
    @EventHandler(ignoreCancelled=true)
    public void onSwap(PlayerSwapHandItemsEvent e){
        if(!weapon(e.getPlayer().getInventory().getItemInMainHand(),e.getPlayer()))return;
        e.setCancelled(true);cast(e.getPlayer(),e.getPlayer().isSneaking()?3:2);
    }
    @Override public boolean onCommand(CommandSender sender,Command cmd,String label,String[] args){
        if(!(sender instanceof Player p)){sender.sendMessage("Use in game.");return true;}
        if(args.length==0){
            visuals.open(p,"main");return true;
        }
        if(args[0].equalsIgnoreCase("help")){
            p.sendMessage("§6◆ JSP-RPG §fLv."+level(p)+" | "+job(p).name+" | EXP "+xp(p));
            p.sendMessage("§e/rpg class warrior|mage|archer|assassin|paladin|necromancer|lancer|monk §7직업 선택 및 무기 지급");
            p.sendMessage("§e/rpg skill [1|2] §7스킬 | /rpg dodge §7회피");
            p.sendMessage("§7전용 무기: 우클릭 / Shift+우클릭 / F. 테스트 몹: /rpg mob [soldier|elite|boss]");
            p.sendMessage("§7솔로 던전은 Shift+Q 통합 메뉴의 ‘봉인 던전’에서 입장할 수 있습니다.");
            p.sendMessage("§e/rpg gear §7장비 공방 | /rpg stats §7장비 능력치");
            return true;
        }
        switch(args[0].toLowerCase(Locale.ROOT)){
            case "class" -> {
                if(args.length!=2){p.sendMessage("§e/rpg class warrior|mage|archer|assassin|paladin|necromancer|lancer|monk");return true;}
                Job j;
                try{j=Job.valueOf(args[1].toUpperCase(Locale.ROOT));}catch(IllegalArgumentException ex){p.sendMessage("§c잘못된 직업");return true;}
                if(j!=job(p)&&!canChangeBuild(p))return true;
                getConfig().set(path(p)+".class",j.name().toLowerCase(Locale.ROOT));dirty=true;flush();
                State s=state(p);s.castEpoch++;s.mana=Math.min(s.mana,j.max);giveWeapon(p);
                if(j==Job.ARCHER){
                    String key=path(p)+".onboarding.archer-arrows";
                    if(!getConfig().getBoolean(key,false)){
                        getConfig().set(key,true);
                        dungeon.inbox().deliver(p,new ItemStack(Material.ARROW,16));
                        p.saveData();
                        saveNow();
                        p.sendMessage("§a궁수 첫 보급 · 화살 16개");
                    }
                    p.sendMessage("§e보조 손에 화살을 들면 우클릭으로 조준하고 놓으면 발사합니다.");
                    p.sendMessage("§6화살 구매 · 마을 상인 또는 첫 사냥 보상 수령 후 Shift+Q → 모험가 길드");
                    p.sendMessage("§7화살을 가방으로 옮기면 우클릭은 관통 사격입니다. Shift+우클릭은 항상 화살 폭풍입니다.");
                }
                syncAmmo(p);
                p.sendMessage("§a"+j.name+" 선택! §f"+j.primary+" / "+j.secondary);
            }
            case "menu" -> visuals.open(p,"main");
            case "quests","journal" -> story.open(p,"main");
            case "dungeon","crypt" -> dungeon.open(p);
            case "inbox" -> {dungeon.inbox().claim(p);visuals.open(p,"main");}
            case "diagnose" -> {
                boolean protectedTown=town.isReadyTown(p.getWorld());
                p.sendMessage("§6[JSP] §f"+town.diagnostic());
                p.sendMessage("§f현재 월드: "+p.getWorld().getName()+" / 지역: "+regions.idAt(p.getLocation())+" / 모드: "+p.getGameMode()+" / 난이도: "+p.getWorld().getDifficulty());
                p.sendMessage(protectedTown?"§e전투 판정: 마을 안전지대 — 몬스터와 플레이어 피해가 차단됩니다.":"§a전투 판정: 마을 보호 차단 없음 — 실제 공격 가능 여부는 타겟과 게임모드도 확인하세요.");
                p.sendMessage("§f"+visuals.diagnostic(p));
                p.sendMessage("§7"+creatures.diagnostic(p));
                p.sendMessage("§7저장 보호: "+dataBackups.diagnostic());
            }
            case "town" -> {if(args.length==2&&args[1].equalsIgnoreCase("retry")){if(admin(p))town.retry(p);}else if(args.length==2&&args[1].equalsIgnoreCase("import")){if(admin(p))town.importMap(p);}else if(args.length==3&&args[1].equalsIgnoreCase("npc")){if(admin(p))town.place(p,args[2]);}else town.open(p,"guide");}
            case "region" -> {if(args.length==3&&args[1].equalsIgnoreCase("set")&&admin(p))regions.set(p,args[2]);else if(args.length==2)regions.travel(p,args[1]);else visuals.open(p,"world");}
            case "pack" -> visuals.sendPack(p);
            case "beast" -> {if(admin(p)){if(args.length==2)creatures.spawnTest(p,args[1]);else p.sendMessage("§e/rpg beast sprout|crab|hornbeast|treant");}}
            case "models" -> creatures.toggle(p);
            case "gear" -> gear.open(p);
            case "stats" -> gear.stats(p);
            case "loot" -> {if(admin(p))gear.testLoot(p);}
            case "sockettest" -> {if(Boolean.getBoolean("jsp.rpg.socket-smoke")&&admin(p))gear.testSocket(p);}
            case "skill" -> cast(p,args.length>1&&args[1].equals("3")?3:args.length>1&&args[1].equals("2")?1:0);
            case "ultimate" -> cast(p,3);
            case "talents" -> visuals.open(p,"skills");
            case "dodge" -> cast(p,2);
            case "kit" -> {if(admin(p))giveWeapon(p);}
            case "mob" -> {if(admin(p))spawn(p,args.length>1?args[1]:"soldier");}
            default -> p.sendMessage("§e/rpg");
        }return true;
    }
    private boolean admin(Player p){if(p.hasPermission("jsprpg.admin"))return true;p.sendMessage("§c관리자 전용");return false;}
    private void giveWeapon(Player p){
        Job j=job(p);
        for(ItemStack i:p.getInventory().getContents())if(weapon(i,p))return;
        for(ItemStack i:dungeon.inbox().pending(p))if(weapon(i,p))return;
        ItemStack item=new ItemStack(j.weapon);ItemMeta m=item.getItemMeta();
        m.setDisplayName("§b모험가의 "+switch(j){case WARRIOR->"검";case MAGE->"지팡이";case ARCHER->"활";case ASSASSIN->"단검";case PALADIN->"성검";case NECROMANCER->"영혼 지팡이";case LANCER->"창";case MONK->"권갑";});
        m.setLore(List.of("§7JSP-RPG 전용 무기",j==Job.ARCHER?"§f우클릭: 관통 사격 · 보조 손에 화살을 들면 일반 사격":"§f우클릭: "+j.primary,"§fShift+우클릭: "+j.secondary,"§fF: 회피","§fShift+F: 궁극기 (Lv.10)"));m.setUnbreakable(true);
        m.getPersistentDataContainer().set(weaponKey,PersistentDataType.STRING,j.name());item.setItemMeta(m);visuals.skin(item);
        dungeon.inbox().deliver(p,item);
    }
    private void spawn(Player p,String id){
        int type=switch(id.toLowerCase(Locale.ROOT)){case "soldier"->1;case "elite"->2;case "boss"->3;default->0;};
        if(type==0){p.sendMessage("§e/rpg mob soldier|elite|boss");return;}
        Location loc=p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(3));
        if(!loc.getBlock().isPassable()||!loc.clone().add(0,1,0).getBlock().isPassable()){p.sendMessage("§c앞에 공간을 확보해 주세요.");return;}
        Zombie z=p.getWorld().spawn(loc,Zombie.class);
        z.setAdult();z.setCustomName(type==3?"§4◆ Lv.12 폐허의 수호자":type==2?"§6Lv.7 저주받은 기사":"§cLv.3 타락한 병사");z.setCustomNameVisible(true);
        double hp=type==3?150:type==2?70:40;
        Objects.requireNonNull(z.getAttribute(Attribute.GENERIC_MAX_HEALTH)).setBaseValue(hp);z.setHealth(hp);
        Objects.requireNonNull(z.getAttribute(Attribute.GENERIC_ATTACK_DAMAGE)).setBaseValue(type==3?8:type==2?5:3);
        z.getPersistentDataContainer().set(mobKey,PersistentDataType.BYTE,(byte)type);
        if(type>=2){z.getEquipment().setItemInMainHand(new ItemStack(Material.IRON_SWORD));z.getEquipment().setItemInMainHandDropChance(0);}
    }
    boolean canChangeBuild(Player p){
        if(!p.isOnline()||p.isDead())return false;
        if(dungeon!=null&&dungeon.active(p)){
            p.sendMessage("§c던전 진행 중에는 직업·전직·스킬 빌드를 변경할 수 없습니다.");return false;
        }
        long combatWait=gearWaitSeconds(p);
        if(combatWait>0){
            p.sendMessage("§c전투 중 · 직업·전직·스킬 빌드 변경까지 "+combatWait+"초 남음");return false;
        }
        if(regions!=null&&regions.travelCooling(p)){
            p.sendMessage("§c전투 종료 후 10초 동안 직업·전직·스킬 빌드를 변경할 수 없습니다.");return false;
        }
        return true;
    }

    private boolean hasSkillWeapon(Player p){
        ItemStack hand=p.getInventory().getItemInMainHand();
        return weapon(hand,p)&&gear.usable(p,hand);
    }

    String skillSnapshot(Player p){
        State s=state(p);
        long now=System.currentTimeMillis();
        StringBuilder out=new StringBuilder("SK1|").append(s.mana).append('|').append(level(p))
            .append('|').append(hasSkillWeapon(p)?1:0);
        for(int i=0;i<4;i++){
            int duration=progression.skillCooldown(i);
            out.append('|').append(progression.skillCost(p,i)).append('|').append(duration)
                .append('|').append(Math.max(0,Math.min(duration,s.ready[i]-now)));
        }
        return out.toString();
    }

    boolean castFromClient(Player p,int slot){
        if(slot<0||slot>=4||!p.isOnline()||p.isDead()||p.getGameMode()==GameMode.SPECTATOR)return false;
        State s=state(p);
        long now=System.currentTimeMillis();
        if(now<s.nextSkillInput)return false;
        s.nextSkillInput=now+100;
        cast(p,slot);
        return true;
    }

    private boolean combatMode(Player p){return p.isOnline()&&!p.isDead()&&(p.getGameMode()==GameMode.SURVIVAL||p.getGameMode()==GameMode.ADVENTURE);}
    private void cast(Player p,int i){
        if(!combatMode(p))return;
        if(i!=2&&town!=null&&town.isReadyTown(p.getWorld())){p.sendMessage("§7안전지대에서는 공격 스킬을 사용할 수 없습니다.");return;}
        if(i!=2&&!hasSkillWeapon(p)){p.sendMessage("§c장비의 직업 또는 레벨 조건을 충족하지 못했습니다.");return;}
        State s=state(p);Job j=job(p);long now=System.currentTimeMillis();int cost=progression.skillCost(p,i);
        if(i==3&&level(p)<10){p.sendMessage("§c궁극기는 Lv.10에 해금됩니다.");return;}
        if(now<s.ready[i]){p.sendMessage("§c재사용 대기 "+((s.ready[i]-now+999)/1000)+"초");return;}
        if(s.mana<cost){p.sendMessage("§c마나 부족");return;}
        s.mana-=cost;s.ready[i]=now+progression.skillCooldown(i);
        if(i==2){
            Vector v=horizontalFacing(p);
            p.setVelocity(v.multiply(1.05).setY(.15));s.evadeUntil=now+450;
            p.getWorld().spawnParticle(Particle.CLOUD,p.getLocation(),18,.4,.2,.4,.08);p.playSound(p.getLocation(),Sound.ENTITY_PLAYER_ATTACK_SWEEP,1,1.6f);return;
        }
        double dmg=((i==0?7:i==1?12:28)+Math.min(level(p),100)*.45)*progression.skillMultiplier(p,i);
        if(i==3){ultimate(p,j,dmg);return;}
        SkillStyle style=SkillStyle.of(j.ordinal());
        int hits;
        if(i==0){
            Particle particle=switch(j){case WARRIOR->Particle.SWEEP_ATTACK;case MAGE->Particle.FLAME;case ARCHER,LANCER->Particle.CRIT;case ASSASSIN->Particle.SMOKE_NORMAL;case PALADIN->Particle.END_ROD;case NECROMANCER->Particle.SOUL_FIRE_FLAME;case MONK->Particle.CRIT_MAGIC;};
            if(style.primaryRay())hits=ray(p,style.primaryRange(),dmg+style.primaryBonus(),particle);
            else hits=arc(p,style.primaryRange(),dmg+style.primaryBonus(),particle);
            if(j==Job.PALADIN||j==Job.NECROMANCER)heal(p,2);
        }else{
            Particle particle=switch(j){case WARRIOR->Particle.CRIT;case MAGE->Particle.SNOWFLAKE;case ARCHER->Particle.CRIT_MAGIC;case ASSASSIN->Particle.SPELL_MOB;case PALADIN->Particle.END_ROD;case NECROMANCER->Particle.SOUL;case LANCER->Particle.SWEEP_ATTACK;case MONK->Particle.CLOUD;};
            Location center=style.secondaryOffset()>0?groundAim(p,style.secondaryOffset()):p.getLocation();
            List<Monster> targets=area(p,center,style.secondaryRadius(),dmg*style.secondaryMultiplier(),particle);
            hits=targets.size();
            Awakening bonus=progression.awakening(p);
            if(j==Job.PALADIN){heal(p,5);effect(p,org.bukkit.potion.PotionEffectType.DAMAGE_RESISTANCE,100,0);}
            if(j==Job.NECROMANCER)heal(p,4);
            if(j==Job.MONK)effect(p,org.bukkit.potion.PotionEffectType.SPEED,100,0);
            if(j==Job.MAGE||j==Job.ASSASSIN||j==Job.LANCER)for(Monster mob:targets)if(mob.isValid()&&!mob.isDead())mob.addPotionEffect(new org.bukkit.potion.PotionEffect(j==Job.ASSASSIN?org.bukkit.potion.PotionEffectType.WEAKNESS:org.bukkit.potion.PotionEffectType.SLOW,60,0));
            if(hits>0 && bonus!=null && combatMode(p))applyAwakening(p,s,bonus,targets);
        }
        p.playSound(p.getLocation(),skillSound(j),.8f,i==0?1:0.75f);
        reportHits(p,i==0?j.primary:j.secondary,hits);
    }
    private void applyAwakening(Player p,State s,Awakening bonus,List<Monster> targets){
        s.mana=bonus.applyResources(s.ready,s.mana,maxMana(p));
        if(bonus.health>0)heal(p,bonus.health);
        PotionEffectType type=switch(bonus.buff){
            case SPEED -> PotionEffectType.SPEED;
            case SLOW -> PotionEffectType.SLOW;
            case GLOW -> PotionEffectType.GLOWING;
            case WEAKNESS -> PotionEffectType.WEAKNESS;
            case REGEN -> PotionEffectType.REGENERATION;
            case RESIST -> PotionEffectType.DAMAGE_RESISTANCE;
            case NONE -> null;
        };
        if(type!=null){
            if(bonus.targetsEnemies()){
                for(Monster mob:targets){
                    if(mob.isValid()&&!mob.isDead())
                        mob.addPotionEffect(new org.bukkit.potion.PotionEffect(type,bonus.seconds*20,bonus.strength-1));
                }
            }else effect(p,type,bonus.seconds*20,bonus.strength-1);
        }
        p.spawnParticle(Particle.ENCHANTMENT_TABLE,p.getLocation().add(0,1,0),12,.35,.4,.35,.25);
        p.playSound(p.getLocation(),Sound.BLOCK_AMETHYST_BLOCK_CHIME,.55f,1.45f);
        p.sendMessage("§6[전직] "+bonus.name+" §f· "+bonus.description);
    }
    private void reportHits(Player p,String skill,int hits){
        p.sendMessage("§b"+skill+"! "+(hits>0?"§e"+hits+"마리 적중":"§7적중 없음"));
    }
    void recoverBetweenWaves(Player player){
        if(!combatMode(player))return;
        heal(player,2);State s=state(player);s.mana=Math.min(maxMana(player),s.mana+10);
        player.playSound(player.getLocation(),Sound.ENTITY_EXPERIENCE_ORB_PICKUP,.55f,1.3f);
    }
    private void heal(Player p,double amount){if(!combatMode(p))return;p.setHealth(Math.min(Objects.requireNonNull(p.getAttribute(Attribute.GENERIC_MAX_HEALTH)).getValue(),p.getHealth()+amount));}
    private void effect(Player p,org.bukkit.potion.PotionEffectType type,int ticks,int level){p.addPotionEffect(new org.bukkit.potion.PotionEffect(type,ticks,level));}
    private Sound skillSound(Job j){return switch(j){case MAGE->Sound.ENTITY_BLAZE_SHOOT;case ARCHER->Sound.ENTITY_ARROW_SHOOT;case PALADIN->Sound.BLOCK_AMETHYST_BLOCK_CHIME;case NECROMANCER->Sound.ENTITY_WITHER_AMBIENT;case ASSASSIN->Sound.ENTITY_PLAYER_ATTACK_SWEEP;case LANCER->Sound.ITEM_TRIDENT_THROW;case MONK->Sound.ENTITY_PLAYER_ATTACK_STRONG;default->Sound.ENTITY_PLAYER_ATTACK_SWEEP;};}
    private Location groundAim(Player p,double range){
        Location eye=p.getEyeLocation();Vector direction=horizontalFacing(p);
        var block=p.getWorld().rayTraceBlocks(eye,direction,range,FluidCollisionMode.NEVER,true);
        double distance=block==null?range:Math.max(0,eye.toVector().distance(block.getHitPosition())-.45);
        return p.getLocation().add(direction.multiply(distance));
    }
    private void ultimate(Player p,Job j,double dmg){
        Particle fx=switch(j){case WARRIOR->Particle.SWEEP_ATTACK;case MAGE->Particle.FLAME;case ARCHER->Particle.CRIT;case ASSASSIN->Particle.SMOKE_NORMAL;case PALADIN->Particle.END_ROD;case NECROMANCER->Particle.SOUL_FIRE_FLAME;case LANCER->Particle.ELECTRIC_SPARK;case MONK->Particle.CLOUD;};
        Location center=p.getLocation().clone();
        State castState=state(p);long epoch=++castState.castEpoch;
        p.sendTitle("§6"+progression.ultimate(p),"§f궁극기",5,25,10);
        p.getWorld().playSound(center,Sound.ENTITY_WITHER_SHOOT,.7f,.8f);
        if(j==Job.PALADIN){heal(p,10);effect(p,org.bukkit.potion.PotionEffectType.DAMAGE_RESISTANCE,160,1);}
        if(j==Job.NECROMANCER)heal(p,8);
        if(j==Job.ASSASSIN||j==Job.MONK)effect(p,org.bukkit.potion.PotionEffectType.SPEED,120,1);
        if(j==Job.ARCHER||j==Job.LANCER){reportHits(p,progression.ultimate(p),ray(p,20,dmg,fx));return;}
        for(int wave=1;wave<=3;wave++){
            final int n=wave;
            Bukkit.getScheduler().runTaskLater(this,()->{
                if(!combatMode(p)||states.get(p.getUniqueId())!=castState||castState.castEpoch!=epoch||!p.getWorld().equals(center.getWorld())||job(p)!=j||!hasSkillWeapon(p)||p.getLocation().distanceSquared(center)>64)return;
                double radius=n*2.2;
                for(int a=0;a<360;a+=9){double angle=Math.toRadians(a);Location l=center.clone().add(Math.cos(angle)*radius,.25,Math.sin(angle)*radius);p.getWorld().spawnParticle(fx,l,2,.12,.15,.12,.02);}
                p.getWorld().playSound(center,n==3?skillSound(j):Sound.BLOCK_NOTE_BLOCK_BASS,.55f,n==3?.7f:.75f+n*.2f);
                if(n==3){p.getWorld().spawnParticle(Particle.FLASH,center.clone().add(0,1,0),1);reportHits(p,progression.ultimate(p),area(p,center,6.6,dmg,fx).size());}
            },wave*5L);
        }
    }
    private boolean hitWithSkill(Player p,Monster mob,double damage){
        if(!combatMode(p)||!mob.isValid()||mob.isDead()||mob.getWorld()!=p.getWorld()||!Bestiary.belongs(this,mob,p))return false;
        SkillHit key=new SkillHit(p.getUniqueId(),mob.getUniqueId());
        if(!resolvingSkills.add(key))return false;
        try{mob.damage(damage,p);return confirmedSkills.contains(key);}
        finally{resolvingSkills.remove(key);confirmedSkills.remove(key);}
    }
    private int ray(Player p,double range,double damage,Particle particle){
        Location origin=p.getEyeLocation();
        Vector dir=origin.getDirection().normalize();
        var line=creatures.trace(p,range,.7,true);
        for(double d=.5;d<=line.length();d+=.5){
            Location point=origin.clone().add(dir.clone().multiply(d));
            p.getWorld().spawnParticle(particle,point,3,.15,.15,.15,.02);
            if(d%1==0)p.getWorld().spawnParticle(Particle.CRIT,point,1,.03,.03,.03,0);
        }
        int hits=0;
        for(Monster mob:line.hits())if(hitWithSkill(p,mob,damage))hits++;
        return hits;
    }
    private Vector horizontalFacing(Player p){double yaw=Math.toRadians(p.getLocation().getYaw());return new Vector(-Math.sin(yaw),0,Math.cos(yaw));}
    private int arc(Player p,double range,double damage,Particle particle){
        int hits=0;
        Location c=p.getLocation().add(0,1,0);Vector dir=horizontalFacing(p);
        // Match the visible arc to the actual hit cone and range.
        for(int a=-69;a<=69;a+=8){Vector v=dir.clone().rotateAroundY(Math.toRadians(a));p.getWorld().spawnParticle(particle,c.clone().add(v.clone().multiply(range)),1);p.getWorld().spawnParticle(particle,c.clone().add(v.multiply(range*.55)),1);}
        for(Entity e:p.getNearbyEntities(range,2,range))if(e instanceof Monster m&&p.hasLineOfSight(m)){
            Vector v=m.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
            if(v.lengthSquared()<=range*range&&(v.lengthSquared()<.01||v.normalize().dot(dir)>.35)&&hitWithSkill(p,m,damage))hits++;
        }
        return hits;
    }
    private List<Monster> area(Player p,Location center,double radius,double damage,Particle particle){
        List<Monster> targets=new ArrayList<>();
        for(int a=0;a<360;a+=10){double rad=Math.toRadians(a);Location loc=center.clone().add(Math.cos(rad)*radius,.15,Math.sin(rad)*radius);
            if(particle==Particle.SPELL_MOB)p.getWorld().spawnParticle(particle,loc,0,.2,.7,.2,1);
            else p.getWorld().spawnParticle(particle,loc,4,.2,.3,.2,.03);
        }
        for(Entity e:p.getWorld().getNearbyEntities(center,radius,3,radius))if(e instanceof Monster m&&m.isValid()&&!m.isDead()&&m.getLocation().distanceSquared(center)<=radius*radius&&p.hasLineOfSight(m)){if(hitWithSkill(p,m,damage))targets.add(m);}
        return targets;
    }
}

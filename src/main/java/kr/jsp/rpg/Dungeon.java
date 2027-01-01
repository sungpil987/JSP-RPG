package kr.jsp.rpg;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.boss.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/** A persistent solo dungeon world with crash-safe return points and isolated encounter cleanup. */
final class Dungeon implements Listener {
    private static final String WORLD = "jsp_dungeon";
    private static final int ROOM_WIDTH = 13, ROOM_GAP = 18;
    private final RpgPlugin plugin;
    private final NamespacedKey mobKey;
    private final NamespacedKey bossKey;
    private final Map<UUID, org.bukkit.scheduler.BukkitTask> bossTasks = new HashMap<>();
    private final Map<UUID, BossBar> bossBars = new HashMap<>();
    private final Map<UUID, Run> runs = new HashMap<>();
    private final Map<UUID, Location> returnPoints = new HashMap<>();
    private final Map<UUID, GameMode> returnModes = new HashMap<>();
    private final Map<UUID, UUID> dungeonMobs = new HashMap<>();
    private World world;
    private record Run(int slot, int wave, Location origin, boolean hard, String theme, long startedAt, DungeonLoot target) {}
    private static final class Menu implements InventoryHolder {
        Inventory inventory;
        public Inventory getInventory(){return inventory;}
    }
    private static final class ExchangeMenu implements InventoryHolder {
        final String selected;
        final boolean confirming, fullSet;
        boolean ready;
        ExchangeMenu(String selected,boolean confirming,boolean fullSet){
            this.selected=selected;
            this.confirming=confirming;
            this.fullSet=fullSet;
        }
        Inventory inventory;
        public Inventory getInventory(){return inventory;}
    }
    private final DungeonInbox inbox;
    Dungeon(RpgPlugin plugin){this.plugin=plugin;inbox=new DungeonInbox(plugin);mobKey=new NamespacedKey(plugin,"dungeon_mob");bossKey=new NamespacedKey(plugin,"dungeon_boss");}

    void start(){
        world=Bukkit.getWorld(WORLD);
        if(world==null){WorldCreator creator=new WorldCreator(WORLD);creator.environment(World.Environment.NORMAL);creator.generateStructures(false);world=Bukkit.createWorld(creator);}
        if(world!=null){world.setGameRule(GameRule.DO_MOB_SPAWNING,false);world.setDifficulty(Difficulty.NORMAL);build(0,"crypt");verifyLayout("crypt");if(Boolean.getBoolean("jsp.rpg.verify-dungeon-themes"))verifyAllThemesInTemporaryWorld();plugin.getLogger().info("Dedicated dungeon world and five chamber route generated.");}
    }
    void stop(){
        for(var task:bossTasks.values())task.cancel();
        bossTasks.clear();
        for(BossBar bar:bossBars.values())bar.removeAll();
        bossBars.clear();
        // Preserve pending return locations for next login.
    }
    DungeonInbox inbox(){return inbox;}
    boolean active(Player player){return runs.containsKey(player.getUniqueId());}
    private Player attackingPlayer(Entity source){return source instanceof Player player?player:source instanceof Projectile projectile&&projectile.getShooter() instanceof Player shooter?shooter:null;}
    private Entity sourceEntity(Entity source){return source instanceof Projectile projectile&&projectile.getShooter() instanceof Entity shooter?shooter:source;}
    @EventHandler(ignoreCancelled=true,priority=EventPriority.LOWEST) public void isolateDamage(EntityDamageByEntityEvent event){
        Entity source=sourceEntity(event.getDamager());
        UUID targetOwner=dungeonMobs.get(event.getEntity().getUniqueId());
        UUID sourceOwner=dungeonMobs.get(source.getUniqueId());
        Player attacker=attackingPlayer(event.getDamager());
        if(targetOwner!=null&&(attacker==null||!targetOwner.equals(attacker.getUniqueId()))){event.setCancelled(true);return;}
        if(sourceOwner!=null&&event.getEntity() instanceof Player victim&&!sourceOwner.equals(victim.getUniqueId()))event.setCancelled(true);
        if(attacker!=null&&event.getEntity() instanceof Player victim&&(active(attacker)||active(victim)))event.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true) public void isolateTarget(EntityTargetLivingEntityEvent event){
        UUID owner=dungeonMobs.get(event.getEntity().getUniqueId());
        if(owner!=null&&event.getTarget()!=null&&(!(event.getTarget() instanceof Player player)||!owner.equals(player.getUniqueId())))event.setCancelled(true);
        else if(owner==null&&event.getTarget() instanceof Player player&&active(player)&&event.getEntity().getWorld()==world)event.setCancelled(true);
    }
    private DungeonLoot target(Player player){
        return DungeonLoot.read(plugin.getConfig().getString(plugin.playerPath(player)+".dungeon.target"));
    }

    private String circuitPath(Player player,boolean hard){
        return plugin.playerPath(player)+".dungeon.circuit."+(hard?"hard":"normal");
    }
    private DungeonCircuit circuit(Player player,boolean hard){
        String key=circuitPath(player,hard);
        var config=plugin.getConfig();
        return new DungeonCircuit(hard,config.getInt(key+".mask"),config.getInt(key+".rounds"));
    }
    private ItemStack circuitIcon(DungeonCircuit route,boolean locked){
        List<String> lore=new ArrayList<>();
        lore.add("§7누적 완주 "+route.rounds()+"회 · 난이도별 별도 진행");
        for(String theme:DungeonObjective.THEMES)
            lore.add((route.cleared(theme)?"§a✔ ":"§7□ ")+themeTitle(theme));
        lore.add("§6완주 추가 보상 · "+route.gold()+" G · 강화 결정 "+route.shards()+"개");
        lore.add("§7세 테마 완료 시 자동 지급 · 순회 다시 시작");
        lore.add(locked?"§8도전 중에는 변경할 수 없습니다.":"§e클릭하여 "+themeTitle(route.next())+" 선택");
        return icon(Material.ENDER_EYE,"§b"+(route.hard()?"고난도":"일반")+" 던전 순회 "+route.count()+"/3",lore);
    }

    boolean canRoute(Player player){
        return !active(player)&&!plugin.getConfig().getBoolean(returnPath(player)+".pending");
    }
    void selectForHunt(Player player,String selected){
        if(!canRoute(player)||!DungeonObjective.THEMES.contains(selected))return;
        plugin.getConfig().set(plugin.playerPath(player)+".dungeon.theme",selected);
        plugin.changed();
        open(player);
    }
    void open(Player player){
        String selected=theme(player);
        Menu holder=new Menu();Inventory inv=Bukkit.createInventory(holder,27,"§8◆ §5"+themeTitle(selected));holder.inventory=inv;
        ItemStack pane=icon(Material.BLACK_STAINED_GLASS_PANE," ",List.of());for(int i=0;i<27;i++)inv.setItem(i,pane);
        Run run=runs.get(player.getUniqueId());
        boolean pending=run==null&&plugin.getConfig().getBoolean(returnPath(player)+".pending",false);
        String recordBase=plugin.playerPath(player)+".dungeon."+themeKey(selected);
        inv.setItem(11,icon(run==null?Material.IRON_DOOR:Material.REDSTONE_TORCH,
            run==null?"§5던전 입장":"§c진행 중인 도전",
            List.of("§7근접 2구역 · 원거리 1구역 · 보스 1종","§7전체 클리어: §f"+plugin.getConfig().getInt(recordBase+"-clears")+" §8| §c고난도: §f"+plugin.getConfig().getInt(recordBase+"-hard-clears"),"§7최단 기록 일반: §f"+formatRecord(plugin.getConfig().getLong(recordBase+"-best-normal")),"§7최단 기록 고난도: §f"+formatRecord(plugin.getConfig().getLong(recordBase+"-best-hard")),"§e클릭하여 "+(run==null?"시작":"현재 위치로 복귀"))));
        if(pending)inv.setItem(11,icon(Material.COMPASS,"§e저장된 귀환 위치 복구",List.of("§7이전 도전의 귀환이 완료되지 않았습니다.","§e클릭하여 복구를 다시 시도합니다.")));
        else if(run!=null)inv.setItem(11,icon(Material.REDSTONE_TORCH,"§c진행 중인 도전",List.of("§7"+themeTitle(run.theme())+" · "+(run.hard()?"고난도":"일반"),"§f구역 "+(run.wave()+1)+"/4","§7남은 적: §f"+dungeonMobs.values().stream().filter(player.getUniqueId()::equals).count(),"§7경과 시간: §f"+formatRecord(System.currentTimeMillis()-run.startedAt()),"§e클릭하여 현재 구역으로 복귀")));
        boolean hard=plugin.getConfig().getBoolean(plugin.playerPath(player)+".dungeon.hard",false);
        if(run==null&&!pending){
            int recommended=hard?12:selected.equals("ember")?10:selected.equals("grove")?8:5;
            var readiness=new ArrayList<String>();
            readiness.add("§7권장 레벨 "+recommended+" · 현재 "+plugin.playerLevel(player));
            readiness.add((plugin.playerLevel(player)>=recommended?"§a":"§e")+"레벨 "+(plugin.playerLevel(player)>=recommended?"충족":"낮음"));
            readiness.add(plugin.equipment().hasReadyWeapon(player)?"§a+1 이상 직업 무기 장착":"§e직업 무기 +1 강화 권장");
            readiness.add(player.getHealth()>=plugin.getMaxHealth(player)*.8?"§a체력 충분":"§e체력 회복 권장");
            readiness.add(plugin.mana(player)>=plugin.maxMana(player)*.8?"§a마나 충분":"§e마나 회복 권장");
            readiness.add("§7권장 사항이며 입장 제한은 아닙니다.");
            inv.setItem(9,icon(Material.SHIELD,"§6도전 준비 상태",readiness));
        }
        inv.setItem(13,icon(hard?Material.WITHER_SKELETON_SKULL:Material.IRON_INGOT,
            hard?"§c난이도: 고난도":"§a난이도: 일반",
            List.of(run==null?"§7클릭하여 난이도 변경":"§7진행 중인 도전에는 적용되지 않음",
                hard?"§7강한 적 · 경험치/재화 추가":"§7기본 난이도 · 첫 도전에 추천")));
        DungeonLoot loot=run==null?target(player):run.target();
        var protection=guarantee(player,run==null?hard:run.hard());
        var preview=DungeonLoot.Reward.of(protection.hard(),false);
        inv.setItem(4,icon(switch(loot){case WEAPON->Material.IRON_SWORD;case ARMOR->Material.IRON_CHESTPLATE;case ACCESSORY->Material.AMETHYST_SHARD;},
            "§6장비 보상 · "+loot.title,List.of(run==null?"§e클릭하여 보상 종류 변경":"§7입장할 때 선택한 보상",
                "§7클리어 시 선택한 종류에서 장비 1개 확정",
                protection.preview(),
                "§7"+protection.chances(),
                "§8난이도별 누적 · 전설 이상 획득 시 초기화",
                "§7경험치 "+preview.xp(),
                "§7장비 필요 레벨 5 · 골드 "+preview.gold()+" · 강화 결정 "+preview.shards(),
                "§7테마 첫 클리어 추가: 150 G · 강화 결정 3개")));
        var opener=BossAttack.plan(run==null?selected:run.theme(),run==null?hard:run.hard(),false,false,0);
        inv.setItem(2,icon(Material.WRITTEN_BOOK,"§6보스 공략 · "+opener.name(),
            List.of("§7첫 공격 · "+(opener.warningTicks()/20.0)+"초 전 경고",
                "§e"+opener.hint(),"§7빨간 바닥이 위험합니다. 초록 점은 안전 위치입니다.",
                "§c체력 50% 이하 · 공격 직후 연속 강타 주의")));
        inv.setItem(8,circuitIcon(circuit(player,run==null?hard:run.hard()),run!=null||pending));
        inv.setItem(6,inbox.icon(player));
        inv.setItem(15,icon(Material.OAK_DOOR,run==null&&!pending?"§7메뉴 닫기":"§e입장 전 위치로 귀환",List.of(pending?"§7저장된 귀환 위치로 다시 이동합니다.":run==null?"§7현재 도전 중인 던전이 없습니다.":"§c진행 중인 도전을 종료하고 복귀합니다.")));
        inv.setItem(22,icon(selected.equals("grove")?Material.MOSSY_STONE_BRICKS:selected.equals("ember")?Material.BLACKSTONE:Material.DEEPSLATE_BRICKS,
            "§d던전 테마: "+themeTitle(selected),List.of("§7클릭하여 테마 변경","§f침묵의 지하성 · 망각의 숲 · 잿불 요새","§7오늘 의뢰: §e"+plugin.story().dungeonQuestSummary(player,selected),"§8진행 중인 도전에는 적용되지 않음")));
        showThemeTrophies(inv,player);
        inv.setItem(23,icon(Material.SMITHING_TABLE,"§6봉인 증표 교환",List.of("§7테마 증표를 강화 결정으로 교환","§f증표 1개 → 강화 결정 4개","§7세 테마 완성 세트 → 강화 결정 18개")));
        inv.setItem(24,icon(Material.WRITABLE_BOOK,"§e길드 일일 던전 의뢰",List.of("§7테마별 던전 의뢰 확인/수락","§f"+themeTitle(selected)+" 의뢰로 이동")));
        player.openInventory(inv);
    }
    private void openExchange(Player player){
        ExchangeMenu holder=new ExchangeMenu(theme(player),false,false);
        Inventory inv=Bukkit.createInventory(holder,27,"§8◆ §6봉인 증표 교환");
        holder.inventory=inv;
        ItemStack pane=icon(Material.BLACK_STAINED_GLASS_PANE," ",List.of());
        for(int i=0;i<27;i++)inv.setItem(i,pane);
        String selected=theme(player);
        inv.setItem(4,icon(Material.ENCHANTED_BOOK,"§6봉인 증표 교환소",List.of("§7던전 완주로 얻은 증표를 사용합니다.","§e교환할 항목을 고른 뒤 비용을 확인하세요.")));
        inv.setItem(11,icon(Material.AMETHYST_SHARD,"§d테마 증표 1개 교환",List.of("§7현재 테마: §f"+themeTitle(selected),"§7보유: §f"+trophyCount(player,selected),"§7비용: 해당 테마 증표 1개","§a보상: 강화 결정 4개")));
        inv.setItem(15,icon(Material.NETHER_STAR,"§6세 테마 완성 세트 교환",List.of("§7침묵 석실 + 이끼 성소 + 잿불 요새","§7각 증표 1개씩 필요","§a보상: 강화 결정 18개")));
        inv.setItem(22,icon(Material.ARROW,"§e던전 메뉴로 돌아가기",List.of("§7증표 보유 현황 확인")));
        player.openInventory(inv);
    }
    private void previewExchange(Player player,String selected,boolean fullSet){
        ExchangeMenu holder=new ExchangeMenu(selected,true,fullSet);
        Inventory inv=Bukkit.createInventory(holder,27,"§8◆ §6증표 교환 확인");
        holder.inventory=inv;
        String[] ids={"crypt","grove","ember"};
        String[] crafts={"봉인 반지","이끼 목걸이","잿불 망토"};
        Material[] icons={Material.AMETHYST_SHARD,Material.MOSS_BLOCK,Material.MAGMA_CREAM};
        holder.ready=true;
        for(int i=0;i<ids.length;i++){
            if(!fullSet&&!ids[i].equals(selected))continue;
            int count=trophyCount(player,ids[i]);
            holder.ready&=count>0;
            inv.setItem(fullSet?3+i:4,icon(icons[i],"§e"+themeTitle(ids[i])+" 증표",List.of(
                count>0?"§f보유 "+count+" → "+(count-1):"§c1개 부족",
                "§7"+crafts[i]+" 제작에도 쓰입니다.")));
        }
        inv.setItem(13,icon(holder.ready?Material.LIME_DYE:Material.BARRIER,
            holder.ready?"§a교환 확정":"§c증표 부족",List.of(
                "§f강화 결정 +"+exchangeReward(fullSet)+"개",
                "§7가방에 들어가지 않으면 보상함으로 전달",
                holder.ready?"§c확정하면 되돌릴 수 없습니다.":"§7필요한 증표를 확인하세요.")));
        inv.setItem(22,icon(Material.ARROW,"§e취소하고 교환소로",List.of("§7증표를 사용하지 않습니다.")));
        player.openInventory(inv);
    }
    private int exchangeReward(boolean fullSet){return fullSet?18:4;}
    private NamespacedKey trophyKey(){return new NamespacedKey(plugin,"dungeon_trophy");}
    private int trophyCount(Player player,String theme){
        int count=0;
        for(ItemStack item:player.getInventory().getStorageContents()){
            if(item==null||!item.hasItemMeta())continue;
            if(theme.equals(item.getItemMeta().getPersistentDataContainer().get(trophyKey(),PersistentDataType.STRING)))count+=item.getAmount();
        }
        return count;
    }
    private boolean consumeTrophies(Player player,Map<String,Integer> costs){
        for(var cost:costs.entrySet())if(trophyCount(player,cost.getKey())<cost.getValue())return false;
        for(int slot=0;slot<36;slot++){
            ItemStack item=player.getInventory().getItem(slot);
            if(item==null||!item.hasItemMeta())continue;
            String id=item.getItemMeta().getPersistentDataContainer().get(trophyKey(),PersistentDataType.STRING);
            int remaining=costs.getOrDefault(id,0);
            if(remaining<=0)continue;
            int taken=Math.min(remaining,item.getAmount());
            costs.put(id,remaining-taken);
            if(taken==item.getAmount())player.getInventory().setItem(slot,null);
            else item.setAmount(item.getAmount()-taken);
        }
        return true;
    }
    private void exchange(Player player,String selected,boolean fullSet){
        Map<String,Integer> costs=new HashMap<>();
        if(fullSet){costs.put("crypt",1);costs.put("grove",1);costs.put("ember",1);}
        else costs.put(selected,1);
        int reward=exchangeReward(fullSet);
        if(!consumeTrophies(player,costs)){
            player.sendMessage(fullSet?"§c세 테마 증표가 각 1개씩 필요합니다.":"§c현재 테마 증표가 부족합니다.");
            return;
        }
        inbox.deliver(player,plugin.equipment().shards(reward));
        player.saveData();
        plugin.saveNow();
        player.updateInventory();
        player.playSound(player.getLocation(),Sound.BLOCK_SMITHING_TABLE_USE,.8f,1.1f);
        player.sendMessage("§a[길드 교환] §f증표를 강화 결정 "+reward+"개로 교환했습니다.");
        openExchange(player);
    }
    private void showThemeTrophies(Inventory inventory,Player player){
        String[] themes={"crypt","grove","ember"};
        Material[] icons={Material.AMETHYST_SHARD,Material.MOSS_BLOCK,Material.MAGMA_CREAM};
        String[] names={"침묵 석실 파편","이끼 성소 심장","잿불 요새 핵"};
        for(int i=0;i<themes.length;i++){
            int count=trophyCount(player,themes[i]);
            inventory.setItem(18+i,icon(icons[i],"§d"+names[i],List.of("§7보유 수량: §f"+count,"§8해당 테마 던전 클리어 증표")));
        }
    }
    private String theme(Player player){String value=plugin.getConfig().getString(plugin.playerPath(player)+".dungeon.theme","crypt");return List.of("crypt","grove","ember").contains(value)?value:"crypt";}
    private String themeTitle(String id){return switch(id){case "grove"->"망각의 숲 성소";case "ember"->"잿불 요새";default->"침묵의 지하성";};}
    private String themeKey(String id){return switch(id){case "grove"->"moss-sanctum";case "ember"->"ember-bastion";default->"silent-crypt";};}
    private String formatRecord(long millis){if(millis<=0)return "기록 없음";return String.format(Locale.ROOT,"%d:%02d",millis/60000,(millis/1000)%60);}
    private ItemStack icon(Material type,String title,List<String> lore){ItemStack item=new ItemStack(type);ItemMeta meta=item.getItemMeta();meta.setDisplayName(title);meta.setLore(lore);item.setItemMeta(meta);return item;}

    private int slot(Player player){
        int candidate=1+Math.floorMod(player.getUniqueId().hashCode(),4095);
        Set<Integer> occupied=new HashSet<>();for(Run run:runs.values())occupied.add(run.slot());
        while(occupied.contains(candidate))candidate=candidate==4095?1:candidate+1;
        return candidate;
    }
    private String returnPath(Player player){return plugin.playerPath(player)+".dungeon.return";}
    private void persistReturn(Player player,Location location,GameMode mode,int slot){
        String path=returnPath(player);plugin.getConfig().set(path+".pending",true);plugin.getConfig().set(path+".world",location.getWorld().getName());
        plugin.getConfig().set(path+".x",location.getX());plugin.getConfig().set(path+".y",location.getY());plugin.getConfig().set(path+".z",location.getZ());
        plugin.getConfig().set(path+".yaw",location.getYaw());plugin.getConfig().set(path+".pitch",location.getPitch());plugin.getConfig().set(path+".mode",mode.name());plugin.getConfig().set(path+".slot",slot);plugin.saveNow();
    }
    private void clearPersistedReturn(Player player){player.saveData();plugin.getConfig().set(returnPath(player),null);plugin.saveNow();}
    private Location room(int slot,int room){return new Location(world,slot*128+room*ROOM_GAP,80,0);}
    private void build(int slot,String theme){
        // Each theme uses the same isolated five-room footprint with its own block palette.
        Material[] floors=theme.equals("grove")
            ?new Material[]{Material.MOSSY_STONE_BRICKS,Material.MOSS_BLOCK,Material.ROOTED_DIRT,Material.MOSSY_COBBLESTONE,Material.MOSSY_STONE_BRICKS}
            :theme.equals("ember")
            ?new Material[]{Material.BLACKSTONE,Material.CRIMSON_PLANKS,Material.BASALT,Material.POLISHED_BLACKSTONE_BRICKS,Material.RED_NETHER_BRICKS}
            :new Material[]{Material.DEEPSLATE_BRICKS,Material.MOSSY_STONE_BRICKS,Material.CRACKED_DEEPSLATE_BRICKS,Material.DEEPSLATE_TILES,Material.POLISHED_BLACKSTONE_BRICKS};
        Material[] walls=theme.equals("grove")
            ?new Material[]{Material.MOSSY_COBBLESTONE,Material.MOSSY_STONE_BRICKS,Material.ROOTED_DIRT,Material.MOSSY_COBBLESTONE,Material.MOSSY_STONE_BRICKS}
            :theme.equals("ember")
            ?new Material[]{Material.BLACKSTONE,Material.NETHER_BRICKS,Material.BASALT,Material.POLISHED_BLACKSTONE_BRICKS,Material.RED_NETHER_BRICKS}
            :new Material[]{Material.DEEPSLATE_BRICKS,Material.MOSSY_STONE_BRICKS,Material.CRACKED_DEEPSLATE_BRICKS,Material.DEEPSLATE_TILES,Material.BLACKSTONE};
        Material[] trims=theme.equals("grove")
            ?new Material[]{Material.MOSSY_STONE_BRICKS,Material.MOSS_BLOCK,Material.MOSSY_COBBLESTONE,Material.MOSSY_STONE_BRICKS,Material.EMERALD_BLOCK}
            :theme.equals("ember")
            ?new Material[]{Material.POLISHED_BLACKSTONE_BRICKS,Material.NETHER_BRICKS,Material.MAGMA_BLOCK,Material.BLACKSTONE,Material.RED_NETHER_BRICKS}
            :new Material[]{Material.POLISHED_DEEPSLATE,Material.MOSSY_COBBLESTONE,Material.CHISELED_DEEPSLATE,Material.POLISHED_BLACKSTONE_BRICKS,Material.GILDED_BLACKSTONE};
        Material[] accents=theme.equals("grove")
            ?new Material[]{Material.GLOW_LICHEN,Material.SEA_LANTERN,Material.VERDANT_FROGLIGHT,Material.GLOW_LICHEN,Material.EMERALD_BLOCK}
            :theme.equals("ember")
            ?new Material[]{Material.SOUL_LANTERN,Material.CHAIN,Material.MAGMA_BLOCK,Material.SOUL_LANTERN,Material.CRYING_OBSIDIAN}
            :new Material[]{Material.SOUL_LANTERN,Material.GLOW_LICHEN,Material.CHAIN,Material.SOUL_LANTERN,Material.CRYING_OBSIDIAN};
        for(int r=0;r<5;r++){
            Location c=room(slot,r);int cx=c.getBlockX(),cz=c.getBlockZ();
            for(int x=-6;x<=6;x++)for(int z=-6;z<=6;z++){
                int edge=Math.max(Math.abs(x),Math.abs(z));
                Material tile=edge==5?trims[r]:floors[r];
                int radius=x*x+z*z;
                if(r==3&&radius>=12&&radius<=20)tile=trims[3];
                if(r==4&&edge==5)tile=trims[4];
                world.getBlockAt(cx+x,79,cz+z).setType(tile,false);
                for(int y=80;y<=84;y++){
                    boolean wall=Math.abs(x)==6||Math.abs(z)==6;
                    boolean doorway=r<4&&Math.abs(x)==6&&Math.abs(z)<=2&&y<=82;
                    if(wall&&!doorway)world.getBlockAt(cx+x,y,cz+z).setType(walls[r],false);
                    else if(y==84)world.getBlockAt(cx+x,y,cz+z).setType(Material.DEEPSLATE_TILE_SLAB,false);
                    else world.getBlockAt(cx+x,y,cz+z).setType(Material.AIR,false);
                }
            }
            // Corner pilasters and low lanterns give each chamber a readable silhouette without blocking combat lanes.
            for(int x:new int[]{-5,5})for(int z:new int[]{-5,5}){
                for(int y=80;y<=82;y++)world.getBlockAt(cx+x,y,cz+z).setType(r==4?Material.POLISHED_BLACKSTONE_BRICKS:trims[r],false);
                world.getBlockAt(cx+x,83,cz+z).setType(accents[r],false);
            }
            world.getBlockAt(cx,79,cz-4).setType(accents[4],false);
            if(r==3)for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++){
                int radius=x*x+z*z;
                if(radius>=12&&radius<=20)world.getBlockAt(cx+x,79,cz+z).setType(trims[3],false);
            }
            if(r<4){
                // Five-wide passage matches its corridor, with a raised keystone over the opening.
                for(int z=-2;z<=2;z++)world.getBlockAt(cx+6,83,cz+z).setType(z==0?Material.CHISELED_DEEPSLATE:Material.DEEPSLATE_BRICKS,false);
                for(int x=cx+7;x<=cx+ROOM_GAP-7;x++)for(int z=-2;z<=2;z++){
                    world.getBlockAt(x,79,cz+z).setType(Math.abs(z)==2?trims[r]:floors[r],false);
                    for(int y=80;y<=83;y++)world.getBlockAt(x,y,cz+z).setType(Math.abs(z)==2?walls[r]:Material.AIR,false);
                }
                for(int x=cx+7;x<=cx+ROOM_GAP-7;x++)world.getBlockAt(x,79,cz).setType(trims[r],false);
            }
        }
    }
    private void verifyLayout(String theme){
        Material firstFloor=switch(theme){case "grove"->Material.MOSSY_STONE_BRICKS;case "ember"->Material.BLACKSTONE;default->Material.DEEPSLATE_BRICKS;};
        Material firstWall=switch(theme){case "grove"->Material.MOSSY_COBBLESTONE;case "ember"->Material.BLACKSTONE;default->Material.DEEPSLATE_BRICKS;};
        Material bossRing=switch(theme){case "grove"->Material.MOSSY_STONE_BRICKS;case "ember"->Material.BLACKSTONE;default->Material.POLISHED_BLACKSTONE_BRICKS;};
        Material finalTrim=switch(theme){case "grove"->Material.EMERALD_BLOCK;case "ember"->Material.RED_NETHER_BRICKS;default->Material.GILDED_BLACKSTONE;};
        Location first=room(0,0),boss=room(0,3),finalRoom=room(0,4);
        boolean doorway=true,corridor=true;
        for(int roomIndex=0;roomIndex<4;roomIndex++){
            Location chamber=room(0,roomIndex);
            for(int z=-2;z<=2;z++)doorway&=world.getBlockAt(chamber.getBlockX()+6,80,chamber.getBlockZ()+z).getType()==Material.AIR;
            for(int x=chamber.getBlockX()+7;x<=chamber.getBlockX()+ROOM_GAP-7;x++){
                corridor&=world.getBlockAt(x,80,chamber.getBlockZ()).getType()==Material.AIR;
                corridor&=world.getBlockAt(x,79,chamber.getBlockZ()).getType()==bossRingFor(theme,roomIndex);
            }
        }
        boolean floor=world.getBlockAt(first.getBlockX(),79,first.getBlockZ()).getType()==firstFloor;
        boolean wall=world.getBlockAt(first.getBlockX()+6,81,first.getBlockZ()+5).getType()==firstWall;
        boolean bossTrim=world.getBlockAt(boss.getBlockX()+4,79,boss.getBlockZ()).getType()==bossRing;
        boolean finalRoomTrim=world.getBlockAt(finalRoom.getBlockX()+5,79,finalRoom.getBlockZ()).getType()==finalTrim;
        if(!doorway||!corridor||!floor||!wall||!bossTrim||!finalRoomTrim)throw new IllegalStateException("Dungeon chamber layout validation failed for theme "+theme+".");
        plugin.getLogger().info("Dungeon layout verified for "+theme+": five chambers, doors, passage, floor, walls, boss ring, and final-room trim.");
    }
    private Material bossRingFor(String theme,int roomIndex){
        return switch(theme){
            case "grove"->new Material[]{Material.MOSSY_STONE_BRICKS,Material.MOSS_BLOCK,Material.MOSSY_COBBLESTONE,Material.MOSSY_STONE_BRICKS,Material.EMERALD_BLOCK}[roomIndex];
            case "ember"->new Material[]{Material.POLISHED_BLACKSTONE_BRICKS,Material.NETHER_BRICKS,Material.MAGMA_BLOCK,Material.BLACKSTONE,Material.RED_NETHER_BRICKS}[roomIndex];
            default->new Material[]{Material.POLISHED_DEEPSLATE,Material.MOSSY_COBBLESTONE,Material.CHISELED_DEEPSLATE,Material.POLISHED_BLACKSTONE_BRICKS,Material.GILDED_BLACKSTONE}[roomIndex];
        };
    }
    private void verifyAllThemesInTemporaryWorld(){
        String name="jsp_rpg_theme_smoke";
        if(Bukkit.getWorld(name)!=null)throw new IllegalStateException("Refusing to overwrite existing dungeon theme validation world.");
        World production=world;
        World validation=Bukkit.createWorld(new WorldCreator(name).environment(World.Environment.NORMAL).generateStructures(false));
        if(validation==null)throw new IllegalStateException("Could not create isolated dungeon theme validation world.");
        try{
            world=validation;
            for(String theme:List.of("crypt","grove","ember")){build(0,theme);verifyLayout(theme);}
            plugin.getLogger().info("Dungeon theme runtime verified: crypt, grove, ember; five chambers and passages.");
        }finally{
            world=production;
            Bukkit.unloadWorld(validation,false);
        }
    }
    void enter(Player player){
        if(player.isDead()||!player.isOnline())return;
        if(player.getGameMode()!=GameMode.SURVIVAL&&player.getGameMode()!=GameMode.ADVENTURE){player.sendMessage("§c서바이벌 또는 모험 모드에서 도전하세요.");return;}
        if(world==null){player.sendMessage("§c던전 월드를 준비하지 못했습니다. 서버 로그를 확인해 주세요.");return;}
        Run active=runs.get(player.getUniqueId());if(active!=null){player.teleport(room(active.slot(),active.wave()));return;}
        if(plugin.getConfig().getBoolean(returnPath(player)+".pending",false)){
            player.sendMessage("§e[던전] 이전 도전의 귀환을 먼저 완료해 주세요.");
            recoverReturn(player);
            return;
        }
        int slot=slot(player);String selected=theme(player);cleanupSlot(slot);build(slot,selected);returnPoints.put(player.getUniqueId(),player.getLocation().clone());returnModes.put(player.getUniqueId(),player.getGameMode());persistReturn(player,player.getLocation(),player.getGameMode(),slot);
        player.setGameMode(GameMode.ADVENTURE);
        if(player.getGameMode()!=GameMode.ADVENTURE||!player.teleport(room(slot,0))||player.getWorld()!=world){
            player.sendMessage("§c[던전] 입장에 실패해 출발 위치로 돌아갑니다.");
            leave(player,true);
            return;
        }
        player.sendTitle("§5"+themeTitle(selected),"§7첫 번째 봉인이 풀립니다",10,45,10);
        player.sendMessage("§5[던전] §f웨이브의 모든 적을 쓰러뜨리면 다음 구역이 열립니다.");
        boolean hard=plugin.getConfig().getBoolean(plugin.playerPath(player)+".dungeon.hard",false);
        startWave(player,slot,0,hard,selected,System.currentTimeMillis(),target(player));
    }
    private void startWave(Player player,int slot,int wave,boolean hard,String theme,long startedAt,DungeonLoot target){
        if(!player.isOnline()||player.isDead()){leave(player,true);return;}
        Location center=room(slot,wave);runs.put(player.getUniqueId(),new Run(slot,wave,returnPoints.get(player.getUniqueId()),hard,theme,startedAt,target));
        int count=wave==0?3:wave==1?4:wave==2?2:1;
        Location entrance=center.clone().add(0,0,-3);
        if(!player.teleport(entrance)||player.getWorld()!=world||player.getLocation().distanceSquared(entrance)>4){
            player.sendMessage("§c[던전] 다음 방으로 이동할 수 없어 도전을 종료합니다.");
            leave(player,true);
            return;
        }
        String waveName=switch(wave){case 0->theme.equals("grove")?"§a숲의 포자병":theme.equals("ember")?"§6잿불 보병":"§c망각의 병사";case 1->theme.equals("grove")?"§2이끼 사냥꾼":theme.equals("ember")?"§c용암 파수병":"§6석실 파수병";case 2->theme.equals("grove")?"§b서리 궁수":theme.equals("ember")?"§6화염 투척병":"§b활 파수꾼";default->"§4"+themeTitle(theme)+" 수호자";};
        player.sendTitle(wave==3?"§4보스 출현":"§c구역 "+(wave+1),wave==3?"§7"+themeTitle(theme)+" 수호자":"§f"+waveName+" · "+count+"마리",5,35,10);
        // Spawn the complete wave before death events can advance the encounter.
        for(int i=0;i<count;i++){
            Location spawn=center.clone().add((i%2==0?1:-1)*(2+i%3),0,i%2==0?2:-1);
            boolean boss=wave==3;
            Monster mob;
            if(wave==2){
                mob=switch(theme){
                    case "grove"->{Stray ranged=world.spawn(spawn,Stray.class);ranged.setCustomName("§bLv.9 서리 궁수");yield ranged;}
                    case "ember"->{Blaze ranged=world.spawn(spawn,Blaze.class);ranged.setCustomName("§6Lv.9 화염 투척병");yield ranged;}
                    default->{Skeleton ranged=world.spawn(spawn,Skeleton.class);ranged.setCustomName("§bLv.9 활 파수꾼");yield ranged;}
                };
            }else if(boss){
                mob=switch(theme){
                    case "grove"->{Ravager guard=world.spawn(spawn,Ravager.class);guard.setCustomName("§2◆ 숲의 고대 수호자");yield guard;}
                    case "ember"->{Blaze guard=world.spawn(spawn,Blaze.class);guard.setCustomName("§6◆ 잿불 군주");yield guard;}
                    default->{WitherSkeleton guard=world.spawn(spawn,WitherSkeleton.class);guard.setCustomName("§4◆ Lv.12 봉인 수호자");yield guard;}
                };
            }else{
                mob=switch(theme){
                    case "grove"->{if(wave==1){CaveSpider hunter=world.spawn(spawn,CaveSpider.class);hunter.setCustomName("§2Lv.7 이끼 사냥꾼");yield hunter;}Husk guard=world.spawn(spawn,Husk.class);guard.setCustomName("§aLv.4 숲의 포자병");yield guard;}
                    case "ember"->{if(wave==1){WitherSkeleton guard=world.spawn(spawn,WitherSkeleton.class);guard.setCustomName("§cLv.7 용암 파수병");yield guard;}PigZombie guard=world.spawn(spawn,PigZombie.class);guard.setCustomName("§6Lv.4 잿불 보병");yield guard;}
                    default->{Zombie guard=world.spawn(spawn,Zombie.class);guard.setAdult();guard.setCustomName(wave==1?"§6Lv.7 석실 파수병":"§cLv.4 망각의 병사");yield guard;}
                };
            }
            Bestiary.mark(plugin,mob,theme+"_"+wave,player);
            mob.setPersistent(true);
            mob.setRemoveWhenFarAway(false);
            mob.setCustomNameVisible(true);
            double hp=(boss?180:wave==2?42:wave==1?55:35)*(hard?1.6:1.0);
            Objects.requireNonNull(mob.getAttribute(Attribute.GENERIC_MAX_HEALTH)).setBaseValue(hp);
            mob.setHealth(hp);
            Objects.requireNonNull(mob.getAttribute(Attribute.GENERIC_ATTACK_DAMAGE)).setBaseValue((boss?8:wave==2?4:wave==1?5:3)*(hard?1.35:1.0));
            mob.getPersistentDataContainer().set(mobKey,PersistentDataType.BYTE,(byte)1);
            if(boss)mob.getPersistentDataContainer().set(bossKey,PersistentDataType.BYTE,(byte)1);
            dungeonMobs.put(mob.getUniqueId(),player.getUniqueId());
            mob.getPersistentDataContainer().set(new NamespacedKey(plugin,"test_mob"),PersistentDataType.BYTE,(byte)(boss?3:wave==2?4:wave==1?2:1));
        }
        if(wave==3)startBossPattern(player,slot,hard);
    }
    private void stopBossPattern(UUID player){org.bukkit.scheduler.BukkitTask task=bossTasks.remove(player);if(task!=null)task.cancel();}
    private void updateBossBar(Player player,Monster boss){
        UUID id=player.getUniqueId();
        double max=Objects.requireNonNull(boss.getAttribute(Attribute.GENERIC_MAX_HEALTH)).getValue();
        double health=Math.max(0,Math.min(max,boss.getHealth()));
        boolean phaseTwo=health<=max*.5;
        BossBar bar=bossBars.computeIfAbsent(id,ignored->{BossBar created=Bukkit.createBossBar("",BarColor.PURPLE,BarStyle.SEGMENTED_10);created.addPlayer(player);return created;});
        bar.setColor(phaseTwo?BarColor.RED:BarColor.PURPLE);
        Run run=runs.get(id);String bossName=run==null?"봉인의 수호자":themeTitle(run.theme())+" 수호자";
        bar.setTitle("§5◆ "+bossName+" §f"+(phaseTwo?"2페이즈":"1페이즈")+" §c"+(int)Math.ceil(health)+" / "+(int)Math.ceil(max)+" HP");
        bar.setProgress(Math.max(0,Math.min(1,health/max)));
        bar.setVisible(true);
    }
    private void clearBossBar(UUID id){
        BossBar bar=bossBars.remove(id);
        if(bar!=null){bar.removeAll();bar.setVisible(false);}
    }
    private void startBossPattern(Player player,int slot,boolean hard){
        UUID id=player.getUniqueId();stopBossPattern(id);
        org.bukkit.scheduler.BukkitTask task=Bukkit.getScheduler().runTaskTimer(plugin,new Runnable(){
            private int cooldown=60,warning=0,cycle=0;
            private Location marked;
            private BossAttack attack;
            private boolean followupPending=false;
            @Override public void run(){
                Run active=runs.get(id);
                if(!player.isOnline()||player.isDead()||active==null||active.slot()!=slot||active.wave()!=3||player.getWorld()!=world){clearBossBar(id);stopBossPattern(id);return;}
                Monster boss=null;
                for(Entity entity:world.getNearbyEntities(room(slot,3),12,8,12))
                    if(entity instanceof Monster monster&&monster.isValid()&&!monster.isDead()
                        &&id.equals(dungeonMobs.get(monster.getUniqueId()))
                        &&monster.getPersistentDataContainer().has(bossKey,PersistentDataType.BYTE)){boss=monster;break;}
                if(boss==null){
                    clearBossBar(id);
                    stopBossPattern(id);
                    // A credited kill is processed on the next tick.
                    Bukkit.getScheduler().runTaskLater(plugin,()->{
                        if(runs.get(id)!=active||!player.isOnline()||player.isDead())return;
                        plugin.getLogger().warning("Missing dungeon boss in "+active.theme()+" slot "+slot);
                        player.sendMessage("§c[던전] 보스가 사라져 도전을 종료합니다. 순회 기록은 유지됩니다.");
                        leave(player,true);
                    },3L);
                    return;
                }
                // Refresh HP even between telegraphs. Freeze the danger geometry at cast start.
                updateBossBar(player,boss);
                double max=Objects.requireNonNull(boss.getAttribute(Attribute.GENERIC_MAX_HEALTH)).getValue();
                boolean phaseTwo=boss.getHealth()<=max*.5;
                if(cooldown>0){cooldown-=5;return;}
                if(attack==null){
                    attack=BossAttack.plan(active.theme(),hard,phaseTwo,followupPending,cycle);
                    marked=(attack.ring()?boss.getLocation():player.getLocation()).clone();
                    marked.setY(room(slot,3).getY());
                    warning=attack.warningTicks();
                    String cue=followupPending?"§4⚠ 연속 강타 · 이동하세요":"§c⚠ "+attack.name()+" · "+attack.hint();
                    player.sendTitle("",cue,0,warning,4);
                    if(attack.signature())player.sendMessage("§6[보스 예고] "+attack.name()+" · "+attack.hint());
                    player.playSound(player.getLocation(),Sound.ENTITY_WITHER_SHOOT,.8f,followupPending?1.65f:1.2f);
                    drawDanger(player,marked,attack,warning);
                    return;
                }
                warning-=5;
                if(warning>0&&warning%10==0)player.playSound(player.getLocation(),Sound.BLOCK_NOTE_BLOCK_HAT,.45f,warning<=10?1.8f:1.25f);
                drawDanger(player,marked,attack,warning);
                if(warning>0)return;
                Location position=player.getLocation();
                boolean inside=attack.hits(position.getX()-marked.getX(),position.getY()-marked.getY(),position.getZ()-marked.getZ());
                if(!attack.signature())player.spawnParticle(Particle.EXPLOSION_LARGE,marked.clone().add(0,.25,0),6,attack.outer()/2,.15,attack.outer()/2,.02);
                player.playSound(marked,Sound.ENTITY_GENERIC_EXPLODE,.9f,attack.phaseTwo()?.65f:.85f);
                if(inside){
                    double before=player.getHealth();player.damage(attack.damage(),boss);
                    if(player.getHealth()+.001<before)player.sendMessage("§c[보스] "+attack.name()+" · 피격");
                    else player.sendMessage("§a[보스] "+attack.name()+" · 방어 성공");
                }else player.sendMessage("§a[보스] "+attack.name()+" · 회피 성공");
                if(runs.get(id)!=active||player.isDead()){clearBossBar(id);stopBossPattern(id);return;}
                boolean chain=attack.phaseTwo()&&!followupPending;
                attack=null;
                if(chain){
                    followupPending=true;cooldown=0;
                    player.sendMessage("§4[보스] §c분노한 수호자가 연속 강타를 준비합니다!");
                }else{
                    followupPending=false;cycle++;cooldown=phaseTwo?65:80;
                }
            }
        },20L,5L);
        bossTasks.put(id,task);
    }
    private void drawDanger(Player player,Location marked,BossAttack attack,int ticks){
        Particle.DustOptions danger=new Particle.DustOptions(attack.phaseTwo()?Color.fromRGB(255,70,20):Color.RED,1.4f);
        Particle.DustOptions safe=new Particle.DustOptions(Color.fromRGB(70,225,125),1.1f);
        if(attack.signature()){
            // Sample the exact collision function. Clip markers at the chamber walls.
            Location center=room(runs.get(player.getUniqueId()).slot(),3);
            for(int i=-11;i<=11;i++)for(int j=-11;j<=11;j++){
                double x=i*.5,z=j*.5;
                double bx=marked.getX()+x-center.getX(),bz=marked.getZ()+z-center.getZ();
                if(bx<=-5||bx>=6||bz<=-5||bz>=6)continue;
                boolean hit=attack.hits(x,0,z);
                if(!hit&&(ticks==0||i%4!=0||j%4!=0))continue;
                if(hit&&i%2!=0&&j%2!=0)continue;
                Location point=marked.clone().add(x,.15,z);
                if(ticks==0){
                    if(i%2==0&&j%2==0)player.spawnParticle(Particle.CRIT,point,3,.06,.2,.06,.02);
                }else player.spawnParticle(Particle.REDSTONE,point,1,0,0,0,0,hit?danger:safe);
            }
            return;
        }
        for(int deg=0;deg<360;deg+=15){
            double angle=Math.toRadians(deg);
            player.spawnParticle(Particle.REDSTONE,marked.clone().add(Math.cos(angle)*attack.outer(),.12,Math.sin(angle)*attack.outer()),1,0,0,0,0,danger);
            if(attack.ring())player.spawnParticle(Particle.REDSTONE,marked.clone().add(Math.cos(angle)*attack.inner(),.12,Math.sin(angle)*attack.inner()),1,0,0,0,0,safe);
        }
        // Sparse interior marks show the actual unsafe region, including the annulus.
        double middle=(attack.inner()+attack.outer())/2;
        for(int deg=0;deg<360;deg+=45){
            double angle=Math.toRadians(deg);
            player.spawnParticle(Particle.REDSTONE,marked.clone().add(Math.cos(angle)*middle,.14,Math.sin(angle)*middle),1,0,0,0,0,danger);
        }
        if(!attack.ring())player.spawnParticle(Particle.REDSTONE,marked.clone().add(0,.15,0),2,0,0,0,0,danger);
    }
    void killed(Player killer,UUID mobId){
        Run run=runs.get(killer.getUniqueId());if(run==null)return;
        if(!dungeonMobs.remove(mobId,killer.getUniqueId()))return;
        // Count outstanding credited deaths, not just entities still visible in the room.
        // Several mobs can die before their deferred reward callbacks execute.
        long remaining=dungeonMobs.values().stream().filter(killer.getUniqueId()::equals).count();
        if(remaining>0){
            killer.sendActionBar("§c⚔ 구역 "+(run.wave()+1)+"/4 · 남은 적 "+remaining+" · "+formatRecord(System.currentTimeMillis()-run.startedAt()));
            return;
        }
        if(run.wave()<3){
            int next=run.wave()+1;
            if(!killer.isDead()&&killer.isOnline()){
                plugin.recoverBetweenWaves(killer);
                killer.sendMessage("§a[던전] §f구역을 정리했습니다. 체력 +2 / MP +10 (최대치 이내)");
            }
            killer.sendMessage("§a[던전] §f다음 구역으로 이동합니다.");
            for(int second=3;second>=1;second--){
                int count=second;long delay=(3L-second)*20L;
                Bukkit.getScheduler().runTaskLater(plugin,()->{
                    Run current=runs.get(killer.getUniqueId());
                    if(!killer.isOnline()||killer.isDead()||killer.getWorld()!=world||current==null||current.slot()!=run.slot()||current.wave()!=run.wave()||current.startedAt()!=run.startedAt())return;
                    killer.sendTitle("§5다음 구역", "§f"+count+"초", 0, 18, 2);
                    killer.playSound(killer.getLocation(),Sound.BLOCK_NOTE_BLOCK_HAT,.6f,1.4f);
                },delay);
            }
            Bukkit.getScheduler().runTaskLater(plugin,()->{
                Run current=runs.get(killer.getUniqueId());
                if(killer.isOnline()&&!killer.isDead()&&killer.getWorld()==world&&current!=null&&current.slot()==run.slot()&&current.wave()==run.wave()&&current.startedAt()==run.startedAt())
                    startWave(killer,run.slot(),next,run.hard(),run.theme(),run.startedAt(),run.target());
            },60L);
            return;
        }
        complete(killer);
    }
    private String guaranteePath(Player player, boolean hard) {
        return plugin.playerPath(player) + ".dungeon.misses." + (hard ? "hard" : "normal");
    }

    private DungeonLoot.Guarantee guarantee(Player player, boolean hard) {
        return new DungeonLoot.Guarantee(hard, plugin.getConfig().getInt(guaranteePath(player, hard)));
    }

    private void complete(Player player){
        stopBossPattern(player.getUniqueId());clearBossBar(player.getUniqueId());Run run=runs.remove(player.getUniqueId());if(run==null)return;
        cleanupSlot(run.slot());
        dungeonMobs.values().removeIf(player.getUniqueId()::equals);
        long elapsed=Math.max(1,System.currentTimeMillis()-run.startedAt());
        var config=plugin.getConfig();
        String base=plugin.playerPath(player)+".dungeon."+themeKey(run.theme());
        String recordPath=base+"-best-"+(run.hard()?"hard":"normal");
        long previous=config.getLong(recordPath);
        boolean record=previous<=0||elapsed<previous;
        int clears=config.getInt(base+"-clears");
        boolean first=clears==0&&config.getInt(base+"-hard-clears")==0
            &&config.getLong(base+"-best-normal")==0&&config.getLong(base+"-best-hard")==0;
        if(record)config.set(recordPath,elapsed);
        config.set(base+"-clears",(int)Math.min(Integer.MAX_VALUE,(long)clears+1));
        if(run.hard())config.set(base+"-hard-clears",(int)Math.min(Integer.MAX_VALUE,(long)config.getInt(base+"-hard-clears")+1));
        plugin.changed();
        plugin.story().dungeonClear(player,run.theme(),run.hard());
        leave(player,false);
        var result=circuit(player,run.hard()).clear(run.theme());
        var route=result.state();
        String routeKey=circuitPath(player,run.hard());
        config.set(routeKey+".mask",route.mask());
        config.set(routeKey+".rounds",route.rounds());
        var reward=result.addTo(DungeonLoot.Reward.of(run.hard(),first));
        plugin.awardExperience(player,reward.xp());
        plugin.equipment().awardGold(player,reward.gold());
        var protection=guarantee(player,run.hard());
        int rank=protection.awardRank(ThreadLocalRandom.current().nextInt(1000));
        ItemStack gear=plugin.equipment().dungeonGear(player,run.target(),rank);
        ItemStack trophy=themeTrophy(run.theme());
        var next=protection.after(rank);
        config.set(guaranteePath(player,run.hard()),next.misses());
        inbox.deliver(player,plugin.equipment().shards(reward.shards()),gear,trophy);
        player.sendMessage("§6[던전 장비] "+(rank>=4?"전설 이상 획득! ":"")+"§f다음 도전 · "+next.preview());
        player.sendMessage("§d[테마 보상] "+trophy.getItemMeta().getDisplayName()+" §f1개");
        player.saveData();plugin.saveNow();
        player.sendTitle("§6"+themeTitle(run.theme())+" 공략 완료","§f경험치 +"+reward.xp()+" · 골드 +"+reward.gold(),10,60,15);
        player.sendMessage("§a[보상] §f강화 결정 +"+reward.shards()+" · "+gear.getItemMeta().getDisplayName()
            +(first?" §e· 첫 클리어 추가 보상 포함":""));
        if(result.completed()){
            player.sendMessage("§6[순회 완주] "+route.rounds()+"회 · 위 보상에 "+route.gold()+" G와 강화 결정 "+route.shards()+"개 포함");
            player.sendMessage("§b새 순회가 시작됩니다. 세 테마를 원하는 순서로 공략하세요.");
        }else player.sendMessage("§b[던전 순회] "+route.count()+"/3 · "+(result.duplicate()?"이미 완료한 테마 · ":"")+"다음 추천 "+themeTitle(route.next()));
        player.sendMessage("§e클리어 시간 "+formatRecord(elapsed)+(record?" §6· 개인 기록 갱신!":""));
        player.playSound(player.getLocation(),Sound.UI_TOAST_CHALLENGE_COMPLETE,1,1);
    }
    private ItemStack themeTrophy(String theme){
        Material material=switch(theme){case "grove"->Material.MOSS_BLOCK;case "ember"->Material.MAGMA_CREAM;default->Material.AMETHYST_SHARD;};
        String name=switch(theme){case "grove"->"§a이끼 성소의 심장";case "ember"->"§6잿불 요새의 핵";default->"§5침묵하는 석실의 파편";};
        ItemStack trophy=new ItemStack(material);ItemMeta meta=trophy.getItemMeta();meta.setDisplayName(name);
        meta.setLore(List.of("§7던전 테마 공략 증표","§8기념품 · 버리지 않아도 됩니다"));
        meta.getPersistentDataContainer().set(new NamespacedKey(plugin,"dungeon_trophy"),PersistentDataType.STRING,theme);
        trophy.setItemMeta(meta);
        return trophy;
    }
    void leave(Player player,boolean failed){
        stopBossPattern(player.getUniqueId());clearBossBar(player.getUniqueId());Run run=runs.remove(player.getUniqueId());Location back=returnPoints.remove(player.getUniqueId());GameMode mode=returnModes.remove(player.getUniqueId());
        if(run!=null)cleanupSlot(run.slot());
        dungeonMobs.values().removeIf(player.getUniqueId()::equals);
        plugin.clearCombat(player);
        if(!player.isOnline()||player.isDead())return;
        if(back==null){recoverReturn(player);return;}
        GameMode previous=mode==null?GameMode.SURVIVAL:mode;
        if(!restoreDestination(player,back,previous)){
            player.sendMessage("§c[던전] 귀환을 완료하지 못했습니다. 재접속하면 다시 시도합니다.");
            return;
        }
        clearPersistedReturn(player);
        player.sendMessage(failed?"§e[던전] 도전을 종료하고 입장 전 위치로 복귀했습니다.":"§a[던전] 입장 전 위치로 복귀했습니다.");
    }
    @EventHandler public void click(InventoryClickEvent e){
        Object holder=e.getView().getTopInventory().getHolder();
        if(holder instanceof ExchangeMenu menu){
            e.setCancelled(true);
            if(!(e.getWhoClicked() instanceof Player player)||e.getRawSlot()<0||e.getRawSlot()>=27)return;
            int slot=e.getRawSlot();
            if(e.getClick()!=ClickType.LEFT)return;
            Bukkit.getScheduler().runTask(plugin,()->{
                if(!player.isOnline()||player.isDead()||player.getOpenInventory().getTopInventory().getHolder()!=holder)return;
                if(!menu.selected.equals(theme(player))){openExchange(player);return;}
                if(menu.confirming){
                    if(slot==22)openExchange(player);
                    else if(slot==13&&menu.ready)exchange(player,menu.selected,menu.fullSet);
                }else if(slot==11||slot==15)previewExchange(player,menu.selected,slot==15);
                else if(slot==22)open(player);
            });
            return;
        }
        if(!(holder instanceof Menu))return;
        e.setCancelled(true);if(!(e.getWhoClicked() instanceof Player player)||e.getRawSlot()<0||e.getRawSlot()>=27)return;int slot=e.getRawSlot();
        boolean trophiesOnly=slot==6&&e.getClick()==ClickType.RIGHT;
        if(!trophiesOnly&&e.getClick()!=ClickType.LEFT)return;
        Bukkit.getScheduler().runTask(plugin,() -> {
            if(!player.isOnline()||player.isDead()||player.getOpenInventory().getTopInventory().getHolder()!=holder)return;
            if(slot==6){
                inbox.claim(player,trophiesOnly);
                open(player);
                return;
            }
            if(slot==8){
                if(runs.containsKey(player.getUniqueId())||plugin.getConfig().getBoolean(returnPath(player)+".pending"))return;
                String base=plugin.playerPath(player)+".dungeon.";
                var route=circuit(player,plugin.getConfig().getBoolean(base+"hard"));
                plugin.getConfig().set(base+"theme",route.next());
                plugin.changed();
                open(player);
                return;
            }
            if(slot==4){
                if(runs.containsKey(player.getUniqueId()))return;
                plugin.getConfig().set(plugin.playerPath(player)+".dungeon.target",target(player).next().name());
                plugin.changed();
                open(player);
                return;
            }
            if(slot==11){player.closeInventory();enter(player);}else if(slot==13){if(runs.containsKey(player.getUniqueId())){player.sendMessage("§c진행 중인 도전의 난이도는 변경할 수 없습니다.");return;}String key=plugin.playerPath(player)+".dungeon.hard";boolean hard=!plugin.getConfig().getBoolean(key,false);plugin.getConfig().set(key,hard);plugin.changed();player.sendMessage(hard?"§c고난도로 설정했습니다.":"§a일반 난이도로 설정했습니다.");open(player);}else if(slot==15){player.closeInventory();leave(player,true);}else if(slot==23){openExchange(player);}else if(slot==24){player.closeInventory();plugin.story().open(player,"daily");}else if(slot==22){if(runs.containsKey(player.getUniqueId())){player.sendMessage("§c진행 중에는 테마를 바꿀 수 없습니다.");return;}String next=switch(theme(player)){case "crypt"->"grove";case "grove"->"ember";default->"crypt";};plugin.getConfig().set(plugin.playerPath(player)+".dungeon.theme",next);plugin.changed();open(player);}});}
    @EventHandler public void drag(InventoryDragEvent e){if(e.getView().getTopInventory().getHolder() instanceof Menu||e.getView().getTopInventory().getHolder() instanceof ExchangeMenu)e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void death(PlayerDeathEvent e){
        Player p=e.getEntity();UUID id=p.getUniqueId();
        stopBossPattern(id);clearBossBar(id);Run run=runs.remove(id);
        if(run==null)return;
        // A failed solo encounter costs the run, not the player's inventory.
        if(p.getWorld()==world){
            e.setKeepInventory(true);e.getDrops().clear();
            e.setKeepLevel(true);e.setDroppedExp(0);
        }
        cleanupSlot(run.slot());dungeonMobs.values().removeIf(id::equals);
    }
    @EventHandler(priority=EventPriority.MONITOR) public void uncreditedDeath(EntityDeathEvent e){
        UUID mob=e.getEntity().getUniqueId();UUID owner=dungeonMobs.get(mob);
        if(owner==null)return;
        Player killer=e.getEntity().getKiller();
        if(killer!=null&&owner.equals(killer.getUniqueId()))return;
        Run interrupted=runs.get(owner);
        if(interrupted==null){dungeonMobs.remove(mob);return;}
        Bukkit.getScheduler().runTask(plugin,()->{
            if(runs.get(owner)!=interrupted)return;
            Player player=Bukkit.getPlayer(owner);
            if(player!=null&&player.isOnline()){
                player.sendMessage("§c[던전] 정상적으로 처치되지 않은 적이 있어 도전을 종료합니다. 장비와 귀환 위치는 보존됩니다.");
                leave(player,true);
            }
        });
    }
    @EventHandler public void changedWorld(PlayerChangedWorldEvent e){
        Player player=e.getPlayer();Run active=runs.get(player.getUniqueId());
        if(active==null||player.getWorld()==world)return;
        Bukkit.getScheduler().runTask(plugin,()->{
            if(runs.get(player.getUniqueId())==active&&player.getWorld()!=world){
                player.sendMessage("§e[던전] 던전 밖으로 이동하여 도전을 종료합니다.");
                leave(player,true);
            }
        });
    }
    @EventHandler public void respawn(org.bukkit.event.player.PlayerRespawnEvent e){
        Player player=e.getPlayer();
        Location back=returnPoints.remove(player.getUniqueId());
        GameMode mode=returnModes.remove(player.getUniqueId());
        if(!plugin.getConfig().getBoolean(returnPath(player)+".pending",false))return;
        // The event can be overridden by another listener. Keep the saved destination
        // until the actual respawn and original game mode have both been confirmed.
        if(back!=null&&back.getWorld()!=null){
            e.setRespawnLocation(back);
            if(mode!=null)player.setGameMode(mode);
        }
        player.sendMessage("§c[던전] 쓰러져 도전이 종료되었습니다.");
        Bukkit.getScheduler().runTask(plugin,()->recoverReturn(player));
    }
    private void cleanupSlot(int slot){
        if(world==null)return;
        for(int roomIndex=0;roomIndex<5;roomIndex++){
            Location center=room(slot,roomIndex);
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
                int x=(center.getBlockX()>>4)+dx,z=(center.getBlockZ()>>4)+dz;
                if(world.isChunkGenerated(x,z))world.getChunkAt(x,z);
            }
            for(Entity entity:world.getNearbyEntities(center,15,10,15))if(entity instanceof Monster monster&&monster.getPersistentDataContainer().has(mobKey,PersistentDataType.BYTE)){
                dungeonMobs.remove(monster.getUniqueId());monster.remove();
            }
        }
    }
    private boolean restoreDestination(Player player,Location back,GameMode previous){
        // Cross-world respawn packets must already carry the original game mode.
        GameMode current=player.getGameMode();
        player.setGameMode(previous);
        if(player.getGameMode()!=previous)return false;
        if(player.teleport(back)&&player.getWorld()==back.getWorld()
                &&player.getLocation().distanceSquared(back)<=1&&player.getGameMode()==previous)return true;
        player.setGameMode(current);
        return false;
    }

    private void recoverReturn(Player player){
        String path=returnPath(player);
        if(!player.isOnline()||player.isDead()||runs.containsKey(player.getUniqueId())
                ||!plugin.getConfig().getBoolean(path+".pending",false))return;
        World destination=Bukkit.getWorld(plugin.getConfig().getString(path+".world","world"));
        if(destination==null){
            player.sendMessage("§c[던전] 이전 월드가 로드되면 다시 접속해 주세요. 귀환 위치는 저장되어 있습니다.");
            return;
        }
        Location back=new Location(destination,plugin.getConfig().getDouble(path+".x"),
            plugin.getConfig().getDouble(path+".y"),plugin.getConfig().getDouble(path+".z"),
            (float)plugin.getConfig().getDouble(path+".yaw"),(float)plugin.getConfig().getDouble(path+".pitch"));
        GameMode previous;
        try{previous=GameMode.valueOf(plugin.getConfig().getString(path+".mode","SURVIVAL"));}
        catch(IllegalArgumentException invalid){previous=GameMode.SURVIVAL;}
        boolean alreadyReturned=player.getWorld()==destination&&player.getLocation().distanceSquared(back)<=1
            &&player.getGameMode()==previous;
        if(!alreadyReturned&&!restoreDestination(player,back,previous)){
            player.sendMessage("§c[던전] 귀환 위치로 이동하지 못했습니다. 재접속하거나 던전 메뉴에서 다시 시도해 주세요.");
            return;
        }
        int slot=plugin.getConfig().getInt(path+".slot",-1);
        if(slot>0&&slot<=4095&&runs.values().stream().noneMatch(run->run.slot()==slot))cleanupSlot(slot);
        clearPersistedReturn(player);
        player.sendMessage("§e[던전] 중단된 도전을 종료하고 입장 전 위치로 복귀했습니다.");
    }

    @EventHandler public void join(PlayerJoinEvent event){
        Player player=event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin,()->inbox.remind(player),60L);
        if(plugin.getConfig().getBoolean(returnPath(player)+".pending",false)){
            player.sendMessage("§e[던전] 지난 도전의 출발 위치와 게임 모드를 복구합니다.");
            Bukkit.getScheduler().runTaskLater(plugin,()->recoverReturn(player),20L);
        }
    }
    @EventHandler public void quit(PlayerQuitEvent event){
        UUID id=event.getPlayer().getUniqueId();
        stopBossPattern(id);
        clearBossBar(id);
        Run run=runs.remove(id);
        returnPoints.remove(id);
        returnModes.remove(id);
        // The persisted destination stays available for the next login.
        if(run!=null)cleanupSlot(run.slot());
        dungeonMobs.values().removeIf(id::equals);
    }
}

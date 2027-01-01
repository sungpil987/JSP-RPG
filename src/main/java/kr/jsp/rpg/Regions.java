package kr.jsp.rpg;

import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Biome;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.map.*;

final class Regions implements Listener {
    private static final String FRONTIER="jsp_rpg_frontier";
    private record Zone(String id,String name,int level,int x,int z,int radius,int cap,String description){}
    private static final List<Zone> Z=List.of(
        new Zone("haven","은빛 쉼터",1,0,0,35,0,"안전 지역 · 모험의 시작"),
        new Zone("woods","안개 숲",1,120,0,45,5,"타락한 병사 · 초보 모험가 사냥터"),
        new Zone("ruins","황혼 폐허",5,300,80,55,6,"저주받은 기사 · 해골 궁수"),
        new Zone("abyss","잿빛 전장",12,480,-100,65,7,"폐허의 수호자 · 정예 몬스터"),
        new Zone("frost","서리 봉우리",15,-220,-150,70,7,"서리 망령 · 설산 정찰대"),
        new Zone("dunes","붉은 모래바다",18,-180,240,75,8,"모래 약탈자 · 고대 파수꾼"),
        new Zone("volcano","화염 분화구",22,650,170,80,8,"잿불 정령 · 화산 군주"));
    private final RpgPlugin p;
    private final FrontierKeepers keepers;
    private final NamespacedKey type,region;
    private final Map<UUID,String> current=new HashMap<>();
    private final Map<UUID,Long> lastCombat=new HashMap<>();
    private int tick;
    private final Map<String,MapView> atlasViews=new HashMap<>();
    private final Set<UUID> paintedAtlas=new HashSet<>();
    private final Set<String> protectedLandmarks=new HashSet<>();
    private World frontierWorld;
    Regions(RpgPlugin p,NamespacedKey type){this.p=p;this.type=type;keepers=new FrontierKeepers(p);region=new NamespacedKey(p,"region_mob");}
    private final FrontierShop shop=new FrontierShop();
    String contractJournal(Player player){return contracts.journal(p,player);}
    private final FrontierContracts contracts=new FrontierContracts();

    void contractKill(Player player,Monster mob){
        String id=mob.getPersistentDataContainer().get(region,PersistentDataType.STRING);
        if(frontierWorld==null||id==null||!lodges.installed(id)||player.getWorld()!=frontierWorld||mob.getWorld()!=frontierWorld
                ||!id.equals(idAt(mob.getLocation()))||!RuinGuardians.playing(player)||!available(player,id))return;
        contracts.kill(p,player,id);
    }

    private final FrontierLodges lodges=new FrontierLodges();
    String lodgePacket(Player player,String zone){return lodges.packet(player,zone);}
    private final FrontierTrails trails=new FrontierTrails();
    private final RuinGuardians guardians=new RuinGuardians();
    void stop(){guardians.stop();}
    void verifyGuardians(){guardians.verify(p,trails);}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void guardianDeath(EntityDeathEvent event){guardians.defeated(p,event.getEntity());}
    String navigation(Player player,String zone){return trails.navigation(p,player,zone);}
    String trailStatus(Player player){return trails.status(p,player,guardians);}
    void start(){
        ensureFrontier();
        installTrails(trails,lodges);
        installKeepers();
        Bukkit.getScheduler().runTaskTimer(p,guardians::tick,4L,4L);
        if(Boolean.getBoolean("jsp.rpg.verify-trails")&&frontierWorld!=null){
            installTrails(new FrontierTrails(),new FrontierLodges());
            installKeepers();
            int count=0;
            for(var entity:frontierWorld.getEntities())if(keepers.region(entity)!=null)count++;
            if(count!=3)throw new IllegalStateException("Expected three frontier keepers after reindex, found "+count);
            p.getLogger().info("Frontier keepers verified: 3 villagers after reindex");
        }
        Bukkit.getScheduler().runTaskTimer(p,this::update,40,40);
    }
    private void installKeepers(){
        for(String id:List.of("frost","dunes","volcano")){
            var counter=lodges.counter(id);
            if(counter!=null&&lodges.counter(counter))keepers.ensure(counter,id);
        }
    }
    private void installTrails(FrontierTrails trails,FrontierLodges lodges){
        if(frontierWorld==null||!p.getConfig().getBoolean("regions.frontier.landmarks-v1"))return;
        int base=Math.max(frontierWorld.getMinHeight()+32,frontierWorld.getSpawnLocation().getBlockY());
        for(String id:List.of("frost","dunes","volcano")){
            Zone zone=find(id);
            Location center=anchor(zone);
            if(center==null||center.getWorld()!=frontierWorld||center.getBlockX()!=zone.x||center.getBlockZ()!=zone.z)continue;
            if(frontierWorld.getBlockAt(zone.x+4,base+1,zone.z).getType()!=Material.LODESTONE)continue;
            trails.build(p,frontierWorld,id,zone.x,zone.z,(x,z)->ground(zone,x-zone.x,z-zone.z,base),this::protect);
            lodges.build(p,frontierWorld,id,zone.x,zone.z,(x,z)->ground(zone,x-zone.x,z-zone.z,base),this::protect);
        }
        trails.verify(p);
        lodges.report(p);
    }
    private void ensureFrontier(){
        for(Zone zone:Z){
            String name=p.getConfig().getString("regions."+zone.id+".world","");
            if(!name.isBlank()&&Bukkit.getWorld(name)==null
                    &&new java.io.File(Bukkit.getWorldContainer(),name+"/level.dat").isFile())
                Bukkit.createWorld(new WorldCreator(name));
        }
        if(!p.getConfig().getBoolean("regions.frontier.generate",true))return;
        String owner=p.getConfig().getString("regions.frontier.owner","");
        java.io.File folder=new java.io.File(Bukkit.getWorldContainer(),FRONTIER);
        if(!FrontierWorldPolicy.mayInitialize(folder.exists(),owner)){
            p.getLogger().warning("Frontier destination already exists without JSP-RPG ownership marker; preserving it and leaving new zones disabled.");
            return;
        }
        if(owner.equals("JSP-RPG")){
            frontierWorld=Bukkit.getWorld(FRONTIER);
            if(frontierWorld==null)frontierWorld=Bukkit.createWorld(new WorldCreator(FRONTIER).seed(51420261230L));
            if(frontierWorld==null){p.getLogger().severe("Could not load the JSP-RPG frontier world.");return;}
            if(!p.getConfig().getBoolean("regions.frontier.landmarks-v1",false))buildFrontier();
            else indexFrontierProtection();
            return;
        }
        frontierWorld=Bukkit.createWorld(new WorldCreator(FRONTIER).environment(World.Environment.NORMAL).generateStructures(false).seed(51420261230L));
        if(frontierWorld==null){p.getLogger().severe("Could not create the isolated JSP-RPG frontier world.");return;}
        frontierWorld.setSpawnLocation(0,80,0);
        p.getConfig().set("regions.frontier.owner","JSP-RPG");p.saveConfig();
        buildFrontier();
    }
    private void buildFrontier(){
        try{
            buildFrontierRegion(find("frost"),Biome.SNOWY_PLAINS,Material.POLISHED_DEEPSLATE,Material.PACKED_ICE,Material.AMETHYST_BLOCK,Material.SOUL_LANTERN);
            buildFrontierRegion(find("dunes"),Biome.DESERT,Material.SMOOTH_SANDSTONE,Material.CUT_SANDSTONE,Material.RED_SANDSTONE,Material.LANTERN);
            buildFrontierRegion(find("volcano"),Biome.BADLANDS,Material.POLISHED_BLACKSTONE_BRICKS,Material.BASALT,Material.CRYING_OBSIDIAN,Material.SOUL_LANTERN);
            p.getConfig().set("regions.frontier.landmarks-v1",true);p.saveConfig();
            p.getLogger().info("JSP-RPG frontier world verified: frost shrine, dune gate, and volcanic waystone built in a separate world.");
        }catch(RuntimeException error){
            p.getLogger().log(java.util.logging.Level.SEVERE,"Frontier landmark generation failed; existing worlds were not touched.",error);
            frontierWorld=null;
        }
    }
    private int ground(Zone zone,int dx,int dz,int baseY){
        double wave=Math.sin((dx+zone.x)*.11)*1.25+Math.cos((dz-zone.z)*.09)*1.35+Math.sin((dx+dz)*.045)*1.1;
        int dunes=zone.id.equals("dunes")?(int)Math.round(Math.abs(Math.sin(dx*.07)+Math.cos(dz*.055))*1.6):0;
        return baseY+(int)Math.round(wave)+(zone.id.equals("volcano")?(int)Math.max(0,3-Math.abs(wave)):0)+dunes;
    }
    private void shapeFrontierTerrain(Zone zone,Biome biome,int baseY){
        Material sub=zone.id.equals("frost")?Material.STONE:zone.id.equals("dunes")?Material.SANDSTONE:Material.NETHERRACK;
        int radius=56;
        for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
            double distance=Math.hypot(dx,dz);if(distance>radius)continue;
            int target=ground(zone,dx,dz,baseY);
            int x=zone.x+dx,z=zone.z+dz;
            int oldTop=frontierWorld.getHighestBlockYAt(x,z,HeightMap.MOTION_BLOCKING_NO_LEAVES);
            int start=Math.max(frontierWorld.getMinHeight()+1,Math.min(oldTop,target)-4);
            for(int y=start;y<target;y++)frontierWorld.getBlockAt(x,y,z).setType(sub,false);
            Material top=zone.id.equals("frost")?Material.SNOW_BLOCK:zone.id.equals("dunes")?Material.SAND:(Math.floorMod(x*31+z*17,7)==0?Material.BLACKSTONE:Material.BASALT);
            if(zone.id.equals("frost")&&Math.floorMod(x*13+z*7,37)==0)top=Material.PACKED_ICE;
            if(zone.id.equals("volcano")&&Math.floorMod(x*19-z*11,43)==0)top=Material.MAGMA_BLOCK;
            frontierWorld.getBlockAt(x,target,z).setType(top,false);
            // Initial generation only. Clear overhanging leaf canopies above the lodge envelope.
            int clearance=Math.abs(dx)<=6&&dz>=-47&&dz<=-32?15:8;
            for(int y=target+1;y<=Math.max(target+clearance,oldTop+1);y++)frontierWorld.getBlockAt(x,y,z).setType(Material.AIR,false);
        }
    }
    private void buildFrontierRegion(Zone zone,Biome biome,Material floor,Material trim,Material accent,Material light){
        if(zone==null||frontierWorld==null)throw new IllegalStateException("Frontier zone or world missing");
        int cx=zone.x,cz=zone.z;
        int chunkMinX=(cx-64)>>4,chunkMaxX=(cx+64)>>4,chunkMinZ=(cz-64)>>4,chunkMaxZ=(cz+64)>>4;
        for(int x=chunkMinX;x<=chunkMaxX;x++)for(int z=chunkMinZ;z<=chunkMaxZ;z++)frontierWorld.getChunkAt(x,z);
        for(int x=cx-64;x<=cx+64;x++)for(int z=cz-64;z<=cz+64;z++)if((x-cx)*(x-cx)+(z-cz)*(z-cz)<=64*64)frontierWorld.setBiome(x,z,biome);
        int baseY=Math.max(frontierWorld.getMinHeight()+32,frontierWorld.getSpawnLocation().getBlockY());
        shapeFrontierTerrain(zone,biome,baseY);
        for(int dx=-8;dx<=8;dx++)for(int dz=-8;dz<=8;dz++){
            int edge=Math.max(Math.abs(dx),Math.abs(dz));
            Material tile=edge==8?trim:dx==0||dz==0?accent:floor;
            frontierWorld.getBlockAt(cx+dx,baseY,cz+dz).setType(tile,false);
            for(int y=baseY+1;y<=baseY+10;y++)frontierWorld.getBlockAt(cx+dx,y,cz+dz).setType(Material.AIR,false);
        }
        for(int dx:new int[]{-6,6})for(int dz:new int[]{-6,6}){
            for(int dy=1;dy<=5;dy++)frontierWorld.getBlockAt(cx+dx,baseY+dy,cz+dz).setType(dy==5?light:trim,false);
            frontierWorld.getBlockAt(cx+dx,baseY+6,cz+dz).setType(light,false);
        }
        for(int dx=-4;dx<=4;dx++){
            frontierWorld.getBlockAt(cx+dx,baseY+6,cz-6).setType(trim,false);
            if(Math.abs(dx)==4)frontierWorld.getBlockAt(cx+dx,baseY+7,cz-6).setType(accent,false);
        }
        frontierWorld.getBlockAt(cx+4,baseY+1,cz).setType(Material.LODESTONE,false);
        frontierWorld.getBlockAt(cx+4,baseY+2,cz).setType(light,false);
        frontierWorld.getBlockAt(cx+4,baseY+3,cz).setType(accent,false);
        frontierWorld.getBlockAt(cx,baseY,cz).setType(floor,false);
        frontierWorld.getBlockAt(cx,baseY+1,cz).setType(Material.AIR,false);
        frontierWorld.getBlockAt(cx,baseY+2,cz).setType(Material.AIR,false);
        if(frontierWorld.getBlockAt(cx+4,baseY+1,cz).getType()!=Material.LODESTONE||frontierWorld.getBlockAt(cx,baseY,cz).getType()!=floor)
            throw new IllegalStateException("Frontier landmark block verification failed: "+zone.id);
        indexFrontierLandmark(zone,baseY);
    }
    private void indexFrontierProtection(){
        if(frontierWorld==null)return;
        for(String id:List.of("frost","dunes","volcano"))indexFrontierLandmark(find(id),Math.max(frontierWorld.getMinHeight()+32,frontierWorld.getSpawnLocation().getBlockY()));
    }
    private void indexFrontierLandmark(Zone zone,int baseY){
        if(zone==null||frontierWorld==null)return;
        int cx=zone.x,cz=zone.z;
        for(int dx=-8;dx<=8;dx++)for(int dz=-8;dz<=8;dz++)protect(frontierWorld.getBlockAt(cx+dx,baseY,cz+dz));
        for(int dx:new int[]{-6,6})for(int dz:new int[]{-6,6})for(int dy=1;dy<=6;dy++)protect(frontierWorld.getBlockAt(cx+dx,baseY+dy,cz+dz));
        for(int dx=-4;dx<=4;dx++)for(int dy=6;dy<=7;dy++)protect(frontierWorld.getBlockAt(cx+dx,baseY+dy,cz-6));
        protect(frontierWorld.getBlockAt(cx+4,baseY+1,cz));
    }
    private String blockKey(org.bukkit.block.Block block){return block.getWorld().getName()+":"+block.getX()+":"+block.getY()+":"+block.getZ();}
    private void protect(org.bukkit.block.Block block){protectedLandmarks.add(blockKey(block));}
    @EventHandler(ignoreCancelled=true,priority=EventPriority.HIGHEST) public void protectLandmark(BlockBreakEvent event){
        if(protectedLandmarks.contains(blockKey(event.getBlock()))){event.setCancelled(true);event.getPlayer().sendMessage("§7대륙 탐험 구조물은 파괴할 수 없습니다.");}
    }
    @EventHandler(ignoreCancelled=true,priority=EventPriority.HIGHEST) public void activateWaystone(PlayerInteractEvent event){
        if(event.getAction()!=Action.RIGHT_CLICK_BLOCK||event.getClickedBlock()==null||event.getHand()!=org.bukkit.inventory.EquipmentSlot.HAND)return;
        org.bukkit.block.Block block=event.getClickedBlock();
        if(block.getWorld()!=frontierWorld||!protectedLandmarks.contains(blockKey(block)))return;
        Player player=event.getPlayer();
        if(lodges.counter(block)){
            event.setCancelled(true);
            String id=idAt(block.getLocation());
            if(canTrade(player,block,id))shop.open(p,player,block,id);
            return;
        }
        if(lodges.heart(block)){
            event.setCancelled(true);
            if(!RuinGuardians.playing(player)||!available(player,idAt(block.getLocation()))
                    ||player.isDead()||player.getWorld()!=block.getWorld()||block.getLocation().add(.5,.5,.5).distanceSquared(player.getLocation())>25)return;
            if(travelCooling(player)){player.sendMessage("§c전투 종료 10초 후 휴식할 수 있습니다.");return;}
            if(player.isSneaking())contracts.interact(p,player,idAt(block.getLocation()));
            else p.restAtLodge(player);
            return;
        }
        if(player.isSneaking()&&player.getInventory().getItemInMainHand().getType().isAir()){
            String zone=idAt(player.getLocation());
            if(!available(player,zone)||!RuinGuardians.playing(player))return;
            if(block.getType()==Material.LODESTONE){
                event.setCancelled(true);
                guardians.exchange(p,player,zone);
                return;
            }
            FrontierTrails.Site site=trails.floor(block,zone);
            if(site==null)return;
            event.setCancelled(true);
            if(!trails.found(p,player,site)){player.sendMessage("§7유적 중심에 다가가 탐사 기록을 먼저 남기세요.");return;}
            guardians.challenge(p,player,site,trails.center(site));
            return;
        }
        if(block.getType()!=Material.LODESTONE)return;
        event.setCancelled(true);
        event.getPlayer().playSound(block.getLocation(),Sound.BLOCK_BEACON_ACTIVATE,.65f,1.3f);
        event.getPlayer().sendMessage("§6대륙 웨이스톤 §7· 발견한 지역을 선택해 이동하세요.");
        if(p.visuals()!=null)p.visuals().open(event.getPlayer(),"world");
    }
    private boolean canTrade(Player player,org.bukkit.block.Block counter,String id){
        return lodges.counter(counter)&&!player.isDead()&&player.getWorld()==counter.getWorld()
            &&RuinGuardians.playing(player)&&available(player,id)&&!travelCooling(player)
            &&counter.getLocation().add(.5,.5,.5).distanceSquared(player.getLocation())<=25;
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void interactKeeper(PlayerInteractEntityEvent event){
        String id=keepers.region(event.getRightClicked());
        if(id==null)return;
        event.setCancelled(true);
        Player player=event.getPlayer();
        var counter=lodges.counter(id);
        if(event.getHand()!=org.bukkit.inventory.EquipmentSlot.HAND||counter==null
                ||event.getRightClicked().getWorld()!=counter.getWorld())return;
        if(!canTrade(player,counter,id)){
            player.sendMessage("§7권역 해금과 전투 종료 후 거점 서비스를 이용할 수 있습니다.");
            return;
        }
        keepers.open(player,counter,id);
    }
    @EventHandler(ignoreCancelled=true)
    public void protectKeeper(EntityTransformEvent event){
        if(keepers.region(event.getEntity())!=null)event.setCancelled(true);
    }
    @EventHandler public void keeperMenu(org.bukkit.event.inventory.InventoryClickEvent event){
        if(!(event.getView().getTopInventory().getHolder() instanceof FrontierKeepers.Menu menu))return;
        event.setCancelled(true);
        if(!(event.getWhoClicked() instanceof Player player)||!event.isLeftClick()||event.isShiftClick())return;
        int slot=event.getRawSlot();
        if(slot!=11&&slot!=13&&slot!=15)return;
        Bukkit.getScheduler().runTask(p,()->{
            if(player.getOpenInventory().getTopInventory()!=menu.inventory)return;
            if(!canTrade(player,menu.counter,menu.region)){
                player.closeInventory();
                player.sendMessage("§c거점 가까이에서 전투 종료 후 이용하세요.");
                return;
            }
            if(slot==15)shop.open(p,player,menu.counter,menu.region);
            else{
                player.closeInventory();
                if(slot==11)contracts.interact(p,player,menu.region);
                else p.restAtLodge(player);
            }
        });
    }
    @EventHandler public void lodgePurchase(org.bukkit.event.inventory.InventoryClickEvent event){
        if(!(event.getView().getTopInventory().getHolder() instanceof FrontierShop.View view))return;
        event.setCancelled(true);
        if(!(event.getWhoClicked() instanceof Player player)||!event.isLeftClick()||event.isShiftClick())return;
        if(!canTrade(player,view.counter,view.region)){player.sendMessage("§c거점 가까이에서 전투 종료 후 이용하세요.");return;}
        shop.purchase(p,player,view,event.getRawSlot());
    }
    @EventHandler public void lodgeDrag(org.bukkit.event.inventory.InventoryDragEvent event){
        var holder=event.getView().getTopInventory().getHolder();
        if(holder instanceof FrontierShop.View||holder instanceof FrontierKeepers.Menu)event.setCancelled(true);
    }
    private Zone find(String id){return Z.stream().filter(z->z.id.equalsIgnoreCase(id)).findFirst().orElse(null);}
    private Location anchor(Zone z){
        var cfg=p.getConfig();String key="regions."+z.id;
        boolean frontier=z.id.equals("frost")||z.id.equals("dunes")||z.id.equals("volcano");
        World world=cfg.contains(key+".world")?Bukkit.getWorld(cfg.getString(key+".world")):frontier?frontierWorld:Bukkit.getWorld("world");
        if(world==null&&!frontier&&!Bukkit.getWorlds().isEmpty()&&!cfg.contains(key+".world"))world=Bukkit.getWorlds().get(0);
        if(world==null)return null;
        Location base=world.getSpawnLocation();
        return new Location(world,cfg.getDouble(key+".x",base.getX()+z.x),cfg.getDouble(key+".y",base.getY()),cfg.getDouble(key+".z",base.getZ()+z.z));
    }
    private Zone at(Location l){
        if(p.town()!=null&&p.town().isReadyTown(l.getWorld()))return Z.get(0);
        for(Zone z:Z){Location a=anchor(z);if(a!=null&&a.getWorld().equals(l.getWorld())&&Math.hypot(a.getX()-l.getX(),a.getZ()-l.getZ())<=z.radius)return z;}return null;
    }
    String idAt(Location l){Zone z=at(l);return z==null?"wild":z.id;}
    private Location safe(World w,int x,int z,boolean load){
        if(!load&&!w.isChunkLoaded(x>>4,z>>4))return null;
        int y=w.getHighestBlockYAt(x,z,HeightMap.MOTION_BLOCKING_NO_LEAVES);
        if(y<=w.getMinHeight()||y+2>=w.getMaxHeight())return null;
        var floor=w.getBlockAt(x,y,z);var feet=w.getBlockAt(x,y+1,z);var head=w.getBlockAt(x,y+2,z);
        if(!floor.getType().isSolid()||floor.isLiquid()||floor.getType()==Material.MAGMA_BLOCK||floor.getType()==Material.CACTUS||!feet.isPassable()||!head.isPassable()||feet.isLiquid()||head.isLiquid())return null;
        return new Location(w,x+.5,y+1,z+.5);
    }
    private boolean discovered(Player player,String id){
        return p.getConfig().getBoolean(p.playerPath(player)+".regions.discovered."+id,false);
    }
    int discoveredCount(Player player){return (int)Z.stream().filter(z->discovered(player,z.id)).count();}
    boolean clientDiscovered(Player player,String id){return discovered(player,id);}
    int requiredLevel(String id){Zone z=find(id);return z==null?Integer.MAX_VALUE:z.level;}
    boolean available(Player player,String id){
        Zone z=find(id);if(z==null||p.playerLevel(player)<z.level)return false;
        if(p.story()!=null&&!p.story().regionUnlocked(player,z.id))return false;
        return z.id.equals("haven")?p.town()!=null&&p.town().arrival()!=null:anchor(z)!=null;
    }
    boolean travelCooling(Player player){return System.currentTimeMillis()-lastCombat.getOrDefault(player.getUniqueId(),0L)<10000;}

    private void discover(Player player,Zone zone){
        if(discovered(player,zone.id))return;
        p.getConfig().set(p.playerPath(player)+".regions.discovered."+zone.id,true);
        p.changed();p.awardExperience(player,75);
        player.sendMessage("§b✦ 새 지역 발견: §f"+zone.name+" §7· 탐험 경험치 +75");
        player.playSound(player.getLocation(),Sound.UI_TOAST_CHALLENGE_COMPLETE,.55f,1.6f);
    }
    void set(Player player,String id){
        Zone z=find(id);if(z==null){player.sendMessage("§c지역: haven, woods, ruins, abyss");return;}
        Location l=player.getLocation();String key="regions."+z.id;
        p.getConfig().set(key+".world",l.getWorld().getName());p.getConfig().set(key+".x",l.getX());p.getConfig().set(key+".y",l.getY());p.getConfig().set(key+".z",l.getZ());p.changed();
        player.sendMessage("§a"+z.name+" 중심 좌표 저장 완료");
    }
    void travel(Player player,String id){
        Zone z=find(id);if(z==null){player.sendMessage("§c알 수 없는 지역");return;}
        if(p.playerLevel(player)<z.level){player.sendMessage("§c필요 레벨: "+z.level);return;}
        if(p.story()!=null&&!p.story().regionUnlocked(player,z.id)){player.sendMessage("§c메인 스토리를 진행하면 이동할 수 있습니다.");return;}
        if(System.currentTimeMillis()-lastCombat.getOrDefault(player.getUniqueId(),0L)<10000){player.sendMessage("§c전투 후 10초 동안 이동할 수 없습니다.");return;}
        if(z.id.equals("haven")){if(p.town()!=null&&p.town().arrival()!=null){if(player.teleport(p.town().arrival()))player.sendTitle("§6은빛 쉼터","§7모험가의 마을",10,45,15);}else player.sendMessage("§c마을 맵 미설치 또는 가져오기 실패. /rpg diagnose 확인. 사냥터는 이용 가능합니다.");return;}
        Location a=anchor(z);if(a==null){player.sendMessage("§c지역 월드가 로드되지 않았습니다.");return;}
        Location dest=null;
        // Search only around the configured center; never create or overwrite terrain.
        for(int radius=0;radius<=24&&dest==null;radius+=4){
            int[][] offsets={{radius,0},{-radius,0},{0,radius},{0,-radius},{radius,radius},{-radius,-radius}};
            for(int[] o:offsets){dest=safe(a.getWorld(),a.getBlockX()+o[0],a.getBlockZ()+o[1],true);if(dest!=null)break;}
        }
        if(dest==null){player.sendMessage("§c안전한 이동 지점이 없습니다. 관리자 /rpg region set "+id);return;}
        if(player.teleport(dest)){player.sendTitle("§6"+z.name,"§7"+z.description,10,45,15);player.playSound(player.getLocation(),Sound.BLOCK_PORTAL_TRAVEL,.35f,1.4f);}
    }
    String idAt(int slot){
        return switch(slot){case 32->"haven";case 22->"woods";case 25->"ruins";case 42->"abyss";case 12->"frost";case 47->"dunes";case 16->"volcano";default->null;};
    }
    private ItemStack atlas(Player player){
        String key=player.getWorld().getName();
        MapView view=atlasViews.computeIfAbsent(key,name->{
            MapView created=Bukkit.createMap(player.getWorld());
            for(MapRenderer renderer:new ArrayList<>(created.getRenderers()))created.removeRenderer(renderer);
            created.setScale(MapView.Scale.CLOSEST);created.setTrackingPosition(false);created.setUnlimitedTracking(false);created.setLocked(true);
            created.addRenderer(new AtlasRenderer());return created;
        });
        ItemStack item=new ItemStack(Material.FILLED_MAP);MapMeta meta=(MapMeta)item.getItemMeta();meta.setMapView(view);meta.setDisplayName("§b대륙 지도");item.setItemMeta(meta);return item;
    }
    private java.awt.Color rgb(int value){return new java.awt.Color(value);}
    private void ellipse(MapCanvas canvas,int cx,int cy,int rx,int ry,java.awt.Color color){
        for(int y=Math.max(0,cy-ry);y<=Math.min(127,cy+ry);y++)for(int x=Math.max(0,cx-rx);x<=Math.min(127,cx+rx);x++){
            double dx=(x-cx)/(double)rx,dy=(y-cy)/(double)ry;if(dx*dx+dy*dy<=1)canvas.setPixelColor(x,y,color);
        }
    }
    private void polygon(MapCanvas canvas,int[][] points,java.awt.Color color){
        int minX=127,maxX=0,minY=127,maxY=0;
        for(int[] point:points){minX=Math.min(minX,point[0]);maxX=Math.max(maxX,point[0]);minY=Math.min(minY,point[1]);maxY=Math.max(maxY,point[1]);}
        for(int y=minY;y<=maxY;y++)for(int x=minX;x<=maxX;x++){
            boolean inside=false;
            for(int i=0,j=points.length-1;i<points.length;j=i++){
                int[] a=points[i],b=points[j];
                if((a[1]>y)!=(b[1]>y)&&x<(b[0]-a[0])*(y-a[1])/(double)(b[1]-a[1])+a[0])inside=!inside;
            }
            if(inside)canvas.setPixelColor(x,y,color);
        }
    }
    private void path(MapCanvas c,int x0,int y0,int x1,int y1,java.awt.Color color){
        int dx=Math.abs(x1-x0),sx=x0<x1?1:-1,dy=-Math.abs(y1-y0),sy=y0<y1?1:-1,err=dx+dy;
        while(true){ellipse(c,x0,y0,1,1,color);if(x0==x1&&y0==y1)break;int twice=2*err;if(twice>=dy){err+=dy;x0+=sx;}if(twice<=dx){err+=dx;y0+=sy;}}
    }
    private final class AtlasRenderer extends MapRenderer {
        AtlasRenderer(){super(true);}
        @Override public void render(MapView view,MapCanvas canvas,Player player){
            if(!paintedAtlas.add(player.getUniqueId()))return;
            java.awt.Color sea=rgb(0x2561ad),deep=rgb(0x174586),land=rgb(0x62834d),forest=rgb(0x285f3e),snow=rgb(0xd9e5e8),sand=rgb(0xd5bd79),lava=rgb(0x774d42),road=rgb(0xd6b75e);
            for(int y=0;y<128;y++)for(int x=0;x<128;x++)canvas.setPixelColor(x,y,sea);
            int[][] mainland={{15,43},{24,24},{41,18},{55,24},{67,14},{81,20},{94,14},{107,28},{112,45},{105,56},{113,72},{102,91},{91,104},{75,111},{63,101},{48,112},{37,99},{27,90},{19,74},{12,59}};
            polygon(canvas,mainland,land);
            ellipse(canvas,48,46,20,19,forest);ellipse(canvas,75,47,18,21,forest);ellipse(canvas,64,70,21,16,forest);ellipse(canvas,94,74,9,12,forest);
            ellipse(canvas,29,34,15,16,snow);ellipse(canvas,35,91,16,12,sand);ellipse(canvas,97,35,9,13,lava);
            // Rivers and overland routes visually connect the active travel regions.
            path(canvas,31,36,58,55,rgb(0x4b94c6));path(canvas,58,55,76,50,rgb(0x4b94c6));
            path(canvas,76,50,89,74,road);path(canvas,58,55,62,76,road);path(canvas,62,76,42,94,road);
            path(canvas,62,76,30,34,road);path(canvas,42,94,35,91,road);path(canvas,76,50,97,35,road);
            int[] xs={62,58,76,89,30,35,97},ys={76,55,50,74,34,91,35};
            for(int i=0;i<xs.length;i++){ellipse(canvas,xs[i],ys[i],4,4,rgb(0xf4d76b));ellipse(canvas,xs[i],ys[i],2,2,rgb(0x563d27));}
        }
    }
    private ItemStack tile(Material material,String name){
        ItemStack item=new ItemStack(material);ItemMeta meta=item.getItemMeta();meta.setDisplayName(name);item.setItemMeta(meta);return item;
    }
    void fill(Inventory inv,Player player){
        for(int slot=0;slot<54;slot++)inv.setItem(slot,tile(Material.BLUE_STAINED_GLASS_PANE,"§9바다"));
        int[] forest={19,20,21,22,23,28,29,30,31,32,33,34,37,38,39,40,41,43};
        int[] snow={10,11,12,13,18,19,20};
        int[] desert={37,38,39,46,47};
        int[] volcanic={16,17,25,26,34,35};
        for(int slot:forest)inv.setItem(slot,tile(Material.GREEN_STAINED_GLASS_PANE,"§2대륙 · 숲"));
        for(int slot:snow)inv.setItem(slot,tile(Material.WHITE_STAINED_GLASS_PANE,"§f설원"));
        for(int slot:desert)inv.setItem(slot,tile(Material.YELLOW_STAINED_GLASS_PANE,"§e사막"));
        for(int slot:volcanic)inv.setItem(slot,tile(Material.RED_STAINED_GLASS_PANE,"§c화산"));
        // Gold route markers tie the existing travel destinations into one readable continent.
        for(int slot:new int[]{21,30,31,33,40,41})inv.setItem(slot,tile(Material.YELLOW_STAINED_GLASS_PANE,"§6대륙 길"));
        int[] positions={32,22,25,42,12,47,16};
        for(int a=0;a<Z.size();a++){
            Zone z=Z.get(a);int slot=positions[a];
            boolean unlocked=available(player,z.id);
            Material icon=switch(z.id){case "haven"->Material.OAK_DOOR;case "woods"->Material.OAK_SAPLING;case "ruins"->Material.COBWEB;default->Material.WITHER_SKELETON_SKULL;};
            ItemStack item=new ItemStack(icon);ItemMeta meta=item.getItemMeta();
            meta.setDisplayName((unlocked?"§6":"§8")+"✦ "+z.name);
            meta.setLore(List.of("§7"+z.description,"§f필요 레벨 "+z.level,discovered(player,z.id)?"§b✦ 발견 기록 있음":"§8미발견","§7"+(unlocked?"클릭하여 이동":z.id.equals("haven")?"마을 설치 확인 필요":"스토리 또는 레벨 미해금"),"§7전투 후 10초 이동 제한"));
            item.setItemMeta(meta);inv.setItem(slot,item);
        }
        String current=Z.stream().filter(z->z.id.equals(idAt(player.getLocation()))).map(Zone::name).findFirst().orElse("미탐험 지역");
        long found=Z.stream().filter(z->discovered(player,z.id)).count();
        ItemStack map=atlas(player);
        ItemMeta mapMeta=map.getItemMeta();
        mapMeta.setLore(List.of("§f현재 위치: "+current,"§b발견한 지역: "+found+" / "+Z.size(),"§7첫 발견은 탐험 경험치 +75"));
        map.setItemMeta(mapMeta);inv.setItem(4,map);
        inv.setItem(49,tile(Material.ARROW,"§e메뉴로 돌아가기"));
    }
    private void mapFuture(Inventory inv,int slot,Material icon,String name,String subtitle){
        ItemStack item=new ItemStack(icon);ItemMeta meta=item.getItemMeta();
        meta.setDisplayName("§8"+name);meta.setLore(List.of("§7"+subtitle,"§8지역 맵과 콘텐츠 제작 예정"));
        item.setItemMeta(meta);inv.setItem(slot,item);
    }
    @EventHandler(ignoreCancelled=true,priority=EventPriority.HIGHEST) public void protect(EntityDamageByEntityEvent e){
        Player target=e.getEntity() instanceof Player pl?pl:null;
        Player attacker=e.getDamager() instanceof Player pl?pl:e.getDamager() instanceof Projectile pr&&pr.getShooter() instanceof Player shooter?shooter:null;
        if(attacker!=null&&e.getEntity() instanceof Monster mob&&!Bestiary.belongs(p,mob,attacker)){
            e.setCancelled(true);
            return;
        }
        Zone t=target==null?null:at(target.getLocation()),a=attacker==null?null:at(attacker.getLocation());
        if(p.town()!=null&&((target!=null&&p.town().isReadyTown(target.getWorld()))||(attacker!=null&&p.town().isReadyTown(attacker.getWorld())))){e.setCancelled(true);return;}
        long now=System.currentTimeMillis();if(target!=null)lastCombat.put(target.getUniqueId(),now);if(attacker!=null)lastCombat.put(attacker.getUniqueId(),now);
    }
    @EventHandler public void quit(PlayerQuitEvent e){current.remove(e.getPlayer().getUniqueId());lastCombat.remove(e.getPlayer().getUniqueId());paintedAtlas.remove(e.getPlayer().getUniqueId());}
    private void update(){
        tick++;
        Set<String> active=new HashSet<>();
        for(Player player:Bukkit.getOnlinePlayers()){
            Zone z=at(player.getLocation());String id=z==null?"wild":z.id;String previous=current.put(player.getUniqueId(),id);
            if(!id.equals(previous)&&z!=null){player.sendTitle("§6"+z.name,"§7"+z.description,10,40,10);discover(player,z);}
            if(p.story()!=null&&z!=null)p.story().visit(player,z.id);
            if(z!=null&&player.getWorld()==frontierWorld&&available(player,id))
                trails.visit(p,player,id,!id.equals(previous));
            if(z!=null&&z.cap>0&&p.playerLevel(player)>=z.level&&player.getGameMode()==GameMode.SURVIVAL&&tick%3==0&&active.add(z.id))spawnNear(player,z);
        }
    }
    private void spawnNear(Player player,Zone z){
        Location a=anchor(z);if(a==null)return;
        long count=a.getWorld().getNearbyEntities(player.getLocation(),48,35,48).stream().filter(e->z.id.equals(e.getPersistentDataContainer().get(region,PersistentDataType.STRING))).count();
        if(count>=z.cap)return;
        Random random=new Random();Location l=player.getLocation();
        for(int tries=0;tries<12;tries++){
            double theta=random.nextDouble()*Math.PI*2;int dist=12+random.nextInt(12);
            int x=l.getBlockX()+(int)(Math.cos(theta)*dist),zz=l.getBlockZ()+(int)(Math.sin(theta)*dist);
            if(Math.hypot(a.getX()-x,a.getZ()-zz)>z.radius)continue;
            Location dest=safe(l.getWorld(),x,zz,false);if(dest==null||lodges.inside(dest)||Math.abs(dest.getY()-l.getY())>12)continue;
            boolean boss=(z.id.equals("abyss")||z.id.equals("volcano"))&&random.nextInt(8)==0&&a.getWorld().getNearbyEntities(l,48,35,48).stream().noneMatch(e->Byte.valueOf((byte)3).equals(e.getPersistentDataContainer().get(type,PersistentDataType.BYTE)));
            EntityType kind=switch(z.id){
                case "woods","dunes"->EntityType.HUSK;
                case "ruins"->random.nextBoolean()?EntityType.SKELETON:EntityType.HUSK;
                case "frost"->EntityType.STRAY;
                case "volcano"->EntityType.BLAZE;
                default->EntityType.HUSK;
            };
            if(p.creatures()!=null&&(z.id.equals("woods")||z.id.equals("ruins")||z.id.equals("abyss"))){
                String model=boss?"treant":z.id.equals("woods")?(random.nextBoolean()?"sprout":"crab"):z.id.equals("ruins")?"hornbeast":(random.nextBoolean()?"hornbeast":"treant");
                Monster custom=p.creatures().spawn(dest,model,boss,z.id.equals("woods")?1:2);
                if(custom!=null){Bestiary.mark(p,custom,boss?"forest_lord":model,null);custom.getPersistentDataContainer().set(region,PersistentDataType.STRING,z.id);break;}
            }
            Monster m=(Monster)l.getWorld().spawnEntity(dest,kind);
            int tier=boss?3:z.id.equals("woods")?1:2;
            double health=boss?190:switch(z.id){case "woods"->35;case "ruins"->70;case "frost"->95;case "dunes"->110;case "volcano"->130;default->100;};
            var hp=m.getAttribute(Attribute.GENERIC_MAX_HEALTH);if(hp!=null)hp.setBaseValue(health);m.setHealth(health);
            var damage=m.getAttribute(Attribute.GENERIC_ATTACK_DAMAGE);if(damage!=null)damage.setBaseValue(boss?9:z.id.equals("volcano")?7:tier==2?5:3);
            String label=switch(z.id){case "woods"->"§cLv.3 타락한 병사";case "ruins"->"§6Lv.7 저주받은 기사";case "abyss"->"§cLv.12 잿빛 정예병";case "frost"->"§bLv.15 서리 망령";case "dunes"->"§eLv.18 모래 약탈자";case "volcano"->"§6Lv.22 잿불 정령";default->"§c지역 정예병";};
            m.setCustomName(boss?(z.id.equals("volcano")?"§4◆ Lv.25 화산 군주":"§4◆ Lv.15 잿빛 수호자"):label);
            if(Set.of("frost","dunes","volcano").contains(z.id))Bestiary.mark(p,m,boss?"volcano_lord":z.id,null);
            m.setCustomNameVisible(true);m.setRemoveWhenFarAway(true);
            m.getPersistentDataContainer().set(type,PersistentDataType.BYTE,(byte)tier);m.getPersistentDataContainer().set(region,PersistentDataType.STRING,z.id);
            break;
        }
    }
}

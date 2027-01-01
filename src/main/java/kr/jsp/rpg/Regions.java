Warning: truncated output (original token count: 9310)
Total output lines: 523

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
        java.io.File folder=new java.io.File(Bukkit.getWorldContainer(),FRONTI…6310 tokens truncated…       ItemMeta mapMeta=map.getItemMeta();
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

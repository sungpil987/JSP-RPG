package kr.jsp.rpg;

import java.util.*;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.persistence.PersistentDataType;
import kr.jsp.rpg.FrontierTrails.Site;

/** Shared encounters, with personal, zone-specific seals. All mutations run on the server thread. */
final class RuinGuardians {
    private final Map<Site,Fight> active=new HashMap<>();
    private final Map<Site,Long> cooldown=new HashMap<>();
    private static final int COST=3;
    private static final class Fight {
        final Monster mob;
        final Location origin;
        int age;
        Location warning;
        Fight(Monster mob,Location origin){this.mob=mob;this.origin=origin;}
    }
    static String part(String zone){
        return switch(zone){case "frost"->"반지";case "dunes"->"목걸이";case "volcano"->"망토";default->throw new IllegalArgumentException(zone);};
    }
    static String relic(String zone){
        return switch(zone){case "frost"->"서리별 반지";case "dunes"->"일륜 목걸이";case "volcano"->"화산심장 망토";default->throw new IllegalArgumentException(zone);};
    }
    static boolean playing(Player player){
        return !player.isDead()&&(player.getGameMode()==GameMode.SURVIVAL||player.getGameMode()==GameMode.ADVENTURE);
    }
    private String path(RpgPlugin p,Player player,String zone){
        return p.playerPath(player)+".trails.seals."+zone;
    }
    private int seals(RpgPlugin p,Player player,String zone){
        return Math.max(0,p.getConfig().getInt(path(p,player,zone)));
    }
    private long waitSeconds(Site site){
        return Math.max(0,(cooldown.getOrDefault(site,0L)-System.currentTimeMillis()+999)/1000);
    }
    String state(RpgPlugin p,Player player,Site site){
        long wait=waitSeconds(site);
        return (active.containsKey(site)?"교전 중":wait>0?wait+"초":"도전 가능")+" · 인장 "+seals(p,player,site.zone());
    }
    private boolean near(Location a,Location b,int radius){
        return a.getWorld()==b.getWorld()&&a.distanceSquared(b)<=radius*radius;
    }
    private Monster summon(RpgPlugin p,Site site,Location center){
        String zone=site.zone();
        String model=switch(zone){case "frost"->"hornbeast";case "dunes"->"crab";default->"treant";};
        String name=switch(zone){case "frost"->"§b빙각 파수꾼";case "dunes"->"§6황금 갑각왕";default->"§c잿불 고목";};
        for(int[] offset:new int[][]{{0,-3},{3,0},{0,3},{-3,0}}){
            Location at=center.clone().add(offset[0],0,offset[1]);
            if(!at.clone().subtract(0,1,0).getBlock().getType().isSolid()
                    ||!at.getBlock().isPassable()||!at.clone().add(0,1,0).getBlock().isPassable()
                    ||!at.clone().add(0,2,0).getBlock().isPassable())continue;
            if(at.getWorld().getNearbyEntities(at,.8,1.5,.8).stream().anyMatch(e->e instanceof LivingEntity))continue;
            Monster mob=p.creatures().spawn(at,model,false,2);
            if(mob==null||!mob.isValid())return null;
            int level=p.regions().requiredLevel(zone);
            double health=level*9+site.style()*12;
            mob.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(health);
            mob.setHealth(health);
            mob.getAttribute(Attribute.GENERIC_ATTACK_DAMAGE).setBaseValue(4+level/6);
            mob.setCustomName(name+" §f· "+site.name()+" Lv."+level);
            mob.getPersistentDataContainer().set(new NamespacedKey(p,"region_mob"),PersistentDataType.STRING,zone);
            return mob;
        }
        return null;
    }
    void challenge(RpgPlugin p,Player player,Site site,Location center){
        if(!near(player.getLocation(),center,8))return;
        if(active.containsKey(site)||waitSeconds(site)>0){
            player.sendMessage("§6"+site.name()+" · "+state(p,player,site));
            return;
        }
        Monster mob=summon(p,site,center);
        if(mob==null){player.sendMessage("§7수호자가 나타날 공간이 없거나 소환이 제한된 지역입니다.");return;}
        active.put(site,new Fight(mob,center));
        mob.setTarget(player);
        player.sendMessage("§6"+site.name()+" · 수호자 도전 시작! §f붉은 예고 범위를 피하세요. 제한 시간 3분");
        player.playSound(center,Sound.BLOCK_BEACON_ACTIVATE,1f,.7f);
    }

    static boolean inside(String zone,double distance){
        return switch(zone){
            case "dunes" -> distance>=2&&distance<=5;
            case "frost" -> distance<=3;
            default -> distance<=4;
        };
    }
    private void ring(Location at,int radius){
        for(int i=0;i<36;i++){
            double a=i*Math.PI/18;
            at.getWorld().spawnParticle(Particle.REDSTONE,at.clone().add(Math.cos(a)*radius,.3,Math.sin(a)*radius),
                    1,0,0,0,0,new Particle.DustOptions(Color.RED,1.35f));
        }
    }
    private void pulse(Site site,Fight f){
        String zone=site.zone();
        int phase=f.age%40; // four ticks per step, eight-second cycle
        if(phase==32){
            Player target=f.origin.getWorld().getPlayers().stream().filter(p->playing(p)&&near(p.getLocation(),f.origin,16)&&f.mob.hasLineOfSight(p))
                .min(Comparator.comparingDouble(p->p.getLocation().distanceSquared(f.mob.getLocation()))).orElse(null);
            if(target==null)return;
            f.warning=zone.equals("frost")?target.getLocation():f.mob.getLocation();
            f.warning.getWorld().playSound(f.warning,Sound.BLOCK_NOTE_BLOCK_BELL,1f,.7f);
        }
        Location at=f.warning;
        if(at==null)return;
        if(phase!=0){
            if(zone.equals("dunes")){ring(at,2);ring(at,5);}
            else ring(at,zone.equals("frost")?3:4);
            return;
        }
        f.warning=null;
        at.getWorld().spawnParticle(Particle.EXPLOSION_LARGE,at,4,1,.2,1,0);
        for(Player player:at.getWorld().getPlayers()){
            Location pos=player.getLocation();
            if(!playing(player)||Math.abs(pos.getY()-at.getY())>2.5||!f.mob.hasLineOfSight(player))continue;
            if(inside(zone,Math.hypot(pos.getX()-at.getX(),pos.getZ()-at.getZ())))
                player.damage(zone.equals("volcano")?10:7,f.mob);
        }
    }
    void tick(){
        for(Site site:new ArrayList<>(active.keySet())){
            Fight f=active.get(site);
            if(f==null)continue;
            if(!f.mob.isValid()||f.mob.isDead()||!near(f.mob.getLocation(),f.origin,24)||++f.age>=900
                    ||f.origin.getWorld().getPlayers().stream().noneMatch(p->playing(p)&&near(p.getLocation(),f.origin,28))){
                active.remove(site);
                if(f.mob.isValid())f.mob.remove();
                continue;
            }
            pulse(site,f);
        }
    }
    void stop(){
        active.values().forEach(f->f.mob.remove());
        active.clear();
    }

    void defeated(RpgPlugin p,LivingEntity dead){
        Site site=active.entrySet().stream().filter(e->e.getValue().mob.getUniqueId().equals(dead.getUniqueId()))
            .map(Map.Entry::getKey).findFirst().orElse(null);
        if(site==null)return;
        Fight f=active.remove(site);
        cooldown.put(site,System.currentTimeMillis()+120000);
        Player killer=dead.getKiller();
        String zone=site.zone();
        if(killer==null||!playing(killer)||!near(killer.getLocation(),f.origin,28)||!p.regions().available(killer,zone))return;
        Bestiary.recordKill(p,killer,"guardian_"+zone);
        int total=seals(p,killer,zone)+1;
        p.getConfig().set(path(p,killer,zone),total);
        p.saveConfig();
        killer.sendMessage("§6"+site.name()+" §f· 권역 인장 +1 ("+total+"/3) · 빈손으로 웅크려 웨이스톤 우클릭 → "+relic(zone));
    }

    void exchange(RpgPlugin p,Player player,String zone){
        if(!Set.of("frost","dunes","volcano").contains(zone))return;
        int held=seals(p,player,zone);
        if(held<COST){player.sendMessage("§e"+relic(zone)+" · 권역 인장 "+held+"/3 · 유적 수호자를 처치하세요.");return;}
        int slot=player.getInventory().firstEmpty();
        if(slot<0||slot>=36){player.sendMessage("§c가방에 빈칸이 필요합니다. 인장은 유지됩니다.");return;}
        var reward=p.equipment().frontierRelic(zone);
        player.getInventory().setItem(slot,reward);
        p.getConfig().set(path(p,player,zone),held-COST);
        p.saveConfig();
        player.sendMessage("§d"+relic(zone)+" 획득 · 남은 인장 "+(held-COST));
        player.playSound(player.getLocation(),Sound.UI_TOAST_CHALLENGE_COMPLETE,.7f,1.25f);
    }
    void verify(RpgPlugin p,FrontierTrails trails){
        int count=0;
        for(Site site:trails.sites()){
            Monster mob=summon(p,site,trails.center(site));
            if(mob==null)throw new IllegalStateException("Cannot spawn guardian "+site.key());
            try{
                if(mob.getHealth()<130||!p.equipment().frontierRelic(site.zone()).getItemMeta().hasCustomModelData())
                    throw new IllegalStateException("Guardian or relic verification failed: "+site.key());
                count++;
            }finally{mob.remove();}
        }
        p.getLogger().info("Frontier guardians and modeled relics verified: "+count);
    }
}

package kr.jsp.rpg;

import java.io.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.boss.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.*;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class Creatures implements Listener {
    private record Pose(Vector3f pos,Quaternionf rot,Vector3f scale){}
    private record Model(int[] ids,Map<String,Pose[][]> animations){}
    private static final int PART_LIMIT=180;
    private final RpgPlugin p;private final NamespacedKey key,tierKey,bossKey;
    private final Map<String,Model> models=new HashMap<>();
    private final Map<UUID,Render> rendered=new HashMap<>();
    private final Map<UUID,Long> attacks=new HashMap<>();
    private final Map<UUID,Long> nextAttack=new HashMap<>();
    private record PendingStrike(UUID target,long landsAt,CreatureStrike profile){}
    private final Map<UUID,PendingStrike> strikes=new HashMap<>();
    private final Set<UUID> resolvingStrike=new HashSet<>();
    private final Map<UUID,BossFight> fights=new HashMap<>();
    private final Map<UUID,BossBar> bars=new HashMap<>();
    private final Set<UUID> ready=new HashSet<>();
    private final Map<UUID,Long> lastHit=new HashMap<>();
    private final Map<UUID,Long> lastSwing=new HashMap<>();
    void recordHit(Player p){lastHit.put(p.getUniqueId(),System.nanoTime());}
    private long tick;private int parts;
    private static final class Render {
        final Monster mob;final Model model;final List<ItemDisplay> displays=new ArrayList<>();
        double x,z;int frame;String animation="";
        Render(Monster m,Model md){mob=m;model=md;x=m.getLocation().getX();z=m.getLocation().getZ();}
    }
    private static final class BossFight {
        long next,hit;Location center;double radius,damage;int phase=1;boolean circle=true;
        BossFight(long now){next=now+60;}
    }
    Creatures(RpgPlugin plugin,NamespacedKey tier){p=plugin;tierKey=tier;key=new NamespacedKey(p,"creature_model");bossKey=new NamespacedKey(p,"creature_boss");}
    void start(){
        try(InputStream in=p.getResource("creature-frames.txt")){
            if(in==null)throw new IOException("Missing creature frames");
            try(BufferedReader reader=new BufferedReader(new InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8))){
                String line;
                while((line=reader.readLine())!=null){
                    String[] header=line.split(" ");if(!header[0].equals("model"))throw new IOException("Invalid model");
                    int count=Integer.parseInt(header[2]);if(count<1||count>64)throw new IOException("Invalid part count");
                    int[] ids=new int[count];for(int i=0;i<count;i++)ids[i]=Integer.parseInt(header[3+i]);
                    Map<String,Pose[][]> anim=new HashMap<>();
                    for(int a=0;a<3;a++){
                        String[] h=reader.readLine().split(" ");int frames=Integer.parseInt(h[2]);Pose[][] data=new Pose[frames][count];
                        for(int f=0;f<frames;f++)for(int i=0;i<count;i++){
                            String[] words=reader.readLine().split(" ");float[] q=new float[10];for(int k=0;k<10;k++)q[k]=Float.parseFloat(words[k]);
                            data[f][i]=new Pose(new Vector3f(q[0],q[1],q[2]),new Quaternionf(q[3],q[4],q[5],q[6]),new Vector3f(q[7],q[8],q[9]));
                        }anim.put(h[1],data);
                    }models.put(header[1],new Model(ids,anim));
                }
            }
            p.getLogger().info("Loaded community creature models: "+models.keySet());
        }catch(Exception ex){models.clear();p.getLogger().warning("Creature models unavailable; vanilla combat remains active: "+ex);}
        Bukkit.getScheduler().runTaskTimer(p,this::update,2L,2L);
    }
    void stop(){for(Render r:new ArrayList<>(rendered.values()))remove(r);bars.values().forEach(BossBar::removeAll);bars.clear();fights.clear();attacks.clear();nextAttack.clear();strikes.clear();resolvingStrike.clear();}
    @EventHandler public void pack(PlayerResourcePackStatusEvent e){
        if(e.getStatus()==PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED)ready.add(e.getPlayer().getUniqueId());
        else if(e.getStatus()==PlayerResourcePackStatusEvent.Status.DECLINED||e.getStatus()==PlayerResourcePackStatusEvent.Status.FAILED_DOWNLOAD)ready.remove(e.getPlayer().getUniqueId());
    }
    void toggle(Player player){
        if(ready.remove(player.getUniqueId()))player.sendMessage("§7커스텀 몬스터 표시 OFF");
        else {ready.add(player.getUniqueId());player.sendMessage("§a커스텀 몬스터 표시 ON (JSP 리소스팩 수동 적용 시 사용)");}
    }
    @EventHandler public void quit(PlayerQuitEvent e){UUID id=e.getPlayer().getUniqueId();ready.remove(id);lastHit.remove(id);lastSwing.remove(id);BossBar b=bars.remove(id);if(b!=null)b.removeAll();}
    Monster spawn(Location at,String id,boolean boss,int tier){
        if(!Set.of("sprout","crab","hornbeast","treant").contains(id)||at.getWorld()==null||at.getWorld().getDifficulty()==Difficulty.PEACEFUL)return null;
        Husk m=at.getWorld().spawn(at,Husk.class,h->{h.setAdult();h.setCanPickupItems(false);h.setRemoveWhenFarAway(true);h.setPersistent(false);h.getEquipment().clear();});
        double hp=boss?220:id.equals("sprout")?32:id.equals("crab")?38:id.equals("hornbeast")?85:105;
        Objects.requireNonNull(m.getAttribute(Attribute.GENERIC_MAX_HEALTH)).setBaseValue(hp);m.setHealth(hp);
        Objects.requireNonNull(m.getAttribute(Attribute.GENERIC_ATTACK_DAMAGE)).setBaseValue(boss?8:tier==1?3:5);
        Objects.requireNonNull(m.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED)).setBaseValue(boss?.22:id.equals("crab")?.29:.25);
        m.setCustomName(boss?"§4◆ Lv.15 고대 숲의 군주":switch(id){case "sprout"->"§aLv.3 타락한 묘목";case "crab"->"§cLv.4 바위 갑각충";case "hornbeast"->"§6Lv.7 뿔 야수";default->"§5Lv.12 고목 파수꾼";});
        m.setCustomNameVisible(true);m.getPersistentDataContainer().set(key,PersistentDataType.STRING,id);m.getPersistentDataContainer().set(tierKey,PersistentDataType.BYTE,(byte)(boss?3:tier));
        if(boss)m.getPersistentDataContainer().set(bossKey,PersistentDataType.BYTE,(byte)1);
        return m;
    }
    org.bukkit.util.BoundingBox modelBounds(Monster mob){
        String kind=mob.getPersistentDataContainer().getOrDefault(key,PersistentDataType.STRING,"");
        double half=kind.equals("treant")?1.3:kind.equals("crab")?1.0:.7;
        double height=kind.equals("treant")?4:kind.equals("hornbeast")?2.6:kind.equals("crab")?1.6:2.5;
        Location at=mob.getLocation();
        return new org.bukkit.util.BoundingBox(at.getX()-half,at.getY(),at.getZ()-half,at.getX()+half,at.getY()+height,at.getZ()+half);
    }
    AimLine<Monster> trace(Player player, double range, double padding, boolean piercing) {
        Location eye = player.getEyeLocation();
        var start = eye.toVector();
        var direction = eye.getDirection();
        World world = player.getWorld();
        var wall = world.rayTraceBlocks(eye, direction, range, FluidCollisionMode.NEVER, true);
        double stop = wall == null ? Double.POSITIVE_INFINITY : start.distance(wall.getHitPosition());
        if (!piercing) {
            var blocker = world.rayTraceEntities(eye, direction, range, 0,
                e -> e != player && e instanceof LivingEntity && !(e instanceof Monster)
                    && !(e instanceof Player other && other.getGameMode() == GameMode.SPECTATOR));
            if (blocker != null) stop = Math.min(stop, start.distance(blocker.getHitPosition()));
        }
        var line = new AimLine<Monster>(start, direction, range, stop);
        // Include the largest custom model even when its vanilla body misses the ray.
        var end = start.clone().add(direction.clone().multiply(line.length()));
        var search = org.bukkit.util.BoundingBox.of(start,end).expand(1.3+padding,4+padding,1.3+padding);
        for (Entity entity : world.getNearbyEntities(search, e -> e instanceof Monster)) {
            Monster mob = (Monster) entity;
            if (!mob.isValid() || mob.isDead() || !player.hasLineOfSight(mob)) continue;
            boolean custom = mob.getPersistentDataContainer().has(key,PersistentDataType.STRING);
            line.consider(mob, custom ? modelBounds(mob) : mob.getBoundingBox(), padding);
        }
        return line;
    }

    String diagnostic(Player player){
        Monster nearest=null;double best=12*12;
        for(Entity entity:player.getNearbyEntities(12,8,12)){
            if(!(entity instanceof Monster mob)||!mob.getPersistentDataContainer().has(key,PersistentDataType.STRING))continue;
            double distance=player.getLocation().distanceSquared(mob.getLocation());
            if(distance<best){best=distance;nearest=mob;}
        }
        if(nearest==null)return "커스텀 몬스터=12블록 안에 없음 / 모델 파트="+parts+"/"+PART_LIMIT;
        String model=nearest.getPersistentDataContainer().getOrDefault(key,PersistentDataType.STRING,"unknown");
        org.bukkit.util.BoundingBox box=modelBounds(nearest);
        Render render=rendered.get(nearest.getUniqueId());
        long visibleParts=render==null?0:render.displays.stream().filter(Entity::isValid).count();
        Entity target=nearest.getTarget();
        return "커스텀 몬스터="+model+" / 거리="+String.format(Locale.ROOT,"%.1f",Math.sqrt(best))
            +" / 판정폭×높이="+String.format(Locale.ROOT,"%.1f×%.1f",box.getWidthX(),box.getHeight())
            +" / 표시파트="+visibleParts+"/"+(render==null?0:render.displays.size())
            +" / 서버타겟="+(target==null?"없음":target.getName());
    }
    void spawnTest(Player player,String id){
        if(p.town()!=null&&p.town().isReadyTown(player.getWorld())){player.sendMessage("§c마을은 안전지대입니다. /rpg region woods 에서 테스트하세요.");return;}
        Location at=player.getLocation().add(player.getLocation().getDirection().setY(0).normalize().multiply(4));
        if(!at.getBlock().isPassable()||!at.clone().add(0,1,0).getBlock().isPassable()){player.sendMessage("§c앞에 공간을 확보하세요.");return;}
        Monster m=spawn(at,id,id.equals("treant"),id.equals("sprout")||id.equals("crab")?1:2);
        if(m==null)player.sendMessage("§c잘못된 종류 또는 평화로운 월드입니다. 사냥터에서 테스트하세요.");
    }
    @EventHandler(ignoreCancelled=true) public void swing(PlayerAnimationEvent event){
        Player a=event.getPlayer();
        if(event.getAnimationType()!=PlayerAnimationType.ARM_SWING||!combatMode(a)||p.town()!=null&&p.town().isReadyTown(a.getWorld()))return;
        long now=System.nanoTime();UUID id=a.getUniqueId();
        if(now-lastSwing.getOrDefault(id,0L)<350_000_000L)return;lastSwing.put(id,now);
        float cooldown=a.getAttackCooldown();
        Monster target = trace(a,3.2,0,false).first();
        if(target==null || !target.getPersistentDataContainer().has(key,PersistentDataType.STRING))return;
        Bukkit.getScheduler().runTask(p,()->{
            if(!a.isOnline()||!target.isValid()||target.isDead()||!a.getWorld().equals(target.getWorld())||now-lastHit.getOrDefault(id,0L)<80_000_000L)return;
            if(!combatMode(a) || !target.equals(trace(a,3.2,0,false).first()))return;
            var attack=a.getAttribute(Attribute.GENERIC_ATTACK_DAMAGE);
            double damage=(attack==null?1:attack.getValue())*(.2+.8*cooldown*cooldown);
            target.damage(damage,a);
        });
    }
    private boolean isBoss(Monster m){return m.getPersistentDataContainer().has(bossKey,PersistentDataType.BYTE);}
    // Keep vanilla pathfinding, but non-boss custom mobs have only one melee damage source.
    @EventHandler(ignoreCancelled=true,priority=EventPriority.LOWEST) public void replaceVanillaStrike(EntityDamageByEntityEvent e){
        if(e.getEntity() instanceof Player&&e.getDamager() instanceof Monster m&&m.getPersistentDataContainer().has(key,PersistentDataType.STRING)
                &&!isBoss(m)&&!resolvingStrike.contains(m.getUniqueId()))e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true,priority=EventPriority.MONITOR) public void attack(EntityDamageByEntityEvent e){
        if(e.getDamager() instanceof Monster m&&m.getPersistentDataContainer().has(key,PersistentDataType.STRING))attacks.put(m.getUniqueId(),tick+10);
    }
    @EventHandler public void death(EntityDeathEvent e){
        UUID id=e.getEntity().getUniqueId();Render r=rendered.get(id);if(r!=null)remove(r);
        attacks.remove(id);nextAttack.remove(id);fights.remove(id);strikes.remove(id);resolvingStrike.remove(id);
    }
    private boolean near(Monster m,Player player,double distance){return player.isOnline()&&player.getWorld().equals(m.getWorld())&&player.getLocation().distanceSquared(m.getLocation())<=distance*distance;}
    private boolean canRender(Monster m){
        boolean found=false;
        for(Player player:m.getWorld().getPlayers())if(near(m,player,40)){found=true;if(!ready.contains(player.getUniqueId()))return false;}
        return found;
    }
    private void add(Monster m,Model model){
        if(parts+model.ids.length>PART_LIMIT)return;
        Render r=new Render(m,model);Location origin=m.getLocation().clone();origin.setYaw(0);origin.setPitch(0);
        try{
            for(int id:model.ids){
                ItemStack item=new ItemStack(Material.PAPER);ItemMeta meta=item.getItemMeta();meta.setCustomModelData(id);item.setItemMeta(meta);
                ItemDisplay display=m.getWorld().spawn(origin,ItemDisplay.class,d->{d.setItemStack(item);d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);d.setPersistent(false);d.setInterpolationDuration(2);d.setViewRange(1.5f);d.setShadowRadius(0);});
                r.displays.add(display);parts++;
            }
            rendered.put(m.getUniqueId(),r);
        }catch(RuntimeException ex){remove(r);p.getLogger().warning("Model display failed: "+ex);}
    }
    private void remove(Render r){
        for(ItemDisplay d:r.displays)d.remove();parts=Math.max(0,parts-r.displays.size());rendered.remove(r.mob.getUniqueId());
        // Short invisibility effect expires on its own; do not remove unrelated effects.
    }
    private void pose(Render r){
        Monster m=r.mob;Location loc=m.getLocation();
        double speed=Math.hypot(loc.getX()-r.x,loc.getZ()-r.z);r.x=loc.getX();r.z=loc.getZ();
        String a=attacks.getOrDefault(m.getUniqueId(),0L)>tick?"attack":speed>.025?"walk":"idle";
        if(!a.equals(r.animation)){r.animation=a;r.frame=0;}else r.frame++;
        Pose[][] frames=r.model.animations.get(a);int frame=a.equals("attack")?Math.min(r.frame,frames.length-1):r.frame%frames.length;
        Quaternionf yaw=new Quaternionf().rotateY((float)Math.toRadians(-loc.getYaw()));loc.setYaw(0);loc.setPitch(0);
        for(int i=0;i<r.displays.size();i++){
            ItemDisplay d=r.displays.get(i);Pose q=frames[frame][i];
            if(!d.isValid())continue;
            d.teleport(loc);
            Vector3f translation=yaw.transform(new Vector3f(q.pos));
            Quaternionf orientation=new Quaternionf(yaw).mul(q.rot);
            d.setInterpolationDelay(0);
            d.setTransformation(new Transformation(translation,orientation,new Vector3f(q.scale),new Quaternionf()));
        }
        m.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY,8,0,false,false,false));
    }
    private void update(){
        tick+=2;
        for(Render r:new ArrayList<>(rendered.values())){
            if(!r.mob.isValid()||r.mob.isDead()||!canRender(r.mob)||r.displays.stream().anyMatch(d->!d.isValid()))remove(r);
            else pose(r);
        }
        if(tick%10!=0)return;
        Set<UUID> seen=new HashSet<>();Set<UUID> seenBoss=new HashSet<>();Map<UUID,Monster> nearestBoss=new HashMap<>();
        for(Player player:Bukkit.getOnlinePlayers()){
            for(Entity e:player.getNearbyEntities(32,24,32)){
                if(!(e instanceof Monster m)||m.isDead())continue;
                String id=m.getPersistentDataContainer().get(key,PersistentDataType.STRING);if(id==null)continue;
                if(seen.add(m.getUniqueId())){
                    Model model=models.get(id);
                    if(model!=null&&canRender(m)&&!rendered.containsKey(m.getUniqueId()))add(m,model);
                    if(isBoss(m)){seenBoss.add(m.getUniqueId());fight(m);}
                    else retaliate(m);
                }
                if(isBoss(m)&&near(m,player,30)){
                    Monster old=nearestBoss.get(player.getUniqueId());
                    if(old==null||old.getLocation().distanceSquared(player.getLocation())>m.getLocation().distanceSquared(player.getLocation()))nearestBoss.put(player.getUniqueId(),m);
                }
            }
            Monster boss=nearestBoss.get(player.getUniqueId());
            BossBar bar=bars.get(player.getUniqueId());
            if(boss==null){if(bar!=null)bar.setVisible(false);continue;}
            if(bar==null){bar=Bukkit.createBossBar("",BarColor.PURPLE,BarStyle.SEGMENTED_10);bar.addPlayer(player);bars.put(player.getUniqueId(),bar);}
            double hp=boss.getHealth()/Objects.requireNonNull(boss.getAttribute(Attribute.GENERIC_MAX_HEALTH)).getValue();
            bar.setTitle("§5◆ 고대 숲의 군주 §f"+(hp<=.5?"PHASE 2":"PHASE 1")+" §c"+(int)Math.ceil(boss.getHealth())+" HP");bar.setColor(hp<=.5?BarColor.RED:BarColor.PURPLE);bar.setProgress(Math.max(0,Math.min(1,hp)));bar.setVisible(true);
        }
        fights.keySet().removeIf(id->!seenBoss.contains(id));attacks.entrySet().removeIf(x->x.getValue()<tick);
        strikes.keySet().removeIf(id->!seen.contains(id));nextAttack.keySet().removeIf(id->!seen.contains(id));
    }
    private boolean validTarget(Monster mob,Player player,double range){
        return player!=null&&!player.isDead()&&combatMode(player)&&near(mob,player,range);
    }
    private boolean meleeReach(Monster mob,Player player,CreatureStrike profile){
        return validTarget(mob,player,18)&&mob.hasLineOfSight(player)
            &&modelBounds(mob).expand(profile.reach(),.45,profile.reach()).overlaps(player.getBoundingBox());
    }
    private void retaliate(Monster mob){
        UUID id=mob.getUniqueId();
        if(mob.getWorld().getDifficulty()==Difficulty.PEACEFUL||p.town()!=null&&p.town().isReadyTown(mob.getWorld())){
            strikes.remove(id);mob.setTarget(null);return;
        }
        PendingStrike pending=strikes.get(id);
        if(pending!=null){
            Player victim=Bukkit.getPlayer(pending.target());
            if(!validTarget(mob,victim,18)){strikes.remove(id);nextAttack.put(id,tick+pending.profile().recovery());return;}
            if(tick<pending.landsAt())return;
            strikes.remove(id);
            nextAttack.put(id,tick+pending.profile().recovery());
            if(!meleeReach(mob,victim,pending.profile())){
                victim.playSound(victim.getLocation(),Sound.ENTITY_PLAYER_ATTACK_NODAMAGE,.55f,1.25f);
                return;
            }
            var damage=mob.getAttribute(Attribute.GENERIC_ATTACK_DAMAGE);
            if(damage==null)return;
            resolvingStrike.add(id);
            try{victim.damage(damage.getValue(),mob);}finally{resolvingStrike.remove(id);}
            mob.getWorld().playSound(mob.getLocation(),Sound.ENTITY_PLAYER_ATTACK_STRONG,.7f,.9f);
            return;
        }
        Player target=mob.getTarget() instanceof Player previous&&validTarget(mob,previous,18)?previous:null;
        if(target==null){
            double nearest=18*18;
            for(Player player:mob.getWorld().getPlayers()){
                if(!validTarget(mob,player,18)||!mob.hasLineOfSight(player))continue;
                double distance=player.getLocation().distanceSquared(mob.getLocation());
                if(distance<nearest){nearest=distance;target=player;}
            }
        }
        if(mob.getTarget()!=target)mob.setTarget(target);
        if(target==null||tick<nextAttack.getOrDefault(id,0L))return;
        String kind=mob.getPersistentDataContainer().getOrDefault(key,PersistentDataType.STRING,"");
        CreatureStrike profile=CreatureStrike.of(kind);
        if(!meleeReach(mob,target,profile))return;
        strikes.put(id,new PendingStrike(target.getUniqueId(),tick+profile.windup(),profile));
        attacks.put(id,tick+profile.windup()+4);
        mob.getWorld().spawnParticle(Particle.CRIT,mob.getLocation().add(0,1,0),8,.3,.3,.3,.02);
        target.playSound(mob.getLocation(),Sound.BLOCK_NOTE_BLOCK_BASS,.6f,profile.pitch());
    }
    private void fight(Monster m){
        BossFight b=fights.computeIfAbsent(m.getUniqueId(),id->new BossFight(tick));
        double max=Objects.requireNonNull(m.getAttribute(Attribute.GENERIC_MAX_HEALTH)).getValue();
        if(b.phase==1&&m.getHealth()<=max*.5){b.phase=2;m.getWorld().playSound(m.getLocation(),Sound.ENTITY_RAVAGER_ROAR,1,0.7f);for(Player player:m.getWorld().getPlayers())if(near(m,player,24))player.sendTitle("§4PHASE 2","§c고대 숲의 군주가 격노합니다!",5,35,10);}
        if(b.center!=null){
            if(tick>=b.hit){
                Location center=b.center;double radius=b.radius;
                center.getWorld().spawnParticle(Particle.EXPLOSION_LARGE,center.clone().add(0,.4,0),6,radius/2,.25,radius/2,0);
                center.getWorld().playSound(center,Sound.ENTITY_GENERIC_EXPLODE,1,0.8f);
                for(Player player:center.getWorld().getPlayers())if(player.getLocation().distanceSquared(center)<=radius*radius&&validTarget(m,player,24)&&m.hasLineOfSight(player)){player.damage(b.damage,m);}
                b.center=null;b.next=tick+(b.phase==2?45:80);
            }else{
                for(int deg=0;deg<360;deg+=12){double angle=Math.toRadians(deg);b.center.getWorld().spawnParticle(Particle.REDSTONE,b.center.clone().add(Math.cos(angle)*b.radius,.15,Math.sin(angle)*b.radius),1,new Particle.DustOptions(Color.RED,1.5f));}
            }return;
        }
        if(tick<b.next)return;
        Player target=null;
        for(Player player:m.getWorld().getPlayers())if(validTarget(m,player,13)&&m.hasLineOfSight(player)&&(target==null||player.getLocation().distanceSquared(m.getLocation())<target.getLocation().distanceSquared(m.getLocation())))target=player;
        if(target==null)return;
        b.circle=!b.circle;b.center=(b.circle?m.getLocation():target.getLocation()).clone();b.radius=b.circle?(b.phase==2?5.5:4.5):3.2;b.damage=b.phase==2?10:7;b.hit=tick+30;
        attacks.put(m.getUniqueId(),tick+40);
        target.sendMessage(b.circle?"§c[위험] 지면 강타! 빨간 원 밖으로 피하세요.":"§c[위험] 뿌리 폭발! 표시된 범위에서 벗어나세요.");
        m.getWorld().playSound(m.getLocation(),Sound.BLOCK_NOTE_BLOCK_BASS,1,.6f);
    }
    private boolean combatMode(Player player){return player.getGameMode()==GameMode.SURVIVAL||player.getGameMode()==GameMode.ADVENTURE;}
}

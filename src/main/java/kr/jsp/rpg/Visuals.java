package kr.jsp.rpg;

import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import com.sun.net.httpserver.HttpServer;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.boss.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

final class Visuals implements Listener {
    private final RpgPlugin p;
    private final NamespacedKey weapon,rarity,menuKey,gearSlot;
    private final NamespacedKey creatureBoss;
    private final Map<UUID,BossBar> huntBars=new HashMap<>();
    private final Map<UUID,BossBar> bars=new HashMap<>();
    private final Map<UUID,BossBar> targetBars=new HashMap<>();
    private final Set<TextDisplay> damageTexts=new HashSet<>();
    private final Map<UUID,String> packStatus=new HashMap<>();
    private final Map<UUID,CombatFeed> recentDamage=new HashMap<>();
    private final Set<EntityDamageByEntityEvent> criticalDamage =
        Collections.newSetFromMap(new WeakHashMap<>());
    private final Map<UUID,Long> focusUntil=new HashMap<>();
    private final Set<UUID> aiming=new HashSet<>();
    private HttpServer http;
    private byte[] packHash;
    private String packUrl;
    private final String[] jobs={"WARRIOR","MAGE","ARCHER","ASSASSIN","PALADIN","NECROMANCER","LANCER","MONK"};
    private final String[] labels={"전사","마법사","궁수","암살자","성기사","강령술사","창술사","무투가"};
    private final Material[] materials={Material.IRON_SWORD,Material.BLAZE_ROD,Material.BOW,Material.IRON_SWORD,Material.IRON_SWORD,Material.BLAZE_ROD,Material.IRON_SWORD,Material.IRON_SWORD};
    private final String[] primary={"회전 검기","화염탄","관통 사격","그림자 베기","신성 참격","영혼 수확","나선 찌르기","연환권"};
    private final String[] secondary={"지면 강타","서리 폭발","화살 폭풍","독무","수호의 빛","망자의 고리","폭풍 창격","기공파"};
    Visuals(RpgPlugin plugin,NamespacedKey key){p=plugin;weapon=key;rarity=new NamespacedKey(p,"rarity");gearSlot=new NamespacedKey(p,"gear_slot");menuKey=new NamespacedKey(p,"menu_compass");creatureBoss=new NamespacedKey(p,"creature_boss");}
    void start(){
        Bukkit.getScheduler().runTaskTimer(p,this::updateFocus,4L,4L);
        try(InputStream in=p.getResource("jsp-pack.zip")){
            if(in==null)throw new IOException("Missing bundled resource pack");
            byte[] data=in.readAllBytes();packHash=MessageDigest.getInstance("SHA-1").digest(data);
            int port=p.getConfig().getInt("visual.pack-port",8765);
            String bindHost=Objects.requireNonNullElse(p.getConfig().getString("visual.pack-bind-host","127.0.0.1"),"127.0.0.1").trim();
            String advertisedHost=Objects.requireNonNullElse(p.getConfig().getString("visual.pack-host","127.0.0.1"),"127.0.0.1").trim();
            if(bindHost.isEmpty())bindHost="127.0.0.1";
            if(advertisedHost.isEmpty()||advertisedHost.equals("0.0.0.0")||advertisedHost.equals("::"))
                throw new IllegalArgumentException("visual.pack-host must be an address reachable by Minecraft clients");
            http=HttpServer.create(new InetSocketAddress(bindHost,port),0);
            http.createContext("/jsp-pack.zip",exchange->{
                try{
                    if(!exchange.getRequestMethod().equals("GET")){exchange.sendResponseHeaders(405,-1);return;}
                    exchange.getResponseHeaders().set("Content-Type","application/zip");
                    exchange.sendResponseHeaders(200,data.length);exchange.getResponseBody().write(data);
                }finally{exchange.close();}
            });
            http.start();
            String urlHost=advertisedHost.contains(":")&&!advertisedHost.startsWith("[")?"["+advertisedHost+"]":advertisedHost;
            packUrl="http://"+urlHost+":"+port+"/jsp-pack.zip";
            p.getLogger().info("Resource pack endpoint: "+packUrl+" (bind "+bindHost+")");
        }catch(Exception ex){p.getLogger().warning("Resource pack unavailable (gameplay still works): "+ex);if(http!=null){http.stop(0);http=null;}}
        for(Player player:Bukkit.getOnlinePlayers())prepare(player);
    }
    void stop(){huntBars.values().forEach(BossBar::removeAll);huntBars.clear();focusUntil.clear();aiming.clear();if(http!=null)http.stop(0);bars.values().forEach(BossBar::removeAll);bars.clear();targetBars.values().forEach(BossBar::removeAll);targetBars.clear();damageTexts.forEach(Entity::remove);damageTexts.clear();recentDamage.clear();}
    void sendPack(Player player){
        p.equipment().refreshAccessoryModels(player);
        for(int n=0;n<36;n++){ItemStack i=player.getInventory().getItem(n);if(skin(i))player.getInventory().setItem(n,i);}
        ItemStack offhand=player.getInventory().getItemInOffHand();if(skin(offhand))player.getInventory().setItemInOffHand(offhand);
        if(packUrl==null){player.sendMessage("§c리소스팩 서버가 열리지 않았습니다. 서버 로그 확인.");return;}
        player.setResourcePack(packUrl+"?v="+HexFormat.of().formatHex(packHash,0,6),packHash);
    }
    String diagnostic(Player player){
        ItemStack held=player.getInventory().getItemInMainHand();
        String item=held==null||held.getType().isAir()?"없음":held.getType().name();
        String model="none";
        String job="none";
        if(held!=null&&held.hasItemMeta()){
            ItemMeta meta=held.getItemMeta();
            model=meta.hasCustomModelData()?Integer.toString(meta.getCustomModelData()):"none";
            job=meta.getPersistentDataContainer().getOrDefault(weapon,PersistentDataType.STRING,"none");
        }
        return "리소스팩="+packStatus.getOrDefault(player.getUniqueId(),"UNKNOWN")+" / 팩서버="+(packUrl==null?"OFFLINE":packUrl)
            +" / 손아이템="+item+" / 직업키="+job+" / 모델CMD="+model+" / HUD="+flag(player,"hud")+" / 타겟표시="+flag(player,"target")+" / 피해표시="+flag(player,"damage");
    }
    @EventHandler public void packStatus(PlayerResourcePackStatusEvent e){packStatus.put(e.getPlayer().getUniqueId(),e.getStatus().name());e.getPlayer().sendMessage("§7[JSP] 리소스팩: "+e.getStatus().name());}
    private boolean flag(Player player,String key){return p.getConfig().getBoolean(p.playerPath(player)+".visual."+key,true);}
    private void toggle(Player player,String key){if(key.equals("damage"))recentDamage.remove(player.getUniqueId());p.getConfig().set(p.playerPath(player)+".visual."+key,!flag(player,key));p.changed();}
    @EventHandler public void join(PlayerJoinEvent e){Bukkit.getScheduler().runTaskLater(p,()->{if(e.getPlayer().isOnline()){prepare(e.getPlayer());if(flag(e.getPlayer(),"pack"))sendPack(e.getPlayer());}},30);}
    @EventHandler public void quit(PlayerQuitEvent e){clearHunt(e.getPlayer());focusMode(e.getPlayer(),false);packStatus.remove(e.getPlayer().getUniqueId());recentDamage.remove(e.getPlayer().getUniqueId());BossBar b=bars.remove(e.getPlayer().getUniqueId());if(b!=null)b.removeAll();BossBar target=targetBars.remove(e.getPlayer().getUniqueId());if(target!=null)target.removeAll();}
    private void prepare(Player player){
        for(int n=0;n<36;n++){ItemStack i=player.getInventory().getItem(n);if(skin(i))player.getInventory().setItem(n,i);}
        ItemStack offhand=player.getInventory().getItemInOffHand();if(skin(offhand))player.getInventory().setItemInOffHand(offhand);
        for(ItemStack i:player.getInventory().getContents())if(isCompass(i))return;
        if(player.getInventory().firstEmpty()<0){player.sendMessage("§e메뉴 나침반을 받으려면 인벤토리를 비우고 /rpg menu 사용.");return;}
        ItemStack i=icon(Material.COMPASS,9000,"§6모험가의 나침반","§7우클릭: 통합 메뉴","§7Shift+Q: 통합 메뉴");ItemMeta m=i.getItemMeta();m.getPersistentDataContainer().set(menuKey,PersistentDataType.BYTE,(byte)1);i.setItemMeta(m);player.getInventory().addItem(i);
        player.sendMessage("§6[JSP] §fShift+Q 또는 나침반 우클릭으로 메뉴를 열 수 있습니다.");
    }
    boolean skin(ItemStack i){
        if(i==null||!i.hasItemMeta())return false;ItemMeta m=i.getItemMeta();
        var data=m.getPersistentDataContainer();
        String part=data.getOrDefault(gearSlot,PersistentDataType.STRING,"");
        int accessory=switch(part){case "반지"->0;case "목걸이"->1;case "망토"->2;default->-1;};
        if(accessory>=0){
            Material expected=switch(accessory){case 0->Material.GOLD_NUGGET;case 1->Material.AMETHYST_SHARD;default->Material.PHANTOM_MEMBRANE;};
            if(i.getType()!=expected)return false;
            int rank=Math.max(0,Math.min(5,data.getOrDefault(rarity,PersistentDataType.INTEGER,0)));
            int cmd=9300+accessory*10+rank;
            if(m.hasCustomModelData()&&m.getCustomModelData()==cmd)return false;
            m.setCustomModelData(cmd);i.setItemMeta(m);return true;
        }
        String id=data.get(weapon,PersistentDataType.STRING);int index=Arrays.asList(jobs).indexOf(id);
        if(index<0||i.getType()!=materials[index])return false;
        int rank=Math.max(0,Math.min(5,data.getOrDefault(rarity,PersistentDataType.INTEGER,0)));
        int cmd=1000+index*10+rank;
        if(m.hasCustomModelData()&&m.getCustomModelData()==cmd)return false;
        m.setCustomModelData(cmd);i.setItemMeta(m);return true;
    }
    private boolean isCompass(ItemStack i){return i!=null&&i.hasItemMeta()&&i.getItemMeta().getPersistentDataContainer().has(menuKey,PersistentDataType.BYTE);}
    @EventHandler public void drop(PlayerDropItemEvent e){
        if(e.getPlayer().isSneaking()||isCompass(e.getItemDrop().getItemStack())){
            e.setCancelled(true);if(e.getPlayer().isSneaking())Bukkit.getScheduler().runTask(p,()->{if(e.getPlayer().isOnline())open(e.getPlayer(),"main");});
        }
    }
    @EventHandler public void compass(PlayerInteractEvent e){
        if(e.getHand()!=EquipmentSlot.HAND||!isCompass(e.getItem()))return;
        if(e.getAction()==Action.RIGHT_CLICK_AIR||e.getAction()==Action.RIGHT_CLICK_BLOCK){e.setCancelled(true);open(e.getPlayer(),"main");}
    }
    // Only clients renewing this lease replace the vanilla target and damage overlays.
    void focusMode(Player player,boolean enabled){
        UUID id=player.getUniqueId();
        if(enabled){
            focusUntil.put(id,nowMillis()+5000);
            clearTarget(player);
        }else{
            focusUntil.remove(id);
            aiming.remove(id);
        }
    }

    private boolean focused(Player player){
        return focusUntil.getOrDefault(player.getUniqueId(),Long.MIN_VALUE)>nowMillis()&&flag(player,"hud");
    }

    private void combatMessage(Player player,String message){
        byte[] frame=UiProtocol.frame(message);
        if(frame!=null)player.sendPluginMessage(p,ClientBridge.CHANNEL,frame);
    }

    private void updateFocus(){
        long now=nowMillis();
        for(Iterator<Map.Entry<UUID,Long>> it=focusUntil.entrySet().iterator();it.hasNext();){
            var entry=it.next();
            UUID id=entry.getKey();
            Player player=Bukkit.getPlayer(id);
            if(player==null||entry.getValue()<=now){
                it.remove();
                aiming.remove(id);
                continue;
            }
            LivingEntity mob=!player.isDead()&&flag(player,"hud")&&flag(player,"target")?target(player):null;
            if(mob==null||mob.isDead()||!mob.isValid()){
                if(aiming.remove(id))combatMessage(player,"TARGET1");
                continue;
            }
            String name=mob.getCustomName();
            if(name==null||name.isBlank())name=mob.getType().name().replace('_',' ');
            boolean playerTarget=mob instanceof Player;
            name=ChatColor.stripColor(name).replace('|','/').replace('\n',' ').replace('\r',' ');
            if(playerTarget)name="⚔ "+name+" · "+p.jobLabel((Player)mob);
            if(name.length()>96)name=name.substring(0,96);
            double max=mob.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue();
            boolean boss=mob.getPersistentDataContainer().has(creatureBoss,PersistentDataType.BYTE);
            int distance=(int)Math.round(player.getLocation().distance(mob.getLocation()));
            combatMessage(player,"TARGET1|"+mob.getEntityId()+"|"+mob.getHealth()+"|"+max+"|"+distance+"|"+(boss?1:0)+"|"+name);
            aiming.add(id);
        }
    }

    private void clearHunt(Player player){
        var bar=huntBars.remove(player.getUniqueId());
        if(bar!=null)bar.removeAll();
    }
    private void huntHud(Player player,boolean show){
        if(!show||!JournalHunt.enabled(p,player)){clearHunt(player);return;}
        int[] kills=Bestiary.counts(p,player);
        var hunt=JournalHunt.read(p,player,kills);
        if(hunt==null){clearHunt(player);return;}
        var bar=huntBars.computeIfAbsent(player.getUniqueId(),id->{
            var created=Bukkit.createBossBar("",BarColor.GREEN,BarStyle.SEGMENTED_10);
            created.addPlayer(player);
            return created;
        });
        bar.setTitle("§a도감 §f"+hunt.line(kills));
        bar.setProgress(hunt.fraction(kills));
    }
    void hud(Player player){
        boolean show=flag(player,"hud");
        huntHud(player,show);
        BossBar b=bars.get(player.getUniqueId());
        if(!show){if(b!=null)b.setVisible(false);clearTarget(player);return;}
        double max=Objects.requireNonNull(player.getAttribute(Attribute.GENERIC_MAX_HEALTH)).getValue();
        if(b==null){b=Bukkit.createBossBar("",BarColor.RED,BarStyle.SEGMENTED_10);b.addPlayer(player);bars.put(player.getUniqueId(),b);}
        b.setVisible(true);b.setTitle("§c♥ "+(int)Math.ceil(player.getHealth())+" / "+(int)max+"   §6Lv."+p.playerLevel(player)+" §f"+p.jobLabel(player));b.setProgress(Math.max(0,Math.min(1,player.getHealth()/max)));
        if(focused(player)){
            CombatFeed feed=recentDamage.get(player.getUniqueId());
            if(feed!=null&&feed.render(nowMillis()).isEmpty())recentDamage.remove(player.getUniqueId());
            return;
        }
        LivingEntity target=flag(player,"target")?target(player):null;
        if(target==null||target.getPersistentDataContainer().has(creatureBoss,PersistentDataType.BYTE))clearTarget(player);else{
            String title=target.getCustomName();if(title==null||title.isBlank())title="§f"+target.getType().name().replace('_',' ');
            double targetMax=Objects.requireNonNull(target.getAttribute(Attribute.GENERIC_MAX_HEALTH)).getValue();
            BossBar targetBar=targetBars.computeIfAbsent(player.getUniqueId(),id->{BossBar created=Bukkit.createBossBar("",BarColor.PURPLE,BarStyle.SEGMENTED_12);created.addPlayer(player);return created;});
            boolean playerTarget=target instanceof Player;
            targetBar.setColor(playerTarget?BarColor.BLUE:BarColor.PURPLE);
            if(playerTarget)title="⚔ "+title+" · "+p.jobLabel((Player)target);
            targetBar.setVisible(true);targetBar.setTitle((playerTarget?"§9⚔ ":"§5◆ ")+title+" §f"+(int)Math.ceil(target.getHealth())+" / "+(int)Math.ceil(targetMax)+" HP");targetBar.setProgress(Math.max(0,Math.min(1,target.getHealth()/targetMax)));
        }
        CombatFeed feed=recentDamage.get(player.getUniqueId());
        if(feed!=null){
            String summary=feed.render(nowMillis());
            if(!summary.isEmpty()){player.sendActionBar(summary);return;}
            recentDamage.remove(player.getUniqueId());
        }
        if(target!=null){
            String title=target.getCustomName();if(title==null||title.isBlank())title="§f"+target.getType().name().replace('_',' ');
            double targetMaxHealth=Objects.requireNonNull(target.getAttribute(Attribute.GENERIC_MAX_HEALTH)).getValue();
            player.sendActionBar("§c⚔ "+title+" §f"+(int)Math.ceil(target.getHealth())+"/"+(int)Math.ceil(targetMaxHealth)+" HP §8| §bMP "+p.mana(player)+"/"+p.maxMana(player)+" §8| §eR "+p.cooldownLabel(player,0)+" §eSR "+p.cooldownLabel(player,1)+" §eF "+p.cooldownLabel(player,2)+" §eU "+p.cooldownLabel(player,3));
        }else player.sendActionBar("§b◆ MP "+p.mana(player)+"/"+p.maxMana(player)+" §3"+meter(p.mana(player),p.maxMana(player))+"  §eEXP "+p.experience(player)%100+"% §7| §fR "+p.cooldownLabel(player,0)+" §fSR "+p.cooldownLabel(player,1)+" §fF "+p.cooldownLabel(player,2)+" §fU "+p.cooldownLabel(player,3)+" §8| §7Shift+Q");
    }
    private void clearTarget(Player player){BossBar targetBar=targetBars.remove(player.getUniqueId());if(targetBar!=null){targetBar.removeAll();targetBar.setVisible(false);}}
    private LivingEntity target(Player player){
        Monster mob=p.creatures().trace(player,18,0,false).first();
        return mob!=null?mob:playerTarget(player);
    }
    private Player playerTarget(Player viewer){
        Location eye=viewer.getEyeLocation();
        org.bukkit.util.RayTraceResult hit=viewer.getWorld().rayTraceEntities(eye,eye.getDirection(),18,.35,
            entity->entity instanceof Player other&&other!=viewer&&!other.isDead()&&other.isValid()
                &&(other.getGameMode()==GameMode.SURVIVAL||other.getGameMode()==GameMode.ADVENTURE));
        return hit!=null&&hit.getHitEntity() instanceof Player other?other:null;
    }
    private String meter(int value,int max){int f=Math.max(0,Math.min(10,10*value/Math.max(1,max)));return "§b"+"▰".repeat(f)+"§8"+"▱".repeat(10-f);}
    private static long nowMillis(){return System.nanoTime()/1_000_000L;}

    void markCritical(EntityDamageByEntityEvent event,boolean critical){
        if(critical)criticalDamage.add(event);
    }

    private void feedback(Player player,double amount,boolean outgoing,boolean critical){
        CombatFeed feed=recentDamage.computeIfAbsent(player.getUniqueId(),id->new CombatFeed());
        String summary=feed.hit(nowMillis(),amount,outgoing,critical);
        if(focused(player))combatMessage(player,feed.snapshot(outgoing));
        else player.sendActionBar(summary);
    }

    void damage(Player player,Entity mob,double amount,boolean critical){
        if(!flag(player,"damage")||!Double.isFinite(amount)||amount<=0)return;
        feedback(player,amount,true,critical);
        String number=CombatFeed.number(amount);
        double height=mob.getHeight()+.65;
        String model=mob.getPersistentDataContainer().get(new NamespacedKey(p,"creature_model"),PersistentDataType.STRING);
        if(model!=null)height=Math.max(height,model.equals("treant")?4.3:model.equals("hornbeast")?2.9:2.8);
        Location l=mob.getLocation().add((Math.random()-.5)*.6,height,(Math.random()-.5)*.6);
        floatDamage(player,l,(critical?"§6§l✦ ":"§e§l")+number);
    }
    @EventHandler(ignoreCancelled=true,priority=EventPriority.MONITOR)
    public void incomingDamage(org.bukkit.event.entity.EntityDamageByEntityEvent event){
        if(!(event.getEntity() instanceof Player target)||event.getFinalDamage()<=0||!flag(target,"damage"))return;
        Entity attacker=event.getDamager();
        if(attacker instanceof Projectile projectile&&projectile.getShooter() instanceof Entity shooter)attacker=shooter;
        if(!(attacker instanceof Monster)&&!(attacker instanceof Player))return;
        String number=CombatFeed.number(event.getFinalDamage());
        boolean critical=criticalDamage.remove(event);
        feedback(target,event.getFinalDamage(),false,critical);
        // Place the loss in front of the camera so first-person players can read it.
        Location eye=target.getEyeLocation();
        var forward=eye.getDirection();
        var right=new org.bukkit.util.Vector(-Math.cos(Math.toRadians(eye.getYaw())),0,-Math.sin(Math.toRadians(eye.getYaw())));
        Location label=eye.clone().add(forward.multiply(2.4)).add(right.multiply(.55)).subtract(0,.42,0);
        floatDamage(target,label,(critical?"§6§l✦ -":"§c§l-")+number);
    }
    private void floatDamage(Player viewer,Location location,String textValue){
        if(damageTexts.size()>=100)return;
        try{
            TextDisplay text=location.getWorld().spawn(location,TextDisplay.class,d->{d.setText(textValue);d.setBillboard(Display.Billboard.CENTER);d.setShadowed(true);d.setSeeThrough(true);d.setDefaultBackground(false);d.setBackgroundColor(Color.fromARGB(0,0,0,0));d.setTextOpacity((byte)-1);d.setPersistent(false);d.setViewRange(4);d.setVisibleByDefault(false);d.setBrightness(new Display.Brightness(15,15));});
            damageTexts.add(text);
            viewer.showEntity(p,text);
            int[] age={0};org.bukkit.scheduler.BukkitTask[] fade={null};
            fade[0]=Bukkit.getScheduler().runTaskTimer(p,()->{
                if(!text.isValid()||!viewer.isOnline()||viewer.getWorld()!=text.getWorld()||!flag(viewer,"damage")||++age[0]>=36){text.remove();damageTexts.remove(text);fade[0].cancel();return;}
                text.teleport(text.getLocation().add(0,.018,0));
                if(age[0]>20)text.setTextOpacity((byte)Math.max(0,255-(age[0]-20)*16));
            },1L,1L);
        }catch(RuntimeException ex){p.getLogger().warning("Floating damage display unavailable: "+ex.getMessage());}
    }
    private static final class Menu implements InventoryHolder{Inventory inv;JournalHunt hunt;final String page;Menu(String page){this.page=page;}public Inventory getInventory(){return inv;}}
    private ItemStack icon(Material material,int cmd,String title,String... lore){
        ItemStack i=new ItemStack(material);ItemMeta m=i.getItemMeta();m.setDisplayName(title);m.setLore(List.of(lore));if(cmd>0)m.setCustomModelData(cmd);m.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);i.setItemMeta(m);return i;
    }
    private ItemStack button(int id,String title,String... lore){return icon(Material.PAPER,9100+id,title,lore);}
    private void journal(Inventory inv,Player player,Menu menu){
        int[] kills=Bestiary.counts(p,player);
        menu.hunt=JournalHunt.read(p,player,kills);
        int claimed=0,ready=0;
        for(int slot=10;slot<=34;slot++){
            var medal=JournalMedal.at(slot);
            if(medal==null)continue;
            boolean paid=Bestiary.claimed(p,player,medal),earned=medal.eligible(kills);
            if(paid)claimed++;
            else if(earned)ready++;
            var lore=new ArrayList<String>();
            lore.add("§7종마다 "+medal.goal()+"회 이상 · "+medal.progress(kills)+"/"+(medal.end()-medal.start())+"종");
            if(medal.group()<6){
                for(int i=medal.start();i<medal.end();i++)
                    lore.add((kills[i]>=medal.goal()?"§a✔ ":"§7□ ")+Bestiary.LABELS.get(i)+" §f"+kills[i]+"회");
            }else{
                for(int g=0;g<6;g++){
                    var part=new JournalMedal(g,medal.tier());
                    lore.add((part.eligible(kills)?"§a✔ ":"§7□ ")+part.title()+" · "+part.progress(kills)+"/"+(part.end()-part.start()));
                }
            }
            lore.add("§6"+medal.gold()+" G · 강화 결정 "+medal.shards()+"개");
            lore.add(paid?"§8수령 완료":earned?"§a좌클릭하여 수령":"§7목표 미달");
            boolean tracking=menu.hunt!=null&&menu.hunt.medal().equals(medal);
            if(!paid)lore.add(tracking?"§b추적 중 · 우클릭 해제":"§b우클릭 · 사냥 목표 추적");
            Material metal=switch(medal.tier()){
                case 0->Material.COPPER_INGOT;
                case 1->Material.IRON_INGOT;
                default->Material.GOLD_INGOT;
            };
            inv.setItem(slot,icon(paid?Material.LIME_DYE:metal,0,(paid?"§8":earned?"§a":"§f")+medal.title(),lore.toArray(String[]::new)));
        }
        inv.setItem(4,icon(Material.WRITABLE_BOOK,0,"§6몬스터 도감 · "+Arrays.stream(kills).filter(n->n>0).count()+"/24종",
            "§f메달 수령 "+claimed+"/21 · §a수령 가능 "+ready+"개",
            "§7위에서부터 동 1회 · 은 5회 · 금 15회",
            "§7맨 오른쪽은 전체 24종 달성 보상입니다.",
            "§7보상은 각 1회 · 가방 초과분은 보상함으로"));
        if(menu.hunt!=null){
            var hunt=menu.hunt;
            boolean dungeon=DungeonObjective.THEMES.contains(hunt.destination());
            inv.setItem(39,icon(Material.COMPASS,0,"§a추적 · "+hunt.medal().title(),
                "§f"+hunt.line(kills),hunt.done()?"§e메달 좌클릭으로 보상 수령":dungeon?"§e클릭하면 해당 던전 선택":"§e클릭하면 사냥터로 이동",
                "§7진행 막대는 전체 목표 처치 수 기준"));
            inv.setItem(41,icon(Material.ARROW,0,"§b다음 미완료 몬스터","§7좌클릭 · 대상 변경","§7우클릭 · 추적 해제"));
        }else inv.setItem(39,icon(Material.COMPASS,0,"§7추적 중인 메달 없음","§b메달을 우클릭해 추적하세요."));
        inv.setItem(37,button(11,"§b사냥터 지도"));
        inv.setItem(43,button(14,"§d봉인 던전"));
    }

    void open(Player player,String page){
        Menu h=new Menu(page);Inventory i=Bukkit.createInventory(h,page.equals("world")?54:45,"§8JSP §6◆ §0"+switch(page){case "journal"->"몬스터 도감";case "world"->"대륙 월드맵";case "class"->"직업 선택";case "skills"->"스킬";case "settings"->"환경 설정";case "character"->"캐릭터";case "first"->"첫 모험 안내";default->"모험가 메뉴";});h.inv=i;
        ItemStack pane=icon(Material.BLACK_STAINED_GLASS_PANE,0," ");for(int a=0;a<i.getSize();a++)i.setItem(a,pane);
        if(!page.equals("world"))for(int a:new int[]{0,8,36,44})i.setItem(a,icon(Material.YELLOW_STAINED_GLASS_PANE,0," "));
        if(page.equals("main")){
            i.setItem(4,button(0,"§6"+player.getName()+" §fLv."+p.playerLevel(player),"§7"+p.jobLabel(player),"§eEXP "+p.experience(player)%100+"%"));
            i.setItem(11,button(1,"§b캐릭터","§7능력치, 재화, 장비"));
            i.setItem(13,button(2,"§e직업","§7직업 변경 및 무기 지급"));
            i.setItem(15,button(3,"§d스킬","§7현재 스킬 및 조작법"));
            i.setItem(22,button(11,"§e지역 지도","§7사냥터 이동, 레벨 및 지역 정보"));
            i.setItem(20,button(0,"§6모험가 길드","§7의뢰 확인 및 마을 안내"));
            i.setItem(24,button(13,"§e퀘스트 일지","§7메인 스토리, 서브 퀘스트, 일일 의뢰"));
            i.setItem(18,icon(Material.BOOK,0,"§a몬스터 도감","§7처치 기록 · 서식지 · 메달 보상"));
            i.setItem(26,button(14,"§5봉인 던전","§7솔로 도전 · 4개 전투 구역"));
            i.setItem(27,button(13,"§6첫 모험 안내","§7의뢰 → 안개 숲 → 공방 → 봉인 던전"));
            i.setItem(29,button(4,"§6장비 공방","§7가방에서 장비 선택 · 강화, 재련, 분해"));
            i.setItem(31,button(5,"§a환경 설정","§7HUD, 피해량, 리소스팩"));
            i.setItem(33,button(6,"§b리소스팩 다시 받기","§7무기와 UI 외형 적용"));
            i.setItem(35,p.dungeon().inbox().icon(player));
            i.setItem(40,button(7,"§c닫기"));
        }else{
            i.setItem(page.equals("world")?49:40,button(7,"§e뒤로 가기"));
            if(page.equals("first")){
                i.setItem(11,button(13,"§e첫 번째 사냥 의뢰","§7RPG 몬스터 5마리 처치",p.town().firstHuntStatus(player),"§7보상: 강화 가능한 직업 무기와 재료"));
                i.setItem(13,button(11,"§a안개 숲으로 이동","§7Lv.1 사냥터 · 장비와 경험치 획득"));
                i.setItem(15,button(3,"§d전투 조작법","§7R / 우클릭: 주력기","§7궁수 · 보조 손에 화살을 들면 우클릭은 일반 사격","§7G / Shift+우클릭: 보조기","§7V / F: 회피","§7X / Shift+F: 궁극기 · Lv.10","§e클릭: 스킬 성장과 실제 범위 확인"));
                i.setItem(20,button(4,"§6장비 공방","§7강화·재련과 새 장비 성장",p.equipment().hasReadyWeapon(player)?"§a+1 이상 강화 무기 장착":"§e공방 → 가방에서 장비 선택 → 길드 수습 무기","§7첫 강화: 30 G · 결정 2개 · 성공률 100%"));
                i.setItem(22,button(14,"§5첫 던전 도전","§7침묵 석실 · 일반 난이도 권장","§7권장 Lv.5 · 직업 무기 +1 이상","§7입장 전에 도전 준비 상태 확인"));
                i.setItem(24,button(6,"§b리소스팩 다시 받기","§7모델이 기본 외형으로 보일 때 사용"));
                i.setItem(31,button(13,"§e다음 추천 목표",!p.town().firstHuntClaimed(player)?p.town().firstHuntStatus(player):!p.equipment().hasReadyWeapon(player)?"§e수습 무기를 장착하고 +1 강화":"§a일반 던전 도전 또는 퀘스트 일지","§7클릭하여 다음 목표 메뉴로 이동"));
            }
            if(page.equals("world"))p.regions().fill(i,player);
            if(page.equals("class"))for(int a=0;a<8;a++)i.setItem((a<4?10:19)+(a%4)*2,icon(materials[a],1000+a*10,"§6"+labels[a]+(jobs[a].equals(p.playerJob(player))?" §a[선택됨]":""),"§7"+primary[a],"§7"+secondary[a],"§e클릭하여 직업 선택"));
            if(page.equals("character")){
                i.setItem(13,button(0,"§6"+player.getName(),"§fLv."+p.playerLevel(player)+" "+p.jobLabel(player),"§cHP "+(int)Math.ceil(player.getHealth()),"§bMP "+p.mana(player)+"/"+p.maxMana(player)));
                i.setItem(22,button(1,"§e장비 능력치",p.equipment().statsLines(player).toArray(String[]::new)));
                ItemStack hand=player.getInventory().getItemInMainHand();if(!hand.getType().isAir())i.setItem(29,hand.clone());
            }
            if(page.equals("journal"))journal(i,player,h);
            if(page.equals("skills"))p.progression().fill(i,player);
            if(page.equals("settings")){
                i.setItem(11,button(5,"§fHUD "+(flag(player,"hud")?"§aON":"§cOFF")));
                i.setItem(13,button(8,"§f피해량 표시 "+(flag(player,"damage")?"§aON":"§cOFF")));
                i.setItem(15,button(6,"§f접속 시 리소스팩 "+(flag(player,"pack")?"§aON":"§cOFF")));
                i.setItem(17,button(9,"§f타겟 몬스터 정보 "+(flag(player,"target")?"§aON":"§cOFF"),"§7바라보는 몬스터의 HP 표시"));
                i.setItem(31,button(6,"§b리소스팩 다시 받기"));
            }
        }
        player.openInventory(i);
    }
    @EventHandler public void click(InventoryClickEvent e){
        if(!(e.getView().getTopInventory().getHolder() instanceof Menu h))return;
        e.setCancelled(true);if(!(e.getWhoClicked() instanceof Player player)||e.getRawSlot()<0||e.getRawSlot()>=(e.getView().getTopInventory().getHolder() instanceof Menu menu&&menu.page.equals("world")?54:45))return;
        int slot=e.getRawSlot();boolean shift=e.isShiftClick();
        boolean trophiesOnly=e.getClick()==ClickType.RIGHT;
        if(h.page.equals("journal")&&e.getClick()!=ClickType.LEFT&&!trophiesOnly)return;
        if(h.page.equals("main")&&slot==35&&!trophiesOnly&&e.getClick()!=ClickType.LEFT)return;
        Bukkit.getScheduler().runTask(p,()->{
            if(!player.isOnline()||player.isDead()||player.getOpenInventory().getTopInventory().getHolder()!=h)return;
            if(slot==(h.page.equals("world")?49:40)){if(h.page.equals("main"))player.closeInventory();else open(player,"main");return;}
            switch(h.page){
                case "first" -> {
                    switch(slot){
                        case 11 -> p.town().open(player,"guild");
                        case 13 -> {player.closeInventory();p.regions().travel(player,"woods");}
                        case 15 -> open(player,"skills");
                        case 20 -> p.equipment().open(player);
                        case 22 -> p.dungeon().open(player);
                        case 24 -> {player.closeInventory();sendPack(player);}
                        case 31 -> {if(!p.town().firstHuntClaimed(player))p.town().open(player,"guild");else if(!p.equipment().hasReadyWeapon(player))p.equipment().open(player);else p.dungeon().open(player);}
                    }
                }
                case "journal" -> {
                    var medal=JournalMedal.at(slot);
                    if(trophiesOnly){
                        if(slot==41)JournalHunt.save(p,player,null);
                        else if(medal!=null&&!Bestiary.claimed(p,player,medal)){
                            boolean remove=h.hunt!=null&&medal.equals(h.hunt.medal());
                            JournalHunt.save(p,player,remove?null:JournalHunt.resolve(medal.key(),"",Bestiary.counts(p,player)));
                        }else return;
                        huntHud(player,flag(player,"hud"));
                        open(player,"journal");
                        return;
                    }
                    if(slot==39||slot==41){
                        int[] kills=Bestiary.counts(p,player);
                        var hunt=JournalHunt.read(p,player,kills);
                        if(hunt==null||hunt.done())return;
                        if(!hunt.equals(h.hunt)){open(player,"journal");return;}
                        if(slot==41){
                            JournalHunt.save(p,player,hunt.next(kills));
                            huntHud(player,flag(player,"hud"));
                            open(player,"journal");
                        }else if(!p.dungeon().canRoute(player)||!RuinGuardians.playing(player)){
                            player.sendMessage("§c도전과 귀환을 마친 뒤 서바이벌 또는 모험 모드에서 이동하세요.");
                        }else if(DungeonObjective.THEMES.contains(hunt.destination())){
                            p.dungeon().selectForHunt(player,hunt.destination());
                        }else{
                            player.closeInventory();
                            p.regions().travel(player,hunt.destination());
                        }
                        return;
                    }
                    if(slot==37){open(player,"world");return;}
                    if(slot==43){p.dungeon().open(player);return;}
                    if(medal!=null){
                        Bestiary.claim(p,player,medal);
                        open(player,"journal");
                    }
                }
                case "main" -> {switch(slot){case 18->open(player,"journal");case 11->open(player,"character");case 13->open(player,"class");case 15->open(player,"skills");case 20->p.town().open(player,"guild");case 22->open(player,"world");case 24->p.story().open(player,"main");case 26->p.dungeon().open(player);case 27->open(player,"first");case 29->p.equipment().open(player);case 31->open(player,"settings");case 33->{player.closeInventory();sendPack(player);}case 35->{p.dungeon().inbox().claim(player,trophiesOnly);open(player,"main");}}}
                case "world" -> {String id=p.regions().idAt(slot);if(id!=null){player.closeInventory();p.regions().travel(player,id);}}
                case "class" -> {int idx=slot>=10&&slot<=16&&(slot-10)%2==0?(slot-10)/2:slot>=19&&slot<=25&&(slot-19)%2==0?4+(slot-19)/2:-1;if(idx>=0){player.performCommand("rpg class "+jobs[idx].toLowerCase(Locale.ROOT));open(player,"class");}}
                case "skills" -> {if(slot==31&&!shift){player.sendMessage("§e초기화는 Shift+클릭");return;}if(p.progression().click(player,slot))open(player,"skills");}
                case "settings" -> {if(slot==31){player.closeInventory();sendPack(player);}else if(slot==11||slot==13||slot==15||slot==17){toggle(player,slot==11?"hud":slot==13?"damage":slot==15?"pack":"target");open(player,"settings");}}
            }
        });
    }
    @EventHandler public void drag(InventoryDragEvent e){if(e.getView().getTopInventory().getHolder() instanceof Menu)e.setCancelled(true);}
}

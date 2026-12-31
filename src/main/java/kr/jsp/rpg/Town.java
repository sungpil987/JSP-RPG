package kr.jsp.rpg;

import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

final class Town implements Listener {
    private static final String WORLD="jsp_haven";
    private boolean custom(){return p.getConfig().getBoolean("town.custom.enabled",false);}
    private String worldName(){return custom()?p.getConfig().getString("town.custom.world",""):p.getConfig().getString("town.world",WORLD);}
    private String spawnPath(){return custom()?"town.custom.spawn":"town";}
    private String npcPath(String role){return (custom()?"town.custom.npcs.":"town.npcs.")+role;}
    private boolean ready(){return custom()?arrival()!=null:status().equals("ready");}
    private static final String[] ROLES={"guide","smith","merchant","guild"};
    private static final String[] NAMES={"엘린 · 마을 안내인","브람 · 대장장이","미라 · 상인","로웬 · 모험가 길드"};
    private static final Villager.Profession[] JOBS={Villager.Profession.LIBRARIAN,Villager.Profession.TOOLSMITH,Villager.Profession.FARMER,Villager.Profession.CARTOGRAPHER};
    private final RpgPlugin p;private final NamespacedKey npc;
    Town(RpgPlugin plugin){p=plugin;npc=new NamespacedKey(p,"town_npc");}
    boolean isTown(World w){return w!=null&&w.getName().equals(worldName());}
    boolean isReadyTown(World w){return isTown(w)&&ready();}
    String diagnostic(){Plugin we=Bukkit.getPluginManager().getPlugin("WorldEdit");return "마을 상태="+status()+" / 월드="+worldName()+" / schem="+schematic().isFile()+" / WorldEdit="+(we!=null&&we.isEnabled());}
    private String status(){return p.getConfig().getString("town.status","new");}
    private void status(String s){p.getConfig().set("town.status",s);p.saveConfig();}
    private File schematic(){File verified=new File(p.getDataFolder(),"maps/haven-compat.schem");return verified.isFile()?verified:new File(p.getDataFolder(),"maps/haven.schem");}
    Location arrival(){
                String name=worldName();
        if(name.isBlank())return null;
        World w=Bukkit.getWorld(name);
        if(w==null||!custom()&&!status().equals("ready"))return null;
        String path=spawnPath();
        if(custom()&&(!p.getConfig().contains(path+".x")||!p.getConfig().contains(path+".y")
            ||!p.getConfig().contains(path+".z")))return w.getSpawnLocation();
        return new Location(w,p.getConfig().getDouble(path+".x"),p.getConfig().getDouble(path+".y"),p.getConfig().getDouble(path+".z"),p.getConfig().getInt(path+".yaw",0),0);
    }
    void start(){
        Bukkit.getScheduler().runTask(p,()->{
            if(custom()){
                String name=worldName();
                if(name.isBlank()||!new File(Bukkit.getWorldContainer(),name+"/level.dat").isFile()){
                    p.getLogger().warning("Custom town world is missing level.dat: "+name);
                    return;
                }
                World w=Bukkit.getWorld(name);
                if(w==null)w=Bukkit.createWorld(new WorldCreator(name));
                if(w!=null)ensureNpcs(w);
                return;
            }
            if(status().equals("ready")){
                World w=Bukkit.getWorld(worldName());
                if(w==null&&new File(Bukkit.getWorldContainer(),worldName()+"/level.dat").isFile())w=Bukkit.createWorld(new WorldCreator(worldName()));
                if(w!=null){configure(w);ensureNpcs(w);}
                else p.getLogger().warning("Town world missing. Restore jsp_haven from backup.");
            }else if(schematic().isFile()){
                if(status().equals("new")){if(new File(Bukkit.getWorldContainer(),worldName()).exists())retry(null);else importMap(null);}
                else if(status().equals("failed")||status().equals("importing")){if(!p.getConfig().getBoolean("town.quality-retry-091",false)){p.getConfig().set("town.quality-retry-091",true);p.saveConfig();retry(null);}else p.getLogger().warning("Town previous import incomplete. OP /rpg town retry starts a new isolated world. "+diagnostic());}
            }else p.getLogger().warning("Town schematic missing. "+diagnostic());
        });
    }
    private void report(Player player,String message){p.getLogger().info(message);if(player!=null)player.sendMessage("§6[JSP] §f"+message);}
    void retry(Player player){
        if(custom()){report(player,"커스텀 마을 모드에서는 자동 가져오기를 사용하지 않습니다.");return;}
        if(status().equals("ready")){report(player,"마을이 이미 준비되어 있습니다. 재가져오지 않습니다.");return;}
        if(!schematic().isFile()){report(player,"마을 파일 없음. setup-town.bat을 실행하세요.");return;}
        String name="jsp_haven_retry_"+System.currentTimeMillis();
        p.getConfig().set("town.world",name);p.getConfig().set("town.npcs",null);status("new");importMap(player);
    }
    void importMap(Player player){
        if(custom()){report(player,"커스텀 마을 모드에서는 자동 가져오기를 사용하지 않습니다.");return;}
        if(!status().equals("new")||new File(Bukkit.getWorldContainer(),worldName()).exists()||Bukkit.getWorld(worldName())!=null){report(player,"기존 마을 또는 가져오기 기록이 있습니다. 덮어쓰지 않습니다.");return;}
        Plugin we=Bukkit.getPluginManager().getPlugin("WorldEdit");
        if(we==null||!we.isEnabled()||!schematic().isFile()){report(player,"WorldEdit와 maps/haven.schem이 필요합니다. setup-town.bat을 실행하세요.");return;}
        if(schematic().length()>16_000_000){report(player,"스키매틱 파일이 너무 큽니다.");return;}
        World w=null;
        try{
            // Read the public WorldEdit 7.2 API via the installed plugin classloader.
            ClassLoader cl=we.getClass().getClassLoader();
            String prefix="com.sk89q.worldedit.";
            Class<?> formats=cl.loadClass(prefix+"extent.clipboard.io.ClipboardFormats");
            Class<?> format=cl.loadClass(prefix+"extent.clipboard.io.ClipboardFormat");
            Class<?> reader=cl.loadClass(prefix+"extent.clipboard.io.ClipboardReader");
            Class<?> clipboard=cl.loadClass(prefix+"extent.clipboard.Clipboard");
            Class<?> vec=cl.loadClass(prefix+"math.BlockVector3");
            Class<?> extent=cl.loadClass(prefix+"extent.Extent");
            Class<?> weWorld=cl.loadClass(prefix+"world.World");
            Class<?> holder=cl.loadClass(prefix+"session.ClipboardHolder");
            Class<?> builder=cl.loadClass(prefix+"session.PasteBuilder");
            Class<?> operation=cl.loadClass(prefix+"function.operation.Operation");
            Class<?> operations=cl.loadClass(prefix+"function.operation.Operations");
            Class<?> worldEdit=cl.loadClass(prefix+"WorldEdit");
            Object fmt=formats.getMethod("findByFile",File.class).invoke(null,schematic());
            if(fmt==null)throw new IOException("Unsupported schematic format");
            Object cb;
            try(InputStream input=new FileInputStream(schematic())){
                Object rd=format.getMethod("getReader",InputStream.class).invoke(fmt,input);
                try{cb=reader.getMethod("read").invoke(rd);}finally{((AutoCloseable)rd).close();}
            }
            Object dims=clipboard.getMethod("getDimensions").invoke(cb);
            int width=(int)vec.getMethod("getBlockX").invoke(dims),height=(int)vec.getMethod("getBlockY").invoke(dims),depth=(int)vec.getMethod("getBlockZ").invoke(dims);
            if(width<=0||height<=0||depth<=0||width>256||height>128||depth>256||(long)width*height*depth>3_000_000L)throw new IOException("Unsupported schematic dimensions");
            Object min=clipboard.getMethod("getMinimumPoint").invoke(cb);
            clipboard.getMethod("setOrigin",vec).invoke(cb,min);
            status("importing");
            report(player,"별도 마을 월드에 건축물 가져오는 중. 기존 월드는 변경하지 않습니다.");
            w=Bukkit.createWorld(new WorldCreator(worldName()).type(WorldType.FLAT).generateStructures(false));
            if(w==null)throw new IOException("World creation failed");
            configure(w);
            w.setKeepSpawnInMemory(false);
            Object adapted=cl.loadClass(prefix+"bukkit.BukkitAdapter").getMethod("adapt",World.class).invoke(null,w);
            Object engine=worldEdit.getMethod("getInstance").invoke(null);
            Object edit=worldEdit.getMethod("newEditSession",weWorld).invoke(engine,adapted);
            try{
                Object h=holder.getConstructor(clipboard).newInstance(cb);
                Object b=holder.getMethod("createPaste",extent).invoke(h,edit);
                Object point=vec.getMethod("at",int.class,int.class,int.class).invoke(null,0,64,0);
                b=builder.getMethod("to",vec).invoke(b,point);
                b=builder.getMethod("ignoreAirBlocks",boolean.class).invoke(b,false);
                b=builder.getMethod("copyEntities",boolean.class).invoke(b,false);
                Object op=builder.getMethod("build").invoke(b);
                operations.getMethod("complete",operation).invoke(null,op);
            }finally{((AutoCloseable)edit).close();}
            Location spawn=chooseSpawn(w,width,height,depth);
            if(spawn==null)spawn=fallbackSpawn(w,width,height,depth);
            if(spawn==null)throw new IOException("No safe plaza found; use administrator setup with an inspected map");
            w.setSpawnLocation(spawn);
            var border=w.getWorldBorder();border.setCenter(width/2.0,depth/2.0);border.setSize(Math.max(width,depth)+20);
            p.getConfig().set("town.x",spawn.getX());p.getConfig().set("town.y",spawn.getY());p.getConfig().set("town.z",spawn.getZ());
            w.save();status("ready");ensureNpcs(w);
            report(player,"은빛 쉼터 가져오기 완료. 지역 지도에서 이동할 수 있습니다.");
        }catch(Exception|LinkageError ex){
            if(status().equals("importing"))status("failed");
            p.getLogger().log(java.util.logging.Level.SEVERE,"Town import failed; existing world preserved.",ex);
            report(player,"마을 가져오기에 실패했습니다. latest.log를 확인하세요. 기존 월드는 유지됩니다.");
        }
    }
    private void configure(World w){
        w.setDifficulty(Difficulty.PEACEFUL);w.setPVP(false);w.setGameRule(GameRule.DO_MOB_SPAWNING,false);
        w.setGameRule(GameRule.DO_DAYLIGHT_CYCLE,false);w.setGameRule(GameRule.DO_WEATHER_CYCLE,false);w.setGameRule(GameRule.MOB_GRIEFING,false);w.setGameRule(GameRule.DO_FIRE_TICK,false);w.setTime(1000);w.setStorm(false);
    }
    private boolean clear(World w,int x,int y,int z){
        if(y<=w.getMinHeight()||y+2>=w.getMaxHeight())return false;
        var floor=w.getBlockAt(x,y-1,z);var feet=w.getBlockAt(x,y,z);var head=w.getBlockAt(x,y+1,z);
        return floor.getType().isSolid()&&!floor.isLiquid()&&floor.getType()!=Material.MAGMA_BLOCK&&floor.getType()!=Material.CACTUS&&feet.isPassable()&&head.isPassable()&&!feet.isLiquid()&&!head.isLiquid();
    }
    private Location chooseSpawn(World w,int width,int height,int depth){
        Set<Material> paths=EnumSet.of(Material.DIRT_PATH,Material.GRAVEL,Material.COARSE_DIRT,Material.STONE_BRICKS,Material.MOSSY_STONE_BRICKS,Material.POLISHED_ANDESITE);
        Location best=null;double score=Double.MAX_VALUE;
        for(int x=4;x<width-4;x+=3)for(int z=4;z<depth-4;z+=3)for(int y=65;y<64+height-2;y++){
            if(!paths.contains(w.getBlockAt(x,y-1,z).getType())||!clear(w,x,y,z)||!clear(w,x+1,y,z)||!clear(w,x-1,y,z)||!clear(w,x,y,z+1)||!clear(w,x,y,z-1))continue;
            double s=Math.hypot(x-width/2.0,z-depth/2.0)+(y-64)*2.5;
            if(s<score){score=s;best=new Location(w,x+.5,y,z+.5);}
            break;
        }
        return best;
    }
    private Location fallbackSpawn(World w,int width,int height,int depth){
        for(int x=2;x<width-2;x+=2)for(int z=2;z<depth-2;z+=2)for(int y=65;y<64+height;y++)if(clear(w,x,y,z)&&clear(w,x+1,y,z)&&clear(w,x,y,z+1))return new Location(w,x+.5,y,z+.5);
        return null;
    }
    private Location near(Location at,int dx,int dz){
        World w=at.getWorld();int y=at.getBlockY();
        for(int radius=0;radius<=5;radius++)for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++)for(int off:new int[]{0,1,-1,2,-2}){
            int xx=at.getBlockX()+dx+x,zz=at.getBlockZ()+dz+z;
            if(clear(w,xx,y+off,zz))return new Location(w,xx+.5,y+off,zz+.5);
        }
        return null;
    }
    private int index(String role){return Arrays.asList(ROLES).indexOf(role);}
    private void ensureNpcs(World w){
        Location a=arrival();if(a==null)return;
        int[][] offsets={{3,0},{-3,0},{0,3},{0,-3}};
        for(int i=0;i<ROLES.length;i++){
            String key=npcPath(ROLES[i]);String uuid=p.getConfig().getString(key+".uuid","");
            Location loc=p.getConfig().contains(key+".x")?new Location(w,p.getConfig().getDouble(key+".x"),p.getConfig().getDouble(key+".y"),p.getConfig().getDouble(key+".z")):near(a,offsets[i][0],offsets[i][1]);
            if(loc==null)continue;
            if(custom()&&!clear(w,loc.getBlockX(),loc.getBlockY(),loc.getBlockZ())){
                p.getLogger().warning("Invalid custom town NPC position: "+ROLES[i]);
                continue;
            }
            if(custom()&&p.getConfig().contains(key+".placed-x"))
                w.getChunkAt(p.getConfig().getInt(key+".placed-x")>>4,p.getConfig().getInt(key+".placed-z")>>4).load();
            loc.getChunk().load();
            try{Entity existing=Bukkit.getEntity(UUID.fromString(uuid));if(existing instanceof Villager&&w.equals(existing.getWorld())&&ROLES[i].equals(existing.getPersistentDataContainer().get(npc,PersistentDataType.STRING))){
                if(custom()&&existing.getLocation().distanceSquared(loc)>.01&&!existing.teleport(loc))continue;
                rememberNpcPosition(key,loc);
                continue;
            }}catch(IllegalArgumentException ignored){}
            spawnNpc(loc,i);
        }
        p.saveConfig();
    }
    private void spawnNpc(Location loc,int i){
        Villager vill=loc.getWorld().spawn(loc,Villager.class,n->{
            n.setAI(false);n.setInvulnerable(true);n.setSilent(true);n.setPersistent(true);n.setRemoveWhenFarAway(false);n.setAdult();n.setCollidable(false);
            n.setProfession(JOBS[i]);n.setCustomName("§6◆ "+NAMES[i]);n.setCustomNameVisible(true);n.getPersistentDataContainer().set(npc,PersistentDataType.STRING,ROLES[i]);
        });
        String k=npcPath(ROLES[i]);p.getConfig().set(k+".uuid",vill.getUniqueId().toString());p.getConfig().set(k+".x",loc.getX());p.getConfig().set(k+".y",loc.getY());p.getConfig().set(k+".z",loc.getZ());rememberNpcPosition(k,loc);
    }
    private void rememberNpcPosition(String key,Location loc){
        if(!custom())return;
        p.getConfig().set(key+".placed-x",loc.getBlockX());
        p.getConfig().set(key+".placed-z",loc.getBlockZ());
    }
    void place(Player player,String role){
        int i=index(role);
        if(i<0||!isTown(player.getWorld())||!ready()){player.sendMessage("§c마을 월드에서 guide|smith|merchant|guild를 지정하세요.");return;}
        String k=npcPath(role);String uuid=p.getConfig().getString(k+".uuid","");
        if(p.getConfig().contains(k+".x"))player.getWorld().getChunkAt((int)Math.floor(p.getConfig().getDouble(k+".x"))>>4,(int)Math.floor(p.getConfig().getDouble(k+".z"))>>4).load();
        try{Entity old=Bukkit.getEntity(UUID.fromString(uuid));if(old!=null&&role.equals(old.getPersistentDataContainer().get(npc,PersistentDataType.STRING)))old.remove();}catch(IllegalArgumentException ignored){}
        spawnNpc(player.getLocation(),i);p.saveConfig();player.sendMessage("§aNPC 위치 저장");
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true) public void interact(PlayerInteractEntityEvent e){
        if(e.getHand()!=EquipmentSlot.HAND)return;
        String role=e.getRightClicked().getPersistentDataContainer().get(npc,PersistentDataType.STRING);
        if(role==null||index(role)<0||!isReadyTown(e.getRightClicked().getWorld()))return;e.setCancelled(true);open(e.getPlayer(),role);
    }
    @EventHandler(ignoreCancelled=true) public void protect(BlockBreakEvent e){if(isReadyTown(e.getBlock().getWorld())&&e.getPlayer().getGameMode()!=GameMode.CREATIVE)e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true) public void protect(BlockPlaceEvent e){if(isReadyTown(e.getBlock().getWorld())&&e.getPlayer().getGameMode()!=GameMode.CREATIVE)e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true) public void protect(EntityDamageEvent e){if(isReadyTown(e.getEntity().getWorld()))e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true) public void protect(FoodLevelChangeEvent e){if(isReadyTown(e.getEntity().getWorld()))e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true) public void protect(PlayerInteractEvent e){
        if(!isReadyTown(e.getPlayer().getWorld())||e.getPlayer().getGameMode()==GameMode.CREATIVE||e.getClickedBlock()==null)return;
        if(e.getClickedBlock().getState() instanceof org.bukkit.inventory.InventoryHolder)e.setCancelled(true);
    }
    @EventHandler public void respawn(PlayerRespawnEvent e){Location a=arrival();if(a!=null&&isTown(e.getPlayer().getWorld()))e.setRespawnLocation(a);}
    private String quest(Player player){return p.playerPath(player)+".quests.first_hunt";}
    private int progress(Player player){return p.getConfig().getInt(quest(player)+".kills",0);}
    private String questState(Player player){return p.getConfig().getString(quest(player)+".state","new");}
    void onKill(Player player,int tier){
        if(tier<1||!questState(player).equals("active"))return;
        int n=Math.min(5,progress(player)+1);p.getConfig().set(quest(player)+".kills",n);p.changed();
        if(n==5){p.getConfig().set(quest(player)+".state","complete");player.sendTitle("§6의뢰 완료","§f길드에서 보상을 받으세요",10,45,10);}
        else player.sendMessage("§e[첫 사냥] "+n+"/5");
    }
    String firstHuntStatus(Player player){
        return switch(questState(player)){
            case "active" -> "§e진행 "+progress(player)+"/5";
            case "complete" -> "§a보상 수령 가능";
            case "claimed" -> "§8보상 수령 완료";
            default -> "§a길드에서 의뢰 수락";
        };
    }

    boolean firstHuntTracked(Player player){return questState(player).equals("active")||questState(player).equals("complete");}
    int firstHuntProgress(Player player){return Math.max(0,Math.min(5,progress(player)));}
    String firstHuntGoal(Player player){return questState(player).equals("complete")?"길드에서 보상 수령":"RPG 몬스터 "+firstHuntProgress(player)+"/5";}
    boolean firstHuntClaimed(Player player){return questState(player).equals("claimed");}

    private void claimFirstHunt(Player player){
        if(!player.isOnline()||player.isDead()||!questState(player).equals("complete"))return;
        p.getConfig().set(quest(player)+".state","claimed");
        p.equipment().awardFirstHuntWeapon(player);
        p.equipment().awardGold(player,150);
        p.equipment().awardShards(player,5);
        p.dungeon().inbox().deliver(player,new ItemStack(Material.COOKED_BEEF,8));
        player.saveData();
        p.saveNow();
        player.sendMessage("§6의뢰 보상 수령! §f직업 무기 · 150 골드 · 강화 결정 5개");
        player.sendMessage("§a추가 여행 식량 8개 · 수습 무기를 들고 공방에서 +1 강화하세요.");
    }

    private static final class Menu implements InventoryHolder {
        Inventory inv;final String role;Menu(String role){this.role=role;}public Inventory getInventory(){return inv;}
    }
    private ItemStack item(Material material,int id,String title,String... lore){
        ItemStack i=new ItemStack(material);ItemMeta m=i.getItemMeta();m.setDisplayName(title);m.setLore(List.of(lore));if(id>0)m.setCustomModelData(id);i.setItemMeta(m);return i;
    }
    void open(Player player,String role){
        if(index(role)<0)role="guide";
        Menu h=new Menu(role);Inventory inv=Bukkit.createInventory(h,45,"§8"+NAMES[index(role)]);h.inv=inv;
        for(int i=0;i<45;i++)inv.setItem(i,item(Material.BLACK_STAINED_GLASS_PANE,0," "));
        inv.setItem(4,item(Material.PAPER,9100,"§6"+NAMES[index(role)],"§7은빛 쉼터"));
        inv.setItem(36,item(Material.PAPER,9107,"§e통합 메뉴"));
        inv.setItem(44,item(Material.BARRIER,0,"§c닫기"));
        switch(role){
            case "guide" -> {
                inv.setItem(20,item(Material.PAPER,9111,"§6은빛 쉼터","§7지역 지도에서 이동","§7마을 건축물: Mossheart Village / BuildSchem"));
                inv.setItem(22,item(Material.PAPER,9112,"§b지역 지도","§7사냥터와 마을 이동"));
                inv.setItem(24,item(Material.PAPER,9100,"§e모험가 길드","§7첫 사냥 의뢰"));
                inv.setItem(13,item(Material.PAPER,9114,"§e엘린의 이야기","§7메인 스토리 및 서브 퀘스트"));
                inv.setItem(31,item(Material.GOLDEN_APPLE,0,"§a휴식","§7무료 체력 회복 · 마을에서만 가능"));
            }
            case "smith" -> inv.setItem(22,item(Material.PAPER,9104,"§e장비 공방","§7강화 · 재련 · 분해"));
            case "merchant" -> {
                inv.setItem(11,item(Material.COOKED_BEEF,0,"§f여행 식량 x8","§6가격: 20 골드"));
                inv.setItem(13,item(Material.GOLDEN_APPLE,0,"§e회복 사과 x1","§6가격: 50 골드"));
                inv.setItem(15,item(Material.AMETHYST_SHARD,0,"§d강화 결정 x3","§6가격: 45 골드"));
                inv.setItem(31,item(Material.GOLD_INGOT,0,"§6보유 골드: "+p.equipment().balance(player)));
            }
            case "guild" -> {
                String state=questState(player);
                inv.setItem(22,item(Material.PAPER,9103,"§e첫 번째 사냥", "§7RPG 몬스터 5마리 처치","§f진행 "+progress(player)+"/5","§6보상: 직업 무기 / 150 골드 / 강화 결정 5개 / 식량 8개",switch(state){case "new"->"§a클릭하여 수락";case "complete"->"§a클릭하여 보상 수령";case "claimed"->"§8완료";default->"§b진행 중";}));
                inv.setItem(31,item(Material.PAPER,9112,"§b사냥터 이동","§7안개 숲 추천"));
                inv.setItem(13,item(Material.PAPER,9113,"§e새 의뢰 및 메인 스토리","§7퀘스트 일지 열기"));
            }
        }
        if(role.equals("guild")||role.equals("merchant")){
            String blocked=arrowRestriction(player,role);
            inv.setItem(24,item(Material.ARROW,0,"§e사냥용 화살 x"+BUNDLE,
                "§6가격 "+PRICE+" 골드 · 잔액 "+p.equipment().balance(player)+" 골드",
                "§f보유 화살 "+arrows(player)+"개 · 보조 손 포함",
                "§7보조 손에 화살을 들고 활 우클릭",
                "§7가방이 차면 보상함으로 배송",
                blocked==null?"§a좌클릭으로 한 묶음 구매":"§c"+blocked));
        }
        player.openInventory(inv);
    }
    private static final int BUNDLE=16, PRICE=15;
    private int arrows(Player player){
        ItemStack off=player.getInventory().getItemInOffHand();
        int count=off.getType()==Material.ARROW?off.getAmount():0;
        for(ItemStack stack:player.getInventory().getStorageContents())
            if(stack!=null&&stack.getType()==Material.ARROW)count+=stack.getAmount();
        return count;
    }
    private String arrowRestriction(Player player,String role){
        if(p.dungeon().active(player))return "던전에서 나간 뒤 구매하세요.";
        if(role.equals("merchant")&&!isTown(player.getWorld()))return "마을 상인을 방문하세요.";
        if(role.equals("guild")&&!firstHuntClaimed(player))return "첫 사냥 보상 수령 후 길드 보급 가능";
        if(p.equipment().balance(player)<PRICE)return "골드가 부족합니다.";
        return null;
    }
    private void buyArrows(Player player,String role){
        String blocked=arrowRestriction(player,role);
        if(blocked!=null)player.sendMessage("§c"+blocked);
        else if(p.equipment().pay(player,PRICE)){
            p.dungeon().inbox().deliver(player,new ItemStack(Material.ARROW,BUNDLE));
            player.saveData();
            p.saveNow();
            player.sendMessage("§a화살 "+BUNDLE+"개 구매 · §6-"+PRICE+" 골드 · 잔액 "+p.equipment().balance(player)+" 골드");
        }
        open(player,role);
    }
    @EventHandler public void click(InventoryClickEvent e){
        if(!(e.getView().getTopInventory().getHolder() instanceof Menu h))return;e.setCancelled(true);
        if(!(e.getWhoClicked() instanceof Player player)||e.getRawSlot()<0||e.getRawSlot()>=45)return;
        if(e.getClick()!=ClickType.LEFT)return;
        int slot=e.getRawSlot();Bukkit.getScheduler().runTask(p,()->{
            if(!player.isOnline()||player.isDead()||player.getOpenInventory().getTopInventory().getHolder()!=h)return;
            if(slot==36){p.visuals().open(player,"main");return;}if(slot==44){player.closeInventory();return;}
            if(slot==24&&("guild".equals(h.role)||"merchant".equals(h.role))){
                buyArrows(player,h.role);
                return;
            }
            switch(h.role){
                case "guide" -> {if(slot==13)p.story().open(player,"main");else if(slot==20||slot==22)p.visuals().open(player,"world");else if(slot==24)open(player,"guild");else if(slot==31&&isTown(player.getWorld())){player.setHealth(Objects.requireNonNull(player.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH)).getValue());player.setFoodLevel(20);player.sendMessage("§a휴식을 취했습니다.");}}
                case "smith" -> {if(slot==22)p.equipment().open(player);}
                case "merchant" -> {if(slot==11||slot==13||slot==15){if(!isTown(player.getWorld())){player.sendMessage("§c마을 상인에게 방문하세요.");return;}int price=slot==11?20:slot==13?50:45;if(!p.equipment().pay(player,price)){player.sendMessage("§c골드가 부족합니다.");return;}if(slot==15)p.equipment().awardShards(player,3);else p.dungeon().inbox().deliver(player,new ItemStack(slot==11?Material.COOKED_BEEF:Material.GOLDEN_APPLE,slot==11?8:1));player.saveData();p.saveNow();open(player,"merchant");}}
                case "guild" -> {if(slot==13)p.story().open(player,"main");else if(slot==31)p.visuals().open(player,"world");else if(slot==22){String state=questState(player);if(state.equals("new")){p.getConfig().set(quest(player)+".state","active");p.getConfig().set(quest(player)+".kills",0);p.saveConfig();player.sendMessage("§a첫 번째 사냥 의뢰 수락!");}else if(state.equals("complete")){claimFirstHunt(player);}open(player,"guild");}}
            }
        });
    }
    @EventHandler public void drag(InventoryDragEvent e){if(e.getView().getTopInventory().getHolder() instanceof Menu)e.setCancelled(true);}
}

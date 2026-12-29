package kr.jsp.rpg;

import java.util.*;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

public final class RpgPlugin extends JavaPlugin implements Listener {
    private final Map<UUID, Long> cooldown = new HashMap<>();
    private NamespacedKey mobKey;
    private String path(Player p) { return "players." + p.getUniqueId(); }
    private String job(Player p) { return getConfig().getString(path(p)+".class", "warrior"); }
    private int xp(Player p) { return getConfig().getInt(path(p)+".xp", 0); }
    private int level(Player p) { return 1 + xp(p)/100; }
    @Override public void onEnable() {
        mobKey = new NamespacedKey(this, "test_mob");
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskTimer(this, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.sendActionBar("§6Lv."+level(p)+" §f"+(job(p).equals("mage")?"마법사":"전사")+" §cHP "+(int)Math.ceil(p.getHealth())+" §eEXP "+(xp(p)%100)+"/100");
            }
        }, 20L, 20L);
    }
    @Override public void onDisable() { saveConfig(); }
    @EventHandler public void onQuit(PlayerQuitEvent e) {
        cooldown.remove(e.getPlayer().getUniqueId()); saveConfig();
    }
    @EventHandler public void onDeath(EntityDeathEvent e) {
        Player p=e.getEntity().getKiller();
        if(p==null || !(e.getEntity() instanceof Monster)) return;
        int old=level(p);
        int reward=e.getEntity().getPersistentDataContainer().has(mobKey, PersistentDataType.BYTE)?50:15;
        getConfig().set(path(p)+".xp", xp(p)+reward); saveConfig();
        p.sendMessage("§a+"+reward+" RPG 경험치");
        if(level(p)>old) { p.sendTitle("§6LEVEL UP", "§f레벨 "+level(p), 5, 40, 10); p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1, 1); }
    }
    @Override public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if(!(sender instanceof Player p)) { sender.sendMessage("Use this command in game."); return true; }
        if(args.length==0) { p.sendMessage("§6[JSP-RPG] §fLv."+level(p)+" | "+job(p)+" | EXP "+xp(p)); p.sendMessage("§7/rpg class warrior|mage, /rpg skill"); return true; }
        switch(args[0].toLowerCase(Locale.ROOT)) {
            case "class" -> {
                if(args.length!=2 || !Set.of("warrior","mage").contains(args[1])) { p.sendMessage("§e/rpg class warrior 또는 mage"); return true; }
                getConfig().set(path(p)+".class",args[1]); saveConfig(); p.sendMessage("§a직업 선택: "+args[1]);
            }
            case "skill" -> cast(p);
            case "kit" -> {
                if(!p.hasPermission("jsprpg.admin")) {p.sendMessage("§c관리자 전용");return true;}
                ItemStack item=new ItemStack(Material.IRON_SWORD);
                ItemMeta meta=item.getItemMeta(); meta.setDisplayName("§b초보 모험가의 검"); meta.setLore(List.of("§7테스트 장비","§fJSP-RPG v0.1")); item.setItemMeta(meta);
                p.getInventory().addItem(item).values().forEach(i->p.getWorld().dropItemNaturally(p.getLocation(),i));
            }
            case "mob" -> {
                if(!p.hasPermission("jsprpg.admin")) {p.sendMessage("§c관리자 전용");return true;}
                Location loc=p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(3));
                Zombie z=p.getWorld().spawn(loc,Zombie.class);
                z.setCustomName("§cLv. 3 타락한 병사"); z.setCustomNameVisible(true);
                Objects.requireNonNull(z.getAttribute(Attribute.GENERIC_MAX_HEALTH)).setBaseValue(40); z.setHealth(40);
                z.getPersistentDataContainer().set(mobKey,PersistentDataType.BYTE,(byte)1);
            }
            default -> p.sendMessage("§e/rpg");
        }
        return true;
    }
    private void cast(Player p) {
        long now=System.currentTimeMillis(), end=cooldown.getOrDefault(p.getUniqueId(),0L);
        if(now<end) {p.sendMessage("§c재사용 대기 "+((end-now+999)/1000)+"초");return;}
        cooldown.put(p.getUniqueId(),now+4000);
        boolean mage=job(p).equals("mage");
        Location start=p.getEyeLocation();
        Vector dir=start.getDirection().normalize();
        Set<UUID> hit=new HashSet<>();
        for(double d=0.5;d<=(mage?12:5);d+=0.5) {
            Location l=start.clone().add(dir.clone().multiply(d));
            if(l.getBlock().getType().isSolid()) break;
            p.getWorld().spawnParticle(mage?Particle.FLAME:Particle.SWEEP_ATTACK,l,mage?6:1,0.2,0.2,0.2,0.01);
            for(Entity e:p.getWorld().getNearbyEntities(l,0.8,0.8,0.8)) {
                if(e instanceof Monster m && hit.add(e.getUniqueId())) m.damage(6+level(p)*0.5,p);
            }
        }
        p.playSound(p.getLocation(),mage?Sound.ENTITY_BLAZE_SHOOT:Sound.ENTITY_PLAYER_ATTACK_SWEEP,1,1);
        p.sendMessage(mage?"§6화염 투사체!":"§b검기!");
    }
}

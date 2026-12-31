package kr.jsp.rpg;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

final class DungeonInbox {
    private final RpgPlugin plugin;
    DungeonInbox(RpgPlugin plugin){this.plugin=plugin;}

    private String path(Player player){return plugin.playerPath(player)+".dungeon.unclaimed-items";}

    List<ItemStack> pending(Player player){
        return items(plugin.getConfig().getList(path(player),List.of()));
    }

    private static List<ItemStack> items(List<?> values){
        var result=new ArrayList<ItemStack>();
        for(Object value:values){
            if(value instanceof ItemStack item&&!item.getType().isAir()&&item.getAmount()>0)result.add(item.clone());
        }
        return result;
    }

    private static List<ItemStack> transfer(Inventory inventory,List<ItemStack> rewards){
        var leftover=new ArrayList<ItemStack>();
        for(ItemStack reward:rewards)leftover.addAll(inventory.addItem(reward.clone()).values());
        return leftover;
    }

    void deliver(Player player,ItemStack... rewards){
        var waiting=pending(player);
        waiting.addAll(transfer(player.getInventory(),List.of(rewards)));
        save(player,waiting);
        if(!waiting.isEmpty())
            player.sendMessage("§e[던전 보상함] §f미수령 "+waiting.size()+"묶음 · 던전 메뉴에서 수령하세요.");
    }

    void claim(Player player){
        var waiting=pending(player);
        if(waiting.isEmpty()){player.sendMessage("§7보상함이 비어 있습니다.");return;}
        var leftover=transfer(player.getInventory(),waiting);
        long count=waiting.stream().mapToLong(ItemStack::getAmount).sum()
            -leftover.stream().mapToLong(ItemStack::getAmount).sum();
        if(count==0){player.sendMessage("§c가방 공간이 부족합니다.");return;}
        save(player,leftover);
        plugin.saveNow();
        player.sendMessage("§a[던전 보상함] §f"+count+"개 수령 · 남은 "+leftover.size()+"묶음");
    }

    private void save(Player player,List<ItemStack> waiting){
        plugin.getConfig().set(path(player),waiting.isEmpty()?null:waiting);
        plugin.changed();
    }

    static void verify(){
        Inventory inventory=Bukkit.createInventory(null,9);
        for(int slot=0;slot<9;slot++)inventory.setItem(slot,new ItemStack(Material.COBBLESTONE,64));
        inventory.setItem(0,new ItemStack(Material.AMETHYST_SHARD,60));
        var reward=new ItemStack(Material.AMETHYST_SHARD,10);
        var leftover=transfer(inventory,List.of(reward));
        if(leftover.size()!=1||leftover.get(0).getAmount()!=6||inventory.getItem(0).getAmount()!=64||reward.getAmount()!=10)
            throw new IllegalStateException("Dungeon reward partial delivery failed");
        var item=new ItemStack(Material.PAPER);
        var meta=item.getItemMeta();
        meta.setCustomModelData(9117);
        item.setItemMeta(meta);
        leftover.add(item);
        var yaml=new YamlConfiguration();
        yaml.set("pending",leftover);
        var restored=new YamlConfiguration();
        try{restored.loadFromString(yaml.saveToString());}
        catch(InvalidConfigurationException invalid){throw new IllegalStateException(invalid);}
        var loaded=items(restored.getList("pending",List.of()));
        if(!loaded.equals(leftover)||!transfer(inventory,loaded).equals(loaded))
            throw new IllegalStateException("Dungeon inbox persisted items or full inventory changed");
        inventory.clear();
        if(!transfer(inventory,loaded).isEmpty())
            throw new IllegalStateException("Dungeon inbox claim did not empty the queue");
    }
}

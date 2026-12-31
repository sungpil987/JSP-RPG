package kr.jsp.rpg;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

final class DungeonInbox {
    private final RpgPlugin plugin;
    private final NamespacedKey trophyKey;
    DungeonInbox(RpgPlugin plugin){
        this.plugin=plugin;
        trophyKey=new NamespacedKey(plugin,"dungeon_trophy");
    }

    private boolean trophy(ItemStack item){
        if(!item.hasItemMeta())return false;
        String id=item.getItemMeta().getPersistentDataContainer().get(trophyKey,PersistentDataType.STRING);
        return "crypt".equals(id)||"grove".equals(id)||"ember".equals(id);
    }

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
        var overflow=player.isOnline()&&!player.isDead()?transfer(player.getInventory(),List.of(rewards)):new ArrayList<>(List.of(rewards));
        if(overflow.isEmpty())return;
        var waiting=pending(player);
        merge(waiting,overflow);
        save(player,waiting);
        if(player.isOnline()&&!player.isDead())player.saveData();
        plugin.saveNow();
        player.sendMessage("§e[모험가 보상함] §f가방 초과 보상 저장 · "+waiting.size()+"묶음 · 통합 메뉴에서 수령하세요.");
    }

    // Merge only identical item metadata; never merge differently enhanced or named gear.
    private static void merge(List<ItemStack> waiting,List<ItemStack> overflow){
        for(ItemStack reward:overflow){
            int remaining=reward.getAmount();
            int limit=Math.max(1,reward.getMaxStackSize());
            for(ItemStack stack:waiting){
                if(remaining==0)break;
                if(!stack.isSimilar(reward)||stack.getAmount()>=limit)continue;
                int take=Math.min(remaining,limit-stack.getAmount());
                stack.setAmount(stack.getAmount()+take);remaining-=take;
            }
            while(remaining>0){
                ItemStack copy=reward.clone();
                int take=Math.min(remaining,limit);
                copy.setAmount(take);waiting.add(copy);remaining-=take;
            }
        }
    }

    private static long total(List<ItemStack> items){
        return items.stream().mapToLong(ItemStack::getAmount).sum();
    }

    void remind(Player player){
        if(!player.isOnline()||player.isDead())return;
        long count=total(pending(player));
        if(count>0)player.sendMessage("§e[모험가 보상함] §f미수령 "+count+"개 · Shift+Q → 던전 → 보상함");
    }

    ItemStack icon(Player player){
        var waiting=pending(player);
        var lore=new ArrayList<String>();
        long count=total(waiting);
        lore.add("§7미수령 "+waiting.size()+"묶음 · "+count+"개");
        if(!waiting.isEmpty()){
            // Simulate the same transfer on copies, including partially filled stacks.
            Inventory preview=Bukkit.createInventory(null,36);
            ItemStack[] storage=player.getInventory().getStorageContents();
            for(int slot=0;slot<storage.length;slot++)
                if(storage[slot]!=null)preview.setItem(slot,storage[slot].clone());
            if(plugin.visuals()!=null)for(ItemStack item:waiting)plugin.visuals().skin(item);
            var trophies=waiting.stream().filter(this::trophy).toList();
            if(!trophies.isEmpty()){
                Inventory selective=Bukkit.createInventory(null,36);
                selective.setContents(preview.getContents());
                long available=total(trophies)-total(transfer(selective,trophies));
                lore.add("§d우클릭 · 증표만 수령 "+available+"/"+total(trophies)+"개");
            }
            long left=total(transfer(preview,waiting));
            lore.add("§a좌클릭 · 지금 수령 가능 "+(count-left)+"개 §7· 보관 "+left+"개");
            if(left>0)lore.add("§e가방을 비우면 나머지도 받을 수 있습니다.");
        }
        for(ItemStack item:waiting.stream().limit(4).toList()){
            var meta=item.getItemMeta();
            String name=meta!=null&&meta.hasDisplayName()?meta.getDisplayName():item.getType().name();
            lore.add("§f"+name+" ×"+item.getAmount());
        }
        if(waiting.size()>4)lore.add("§8외 "+(waiting.size()-4)+"묶음");
        lore.add("§7사냥 · 의뢰 · 던전 · 장비 재료");
        lore.add("§e좌클릭하여 가방에 들어가는 만큼 수령");
        var item=new ItemStack(Material.PAPER);
        var meta=item.getItemMeta();meta.setDisplayName("§6모험가 보상함");meta.setCustomModelData(9117);meta.setLore(lore);item.setItemMeta(meta);
        return item;
    }

    void claim(Player player){claim(player,false);}

    void claim(Player player,boolean trophiesOnly){
        if(!player.isOnline()||player.isDead())return;
        var waiting=pending(player);
        if(waiting.isEmpty()){player.sendMessage("§7보상함이 비어 있습니다.");return;}
        var leftover=new ArrayList<ItemStack>();
        long count=0;
        for(ItemStack item:waiting){
            if(trophiesOnly&&!trophy(item)){
                leftover.add(item);
                continue;
            }
            if(plugin.visuals()!=null)plugin.visuals().skin(item);
            var rest=transfer(player.getInventory(),List.of(item));
            count+=item.getAmount()-total(rest);
            leftover.addAll(rest);
        }
        if(trophiesOnly&&waiting.stream().noneMatch(this::trophy)){
            player.sendMessage("§7수령할 던전 증표가 없습니다. 다른 보상은 좌클릭으로 받으세요.");
            return;
        }
        if(count==0){player.sendMessage("§c가방 공간이 부족합니다. §f보상함에 "+total(waiting)+"개가 그대로 보관됩니다.");return;}
        save(player,leftover);
        player.saveData();
        plugin.saveNow();
        player.sendMessage("§a[모험가 보상함] §f"+(trophiesOnly?"증표 ":"")+count+"개 수령 · 남은 "+total(leftover)+"개");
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
        // Overflow must compact identical stacks without losing custom model metadata.
        var compact=new ArrayList<ItemStack>();
        compact.add(new ItemStack(Material.AMETHYST_SHARD,60));
        var extra=new ItemStack(Material.AMETHYST_SHARD,10);
        merge(compact,List.of(extra,item,item.clone()));
        if(compact.size()!=3||compact.get(0).getAmount()!=64||compact.get(1).getAmount()!=6
                ||compact.get(2).getAmount()!=2||compact.get(2).getItemMeta().getCustomModelData()!=9117||extra.getAmount()!=10)
            throw new IllegalStateException("Reward inbox stack merge failed");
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

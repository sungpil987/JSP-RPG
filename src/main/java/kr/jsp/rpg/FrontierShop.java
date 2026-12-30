package kr.jsp.rpg;

import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

final class FrontierShop {
    private record Offer(Material material,int amount,int price,String name){
        ItemStack stack(){return new ItemStack(material,amount);}
    }

    static final class View implements InventoryHolder {
        final Block counter;
        final String region;
        final List<Offer> offers;
        final Inventory inventory;
        View(Block counter,String region,List<Offer> offers){
            this.counter=counter;
            this.region=region;
            this.offers=offers;
            inventory=Bukkit.createInventory(this,9,"개척지 보급 상점");
        }
        @Override public Inventory getInventory(){return inventory;}
    }

    void open(RpgPlugin plugin,Player player,Block counter,String region){
        Offer regional=switch(region){
            case "frost"->new Offer(Material.COOKED_SALMON,8,25,"훈제 연어");
            case "dunes"->new Offer(Material.BAKED_POTATO,16,35,"구운 감자");
            case "volcano"->new Offer(Material.COOKED_BEEF,12,45,"구운 소고기");
            default->null;
        };
        if(regional==null)return;
        var view=new View(counter,region,List.of(regional,new Offer(Material.TORCH,24,20,"횃불"),
            new Offer(Material.ARROW,32,30,"화살")));
        for(int i=0;i<view.offers.size();i++){
            Offer offer=view.offers.get(i);
            var icon=offer.stack();
            var meta=icon.getItemMeta();
            meta.setDisplayName("§6"+offer.name+" ×"+offer.amount);
            meta.setLore(List.of("§e"+offer.price+" G","§7좌클릭으로 구매"));
            icon.setItemMeta(meta);
            view.inventory.setItem(2+i*2,icon);
        }
        player.openInventory(view.inventory);
    }

    void purchase(RpgPlugin plugin,Player player,View view,int slot){
        if(slot!=2&&slot!=4&&slot!=6)return;
        Offer offer=view.offers.get((slot-2)/2);
        var inventory=player.getInventory();
        var stack=offer.stack();
        int room=0;
        int limit=Math.min(stack.getMaxStackSize(),inventory.getMaxStackSize());
        for(var item:inventory.getStorageContents()){
            if(item==null||item.getType().isAir())room+=limit;
            else if(item.isSimilar(stack))room+=Math.max(0,limit-item.getAmount());
        }
        if(room<offer.amount){player.sendMessage("§c가방 공간이 부족합니다.");return;}
        if(!plugin.equipment().pay(player,offer.price)){player.sendMessage("§c골드가 부족합니다.");return;}
        inventory.addItem(stack);
        plugin.saveConfig();
        player.playSound(player.getLocation(),Sound.ENTITY_VILLAGER_YES,.55f,1.1f);
        player.sendMessage("§a"+offer.name+" ×"+offer.amount+" §7· -"+offer.price+" G");
    }
}

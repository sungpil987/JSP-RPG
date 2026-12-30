package kr.jsp.rpg;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import java.util.List;

final class FrontierKeepers {
    private record Keeper(String name,String greeting,Villager.Type type,Villager.Profession profession){}
    private final NamespacedKey key;

    FrontierKeepers(RpgPlugin plugin){key=new NamespacedKey(plugin,"frontier_keeper");}

    private Keeper keeper(String region){
        return switch(region){
            case "frost"->new Keeper("산장지기 이리스","눈길이 험해요. 숨부터 돌리고 순찰에 나서세요.",
                Villager.Type.SNOW,Villager.Profession.SHEPHERD);
            case "dunes"->new Keeper("보급관 자히르","모래길에 나서기 전에 식량과 화살을 챙기세요.",
                Villager.Type.DESERT,Villager.Profession.FARMER);
            case "volcano"->new Keeper("보루 경비대장 루칸","검은 연기가 짙어졌습니다. 보루 밖에선 경계를 늦추지 마세요.",
                Villager.Type.SAVANNA,Villager.Profession.ARMORER);
            default->null;
        };
    }

    String region(Entity entity){
        if(!(entity instanceof Villager))return null;
        String region=entity.getPersistentDataContainer().get(key,PersistentDataType.STRING);
        return region!=null&&keeper(region)!=null?region:null;
    }

    boolean ensure(Block counter,String region){
        Keeper info=keeper(region);
        if(info==null)return false;
        Location spot=counter.getLocation().add(2.5,0,2.5);
        if(!spot.clone().subtract(0,1,0).getBlock().getType().isSolid()
                ||!spot.getBlock().isEmpty()||!spot.clone().add(0,1,0).getBlock().isEmpty())return false;
        for(Entity entity:spot.getChunk().getEntities()){
            if(region.equals(region(entity))&&entity.getLocation().distanceSquared(spot)<9)return true;
        }
        spot.getWorld().spawn(spot,Villager.class,npc->{
            npc.getPersistentDataContainer().set(key,PersistentDataType.STRING,region);
            npc.setCustomName("§6"+info.name);
            npc.setCustomNameVisible(true);
            npc.setVillagerType(info.type);
            npc.setProfession(info.profession);
            npc.setAI(false);
            npc.setPersistent(true);
            npc.setRemoveWhenFarAway(false);
            npc.setInvulnerable(true);
            npc.setCollidable(false);
            npc.setSilent(true);
            npc.setAdult();
        });
        return true;
    }

    static final class Menu implements InventoryHolder {
        final String region;
        final Block counter;
        final Inventory inventory;
        Menu(String region,Block counter,String name){
            this.region=region;
            this.counter=counter;
            inventory=Bukkit.createInventory(this,27,name);
        }
        @Override public Inventory getInventory(){return inventory;}
    }

    void open(Player player,Block counter,String region){
        Keeper info=keeper(region);
        var menu=new Menu(region,counter,info.name);
        menu.inventory.setItem(4,icon(Material.WRITABLE_BOOK,"안내",info.greeting));
        menu.inventory.setItem(11,icon(Material.BOOK,"지역 의뢰","수락 · 진행 확인 · 보상 수령"));
        menu.inventory.setItem(13,icon(Material.EMERALD,"휴식","생명력과 마나 회복 · 재사용 120초"));
        menu.inventory.setItem(15,icon(Material.BARREL,"보급 상점","지역 식량 · 횃불 · 화살"));
        player.openInventory(menu.inventory);
    }

    private ItemStack icon(Material material,String name,String description){
        var item=new ItemStack(material);
        var meta=item.getItemMeta();
        meta.setDisplayName("§6"+name);
        meta.setLore(List.of("§7"+description));
        item.setItemMeta(meta);
        return item;
    }
}

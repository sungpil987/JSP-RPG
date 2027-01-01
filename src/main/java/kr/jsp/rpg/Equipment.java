package kr.jsp.rpg;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.*;
import org.bukkit.attribute.Attribute;

final class Equipment implements Listener {
    private final RpgPlugin plugin;
    // A cancelled event may never reach onHit. A weak key cannot retain its entities.
    private final Set<EntityDamageByEntityEvent> criticalHits =
        Collections.newSetFromMap(new WeakHashMap<>());

    boolean consumeCritical(EntityDamageByEntityEvent event) {
        return criticalHits.remove(event);
    }

    private final NamespacedKey weapon,rarity,atk,def,crit,upgrade,misses,req,slot,shard,setKey,locked,gearUid,trophy;
    private final NamespacedKey socketGem0,socketGem1;
    private static final String[] R={"일반","고급","희귀","영웅","전설","신화"};
    private static final String[] C={"§f","§a","§9","§5","§6","§c"};
    Equipment(RpgPlugin p,NamespacedKey w){
        plugin=p;weapon=w;rarity=k("rarity");atk=k("attack");def=k("defense");crit=k("crit");upgrade=k("upgrade");misses=k("upgrade_misses");req=k("required_level");slot=k("gear_slot");shard=k("upgrade_shard");setKey=k("gear_set");locked=k("gear_locked");gearUid=k("gear_uid");trophy=k("dungeon_trophy");socketGem0=k("socket_gem_0");socketGem1=k("socket_gem_1");
    }
    private NamespacedKey k(String s){return new NamespacedKey(plugin,s);}
    private int n(ItemStack i,NamespacedKey key){
        if(i==null||!i.hasItemMeta())return 0;
        return i.getItemMeta().getPersistentDataContainer().getOrDefault(key,PersistentDataType.INTEGER,0);
    }
    private String str(ItemStack i,NamespacedKey key){
        return i==null||!i.hasItemMeta()?"":i.getItemMeta().getPersistentDataContainer().getOrDefault(key,PersistentDataType.STRING,"");
    }
    private boolean isGear(ItemStack i){return i!=null&&i.hasItemMeta()&&i.getItemMeta().getPersistentDataContainer().has(rarity,PersistentDataType.INTEGER);}
    boolean isLocked(ItemStack i){return i!=null&&i.hasItemMeta()&&i.getItemMeta().getPersistentDataContainer().getOrDefault(locked,PersistentDataType.BYTE,(byte)0)==(byte)1;}
    private boolean hasSockets(ItemStack i){return validSocketGem(i,0)>0||validSocketGem(i,1)>0;}
    boolean toggleLock(Player p,int inventorySlot){
        if(!canManageGear(p))return false;
        if(inventorySlot<0||inventorySlot>=36){p.sendMessage("§c가방 슬롯이 올바르지 않습니다.");return false;}
        ItemStack item=p.getInventory().getItem(inventorySlot);
        if(!isGear(item)){p.sendMessage("§c잠금은 JSP-RPG 장비에만 설정할 수 있습니다.");return false;}
        ItemMeta meta=item.getItemMeta();boolean next=!isLocked(item);
        meta.getPersistentDataContainer().set(locked,PersistentDataType.BYTE,(byte)(next?1:0));item.setItemMeta(meta);refresh(item);
        commitWorkshop(p);p.updateInventory();p.playSound(p.getLocation(),next?Sound.BLOCK_IRON_DOOR_CLOSE:Sound.BLOCK_IRON_DOOR_OPEN,.65f,1.25f);
        p.sendMessage(next?"§e장비를 잠갔습니다. 드롭·분해·판매가 보호됩니다.":"§7장비 잠금을 해제했습니다.");
        return true;
    }
    @EventHandler public void protectLockedDrop(PlayerDropItemEvent event){
        ItemStack item=event.getItemDrop().getItemStack();
        if(isLocked(item)||hasSockets(item)){
            event.setCancelled(true);
            event.getPlayer().sendMessage(isLocked(item)?"§c잠금 장비는 버릴 수 없습니다. 가방에서 잠금을 해제하세요.":"§c보석 장비는 버릴 수 없습니다. 가방에 보관하세요.");
        }
    }
    boolean usable(Player p,ItemStack i){
        if(!isGear(i))return true;
        String j=str(i,weapon);
        return plugin.playerLevel(p)>=n(i,req)&&(j.isEmpty()||j.equals(plugin.playerJob(p)));
    }
    boolean hasReadyWeapon(Player p){
        ItemStack hand=p.getInventory().getItemInMainHand();
        return isGear(hand)&&"무기".equals(str(hand,slot))&&usable(p,hand)&&n(hand,upgrade)>=1;
    }
    long balance(Player p){return gold(p);}
    boolean pay(Player p,long amount){if(amount<0||gold(p)<amount)return false;gold(p,-amount);return true;}
    void awardGold(Player p,long amount){if(amount>0)gold(p,amount);}
    void awardFirstHuntWeapon(Player player){
        ItemStack item=create(player,0,1,0);
        ItemMeta meta=item.getItemMeta();
        meta.getPersistentDataContainer().set(k("relic_name"),PersistentDataType.STRING,"길드 수습 무기");
        item.setItemMeta(meta);
        refresh(item);
        give(player,item);
    }

    void awardShards(Player p,int amount){if(amount>0)give(p,shards(amount));}
    private long gold(Player p){return Math.max(0,plugin.getConfig().getLong(plugin.playerPath(p)+".gold",0));}
    private void gold(Player p,long delta){plugin.getConfig().set(plugin.playerPath(p)+".gold",Math.max(0,Math.min(1000000000L,gold(p)+delta)));plugin.changed();}
    private void give(Player p,ItemStack i){plugin.dungeon().inbox().deliver(p,i);}
    private void commitWorkshop(Player p){p.saveData();plugin.saveNow();}
    ItemStack shards(int amount){
        ItemStack i=new ItemStack(Material.AMETHYST_SHARD,amount);ItemMeta m=i.getItemMeta();
        m.setDisplayName("§d강화 결정");m.setLore(List.of("§7장비 강화와 재련에 사용"));m.getPersistentDataContainer().set(shard,PersistentDataType.INTEGER,1);i.setItemMeta(m);return i;
    }
    private int count(Player p){
        int total=0;for(ItemStack i:p.getInventory().getStorageContents())if(n(i,shard)==1)total+=i.getAmount();return total;
    }
    private void spend(Player p,int amount){
        for(int i=0;i<36&&amount>0;i++){ItemStack x=p.getInventory().getItem(i);if(n(x,shard)!=1)continue;
            int take=Math.min(amount,x.getAmount());amount-=take;if(take==x.getAmount())p.getInventory().setItem(i,null);else x.setAmount(x.getAmount()-take);}
    }
    void reward(Player p,int tier){
        gold(p,switch(tier){case 3->100;case 2->35;case 1->18;default->5;});
        var r=ThreadLocalRandom.current();
        if(tier>=2||r.nextDouble()<(tier==1?.45:.12))give(p,shards(tier==3?5:tier==2?2:1));
        String pityPath=plugin.playerPath(p)+".loot.streak.tier"+tier;
        int misses=FieldLoot.streak(tier,plugin.getConfig().getInt(pityPath,0));
        if(!FieldLoot.drops(tier,misses,r.nextInt(100))){
            if(FieldLoot.guarantee(tier)>1){plugin.getConfig().set(pityPath,misses+1);plugin.changed();}
            return;
        }
        boolean guaranteed=FieldLoot.guarantee(tier)>1&&misses+1>=FieldLoot.guarantee(tier);
        if(FieldLoot.guarantee(tier)>1){plugin.getConfig().set(pityPath,0);plugin.changed();}
        int rank=FieldLoot.rank(tier,r.nextInt(1000));
        ItemStack i=create(p,rank,tier);
        give(p,i);p.sendMessage("§6◆ "+(guaranteed?"연속 사냥 보장":"전리품 획득")+": "+i.getItemMeta().getDisplayName());
        if(rank>=3)p.playSound(p.getLocation(),Sound.ENTITY_PLAYER_LEVELUP,0.8f,1.4f);
    }
    ItemStack forgeArmor(HuntForge.Recipe recipe){
        Material type=switch(recipe.part()){
            case 0->Material.IRON_HELMET;case 1->Material.IRON_CHESTPLATE;
            case 2->Material.IRON_LEGGINGS;default->Material.IRON_BOOTS;
        };
        ItemStack item=new ItemStack(type);
        var m=(org.bukkit.inventory.meta.ArmorMeta)item.getItemMeta();
        var data=m.getPersistentDataContainer();
        String part=HuntForge.PARTS.get(recipe.part()),set=setName(recipe.rank());
        data.set(slot,PersistentDataType.STRING,part);
        data.set(setKey,PersistentDataType.STRING,set);
        data.set(k("relic_name"),PersistentDataType.STRING,set+" "+part);
        data.set(gearUid,PersistentDataType.STRING,UUID.randomUUID().toString());
        data.set(req,PersistentDataType.INTEGER,recipe.level());
        data.set(rarity,PersistentDataType.INTEGER,recipe.rank());
        data.set(upgrade,PersistentDataType.INTEGER,0);
        data.set(atk,PersistentDataType.INTEGER,0);
        data.set(def,PersistentDataType.INTEGER,recipe.defense());
        data.set(crit,PersistentDataType.INTEGER,recipe.crit());
        var color=switch(recipe.group()){
            case 0->org.bukkit.inventory.meta.trim.TrimMaterial.EMERALD;
            case 1->org.bukkit.inventory.meta.trim.TrimMaterial.DIAMOND;
            default->org.bukkit.inventory.meta.trim.TrimMaterial.GOLD;
        };
        var pattern=switch(recipe.group()){
            case 0->org.bukkit.inventory.meta.trim.TrimPattern.SENTRY;
            case 1->org.bukkit.inventory.meta.trim.TrimPattern.SPIRE;
            default->org.bukkit.inventory.meta.trim.TrimPattern.DUNE;
        };
        m.setTrim(new org.bukkit.inventory.meta.trim.ArmorTrim(color,pattern));
        m.setUnbreakable(true);
        m.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
        item.setItemMeta(m);
        refresh(item);
        return item;
    }

    ItemStack forgeWeapon(HuntForge.Recipe r,RpgPlugin.Job job){
        ItemStack item=new ItemStack(job.weapon);
        var meta=item.getItemMeta();
        var data=meta.getPersistentDataContainer();
        data.set(slot,PersistentDataType.STRING,"무기");
        data.set(weapon,PersistentDataType.STRING,job.name());
        data.set(k("relic_name"),PersistentDataType.STRING,r.title(job));
        data.set(gearUid,PersistentDataType.STRING,UUID.randomUUID().toString());
        data.set(req,PersistentDataType.INTEGER,r.level());
        data.set(rarity,PersistentDataType.INTEGER,r.rank());
        data.set(upgrade,PersistentDataType.INTEGER,0);
        data.set(atk,PersistentDataType.INTEGER,r.attack());
        data.set(def,PersistentDataType.INTEGER,0);
        data.set(crit,PersistentDataType.INTEGER,r.crit());
        meta.setUnbreakable(true);
        meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
        item.setItemMeta(meta);
        refresh(item);
        return item;
    }

    record ForgeStats(int attack,int defense,int crit){
        String fields(){return attack+"|"+defense+"|"+crit;}
    }
    private int contribution(ItemStack item,NamespacedKey key){
        int base=n(item,key);
        if(base<=0)return base;
        return base+(key.equals(atk)?2:key.equals(def)?1:0)*n(item,upgrade);
    }
    private ForgeStats itemStats(ItemStack item){
        GearSocket first=socketState(item,0),second=socketState(item,1);
        return new ForgeStats(contribution(item,atk)+first.attack()+second.attack(),
                contribution(item,def)+first.defense()+second.defense(),
                contribution(item,crit)+first.critical()+second.critical());
    }
    private GearSocket socketState(ItemStack item,int index){
        int capacity=GearSocket.capacityForRank(n(item,rarity));
        if(index>=capacity)return new GearSocket(0,0,0);
        int gem=validSocketGem(item,index);
        return new GearSocket(1,gem==0?0:1,gem);
    }
    private int validSocketGem(ItemStack item,int index){int gem=n(item,index==0?socketGem0:socketGem1);return gem>=1&&gem<=3?gem:0;}
    private int socketCount(ItemStack item){if(validSocketGem(item,0)==0)return 0;return validSocketGem(item,1)==0?1:2;}
    private NamespacedKey socketKey(int index){return index==0?socketGem0:socketGem1;}
    private static String gemName(int gem){return switch(gem){case 1->"홍염 공격 보석";case 2->"비취 방어 보석";case 3->"황금 치명 보석";default->"없음";};}
    String loadout(Player p){
        var fields=new StringBuilder("LOAD1|").append(plugin.playerJob(p));
        var inv=p.getInventory();
        ItemStack[] slots={inv.getItemInMainHand(),inv.getHelmet(),inv.getChestplate(),inv.getLeggings(),
                inv.getBoots(),accessory(p,"반지"),accessory(p,"목걸이"),accessory(p,"망토")};
        for(int i=0;i<slots.length;i++){
            var item=slots[i];
            boolean active=isGear(item)&&usable(p,item)&&(i==0?!str(item,weapon).isEmpty():
                    i>=5||HuntForge.PARTS.get(i-1).equals(str(item,slot)));
            fields.append('|').append(active?itemStats(item).fields():"0|0|0");
        }
        return fields.toString();
    }
    ForgeStats forgeBaseline(Player p,HuntForge.Recipe r){
        var inv=p.getInventory();
        ItemStack item=switch(r.part()){
            case 0->inv.getHelmet();case 1->inv.getChestplate();
            case 2->inv.getLeggings();case 3->inv.getBoots();
            default->inv.getItemInMainHand();
        };
        if(!isGear(item)||!usable(p,item)||(r.weapon()?str(item,weapon).isEmpty():
                !HuntForge.PARTS.get(r.part()).equals(str(item,slot))))return new ForgeStats(0,0,0);
        return itemStats(item);
    }

    private Enhancement quote(ItemStack item){
        return new Enhancement(n(item,upgrade),n(item,misses));
    }

    private ItemStack upgradeResult(ItemStack item,Enhancement q,boolean success){
        ItemStack result=item.clone();
        ItemMeta meta=result.getItemMeta();
        var data=meta.getPersistentDataContainer();
        if(success){
            data.set(upgrade,PersistentDataType.INTEGER,q.level()+1);
            data.remove(misses);
        }else data.set(misses,PersistentDataType.INTEGER,q.failures()+1);
        result.setItemMeta(meta);
        refresh(result);
        return result;
    }

    private ItemStack upgradeButton(ItemStack item,long balance,int stock){
        if(!isGear(item)||item.getAmount()!=1)return button(Material.BARRIER,"§7강화할 장비 한 개를 들어주세요");
        int level=n(item,upgrade);
        if(level==10)return button(Material.ANVIL,"§6최대 강화 +10");
        if(level<0||salePrice(n(item,rarity),level)==0)return button(Material.BARRIER,"§c장비 정보를 확인하세요");
        var q=quote(item);
        var before=itemStats(item);
        var after=itemStats(upgradeResult(item,q,true));
        int limit=q.attemptsLeft();
        List<String> lines=new ArrayList<>();
        if(before.attack()!=after.attack())lines.add("§c공격력 "+before.attack()+" → "+after.attack());
        if(before.defense()!=after.defense())lines.add("§b방어력 "+before.defense()+" → "+after.defense());
        lines.add("§7치명타 "+before.crit()+"% 유지");
        lines.add("§6성공률 "+q.chance()+"% · 연속 실패 "+q.failures()+"회");
        lines.add("§7실패 시 비용 소모 · 단계 유지 · 성공률 +15%p (최대 100%)");
        lines.add("§e이번 시도 "+q.gold()+" G · 결정 "+q.shards()+"개");
        lines.add("§7최대 "+limit+"회 이내 성공 · 총 "+q.gold()*limit+" G / 결정 "+q.shards()*limit+"개 이내");
        if(balance<q.gold())lines.add("§c골드 "+(q.gold()-balance)+" G 부족");
        if(stock<q.shards())lines.add("§c강화 결정 "+(q.shards()-stock)+"개 부족");
        if(balance>=q.gold()&&stock>=q.shards())lines.add("§a좌클릭으로 1회 강화");
        return button(Material.ANVIL,"§6장비 강화  +"+level+" → +"+(level+1),lines.toArray(String[]::new));
    }

    private void verifyBlessing(ItemStack original){
        ItemStack item=original;
        for(int level=0;level<10;level++){
            int attempts=quote(item).attemptsLeft();
            for(int left=attempts;left>0;left--){
                Enhancement q=quote(item);
                boolean success=q.succeeds(99);
                ItemStack next=upgradeResult(item,q,success);
                if(q.level()!=level||q.attemptsLeft()!=left||success!=(left==1)
                    ||n(next,misses)!=(success?0:q.failures()+1)
                    ||!str(original,gearUid).equals(str(next,gearUid))
                    ||(!success&&!itemStats(next).equals(itemStats(item))))
                    throw new IllegalStateException("Enhancement round trip "+level);
                item=ItemStack.deserializeBytes(next.serializeAsBytes());
            }
        }
        if(n(item,upgrade)!=10||n(original,upgrade)!=0||n(item,misses)!=0)
            throw new IllegalStateException("Enhancement cap or original mutation");
    }

    private void verifyReforge(ItemStack original,int stat){
        ItemStack item=upgradeResult(original,quote(original),true);
        item=upgradeResult(item,quote(item),false);
        Reforge q=range(item,stat);
        var before=itemStats(item);
        var offered=offer(item,q,q.choices()-1);
        var restored=ItemStack.deserializeBytes(offered.serializeAsBytes());
        var kept=resolve(restored,false);
        var applied=resolve(restored,true);
        if(!pending(restored)||pending(kept)||pending(applied)||!before.equals(itemStats(restored))
                ||!before.equals(itemStats(kept))||resolve(applied,true)!=null||resolve(kept,false)!=null
                ||range(applied,stat).better()!=0||n(applied,misses)!=1||n(applied,upgrade)!=1
                ||!str(original,gearUid).equals(str(applied,gearUid))||!str(original,setKey).equals(str(applied,setKey))
                ||!str(original,k("relic_name")).equals(str(applied,k("relic_name"))))
            throw new IllegalStateException("Reforge persistence or duplicate choice");
        for(int i=0;i<3;i++){
            int expected=i==stat?q.high():n(item,statKey(i));
            if(n(applied,statKey(i))!=expected)throw new IllegalStateException("Reforge stat "+i);
        }
        if(statButton(applied,stat).getItemMeta().getCustomModelData()!=(stat==0?9102:9117+stat))
            throw new IllegalStateException("Reforge icon");
    }

    void verifyBatch(){
        ItemStack base=new ItemStack(Material.IRON_SWORD);
        ItemMeta meta=base.getItemMeta();
        meta.getPersistentDataContainer().set(rarity,PersistentDataType.INTEGER,0);
        base.setItemMeta(meta);
        ItemStack[] full=new ItemStack[36];
        Arrays.fill(full,new ItemStack(Material.STONE,64));
        full[0]=base;
        full[1]=base;
        full[2]=shards(63);
        full[3]=upgradeResult(base,quote(base),true);
        full[4]=forgeWeapon(HuntForge.recipe(12),RpgPlugin.Job.values()[0]);
        full[5]=base.clone();
        var protectedMeta=full[5].getItemMeta();
        protectedMeta.getPersistentDataContainer().set(locked,PersistentDataType.BYTE,(byte)1);
        full[5].setItemMeta(protectedMeta);
        full[6]=base.clone();
        var rare=full[6].getItemMeta();
        rare.getPersistentDataContainer().set(rarity,PersistentDataType.INTEGER,2);
        full[6].setItemMeta(rare);
        full[7]=offer(base,range(base,2),0);
        full[8]=resolve(full[7],false);
        var normal=batchQuote(full,0,0);
        var selected=batchQuote(full,0,2);
        if(!normal.items().keySet().equals(Set.of(1))||normal.gold()!=10
                ||!selected.items().keySet().equals(Set.of(1,6))||selected.gold()!=52||selected.shards()!=4)
            throw new IllegalStateException("Batch gear filtering or proceeds");
        var sold=batchStorage(full,selected,false);
        var salvaged=batchStorage(full,selected,true);
        if(sold[1]!=null||sold[6]!=null||salvaged==null||salvaged[2].getAmount()!=64
                ||salvaged[1].getAmount()!=3||full[2].getAmount()!=63||salvaged[0]!=base
                ||!batchQuote(salvaged,0,2).items().isEmpty()
                ||batchQuote(full,1,2).equals(selected))
            throw new IllegalStateException("Batch reward placement or stale selection");
        if(workshopIcon(9120,"test").getItemMeta().getCustomModelData()!=9120)
            throw new IllegalStateException("Batch sale icon");
    }

    void verifyTransfer(){
        for(var job:RpgPlugin.Job.values()){
            ItemStack donor=setEnhancement(forgeWeapon(HuntForge.recipe(12),job),10);
            ItemStack target=forgeWeapon(HuntForge.recipe(13),job);
            var result=transfer(donor,target);
            if(result==null||result.gold()!=250||result.shards()!=10)throw new IllegalStateException("Transfer quote "+job);
            var restored=ItemStack.deserializeBytes(result.target().serializeAsBytes());
            if(n(donor,upgrade)!=10||n(target,upgrade)!=0||n(result.source(),upgrade)!=0
                    ||n(restored,upgrade)!=10||!str(restored,gearUid).equals(str(target,gearUid))
                    ||!str(result.source(),gearUid).equals(str(donor,gearUid))
                    ||!str(restored,k("relic_name")).equals(str(target,k("relic_name")))
                    ||itemStats(restored).attack()!=itemStats(target).attack()+20
                    ||itemStats(restored).crit()!=itemStats(target).crit()||transfer(donor,restored)!=null
                    ||transfer(result.source(),target)!=null)
                throw new IllegalStateException("Transfer metadata "+job);
        }
    }

    void verifySockets(){
        ItemStack legacy=new ItemStack(Material.IRON_SWORD);ItemMeta legacyMeta=legacy.getItemMeta();
        legacyMeta.getPersistentDataContainer().set(rarity,PersistentDataType.INTEGER,3);
        legacyMeta.getPersistentDataContainer().set(atk,PersistentDataType.INTEGER,10);
        legacyMeta.getPersistentDataContainer().set(def,PersistentDataType.INTEGER,3);
        legacyMeta.getPersistentDataContainer().set(crit,PersistentDataType.INTEGER,5);legacy.setItemMeta(legacyMeta);
        if(GearSocket.capacityForRank(n(legacy,rarity))!=1||itemStats(legacy).attack()!=10||n(legacy,socketGem0)!=0||n(legacy,socketGem1)!=0)
            throw new IllegalStateException("Legacy gear socket default changed data");
        ItemStack socketed=legacy.clone();ItemMeta socketMeta=socketed.getItemMeta();
        socketMeta.getPersistentDataContainer().set(rarity,PersistentDataType.INTEGER,4);
        socketMeta.getPersistentDataContainer().set(socketGem0,PersistentDataType.INTEGER,1);
        socketMeta.getPersistentDataContainer().set(socketGem1,PersistentDataType.INTEGER,3);socketed.setItemMeta(socketMeta);
        ForgeStats expected=new ForgeStats(12,3,7);
        ItemStack restored=ItemStack.deserializeBytes(socketed.serializeAsBytes());
        ItemStack[] bag=new ItemStack[36];bag[0]=restored;
        if(GearSocket.capacityForRank(n(restored,rarity))!=2||socketCount(restored)!=2||!expected.equals(itemStats(restored))
                ||stat(List.of(restored),Map.of(),atk)!=12||stat(List.of(restored),Map.of(),crit)!=7
                ||!batchQuote(bag,35,5).items().isEmpty()
                ||GearSocket.goldCost(1)!=40||GearSocket.goldCost(2)!=50||GearSocket.goldCost(3)!=60||GearSocket.SHARDS!=2)
            throw new IllegalStateException("Socket bonus, cost, or serialization mismatch");
        plugin.getLogger().info("Equipment sockets verified legacy defaults, two gem types, costs, and serialized stats");
    }

    void verifyForge(){
        var ids=new java.util.HashSet<String>();
        for(int id=12;id<15;id++)for(var job:RpgPlugin.Job.values()){
            var r=HuntForge.recipe(id);
            var item=forgeWeapon(r,job);
            if(id==12&&job.ordinal()==0)verifyBlessing(item);
            verifyReforge(item,0);verifyReforge(item,2);
            var copy=ItemStack.deserializeBytes(item.serializeAsBytes());
            var enhanced=copy.clone();
            var meta=enhanced.getItemMeta();
            meta.getPersistentDataContainer().set(upgrade,PersistentDataType.INTEGER,3);
            enhanced.setItemMeta(meta);
            if(!itemStats(enhanced).equals(new ForgeStats(r.attack()+6,0,r.crit())))
                throw new IllegalStateException("Forge weapon comparison "+job);
            int model=1000+job.ordinal()*10+r.rank();
            if(!isGear(copy)||copy.getType()!=job.weapon||!job.name().equals(str(copy,weapon))
                    ||!"무기".equals(str(copy,slot))||!str(copy,setKey).isEmpty()
                    ||!r.title(job).equals(str(copy,k("relic_name")))||n(copy,req)!=r.level()
                    ||n(copy,atk)!=r.attack()||n(copy,crit)!=r.crit()||n(copy,rarity)!=r.rank()
                    ||item.getItemMeta().getCustomModelData()!=model||copy.getItemMeta().getCustomModelData()!=model
                    ||!str(item,gearUid).equals(str(copy,gearUid))||!ids.add(str(copy,gearUid)))
                throw new IllegalStateException("Weapon round trip failed "+job+" "+id);
        }
        plugin.getLogger().info("Hunt forge verified "+ids.size()+" class weapon round trips");
        for(int id=0;id<12;id++){
            var r=HuntForge.recipe(id);
            var item=forgeArmor(r);
            verifyReforge(item,1);verifyReforge(item,2);
            var copy=ItemStack.deserializeBytes(item.serializeAsBytes());
            var enhanced=copy.clone();
            var meta=enhanced.getItemMeta();
            meta.getPersistentDataContainer().set(upgrade,PersistentDataType.INTEGER,3);
            enhanced.setItemMeta(meta);
            if(!itemStats(enhanced).equals(new ForgeStats(0,r.defense()+3,r.crit())))
                throw new IllegalStateException("Forge armor comparison "+id);
            if(!isGear(copy)||!(copy.getItemMeta() instanceof org.bukkit.inventory.meta.ArmorMeta armor)
                    ||!armor.hasTrim()||n(copy,req)!=r.level()||n(copy,def)!=r.defense()||n(copy,crit)!=r.crit()
                    ||!setName(r.rank()).equals(str(copy,setKey))||!HuntForge.PARTS.get(r.part()).equals(str(copy,slot)))
                throw new IllegalStateException("Invalid crafted armor "+id);
        }
        plugin.getLogger().info("Hunt forge verified 12 trimmed armor round trips");
    }
    ItemStack dungeonGear(Player player,DungeonLoot target,int rank){
        var random=ThreadLocalRandom.current();
        return create(player,rank,3,target.itemKind(random.nextInt(target.kinds)));
    }
    private ItemStack create(Player p,int rank,int tier){
        return create(p,rank,tier,ThreadLocalRandom.current().nextInt(8));
    }
    private ItemStack create(Player p,int rank,int tier,int kind){
        Material mat=switch(kind){
            case 0->plugin.jobWeapon(p);case 1->Material.IRON_HELMET;case 2->Material.IRON_CHESTPLATE;
            case 3->Material.IRON_LEGGINGS;case 4->Material.IRON_BOOTS;case 5->Material.GOLD_NUGGET;
            case 6->Material.AMETHYST_SHARD;default->Material.PHANTOM_MEMBRANE;
        };
        ItemStack i=new ItemStack(mat);ItemMeta m=i.getItemMeta();var d=m.getPersistentDataContainer();
        d.set(rarity,PersistentDataType.INTEGER,rank);d.set(upgrade,PersistentDataType.INTEGER,0);
        d.set(gearUid,PersistentDataType.STRING,UUID.randomUUID().toString());
        d.set(req,PersistentDataType.INTEGER,tier==3?5:tier==2?3:1);
        d.set(slot,PersistentDataType.STRING,switch(kind){
            case 0->"무기";case 1->"투구";case 2->"갑옷";case 3->"각반";case 4->"장화";
            case 5->"반지";case 6->"목걸이";default->"망토";
        });
        if(kind==0)d.set(weapon,PersistentDataType.STRING,plugin.playerJob(p));
        else if(rank>=2)d.set(setKey,PersistentDataType.STRING,setName(rank));
        roll(m,kind==0,rank);
        if(kind>=5){
            var data=m.getPersistentDataContainer();
            if(kind==5){data.set(atk,PersistentDataType.INTEGER,1+rank);data.set(def,PersistentDataType.INTEGER,0);data.set(crit,PersistentDataType.INTEGER,3+rank*2);}
            else if(kind==6){data.set(atk,PersistentDataType.INTEGER,0);data.set(def,PersistentDataType.INTEGER,1+rank*2);data.set(crit,PersistentDataType.INTEGER,1+rank);}
            else{data.set(atk,PersistentDataType.INTEGER,rank);data.set(def,PersistentDataType.INTEGER,1+rank);data.set(crit,PersistentDataType.INTEGER,rank);}
        }
        m.setUnbreakable(true);m.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
        i.setItemMeta(m);refresh(i);return i;
    }
    private String setName(int rank){return switch(rank){case 2->"석실 수호";case 3->"황혼 감시자";case 4->"봉인 파수";default->"고대 수호";};}
    private void roll(ItemMeta m,boolean isWeapon,int rank){
        var d=m.getPersistentDataContainer();var r=ThreadLocalRandom.current();
        d.set(atk,PersistentDataType.INTEGER,isWeapon?2+rank*2+r.nextInt(4):0);
        d.set(def,PersistentDataType.INTEGER,isWeapon?0:1+rank+r.nextInt(3));
        d.set(crit,PersistentDataType.INTEGER,rank+r.nextInt(isWeapon?8:3));
    }
    private void refresh(ItemStack i){
        ItemMeta m=i.getItemMeta();int rank=n(i,rarity),up=n(i,upgrade);
        String part=str(i,slot),job=str(i,weapon);
        String named=str(i,new NamespacedKey(plugin,"relic_name"));
        m.setDisplayName(C[rank]+R[rank]+" · "+(named.isEmpty()?part:named)+(up>0?" §e+"+up:""));
        List<String> lore=new ArrayList<>(List.of("§7━━━━━━━━━━━━━━","§7필요 레벨 §f"+n(i,req),"§7직업 §f"+(job.isEmpty()?"공용":switch(job){case "WARRIOR"->"전사";case "MAGE"->"마법사";case "ARCHER"->"궁수";case "ASSASSIN"->"암살자";case "PALADIN"->"성기사";case "NECROMANCER"->"강령술사";case "LANCER"->"창술사";case "MONK"->"무투가";default->job;})));
        String set=str(i,setKey);if(!set.isEmpty()){lore.add("§d세트 · "+set);lore.add("§72부위 · "+setTwoBonus(set));lore.add("§74부위 · "+setFourBonus(set));}
        if(n(i,atk)>0)lore.add("§c공격력 +"+(n(i,atk)+up*2));
        if(n(i,def)>0)lore.add("§b방어력 +"+(n(i,def)+up));
        lore.add("§e치명타 확률 +"+n(i,crit)+"%");lore.add("§7강화 "+up+"/10");
        if(up>=0&&up<10&&n(i,misses)>0)lore.add("§6장인의 축복 · 다음 강화 "+quote(i).chance()+"%");
        if(!job.isEmpty())lore.add("§7우클릭 / Shift+우클릭 / F / Shift+F");
        if("ARCHER".equals(job))lore.add("§e보조 손에 화살을 들면 우클릭으로 일반 사격");
        if(pending(i))lore.add("§6재련 후보 보관 중 · 장비 공방에서 선택");
        if(isLocked(i))lore.add("§c잠금 · 드롭/분해/판매/재련 보호");
        int capacity=GearSocket.capacityForRank(rank),installed=socketCount(i);
        if(capacity>0){lore.add("§b보석 소켓 "+installed+"/"+capacity);for(int index=0;index<installed;index++)lore.add("§7· "+gemName(n(i,socketKey(index))));}
        lore.add("§7Shift+Q → 장비 공방 → 가방에서 장비 선택");m.setLore(lore);i.setItemMeta(m);if(plugin.visuals()!=null)plugin.visuals().skin(i);
    }
    private List<ItemStack> equipped(Player p){return equipped(p,p.getInventory().getItemInMainHand());}
    private List<ItemStack> equipped(Player p,ItemStack hand){
        List<ItemStack> result=new ArrayList<>();
        if(isGear(hand)&&usable(p,hand)&&!str(hand,weapon).isEmpty())result.add(hand);
        ItemStack[] armor=p.getInventory().getArmorContents();String[] slots={"장화","각반","갑옷","투구"};
        for(int i=0;i<armor.length;i++)if(isGear(armor[i])&&usable(p,armor[i])&&slots[i].equals(str(armor[i],slot)))result.add(armor[i]);
        for(String accessory:List.of("반지","목걸이","망토")){
            ItemStack item=accessory(p,accessory);
            if(isGear(item)&&usable(p,item))result.add(item);
        }
        return result;
    }
    private String accessoryKey(String accessory){return switch(accessory){case "반지"->"ring";case "목걸이"->"necklace";case "망토"->"cape";default->"";};}
    private ItemStack accessory(Player p,String accessory){
        String key=accessoryKey(accessory);if(key.isEmpty())return null;
        ItemStack item=plugin.getConfig().getItemStack(plugin.playerPath(p)+".accessories."+key);
        return isGear(item)&&accessory.equals(str(item,slot))?item:null;
    }
    ItemStack accessoryForClient(Player p,String accessory){return accessory(p,accessory);}
    void refreshAccessoryModels(Player p){
        boolean changed=false;
        for(String part:List.of("반지","목걸이","망토")){
            ItemStack item=accessory(p,part);
            if(item!=null&&plugin.visuals()!=null&&plugin.visuals().skin(item))accessory(p,part,item);
        }
    }
    private void accessory(Player p,String accessory,ItemStack item){
        String key=accessoryKey(accessory);if(key.isEmpty())return;
        String path=plugin.playerPath(p)+".accessories."+key;
        plugin.getConfig().set(path,item==null?null:item.clone());plugin.changed();
    }
    private Map<String,Integer> activeSets(Player p){return activeSets(equipped(p));}
    private Map<String,Integer> activeSets(List<ItemStack> items){
        Map<String,Integer> counts=new HashMap<>();
        for(ItemStack item:items){
            String set=str(item,setKey);
            if(!set.isEmpty())counts.merge(set,1,Integer::sum);
        }
        return counts;
    }
    private int setPieces(Player p){
        int best=0;for(int count:activeSets(p).values())best=Math.max(best,count);return best;
    }
    private double setAttackMultiplier(Map<String,Integer> sets){
        double multiplier=1.0;
        if(sets.getOrDefault("석실 수호",0)>=2)multiplier*=1.03;
        if(sets.getOrDefault("황혼 감시자",0)>=4)multiplier*=1.05;
        if(sets.getOrDefault("고대 수호",0)>=2)multiplier*=1.04;
        return multiplier;
    }
    private double setDamageReduction(Player p){
        Map<String,Integer> sets=activeSets(p);
        return (sets.getOrDefault("석실 수호",0)>=4?.08:0)+(sets.getOrDefault("봉인 파수",0)>=4?.06:0);
    }
    private String setTwoBonus(String set){return switch(set){
        case "석실 수호"->"공격력 3% 증가";case "황혼 감시자"->"치명타 +5%";
        case "봉인 파수"->"방어력 +4";case "고대 수호"->"공격력 4% 증가";
        default->"세트 효과 활성";
    };}
    private String setFourBonus(String set){return switch(set){
        case "석실 수호"->"받는 피해 8% 감소";case "황혼 감시자"->"공격력 5% 증가";
        case "봉인 파수"->"받는 피해 6% 감소";case "고대 수호"->"치명타 +8%";
        default->"추가 세트 효과 활성";
    };}
    private int stat(Player p,NamespacedKey key){
        var items=equipped(p);
        return stat(items,activeSets(items),key);
    }
    private int stat(List<ItemStack> items,Map<String,Integer> sets,NamespacedKey key){
        int value=0;
        for(ItemStack i:items){ForgeStats stats=itemStats(i);value+=key.equals(atk)?stats.attack():key.equals(def)?stats.defense():key.equals(crit)?stats.crit():0;}
        if(key.equals(crit)){
            if(sets.getOrDefault("황혼 감시자",0)>=2)value+=5;
            if(sets.getOrDefault("고대 수호",0)>=4)value+=8;
        }
        if(key.equals(def)&&sets.getOrDefault("봉인 파수",0)>=2)value+=4;
        return value;
    }
    private final Map<Projectile,AttackProfile> shots=new WeakHashMap<>();
    // Player-facing ammo feedback is transient; it never changes inventory or saved progression.
    private final Map<UUID,Long> emptyAmmoNotice=new HashMap<>();

    private AttackProfile profile(Player player,ItemStack hand){
        var items=equipped(player,hand);
        var sets=activeSets(items);
        return new AttackProfile(player.getUniqueId(),stat(items,sets,atk),
            plugin.progression().attackMultiplier(player)*setAttackMultiplier(sets),
            5+stat(items,sets,crit)+plugin.progression().critBonus(player));
    }

    @EventHandler(ignoreCancelled=true,priority=EventPriority.HIGH)
    public void checkBow(EntityShootBowEvent event){
        if(event.getEntity() instanceof Player player&&!usable(player,event.getBow())){
            event.setCancelled(true);
            player.sendMessage("§c활의 직업 또는 레벨 조건을 확인하세요.");
        }
    }

    @EventHandler(ignoreCancelled=true,priority=EventPriority.MONITOR)
    public void rememberShot(EntityShootBowEvent event){
        if(event.getEntity() instanceof Player player&&event.getProjectile() instanceof Projectile shot){
            shots.put(shot,profile(player,event.getBow()));
            if("ARCHER".equals(plugin.playerJob(player))&&event.getBow()!=null&&event.getBow().getType()==Material.BOW)
                showAmmoAfterShot(player);
        }
    }

    private boolean isArrow(ItemStack item){
        if(item==null)return false;
        return switch(item.getType()){
            case ARROW,SPECTRAL_ARROW,TIPPED_ARROW -> true;
            default -> false;
        };
    }

    int arrowCount(Player player){
        int total=0;
        ItemStack off=player.getInventory().getItemInOffHand();
        if(isArrow(off))total+=off.getAmount();
        for(ItemStack item:player.getInventory().getStorageContents())if(isArrow(item))total+=item.getAmount();
        return total;
    }
    int clientAmmo(Player player){return "ARCHER".equals(plugin.playerJob(player))?arrowCount(player):-1;}

    @EventHandler public void clearAmmoNotice(org.bukkit.event.player.PlayerQuitEvent event){
        emptyAmmoNotice.remove(event.getPlayer().getUniqueId());
    }

    private void showAmmoAfterShot(Player player){
        plugin.getServer().getScheduler().runTask(plugin,()->{
            if(!player.isOnline())return;
            int ammo=arrowCount(player);
            UUID id=player.getUniqueId();
            if(ammo>0)emptyAmmoNotice.remove(id);
            String supply=plugin.dungeon().active(player)?"던전 밖에서 보급":
                plugin.town().firstHuntClaimed(player)?"Shift+Q → 모험가 길드":"마을 상인 미라";
            String reload=isArrow(player.getInventory().getItemInOffHand())?"":" · 일반 사격은 보조 손에 화살 장착";
            player.sendActionBar(ammo==0?"§c화살 없음 · "+supply:"§e화살 "+ammo+"개 남음"+reload);
            plugin.syncAmmo(player);
            if(ammo==0){
                long now=System.currentTimeMillis();
                Long last=emptyAmmoNotice.get(id);
                if(last==null||now-last>=8000L){
                    emptyAmmoNotice.put(id,now);
                    player.sendMessage("§c화살이 떨어졌습니다. "+supply+" · 16발 / 15골드");
                }
            }
        });
    }

    @EventHandler(ignoreCancelled=true,priority=EventPriority.HIGH)
    public void damage(EntityDamageByEntityEvent e){
        Player p=e.getDamager() instanceof Player a?a:e.getDamager() instanceof Projectile b&&b.getShooter() instanceof Player c?c:null;
        if(p!=null&&e.getEntity() instanceof Monster){
            if(e.getDamage()<=0)return;
            AttackProfile attack=null;
            if(e.getDamager() instanceof Projectile shot){
                attack=shots.get(shot);
                // Untracked arrows (e.g. reloaded chunks) retain vanilla damage.
                if(attack==null&&shot instanceof AbstractArrow&&!(shot instanceof Trident))return;
                if(attack!=null&&!attack.belongsTo(p.getUniqueId()))return;
            }
            if(attack==null){
                ItemStack hand=p.getInventory().getItemInMainHand();
                if(!usable(p,hand)){e.setCancelled(true);p.sendMessage("§c장비 사용 조건 미충족");return;}
                attack=profile(p,hand);
            }
            boolean critical=attack.critical(ThreadLocalRandom.current().nextInt(100));
            if(critical)criticalHits.add(e);
            e.setDamage(attack.damage(e.getDamage(),critical));
        }
        if(e.getEntity() instanceof Player target)e.setDamage(e.getDamage()*(1-Math.min(.65,stat(target,def)*.018+plugin.progression().defense(target)+setDamageReduction(target))));
    }
    List<String> statsLines(Player p){
        List<String> lines=new ArrayList<>(List.of("§c공격 +"+stat(p,atk),"§b방어 +"+stat(p,def),
            "§e치명타 "+Math.min(75,5+stat(p,crit)+plugin.progression().critBonus(p))+"%",
            "§6골드 "+gold(p),"§d강화 결정 "+count(p),"§5최고 세트 "+setPieces(p)+"/4"));
        activeSets(p).forEach((name,pieces)->lines.add("§d"+name+" §f"+pieces+"/4 §7"+(pieces>=4?setFourBonus(name):pieces>=2?setTwoBonus(name):"세트 부품 수집 중")));
        return lines;
    }
    int[] clientStats(Player p){return new int[]{stat(p,atk),stat(p,def),Math.min(75,5+stat(p,crit)+plugin.progression().critBonus(p)),count(p),setPieces(p)};}
    String clientGearDetail(ItemStack item){
        return clientGearDetail(item,true);
    }
    String clientGearDetail(ItemStack item,boolean includeLock){
        if(!isGear(item))return "";
        String raw=String.join("~",str(item,slot),Integer.toString(n(item,rarity)),Integer.toString(n(item,upgrade)),Integer.toString(n(item,req)),Integer.toString(n(item,atk)),Integer.toString(n(item,def)),Integer.toString(n(item,crit)),str(item,weapon),isLocked(item)?"1":"0");
        if(!includeLock)raw=raw.substring(0,raw.lastIndexOf('~'));
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    String clientGearName(ItemStack item){
        if(!isGear(item))return "";
        String name=item.getItemMeta().hasDisplayName()?item.getItemMeta().getDisplayName():item.getType().name().replace("_"," ");
        name=name.replaceAll("§[0-9a-fk-or]","").replace('|','/').replace('\n',' ').replace('\r',' ');
        if(name.length()>72)name=name.substring(0,72);
        return name+(item.getAmount()>1?" ×"+item.getAmount():"");
    }
    private boolean canViewGear(Player p){
        if(!p.isOnline()||p.isDead()||(p.getGameMode()!=GameMode.SURVIVAL&&p.getGameMode()!=GameMode.ADVENTURE))return false;
        if(plugin.dungeon()!=null&&plugin.dungeon().active(p)){p.sendMessage("§c던전 진행 중에는 장비를 변경할 수 없습니다. 퇴장 후 공방을 이용하세요.");return false;}
        return true;
    }
    private boolean canManageGear(Player p){
        if(!canViewGear(p))return false;
        long seconds=plugin.gearWaitSeconds(p);
        if(seconds>0){
            p.sendMessage("§c전투 중 · 장비 변경까지 "+seconds+"초 남음 §7(추가 피해 시 갱신)");
            return false;
        }
        return true;
    }
    boolean unequipSlot(Player p,int equipmentSlot){
        if(!canManageGear(p))return false;
        if(equipmentSlot<0||equipmentSlot>7){p.sendMessage("§c잘못된 장비 슬롯입니다.");return false;}
        if(equipmentSlot>=5){
            String target=List.of("반지","목걸이","망토").get(equipmentSlot-5);
            ItemStack item=accessory(p,target);
            if(item==null){p.sendMessage("§e해제할 "+target+"가 없습니다.");return false;}
            int storage=p.getInventory().firstEmpty();
            if(storage<0){p.sendMessage("§c가방이 가득 차서 장신구를 해제할 수 없습니다.");return false;}
            p.getInventory().setItem(storage,item.clone());accessory(p,target,null);commitWorkshop(p);p.updateInventory();
            p.playSound(p.getLocation(),Sound.ITEM_ARMOR_EQUIP_IRON,.65f,.85f);p.sendMessage("§a"+target+"를 가방으로 옮겼습니다.");return true;
        }
        int storage=p.getInventory().firstEmpty();
        if(storage<0){p.sendMessage("§c가방이 가득 차서 장비를 해제할 수 없습니다.");return false;}
        ItemStack equipped=switch(equipmentSlot){
            case 0->p.getInventory().getItemInMainHand();
            case 1->p.getInventory().getHelmet();
            case 2->p.getInventory().getChestplate();
            case 3->p.getInventory().getLeggings();
            case 4->p.getInventory().getBoots();
            default->null;
        };
        if(!isGear(equipped)){p.sendMessage("§e해제할 RPG 장비가 없습니다.");return false;}
        p.getInventory().setItem(storage,equipped.clone());
        switch(equipmentSlot){
            case 0->p.getInventory().setItemInMainHand(new ItemStack(Material.AIR));
            case 1->p.getInventory().setHelmet(null);
            case 2->p.getInventory().setChestplate(null);
            case 3->p.getInventory().setLeggings(null);
            case 4->p.getInventory().setBoots(null);
            default->{return false;}
        }
        commitWorkshop(p);p.updateInventory();p.playSound(p.getLocation(),Sound.ITEM_ARMOR_EQUIP_IRON,.65f,.85f);
        p.sendMessage("§a장비를 가방으로 옮겼습니다.");return true;
    }
    String selectionToken(ItemStack item){
        if(!isGear(item))return "";
        String visible=clientGearName(item)+"|"+clientGearDetail(item);
        return UUID.nameUUIDFromBytes(visible.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
    }
    boolean equipChecked(Player p,int index,String token){
        if(!canManageGear(p)||index<0||index>=36)return false;
        if(token.isEmpty()||!token.equals(selectionToken(p.getInventory().getItem(index)))){p.sendMessage("§e장비 정보가 변경되었습니다. 다시 선택하세요.");return false;}
        return equipFromInventory(p,index);
    }
    boolean equipFromInventory(Player p,int index){
        if(!canManageGear(p))return false;
        if(index<0||index>=36){p.sendMessage("§c잘못된 인벤토리 슬롯입니다.");return false;}
        ItemStack incoming=p.getInventory().getItem(index);
        if(!isGear(incoming)||incoming.getAmount()!=1){p.sendMessage("§c이 슬롯에는 장착 가능한 JSP-RPG 장비가 없습니다.");return false;}
        if(!usable(p,incoming)){p.sendMessage("§c직업 또는 필요 레벨이 맞지 않아 장착할 수 없습니다.");return false;}
        String target=str(incoming,slot);ItemStack previous;
        switch(target){
            case "무기" -> {
                int held=p.getInventory().getHeldItemSlot();
                if(index==held){p.sendMessage("§e이미 주무기로 들고 있습니다.");return true;}
                previous=p.getInventory().getItem(held);
                p.getInventory().setItem(held,incoming);
                p.getInventory().setItem(index,previous);
            }
            case "투구" -> {previous=p.getInventory().getHelmet();p.getInventory().setHelmet(incoming);p.getInventory().setItem(index,previous);}
            case "갑옷" -> {previous=p.getInventory().getChestplate();p.getInventory().setChestplate(incoming);p.getInventory().setItem(index,previous);}
            case "각반" -> {previous=p.getInventory().getLeggings();p.getInventory().setLeggings(incoming);p.getInventory().setItem(index,previous);}
            case "장화" -> {previous=p.getInventory().getBoots();p.getInventory().setBoots(incoming);p.getInventory().setItem(index,previous);}
            case "반지","목걸이","망토" -> {previous=accessory(p,target);accessory(p,target,incoming);p.getInventory().setItem(index,previous);}
            default -> {p.sendMessage("§c알 수 없는 장비 슬롯입니다.");return false;}
        }
        commitWorkshop(p);p.updateInventory();p.playSound(p.getLocation(),Sound.ITEM_ARMOR_EQUIP_IRON,.7f,1.1f);
        p.sendMessage("§a"+target+" 장비를 교체했습니다.");return true;
    }
    void stats(Player p){p.sendMessage("§6◆ 장비 능력치 §f공격 +"+stat(p,atk)+" | 방어 +"+stat(p,def)+" | 치명타 "+Math.min(75,5+stat(p,crit)+plugin.progression().critBonus(p))+"%");p.sendMessage("§e골드 "+gold(p)+" §d강화 결정 "+count(p)+" §5세트 방어구 "+setPieces(p)+"/4");}
    void testLoot(Player p){give(p,create(p,2,0));give(p,shards(30));gold(p,1000);stats(p);}
    void testSocket(Player p){
        ItemStack item=create(p,4,3,0);ItemMeta meta=item.getItemMeta();
        meta.getPersistentDataContainer().set(req,PersistentDataType.INTEGER,0);
        meta.getPersistentDataContainer().set(k("relic_name"),PersistentDataType.STRING,"Paper 소켓 검증 장비");
        item.setItemMeta(meta);refresh(item);
        for(ItemStack overflow:p.getInventory().addItem(item,shards(20)).values())give(p,overflow);
        gold(p,2000);commitWorkshop(p);p.updateInventory();
        p.sendMessage("§aPaper 소켓 검증 장비와 골드 2,000 G · 강화 결정 20개 지급");
    }
    private static final String[] STAT_NAMES={"공격력","방어력","치명타"};
    private NamespacedKey statKey(int stat){return stat==0?atk:stat==1?def:crit;}
    private NamespacedKey origin(int stat){return k("reforge_origin_"+stat);}
    private boolean pending(ItemStack item){return n(item,k("reforge_stat"))!=0;}

    private Reforge range(ItemStack item,int stat){
        if(stat<0||stat>2)return null;
        int current=n(item,statKey(stat));
        int base=item.getItemMeta().getPersistentDataContainer().getOrDefault(origin(stat),PersistentDataType.INTEGER,current);
        if(stat!=2&&current==0)return null;
        try{return new Reforge(stat,base,current);}
        catch(IllegalArgumentException invalid){return null;}
    }

    private ItemStack offer(ItemStack item,Reforge q,int index){
        if(pending(item)||isLocked(item)||!q.equals(range(item,q.stat()))||q.better()==0)
            throw new IllegalArgumentException("Unavailable reforge");
        ItemStack copy=item.clone();
        ItemMeta m=copy.getItemMeta();
        var data=m.getPersistentDataContainer();
        data.set(origin(q.stat()),PersistentDataType.INTEGER,q.base());
        data.set(k("reforge_stat"),PersistentDataType.INTEGER,q.stat()+1);
        data.set(k("reforge_value"),PersistentDataType.INTEGER,q.result(index));
        copy.setItemMeta(m);
        refresh(copy);
        return copy;
    }

    private ItemStack resolve(ItemStack item,boolean apply){
        if(!pending(item)||isLocked(item))return null;
        ItemStack copy=item.clone();
        ItemMeta m=copy.getItemMeta();
        var data=m.getPersistentDataContainer();
        if(apply){
            int stat=n(item,k("reforge_stat"))-1;
            Reforge q=range(item,stat);
            Integer value=data.get(k("reforge_value"),PersistentDataType.INTEGER);
            if(q==null||value==null||!q.accepts(value))return null;
            data.set(statKey(stat),PersistentDataType.INTEGER,value);
        }
        data.remove(k("reforge_stat"));
        data.remove(k("reforge_value"));
        copy.setItemMeta(m);
        refresh(copy);
        return copy;
    }

    private ItemStack statButton(ItemStack item,int stat){
        Reforge q=range(item,stat);
        if(q==null)return button(Material.GRAY_DYE,"§8"+STAT_NAMES[stat]+" · 대상 옵션 없음");
        String unit=stat==2?"%":"";
        int bonus=contribution(item,statKey(stat))-q.current();
        ItemStack icon=button(Material.PAPER,"§6"+STAT_NAMES[stat]+"  §f"+(q.current()+bonus)+unit,
            "§7강화 포함 범위 "+(q.low()+bonus)+"~"+(q.high()+bonus)+unit+" · 현재 값 제외",
            "§7상승 후보 "+q.better()+" / "+q.choices()+" · 각 후보 동일 확률",
            "§7다른 옵션과 강화 단계 유지",
            q.better()==0?"§a최고 수치 달성":"§eShift+좌클릭 · "+Reforge.GOLD+" G / 결정 "+Reforge.SHARDS+"개");
        ItemMeta m=icon.getItemMeta();
        m.setCustomModelData(stat==0?9102:stat==1?9118:9119);
        icon.setItemMeta(m);
        return icon;
    }

    private String change(String name,int before,int after,String unit){
        int delta=after-before;
        return "§7"+name+" "+before+unit+" → "+(delta>0?"§a":delta<0?"§c":"§f")+after+unit+
            (delta==0?"":" ("+(delta>0?"+":"")+delta+")");
    }

    private void showReforge(Menu menu,Player p,ItemStack item){
        menu.reforging=true;
        Inventory inv=menu.inventory;
        ItemStack pane=button(Material.BLACK_STAINED_GLASS_PANE," ");
        for(int i=0;i<27;i++)inv.setItem(i,pane);
        inv.setItem(4,item.clone());
        inv.setItem(26,button(Material.ARROW,"§e공방으로 돌아가기","§7미결정 후보는 장비에 저장됩니다."));
        if(isLocked(item)){
            inv.setItem(13,button(Material.BARRIER,"§c장비 잠금을 먼저 해제하세요"));return;
        }
        if(!pending(item)){
            for(int stat=0;stat<3;stat++)inv.setItem(10+stat*3,statButton(item,stat));
            long g=gold(p);int stock=count(p);
            inv.setItem(22,button(Material.GOLD_INGOT,"§6선택 재련 · 옵션 하나만 변경",
                "§7보유 "+g+" G / 결정 "+stock+"개",
                g<Reforge.GOLD?"§c골드 "+(Reforge.GOLD-g)+" G 부족":"§a골드 충분",
                stock<Reforge.SHARDS?"§c결정 "+(Reforge.SHARDS-stock)+"개 부족":"§a결정 충분",
                "§7후보 생성 시 결제 · 기존 값 유지 시에도 환불 없음"));
            return;
        }
        inv.setItem(11,button(Material.BOOK,"§f기존 옵션 유지","§7좌클릭 · 후보 삭제, 환불 없음"));
        ItemStack candidate=resolve(item,true);
        if(candidate==null){inv.setItem(13,button(Material.BARRIER,"§c잘못된 후보 · 기존 옵션을 유지하세요"));return;}
        ForgeStats a=itemStats(item),b=itemStats(candidate);
        inv.setItem(13,button(Material.ENCHANTED_BOOK,"§6재련 결과 · 강화 포함",
            change("공격력",a.attack(),b.attack(),""),change("방어력",a.defense(),b.defense(),""),
            change("치명타",a.crit(),b.crit(),"%"),"§7창을 닫아도 결정 전까지 기존 능력치 적용"));
        inv.setItem(15,button(Material.EMERALD,"§a새 옵션 적용","§eShift+좌클릭 · 추가 비용 없음"));
    }

    private void reforgeClick(Menu menu,Player p,InventoryClickEvent event,int slot){
        if(slot==26){reopen(p);return;}
        if(!canManageGear(p))return;
        ItemStack item=p.getInventory().getItemInMainHand();
        if(menu.quotedItem==null||!menu.quotedItem.equals(item)||menu.quotedSlot!=p.getInventory().getHeldItemSlot()
                ||isLocked(item)||salePrice(n(item,rarity),n(item,upgrade))==0){reopen(p);return;}
        ItemStack result;
        boolean paid=!pending(item);
        if(paid){
            if(slot!=10&&slot!=13&&slot!=16)return;
            if(event.getClick()!=ClickType.SHIFT_LEFT){p.sendMessage("§eShift+좌클릭으로 후보를 뽑으세요.");return;}
            var q=range(item,(slot-10)/3);
            if(q==null||q.better()==0){p.sendMessage("§7재련할 수 없는 옵션입니다.");return;}
            if(gold(p)<Reforge.GOLD||count(p)<Reforge.SHARDS){p.sendMessage("§c재화가 부족합니다.");return;}
            result=offer(item,q,ThreadLocalRandom.current().nextInt(q.choices()));
        }else{
            boolean keep=slot==11&&event.getClick()==ClickType.LEFT;
            boolean apply=slot==15&&event.getClick()==ClickType.SHIFT_LEFT;
            if(!keep&&!apply)return;
            result=resolve(item,apply);
            if(result==null)return;
        }
        if(paid){gold(p,-Reforge.GOLD);spend(p,Reforge.SHARDS);}
        p.getInventory().setItemInMainHand(result);
        menu.quotedItem=result.clone();
        commitWorkshop(p);
        p.sendMessage(paid?"§6재련 후보 저장 · -60 G / 결정 -3":slot==11?"§f기존 옵션 유지":"§a새 옵션 적용 완료");
        showReforge(menu,p,result);
    }

    private record BatchQuote(Map<Integer,ItemStack> items, int gold, int shards) {}

    private BatchQuote batchQuote(ItemStack[] storage,int held,int maxRank){
        Map<Integer,ItemStack> items=new LinkedHashMap<>();
        int proceeds=0, recovered=0;
        for(int index=0;index<storage.length;index++){
            ItemStack item=storage[index];
            if(index==held||!isGear(item)||item.getAmount()!=1||isLocked(item)||pending(item)
                    ||hasSockets(item)||n(item,upgrade)!=0||!str(item,k("relic_name")).isEmpty()||!str(item,setKey).isEmpty())continue;
            if(item.getItemMeta().getPersistentDataContainer().has(origin(0),PersistentDataType.INTEGER)
                    ||item.getItemMeta().getPersistentDataContainer().has(origin(1),PersistentDataType.INTEGER)
                    ||item.getItemMeta().getPersistentDataContainer().has(origin(2),PersistentDataType.INTEGER))continue;
            int rank=n(item,rarity),price=salePrice(rank,0);
            if(rank>maxRank||price==0)continue;
            items.put(index,item.clone());
            proceeds+=price;
            recovered+=1+rank;
        }
        return new BatchQuote(items,proceeds,recovered);
    }

    /** Prepare a storage replacement without mutating the provided items. */
    private ItemStack[] batchStorage(ItemStack[] storage,BatchQuote batch,boolean salvage){
        ItemStack[] next=storage.clone();
        for(int index:batch.items().keySet())next[index]=null;
        if(!salvage)return next;
        ItemStack crystal=shards(1);
        int remaining=batch.shards(), limit=crystal.getMaxStackSize();
        for(int i=0;i<next.length&&remaining>0;i++){
            ItemStack item=next[i];
            if(item==null||!item.isSimilar(crystal)||item.getAmount()>=limit)continue;
            int amount=Math.min(remaining,limit-item.getAmount());
            next[i]=item.clone();
            next[i].setAmount(item.getAmount()+amount);
            remaining-=amount;
        }
        for(int i=0;i<next.length&&remaining>0;i++){
            if(next[i]!=null&&!next[i].getType().isAir())continue;
            int amount=Math.min(remaining,limit);
            next[i]=shards(amount);
            remaining-=amount;
        }
        return remaining==0?next:null;
    }

    private ItemStack workshopIcon(int model,String name,String... lines){
        ItemStack icon=button(Material.PAPER,name,lines);
        ItemMeta meta=icon.getItemMeta();
        meta.setCustomModelData(model);
        icon.setItemMeta(meta);
        return icon;
    }

    private void openBatch(Player player){
        Menu menu=new Menu();
        menu.batchMode=true;
        menu.inventory=Bukkit.createInventory(menu,54,"§8◆ 장비 일괄 정리");
        drawBatch(player,menu);
        player.openInventory(menu.inventory);
    }

    private void drawBatch(Player player,Menu menu){
        var inventory=player.getInventory();
        menu.batch=batchQuote(inventory.getStorageContents(),inventory.getHeldItemSlot(),menu.maxRank);
        var quote=menu.batch;
        Inventory ui=menu.inventory;
        ui.clear();
        ui.setItem(0,button(Material.ARROW,"§e공방으로 돌아가기"));
        ui.setItem(2,button(Material.COMPASS,"§6등급 상한 · "+R[menu.maxRank],"§7좌클릭 · 일반 → 고급 → 희귀"));
        ui.setItem(4,button(Material.BOOK,"§6정리 대상 "+quote.items().size()+"개",
            "§7손에 든 장비 · 착용 장비 · 잠금 제외",
            "§7강화 · 재련 · 세트 · 이름 있는 장비 제외",
            "§7아래 장비 목록을 확인하세요."));
        ui.setItem(6,button(Material.SUNFLOWER,"§6보유 골드 "+gold(player)+" G","§7보유 결정 "+count(player)+"개"));
        int display=9;
        for(ItemStack item:quote.items().values())ui.setItem(display++,item.clone());
        ui.setItem(48,workshopIcon(9120,"§6일괄 판매 · +"+quote.gold()+" G",
            gold(player)>1000000000L-quote.gold()?"§c골드 보유 한도 초과":"§7Shift+좌클릭으로 확정"));
        ui.setItem(50,workshopIcon(9104,"§b일괄 분해 · 결정 +"+quote.shards()+"개","§7Shift+좌클릭으로 확정"));
    }

    private void batchClick(Player player,Menu menu,InventoryClickEvent event,int slot){
        if(slot==0&&event.getClick()==ClickType.LEFT){reopen(player);return;}
        if(slot==2&&event.getClick()==ClickType.LEFT){
            menu.maxRank=(menu.maxRank+1)%3;
            drawBatch(player,menu);
            return;
        }
        if((slot!=48&&slot!=50)||event.getClick()!=ClickType.SHIFT_LEFT)return;
        if(player.getGameMode()!=GameMode.SURVIVAL&&player.getGameMode()!=GameMode.ADVENTURE)return;
        if(!canManageGear(player))return;
        var inventory=player.getInventory();
        var storage=inventory.getStorageContents();
        var current=batchQuote(storage,inventory.getHeldItemSlot(),menu.maxRank);
        if(!current.equals(menu.batch)){
            player.sendMessage("§e가방이 바뀌었습니다. 정리 대상을 다시 확인하세요.");
            drawBatch(player,menu);
            return;
        }
        if(current.items().isEmpty())return;
        boolean salvage=slot==50;
        if(!salvage&&gold(player)>1000000000L-current.gold()){
            player.sendMessage("§c판매하면 골드 보유 한도를 넘습니다.");return;
        }
        var next=batchStorage(storage,current,salvage);
        if(next==null){player.sendMessage("§c결정을 받을 공간이 부족합니다.");return;}
        inventory.setStorageContents(next);
        if(!salvage)awardGold(player,current.gold());
        commitWorkshop(player);
        player.sendMessage("§a장비 "+current.items().size()+"개 "+(salvage?"분해 · 결정 +"+current.shards():"판매 · +"+current.gold()+" G"));
        drawBatch(player,menu);
    }

    private boolean canTransfer(ItemStack item){
        return isGear(item)&&item.getAmount()==1&&!isLocked(item)&&!pending(item)
            &&salePrice(n(item,rarity),n(item,upgrade))>0&&!str(item,slot).isEmpty();
    }

    private boolean transferTarget(ItemStack source,ItemStack target){
        return canTransfer(source)&&n(source,upgrade)>0&&canTransfer(target)&&n(target,upgrade)==0
            &&str(source,slot).equals(str(target,slot))&&str(source,weapon).equals(str(target,weapon));
    }

    private ItemStack setEnhancement(ItemStack item,int level){
        ItemStack copy=item.clone();
        ItemMeta meta=copy.getItemMeta();
        var data=meta.getPersistentDataContainer();
        data.set(upgrade,PersistentDataType.INTEGER,level);
        data.remove(misses);
        copy.setItemMeta(meta);
        refresh(copy);
        return copy;
    }

    private record Transfer(ItemStack source,ItemStack target,int gold,int shards) {}

    private Transfer transfer(ItemStack source,ItemStack target){
        if(!transferTarget(source,target))return null;
        int level=n(source,upgrade);
        return new Transfer(setEnhancement(source,0),setEnhancement(target,level),25*level,level);
    }

    private void openTransfer(Player player){
        Menu menu=new Menu();
        menu.transferMode=true;
        menu.inventory=Bukkit.createInventory(menu,54,"§8◆ 장비 강화 계승");
        menu.quotedSlot=player.getInventory().getHeldItemSlot();
        menu.quotedItem=player.getInventory().getItemInMainHand().clone();
        drawTransfer(player,menu);
        player.openInventory(menu.inventory);
    }

    private void drawTransfer(Player player,Menu menu){
        var inventory=menu.inventory;
        inventory.clear();
        inventory.setItem(0,button(Material.ARROW,"§e공방으로 돌아가기"));
        ItemStack source=menu.quotedItem;
        if(!canTransfer(source)||n(source,upgrade)==0){
            inventory.setItem(4,button(Material.BARRIER,"§c강화된 장비를 손에 들어주세요","§7잠금과 재련 후보도 확인하세요."));
            return;
        }
        inventory.setItem(2,source.clone());
        if(menu.targetSlot<0){
            inventory.setItem(4,button(Material.BOOK,"§6받을 장비 선택",
                "§7같은 부위·직업의 +0 장비를 가방에서 선택","§7계승 후 원본은 +0 · 장비와 재련 옵션 유지"));
            menu.transferItems.clear();
            var contents=player.getInventory().getStorageContents();
            for(int i=0;i<contents.length;i++){
                if(i==menu.quotedSlot||!transferTarget(source,contents[i]))continue;
                menu.transferItems.put(i,contents[i].clone());
                inventory.setItem(9+i,contents[i].clone());
            }
            if(menu.transferItems.isEmpty())inventory.setItem(22,button(Material.BARRIER,"§7계승 가능한 장비가 없습니다."));
            return;
        }

        ItemStack target=menu.transferItems.get(menu.targetSlot);
        Transfer result=transfer(source,target);
        if(result==null)return;
        inventory.setItem(6,target.clone());
        inventory.setItem(20,result.source());
        inventory.setItem(24,result.target());
        inventory.setItem(45,button(Material.ARROW,"§e다른 장비 선택"));
        inventory.setItem(48,button(Material.BOOK,"§6원본 · 계승 후 +0",
            statChange(source,result.source()),"§7원본 장비와 재련 옵션은 보존됩니다."));
        inventory.setItem(50,button(Material.BOOK,"§6대상 · 계승 후 +"+n(result.target(),upgrade),
            statChange(target,result.target()),"§7계승 시 두 장비의 강화 실패 보정 초기화"));
        inventory.setItem(49,workshopIcon(9104,"§6계승 확정 · 성공률 100%",
            "§e"+result.gold()+" G · 결정 "+result.shards()+"개","§7보유 "+gold(player)+" G · 결정 "+count(player)+"개",
            gold(player)<result.gold()||count(player)<result.shards()?"§c재화 부족":"§aShift+좌클릭으로 확정"));
    }

    private String statChange(ItemStack before,ItemStack after){
        var a=itemStats(before);
        var b=itemStats(after);
        return "§7공격 "+a.attack()+" → "+b.attack()+" · 방어 "+a.defense()+" → "+b.defense();
    }

    private void transferClick(Player player,Menu menu,InventoryClickEvent event,int clicked){
        if(clicked==0&&event.getClick()==ClickType.LEFT){reopen(player);return;}
        var inventory=player.getInventory();
        if(menu.quotedItem==null)return;
        if(menu.quotedSlot!=inventory.getHeldItemSlot()||!menu.quotedItem.equals(inventory.getItemInMainHand())){
            player.sendMessage("§c원본 장비가 바뀌었습니다.");
            reopen(player);
            return;
        }
        if(menu.targetSlot<0){
            var quoted=menu.transferItems.get(clicked-9);
            if(quoted==null||event.getClick()!=ClickType.LEFT)return;
            if(quoted.equals(inventory.getItem(clicked-9)))menu.targetSlot=clicked-9;
            drawTransfer(player,menu);
            return;
        }
        if(clicked==45&&event.getClick()==ClickType.LEFT){
            menu.targetSlot=-1;
            drawTransfer(player,menu);
            return;
        }
        if(clicked!=49||event.getClick()!=ClickType.SHIFT_LEFT)return;
        if(player.getGameMode()!=GameMode.SURVIVAL&&player.getGameMode()!=GameMode.ADVENTURE)return;
        if(!canManageGear(player))return;
        var target=inventory.getItem(menu.targetSlot);
        if(!Objects.equals(menu.transferItems.get(menu.targetSlot),target)){
            player.sendMessage("§c받을 장비가 바뀌었습니다. 다시 선택하세요.");
            menu.targetSlot=-1;
            drawTransfer(player,menu);
            return;
        }
        var result=transfer(menu.quotedItem,target);
        if(result==null)return;
        if(gold(player)<result.gold()||count(player)<result.shards()){
            player.sendMessage("§c계승에 필요한 골드 또는 결정이 부족합니다.");
            drawTransfer(player,menu);
            return;
        }
        menu.quotedItem=null;
        gold(player,-result.gold());
        spend(player,result.shards());
        inventory.setItem(menu.quotedSlot,result.source());
        inventory.setItem(menu.targetSlot,result.target());
        commitWorkshop(player);
        player.playSound(player.getLocation(),Sound.BLOCK_ANVIL_USE,.7f,1.35f);
        player.sendMessage("§a강화 계승 완료 §7(-"+result.gold()+" G · 결정 -"+result.shards()+"개)");
        reopen(player);
    }

    private static final class Menu implements InventoryHolder {
        ItemStack[] bagSnapshot;
        boolean transferMode;
        int targetSlot=-1;
        final Map<Integer,ItemStack> transferItems=new LinkedHashMap<>();
        boolean batchMode;
        int maxRank;
        BatchQuote batch;
        boolean reforging;
        boolean socketMode;
        int socketGem;
        Inventory inventory;
        ItemStack quotedItem;
        int quotedSlot;
        public Inventory getInventory(){return inventory;}
    }

    private void openSockets(Player p){
        ItemStack held=p.getInventory().getItemInMainHand();
        if(!canManageGear(p)||!isGear(held)||held.getAmount()!=1){p.sendMessage("§c전투가 끝난 뒤 장비 한 개를 손에 들고 이용하세요.");return;}
        Menu menu=new Menu();menu.socketMode=true;menu.quotedSlot=p.getInventory().getHeldItemSlot();menu.quotedItem=held.clone();
        menu.inventory=Bukkit.createInventory(menu,27,"§8◆ 장비 공방 · 보석 소켓");drawSockets(p,menu);p.openInventory(menu.inventory);
    }
    private void drawSockets(Player p,Menu menu){
        Inventory inv=menu.inventory;ItemStack pane=button(Material.GRAY_STAINED_GLASS_PANE," ");for(int i=0;i<27;i++)inv.setItem(i,pane);
        ItemStack item=menu.quotedItem;int capacity=GearSocket.capacityForRank(n(item,rarity)),installed=socketCount(item);
        ForgeStats before=itemStats(item);inv.setItem(4,item.clone());
        inv.setItem(10,button(Material.REDSTONE,"§c홍염 공격 보석", "§7공격력 +2","§e비용 "+GearSocket.goldCost(1)+" G · 결정 "+GearSocket.SHARDS+"개","§e좌클릭으로 선택"));
        inv.setItem(12,button(Material.EMERALD,"§a비취 방어 보석", "§7방어력 +2","§e비용 "+GearSocket.goldCost(2)+" G · 결정 "+GearSocket.SHARDS+"개","§e좌클릭으로 선택"));
        inv.setItem(14,button(Material.GOLD_INGOT,"§6황금 치명 보석", "§7치명타 +2%","§e비용 "+GearSocket.goldCost(3)+" G · 결정 "+GearSocket.SHARDS+"개","§e좌클릭으로 선택"));
        if(capacity==0){inv.setItem(22,button(Material.BARRIER,"§c이 장비는 소켓을 열 수 없습니다","§7희귀 등급 이상 장비에 소켓이 있습니다."));return;}
        if(installed>=capacity){inv.setItem(22,button(Material.BARRIER,"§c소켓이 모두 사용 중입니다","§7장비에 적용된 보석은 유지됩니다."));return;}
        if(menu.socketGem==0){inv.setItem(22,button(Material.BOOK,"§f장착할 보석을 선택하세요","§7현재 능력치: 공격 +"+before.attack()+" · 방어 +"+before.defense()+" · 치명 "+before.crit()+"%","§7소켓 "+installed+"/"+capacity));return;}
        int cost=GearSocket.goldCost(menu.socketGem);ForgeStats after=socketStats(before,menu.socketGem);
        inv.setItem(22,button(Material.ANVIL,"§e미리보기 · "+gemName(menu.socketGem),
                "§c공격력 "+before.attack()+" → "+after.attack(),"§b방어력 "+before.defense()+" → "+after.defense(),"§6치명타 "+before.crit()+"% → "+after.crit()+"%",
                "§e비용 "+cost+" G · 결정 "+GearSocket.SHARDS+"개","§7보유 "+gold(p)+" G · 결정 "+count(p)+"개",
                "§7가방 공간 사용 없음 · 손에 든 장비에 직접 적용",
                gold(p)<cost||count(p)<GearSocket.SHARDS?"§c재화가 부족합니다":"§aShift+좌클릭으로 확정"));
    }
    private ForgeStats socketStats(ForgeStats before,int gem){return switch(gem){case 1->new ForgeStats(before.attack()+2,before.defense(),before.crit());case 2->new ForgeStats(before.attack(),before.defense()+2,before.crit());case 3->new ForgeStats(before.attack(),before.defense(),before.crit()+2);default->before;};}
    private void socketClick(Player p,Menu menu,InventoryClickEvent event,int clicked){
        if(clicked==10||clicked==12||clicked==14){if(event.getClick()!=ClickType.LEFT)return;menu.socketGem=clicked==10?1:clicked==12?2:3;drawSockets(p,menu);return;}
        if(clicked!=22||event.getClick()!=ClickType.SHIFT_LEFT||menu.socketGem==0)return;
        if(!canManageGear(p)){p.sendMessage("§c장비 변경은 전투 종료 후 가능합니다.");return;}
        ItemStack current=p.getInventory().getItemInMainHand();
        if(menu.quotedSlot!=p.getInventory().getHeldItemSlot()||!menu.quotedItem.equals(current)){
            p.sendMessage("§c장비가 바뀌었습니다. 미리보기를 다시 여세요.");openSockets(p);return;
        }
        if(isLocked(current)||pending(current)){p.sendMessage("§c잠금 또는 재련 대기 장비에는 소켓을 적용할 수 없습니다.");return;}
        int capacity=GearSocket.capacityForRank(n(current,rarity)),installed=socketCount(current);
        if(!new GearSocket(capacity,installed,installed==0?0:validSocketGem(current,0)).canInstall(menu.socketGem)){
            p.sendMessage("§c사용 가능한 소켓이 없습니다.");drawSockets(p,menu);return;
        }
        int cost=GearSocket.goldCost(menu.socketGem);
        if(gold(p)<cost||count(p)<GearSocket.SHARDS){p.sendMessage("§c골드 또는 강화 결정이 부족합니다.");drawSockets(p,menu);return;}
        ItemStack result=current.clone();ItemMeta meta=result.getItemMeta();meta.getPersistentDataContainer().set(socketKey(installed),PersistentDataType.INTEGER,menu.socketGem);result.setItemMeta(meta);refresh(result);
        gold(p,-cost);spend(p,GearSocket.SHARDS);p.getInventory().setItemInMainHand(result);commitWorkshop(p);
        p.playSound(p.getLocation(),Sound.BLOCK_AMETHYST_BLOCK_CHIME,.8f,1.25f);p.sendMessage("§a"+gemName(menu.socketGem)+" 장착 완료 §7(-"+cost+" G · 결정 -"+GearSocket.SHARDS+")");open(p);
    }
    private ItemStack button(Material mat,String title,String... lore){ItemStack i=new ItemStack(mat);ItemMeta m=i.getItemMeta();m.setDisplayName(title);m.setLore(List.of(lore));i.setItemMeta(m);return i;}
    static int salePrice(int rank,int upgrade){
        if(rank<0||rank>5||upgrade<0||upgrade>10)return 0;
        return 10+rank*rank*8+upgrade*(4+rank*2);
    }

    private void sell(Player player,Menu menu,InventoryClickEvent event){
        if(event.getClick()!=ClickType.SHIFT_LEFT)return;
        if(player.getGameMode()!=GameMode.SURVIVAL&&player.getGameMode()!=GameMode.ADVENTURE)return;
        ItemStack item=player.getInventory().getItemInMainHand();
        if(menu.quotedItem==null||!menu.quotedItem.equals(item)||menu.quotedSlot!=player.getInventory().getHeldItemSlot()){
            player.sendMessage("§c판매할 장비가 바뀌었습니다. 공방을 다시 열어주세요.");
            return;
        }
        if(pending(item)){player.sendMessage("§c재련 후보를 먼저 결정하세요.");return;}
        if(isLocked(item)){player.sendMessage("§c잠금 장비는 판매할 수 없습니다.");return;}
        if(hasSockets(item)){player.sendMessage("§c보석이 장착된 장비는 판매할 수 없습니다.");return;}
        int price=salePrice(n(item,rarity),n(item,upgrade));
        if(price<=0||gold(player)>1000000000L-price){
            player.sendMessage("§c판매할 수 없거나 골드 보유 한도에 도달했습니다.");
            return;
        }
        menu.quotedItem=null;
        player.getInventory().setItemInMainHand(null);
        awardGold(player,price);
        commitWorkshop(player);
        player.playSound(player.getLocation(),Sound.ENTITY_EXPERIENCE_ORB_PICKUP,.65f,1.1f);
        player.sendMessage("§a장비 판매 완료 §e+"+price+" G");
        reopen(player);
    }

    private void openWorkshopBag(Player player){
        Menu menu=new Menu();
        menu.inventory=Bukkit.createInventory(menu,54,"§8◆ 공방 · 가방에서 손에 들기");
        var bag=player.getInventory();
        menu.quotedSlot=bag.getHeldItemSlot();
        menu.quotedItem=bag.getItemInMainHand().clone();
        menu.bagSnapshot=new ItemStack[36];
        int found=0;
        for(int i=0;i<36;i++){
            ItemStack item=bag.getItem(i);
            if(!isGear(item)||item.getAmount()!=1)continue;
            menu.bagSnapshot[i]=item.clone();
            ItemStack preview=item.clone();
            ItemMeta meta=preview.getItemMeta();
            List<String> lines=new ArrayList<>();
            lines.add(i==menu.quotedSlot?"§a현재 손에 든 장비":"§e좌클릭 · 손에 든 아이템과 교환");
            lines.add(isLocked(item)?"§a보호 중 · 우클릭으로 잠금 해제":"§e우클릭 · 장비 잠금");
            if(!usable(player,item))lines.add("§c직업 또는 레벨 미충족 · 전투 사용 불가");
            int level=n(item,upgrade);
            if(pending(item))lines.add("§6재련 결과 선택 필요");
            else if(level==10)lines.add("§6최대 강화");
            else if(level>=0&&salePrice(n(item,rarity),level)>0){
                var q=quote(item);
                lines.add("§6+"+(level+1)+" 강화 · "+q.gold()+" G · 결정 "+q.shards()+"개 · "+q.chance()+"%");
            }
            if(meta.hasLore())lines.addAll(meta.getLore());
            meta.setLore(lines);
            preview.setItemMeta(meta);
            menu.inventory.setItem(9+i,preview);
            found++;
        }
        menu.inventory.setItem(4,button(Material.BOOK,"§6가방 장비 "+found+"개",
            "§7선택하면 현재 손의 아이템과 위치만 바뀝니다.",
            "§7우클릭으로 장비 잠금 또는 해제 · 강화 가능",
            found==0?"§e첫 사냥 보상과 모험가 보상함을 확인하세요.":"§7착용 중인 방어구는 먼저 벗어주세요."));
        menu.inventory.setItem(49,button(Material.ARROW,"§e교환 없이 공방으로"));
        player.openInventory(menu.inventory);
    }

    private void selectWorkshopItem(Player player,Menu menu,int index,boolean protect){
        var bag=player.getInventory();
        ItemStack selected=menu.bagSnapshot[index];
        if(selected==null)return;
        if(menu.quotedSlot!=bag.getHeldItemSlot()||!menu.quotedItem.equals(bag.getItemInMainHand())
                ||!selected.equals(bag.getItem(index))||!player.getItemOnCursor().getType().isAir()){
            player.sendMessage("§c가방이나 손이 바뀌었습니다. 다시 선택하세요.");
            openWorkshopBag(player);
            return;
        }
        if(protect){
            toggleLock(player,index);
            openWorkshopBag(player);
            return;
        }
        if(index!=menu.quotedSlot){
            ItemStack previous=bag.getItem(menu.quotedSlot);
            bag.setItem(menu.quotedSlot,bag.getItem(index));
            bag.setItem(index,previous);
            player.saveData();
            player.updateInventory();
        }
        open(player);
    }

    void open(Player p){
        if(!canViewGear(p))return;
        Menu h=new Menu();Inventory inv=Bukkit.createInventory(h,27,"§8◆ JSP 장비 공방");h.inventory=inv;
        ItemStack pane=button(Material.GRAY_STAINED_GLASS_PANE," ");for(int i=0;i<27;i++)inv.setItem(i,pane);
        ItemStack hand=p.getInventory().getItemInMainHand();
        inv.setItem(1,workshopIcon(9104,"§6가방에서 장비 선택","§e좌클릭 · 장비 목록과 강화 비용 확인","§7나침반을 든 채로도 선택 가능"));
        inv.setItem(4,isGear(hand)?hand.clone():button(Material.BARRIER,"§cRPG 장비를 손에 들어주세요"));
        int u=n(hand,upgrade);
        if(isGear(hand)&&hand.getAmount()==1){
            inv.setItem(7,button(isLocked(hand)?Material.TRIPWIRE_HOOK:Material.IRON_NUGGET,
                isLocked(hand)?"§a보호 중 · 좌클릭으로 잠금 해제":"§e좌클릭 · 장비 잠금",
                "§7드롭 · 판매 · 분해 · 재련 방지","§7잠금 상태에서도 강화 가능"));
            h.quotedItem=hand.clone();
            h.quotedSlot=p.getInventory().getHeldItemSlot();
            int price=salePrice(n(hand,rarity),u);
            inv.setItem(15,button(Material.GOLD_NUGGET,"§6장비 판매",
                pending(hand)?"§c재련 결정 대기":isLocked(hand)?"§c잠금 장비":"§7Shift+좌클릭으로 판매",
                "§e받을 골드: "+price+" G"));
        }
        inv.setItem(10,upgradeButton(hand,gold(p),count(p)));
        inv.setItem(12,button(Material.ENCHANTING_TABLE,pending(hand)?"§6재련 결과 확인":"§b선택 재련",
            "§7좌클릭 · 공격 / 방어 / 치명타 선택","§7후보 생성 60 G · 결정 3개","§e기존 옵션 유지 또는 새 옵션 적용"));
        int socketCapacity=GearSocket.capacityForRank(n(hand,rarity));
        inv.setItem(21,button(socketCapacity==0?Material.BARRIER:Material.AMETHYST_SHARD,"§b보석 소켓 · "+socketCount(hand)+"/"+socketCapacity,
            socketCapacity==0?"§7희귀 등급 이상 장비에 소켓이 있습니다.":"§7공격·방어·치명타 보석 선택","§7보석당 결정 2개 · 40~60 G","§e좌클릭 · 능력치 미리보기"));
        inv.setItem(14,button(Material.GRINDSTONE,"§c장비 분해",
            isLocked(hand)?"§c잠금 장비":pending(hand)?"§c재련 결정 대기":"§7Shift+좌클릭 · 장비 소멸",
            h.quotedItem==null?"§7가방에서 장비를 선택하세요":"§d받을 강화 결정 "+(1+n(hand,rarity)+u/2)+"개"));
        inv.setItem(16,button(Material.GOLD_INGOT,"§6보유 재화","§e골드: "+gold(p),"§d강화 결정: "+count(p)));
        inv.setItem(18,button(Material.GOLD_NUGGET,"§9봉인 반지 제작","§7석실 증표 "+trophyCount(p,"crypt")+"/1","§7골드 120 · 강화 결정 6개","§a공격 +4 · 치명타 +9%","§7필요 레벨 5 · Shift+좌클릭으로 제작"));
        inv.setItem(20,button(Material.AMETHYST_SHARD,"§b이끼 목걸이 제작","§7이끼 증표 "+trophyCount(p,"grove")+"/1","§7골드 150 · 강화 결정 8개","§a방어 +5 · 치명타 +5%","§7필요 레벨 5 · Shift+좌클릭으로 제작"));
        inv.setItem(24,button(Material.PHANTOM_MEMBRANE,"§6잿불 망토 제작","§7잿불 증표 "+trophyCount(p,"ember")+"/1","§7골드 180 · 강화 결정 10개","§a공격 +2 · 방어 +4 · 치명타 +4%","§7필요 레벨 5 · Shift+좌클릭으로 제작"));
        inv.setItem(25,workshopIcon(9104,"§6강화 계승","§7손에 든 강화 장비를 같은 부위의 +0 장비로 계승"));
        inv.setItem(23,workshopIcon(9120,"§6장비 일괄 정리","§7가방 속 장비 선별 · 예상 수익 확인"));
        inv.setItem(22,button(Material.BOOK,"§f능력치 확인","§7클릭: 현재 장비 능력치"));
        inv.setItem(26,button(Material.ARROW,"§e뒤로 가기"));
        p.openInventory(inv);
    }
    @EventHandler public void click(InventoryClickEvent e){
        if(!(e.getView().getTopInventory().getHolder() instanceof Menu menu))return;
        e.setCancelled(true);
        if(!(e.getWhoClicked() instanceof Player p)||e.getRawSlot()<0||e.getRawSlot()>=menu.inventory.getSize())return;
        int clicked=e.getRawSlot();
        if(menu.bagSnapshot!=null){
            boolean protect=e.getClick()==ClickType.RIGHT;
            if(clicked==49?e.getClick()!=ClickType.LEFT:
                    (clicked<9||clicked>=45||(!protect&&e.getClick()!=ClickType.LEFT)))return;
            Bukkit.getScheduler().runTask(plugin,()->{
                if(p.getOpenInventory().getTopInventory().getHolder()!=menu)return;
                if(clicked==49){if(canViewGear(p))open(p);}
                else if(canManageGear(p))selectWorkshopItem(p,menu,clicked-9,protect);
            });
            return;
        }
        if(menu.transferMode){transferClick(p,menu,e,clicked);return;}
        if(menu.batchMode){batchClick(p,menu,e,clicked);return;}
        if(menu.socketMode){socketClick(p,menu,e,clicked);return;}
        if((clicked==23||clicked==25)&&!menu.reforging&&e.getClick()==ClickType.LEFT){
            Bukkit.getScheduler().runTask(plugin,()->{
                if(!p.isOnline()||p.getOpenInventory().getTopInventory()!=menu.inventory)return;
                if(!canManageGear(p))return;
                if(clicked==23)openBatch(p);else openTransfer(p);
            });
            return;
        }
        if(menu.reforging){reforgeClick(menu,p,e,clicked);return;}
        if(clicked==7&&e.getClick()==ClickType.LEFT&&menu.quotedItem!=null){
            Bukkit.getScheduler().runTask(plugin,()->{
                if(!canManageGear(p)||p.getOpenInventory().getTopInventory().getHolder()!=menu)return;
                if(menu.quotedItem.equals(p.getInventory().getItemInMainHand())
                        &&menu.quotedSlot==p.getInventory().getHeldItemSlot()
                        &&p.getItemOnCursor().getType().isAir())toggleLock(p,menu.quotedSlot);
                else p.sendMessage("§c손에 든 장비를 다시 확인하세요.");
                open(p);
            });
            return;
        }
        if(clicked==1&&e.getClick()==ClickType.LEFT){
            Bukkit.getScheduler().runTask(plugin,()->{
                if(canViewGear(p)&&p.getOpenInventory().getTopInventory().getHolder()==menu)openWorkshopBag(p);
            });
            return;
        }
        if(clicked==26){Bukkit.getScheduler().runTask(plugin,()->{if(p.isOnline())plugin.visuals().open(p,"main");});return;}if(clicked==22){stats(p);return;}
        if(clicked==15){if(e.getClick()==ClickType.SHIFT_LEFT&&canManageGear(p))sell(p,menu,e);return;}
        if(clicked==18||clicked==20||clicked==24){
            if(e.getClick()!=ClickType.SHIFT_LEFT){p.sendMessage("§eShift+좌클릭으로 제작을 확정하세요.");return;}
            if(p.isDead()||(p.getGameMode()!=GameMode.SURVIVAL&&p.getGameMode()!=GameMode.ADVENTURE)||!canManageGear(p))return;
            String target=clicked==18?"반지":clicked==20?"목걸이":"망토";
            String theme=clicked==18?"crypt":clicked==20?"grove":"ember";
            String title=clicked==18?"봉인 반지":clicked==20?"이끼 목걸이":"잿불 망토";
            long cost=clicked==18?120:clicked==20?150:180;int crystals=clicked==18?6:clicked==20?8:10;
            craftAccessory(p,target,theme,title,cost,crystals);reopen(p);return;
        }
        if(clicked==21&&e.getClick()==ClickType.LEFT){openSockets(p);return;}
        if(clicked!=10&&clicked!=12&&clicked!=14)return;
        // A fight can start after the workshop has opened. Recheck before spending or destroying.
        if(clicked!=12&&!canManageGear(p))return;
        ItemStack item=p.getInventory().getItemInMainHand();if(!isGear(item)){p.sendMessage("§cRPG 장비를 손에 들어주세요.");return;}
        if(menu.quotedItem==null||!menu.quotedItem.equals(item)||menu.quotedSlot!=p.getInventory().getHeldItemSlot()){
            p.sendMessage("§c장비가 바뀌었습니다. 공방에서 다시 확인하세요.");reopen(p);return;
        }
        if(clicked==12){
            if(e.getClick()==ClickType.LEFT||e.getClick()==ClickType.SHIFT_LEFT)showReforge(menu,p,item);
            return;
        }
        if(pending(item)){p.sendMessage("§e먼저 재련 결과를 선택하세요.");return;}
        if(clicked==10&&e.getClick()!=ClickType.LEFT)return;
        if(clicked!=10&&e.getClick()!=ClickType.SHIFT_LEFT){
            p.sendMessage("§eShift+좌클릭으로 확인하세요.");return;
        }
        int u=n(item,upgrade),rank=n(item,rarity);
        if(salePrice(rank,u)==0)return;
        if(clicked!=10&&(isLocked(item)||hasSockets(item))){p.sendMessage(isLocked(item)?"§c잠금 장비는 재련하거나 분해할 수 없습니다.":"§c보석이 장착된 장비는 분해할 수 없습니다.");return;}
        if(clicked==14){
            menu.quotedItem=null;
            p.getInventory().setItemInMainHand(new ItemStack(Material.AIR));give(p,shards(1+rank+u/2));commitWorkshop(p);p.sendMessage("§a장비 분해 완료");reopen(p);return;
        }
        if(clicked==10&&u>=10){p.sendMessage("§c최대 강화입니다.");return;}
        Enhancement q=quote(item);
        int cost=q.gold(), crystals=q.shards();
        if(gold(p)<cost||count(p)<crystals){p.sendMessage("§c재화 부족");reopen(p);return;}
        boolean success=q.succeeds(ThreadLocalRandom.current().nextInt(100));
        ItemStack result=upgradeResult(item,q,success);
        String message=success?"§a강화 성공! +"+(u+1):"§c강화 실패 · 단계 유지 §6다음 성공률 "+quote(result).chance()+"%";
        if(success){
            var before=itemStats(item);
            var after=itemStats(result);
            if(before.attack()!=after.attack())message+=" §c공격력 "+before.attack()+" → "+after.attack();
            if(before.defense()!=after.defense())message+=" §b방어력 "+before.defense()+" → "+after.defense();
        }
        menu.quotedItem=null;
        gold(p,-cost);spend(p,crystals);
        p.getInventory().setItemInMainHand(result);
        commitWorkshop(p);
        p.sendMessage(message+" §7(-"+cost+" G · 결정 -"+crystals+")");
        if(success)p.playSound(p.getLocation(),Sound.BLOCK_ANVIL_USE,.6f,1.4f);
        reopen(p);
    }
    private int trophyCount(Player p,String theme){
        int total=0;
        for(ItemStack item:p.getInventory().getStorageContents())if(theme.equals(str(item,trophy)))total+=item==null?0:item.getAmount();
        return total;
    }
    private boolean consumeTrophy(Player p,String theme){
        for(int i=0;i<36;i++){
            ItemStack item=p.getInventory().getItem(i);
            if(!theme.equals(str(item,trophy)))continue;
            if(item.getAmount()==1)p.getInventory().setItem(i,null);else item.setAmount(item.getAmount()-1);
            return true;
        }
        return false;
    }
    private void craftAccessory(Player p,String target,String theme,String title,long cost,int crystals){
        if(trophyCount(p,theme)<1){p.sendMessage("§c해당 테마 던전 증표가 필요합니다.");return;}
        if(gold(p)<cost||count(p)<crystals){p.sendMessage("§c골드 또는 강화 결정이 부족합니다.");return;}
        // Prepare the item before consuming the materials; overflow uses the shared inbox.
        ItemStack item=craftedAccessory(target,title);
        if(!consumeTrophy(p,theme)){p.sendMessage("§c던전 증표를 확인할 수 없습니다. 다시 시도하세요.");return;}
        gold(p,-cost);spend(p,crystals);
        give(p,item);
        commitWorkshop(p);
        p.playSound(p.getLocation(),Sound.BLOCK_ANVIL_USE,.8f,1.25f);
        p.sendMessage("§a[대장간] §f"+item.getItemMeta().getDisplayName()+"§f 제작 완료");
    }
    ItemStack frontierRelic(String zone){
        String part=RuinGuardians.part(zone);
        String name=RuinGuardians.relic(zone);
        ItemStack item=craftedAccessory(part,name);
        ItemMeta meta=item.getItemMeta();
        var data=meta.getPersistentDataContainer();
        data.set(new NamespacedKey(plugin,"relic_name"),PersistentDataType.STRING,name);
        data.set(rarity,PersistentDataType.INTEGER,3);
        data.set(req,PersistentDataType.INTEGER,plugin.regions().requiredLevel(zone));
        data.set(atk,PersistentDataType.INTEGER,n(item,atk)+2);
        data.set(def,PersistentDataType.INTEGER,n(item,def)+2);
        item.setItemMeta(meta);
        refresh(item);
        return item;
    }
    private ItemStack craftedAccessory(String target,String title){
        Material material=switch(target){case "반지"->Material.GOLD_NUGGET;case "목걸이"->Material.AMETHYST_SHARD;default->Material.PHANTOM_MEMBRANE;};
        ItemStack item=new ItemStack(material);ItemMeta meta=item.getItemMeta();var data=meta.getPersistentDataContainer();
        data.set(rarity,PersistentDataType.INTEGER,2);data.set(upgrade,PersistentDataType.INTEGER,0);
        data.set(req,PersistentDataType.INTEGER,5);data.set(slot,PersistentDataType.STRING,target);
        data.set(setKey,PersistentDataType.STRING,switch(target){case "반지"->"석실 수호";case "목걸이"->"황혼 감시자";default->"봉인 파수";});
        data.set(gearUid,PersistentDataType.STRING,UUID.randomUUID().toString());
        switch(target){
            case "반지"->{data.set(atk,PersistentDataType.INTEGER,4);data.set(def,PersistentDataType.INTEGER,0);data.set(crit,PersistentDataType.INTEGER,9);}
            case "목걸이"->{data.set(atk,PersistentDataType.INTEGER,0);data.set(def,PersistentDataType.INTEGER,5);data.set(crit,PersistentDataType.INTEGER,5);}
            default->{data.set(atk,PersistentDataType.INTEGER,2);data.set(def,PersistentDataType.INTEGER,4);data.set(crit,PersistentDataType.INTEGER,4);}
        }
        meta.setUnbreakable(true);meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
        item.setItemMeta(meta);refresh(item);
        ItemMeta named=item.getItemMeta();named.getPersistentDataContainer().set(k("relic_name"),PersistentDataType.STRING,title);item.setItemMeta(named);refresh(item);
        return item;
    }
    private void reopen(Player p){Bukkit.getScheduler().runTask(plugin,()->{if(p.isOnline()&&p.getOpenInventory().getTopInventory().getHolder() instanceof Menu)open(p);});}
    @EventHandler public void drag(InventoryDragEvent e){if(e.getView().getTopInventory().getHolder() instanceof Menu)e.setCancelled(true);}
}

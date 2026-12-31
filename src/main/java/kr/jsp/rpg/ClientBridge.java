package kr.jsp.rpg;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;

final class ClientBridge implements PluginMessageListener {
    static final String CHANNEL="jsp:rpg_ui";
    private final RpgPlugin plugin;
    private final HuntForge forge=new HuntForge();
    void forget(Player player){forge.forget(player);}
    ClientBridge(RpgPlugin plugin){this.plugin=plugin;}
    void register(){
        plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin,CHANNEL);
        plugin.getServer().getMessenger().registerIncomingPluginChannel(plugin,CHANNEL,this);
    }
    void unregister(){
        plugin.getServer().getMessenger().unregisterIncomingPluginChannel(plugin,CHANNEL,this);
        plugin.getServer().getMessenger().unregisterOutgoingPluginChannel(plugin,CHANNEL);
    }
    @Override public void onPluginMessageReceived(String channel,Player player,byte[] bytes){
        if(!CHANNEL.equals(channel))return;
        String request=UiProtocol.request(bytes);
        if("FOCUS1".equals(request)||"FOCUS0".equals(request)){
            plugin.visuals().focusMode(player,"FOCUS1".equals(request));
        }
        else if(request.startsWith("FORGE1|")||request.startsWith("FORGE2|")||request.startsWith("MAKE1|")){
            String answer;
            if(request.startsWith("MAKE1|"))answer=forge.craft(plugin,player,request.substring(6));
            else{
                try{answer=forge.preview(plugin,player,Integer.parseInt(request.substring(7)),"",request.startsWith("FORGE2|"));}
                catch(NumberFormatException bad){return;}
            }
            if(answer!=null){
                byte[] packet=UiProtocol.frame(answer);
                if(packet!=null)player.sendPluginMessage(plugin,CHANNEL,packet);
            }
        }
        else if("BOOK1".equals(request)){
            byte[] book=UiProtocol.frame(Bestiary.packet(plugin,player));
            if(book!=null)player.sendPluginMessage(plugin,CHANNEL,book);
        }
        else if("SYNC".equals(request))send(player,1);
        else if("SYNC2".equals(request))send(player,2);
        else if("SYNC3".equals(request))send(player,3);
        else if("SYNC4".equals(request))send(player,4);
        else if("SYNC5".equals(request))send(player,5);
        else if("SYNC6".equals(request))send(player,6);
        else if("SYNC7".equals(request))send(player,7);
        else if(request.startsWith("CAST|")){
            if(plugin.castFromClient(player,UiProtocol.skillSlot(request)))sendSkills(player);
        }
        else if("DUNGEON".equals(request))plugin.dungeon().open(player);
        else if(request.startsWith("LOCK|")){
            try{if(plugin.equipment().toggleLock(player,Integer.parseInt(request.substring(5))))send(player,7);}
            catch(NumberFormatException ignored){player.sendMessage("§c잠금 요청을 읽을 수 없습니다.");}
        }
        else if(request.startsWith("EQUIP2|")){
            String[] parts=request.split("\\|",-1);
            if(parts.length!=3)return;
            try{plugin.equipment().equipChecked(player,Integer.parseInt(parts[1]),parts[2]);send(player,7);}
            catch(NumberFormatException ignored){player.sendMessage("§c장비 요청을 읽을 수 없습니다.");}
        }
        else if(request.startsWith("EQUIP|")){
            try{if(plugin.equipment().equipFromInventory(player,Integer.parseInt(request.substring(6))))send(player,7);}
            catch(NumberFormatException ignored){player.sendMessage("§c장비 요청을 읽을 수 없습니다.");}
        }else if(request.startsWith("UNEQUIP|")){
            try{if(plugin.equipment().unequipSlot(player,Integer.parseInt(request.substring(8))))send(player,7);}
            catch(NumberFormatException ignored){player.sendMessage("§c장비 해제 요청을 읽을 수 없습니다.");}
        }else if(request.startsWith("TRAVEL|")){
            plugin.regions().travel(player,request.substring(7));send(player,7);
        }
    }
    private String equipped(org.bukkit.inventory.ItemStack item){
        if(item==null||item.getType().isAir()||!item.hasItemMeta())return "미장착";
        String name=item.getItemMeta().hasDisplayName()?item.getItemMeta().getDisplayName():item.getType().name().replace("_"," ");
        return name.replaceAll("§[0-9a-fk-or]","").replace('|','/');
    }
    private void sendSkills(Player p){
        byte[] packet=UiProtocol.frame(plugin.skillSnapshot(p));
        if(packet!=null)p.sendPluginMessage(plugin,CHANNEL,packet);
    }
    void sendAmmo(Player p){
        byte[] packet=UiProtocol.frame("AMMO|"+plugin.equipment().clientAmmo(p));
        if(packet!=null)p.sendPluginMessage(plugin,CHANNEL,packet);
    }
    void send(Player p){send(p,1);}
    private void send(Player p,int version){
        boolean extended=version>=2;
        double max=plugin.getMaxHealth(p);
        String region=plugin.regions().idAt(p.getLocation());
        int found=plugin.regions().discoveredCount(p);
        String[] tracked=plugin.story().clientTrack(p);
        List<String> fields=new ArrayList<>(List.of(version>=7?"SYNC7":version>=6?"SYNC6":version>=5?"SYNC5":version>=4?"SYNC4":version>=3?"SYNC3":extended?"SYNC2":"SYNC",Integer.toString(plugin.playerLevel(p)),
            Integer.toString((int)Math.ceil(p.getHealth())),Integer.toString((int)Math.ceil(max)),
            Integer.toString(plugin.mana(p)),Integer.toString(plugin.maxMana(p)),
            Integer.toString(plugin.experience(p)%100),plugin.jobLabel(p),
            Long.toString(plugin.equipment().balance(p)),region,Integer.toString(found),equipped(p.getInventory().getItemInMainHand()),
            equipped(p.getInventory().getHelmet()),equipped(p.getInventory().getChestplate()),
            equipped(p.getInventory().getLeggings()),equipped(p.getInventory().getBoots()),tracked[0],tracked[1]));
        if(extended){
            int[] stats=plugin.equipment().clientStats(p);
            for(int value:stats)fields.add(Integer.toString(value));
            fields.add(plugin.primary(p));fields.add(plugin.secondary(p));fields.add(plugin.progression().ultimate(p));
            fields.add(Integer.toString(plugin.progression().points(p)));
            for(int i=0;i<4;i++)fields.add(Integer.toString(plugin.progression().rank(p,i)));
            if(version>=3){
                for(org.bukkit.inventory.ItemStack item:p.getInventory().getStorageContents())fields.add(Base64.getUrlEncoder().withoutPadding().encodeToString(plugin.equipment().clientGearName(item).getBytes(StandardCharsets.UTF_8)));
                String[] ids={"haven","woods","ruins","abyss","frost","dunes","volcano"};
                if(version<6)ids=java.util.Arrays.copyOf(ids,4);
                for(String id:ids)fields.add(plugin.regions().available(p,id)?"1":"0");
                for(String id:ids)fields.add(plugin.regions().clientDiscovered(p,id)?"1":"0");
                for(String id:ids)fields.add(Integer.toString(plugin.regions().requiredLevel(id)));
                fields.add(plugin.regions().travelCooling(p)?"1":"0");
                if(version>=4)for(org.bukkit.inventory.ItemStack item:p.getInventory().getStorageContents())fields.add(version==4?plugin.equipment().clientGearDetail(item,false):plugin.equipment().clientGearDetail(item));
                if(version>=7)for(String accessory:List.of("반지","목걸이","망토"))fields.add(equipped(plugin.equipment().accessoryForClient(p,accessory)));
            }
        }
        String payload=String.join("|",fields);
        byte[] frame=UiProtocol.frame(payload);
        if(frame!=null)p.sendPluginMessage(plugin,CHANNEL,frame);
        sendAmmo(p);
        if(version==7){
            byte[] loadout=UiProtocol.frame(plugin.equipment().loadout(p));
            if(frame!=null&&loadout!=null)p.sendPluginMessage(plugin,CHANNEL,loadout);
            sendSkills(p);
            byte[] contracts=UiProtocol.frame(plugin.regions().contractJournal(p));
            if(contracts!=null)p.sendPluginMessage(plugin,CHANNEL,contracts);
            byte[] lodge=UiProtocol.frame(plugin.regions().lodgePacket(p,region));
            if(lodge!=null)p.sendPluginMessage(plugin,CHANNEL,lodge);
            byte[] nav=UiProtocol.frame(plugin.regions().navigation(p,region));
            if(nav!=null)p.sendPluginMessage(plugin,CHANNEL,nav);
            byte[] trail=UiProtocol.frame(plugin.regions().trailStatus(p));
            if(trail!=null)p.sendPluginMessage(plugin,CHANNEL,trail);
        }
    }
}

package kr.jsp.rpg;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

/** One regional contract per player and per Korean calendar day. Unclaimed rewards stay available. */
final class FrontierContracts {
    private static final ZoneId RESET_ZONE=ZoneId.of("Asia/Seoul");
    private record Contract(String title,int kills,int gold,int xp){}
    private static final Map<String,Contract> CONTRACTS=Map.of(
        "frost",new Contract("눈길 순찰",6,180,70),
        "dunes",new Contract("모래길 확보",8,240,90),
        "volcano",new Contract("검은 연기 경계",10,320,120));

    enum Phase { AVAILABLE, ACTIVE, READY, CLAIMED }

    static int progress(ConfigurationSection config,String key,int required){
        return Math.max(0,Math.min(required,config.getInt(key+".kills")));
    }

    static Phase phase(ConfigurationSection config,String key,long today,int required){
        if(config.getBoolean(key+".active")){
            return progress(config,key,required)>=required?Phase.READY:Phase.ACTIVE;
        }
        return config.getLong(key+".claimedDay",Long.MIN_VALUE)>=today?Phase.CLAIMED:Phase.AVAILABLE;
    }

    private String path(RpgPlugin plugin,Player player,String region){
        return plugin.playerPath(player)+".frontierContracts."+region;
    }

    String journal(RpgPlugin plugin,Player player){
        long today=LocalDate.now(RESET_ZONE).toEpochDay();
        StringBuilder packet=new StringBuilder("CON1");
        var config=plugin.getConfig();
        for(String region:java.util.List.of("frost","dunes","volcano")){
            Contract contract=CONTRACTS.get(region);
            String key=path(plugin,player,region);
            Phase state=phase(config,key,today,contract.kills);
            int done=switch(state){
                case AVAILABLE->0;
                case ACTIVE->progress(config,key,contract.kills);
                case READY,CLAIMED->contract.kills;
            };
            packet.append('|').append(contract.title).append('~').append(state.name()).append('~')
                .append(done).append('~').append(contract.kills).append('~')
                .append(contract.gold).append('~').append(contract.xp);
        }
        return packet.toString();
    }

    void interact(RpgPlugin plugin,Player player,String region){
        Contract contract=CONTRACTS.get(region);
        if(contract==null)return;
        String key=path(plugin,player,region);
        var config=plugin.getConfig();
        long today=LocalDate.now(RESET_ZONE).toEpochDay();
        String title="§6[지역 의뢰] §f"+contract.title;
        switch(phase(config,key,today,contract.kills)){
            case AVAILABLE -> {
                config.set(key+".active",true);
                config.set(key+".kills",0);
                plugin.saveConfig();
                player.sendMessage(title+" §7수락 · 이 권역의 몬스터 "+contract.kills+"마리");
                player.sendMessage("§7보상 §e"+contract.gold+" G §7· 경험치 "+contract.xp+" · 강화 결정 2개");
            }
            case ACTIVE -> player.sendMessage(title+" §7· "+progress(config,key,contract.kills)+" / "+contract.kills);
            case CLAIMED -> player.sendMessage(title+" §7· 오늘 보상을 받았습니다. 한국 시간 자정 이후 다시 수락할 수 있습니다.");
            case READY -> {
                config.set(key+".active",false);
                config.set(key+".kills",0);
                config.set(key+".claimedDay",today);
                plugin.equipment().awardGold(player,contract.gold);
                plugin.awardExperience(player,contract.xp);
                plugin.equipment().awardShards(player,2);
                plugin.saveConfig();
                player.playSound(player.getLocation(),Sound.UI_TOAST_CHALLENGE_COMPLETE,.6f,1.1f);
                player.sendMessage(title+" §a완료 §7· §e+"+contract.gold+" G §7· 강화 결정 2개");
            }
        }
    }

    void kill(RpgPlugin plugin,Player player,String region){
        Contract contract=CONTRACTS.get(region);
        if(contract==null)return;
        var config=plugin.getConfig();
        String key=path(plugin,player,region);
        if(!config.getBoolean(key+".active"))return;
        int kills=Math.max(0,config.getInt(key+".kills"));
        if(kills>=contract.kills)return;
        int progress=kills+1;
        config.set(key+".kills",progress);
        plugin.changed();
        player.sendMessage("§6[지역 의뢰] §f"+contract.title+" §7· "+progress+" / "+contract.kills
                +(progress==contract.kills?" §a거점에서 웅크려 에메랄드 우클릭":""));
    }
}

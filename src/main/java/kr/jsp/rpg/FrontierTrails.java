package kr.jsp.rpg;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.IntBinaryOperator;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import static org.bukkit.Material.*;

/** Additive ruins in the owned frontier. Existing sites are indexed, never rebuilt. */
final class FrontierTrails {
    record Site(String zone,String key,String name,int dx,int dz,int style){}
    record Palette(Material floor,Material pillar,Material edge,Material gem,Material lamp){}
    private static final List<Site> SITES=List.of(
        new Site("frost","moon","월광 회랑",-26,-14,0),
        new Site("frost","spire","빙정 첨탑",29,-13,1),
        new Site("frost","star","별빛 관측소",9,30,2),
        new Site("dunes","sun","태양의 문",-33,-13,0),
        new Site("dunes","sands","황금 방첨탑",24,-34,1),
        new Site("dunes","well","메마른 제단",18,34,2),
        new Site("volcano","ash","재의 관문",-33,-14,0),
        new Site("volcano","forge","용암 용광로",19,-32,1),
        new Site("volcano","ember","잿불 성소",-6,40,2));
    private int restored;
    private final Map<Site,Location> centers=new LinkedHashMap<>();
    private final Map<Block,Material> installed=new HashMap<>();

    private Palette palette(String zone){
        return switch(zone){
            case "frost" -> new Palette(QUARTZ_BRICKS,POLISHED_DIORITE,PACKED_ICE,AMETHYST_BLOCK,SEA_LANTERN);
            case "dunes" -> new Palette(CUT_SANDSTONE,CHISELED_SANDSTONE,RED_SANDSTONE,GOLD_BLOCK,OCHRE_FROGLIGHT);
            default -> new Palette(POLISHED_BLACKSTONE_BRICKS,POLISHED_BASALT,RED_NETHER_BRICKS,CRYING_OBSIDIAN,SHROOMLIGHT);
        };
    }

    private void ring(Map<Block,Material> plan,Block center,int radius,int y,Material material){
        for(int a=-radius;a<=radius;a++)for(int b=-radius;b<=radius;b++)
            if(Math.max(Math.abs(a),Math.abs(b))==radius)plan.put(center.getRelative(a,y,b),material);
    }

    private Map<Block,Material> plan(Block center,Site site){
        Palette m=palette(site.zone);
        Map<Block,Material> blocks=new LinkedHashMap<>();
        for(int r=0;r<=4;r++)ring(blocks,center,r,0,r==4?m.edge:r==2?m.gem:m.floor);
        for(int i=-3;i<=3;i++){
            blocks.put(center.getRelative(i,0,0),m.pillar);
            blocks.put(center.getRelative(0,0,i),m.pillar);
        }
        blocks.put(center,m.lamp);
        for(int x:new int[]{-3,3})for(int z:new int[]{-3,3}){
            int height=site.style==0?6:site.style==1?3:5;
            for(int y=1;y<=height;y++)
                blocks.put(center.getRelative(x,y,z),y==1||y==height?m.edge:y==height-1?m.lamp:m.pillar);
            blocks.put(center.getRelative(x,height+1,z),m.gem);
        }
        switch(site.style){
            case 0 -> {
                for(int z:new int[]{-3,3})for(int x=-3;x<=3;x++){
                    int y=6+(3-Math.abs(x))/2;
                    blocks.put(center.getRelative(x,y,z),m.pillar);
                    blocks.put(center.getRelative(x,y+1,z),m.edge);
                    if(Math.abs(x)==2)blocks.put(center.getRelative(x,5,z),m.gem);
                    if(x==0)blocks.put(center.getRelative(x,y-1,z),m.lamp);
                }
            }
            case 1 -> {
                ring(blocks,center,2,1,m.edge);
                ring(blocks,center,1,1,m.floor);
                for(int y=2;y<=6;y++)ring(blocks,center,1,y,y==5?m.lamp:m.pillar);
                for(int y=1;y<=10;y++)blocks.put(center.getRelative(0,y,0),y==9?m.lamp:y>=7?m.gem:m.edge);
                for(int x:new int[]{-1,1})for(int z:new int[]{-1,1})blocks.put(center.getRelative(x,7,z),m.edge);
            }
            case 2 -> {
                ring(blocks,center,3,5,m.edge);
                ring(blocks,center,2,6,m.pillar);
                ring(blocks,center,1,7,m.gem);
                blocks.put(center.getRelative(0,7,0),m.lamp);
                blocks.put(center.getRelative(0,8,0),m.edge);
                blocks.put(center.getRelative(0,1,0),m.pillar);
                blocks.put(center.getRelative(0,2,0),m.lamp);
            }
        }
        return blocks;
    }

    private boolean natural(String zone,Material type){
        return switch(zone){
            case "frost" -> type==SNOW_BLOCK||type==PACKED_ICE;
            case "dunes" -> type==SAND;
            default -> type==BASALT||type==BLACKSTONE||type==MAGMA_BLOCK;
        };
    }

    void build(RpgPlugin plugin,World world,String zone,int cx,int cz,IntBinaryOperator terrain,Consumer<Block> protect){
        for(Site site:SITES){
            if(!site.zone.equals(zone))continue;
            int x=cx+site.dx,z=cz+site.dz,top=world.getMinHeight();
            for(int i=-4;i<=4;i++)for(int j=-4;j<=4;j++)top=Math.max(top,terrain.applyAsInt(x+i,z+j));
            int y=top+1;
            if(y+11>=world.getMaxHeight())continue;
            Block center=world.getBlockAt(x,y,z);
            String marker="regions.frontier.trails-v1."+site.key;
            Map<Block,Material> blocks=plan(center,site);
            for(int i=-4;i<=4;i++)for(int j=-4;j<=4;j++){
                int floor=terrain.applyAsInt(x+i,z+j);
                for(int h=floor+1;h<y;h++)blocks.put(world.getBlockAt(x+i,h,z+j),palette(zone).pillar);
            }
            if(plugin.getConfig().contains(marker)){
                if(!plugin.getConfig().getBoolean(marker)||!matches(blocks)){
                    plugin.getLogger().warning("Preserving modified trail site: "+site.key);
                    continue;
                }
                restored++;
            }else{
                boolean free=true;
                for(int i=-4;i<=4&&free;i++)for(int j=-4;j<=4&&free;j++){
                    int floor=terrain.applyAsInt(x+i,z+j);
                    if(!natural(zone,world.getBlockAt(x+i,floor,z+j).getType()))free=false;
                    for(int h=floor+1;h<=y+10&&free;h++)
                        if(!world.getBlockAt(x+i,h,z+j).getType().isAir())free=false;
                }
                if(!free){
                    plugin.getLogger().warning("Occupied trail footprint left untouched: "+site.key);
                    continue;
                }
                blocks.forEach((block,type)->block.setType(type,false));
                if(!matches(blocks))throw new IllegalStateException("Trail readback failed: "+site.key);
                plugin.getConfig().set(marker,true);
                plugin.changed();
            }
            blocks.keySet().forEach(protect);
            installed.putAll(blocks);
            centers.put(site,center.getLocation().add(.5,1,.5));
        }
    }

    private boolean matches(Map<Block,Material> blocks){
        return blocks.entrySet().stream().allMatch(e->e.getKey().getType()==e.getValue());
    }
    void verify(RpgPlugin plugin){
        if(!matches(installed))throw new IllegalStateException("Trail verification failed");
        if(centers.size()>restored)plugin.saveConfig();
        if(restored==9)plugin.getLogger().info("Frontier trails reindexed without block writes: 9");
        plugin.getLogger().info("Frontier trail readback: "+centers.size()+" sites, "+installed.size()+" blocks verified.");
        installed.clear();
    }

    private String path(RpgPlugin p,Player player,Site site){
        return p.playerPath(player)+".trails.v1."+site.key;
    }
    Set<Site> sites(){return Collections.unmodifiableSet(centers.keySet());}
    Location center(Site site){return centers.get(site).clone();}
    Site floor(Block block,String zone){
        for(var entry:centers.entrySet()){
            Location c=entry.getValue();
            if(entry.getKey().zone.equals(zone)&&block.getWorld()==c.getWorld()&&block.getY()==c.getBlockY()-1
                    &&Math.abs(block.getX()-c.getBlockX())<=4&&Math.abs(block.getZ()-c.getBlockZ())<=4)return entry.getKey();
        }
        return null;
    }
    boolean found(RpgPlugin p,Player player,Site site){
        return p.getConfig().getBoolean(path(p,player,site));
    }

    static int goldReward(int local,int total){
        return 40+(local==3?120:0)+(total==9?300:0);
    }
    static int xpReward(int local){return 15+(local==3?30:0);}

    void visit(RpgPlugin p,Player player,String zone,boolean entering){
        if(player.isDead()||!(player.getGameMode()==GameMode.SURVIVAL||player.getGameMode()==GameMode.ADVENTURE))return;
        Location here=player.getLocation();
        Site nearest=null;
        double best=Double.MAX_VALUE;
        for(var entry:centers.entrySet()){
            Site site=entry.getKey();
            if(!site.zone.equals(zone)||found(p,player,site))continue;
            double distance=here.distanceSquared(entry.getValue());
            if(distance<best){best=distance;nearest=site;}
        }
        if(nearest==null)return;
        if(best>20.25){
            if(entering)player.sendMessage("§6[탐사] §f"+nearest.name+" §7· "+bearing(here,centers.get(nearest))+" · 가까이 가면 기록됩니다.");
            return;
        }
        p.getConfig().set(path(p,player,nearest),true);
        int total=0,local=0;
        for(Site site:SITES)if(found(p,player,site)){
            total++;
            if(site.zone.equals(zone))local++;
        }
        int gold=goldReward(local,total);
        int xp=xpReward(local);
        p.equipment().awardGold(player,gold);
        p.awardExperience(player,xp);
        p.saveConfig();
        player.sendMessage("§6✦ "+nearest.name+" §f· 탐사 "+local+"/3 · 대륙 "+total+"/9 · §e+"+gold+" G");
        player.sendMessage("§e빈손으로 웅크려 유적 바닥 우클릭 · 수호자 도전 / 웨이스톤 우클릭 · 인장 3개 교환");
        if(local==3)player.sendMessage("§a권역 탐사 완료 · 보너스 120 G / 경험치 30 포함");
        if(total==9)player.sendMessage("§6대륙의 길잡이 · 9곳 완주 보너스 300 G 포함");
        player.playSound(here,Sound.UI_TOAST_CHALLENGE_COMPLETE,.6f,local==3?1.5f:1.1f);
    }

    private String bearing(Location from,Location to){
        double dx=to.getX()-from.getX(),dz=to.getZ()-from.getZ();
        int sector=Math.floorMod((int)Math.round(Math.atan2(dx,-dz)*4/Math.PI),8);
        return new String[]{"북","북동","동","남동","남","남서","서","북서"}[sector]+" "+Math.round(Math.hypot(dx,dz))+"m";
    }
    String navigation(RpgPlugin p,Player player,String zone){
        StringBuilder out=new StringBuilder("NAV1");
        for(Site site:SITES){
            Location dest=centers.get(site);
            out.append('|').append(site.name).append('~');
            if(dest==null){out.append('-');continue;}
            out.append(found(p,player,site)?'1':'0');
            if(zone.equals(site.zone)&&dest.getWorld()==player.getWorld())
                out.append('~').append(dest.getX()).append('~').append(dest.getY()).append('~').append(dest.getZ());
        }
        return out.toString();
    }
    String status(RpgPlugin p,Player player,RuinGuardians guardians){
        StringBuilder out=new StringBuilder("TRAIL1");
        Location here=player.getLocation();
        for(Site site:SITES){
            Location dest=centers.get(site);
            boolean done=found(p,player,site);
            String label=dest==null?"미설치":here.getWorld()==dest.getWorld()?bearing(here,dest):"미발견";
            if(done&&dest!=null)label=guardians.state(p,player,site)+" · "+(here.getWorld()==dest.getWorld()?label+" · ":"")+"완료";
            out.append('|').append(site.name).append(" · ").append(label);
        }
        return out.toString();
    }
}

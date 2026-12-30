package kr.jsp.rpg;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.IntBinaryOperator;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import static org.bukkit.Material.*;

/** Only adds blocks above intact generated terrain in the owned frontier. */
final class FrontierLodges {
    private static final List<String> IDS=List.of("frost","dunes","volcano");
    private static final String[] NAMES={"눈솔 산장","청금석 정원","흑철 보루"};
    private final Map<String,Block> hearts=new HashMap<>();
    private int restored,verified;

    private record Plan(Block origin,Map<Block,Material> blocks){
        void put(int x,int y,int z,Material m){blocks.put(origin.getRelative(x,y,z),m);}
        void rim(int radius,int y,Material m){
            for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++)
                if(Math.max(Math.abs(x),Math.abs(z))==radius)put(x,y,z,m);
        }
        boolean matches(){return blocks.entrySet().stream().allMatch(e->e.getKey().getType()==e.getValue());}
    }
    private void lodge(Plan b){
        for(int z=-5;z<=5;z++)for(int x=-6;x<=6;x++){
            int y=5+(6-Math.abs(x))*2/3;
            b.put(x,y,z,Math.abs(z)==5?DARK_OAK_LOG:SPRUCE_PLANKS);
            b.put(x,y+1,z,SNOW_BLOCK);
            if(Math.abs(z)==4)for(int h=5;h<y;h++)b.put(x,h,z,Math.abs(x)<=1?LIGHT_BLUE_STAINED_GLASS:SPRUCE_PLANKS);
        }
        for(int y=1;y<=10;y++)b.put(-3,y,-2,y==10?POLISHED_ANDESITE:STONE_BRICKS);
        for(int z=-3;z<=3;z++)b.put(0,8,z,DARK_OAK_LOG);
        for(int z:new int[]{-2,2})b.put(0,7,z,SEA_LANTERN);
    }
    private void garden(Plan b){
        b.rim(5,5,CUT_SANDSTONE);
        b.rim(4,5,SMOOTH_SANDSTONE);
        for(int r=3;r>=0;r--){
            int y=9-r;
            b.rim(r,y,r%2==0?CYAN_TERRACOTTA:PRISMARINE_BRICKS);
            b.rim(r,y-1,r==0?SEA_LANTERN:CHISELED_SANDSTONE);
        }
        for(int x:new int[]{-4,4})for(int z:new int[]{-4,4}){
            for(int y=6;y<=8;y++)b.put(x,y,z,y==7?SEA_LANTERN:CUT_SANDSTONE);
            b.put(x,9,z,LAPIS_BLOCK);
        }
        for(int x:new int[]{-3,3})for(int z=-2;z<=2;z++)b.put(x,1,z,z==0?SEA_LANTERN:MOSS_BLOCK);
    }
    private void fort(Plan b){
        for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++){
            b.put(x,5,z,Math.abs(x)==Math.abs(z)?ORANGE_STAINED_GLASS:DEEPSLATE_TILES);
            if(Math.max(Math.abs(x),Math.abs(z))==4&&(x+z)%2==0)b.put(x,6,z,CHISELED_POLISHED_BLACKSTONE);
        }
        for(int x:new int[]{-4,4})for(int z:new int[]{-4,4}){
            for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)for(int y=1;y<=8;y++)
                b.put(x+i,y,z+j,y==7?SHROOMLIGHT:y==8?POLISHED_BLACKSTONE_BRICKS:BASALT);
            b.put(x,9,z,CRYING_OBSIDIAN);
        }
        for(int y=1;y<=4;y++)for(int x:new int[]{-2,2})b.put(x,y,4,y==3?SHROOMLIGHT:RED_NETHER_BRICKS);
    }
    void build(RpgPlugin p,World world,String zone,int x,int cz,IntBinaryOperator terrain,Consumer<Block> protect){
        int z=cz-42,g=IDS.indexOf(zone),top=world.getMinHeight();
        String marker="regions.frontier.lodges-v1."+zone;
        boolean existing=p.getConfig().contains(marker);
        if(existing&&!p.getConfig().getBoolean(marker))return;
        for(int i=-6;i<=6;i++)for(int j=-5;j<=5;j++)top=Math.max(top,terrain.applyAsInt(x+i,z+j));
        int y=top+1;
        if(y+11>=world.getMaxHeight())return;
        Plan b=new Plan(world.getBlockAt(x,y,z),new LinkedHashMap<>());
        Material floor=new Material[]{SPRUCE_PLANKS,SMOOTH_SANDSTONE,POLISHED_BLACKSTONE}[g];
        Material post=new Material[]{DARK_OAK_LOG,CHISELED_SANDSTONE,POLISHED_BASALT}[g];
        Material light=g==2?SHROOMLIGHT:SEA_LANTERN;
        Material wall=new Material[]{STRIPPED_SPRUCE_LOG,CUT_SANDSTONE,DEEPSLATE_BRICKS}[g];
        for(int i=-6;i<=6;i++)for(int j=-5;j<=10;j++){
            if(j>5&&Math.abs(i)>1)continue;
            int base=terrain.applyAsInt(x+i,z+j);
            if(!existing){
                Material surface=world.getBlockAt(x+i,base,z+j).getType();
                boolean natural=switch(g){
                    case 0->surface==SNOW_BLOCK||surface==PACKED_ICE;
                    case 1->surface==SAND;
                    default->surface==BASALT||surface==MAGMA_BLOCK||surface==BLACKSTONE;
                };
                boolean free=natural;
                for(int h=base+1;free&&h<=y+10;h++)free=world.getBlockAt(x+i,h,z+j).getType().isAir();
                if(!free){
                    p.getLogger().warning("Occupied lodge preserved: "+zone+" at "+(x+i)+","+(z+j)+" surface "+surface);
                    return;
                }
            }
            int deck=j<=5?y:Math.max(base+1,y-(j-5));
            for(int h=base+1;h<deck;h++)b.put(i,h-y,j,wall);
            b.put(i,deck-y,j,Math.abs(i)==6||j==-5?post:floor);
        }
        for(int i=-4;i<=4;i++)for(int j=-4;j<=4;j++){
            if(Math.max(Math.abs(i),Math.abs(j))!=4)continue;
            for(int h=1;h<=4;h++){
                if(j==4&&Math.abs(i)<=1&&h<=3)continue;
                int offset=Math.abs(i)==4?j:i;
                boolean beam=Math.abs(offset)==4||h==4||Math.abs(offset)==2;
                b.put(i,h,j,beam?post:h==2||h==3?GLASS:wall);
            }
        }
        if(g==0)lodge(b);else if(g==1)garden(b);else fort(b);
        for(int i:new int[]{-1,1})for(int j=-2;j<=1;j++)b.put(i,0,j,light);
        for(int i:new int[]{-3,3}){
            b.put(i,1,5,post);b.put(i,2,5,light);b.put(i,3,5,wall);
            for(int j=-1;j<=1;j++)b.put(i,1,j,wall);
        }
        b.put(0,1,-2,CHISELED_STONE_BRICKS);
        b.put(0,2,-2,EMERALD_BLOCK);
        if(existing){
            if(!b.matches()){p.getLogger().warning("Modified lodge preserved: "+zone);return;}
            restored++;
        }else{
            b.blocks.forEach((block,m)->block.setType(m,false));
            if(!b.matches())throw new IllegalStateException("Lodge readback "+zone);
            p.getConfig().set(marker,true);
            p.saveConfig();
        }
        b.blocks.keySet().forEach(protect);
        verified+=b.blocks.size();
        hearts.put(zone,b.origin.getRelative(0,2,-2));
        if(Boolean.getBoolean("jsp.rpg.verify-trails")){
            int last=y;
            for(int j=-1;j<=11;j++){
                int floorY=j<=5?y:j==11?terrain.applyAsInt(x,z+j):Math.max(terrain.applyAsInt(x,z+j)+1,y-(j-5));
                if(Math.abs(floorY-last)>1||!world.getBlockAt(x,floorY,z+j).getType().isSolid()
                    ||!world.getBlockAt(x,floorY+1,z+j).isEmpty()||!world.getBlockAt(x,floorY+2,z+j).isEmpty())
                    throw new IllegalStateException("Lodge access "+zone+" "+j);
                last=floorY;
            }
        }
    }
    void report(RpgPlugin p){
        p.getLogger().info("Frontier lodge readback: "+hearts.size()+" lodges, "+restored+" restored, "+verified+" blocks");
    }
    boolean installed(String region){return hearts.containsKey(region);}
    boolean inside(Location l){
        for(Block b:hearts.values())if(b.getWorld()==l.getWorld()&&Math.abs(l.getBlockX()-b.getX())<=6
                &&Math.abs(l.getBlockZ()-b.getZ()-2)<=5)return true;
        return false;
    }
    Block counter(String region){
        Block heart=hearts.get(region);
        return heart==null?null:heart.getRelative(0,-1,0);
    }
    boolean counter(Block block){
        return block.getType()==CHISELED_STONE_BRICKS&&hearts.containsValue(block.getRelative(0,1,0));
    }
    boolean heart(Block block){return block.getType()==EMERALD_BLOCK&&hearts.containsValue(block);}
    String packet(Player player,String zone){
        StringBuilder s=new StringBuilder("INN1");
        for(int i=0;i<3;i++){
            String id=IDS.get(i);
            Block b=hearts.get(id);
            s.append('|').append(NAMES[i]).append('~').append(b==null?"-":"0");
            if(b!=null&&zone.equals(id)&&player.getWorld()==b.getWorld())
                s.append('~').append(b.getX()+.5).append('~').append(b.getY()).append('~').append(b.getZ()+.5);
        }
        return s.toString();
    }
}

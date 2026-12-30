package kr.jsp.rpg.client;

import net.minecraft.client.gui.DrawContext;

final class RpgHud {
    private RpgHud(){}
    static void render(DrawContext c,int width,int height,RpgData d,RpgHudConfig cfg){
        float scale=Math.min(cfg.scale,Math.min(width/340f,height/230f));
        if(scale<=0)return;
        c.getMatrices().push();
        c.getMatrices().scale(scale,scale,1f);
        int W=(int)(width/scale),H=(int)(height/scale);
        var font=net.minecraft.client.MinecraftClient.getInstance().textRenderer;
        if(cfg.showIdentity){
            int panelW=W<460?132:150,y=cfg.statusBottom?H-104:12;
            c.fill(12,y,12+panelW,y+38,0xB516120D);c.fill(12,y,12+panelW,y+1,0xFFE0BD78);
            c.drawTextWithShadow(font,"Lv."+d.level+"  "+d.job,21,y+7,0xFFFFD98D);
            c.drawTextWithShadow(font,String.format("%,d G",d.gold),21,y+22,0xFFE8DFCE);
        }
        if(cfg.showMap){
            int mapW=W<460?128:138,mapX=W-mapW-12,mapY=cfg.mapBottom?H-118:12;
            c.fill(mapX,mapY,mapX+mapW,mapY+54,0xB516120D);c.fill(mapX,mapY,mapX+mapW,mapY+1,0xFFE0BD78);
            drawMiniMap(c,mapX+7,mapY+9);
            c.drawTextWithShadow(font,regionName(d.region),mapX+44,mapY+14,0xFFF4E4C7);
            c.drawTextWithShadow(font,"발견 "+d.discoveries+"/7",mapX+44,mapY+30,0xFFB9C9CE);
        }
        if(cfg.showVitals){
            int barW=Math.min(W<460?260:300,Math.max(120,W-32)),x=(W-barW)/2,y=H-48;
            c.drawTextWithShadow(font,"♥ "+d.hp+" / "+d.maxHp,x,y,0xFFFFF0DF);
            int manaLabelW=font.getWidth("✦ "+d.mana+" / "+d.maxMana);
            c.drawTextWithShadow(font,"✦ "+d.mana+" / "+d.maxMana,x+barW-manaLabelW,y,0xFFB7D8F1);
            bar(c,x,y+13,barW,7,d.hp,Math.max(1,d.maxHp),0xFFE34C43);
            bar(c,x,y+23,barW,4,d.xp,100,0xFFE5BE60);bar(c,x,y+30,barW,5,d.mana,Math.max(1,d.maxMana),0xFF438DC4);
        }
        if(cfg.showQuest&&!d.questTitle.isEmpty()){
            int cardW=Math.min(210,Math.max(148,W-24)),qx=cfg.questLeft?12:W-cardW-12,qy=76;
            c.fill(qx,qy,qx+cardW,qy+47,0xC916120D);c.fill(qx,qy,qx+cardW,qy+1,0xFFE0BD78);
            c.drawTextWithShadow(font,"퀘스트 추적",qx+8,qy+6,0xFFE5C77E);
            c.drawTextWithShadow(font,font.trimToWidth(d.questTitle,cardW-16),qx+8,qy+19,0xFFF3E6D0);
            c.drawTextWithShadow(font,font.trimToWidth(d.questGoal,cardW-16),qx+8,qy+33,0xFFB9C9CE);
        }
        if(!d.connected)c.drawCenteredTextWithShadow(font,"JSP-RPG 서버 데이터 연결 대기",W/2,H-61,0xFFB9B2A7);
        c.getMatrices().pop();
    }
    private static final int MINI_CELLS=17,MINI_SCALE=2;
    private static final int[][] MINI_COLORS=new int[MINI_CELLS][MINI_CELLS];
    private static final int[][] MINI_HEIGHTS=new int[MINI_CELLS][MINI_CELLS];
    private static net.minecraft.client.world.ClientWorld sampledWorld;
    private static int sampleX=Integer.MIN_VALUE,sampleZ=Integer.MIN_VALUE,sampleTick=Integer.MIN_VALUE;

    private static void drawMiniMap(DrawContext c,int x,int y){
        var client=net.minecraft.client.MinecraftClient.getInstance();
        if(client.player==null||client.world==null)return;
        int px=(int)Math.floor(client.player.getX()),pz=(int)Math.floor(client.player.getZ());
        boolean refresh=sampledWorld!=client.world||Math.abs(px-sampleX)>=3||Math.abs(pz-sampleZ)>=3||client.player.age-sampleTick>=10;
        if(refresh){
            sampledWorld=client.world;sampleX=px;sampleZ=pz;sampleTick=client.player.age;
            for(int row=0;row<MINI_CELLS;row++)for(int col=0;col<MINI_CELLS;col++){
                int wx=px+(col-MINI_CELLS/2)*2,wz=pz+(row-MINI_CELLS/2)*2;
                int top=client.world.getTopY(net.minecraft.world.Heightmap.Type.WORLD_SURFACE,wx,wz)-1;
                var state=client.world.getBlockState(new net.minecraft.util.math.BlockPos(wx,top,wz));
                MINI_HEIGHTS[row][col]=top;
                MINI_COLORS[row][col]=terrainColor(state);
            }
        }
        for(int row=0;row<MINI_CELLS;row++)for(int col=0;col<MINI_CELLS;col++){
            int color=MINI_COLORS[row][col];
            int shade=0;
            if(col>0)shade=Integer.compare(MINI_HEIGHTS[row][col],MINI_HEIGHTS[row][col-1])*7;
            if(row>0)shade+=Integer.compare(MINI_HEIGHTS[row][col],MINI_HEIGHTS[row-1][col])*5;
            c.fill(x+col*MINI_SCALE,y+row*MINI_SCALE,x+(col+1)*MINI_SCALE,y+(row+1)*MINI_SCALE,shade(color,shade));
        }
        int cx=x+MINI_CELLS,cy=y+MINI_CELLS;
        double yaw=Math.toRadians(client.player.getYaw());
        int dx=(int)Math.round(-Math.sin(yaw)*4),dy=(int)Math.round(Math.cos(yaw)*4);
        c.fill(cx-3,cy-3,cx+4,cy+4,0xFF25180E);
        c.fill(cx-2,cy-2,cx+3,cy+3,0xFFF1D47B);
        for(int step=1;step<=3;step++){
            int ax=cx+(dx*step)/3,ay=cy+(dy*step)/3;
            c.fill(ax,ay,ax+1,ay+1,0xFFFFFFFF);
        }
        c.fill(x-1,y-1,x+MINI_CELLS*MINI_SCALE+1,y,0xFF9A7A4B);
        c.fill(x-1,y+MINI_CELLS*MINI_SCALE,x+MINI_CELLS*MINI_SCALE+1,y+MINI_CELLS*MINI_SCALE+1,0xFF9A7A4B);
    }
    private static int terrainColor(net.minecraft.block.BlockState state){
        String id=net.minecraft.registry.Registries.BLOCK.getId(state.getBlock()).getPath();
        if(state.isAir())return 0xFF111820;
        if(id.contains("water")||id.contains("ice"))return id.contains("ice")?0xFFB9D8E8:0xFF2D5F89;
        if(id.contains("lava")||id.contains("magma"))return 0xFFB64C28;
        if(state.isIn(net.minecraft.registry.tag.BlockTags.LEAVES)||id.contains("moss")||id.contains("azalea"))return 0xFF326244;
        if(id.contains("grass")||id.contains("fern")||id.contains("flower")||id.contains("vine"))return 0xFF557C45;
        if(id.contains("sand")||id.contains("sandstone"))return 0xFFC9AD70;
        if(id.contains("snow")||id.contains("powder"))return 0xFFD6E1E2;
        if(id.contains("deepslate")||id.contains("blackstone"))return 0xFF45464B;
        if(id.contains("stone")||id.contains("andesite")||id.contains("tuff")||id.contains("gravel"))return 0xFF777873;
        if(id.contains("log")||id.contains("wood")||id.contains("planks"))return 0xFF765637;
        if(id.contains("dirt")||id.contains("podzol")||id.contains("mycelium"))return 0xFF765B3D;
        return 0xFF57634B;
    }
    private static int shade(int color,int delta){
        int a=(color>>>24)&255,r=(color>>>16)&255,g=(color>>>8)&255,b=color&255;
        r=Math.max(0,Math.min(255,r+delta));g=Math.max(0,Math.min(255,g+delta));b=Math.max(0,Math.min(255,b+delta));
        return (a<<24)|(r<<16)|(g<<8)|b;
    }
    private static String regionName(String id){return switch(id){case "haven"->"은빛 쉼터";case "woods"->"안개 숲";case "ruins"->"황혼 폐허";case "abyss"->"잿빛 전장";case "frost"->"서리 봉우리";case "dunes"->"붉은 모래바다";case "volcano"->"화염 분화구";default->"미탐험 지역";};}
    private static void bar(DrawContext c,int x,int y,int w,int h,int value,int max,int color){
        c.fill(x,y,x+w,y+h,0xCC17120E);
        int fill=(int)(w*Math.max(0,Math.min(1,value/(double)Math.max(1,max))));
        if(fill>0)c.fill(x,y,x+fill,y+h,color);c.fill(x,y,x+w,y+1,0x66FFFFFF);
    }
}

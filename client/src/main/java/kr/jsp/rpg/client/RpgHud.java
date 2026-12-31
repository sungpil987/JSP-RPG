package kr.jsp.rpg.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.util.Identifier;
import java.util.ArrayList;
import java.util.Comparator;

final class RpgHud {
    private RpgHud(){}
    private static Identifier art(String key){return new Identifier("jsp_rpg","textures/skills/hud_"+key+".png");}
    private static final Identifier HEART=art("heart"),MANA=art("mana"),DEALT=art("dealt"),TAKEN=art("taken");
    static void render(DrawContext c,int width,int height,RpgData d,RpgHudConfig cfg){
        float scale=Math.min(cfg.scale,Math.min(width/340f,(height-66)/232f));
        if(scale<=0)return;
        c.getMatrices().push();
        c.getMatrices().scale(scale,scale,1f);
        int W=(int)(width/scale),H=(int)(height/scale);
        var font=net.minecraft.client.MinecraftClient.getInstance().textRenderer;
        // Vanilla hotbar, armor, hearts and action bar use unscaled GUI coordinates.
        int bottom=H-(int)Math.ceil(66/scale);
        boolean skills=cfg.showSkills&&JspClient.bar!=null&&JspClient.bar.fresh(JspClient.now());
        int stripTop=bottom-(cfg.showVitals?40:0)-(skills?36:0);
        var player=MinecraftClient.getInstance().player;
        boolean effects=cfg.showEffects&&player!=null&&!player.getStatusEffects().isEmpty();
        int panelFloor=stripTop-(effects?27:0);
        boolean canLower=panelFloor>=190;
        if(cfg.showIdentity){
            int panelW=W<460?132:150,identityH=53+(d.ammo>=0?15:0);
            int y=cfg.statusBottom&&canLower?panelFloor-(identityH+8):12;
            c.fill(12,y,12+panelW,y+identityH,0xB516120D);c.fill(12,y,12+panelW,y+1,0xFFE0BD78);
            c.drawTextWithShadow(font,font.trimToWidth("Lv."+d.level+"  "+d.job,panelW-18),21,y+7,0xFFFFD98D);
            c.drawTextWithShadow(font,font.trimToWidth(String.format("%,d G",d.gold),panelW-18),21,y+22,0xFFE8DFCE);
            c.drawTextWithShadow(font,font.trimToWidth("강화 결정 "+d.shards+"개",panelW-18),21,y+37,0xFFD7A8E8);
            if(d.ammo>=0)c.drawTextWithShadow(font,font.trimToWidth("화살 "+d.ammo+"개",panelW-18),21,y+52,0xFFFFC45E);
        }
        if(cfg.showMap){
            int mapW=W<460?128:138,mapX=W-mapW-12,mapY=cfg.mapBottom&&canLower?panelFloor-62:12;
            c.fill(mapX,mapY,mapX+mapW,mapY+54,0xB516120D);c.fill(mapX,mapY,mapX+mapW,mapY+1,0xFFE0BD78);
            drawMiniMap(c,mapX+7,mapY+9);
            var guide=JspClient.guide;
            var site=guide.target();
            if(guide.group()>=0&&player!=null){
                String name=site==null?"자동 탐사":site.name();
                String line=new String[]{"서리 봉우리","붉은 모래","화염 분화구"}[guide.group()]+" 이동";
                if(site!=null&&site.local()){
                    double px=player.getX(),py=player.getY(),pz=player.getZ();
                    line=site.direction(px,py,pz,player.getYaw())+" "+Math.round(site.distance(px,py,pz))+"m";
                    double dx=site.x()-px,dz=site.z()-pz;
                    double factor=Math.max(1,Math.max(Math.abs(dx),Math.abs(dz))/14);
                    int mx=mapX+7+MINI_CELLS+(int)Math.round(dx/factor);
                    int my=mapY+9+MINI_CELLS+(int)Math.round(dz/factor);
                    c.fill(mx-2,my-2,mx+3,my+3,0xFF291C0D);
                    c.fill(mx-1,my-1,mx+2,my+2,0xFFFFD264);
                }
                c.drawTextWithShadow(font,font.trimToWidth(name,mapW-48),mapX+44,mapY+7,0xFFFFD987);
                c.drawTextWithShadow(font,font.trimToWidth(line,mapW-48),mapX+44,mapY+22,0xFFFFF0D5);
                c.drawTextWithShadow(font,guide.pin()>=9?"에메랄드 우클릭":(guide.automatic()?"자동":"지정")+"  "+guide.count(guide.group(),true)+"/"+guide.count(guide.group(),false),mapX+44,mapY+37,0xFFA4D5B4);
            }else{
                c.drawTextWithShadow(font,font.trimToWidth(regionName(d.region),mapW-48),mapX+44,mapY+14,0xFFF4E4C7);
                c.drawTextWithShadow(font,"발견 "+d.discoveries+"/7",mapX+44,mapY+30,0xFFB9C9CE);
            }
        }
        if(cfg.showVitals){
            int barW=Math.min(W<460?260:300,Math.max(120,W-32)),x=(W-barW)/2,y=bottom-36;
            boolean low=CombatPanel.danger(d.hp,d.maxHp);
            int accent=low?0xFFFF7964:0xFFD9B879;
            c.fill(x-4,y-3,x+barW+4,y+36,0xCE120E0B);
            c.fill(x-4,y-3,x+barW+4,y-2,accent);
            c.drawTexture(HEART,x,y-1,0,0,13,13,13,13);
            c.drawTexture(MANA,x+barW-13,y-1,0,0,13,13,13,13);
            String hp=d.hp+" / "+d.maxHp,mp=d.mana+" / "+d.maxMana;
            c.drawTextWithShadow(font,hp,x+16,y+1,low?accent:0xFFFFF0DF);
            c.drawTextWithShadow(font,mp,x+barW-16-font.getWidth(mp),y+1,0xFFB7D8F1);
            String center=low?"체력 위험":"EXP "+d.xp+"%";
            if(Math.max(font.getWidth(hp),font.getWidth(mp))+21+font.getWidth(center)/2<barW/2)
                c.drawCenteredTextWithShadow(font,center,x+barW/2,y+1,accent);
            bar(c,x,y+13,barW,7,d.hp,Math.max(1,d.maxHp),low?0xFFFF6349:0xFFC53840);
            c.fill(x+barW/4,y+13,x+barW/4+1,y+20,0xBFFFF0CA);
            bar(c,x,y+23,barW,4,d.xp,100,0xFFE5BE60);bar(c,x,y+30,barW,5,d.mana,Math.max(1,d.maxMana),0xFF438DC4);
        }
        if(effects)drawEffects(c,W,panelFloor);
        if(skills)drawSkills(c,W,stripTop,d,JspClient.bar);
        boolean fighting=cfg.showCombat&&drawCombat(c,W,cfg.questLeft,JspClient.combat,JspClient.now());
        if(cfg.showQuest&&!d.questTitle.isEmpty()&&(!fighting||W>=480)){
            int cardW=Math.min(210,Math.max(148,W-24)),qx=cfg.questLeft?12:W-cardW-12,qy=76;
            c.fill(qx,qy,qx+cardW,qy+47,0xC916120D);c.fill(qx,qy,qx+cardW,qy+1,0xFFE0BD78);
            c.drawTextWithShadow(font,"퀘스트 추적",qx+8,qy+6,0xFFE5C77E);
            c.drawTextWithShadow(font,font.trimToWidth(d.questTitle,cardW-16),qx+8,qy+19,0xFFF3E6D0);
            c.drawTextWithShadow(font,font.trimToWidth(d.questGoal,cardW-16),qx+8,qy+33,0xFFB9C9CE);
        }
        if(!d.connected)c.drawCenteredTextWithShadow(font,"JSP-RPG 서버 데이터 연결 대기",W/2,H-61,0xFFB9B2A7);
        c.getMatrices().pop();
    }
    private static boolean drawCombat(DrawContext c,int width,boolean questLeft,CombatPanel panel,long now){
        var target=panel.target(now);
        var dealt=panel.summary(true,now);
        var taken=panel.summary(false,now);
        if(target==null&&dealt==null&&taken==null)return false;
        var font=net.minecraft.client.MinecraftClient.getInstance().textRenderer;
        int w=240,x=(width-w)/2,y=72;
        if(width>=480){
            x=questLeft?Math.max(228,x):Math.min(x,width-228-w);
        }
        if(target!=null){
            int gold=target.boss()?0xFFFFB956:0xFFE1C490;
            c.fill(x,y,x+w,y+28,0xE6131011);
            c.fill(x,y,x+w,y+1,gold);
            String title=(target.boss()?"◆ ":"")+target.name()+" · "+target.distance()+"m";
            String life=(int)Math.ceil(target.hp())+" / "+(int)Math.ceil(target.max());
            int right=x+w-7-font.getWidth(life);
            c.drawTextWithShadow(font,font.trimToWidth(title,Math.max(0,right-x-13)),x+6,y+5,gold);
            c.drawTextWithShadow(font,life,right,y+5,0xFFFFEDE0);
            int fill=(int)Math.ceil((w-12)*target.hp()/target.max());
            int trail=(int)Math.ceil((w-12)*panel.trail(now)/target.max());
            c.fill(x+6,y+17,x+w-6,y+23,0xFF41262C);
            c.fill(x+6,y+17,x+6+trail,y+23,0xFFFFCC83);
            c.fill(x+6,y+17,x+6+fill,y+23,target.boss()?0xFFAE4D9B:0xFFC64245);
            c.fill(x+6,y+17,x+6+fill,y+18,0xFFFA9490);
            y+=30;
        }
        if(dealt!=null)hitCard(c,x,y,dealt,panel.hit(true,now),true);
        if(taken!=null)hitCard(c,x+122,y,taken,panel.hit(false,now),false);
        return true;
    }

    private static void hitCard(DrawContext c,int x,int y,CombatPanel.Summary sum,CombatPanel.Hit last,boolean outgoing){
        var font=MinecraftClient.getInstance().textRenderer;
        int color=hitColor(outgoing,sum.crits());
        String total=(outgoing?"준 ":"받은 ")+sum.amount()+" · 3초";
        String detail=sum.hits()+"회"+(sum.crits()>0?"  ✦ 치명 "+sum.crits():"");
        if(last!=null)detail+="  최근 "+last.amount();
        c.fill(x,y,x+118,y+26,0xE6131011);
        c.fill(x,y,x+2,y+26,color);
        c.drawTexture(outgoing?DEALT:TAKEN,x+5,y+4,0,0,17,17,17,17);
        c.drawTextWithShadow(font,font.trimToWidth(total,91),x+24,y+3,color);
        c.drawTextWithShadow(font,font.trimToWidth(detail,91),x+24,y+15,0xFFE7DCCE);
    }

    static int hitColor(boolean outgoing,long criticals){\n        return criticals>0?0xFFFFCE61:(outgoing?0xFFA3E2D0:0xFFFF8A86);\n    }\n\n    private static boolean harmful(StatusEffectInstance effect){
        return effect.getEffectType().getCategory()==StatusEffectCategory.HARMFUL;
    }

    private static final Comparator<StatusEffectInstance> EFFECT_ORDER=Comparator
        .comparingInt((StatusEffectInstance e)->EffectTiming.priority(harmful(e),e.getDuration()))
        .thenComparingInt(e->e.getDuration()<0?Integer.MAX_VALUE:e.getDuration())
        .thenComparing(e->e.getEffectType().getTranslationKey());

    private static void drawEffects(DrawContext c,int width,int y){
        var client=MinecraftClient.getInstance();
        var font=client.textRenderer;
        var effects=new ArrayList<>(client.player.getStatusEffects());
        effects.removeIf(e->!e.shouldShowIcon()||e.getDuration()==0);
        effects.sort(EFFECT_ORDER);
        int side=Math.min(3,Math.max(1,(width-56)/204));
        int step=Math.min(116,(width-56)/(2*side));
        int capacity=side*2;
        for(int i=0;i<Math.min(capacity,effects.size());i++){
            int x=i%2==0?width/2-18-(i/2+1)*step:width/2+18+(i/2)*step;
            int end=x+step-4;
            c.fill(x,y,end,y+23,0xED17130F);
            if(i==capacity-1&&effects.size()>capacity){
                c.drawCenteredTextWithShadow(font,"+"+(effects.size()-i)+" 효과",(x+end)/2,y+8,0xFFECD2A3);
                break;
            }
            var effect=effects.get(i);
            int ticks=effect.getDuration();
            int color=harmful(effect)?0xFFFF8F89:effect.getEffectType().isBeneficial()?0xFF87DAB3:0xFFB6C9E8;
            c.fill(x,y,x+2,y+23,color);
            var sprite=client.getStatusEffectSpriteManager().getSprite(effect.getEffectType());
            c.drawSprite(x+4,y+3,0,16,16,sprite);
            String name=effect.getEffectType().getName().getString();
            String rank=effect.getAmplifier()>0?" "+(effect.getAmplifier()+1):"";
            c.drawTextWithShadow(font,font.trimToWidth(name,step-30-font.getWidth(rank))+rank,x+23,y+2,color);
            c.drawTextWithShadow(font,EffectTiming.label(ticks),x+23,y+13,EffectTiming.urgent(ticks)?0xFFFFBF55:0xFFEADCCC);
        }
    }

    private static final java.util.Map<String,Identifier[]> ICONS=java.util.Map.of(
        "회전 검기",icons("warrior"),
        "화염탄",icons("mage"),
        "관통 사격",icons("archer"),
        "그림자 베기",icons("assassin"),
        "신성 참격",icons("paladin"),
        "영혼 수확",icons("necromancer"),
        "나선 찌르기",icons("lancer"),
        "연환권",icons("monk")
    );
    private static Identifier[] icons(String job){
        Identifier[] icons=new Identifier[4];
        for(int i=0;i<4;i++){
            String name=i==2?"dodge":job+"_"+i;
            icons[i]=new Identifier("jsp_rpg","textures/skills/"+name+".png");
        }
        return icons;
    }

    private static void drawSkills(DrawContext c,int width,int y,RpgData d,SkillBar bar){
        var font=net.minecraft.client.MinecraftClient.getInstance().textRenderer;
        long now=JspClient.now();
        int step=Math.min(116,(width-16)/4);
        Identifier[] textures=ICONS.get(d.primary);
        int start=(width-4*step)/2;
        for(int i=0;i<4;i++){
            int x=start+i*step,w=step-3;
            SkillBar.Slot slot=bar.slot(i);
            int left=bar.left(i,now);
            String reason=bar.restriction(i);
            boolean ready=left==0&&reason.isEmpty();
            int accent=ready?(i==3?0xFFFFCF68:0xFF8BD8BE):left>0?0xFF93ABCD:0xFFDB907E;
            String title=switch(i){case 0->d.primary;case 1->d.secondary;case 2->"회피";default->d.ultimate;};
            c.fill(x,y,x+w,y+32,0xEA17130F);
            c.fill(x,y,x+w,y+1,accent);
            int labelX=x+4;
            if(textures!=null&&MinecraftClient.getInstance().getResourceManager().getResource(textures[i]).isPresent()){
                c.fill(x+3,y+3,x+19,y+17,0xFF31261D);
                c.drawTexture(textures[i],x+4,y+3,0,0,14,14,14,14);
                if(!ready)c.fill(x+4,y+3,x+18,y+17,0x77000000);
                labelX=x+21;
            }
            String key=font.trimToWidth(JspClient.keyName(i),16);
            c.drawTextWithShadow(font,key,labelX,y+6,0xFFFFE2AA);
            labelX+=font.getWidth(key)+4;
            c.drawTextWithShadow(font,font.trimToWidth(title,x+w-labelX-2),labelX,y+6,0xFFF3E7D3);
            int tenths=(int)((left+99L)/100);
            String status=left>0?(tenths/10)+"."+(tenths%10)+"s":ready?"준비":reason;
            String cost=slot.cost()+" MP";
            int costWidth=font.getWidth(cost);
            c.drawTextWithShadow(font,font.trimToWidth(status,w-costWidth-11),x+4,y+19,accent);
            c.drawTextWithShadow(font,cost,x+w-costWidth-4,y+19,0xFF95C7F5);
            int filled=(int)((w-2)*(1.0-left/(double)slot.duration()));
            c.fill(x+1,y+30,x+1+filled,y+32,accent);
        }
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

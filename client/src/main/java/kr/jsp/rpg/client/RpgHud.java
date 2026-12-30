package kr.jsp.rpg.client;

import net.minecraft.client.gui.DrawContext;

final class RpgHud {
    private RpgHud(){}
    static void render(DrawContext c,int width,int height,RpgData d,RpgHudConfig cfg){
        float scale=cfg.scale;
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
            int mapW=W<460?104:114,mapX=W-mapW-12,mapY=cfg.mapBottom?H-118:12;
            c.fill(mapX,mapY,mapX+mapW,mapY+54,0xB516120D);c.fill(mapX,mapY,mapX+mapW,mapY+1,0xFFE0BD78);
            c.fill(mapX+7,mapY+8,mapX+39,mapY+40,0xFF225B91);c.fill(mapX+12,mapY+13,mapX+34,mapY+35,0xFF356D40);
            c.fill(mapX+18,mapY+18,mapX+26,mapY+26,0xFFF1D47B);
            c.drawTextWithShadow(font,regionName(d.region),mapX+44,mapY+14,0xFFF4E4C7);
            c.drawTextWithShadow(font,"발견 "+d.discoveries+"/4",mapX+44,mapY+30,0xFFB9C9CE);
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
    private static String regionName(String id){return switch(id){case "haven"->"은빛 쉼터";case "woods"->"안개 숲";case "ruins"->"황혼 폐허";case "abyss"->"잿빛 전장";default->"미탐험 지역";};}
    private static void bar(DrawContext c,int x,int y,int w,int h,int value,int max,int color){
        c.fill(x,y,x+w,y+h,0xCC17120E);
        int fill=(int)(w*Math.max(0,Math.min(1,value/(double)Math.max(1,max))));
        if(fill>0)c.fill(x,y,x+fill,y+h,color);c.fill(x,y,x+w,y+1,0x66FFFFFF);
    }
}

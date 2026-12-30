package kr.jsp.rpg.client;

import net.minecraft.client.gui.DrawContext;

final class RpgHud {
    private RpgHud(){}
    static void render(DrawContext c,int width,int height,RpgData d){
        var font=net.minecraft.client.MinecraftClient.getInstance().textRenderer;
        int compact=width<460?1:0;
        int panelW=compact==1?132:150;
        c.fill(12,12,12+panelW,50,0xB516120D);
        c.fill(12,12,12+panelW,13,0xFFE0BD78);
        c.drawTextWithShadow(font,"Lv."+d.level+"  "+d.job,21,19,0xFFFFD98D);
        c.drawTextWithShadow(font,String.format("%,d G",d.gold),21,34,0xFFE8DFCE);

        int mapW=compact==1?104:114,mapX=width-mapW-12,mapY=12;
        c.fill(mapX,mapY,mapX+mapW,mapY+54,0xB516120D);
        c.fill(mapX,mapY,mapX+mapW,mapY+1,0xFFE0BD78);
        c.fill(mapX+7,mapY+8,mapX+39,mapY+40,0xFF225B91);
        c.fill(mapX+12,mapY+13,mapX+34,mapY+35,0xFF356D40);
        c.fill(mapX+18,mapY+18,mapX+26,mapY+26,0xFFF1D47B);
        c.drawTextWithShadow(font,d.region,mapX+44,mapY+14,0xFFF4E4C7);
        c.drawTextWithShadow(font,"발견 "+d.discoveries+"/4",mapX+44,mapY+30,0xFFB9C9CE);

        int barW=Math.min(300,Math.max(150,width-32));
        int x=(width-barW)/2,y=height-48;
        c.drawTextWithShadow(font,"♥ "+d.hp+" / "+d.maxHp,x,y,0xFFFFF0DF);
        int manaLabelW=font.getWidth("✦ "+d.mana+" / "+d.maxMana);
        c.drawTextWithShadow(font,"✦ "+d.mana+" / "+d.maxMana,x+barW-manaLabelW,y,0xFFB7D8F1);
        bar(c,x,y+13,barW,7,d.hp,Math.max(1,d.maxHp),0xFFE34C43);
        bar(c,x,y+23,barW,4,d.xp,100,0xFFE5BE60);
        bar(c,x,y+30,barW,5,d.mana,Math.max(1,d.maxMana),0xFF438DC4);
        if(!d.questTitle.isEmpty()){
            int cardW=Math.min(210,Math.max(148,width-24)),qx=width-cardW-12,qy=76;
            c.fill(qx,qy,qx+cardW,qy+47,0xC916120D);
            c.fill(qx,qy,qx+cardW,qy+1,0xFFE0BD78);
            c.drawTextWithShadow(font,"퀘스트 추적",qx+8,qy+6,0xFFE5C77E);
            c.drawTextWithShadow(font,font.trimToWidth(d.questTitle,cardW-16),qx+8,qy+19,0xFFF3E6D0);
            c.drawTextWithShadow(font,font.trimToWidth(d.questGoal,cardW-16),qx+8,qy+33,0xFFB9C9CE);
        }
        if(!d.connected)c.drawCenteredTextWithShadow(font,"JSP-RPG 서버 데이터 연결 대기",width/2,y-13,0xFFB9B2A7);
    }
    private static void bar(DrawContext c,int x,int y,int w,int h,int value,int max,int color){
        c.fill(x,y,x+w,y+h,0xCC17120E);
        int fill=(int)(w*Math.max(0,Math.min(1,value/(double)Math.max(1,max))));
        if(fill>0)c.fill(x,y,x+fill,y+h,color);
        c.fill(x,y,x+w,y+1,0x66FFFFFF);
    }
}

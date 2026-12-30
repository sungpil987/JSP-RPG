package kr.jsp.rpg.client;

import net.minecraft.client.gui.DrawContext;

final class RpgHud {
    private RpgHud(){}
    static void render(DrawContext c,int width,int height,RpgData d){
        int goldX=12,goldY=12;
        c.fill(goldX,goldY,goldX+150,goldY+38,0xB516120D);
        c.fill(goldX,goldY,goldX+150,goldY+1,0xFFE0BD78);
        c.drawTextWithShadow(net.minecraft.client.MinecraftClient.getInstance().textRenderer,"Lv."+d.level+"  "+d.job,goldX+9,goldY+7,0xFFFFD98D);
        c.drawTextWithShadow(net.minecraft.client.MinecraftClient.getInstance().textRenderer,String.format("%,d G",d.gold),goldX+9,goldY+21,0xFFE8DFCE);
        int mapX=width-126,mapY=12;
        c.fill(mapX,mapY,mapX+114,mapY+54,0xB516120D);c.fill(mapX,mapY,mapX+114,mapY+1,0xFFE0BD78);
        c.fill(mapX+8,mapY+8,mapX+42,mapY+42,0xFF225B91);
        c.fill(mapX+13,mapY+13,mapX+34,mapY+34,0xFF356D40);
        c.fill(mapX+19,mapY+18,mapX+27,mapY+25,0xFFF1D47B);
        c.drawTextWithShadow(net.minecraft.client.MinecraftClient.getInstance().textRenderer,d.region,mapX+48,mapY+15,0xFFF4E4C7);
        c.drawTextWithShadow(net.minecraft.client.MinecraftClient.getInstance().textRenderer,"발견 "+d.discoveries+"/4",mapX+48,mapY+30,0xFFB9C9CE);
        int x=(width-260)/2,y=height-34;
        bar(c,x,y,260,8,d.hp,Math.max(1,d.maxHp),0xFFE34C43);
        c.drawTextWithShadow(net.minecraft.client.MinecraftClient.getInstance().textRenderer,"♥ "+d.hp+" / "+d.maxHp,x,y-12,0xFFFFF0DF);
        bar(c,x,y+17,260,5,d.xp,100,0xFFE5BE60);
        if(!d.connected)c.drawTextWithShadow(net.minecraft.client.MinecraftClient.getInstance().textRenderer,"JSP-RPG 서버 데이터 연결 대기",x+72,y+27,0xFFB9B2A7);
    }
    private static void bar(DrawContext c,int x,int y,int w,int h,int value,int max,int color){
        c.fill(x,y,x+w,y+h,0xCC17120E);int fill=(int)(w*Math.max(0,Math.min(1,value/(double)Math.max(1,max))));
        c.fill(x,y,x+fill,y+h,color);c.fill(x,y,x+w,y+1,0x66FFFFFF);
    }
}

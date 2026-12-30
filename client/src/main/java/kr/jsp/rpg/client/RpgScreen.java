package kr.jsp.rpg.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

final class RpgScreen extends Screen {
    private int page=0;
    private static final String[] TABS={"캐릭터","월드맵"};
    RpgScreen(){super(Text.literal("JSP-RPG"));}

    @Override public boolean shouldPause(){return false;}

    @Override public void render(DrawContext c,int mouseX,int mouseY,float delta){
        renderBackground(c);
        int w=Math.min(760,width-28),h=Math.min(470,height-28),x=(width-w)/2,y=(height-h)/2;
        c.fill(x,y,x+w,y+h,0xF018120F);
        c.fill(x,y,x+w,y+2,0xFFE3C27B);c.fill(x,y+h-2,x+w,y+h,0xFF8D7043);
        c.fill(x,y,x+2,y+h,0xFF8D7043);c.fill(x+w-2,y,x+w,y+h,0xFF8D7043);
        c.drawTextWithShadow(textRenderer,"JSP  /  RPG",x+22,y+17,0xFFE8CE98);
        c.drawTextWithShadow(textRenderer,"모험가 기록",x+22,y+32,0xFFB9AA91);
        c.drawTextWithShadow(textRenderer,"ESC  닫기",x+w-68,y+21,0xFFB9AA91);
        int tabX=x+22,tabY=y+54;
        for(int i=0;i<TABS.length;i++){
            int left=tabX+i*118;
            c.fill(left,tabY,left+108,tabY+29,page==i?0xFF59442B:0xFF292019);
            c.fill(left,tabY+27,left+108,tabY+29,page==i?0xFFE5C274:0xFF5C4935);
            c.drawCenteredTextWithShadow(textRenderer,TABS[i],left+54,tabY+10,page==i?0xFFFFE7B3:0xFFBDB3A0);
        }
        c.fill(x+22,y+94,x+w-22,y+h-24,0xA80C0A08);
        if(page==0)character(c,x+38,y+112,w-76,h-148);
        else world(c,x+38,y+108,w-76,h-140);
        super.render(c,mouseX,mouseY,delta);
    }

    private void character(DrawContext c,int x,int y,int w,int h){
        RpgData d=JspClient.DATA;
        int cardW=Math.min(250,w/2);
        c.fill(x,y,x+cardW,y+h,0xFF211A15);
        c.fill(x+14,y+14,x+cardW-14,y+Math.min(230,h-14),0xFF36302A);
        c.drawCenteredTextWithShadow(textRenderer,"✦",x+cardW/2,y+47,0xFFE7C97F);
        c.drawCenteredTextWithShadow(textRenderer,d.job,x+cardW/2,y+109,0xFFF5E7CB);
        c.drawCenteredTextWithShadow(textRenderer,"Lv. "+d.level,x+cardW/2,y+132,0xFFE2C17E);
        c.drawCenteredTextWithShadow(textRenderer,d.connected?"서버 연결됨":"서버 데이터 연결 대기",x+cardW/2,y+158,d.connected?0xFF9ECBA3:0xFFD4A178);
        int sx=x+cardW+28,sy=y+10;
        c.drawTextWithShadow(textRenderer,"전투 능력",sx,sy,0xFFE9D29A);
        line(c,sx,sy+18,w-cardW-30);
        row(c,sx,sy+34,"체력",d.hp+" / "+d.maxHp);
        row(c,sx,sy+57,"마나",d.mana+" / "+d.maxMana);
        row(c,sx,sy+80,"경험치",d.xp+"%");
        row(c,sx,sy+103,"골드",String.format("%,d",d.gold));
        row(c,sx,sy+126,"탐험",d.discoveries+" / 4 지역");
        c.drawTextWithShadow(textRenderer,"장비와 인벤토리 연결을 준비 중입니다.",sx,sy+170,0xFFB8AA96);
    }

    private void world(DrawContext c,int x,int y,int w,int h){
        RpgData d=JspClient.DATA;
        int mapW=Math.min(390,w-220),mapH=Math.min(260,h-24);
        c.fill(x,y,x+mapW,y+mapH,0xFF20588E);
        // Original compact continent illustration, with recognizable biome regions.
        blob(c,x+mapW/2,y+mapH/2,mapW*.42,mapH*.42,0xFF587A48);
        blob(c,x+mapW*.30,y+mapH*.27,mapW*.18,mapH*.18,0xFFD8E2DF);
        blob(c,x+mapW*.28,y+mapH*.76,mapW*.20,mapH*.15,0xFFD0B66E);
        blob(c,x+mapW*.75,y+mapH*.34,mapW*.13,mapH*.20,0xFF775144);
        blob(c,x+mapW*.48,y+mapH*.43,mapW*.27,mapH*.25,0xFF2F653E);
        path(c,x+mapW*.30,y+mapH*.30,x+mapW*.48,y+mapH*.48,0xFF70A5B9);
        path(c,x+mapW*.48,y+mapH*.48,x+mapW*.68,y+mapH*.42,0xFFE0C372);
        path(c,x+mapW*.48,y+mapH*.48,x+mapW*.51,y+mapH*.68,0xFFE0C372);
        dot(c,x+mapW*.51,y+mapH*.68,0xFFFFFFFF);dot(c,x+mapW*.48,y+mapH*.48,0xFFECDA91);
        dot(c,x+mapW*.68,y+mapH*.42,0xFFECDA91);dot(c,x+mapW*.79,y+mapH*.62,0xFFECDA91);
        int sx=x+mapW+18,sy=y+9;
        c.drawTextWithShadow(textRenderer,"탐험 기록",sx,sy,0xFFE9D29A);line(c,sx,sy+18,w-mapW-18);
        row(c,sx,sy+32,"현재 지역",regionName(d.region));
        row(c,sx,sy+55,"발견 지역",d.discoveries+" / 4");
        row(c,sx,sy+78,"설원","준비 중");
        row(c,sx,sy+101,"사막","준비 중");
        row(c,sx,sy+124,"화산","준비 중");
        c.drawTextWithShadow(textRenderer,"이동은 서버 월드맵 메뉴에서 실행",sx,sy+164,0xFFB8AA96);
    }

    private String regionName(String id){return switch(id){case "haven"->"은빛 쉼터";case "woods"->"안개 숲";case "ruins"->"황혼 폐허";case "abyss"->"잿빛 전장";default->"미탐험 지역";};}
    private void row(DrawContext c,int x,int y,String label,String value){c.drawTextWithShadow(textRenderer,label,x,y,0xFFB8AA96);c.drawTextWithShadow(textRenderer,value,x+96,y,0xFFF2E8D7);}
    private void line(DrawContext c,int x,int y,int w){c.fill(x,y,x+Math.max(1,w),y+1,0xFF6E5837);}
    private void blob(DrawContext c,double cx,double cy,double rx,double ry,int color){
        for(int yy=(int)(cy-ry);yy<=(int)(cy+ry);yy+=4)for(int xx=(int)(cx-rx);xx<=(int)(cx+rx);xx+=4){
            double dx=(xx-cx)/rx,dy=(yy-cy)/ry;if(dx*dx+dy*dy<=1)c.fill(xx,yy,xx+4,yy+4,color);
        }
    }
    private void path(DrawContext c,double x0,double y0,double x1,double y1,int color){
        int steps=(int)Math.max(Math.abs(x1-x0),Math.abs(y1-y0));for(int i=0;i<=steps;i++){int x=(int)(x0+(x1-x0)*i/Math.max(1,steps)),y=(int)(y0+(y1-y0)*i/Math.max(1,steps));c.fill(x,y,x+2,y+2,color);}
    }
    private void dot(DrawContext c,double x,double y,int color){c.fill((int)x-3,(int)y-3,(int)x+4,(int)y+4,color);}

    @Override public boolean mouseClicked(double mouseX,double mouseY,int button){
        int w=Math.min(760,width-28),h=Math.min(470,height-28),x=(width-w)/2,y=(height-h)/2;
        int tabX=x+22,tabY=y+54;
        if(mouseY>=tabY&&mouseY<=tabY+30&&mouseX>=tabX&&mouseX<tabX+216){page=(int)((mouseX-tabX)/118);return true;}
        return super.mouseClicked(mouseX,mouseY,button);
    }
}

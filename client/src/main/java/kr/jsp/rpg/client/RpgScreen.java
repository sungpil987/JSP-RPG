package kr.jsp.rpg.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

final class RpgScreen extends Screen {
    private int page=0;
    private boolean inventoryMode=false;
    private boolean raritySort=false;
    private int selectedInventorySlot=-1,partFilter=-1;
    private String selectedName="";
    private RpgData.GearInfo selectedInfo;
    private void selectInventory(RpgData d,int slot){selectedInventorySlot=slot;selectedName=d.inventoryGear[slot];selectedInfo=d.inventoryInfo[slot];}
    private boolean selectionCurrent(RpgData d){return selectedInventorySlot>=0&&selectedInventorySlot<36&&selectedInfo!=null&&d.selectionMatches(selectedInventorySlot,selectedName,selectedInfo);}
    private boolean canEquipSelection(RpgData d){return selectionCurrent(d)&&d.connected&&d.canEquip(selectedInfo);}
    private void browsePart(int part){
        page=1;inventoryMode=true;partFilter=part;selectedInventorySlot=-1;
        inventoryFilter=0;inventorySearch="";searchFocused=false;
    }
    private static final net.minecraft.util.Identifier[] GEAR_ART=java.util.Arrays.stream(
        new String[]{"sword","shield","target","jewel","crest","helm"})
        .map(key->new net.minecraft.util.Identifier("jsp_rpg","textures/skills/gear_"+key+".png"))
        .toArray(net.minecraft.util.Identifier[]::new);
    private void gearIcon(DrawContext c,int index,int x,int y,int size){
        c.drawTexture(GEAR_ART[index],x,y,0,0,size,size,size,size);
    }
    private int inventoryFilter=0;
    private String inventorySearch="";
    private boolean searchFocused=false;
    private String selectedRegion="";
    private static final String[] TABS={"캐릭터","장비","월드맵","퀘스트","설정","도감","제작"};
    private int recipe,forgeTicks;
    private String confirmToken="";
    private static final String[] SETS={"석실 수호","황혼 감시자","봉인 파수"};
    private static final String[] PARTS={"투구","갑옷","각반","장화","전용 무기"};
    private static final String[] MATS={"수액 결정","폐허 파편","잿빛 강철","빙정석","태양 사금","용암핵"};
    private static final String[] AREAS={"woods","ruins","abyss","frost","dunes","volcano"};
    private static final String[] BONUSES={"2부위 공격 +3%  ·  4부위 받는 피해 −8%","2부위 치명타 +5%  ·  4부위 공격 +5%","2부위 방어 +4  ·  4부위 받는 피해 −6%"};
    private void selectRecipe(int id){
        recipe=id;forgeTicks=0;confirmToken="";
        JspClient.forge("FORGE2|"+id);
    }
    private int bookGroup,bookIndex,bookTicks;
    @Override public void tick(){
        super.tick();
        if(page==6&&++forgeTicks>=100&&confirmToken.isEmpty())selectRecipe(recipe);
        if(page==5&&++bookTicks>=40){bookTicks=0;JspClient.requestBook();}
    }
    private static final int GOLD=0xFFE1C17A,PALE=0xFFF0E4CE,MUTED=0xFFB5A58D,INK=0xFF120E0B;
    RpgScreen(){super(Text.literal("JSP-RPG"));}
    @Override public boolean shouldPause(){return false;}

    private float menuScale(){
        return Math.min(1f,Math.min(Math.max(1,width)/848f,Math.max(1,height)/528f));
    }

    @Override public void render(DrawContext c,int mouseX,int mouseY,float delta){
        renderBackground(c);
        float scale=menuScale();
        int w=820,h=500,x=(Math.round(width/scale)-w)/2,y=(Math.round(height/scale)-h)/2;
        c.getMatrices().push();
        c.getMatrices().scale(scale,scale,1f);
        panel(c,x,y,w,h);
        c.drawTextWithShadow(textRenderer,"JSP  /  RPG",x+24,y+17,GOLD);
        c.drawTextWithShadow(textRenderer,page==0?"모험가 기록":page==1?"장비와 능력치":page==2?"대륙 탐험도":page==3?"퀘스트 일지":page==5?"몬스터 도감":page==6?"사냥 재료 공방":"HUD 설정",x+24,y+34,PALE);
        c.drawTextWithShadow(textRenderer,JspClient.DATA.connected?"●  서버 연결됨":"○  서버 데이터 대기",x+w-148,y+24,JspClient.DATA.connected?0xFF9FCB9B:0xFFD49C76);
        int tabX=x+24,tabY=y+59,tabW=Math.min(112,(w-96)/TABS.length),tabStep=tabW+12;
        for(int i=0;i<TABS.length;i++)tab(c,tabX+i*tabStep,tabY,TABS[i],page==i,tabW);
        c.fill(x+22,y+97,x+w-22,y+h-23,0xC90B0907);
        c.fill(x+23,y+98,x+w-23,y+99,0xFF5C492F);
        if(page==0)character(c,x+40,y+113,w-80,h-150);
        else if(page==1)equipment(c,x+40,y+108,w-80,h-140);
        else if(page==2)world(c,x+40,y+108,w-80,h-140);
        else if(page==3)quest(c,x+40,y+108,w-80,h-140);
        else if(page==6)forgePanel(c,x+40,y+108,w-80,h-140);
        else if(page==5)journal(c,x+40,y+108,w-80,h-140);
        else hudSettings(c,x+40,y+108,w-80,h-140);
        c.drawTextWithShadow(textRenderer,"J  화면 전환   ·   ESC  닫기",x+24,y+h-17,0xFF897A65);
        c.getMatrices().pop();
        super.render(c,mouseX,mouseY,delta);
    }

    private void panel(DrawContext c,int x,int y,int w,int h){
        c.fill(x,y,x+w,y+h,0xF014100C);
        c.fill(x+5,y+5,x+w-5,y+h-5,0xF01A140F);
        c.fill(x,y,x+w,y+2,0xFFE7CA88);c.fill(x,y+h-2,x+w,y+h,0xFF87663B);
        c.fill(x,y,x+2,y+h,0xFF87663B);c.fill(x+w-2,y,x+w,y+h,0xFF87663B);
        c.fill(x+7,y+7,x+w-7,y+8,0xFF483721);c.fill(x+7,y+h-8,x+w-7,y+h-7,0xFF483721);
        c.fill(x+7,y+7,x+8,y+h-7,0xFF483721);c.fill(x+w-8,y+7,x+w-7,y+h-7,0xFF483721);
        for(int[] p:new int[][]{{x+10,y+10},{x+w-11,y+10},{x+10,y+h-11},{x+w-11,y+h-11}}){
            c.fill(p[0]-2,p[1]-2,p[0]+3,p[1]+3,0xFFB2945E);
            c.fill(p[0]-1,p[1]-1,p[0]+2,p[1]+2,0xFF21180F);
        }
    }
    private void tab(DrawContext c,int x,int y,String label,boolean active,int tabW){
        int bg=active?0xFF493923:0xFF211A14;
        c.fill(x,y,x+tabW,y+28,bg);
        c.fill(x,y,x+tabW,y+1,active?0xFFC6A567:0xFF59452E);
        c.fill(x,y+27,x+tabW,y+29,active?GOLD:0xFF4E3C28);
        c.fill(x,y+1,x+1,y+27,0xFF79603B);c.fill(x+tabW-1,y+1,x+tabW,y+27,0xFF79603B);
        c.drawCenteredTextWithShadow(textRenderer,label,x+tabW/2,y+9,active?PALE:MUTED);
    }
    private void character(DrawContext c,int x,int y,int w,int h){
        RpgData d=JspClient.DATA;
        int cardW=Math.min(270,w/2);
        panel(c,x,y,cardW,h);
        c.drawTextWithShadow(textRenderer,"모험가",x+16,y+14,GOLD);
        int px=x+16,py=y+38,pw=cardW-32,ph=Math.min(194,h-110);
        c.fill(px,py,px+pw,py+ph,0xFF28221B);
        c.fill(px+1,py+1,px+pw-1,py+ph-1,0xFF34302A);
        c.fill(px+8,py+8,px+pw-8,py+9,0xFF65543A);
        int mid=px+pw/2;
        c.fill(mid-48,py+147,mid+48,py+151,0xFF715431);
        c.fill(mid-34,py+146,mid+34,py+148,0xFFE8C37C);
        gearIcon(c,4,px+10,py+15,28);
        var player=net.minecraft.client.MinecraftClient.getInstance().player;
        if(player!=null){
            net.minecraft.client.gui.screen.ingame.InventoryScreen.drawEntity(c,mid,py+146,62,12f,-5f,player);
            c.drawCenteredTextWithShadow(textRenderer,player.getGameProfile().getName(),mid,py+16,GOLD);
        }
        c.drawCenteredTextWithShadow(textRenderer,"Lv."+d.level+"   ·   "+d.job,mid,py+ph-24,PALE);
        c.drawTextWithShadow(textRenderer,"현재 지역   "+regionName(d.region),x+16,y+249,PALE);
        c.drawTextWithShadow(textRenderer,"스킬 포인트   "+d.skillPoints+"     강화 결정   "+d.shards,x+16,y+270,GOLD);
        mapButton(c,x+16,y+302,cardW-32,"장비 가방 열기",true);

        int sx=x+cardW+26,sw=w-cardW-26,sy=y+5;
        c.drawTextWithShadow(textRenderer,"전투 능력",sx,sy,GOLD);
        c.drawTextWithShadow(textRenderer,"CHARACTER STATUS",sx+72,sy,0xFF88775A);
        rule(c,sx,sy+18,sw);
        stat(c,sx,sy+31,sw,"생명력",d.hp,d.maxHp,""+d.hp+" / "+d.maxHp,0xFFA83F36);
        stat(c,sx,sy+76,sw,"마나",d.mana,d.maxMana,""+d.mana+" / "+d.maxMana,0xFF3975A0);
        stat(c,sx,sy+121,sw,"성장 경험치",d.xp,100,d.xp+"%",0xFFB58A3D);
        rule(c,sx,sy+166,sw);
        row(c,sx,sy+181,"보유 골드",String.format("%,d",d.gold));
        c.drawTextWithShadow(textRenderer,"공격 +"+d.attack+"   방어 +"+d.defense+"   치명타 "+d.critical+"%",sx+195,sy+181,PALE);
        row(c,sx,sy+205,"발견한 지역",d.discoveries+" / 7");
        c.fill(sx,sy+238,sx+sw,sy+239,0xFF4B3B28);
        c.drawTextWithShadow(textRenderer,"장착 장비   ·   부위를 선택하면 가방에서 비교합니다",sx,sy+230,GOLD);
        String[] slots={"주무기","투구","갑옷","각반","장화","반지","목걸이","망토"};
        for(int i=0;i<slots.length;i++){
            int col=i%4,row=i/4,cx=sx+col*(sw/4+2),cy=sy+260+row*44,cw=Math.max(48,sw/4-6);
            c.fill(cx,cy,cx+cw,cy+38,0xFF211A14);c.fill(cx,cy,cx+cw,cy+1,0xFF6C5533);
            c.drawTextWithShadow(textRenderer,slots[i],cx+5,cy+4,0xFFC6A567);
            String item=equippedName(d,i);int maxWidth=cw-10;
            while(textRenderer.getWidth(item)>maxWidth&&item.length()>4)item=item.substring(0,item.length()-2)+"…";
            c.drawTextWithShadow(textRenderer,item,cx+5,cy+19,item.equals("미장착")?MUTED:rarityColor(item));
        }
    }
    private void stat(DrawContext c,int x,int y,int w,String name,int value,int max,String text,int color){
        c.drawTextWithShadow(textRenderer,name,x,y,PALE);
        int tw=textRenderer.getWidth(text);c.drawTextWithShadow(textRenderer,text,x+w-tw,y,GOLD);
        int bx=x,by=y+16,bw=Math.max(20,w),bh=8;
        c.fill(bx,by,bx+bw,by+bh,0xFF0B0907);c.fill(bx+1,by+1,bx+bw-1,by+bh-1,0xFF342B20);
        double ratio=max<=0?0:Math.max(0,Math.min(1,(double)value/max));
        c.fill(bx+1,by+1,bx+1+(int)((bw-2)*ratio),by+bh-1,color);
        c.fill(bx+1,by+1,bx+1+(int)((bw-2)*ratio),by+2,0x66FFFFFF);
    }
    private void quest(DrawContext c,int x,int y,int w,int h){
        RpgData d=JspClient.DATA;
        panel(c,x,y,w,h);
        c.drawTextWithShadow(textRenderer,"스토리 추적",x+18,y+16,GOLD);
        rule(c,x+18,y+35,w-36);
        c.drawTextWithShadow(textRenderer,d.questTitle.isEmpty()?"추적 중인 스토리 없음":d.questTitle,x+18,y+48,PALE);
        c.drawTextWithShadow(textRenderer,textRenderer.trimToWidth(d.questGoal,w-36),x+18,y+66,MUTED);
        c.drawTextWithShadow(textRenderer,"개척지 사냥 의뢰",x+18,y+96,GOLD);
        var contracts=JspClient.contracts;
        if(!d.connected||contracts==null)return;
        for(int n=0;n<3;n++){
            var contract=contracts[n];
            int left=x+18,top=y+118+n*73,width=w-36;
            int color=contract.state().equals("READY")?0xFFA7D6A2:GOLD;
            c.fill(left,top,left+width,top+66,0xFF262017);
            c.fill(left,top,left+width,top+1,color);
            c.drawTexture(CONTRACT_ART,left+10,top+13,0,0,32,32,32,32);
            c.drawTextWithShadow(textRenderer,contract.title()+"  ·  "+regionLabel(AREAS[n+3]),left+54,top+10,PALE);
            String state=switch(contract.state()){
                case "READY"->"거점에서 보상 받기";
                case "CLAIMED"->"오늘 보상 수령 완료";
                case "ACTIVE"->"사냥 중";
                default->!d.regionAvailable[n+4]?"지역 잠김":JspClient.guide.site(n+9)==null?"거점 없음":"거점에서 수락";
            };
            c.drawTextWithShadow(textRenderer,state+"  ·  "+contract.done()+"/"+contract.goal(),left+54,top+26,color);
            c.drawTextWithShadow(textRenderer,contract.gold()+" G  ·  경험치 "+contract.xp()+"  ·  강화 결정 2개",left+54,top+41,MUTED);
            c.fill(left+54,top+55,left+454,top+59,0xFF14100C);
            c.fill(left+54,top+55,left+54+(int)(400L*contract.done()/contract.goal()),top+59,color);
            mapButton(c,left+width-152,top+19,138,"거점 안내",d.regionAvailable[n+4]&&JspClient.guide.site(n+9)!=null);
        }
    }

    private static final net.minecraft.util.Identifier CONTRACT_ART=
        new net.minecraft.util.Identifier("jsp_rpg","textures/skills/contract_scroll.png");

    private String equippedName(RpgData d,int slot){return slot<5?d.gear[slot]:d.accessories[slot-5];}
    private void equipment(DrawContext c,int x,int y,int w,int h){
        panel(c,x,y,w,h);
        if(inventoryMode)inventoryGrid(c,x,y,w,h);
        else equippedPanel(c,x,y,w,h);
        tab(c,x+w-176,y+4,"장착",!inventoryMode,72);
        tab(c,x+w-96,y+4,"가방",inventoryMode,80);
    }
    private void equippedPanel(DrawContext c,int x,int y,int w,int h){
        RpgData d=JspClient.DATA;
        int left=Math.min(300,(w-18)*2/5),rightX=x+left+18,rightW=w-left-18;
        panel(c,x,y,left,h);
        c.drawTextWithShadow(textRenderer,"현재 장착",x+16,y+14,GOLD);
        c.drawTextWithShadow(textRenderer,"부위 선택 → 같은 부위 장비 비교",x+16,y+31,MUTED);
        String[] slots={"주무기","투구","갑옷","각반","장화","반지","목걸이","망토"};
        for(int i=0;i<slots.length;i++){
            int ry=y+51+i*37;String itemName=equippedName(d,i);
            c.fill(x+12,ry,x+left-12,ry+33,0xFF211A14);c.fill(x+12,ry,x+left-12,ry+1,i<5?0xFF6C5533:0xFF8B6C9A);
            gearIcon(c,i==0?0:i==1?5:i<5?4:3,x+17,ry+5,22);
            c.drawTextWithShadow(textRenderer,slots[i],x+45,ry+4,i<5?0xFFC6A567:0xFFD0A8DA);
            c.drawTextWithShadow(textRenderer,textRenderer.trimToWidth(itemName,Math.max(44,left-115)),x+45,ry+18,itemName.equals("미장착")?MUTED:PALE);
            if(d.connected&&!itemName.equals("미장착")){
                c.fill(x+left-64,ry+7,x+left-14,ry+27,0xFF493923);c.fill(x+left-64,ry+7,x+left-14,ry+8,GOLD);
                c.drawCenteredTextWithShadow(textRenderer,"해제",x+left-39,ry+14,PALE);
            }
        }
        panel(c,rightX,y,rightW,h);
        c.drawTextWithShadow(textRenderer,"전투 능력치",rightX+16,y+14,GOLD);
        rule(c,rightX+16,y+34,rightW-32);
        int colW=(rightW-42)/2;
        metricCard(c,rightX+16,y+48,colW,"공격력","+"+d.attack,0xFFE25549);
        metricCard(c,rightX+26+colW,y+48,colW,"방어력","+"+d.defense,0xFF69A9CE);
        metricCard(c,rightX+16,y+103,colW,"치명타 확률",d.critical+"%",0xFFE5BF66);
        metricCard(c,rightX+26+colW,y+103,colW,"강화 결정",d.shards+"개",0xFFB982CE);
        c.drawTextWithShadow(textRenderer,"방어구 세트",rightX+16,y+164,PALE);
        c.drawTextWithShadow(textRenderer,d.setPieces+" / 4 부위",rightX+rightW-82,y+164,GOLD);
        rule(c,rightX+16,y+184,rightW-32);
        c.drawTextWithShadow(textRenderer,"스킬 성장",rightX+16,y+199,GOLD);
        c.drawTextWithShadow(textRenderer,"미사용 포인트  "+d.skillPoints,rightX+rightW-150,y+199,0xFFE5BF66);
        String[] skills={d.primary,d.secondary,d.ultimate,"직업 숙련"};
        for(int i=0;i<skills.length;i++){
            int ry=y+224+i*31;c.fill(rightX+16,ry,rightX+rightW-16,ry+26,0xFF211A14);
            c.drawTextWithShadow(textRenderer,skills[i].isEmpty()?new String[]{"주력기","보조기","궁극기","패시브"}[i]:skills[i],rightX+26,ry+8,PALE);
            c.drawTextWithShadow(textRenderer,i<3?"랭크 "+d.skillRanks[i]+"/5":"숙련 "+d.skillRanks[3]+"/5",rightX+rightW-91,ry+8,0xFFC6A567);
        }
    }
    private void inventoryGrid(DrawContext c,int x,int y,int w,int h){
        RpgData d=JspClient.DATA;
        c.drawTextWithShadow(textRenderer,partFilter<0?"장비 가방":RpgData.SLOTS.get(partFilter)+" 비교  ·  전체로 해제",x+16,y+15,GOLD);
        c.drawTextWithShadow(textRenderer,"클릭 비교   ·   중클릭 잠금/해제",x+220,y+15,MUTED);
        filterChip(c,x+14,y+35,54,"전체",inventoryFilter==0&&partFilter<0);
        filterChip(c,x+74,y+35,54,"무기",inventoryFilter==1);
        filterChip(c,x+134,y+35,54,"방어구",inventoryFilter==2);
        filterChip(c,x+194,y+35,48,"잠금",inventoryFilter==3);
        filterChip(c,x+248,y+35,58,"장신구",inventoryFilter==4);
        int searchX=x+314,searchW=Math.max(72,w-442),searchY=y+35;
        c.fill(searchX,searchY,searchX+searchW,searchY+25,0xFF17130F);
        c.fill(searchX,searchY,searchX+searchW,searchY+1,searchFocused?GOLD:0xFF6B5030);
        c.fill(searchX,searchY+24,searchX+searchW,searchY+25,0xFF6B5030);
        String searchLabel=inventorySearch.isEmpty()?"이름 검색…":"검색: "+inventorySearch;
        c.drawTextWithShadow(textRenderer,textRenderer.trimToWidth(searchLabel,Math.max(24,searchW-26)),searchX+8,searchY+8,inventorySearch.isEmpty()?MUTED:PALE);
        c.drawCenteredTextWithShadow(textRenderer,"×",searchX+searchW-12,searchY+8,inventorySearch.isEmpty()?0xFF59452E:0xFFE1C17A);
        int sortX=x+w-116,sortY=y+35;
        settingButton(c,sortX,sortY,100,raritySort?"정렬: 희귀도":"정렬: 기본순");
        int gx=x+14,gy=y+64,slot=54,step=59;
        int[] order=inventoryOrder(d);
        if(selectedInventorySlot>=0&&(!inventoryMatches(d,selectedInventorySlot)||!selectionCurrent(d)))selectedInventorySlot=-1;
        for(int i=0;i<36;i++){
            int actual=order[i];
            int sx=gx+(i%9)*step,sy=gy+(i/9)*58;
            String name=actual<0?"":d.inventoryGear[actual];
            int color=rarityColor(name);
            c.fill(sx,sy,sx+slot,sy+53,0xFF211A14);
            c.fill(sx,sy,sx+slot,sy+2,color);
            c.fill(sx+2,sy+3,sx+slot-2,sy+48,name.isEmpty()?0xFF17130F:0xFF30271D);
            c.drawTextWithShadow(textRenderer,actual<0?"--":String.format("%02d",actual+1),sx+5,sy+5,0xFF8E806B);
            if(actual>=0&&actual==selectedInventorySlot){c.fill(sx+1,sy+1,sx+slot-1,sy+3,GOLD);c.fill(sx+1,sy+48,sx+slot-1,sy+50,GOLD);}
            if(name.isEmpty())c.drawCenteredTextWithShadow(textRenderer,"·",sx+slot/2,sy+22,0xFF514637);
            else {
                var player=net.minecraft.client.MinecraftClient.getInstance().player;
                if(player!=null){
                    var stack=player.getInventory().getStack(actual);
                    var matrices=c.getMatrices();
                    matrices.push();
                    matrices.translate(sx+13,sy+10,0);
                    matrices.scale(1.75f,1.75f,1f);
                    c.drawItem(stack,0,0);
                    matrices.pop();
                }
                var detail=d.inventoryInfo[actual];
                c.drawCenteredTextWithShadow(textRenderer,detail.slot()+(detail.upgrade()>0?" +"+detail.upgrade():""),sx+27,sy+39,color);
                if(!d.canEquip(detail)){c.fill(sx+2,sy+3,sx+slot-2,sy+38,0x55100C0B);c.drawCenteredTextWithShadow(textRenderer,"!",sx+slot-9,sy+23,0xFFFFA695);}
            }
            if(actual>=0&&d.inventoryInfo[actual].locked())c.drawCenteredTextWithShadow(textRenderer,"L",sx+slot-9,sy+8,0xFFFFD77A);
            c.fill(sx+2,sy+50,sx+slot-2,sy+51,0xFF54432D);
        }
        int rx=gx+9*step+6,rw=Math.max(1,x+w-14-rx);
        panel(c,rx,gy,rw,236);
        c.drawTextWithShadow(textRenderer,"선택 장비",rx+12,gy+14,GOLD);
        rule(c,rx+12,gy+34,rw-24);
        String selected=selectedInventorySlot>=0?d.inventoryGear[selectedInventorySlot]:"";
        RpgData.GearInfo info=selectedInventorySlot>=0?d.inventoryInfo[selectedInventorySlot]:null;
        c.drawTextWithShadow(textRenderer,selected.isEmpty()?"장비를 선택하세요":textRenderer.trimToWidth(selected,Math.max(30,rw-24)),rx+12,gy+53,selected.isEmpty()?MUTED:PALE);
        c.drawTextWithShadow(textRenderer,selected.isEmpty()?"클릭하여 상세 정보":"희귀도 · "+rarityName(selected),rx+12,gy+79,selected.isEmpty()?MUTED:rarityColor(selected));
        c.drawTextWithShadow(textRenderer,selected.isEmpty()?"하단 버튼으로 장착":"가방 슬롯 · "+(selectedInventorySlot+1),rx+12,gy+101,0xFFC6A567);
        c.drawTextWithShadow(textRenderer,info!=null&&info.locked()?"잠금됨 · 드롭/분해 보호":"중클릭으로 잠금 설정/해제",rx+12,gy+122,info!=null&&info.locked()?0xFFFFD77A:MUTED);
        c.drawTextWithShadow(textRenderer,info==null||info.slot().isEmpty()?"장비 옵션 동기화 대기":"부위 · "+info.slot(),rx+12,gy+139,info==null||info.slot().isEmpty()?MUTED:PALE);
        c.drawTextWithShadow(textRenderer,info==null||info.slot().isEmpty()?"새 클라이언트 데이터 필요":"요구 레벨 · "+info.requiredLevel(),rx+12,gy+156,MUTED);
        c.drawTextWithShadow(textRenderer,info==null||info.slot().isEmpty()?"":"강화 +"+info.upgrade()+"  ·  "+jobName(info.job()),rx+12,gy+173,0xFFC6A567);
        c.drawTextWithShadow(textRenderer,info==null||info.slot().isEmpty()?"":"공격 +"+info.effectiveAttack()+"  방어 +"+info.effectiveDefense(),rx+12,gy+190,PALE);
        c.drawTextWithShadow(textRenderer,info==null||info.slot().isEmpty()?"":"치명타 +"+info.critical()+"%",rx+12,gy+207,0xFFE5BF66);
        boolean equip=canEquipSelection(d);
        int actionX=x+w-174,actionY=gy+298;
        c.fill(actionX,actionY,actionX+160,actionY+28,equip?0xFF384C31:0xFF29241F);
        c.fill(actionX,actionY,actionX+160,actionY+1,equip?0xFF9FCB9B:0xFF63584A);
        c.drawCenteredTextWithShadow(textRenderer,equip?"선택 장비 장착": "장착 불가",actionX+80,actionY+10,equip?PALE:MUTED);
        if(info==null||selected.isEmpty()||info.slot().isEmpty())return;
        var diff=d.comparison(info);
        if(diff==null)return;
        boolean jobOk=info.job().isEmpty()||info.job().equals(d.jobId);
        String condition=!jobOk?"직업 불일치":d.level<info.requiredLevel()?"레벨 부족":"장착 조건 충족";
        c.drawTextWithShadow(textRenderer,condition,rx+12,gy+221,jobOk&&d.level>=info.requiredLevel()?0xFF9FCB9B:0xFFFFA695);
        c.fill(gx,gy+246,x+w-14,gy+288,0xFF241D16);
        c.fill(gx,gy+246,x+w-14,gy+247,GOLD);
        c.drawTextWithShadow(textRenderer,"현재 "+info.slot()+" 대비   ·   강화 포함",gx+12,gy+254,GOLD);
        String old=equippedName(d,RpgData.SLOTS.indexOf(info.slot()));
        c.drawTextWithShadow(textRenderer,textRenderer.trimToWidth(old,175),gx+12,gy+270,MUTED);
        c.drawTextWithShadow(textRenderer,"장비 옵션 차이 · 세트 효과 및 상한 미반영",gx+12,gy+307,MUTED);
        gearIcon(c,0,gx+195,gy+255,22);
        delta(c,gx+224,gy+263,"공격",diff.attack(),"");
        gearIcon(c,1,gx+345,gy+255,22);
        delta(c,gx+374,gy+263,"방어",diff.defense(),"");
        gearIcon(c,2,gx+495,gy+255,22);
        delta(c,gx+524,gy+263,"치명타",diff.crit(),"%p");
    }
    private void filterChip(DrawContext c,int x,int y,int w,String label,boolean active){
        int fill=active?0xFF493923:0xFF211A14;
        c.fill(x,y,x+w,y+25,fill);c.fill(x,y,x+w,y+1,active?GOLD:0xFF6B5030);
        c.fill(x,y+24,x+w,y+25,active?GOLD:0xFF6B5030);
        c.drawCenteredTextWithShadow(textRenderer,label,x+w/2,y+8,active?PALE:MUTED);
    }
    private boolean inventoryMatches(RpgData data,int slot){
        String name=data.inventoryGear[slot];
        if(partFilter>=0&&!RpgData.SLOTS.get(partFilter).equals(data.inventoryInfo[slot].slot()))return false;
        if(name.isEmpty())return inventoryFilter==0&&inventorySearch.isEmpty();
        String type=data.inventoryInfo[slot].slot();
        boolean accessory=type.equals("반지")||type.equals("목걸이")||type.equals("망토");
        if(inventoryFilter==1&&!type.equals("무기"))return false;
        if(inventoryFilter==2&&(type.isEmpty()||type.equals("무기")||accessory))return false;
        if(inventoryFilter==4&&!accessory)return false;
        if(inventoryFilter==3&&!data.inventoryInfo[slot].locked())return false;
        return inventorySearch.isEmpty()||name.toLowerCase(java.util.Locale.ROOT).contains(inventorySearch.toLowerCase(java.util.Locale.ROOT));
    }
    private int[] inventoryOrder(RpgData data){
        java.util.ArrayList<Integer> matches=new java.util.ArrayList<>();
        for(int i=0;i<36;i++)if(inventoryMatches(data,i))matches.add(i);
        if(raritySort)matches.sort((a,b)->{
            int rankA=data.inventoryGear[a].isEmpty()?0:rarityRank(data.inventoryGear[a]);
            int rankB=data.inventoryGear[b].isEmpty()?0:rarityRank(data.inventoryGear[b]);
            int byRarity=Integer.compare(rankB,rankA);
            return byRarity!=0?byRarity:Integer.compare(a,b);
        });
        int[] result=new int[36];java.util.Arrays.fill(result,-1);
        for(int i=0;i<matches.size();i++)result[i]=matches.get(i);
        return result;
    }
    private int rarityRank(String name){
        if(name.contains("신화"))return 6;
        if(name.contains("전설"))return 5;
        if(name.contains("영웅"))return 4;
        if(name.contains("희귀"))return 3;
        if(name.contains("고급"))return 2;
        return name.isEmpty()?0:1;
    }
    private String rarityName(String name){
        return switch(rarityRank(name)){case 6->"신화";case 5->"전설";case 4->"영웅";case 3->"희귀";case 2->"고급";default->"일반";};
    }
    private String jobName(String job){
        return switch(job){case "WARRIOR"->"전사";case "MAGE"->"마법사";case "ARCHER"->"궁수";case "ASSASSIN"->"암살자";case "PALADIN"->"성기사";case "NECROMANCER"->"강령술사";case "LANCER"->"창술사";case "MONK"->"무투가";default->job.isEmpty()?"공용":job;};
    }
    private int rarityColor(String name){
        if(name.contains("신화"))return 0xFFD95A63;
        if(name.contains("전설"))return 0xFFDAA446;
        if(name.contains("영웅"))return 0xFF9B6AC8;
        if(name.contains("희귀"))return 0xFF5D91C4;
        if(name.contains("고급"))return 0xFF62A16B;
        return 0xFF79694E;
    }
    private void metricCard(DrawContext c,int x,int y,int w,String label,String value,int color){
        c.fill(x,y,x+w,y+46,0xFF211A14);c.fill(x,y,x+w,y+2,color);
        gearIcon(c,switch(label){case "공격력"->0;case "방어력"->1;case "치명타 확률"->2;default->3;},x+w-42,y+8,29);
        c.drawTextWithShadow(textRenderer,label,x+10,y+10,MUTED);
        c.drawTextWithShadow(textRenderer,value,x+10,y+25,PALE);
    }
    private int forgeGroup(){return recipe>=12?recipe-12:recipe/4;}

    private static final net.minecraft.util.Identifier ANVIL=forgeArt("anvil"),SWORDS=forgeArt("weapon"),ARMOR=forgeArt("armor");
    private static net.minecraft.util.Identifier forgeArt(String key){
        return new net.minecraft.util.Identifier("jsp_rpg","textures/skills/forge_"+key+".png");
    }
    private void delta(DrawContext c,int x,int y,String stat,int value,String unit){
        int color=value>0?0xFFA4D5B4:value<0?0xFFFFA695:MUTED;
        c.drawTextWithShadow(textRenderer,stat+" "+(value>0?"+":"")+value+unit,x,y,color);
    }

    private void forgePanel(DrawContext c,int x,int y,int w,int h){
        int group=forgeGroup(),part=recipe>=12?4:recipe%4;
        for(int i=0;i<3;i++)tab(c,x+246*i,y,SETS[i],i==group,236);
        panel(c,x,y+40,282,h-40);
        panel(c,x+290,y+40,w-290,h-40);
        c.drawTexture(ANVIL,x+20,y+50,0,0,26,26,26,26);
        c.drawTextWithShadow(textRenderer,"제작 부위   ·   "+new String[]{"희귀","영웅","전설"}[group],x+56,y+59,GOLD);
        for(int i=0;i<5;i++){
            int ry=y+86+i*46;
            c.fill(x+14,ry,x+268,ry+41,i==part?0xFF50402A:0xFF251E17);
            c.fill(x+14,ry,x+17,ry+41,i==part?GOLD:0xFF594C3A);
            var icon=switch(i){
                case 0->net.minecraft.item.Items.IRON_HELMET;
                case 1->net.minecraft.item.Items.IRON_CHESTPLATE;
                case 2->net.minecraft.item.Items.IRON_LEGGINGS;
                case 3->net.minecraft.item.Items.IRON_BOOTS;
                default->net.minecraft.item.Items.IRON_SWORD;
            };
            if(i==4)c.drawTexture(SWORDS,x+23,ry+8,0,0,24,24,24,24);
            else c.drawItem(icon.getDefaultStack(),x+27,ry+12);
            c.drawTextWithShadow(textRenderer,i==4?"내 직업 전용 무기":SETS[group]+" "+PARTS[i],x+56,ry+16,i==part?GOLD:PALE);
        }
        String trim=switch(group){case 0->"에메랄드 · 파수병";case 1->"다이아몬드 · 첨탑";default->"금 · 사구";};
        c.drawTextWithShadow(textRenderer,part==4?"현재 직업에 맞춰 제작됩니다":"장식   "+trim,x+18,y+323,MUTED);
        int sx=x+312;
        ForgeQuote q=JspClient.quote;
        c.drawTextWithShadow(textRenderer,part==4?(q!=null&&q.id()==recipe?q.title():"전용 무기"):SETS[group]+" "+PARTS[part],sx,y+58,GOLD);
        if(q==null||q.id()!=recipe){
            c.drawTextWithShadow(textRenderer,"서버 제작 정보 대기 중",sx,y+84,MUTED);return;
        }
        if(part==4){
            var base=switch(q.job()){
                case "ARCHER"->net.minecraft.item.Items.BOW;
                case "MAGE","NECROMANCER"->net.minecraft.item.Items.BLAZE_ROD;
                default->net.minecraft.item.Items.IRON_SWORD;
            };
            var stack=new net.minecraft.item.ItemStack(base);
            stack.getOrCreateNbt().putInt("CustomModelData",q.model());
            var matrices=c.getMatrices();
            matrices.push();
            matrices.translate(sx+344,y+56,0);
            matrices.scale(3f,3f,1f);
            c.drawItem(stack,0,0);
            matrices.pop();
            c.drawTextWithShadow(textRenderer,"Lv."+q.level()+"   ·   공격 +"+q.attack()+"   ·   치명타 +"+q.crit()+"%",sx,y+78,PALE);
            c.drawTextWithShadow(textRenderer,jobName(q.job())+" 전용   ·   세트 효과 제외",sx,y+97,MUTED);
        }else{
            c.drawTextWithShadow(textRenderer,"Lv."+q.level()+"   ·   방어 +"+q.defense()+"   ·   치명타 +"+q.crit()+"%",sx,y+78,PALE);
            c.drawTextWithShadow(textRenderer,BONUSES[group],sx,y+97,MUTED);
        }
        for(int i=0;i<2;i++){
            int index=group*2+i,ry=y+125+i*38;
            int have=q.stock()[index],need=i==0?q.first():q.second();
            c.fill(sx,ry,sx+404,ry+32,0xFF251F19);
            c.fill(sx,ry+30,sx+Math.round(404f*Math.min(have,need)/need),ry+32,have>=need?0xFF73B795:0xFFD0A352);
            String shortage=q.missing(i)>0?"  ·  "+q.missing(i)+"개 부족":"  ·  준비 완료";
            c.drawTextWithShadow(textRenderer,MATS[index]+"   "+have+" / "+need+shortage,sx+10,ry+10,have>=need?0xFFA4D5B4:0xFFFFA695);
            c.drawTextWithShadow(textRenderer,regionName(AREAS[index])+"  ›",sx+240,ry+11,GOLD);
        }
        c.drawTextWithShadow(textRenderer,"재료 선택 → 지도   ·   일반 1개 / 권역 보스·유적 수호자 3개",sx,y+203,MUTED);
        if(q.balance()>=0){
            c.fill(sx,y+218,sx+404,y+247,0xFF201C19);
            c.drawTexture(part==4?SWORDS:ARMOR,sx+5,y+221,0,0,22,22,22,22);
            c.drawTextWithShadow(textRenderer,"장착 옵션 대비",sx+32,y+228,GOLD);
            delta(c,sx+132,y+228,"공격",q.attackDelta(),"");
            delta(c,sx+216,y+228,"방어",q.defenseDelta(),"");
            delta(c,sx+300,y+228,"치명타",q.critDelta(),"%p");
            String cost=q.missingGold()>0?q.missingGold()+" G 부족":"제작 후 "+(q.balance()-q.gold())+" G";
            c.drawTextWithShadow(textRenderer,"제작비 "+q.gold()+" G   ·   보유 "+q.balance()+" G   ·   "+cost,sx,y+257,q.missingGold()>0?0xFFFFA695:GOLD);
        }
        boolean enabled=q.error().isEmpty();
        String label=!enabled?q.error():q.token().equals(confirmToken)?"재료와 골드 사용 확정":"제작하기";
        mapButton(c,sx,y+283,404,label,enabled);
        c.drawTextWithShadow(textRenderer,q.message(),sx,y+325,PALE);
    }

    private void journal(DrawContext c,int x,int y,int w,int h){
        for(int i=0;i<MonsterBook.GROUP.length;i++)
            tab(c,x+i*120,y,MonsterBook.GROUP[i],bookGroup==i,110);
        panel(c,x,y+40,297,h-40);
        panel(c,x+308,y+40,w-308,h-40);
        int[] counts=JspClient.book;
        if(counts==null||!JspClient.DATA.connected){
            c.drawTextWithShadow(textRenderer,"서버 도감 기록 대기 중",x+20,y+60,MUTED);
            return;
        }
        int start=MonsterBook.START[bookGroup],end=MonsterBook.START[bookGroup+1];
        int known=MonsterBook.known(counts,start,end);
        int total=MonsterBook.known(counts,0,counts.length);
        c.drawTextWithShadow(textRenderer,"전체 "+total+" / "+counts.length+"  ·  "+(100*total/counts.length)+"%     분류 "+known+" / "+(end-start),x+16,y+56,GOLD);
        for(int i=start;i<end;i++){
            int row=y+82+(i-start)*44;
            boolean selected=i==bookIndex;
            c.fill(x+12,row,x+285,row+39,selected?0xFF493723:0xFF211A15);
            c.fill(x+12,row,x+15,row+39,counts[i]>=15?GOLD:counts[i]>0?0xFF89C8A3:0xFF65584A);
            c.drawTextWithShadow(textRenderer,MonsterBook.ENTRIES[i].name(),x+24,row+7,selected?GOLD:PALE);
            String progress=counts[i]==0?"미발견":counts[i]>=15?"숙련 완료":"기록 중";
            c.drawTextWithShadow(textRenderer,progress+"  ·  "+counts[i]+"회",x+24,row+22,MUTED);
        }
        c.drawTextWithShadow(textRenderer,known==end-start?"분류 완성  ·  150 G 지급됨":"전종 첫 처치 보너스  +150 G",x+16,y+321,known==end-start?0xFF98D5B0:MUTED);
        var entry=MonsterBook.ENTRIES[bookIndex];
        int n=counts[bookIndex],goal=MonsterBook.goal(n),sx=x+330;
        c.drawTextWithShadow(textRenderer,entry.name(),sx,y+59,GOLD);
        c.drawTextWithShadow(textRenderer,entry.habitat(),sx,y+80,PALE);
        rule(c,sx,y+100,384);
        c.drawTextWithShadow(textRenderer,"전투 수첩",sx,y+115,GOLD);
        c.drawTextWithShadow(textRenderer,entry.hint(),sx,y+134,PALE);
        String extra=bookGroup==2?"유적 바닥에서 빈손 Shift + 우클릭  ·  지역 인장 +1":
            bookGroup>=3?"던전 메뉴에서 해당 테마를 선택하세요.":"지역 해금 조건은 월드맵에서 확인하세요.";
        c.drawTextWithShadow(textRenderer,extra,sx,y+153,MUTED);
        c.drawTextWithShadow(textRenderer,"누적 처치  "+n+"회     "+(n>=15?"모든 보상 획득":"다음 보상까지 "+(goal-n)+"회"),sx,y+188,PALE);
        c.fill(sx,y+207,sx+384,y+213,0xFF403427);
        c.fill(sx,y+207,sx+384*Math.min(n,15)/15,y+213,0xFFDFB15A);
        int[] marks={1,5,15},gold={20,50,120};
        for(int i=0;i<3;i++){
            int bx=sx+i*130;
            boolean earned=n>=marks[i];
            c.fill(bx,y+226,bx+124,y+274,earned?0xFF213A32:0xFF30261C);
            c.drawCenteredTextWithShadow(textRenderer,marks[i]+"회 · "+gold[i]+" G",bx+62,y+235,earned?0xFF9CDBAD:GOLD);
            c.drawCenteredTextWithShadow(textRenderer,earned?"지급 완료":"자동 지급",bx+62,y+253,MUTED);
        }
        mapButton(c,sx,y+299,384,entry.region().isEmpty()?"던전 메뉴 열기":"월드맵에서 서식지 보기",true);
    }

    private void hudSettings(DrawContext c,int x,int y,int w,int h){
        RpgHudConfig cfg=JspClient.HUD;
        panel(c,x,y,w,h);
        c.drawTextWithShadow(textRenderer,"화면 배치와 표시",x+18,y+15,GOLD);
        c.drawTextWithShadow(textRenderer,"설정은 이 클라이언트에 저장됩니다.",x+18,y+31,MUTED);
        rule(c,x+18,y+49,w-36);
        settingButton(c,x+w-150,y+13,134,cfg.showEffects?"상태 효과 표시 중":"상태 효과 숨김");
        int bx=x+w-104,by=y+60;
        settingButton(c,bx,by,38,"−");
        c.drawCenteredTextWithShadow(textRenderer,String.format("%.0f%%",cfg.scale*100),bx+52,by+7,PALE);
        settingButton(c,bx+68,by,38,"+");
        c.drawTextWithShadow(textRenderer,"HUD 크기",x+18,by+2,PALE);
        c.drawTextWithShadow(textRenderer,"전체 HUD 크기를 조절",x+18,by+16,MUTED);
        String[] titles={"캐릭터·골드 패널","미니맵","퀘스트 추적","생명력·마나·경험치","상태 패널 위치","미니맵 위치","퀘스트 카드 위치","전투 퀵슬롯","전투 정보창"};
        String[] details={"레벨, 직업, 골드 표시","현재 권역과 발견 수 표시","서버에서 추적 중인 목표 표시","화면 아래 상태 게이지 표시","위쪽 / 아래쪽","위쪽 / 아래쪽","오른쪽 / 왼쪽","조작 설정의 JSP-RPG에서 스킬 키 변경","대상 체력과 피해 집계 · 끄면 서버 기본 표시"};
        boolean[] values={cfg.showIdentity,cfg.showMap,cfg.showQuest,cfg.showVitals,cfg.statusBottom,cfg.mapBottom,cfg.questLeft,cfg.showSkills,cfg.showCombat};
        for(int i=0;i<titles.length;i++){
            int ry=y+99+i*28;
            c.drawTextWithShadow(textRenderer,titles[i],x+18,ry,PALE);
            c.drawTextWithShadow(textRenderer,details[i],x+18,ry+13,MUTED);
            String value=(i<4||i>=7)?(values[i]?"표시":"숨김"):values[i]?(i==6?"왼쪽":"아래쪽"):(i==6?"오른쪽":"위쪽");
            settingButton(c,bx,ry-2,106,value);
            if(i<titles.length-1)c.fill(x+18,ry+26,x+w-18,ry+27,0xFF3A2D20);
        }
    }
    private void settingButton(DrawContext c,int x,int y,int w,String label){
        c.fill(x,y,x+w,y+25,0xFF35291D);c.fill(x,y,x+w,y+1,0xFFB08B4F);
        c.fill(x,y+24,x+w,y+25,0xFF6B5030);c.fill(x,y+1,x+1,y+24,0xFF6B5030);c.fill(x+w-1,y+1,x+w,y+24,0xFF6B5030);
        c.drawCenteredTextWithShadow(textRenderer,label,x+w/2,y+8,PALE);
    }
    private static final net.minecraft.util.Identifier COMPASS=routeArt("compass"),ATLAS=routeArt("map"),TOWER=routeArt("tower");
    private static net.minecraft.util.Identifier routeArt(String key){
        return new net.minecraft.util.Identifier("jsp_rpg","textures/skills/route_"+key+".png");
    }
    private void world(DrawContext c,int x,int y,int w,int h){
        RpgData d=JspClient.DATA;
        if(selectedRegion.isEmpty())selectedRegion=regionIndex(d.region)>=0?d.region:"haven";
        int mapW=Math.min(450,w-232),mapH=Math.min(280,h-16);
        c.fill(x,y,x+mapW,y+mapH,0xFF174577);c.fill(x+3,y+3,x+mapW-3,y+mapH-3,0xFF1D5685);
        blob(c,x+mapW*.50,y+mapH*.48,mapW*.43,mapH*.43,0xFF536D43);
        blob(c,x+mapW*.31,y+mapH*.27,mapW*.20,mapH*.18,0xFFD5D9D0);
        blob(c,x+mapW*.28,y+mapH*.74,mapW*.21,mapH*.16,0xFFC9AD68);
        blob(c,x+mapW*.78,y+mapH*.38,mapW*.13,mapH*.22,0xFF765041);
        blob(c,x+mapW*.52,y+mapH*.47,mapW*.27,mapH*.24,0xFF315F3B);
        blob(c,x+mapW*.62,y+mapH*.72,mapW*.20,mapH*.12,0xFF65734B);
        path(c,x+mapW*.28,y+mapH*.30,x+mapW*.48,y+mapH*.47,0xFF5E9CAD);
        path(c,x+mapW*.48,y+mapH*.47,x+mapW*.68,y+mapH*.42,0xFFE0C372);
        path(c,x+mapW*.48,y+mapH*.47,x+mapW*.30,y+mapH*.74,0xFFE0C372);
        path(c,x+mapW*.48,y+mapH*.47,x+mapW*.58,y+mapH*.69,0xFFE0C372);
        path(c,x+mapW*.48,y+mapH*.47,x+mapW*.29,y+mapH*.25,0xFFBFC9C1);
        path(c,x+mapW*.48,y+mapH*.47,x+mapW*.30,y+mapH*.75,0xFFE0C372);
        path(c,x+mapW*.70,y+mapH*.43,x+mapW*.81,y+mapH*.36,0xFFCC8058);
        node(c,x+mapW*.49,y+mapH*.48,"은빛 쉼터","haven",d,selectedRegion);
        node(c,x+mapW*.57,y+mapH*.57,"안개 숲","woods",d,selectedRegion);
        node(c,x+mapW*.70,y+mapH*.43,"황혼 폐허","ruins",d,selectedRegion);
        node(c,x+mapW*.60,y+mapH*.70,"잿빛 전장","abyss",d,selectedRegion);
        node(c,x+mapW*.29,y+mapH*.25,"서리 봉우리","frost",d,selectedRegion);
        node(c,x+mapW*.30,y+mapH*.75,"붉은 모래","dunes",d,selectedRegion);
        node(c,x+mapW*.81,y+mapH*.36,"화염 분화구","volcano",d,selectedRegion);
        int sx=x+mapW+18,sy=y+8,sw=w-mapW-18,idx=Math.max(0,regionIndex(selectedRegion));
        var guide=JspClient.guide;
        int g=idx-4;
        c.fill(x,y+288,x+mapW,y+358,0xFF201911);
        c.drawTexture(ATLAS,x+9,y+296,0,0,26,26,26,26);
        String label=g>=0?"권역 탐사   "+guide.count(g,true)+" / "+guide.count(g,false):"설원 · 사막 · 화산에서 유적 탐사";
        c.drawTextWithShadow(textRenderer,label,x+42,y+304,GOLD);
        String tracking=guide.group()<0?"추적 없음":(guide.automatic()?"자동 탐사":"직접 지정")+" · "+
            (guide.target()==null?regionLabel(AREAS[guide.group()+3]):guide.target().name());
        c.drawTextWithShadow(textRenderer,tracking,x+12,y+333,PALE);
        boolean available=g>=0&&d.connected&&d.regionAvailable[idx]&&guide.count(g,false)>guide.count(g,true);
        mapButton(c,x+232,y+297,126,available?"미발견 자동 안내":g<0?"권역 선택":!d.regionAvailable[idx]?"지역 잠김":guide.count(g,false)==0?"유적 없음":"탐사 완료",available);
        mapButton(c,x+364,y+297,78,"해제",guide.group()>=0);
        var inn=g>=0?guide.site(9+g):null;
        if(inn!=null)mapButton(c,x+232,y+328,210,inn.name()+(guide.pin()==9+g?" · 안내 해제":" · 회복 거점 안내"),d.connected&&d.regionAvailable[idx]);
        else c.drawTextWithShadow(textRenderer,JspClient.HUD.showMap?"유적 선택 → 미니맵 안내":"HUD 설정에서 미니맵 켜기",x+234,y+333,MUTED);
        c.drawTexture(COMPASS,sx+sw-25,sy-4,0,0,20,20,20,20);
        c.drawTextWithShadow(textRenderer,"대륙 탐험",sx,sy,GOLD);rule(c,sx,sy+18,sw);
        row(c,sx,sy+32,"현재 위치",regionName(d.region));
        row(c,sx,sy+55,"발견 지역",d.discoveries+" / 7");
        c.fill(sx,sy+81,sx+sw,sy+82,0xFF4B3B28);
        c.drawTextWithShadow(textRenderer,regionLabel(selectedRegion),sx,sy+96,PALE);
        row(c,sx,sy+119,"권역",regionBiome(selectedRegion));
        row(c,sx,sy+142,"권장 레벨","Lv."+d.regionLevels[idx]+"+");
        String status=!d.connected?"서버 데이터 대기":d.regionAvailable[idx]?(d.regionDiscovered[idx]?"발견 · 이동 가능":"미발견 · 이동 가능"):"레벨 / 스토리 잠김";
        if(d.travelCooling)status+=" · 전투 후 대기";
        c.drawTextWithShadow(textRenderer,status,sx,sy+164,d.travelCooling?0xFFD49C76:d.regionAvailable[idx]?0xFF9FCB9B:0xFFD49C76);
        boolean canTravel=d.connected&&d.regionAvailable[idx]&&!d.travelCooling&&!selectedRegion.equals(d.region);
        mapButton(c,sx,sy+184,Math.max(100,sw-8),"선택 지역으로 이동",canTravel);
        mapButton(c,sx,sy+218,Math.max(100,sw-8),"던전 메뉴 열기",d.connected);
        c.drawTextWithShadow(textRenderer,"주요 위협: "+regionThreat(selectedRegion),sx,sy+252,0xFFC9B58C);
        if(idx>=4&&idx<=6&&d.connected&&JspClient.trails!=null){
            c.drawTextWithShadow(textRenderer,"탐사 4.5m · 빈손 Shift+우클릭으로 도전",sx,sy+271,GOLD);
            c.drawTextWithShadow(textRenderer,"인장 3개 · 웨이스톤에서 같은 조작으로 교환",sx,sy+339,GOLD);
            if(inn!=null)c.drawTextWithShadow(textRenderer,"거점 NPC 우클릭 · 의뢰 / 휴식 / 보급",sx,sy+350,PALE);
            for(int i=0;i<3;i++){
                String site=JspClient.trails[1+(idx-4)*3+i];
                int color=site.endsWith("완료")?0xFF9FCB9B:site.endsWith("미설치")?MUTED:PALE;
                int ry=sy+283+i*17;
                boolean pinned=guide.pin()==g*3+i;
                c.fill(sx,ry,sx+sw-8,ry+16,pinned?0xFF594729:0xFF241F19);
                c.drawTexture(TOWER,sx+3,ry+1,0,0,14,14,14,14);
                c.drawTextWithShadow(textRenderer,textRenderer.trimToWidth(site,sw-32),sx+21,ry+4,pinned?GOLD:color);
            }
        }else c.drawTextWithShadow(textRenderer,"지역 웨이스톤으로도 이동 가능",sx,sy+270,0xFF998A73);
    }
    private void mapButton(DrawContext c,int x,int y,int w,String label,boolean enabled){
        int bg=enabled?0xFF5B4728:0xFF28221B;
        c.fill(x,y,x+w,y+28,bg);c.fill(x,y,x+w,y+1,enabled?GOLD:0xFF59452E);
        c.fill(x,y+27,x+w,y+28,enabled?GOLD:0xFF4E3C28);
        c.drawCenteredTextWithShadow(textRenderer,label,x+w/2,y+9,enabled?PALE:MUTED);
    }
    private String regionLabel(String id){return switch(id){case "haven"->"은빛 쉼터";case "woods"->"안개 숲";case "ruins"->"황혼 폐허";case "abyss"->"잿빛 전장";case "frost"->"서리 봉우리";case "dunes"->"붉은 모래바다";case "volcano"->"화염 분화구";default->"지역";};}
    private String regionName(String id){return switch(id){case "haven"->"은빛 쉼터";case "woods"->"안개 숲";case "ruins"->"황혼 폐허";case "abyss"->"잿빛 전장";case "frost"->"서리 봉우리";case "dunes"->"붉은 모래바다";case "volcano"->"화염 분화구";default->"미탐험 지역";};}
    private String regionBiome(String id){return switch(id){case "haven"->"마을 · 안전";case "woods"->"깊은 숲";case "ruins"->"고대 유적";case "abyss"->"황무지 전장";case "frost"->"설원";case "dunes"->"사막";case "volcano"->"화산";default->"미확인";};}
    private String regionThreat(String id){return switch(id){case "haven"->"적대 몬스터 없음";case "woods"->"타락한 병사 · 숲 생물";case "ruins"->"저주받은 기사 · 해골 궁수";case "abyss"->"잿빛 정예병 · 수호자";case "frost"->"서리 망령 · 설산 정찰대";case "dunes"->"모래 약탈자 · 고대 파수꾼";case "volcano"->"잿불 정령 · 화산 군주";default->"정보 없음";};}
    private int regionIndex(String id){return switch(id){case "haven"->0;case "woods"->1;case "ruins"->2;case "abyss"->3;case "frost"->4;case "dunes"->5;case "volcano"->6;default->-1;};}
    private void mapLabel(DrawContext c,String label,double x,double y){
        int px=(int)x,py=(int)y;c.fill(px-4,py-2,px+textRenderer.getWidth(label)+5,py+12,0x8D0E0B08);
        c.drawTextWithShadow(textRenderer,label,px,py,0xFFEDE1CA);
    }
    private void node(DrawContext c,double x,double y,String label,String region,RpgData d,String selected){
        int px=(int)x,py=(int)y,idx=regionIndex(region);
        boolean current=d.region.equals(region),open=idx>=0&&d.regionAvailable[idx],found=idx>=0&&d.regionDiscovered[idx];
        int color=!open?0xFF887B69:found?0xFFE3C574:0xFF7FAE8C;
        if(region.equals(selected)){c.fill(px-10,py-10,px+11,py+11,0xB8E1C17A);}
        c.fill(px-6,py-6,px+7,py+7,0xBB0D0A07);c.fill(px-3,py-3,px+4,py+4,current?GOLD:color);
        c.fill(px-1,py-1,px+2,py+2,current?0xFFFFFFFF:0xFF704F2E);
        if(current){c.fill(px+5,py-12,px+6,py-5,0xFFE5D09B);c.fill(px+6,py-12,px+14,py-8,0xFF8D493B);}
        mapLabel(c,label,px+8,py-5);
    }
    private void row(DrawContext c,int x,int y,String label,String value){c.drawTextWithShadow(textRenderer,label,x,y,MUTED);int vx=x+Math.min(98,textRenderer.getWidth(label)+18);c.drawTextWithShadow(textRenderer,value,vx,y,PALE);}
    private void rule(DrawContext c,int x,int y,int w){c.fill(x,y,x+Math.max(1,w),y+1,0xFF725936);c.fill(x,y+2,x+Math.max(1,w),y+3,0xFF261C12);}
    private void blob(DrawContext c,double cx,double cy,double rx,double ry,int color){
        for(int yy=(int)(cy-ry);yy<=(int)(cy+ry);yy+=4)for(int xx=(int)(cx-rx);xx<=(int)(cx+rx);xx+=4){
            double dx=(xx-cx)/rx,dy=(yy-cy)/ry;if(dx*dx+dy*dy<=1)c.fill(xx,yy,xx+4,yy+4,color);
        }
    }
    private void path(DrawContext c,double x0,double y0,double x1,double y1,int color){
        int steps=(int)Math.max(Math.abs(x1-x0),Math.abs(y1-y0));for(int i=0;i<=steps;i++){int x=(int)(x0+(x1-x0)*i/Math.max(1,steps)),y=(int)(y0+(y1-y0)*i/Math.max(1,steps));c.fill(x,y,x+2,y+2,color);}
    }
    @Override public boolean mouseClicked(double mouseX,double mouseY,int button){
        float scale=menuScale();
        int w=820,h=500,x=(Math.round(width/scale)-w)/2,y=(Math.round(height/scale)-h)/2;
        mouseX/=scale;
        mouseY/=scale;
        int tabX=x+24,tabY=y+59,tabW=Math.min(112,(w-96)/TABS.length),tabStep=tabW+12;
        if(mouseY>=tabY&&mouseY<=tabY+30&&mouseX>=tabX&&mouseX<tabX+TABS.length*tabStep){if((mouseX-tabX)%tabStep>=tabW)return false;searchFocused=false;page=(int)((mouseX-tabX)/tabStep);
            if(page==6)selectRecipe(recipe);
            if(page==5){bookTicks=0;JspClient.requestBook();}
            return true;
        }
        if(page==6&&button==0){
            double mx=mouseX-x-40,my=mouseY-y-108;
            if(my>=0&&my<29&&mx>=0&&mx<738&&mx%246<236){
                int tab=(int)(mx/246);
                selectRecipe(recipe>=12?12+tab:tab*4+recipe%4);return true;
            }
            if(mx>=14&&mx<268&&my>=86&&my<316&&(my-86)%46<41){
                int row=(int)((my-86)/46);
                selectRecipe(row==4?12+forgeGroup():forgeGroup()*4+row);return true;
            }
            if(mx>=312&&mx<716&&my>=125&&my<201&&(my-125)%38<32){
                selectedRegion=AREAS[forgeGroup()*2+(int)((my-125)/38)];page=2;return true;
            }
            ForgeQuote q=JspClient.quote;
            if(mx>=312&&mx<716&&my>=283&&my<311&&q!=null&&q.id()==recipe&&q.error().isEmpty()){
                if(q.token().equals(confirmToken)){
                    confirmToken="";forgeTicks=0;
                    JspClient.forge("MAKE1|"+q.token());
                }else confirmToken=q.token();
                return true;
            }
            confirmToken="";
        }
        if(page==5&&button==0){
            int sx=x+40,sy=y+108;
            double mx=mouseX-sx,my=mouseY-sy;
            if(mx>=0&&mx<720&&my>=0&&my<29&&mx%120<110){
                bookGroup=(int)(mx/120);bookIndex=MonsterBook.START[bookGroup];return true;
            }
            if(mx>=12&&mx<285&&my>=82&&my<302&&(my-82)%44<39){
                int entry=MonsterBook.START[bookGroup]+(int)((my-82)/44);
                if(entry<MonsterBook.START[bookGroup+1])bookIndex=entry;
                return true;
            }
            if(mx>=330&&mx<714&&my>=299&&my<327&&JspClient.DATA.connected){
                String region=MonsterBook.ENTRIES[bookIndex].region();
                if(region.isEmpty())JspClient.openDungeonMenu();
                else{selectedRegion=region;page=2;}
                return true;
            }
        }
        if(page==0&&button==0){
            double mx=mouseX-x-40,my=mouseY-y-113;
            if(mx>=16&&mx<254&&my>=302&&my<330){browsePart(-1);return true;}
            for(int i=0;i<8;i++){
                int cx=296+(i%4)*113,cy=265+(i/4)*44;
                if(mx>=cx&&mx<cx+105&&my>=cy&&my<cy+38){browsePart(i);return true;}
            }
        }
        if(page==1){
            int sx=x+40,sy=y+108,sw=w-80;
            if(mouseY>=sy+4&&mouseY<=sy+29){
                if(mouseX>=sx+sw-176&&mouseX<sx+sw-104){inventoryMode=false;searchFocused=false;return true;}
                if(mouseX>=sx+sw-96&&mouseX<sx+sw-16){inventoryMode=true;return true;}
            }
            if(inventoryMode&&mouseY>=sy+35&&mouseY<=sy+60){
                searchFocused=false;
                if(mouseX>=sx+14&&mouseX<sx+68){partFilter=-1;selectedInventorySlot=-1;inventoryFilter=0;return true;}
                if(mouseX>=sx+74&&mouseX<sx+128){partFilter=-1;selectedInventorySlot=-1;inventoryFilter=1;return true;}
                if(mouseX>=sx+134&&mouseX<sx+188){partFilter=-1;selectedInventorySlot=-1;inventoryFilter=2;return true;}
                if(mouseX>=sx+194&&mouseX<sx+242){partFilter=-1;selectedInventorySlot=-1;inventoryFilter=3;return true;}
                if(mouseX>=sx+248&&mouseX<sx+306){partFilter=-1;selectedInventorySlot=-1;inventoryFilter=4;return true;}
                int searchX=sx+314,searchW=Math.max(72,sw-442);
                if(mouseX>=searchX&&mouseX<searchX+searchW){
                    if(mouseX>=searchX+searchW-24)inventorySearch="";else searchFocused=true;
                    return true;
                }
                if(mouseX>=sx+sw-116&&mouseX<sx+sw-16){raritySort=!raritySort;return true;}
            }
            if(!inventoryMode){
                int left=Math.min(300,(sw-18)*2/5);
                for(int slot=0;slot<8;slot++){
                    int ry=sy+51+slot*37;
                    if(button==0&&mouseX>=sx+12&&mouseX<sx+left-65&&mouseY>=ry&&mouseY<ry+33){
                        browsePart(slot);return true;
                    }
                    if(mouseX>=sx+left-64&&mouseX<=sx+left-14&&mouseY>=ry+7&&mouseY<=ry+27
                        &&button==0&&JspClient.DATA.connected&&!equippedName(JspClient.DATA,slot).equals("미장착")){
                        JspClient.unequipEquipmentSlot(slot);return true;
                    }
                }
            }
            if(inventoryMode){
                int gx=sx+14,gy=sy+64,step=59,rowStep=58;
                if(button==0&&mouseX>=sx+sw-174&&mouseX<sx+sw-14&&mouseY>=gy+298&&mouseY<gy+326){
                    if(canEquipSelection(JspClient.DATA)){JspClient.equipInventorySlot(selectedInventorySlot);selectedInventorySlot=-1;}
                    return true;
                }
                int col=(int)((mouseX-gx)/step),row=(int)((mouseY-gy)/rowStep);
                int dx=(int)mouseX-gx-col*step,dy=(int)mouseY-gy-row*rowStep;
                if(col>=0&&col<9&&row>=0&&row<4&&dx>=0&&dx<54&&dy>=0&&dy<53){
                    int visualSlot=row*9+col;
                    int slot=inventoryOrder(JspClient.DATA)[visualSlot];
                    if(slot>=0&&!JspClient.DATA.inventoryGear[slot].isEmpty()){
                        selectInventory(JspClient.DATA,slot);
                        if(button==2&&JspClient.DATA.connected){JspClient.toggleGearLock(slot);selectedInventorySlot=-1;return true;}
                        if(button==0||button==1)return true;
                    }
                    return true;
                }
            }
        }
        if(page==2){
            RpgData d=JspClient.DATA;
            int sx=x+40,sy=y+108,sw=w-80,mapW=Math.min(450,sw-232),mapH=Math.min(280,h-156);
            double[][] points={{.49,.48},{.57,.57},{.70,.43},{.60,.70},{.29,.25},{.30,.75},{.81,.36}};
            String[] ids={"haven","woods","ruins","abyss","frost","dunes","volcano"};
            for(int i=0;i<ids.length;i++){
                double nx=sx+mapW*points[i][0],ny=sy+mapH*points[i][1];
                if(Math.pow(mouseX-nx,2)+Math.pow(mouseY-ny,2)<=144){selectedRegion=ids[i];return true;}
            }
            int sideX=sx+mapW+18,sideY=sy+8,sideW=sw-mapW-18,idx=Math.max(0,regionIndex(selectedRegion));
            var guide=JspClient.guide;
            if(button==0&&mouseY>=sy+297&&mouseY<sy+325){
                if(mouseX>=sx+364&&mouseX<sx+442){guide.stop();return true;}
                if(mouseX>=sx+232&&mouseX<sx+358&&idx>=4&&d.connected&&d.regionAvailable[idx]){
                    guide.start(idx-4);return true;
                }
            }
            if(button==0&&idx>=4&&d.connected&&d.regionAvailable[idx]&&mouseY>=sy+328&&mouseY<sy+356&&mouseX>=sx+232&&mouseX<sx+442){
                guide.select(9+idx-4);return true;
            }
            double rowY=mouseY-sideY-283;
            if(button==0&&idx>=4&&d.connected&&d.regionAvailable[idx]&&JspClient.trails!=null
                    &&mouseX>=sideX&&mouseX<sideX+sideW-8&&rowY>=0&&rowY<51&&rowY%17<16){
                guide.select((idx-4)*3+(int)(rowY/17));return true;
            }
            if(mouseX>=sideX&&mouseX<=sideX+sideW-8&&mouseY>=sideY+184&&mouseY<=sideY+212
                &&d.connected&&d.regionAvailable[idx]&&!d.travelCooling&&!selectedRegion.equals(d.region)){
                JspClient.travelRegion(selectedRegion);return true;
            }
            if(mouseX>=sideX&&mouseX<=sideX+sideW-8&&mouseY>=sideY+218&&mouseY<=sideY+246&&d.connected){
                JspClient.openDungeonMenu();return true;
            }
        }
        if(page==3&&button==0&&JspClient.contracts!=null&&JspClient.DATA.connected){
            double mx=mouseX-x-40,my=mouseY-y-108;
            for(int i=0;i<3;i++){
                int row=137+i*73;
                if(mx>=570&&mx<708&&my>=row&&my<row+28&&JspClient.DATA.regionAvailable[i+4]&&JspClient.guide.site(i+9)!=null){
                    if(JspClient.guide.pin()!=i+9)JspClient.guide.select(i+9);
                    selectedRegion=AREAS[i+3];
                    page=2;
                    return true;
                }
            }
        }
        if(page==4){
            int sx=x+40,sy=y+108,sw=w-80,bx=sx+sw-104;
            if(mouseX>=sx+sw-150&&mouseX<sx+sw-16&&mouseY>=sy+13&&mouseY<sy+38){
                JspClient.HUD.showEffects=!JspClient.HUD.showEffects;
                JspClient.HUD.save();
                return true;
            }
            if(mouseY>=sy+60&&mouseY<=sy+85){
                if(mouseX>=bx&&mouseX<bx+38){JspClient.HUD.scale=Math.max(.75f,JspClient.HUD.scale-.05f);JspClient.HUD.save();return true;}
                if(mouseX>=bx+68&&mouseX<bx+106){JspClient.HUD.scale=Math.min(1.4f,JspClient.HUD.scale+.05f);JspClient.HUD.save();return true;}
            }
            if(mouseX>=bx&&mouseX<bx+106){
                int index=(int)Math.floor((mouseY-(sy+97))/28);
                if(index>=0&&index<9&&mouseY<sy+97+index*28+25){
                    RpgHudConfig cfg=JspClient.HUD;
                    switch(index){case 0->cfg.showIdentity=!cfg.showIdentity;case 1->cfg.showMap=!cfg.showMap;case 2->cfg.showQuest=!cfg.showQuest;case 3->cfg.showVitals=!cfg.showVitals;case 4->cfg.statusBottom=!cfg.statusBottom;case 5->cfg.mapBottom=!cfg.mapBottom;case 6->cfg.questLeft=!cfg.questLeft;case 7->cfg.showSkills=!cfg.showSkills;case 8->cfg.showCombat=!cfg.showCombat;}
                    cfg.save();return true;
                }
            }
        }
        return super.mouseClicked(mouseX,mouseY,button);
    }
    @Override public boolean charTyped(char chr,int modifiers){
        if(page==1&&inventoryMode&&searchFocused&&!Character.isISOControl(chr)&&inventorySearch.length()<28){
            inventorySearch+=chr;return true;
        }
        return super.charTyped(chr,modifiers);
    }
    @Override public boolean keyPressed(int keyCode,int scanCode,int modifiers){
        if(page==1&&inventoryMode&&searchFocused){
            if(keyCode==GLFW.GLFW_KEY_BACKSPACE&&!inventorySearch.isEmpty()){
                inventorySearch=inventorySearch.substring(0,inventorySearch.length()-1);return true;
            }
            if(keyCode==GLFW.GLFW_KEY_ESCAPE){searchFocused=false;return true;}
        }
        return super.keyPressed(keyCode,scanCode,modifiers);
    }
}

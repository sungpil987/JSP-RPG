package kr.jsp.rpg.client;

import kr.jsp.rpg.UiProtocol;
import java.util.Arrays;
import java.util.Base64;
import static java.nio.charset.StandardCharsets.UTF_8;

public final class UiProtocolCheck {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    private static String read(byte[] packet) {
        int n = 0, pos = 0;
        do {
            n |= (packet[pos] & 127) << (7 * pos);
        } while (packet[pos++] < 0);
        check(pos + n == packet.length);
        return new String(packet, pos, n, UTF_8);
    }

    private static String encode(String s) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(UTF_8));
    }

    public static void main(String[] args) {
        check(UiProtocol.request(new byte[]{5,'S','Y','N','C','7'}).equals("SYNC7"));
        for (String cmd : new String[]{"SYNC","SYNC3","LOCK|35","TRAVEL|volcano","EQUIP|0","UNEQUIP|7","DUNGEON"})
            check(cmd.equals(UiProtocol.request(UiProtocol.frame(cmd))));
        for (byte[] bad : new byte[][]{{},{0},{1,0},{1,65,66},{2,65},{1,-1},new byte[66]})
            check(UiProtocol.request(bad).isEmpty());
        for (int n : new int[]{0,127,128,16383,16384,32763}) {
            String s = "A".repeat(n);
            check(read(UiProtocol.frame(s)).equals(s));
        }
        check(UiProtocol.frame("A".repeat(32764)) == null);
        RpgData ammoData = new RpgData();
        ammoData.accept("AMMO|15");
        check(ammoData.ammo == 15);
        ammoData.accept("AMMO|-1");
        check(ammoData.ammo == -1);
        for (int version = 1; version <= 7; version++) {
            String[] f = new String[new int[]{0,18,31,80,116,116,125,128}[version]];
            Arrays.fill(f,"0");
            f[0] = version == 1 ? "SYNC" : "SYNC" + version;
            f[7] = "전사";
            f[9] = "volcano";
            f[16] = "침묵하는 숲";
            if (version >= 3) {
                Arrays.fill(f,31,67,"");
                f[66] = encode("서리 반지");
                int count = version >= 6 ? 7 : 4;
                f[67 + count*2 - 1] = "1";
                f[67 + count*3 - 1] = "22";
                f[67 + count*3] = "1";
                if (version >= 4) {
                    int start = 68 + count*3;
                    Arrays.fill(f,start,start+36,"");
                    f[start+35] = encode("반지~4~2~15~8~3~1~전사" + (version >= 5 ? "~1" : ""));
                }
            }
            if (version == 7) {f[125]="달 반지";f[126]="목걸이";f[127]="별 망토";}
            RpgData data = new RpgData();
            data.accept(read(UiProtocol.frame(String.join("|",f))));
            check(data.connected && data.questTitle.equals("침묵하는 숲"));
            if (version >= 3) {
                int last = version >= 6 ? 6 : 3;
                check(data.regionDiscovered[last] && data.regionLevels[last]==22 && data.travelCooling);
                check(data.inventoryGear[35].equals("서리 반지"));
            }
            if (version >= 4) check(data.inventoryInfo[35].attack()==8 && data.inventoryInfo[35].locked()==(version>=5));
            if (version == 7) {
                check(data.accessories[2].equals("별 망토"));
                RpgData initial=new RpgData();
                initial.receive("AMMO|16");
                check(!initial.connected&&initial.ammo==-1);
                f[7]="궁수";
                String sync=String.join("|",f);
                RpgData active=initial.receive(sync);
                check(active.connected&&active!=initial);
                for(int n:new int[]{16,15,0,2368}){
                    check(active.receive(read(UiProtocol.frame("AMMO|"+n)))==active&&active.ammo==n);
                }
                for(String bad:new String[]{"-2","2369","x","","12|3","999999999999"})
                    check(active.receive("AMMO|"+bad).ammo==2368);
                RpgData refreshed=active.receive(sync);
                check(refreshed!=active&&refreshed.ammo==2368);
                check(refreshed.receive("AMMO|-1").ammo==-1);
                refreshed.receive("AMMO|15");
                f[7]="전사";
                check(refreshed.receive(String.join("|",f)).ammo==-1);
                System.out.println("Ammo dispatch passed: session, refresh, class switch and bounds");
            }
        }
        String entry="눈길 순찰~ACTIVE~4~6~180~70";
        var contracts=ContractJournal.parse(read(UiProtocol.frame("CON1"+("|"+entry).repeat(3))));
        check(contracts!=null&&contracts[0].done()==4&&contracts[0].gold()==180);
        check(ContractJournal.parse("CON1"+("|"+entry.replace("~4~","~7~")).repeat(3))==null);
        check(ContractJournal.parse("CON1|"+entry)==null);
        System.out.println("Contract journal passed: Korean titles, progress, rewards and invalid frames");
        TrailGuide guide=new TrailGuide();
        String nav="NAV1|월광~0~10~64~0|빙정~0~0~64~6|별빛~-"+ "|원격~0".repeat(6);
        check(guide.accept(read(UiProtocol.frame(nav))));
        check(guide.count(0,false)==2&&guide.count(0,true)==0);
        guide.start(0);guide.route(0,64,0);
        check(guide.pin()==1&&guide.target().direction(0,64,0,0).equals("직진"));
        check(guide.target().direction(0,64,0,90).equals("왼쪽"));
        check(guide.target().direction(0,64,1.5,0).equals("도착"));
        check(guide.target().direction(0,58,6,0).equals("위쪽"));
        check(!guide.accept(nav.replace("10","NaN"))&&!guide.accept(nav+"|extra"));
        guide.route(10,64,0);check(guide.pin()==1);
        check(guide.accept(nav.replace("빙정~0","빙정~1")));
        guide.route(0,64,0);check(guide.pin()==0&&guide.target().direction(0,64,0,0).equals("왼쪽"));
        guide.accept(nav.replace("월광~0","월광~1").replace("빙정~0","빙정~1"));
        guide.route(0,64,0);check(guide.group()==-1);
        check(guide.accept("INN1|산장~0~0~64~-42|정원~0|보루~-"));
        guide.select(9);check(guide.group()==0&&guide.target().local()&&guide.count(0,true)==2);
        check(guide.accept(nav)&&guide.pin()==9&&guide.target().name().equals("산장"));
        guide.select(10);check(guide.group()==1&&!guide.target().local());
        check(guide.accept("INN1|산장~0|정원~-|보루~-")&&guide.target()==null);
        check(!guide.accept("INN1|산장~0|정원~-"));
        System.out.println("Lodge navigation passed: independent pins, unavailable and remote sites");
        guide.select(2);check(guide.target()==null);
        guide.select(0);guide.leaveWorld();check(!guide.target().local());
        guide.select(0);check(guide.target()==null);
        guide.start(2);guide.route(0,64,0);check(guide.automatic()&&guide.target()==null);
        guide.clear();check(guide.group()==-1&&guide.site(0)==null);
        System.out.println("Trail guide passed: route, remote world, yaw, arrival, discovery, malformed packets");
        RpgData gearData=new RpgData();
        String snapshot="LOAD1|WARRIOR|10|0|4|0|8|1"+"|0|0|0".repeat(5)+"|3|4|2";
        gearData.acceptLoadout(read(UiProtocol.frame(snapshot)));
        var sword=new RpgData.GearInfo("무기",2,3,5,8,0,5,"WARRIOR",false);
        var helm=new RpgData.GearInfo("투구",2,3,5,0,4,1,"",false);
        var cape=new RpgData.GearInfo("망토",3,1,5,2,3,4,"",true);
        check(gearData.comparison(sword).equals(new RpgData.Stats(4,0,1)));
        check(gearData.comparison(helm).equals(new RpgData.Stats(0,-1,0)));
        check(gearData.comparison(cape).equals(new RpgData.Stats(1,0,2)));
        check(!gearData.canEquip(sword));gearData.level=5;
        check(gearData.canEquip(sword));check(gearData.canEquip(cape));
        check(!gearData.canEquip(new RpgData.GearInfo("무기",2,0,1,1,0,0,"MAGE",false)));
        gearData.inventoryGear[3]="검";gearData.inventoryInfo[3]=sword;
        check(gearData.selectionMatches(3,"검",sword));
        check(!gearData.selectionMatches(3,"검",cape));check(!gearData.selectionMatches(3,"다른 검",sword));
        check(!gearData.selectionMatches(-1,"검",sword));
        gearData.acceptLoadout(snapshot.replace("10","-1"));
        gearData.acceptLoadout(snapshot+"|0");
        check(gearData.comparison(sword).attack()==4);
        System.out.println("Loadout comparisons passed: weapon, helmet, cape, upgrades and invalid frames");
        for(int i=0;i<4;i++){
            String cmd="CAST|"+i;
            check(UiProtocol.skillSlot(UiProtocol.request(UiProtocol.frame(cmd)))==i);
        }
        for(String bad : new String[]{"CAST|4","CAST|-1","CAST|","CAST|00","CAST|A","LOCK|1"})
            check(UiProtocol.skillSlot(bad)==-1);
        String skills="SK1|15|9|1|15|3000|1250|30|8000|0|12|4000|0|60|45000|0";
        SkillBar bar=SkillBar.parse(read(UiProtocol.frame(skills)),1000);
        check(bar!=null && bar.left(0,1200)==1050 && bar.left(0,2250)==0);
        check(bar.fresh(5999) && !bar.fresh(6000));
        check(bar.restriction(0).isEmpty() && bar.restriction(1).equals("마나 부족"));
        check(bar.restriction(3).equals("Lv.10"));
        SkillBar unarmed=SkillBar.parse(skills.replace("|9|1|","|10|0|"),1000);
        check(unarmed.restriction(0).equals("무기 필요") && unarmed.restriction(2).isEmpty());
        check(SkillBar.parse(skills.replace("1250","3001"),1000)==null);
        check(SkillBar.parse(skills.replace("1250","-1"),1000)==null);
        check(SkillBar.parse(skills+"|0",1000)==null);
        check(EffectTiming.label(-1).equals("∞")&&EffectTiming.label(1).equals("1s"));
        check(EffectTiming.label(1200).equals("1:00")&&EffectTiming.label(72000).equals("1h0m"));
        check(EffectTiming.priority(true,1200)<EffectTiming.priority(false,100));
        check(EffectTiming.urgent(100)&&!EffectTiming.urgent(101)&&!EffectTiming.urgent(-1));
        System.out.println("Effect timing passed: expiry threshold, debuff priority and durations");
        String offer="FORGE1|11|"+java.util.UUID.randomUUID()+"|0|0|0|0|6|5|22|6|5|200|6|4||";
        ForgeQuote quote=ForgeQuote.parse(read(UiProtocol.frame(offer)));
        check(quote!=null&&quote.id()==11&&quote.stock()[4]==6&&quote.gold()==200&&quote.error().isEmpty());
        check(ForgeQuote.parse(offer.replace("|11|","|12|"))==null);
        check(ForgeQuote.parse(offer.replace("|200|","|-200|"))==null);
        check(ForgeQuote.parse(offer+"|0")==null);
        String weapon=offer.replace("|11|","|14|").replace("|200|6|4||","|420|0|9|||14|1024|태양핵의 장궁|ARCHER");
        ForgeQuote bow=ForgeQuote.parse(read(UiProtocol.frame(weapon)));
        check(bow!=null&&bow.attack()==14&&bow.model()==1024&&bow.job().equals("ARCHER"));
        check(ForgeQuote.parse(weapon.replace("ARCHER","MAGE"))==null);
        check(ForgeQuote.parse(weapon.replace("1024","1023"))==null);
        check(ForgeQuote.parse(weapon.replace("|14|1024","|0|1024"))==null);
        String compare=weapon.replace("FORGE1","FORGE2")+"|20|0|7|400";
        ForgeQuote diff=ForgeQuote.parse(read(UiProtocol.frame(compare)));
        check(diff.attackDelta()==-6&&diff.defenseDelta()==0&&diff.critDelta()==2&&diff.missingGold()==20);
        ForgeQuote boots=ForgeQuote.parse(offer.replace("FORGE1","FORGE2")+"|0|8|4|300");
        check(boots.defenseDelta()==-2&&boots.critDelta()==0&&boots.missingGold()==0);
        check(boots.missing(0)==0&&boots.missing(1)==0);
        check(ForgeQuote.parse(compare+"|0")==null);
        check(ForgeQuote.parse(compare.replace("|400","|-1"))==null);
        check(ForgeQuote.parse(compare.replace("FORGE2","FORGE1"))==null);
        System.out.println("Forge preview comparison: matched armor, weapon and cost deltas");
        System.out.println("Forge preview validated: stocks, stats and malformed packets");
        CombatPanel panel=new CombatPanel();
        panel.accept(read(UiProtocol.frame("TARGET1|4|80|100|8|1|숲의 군주")),100);
        check(panel.target(100).boss()&&panel.target(100).name().equals("숲의 군주"));
        panel.accept("TARGET1|4|50|100|7|1|숲의 군주",300);
        check(panel.trail(300)==80&&panel.trail(525)==65&&panel.trail(750)==50);
        panel.accept("TARGET1|5|12|20|3|0|묘목",800);
        panel.accept("TARGET1|5|NaN|20|3|0|묘목",900);
        check(panel.trail(900)==12&&panel.target(1450)==null);
        panel.accept("TARGET1|5|10|20|3|0|묘목",1500);
        panel.accept("TARGET1",1501);
        check(panel.target(1501)==null);
        panel.accept("HIT1|O|3.5|2|1",1600);
        panel.accept("HIT1|I|<0.1|1|0",1900);
        panel.accept("HIT1|O|4.0|1|3",2000);
        check(panel.hit(true,2000).criticals()==1&&panel.hit(true,2000).count()==2);
        check(panel.hit(true,2900)==null&&panel.hit(false,2900).amount().equals("<0.1"));
        check(panel.summary(true,2900).amount().equals("3.5"));
        check(panel.summary(false,2900).amount().equals("<0.1"));
        panel.accept("HIT1|O|0.7|1|1",3000);
        panel.accept("HIT1|I|5.1|1|1",3200);
        check(panel.hit(false,3200).criticals()==1);
        check(panel.summary(true,3200).amount().equals("4.2"));
        check(panel.summary(true,3200).hits()==3&&panel.summary(true,3200).crits()==2);
        check(panel.summary(false,3200).amount().equals("5.1+"));
        check(panel.summary(true,4600).amount().equals("0.7"));
        check(panel.summary(false,4900).amount().equals("5.1"));
        check(CombatPanel.hitColor(false,1)==0xFFFFCE61);
        check(CombatPanel.hitColor(false,0)==0xFFFF8A86);
        check(CombatPanel.hitColor(true,0)==0xFFA3E2D0);
        check(panel.summary(true,6000)==null);
        check(CombatPanel.danger(5,20)&&!CombatPanel.danger(6,20)&&!CombatPanel.danger(0,20));
        check(!CombatPanel.danger(Integer.MAX_VALUE,Integer.MAX_VALUE));
        panel.clear();
        check(panel.summary(false,6100)==null);
        System.out.println("HUD windows passed: sums, criticals, tiny hits, expiry, reset and low HP");
        check(panel.hit(false,2900)==null);
        System.out.println("Combat panel passed: trail, target swap, clear, packet validation and independent hits");
        System.out.println("Combat quickbar passed: four keys, cooldown, mana, weapon, level and expiry");
        System.out.println("UI protocol passed: framing, commands, malformed packets, Korean SYNC1-7, gear and regions");
    }
}

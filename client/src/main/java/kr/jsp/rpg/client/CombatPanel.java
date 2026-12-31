package kr.jsp.rpg.client;

/** Client-thread state. Incoming and outgoing bursts expire independently. */
final class CombatPanel {
    record Target(int id,double hp,double max,int distance,boolean boss,String name,long time){}
    record Hit(String amount,int count,int criticals,long time){}
    record Summary(String amount,long hits,long crits){}
    private static final class Window {
        private final java.util.ArrayDeque<Hit> events=new java.util.ArrayDeque<>();
        private Summary cached;
        void clear(){events.clear();cached=null;}
        void add(Hit hit){
            if(events.size()>=128)events.removeFirst();
            events.addLast(hit);
            cached=null;
        }
        Summary read(long now){
            while(!events.isEmpty()&&now-events.peekFirst().time()>=3000){
                events.removeFirst();
                cached=null;
            }
            if(events.isEmpty())return null;
            if(cached==null){
                long tenths=0,hits=0,crits=0;
                boolean small=false;
                for(Hit h:events){
                    if(h.amount().startsWith("<"))small=true;
                    else tenths+=Long.parseLong(h.amount().replace(".",""));
                    hits+=h.count();
                    crits+=h.criticals();
                }
                String total=tenths==0&&small?(events.size()==1?"<0.1":"미량"):
                    tenths/10+"."+tenths%10+(small?"+":"");
                cached=new Summary(total,hits,crits);
            }
            return cached;
        }
    }
    private final Window outgoingWindow=new Window(),incomingWindow=new Window();
    Summary summary(boolean outgoing,long now){return (outgoing?outgoingWindow:incomingWindow).read(now);}
    static int hitColor(boolean outgoing,long criticals){\n        return criticals>0?0xFFFFCE61:(outgoing?0xFFA3E2D0:0xFFFF8A86);\n    }\n\n    static boolean danger(int hp,int max){return hp>0&&max>0&&4L*hp<=max;}
    private Target current;
    private Hit dealt,taken;
    private double previous;
    private long changed;

    void clear(){current=null;dealt=taken=null;outgoingWindow.clear();incomingWindow.clear();}

    Target target(long now){return current!=null&&now-current.time()<650?current:null;}
    Hit hit(boolean outgoing,long now){
        Hit h=outgoing?dealt:taken;
        return h!=null&&now-h.time()<1300?h:null;
    }
    double trail(long now){
        if(target(now)==null)return 0;
        double fade=Math.max(0,1-(now-changed)/450.0);
        return current.hp()+Math.max(0,previous-current.hp())*fade;
    }

    void accept(String message,long now){
        if(message.equals("TARGET1")){current=null;return;}
        String[] f=message.split("\\|",-1);
        try{
            if(f.length==7&&f[0].equals("TARGET1")){
                int id=Integer.parseInt(f[1]),distance=Integer.parseInt(f[4]);
                double hp=Double.parseDouble(f[2]),max=Double.parseDouble(f[3]);
                if(!Double.isFinite(hp)||!Double.isFinite(max)||hp<=0||max<hp||distance<0
                        ||!(f[5].equals("0")||f[5].equals("1"))||f[6].isBlank()||f[6].length()>96)return;
                if(target(now)==null||current.id()!=id||current.max()!=max){
                    previous=hp;
                    changed=now;
                }else if(current.hp()!=hp){
                    previous=hp<current.hp()?trail(now):hp;
                    changed=now;
                }
                current=new Target(id,hp,max,distance,f[5].equals("1"),f[6],now);
            }else if(f.length==5&&f[0].equals("HIT1")){
                int count=Integer.parseInt(f[3]),crits=Integer.parseInt(f[4]);
                if(count<1||crits<0||crits>count||!(f[2].equals("<0.1")||f[2].matches("[0-9]{1,12}[.][0-9]")))return;
                Hit hit=new Hit(f[2],count,crits,now);
                if(f[1].equals("O")){dealt=hit;outgoingWindow.add(hit);}
                if(f[1].equals("I")){taken=hit;incomingWindow.add(hit);}
            }
        }catch(NumberFormatException ignored){}
    }
}

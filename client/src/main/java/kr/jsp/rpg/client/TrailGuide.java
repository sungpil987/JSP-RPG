package kr.jsp.rpg.client;

/** A session-only route. The server alone records discovery and grants rewards. */
final class TrailGuide {
    record Site(String name,boolean found,boolean local,double x,double y,double z){
        double distance(double px,double py,double pz){
            return Math.hypot(Math.hypot(x-px,z-pz),y-py);
        }
        String direction(double px,double py,double pz,float yaw){
            double dx=x-px,dz=z-pz;
            if(distance(px,py,pz)<=4.5)return "도착";
            if(Math.hypot(dx,dz)<3)return y>py?"위쪽":"아래쪽";
            double turn=Math.toDegrees(Math.atan2(-dx,dz))-yaw;
            return switch(Math.floorMod(Math.round(turn/45),8)){
                case 0->"직진";case 1->"우전방";case 2->"오른쪽";case 3->"우후방";
                case 4->"뒤쪽";case 5->"좌후방";case 6->"왼쪽";default->"좌전방";
            };
        }
    }
    private Site[] sites=new Site[12];
    private int group=-1,pin=-1;
    private boolean auto;
    int pin(){return pin;}
    int group(){return group;}
    boolean automatic(){return auto;}
    Site site(int i){return i>=0&&i<12?sites[i]:null;}
    Site target(){return site(pin);}
    int count(int g,boolean onlyFound){
        int n=0;
        for(int i=g*3;i<g*3+3;i++)if(site(i)!=null&&(!onlyFound||site(i).found))n++;
        return n;
    }
    void stop(){group=pin=-1;auto=false;}
    void clear(){stop();sites=new Site[12];}
    void leaveWorld(){
        for(int i=0;i<12;i++)if(sites[i]!=null)sites[i]=new Site(sites[i].name,sites[i].found,false,0,0,0);
    }
    void select(int i){
        if(site(i)==null)return;
        if(!auto&&pin==i){stop();return;}
        auto=false;group=i>=9?i-9:i/3;pin=i;
    }
    void start(int g){
        if(g<0||g>2||count(g,false)==count(g,true))return;
        stop();group=g;auto=true;
    }
    void route(double x,double y,double z){
        if(!auto||target()!=null&&!target().found)return;
        pin=-1;
        double best=Double.POSITIVE_INFINITY;
        for(int i=group*3;i<group*3+3;i++){
            Site s=site(i);
            if(s==null||s.found||!s.local)continue;
            double d=s.distance(x,y,z);
            if(d<best){best=d;pin=i;}
        }
        if(count(group,false)==count(group,true))stop();
    }
    private static double coordinate(String s){
        double v=Double.parseDouble(s);
        if(!Double.isFinite(v)||Math.abs(v)>30000000)throw new IllegalArgumentException();
        return v;
    }
    boolean accept(String payload){
        String[] fields=payload.split("\\|",-1);
        boolean inn=fields[0].equals("INN1");
        if(inn?fields.length!=4:fields.length!=10||!fields[0].equals("NAV1"))return false;
        Site[] next=sites.clone();
        int offset=inn?9:0;
        java.util.Arrays.fill(next,offset,offset+fields.length-1,null);
        try{
            for(int i=0;i<fields.length-1;i++){
                String[] f=fields[i+1].split("~",-1);
                if((f.length!=2&&f.length!=5)||f[0].isBlank()||f[0].length()>32)return false;
                if(f[1].equals("-")&&f.length==2)continue;
                if(!f[1].equals("0")&&!f[1].equals("1"))return false;
                boolean local=f.length==5;
                next[offset+i]=new Site(f[0],f[1].equals("1"),local,local?coordinate(f[2]):0,
                    local?coordinate(f[3]):0,local?coordinate(f[4]):0);
            }
        }catch(IllegalArgumentException bad){return false;}
        sites=next;
        if(!auto&&target()==null)stop();
        return true;
    }
}

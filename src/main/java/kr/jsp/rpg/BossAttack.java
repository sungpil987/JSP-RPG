package kr.jsp.rpg;

/** One cast. All coordinates are relative to the position frozen at the warning. */
record BossAttack(double inner,double outer,double damage,int warningTicks,boolean phaseTwo,Shape shape) {
    enum Shape {
        DISK("지면 강타","원 밖으로 이동"),
        RING("충격파","안쪽 안전 지대 또는 바깥으로"),
        CROSS("봉인의 십자","십자 사이 빈 모서리로"),
        ROOTS("가시뿌리","세 뿌리 원 밖으로"),
        FIRE("화염 장벽","불길 사이 빈 통로로");

        final String name, hint;
        Shape(String name,String hint){this.name=name;this.hint=hint;}
    }

    static BossAttack plan(String theme,boolean hard,boolean phaseTwo,boolean followup,int cycle){
        double damage=phaseTwo?(hard?18:14):(hard?14:10);
        if(!followup && Math.floorMod(cycle,4)==0){
            Shape shape=switch(theme){
                case "grove" -> Shape.ROOTS;
                case "ember" -> Shape.FIRE;
                default -> Shape.CROSS;
            };
            double width=switch(shape){
                case ROOTS -> 1.65;
                case FIRE -> .75;
                default -> 1.1;
            };
            width+=(hard?.15:0)+(phaseTwo?.15:0);
            return new BossAttack(width,5.5,damage,hard?35:40,phaseTwo,shape);
        }
        boolean ring=!followup&&Math.floorMod(cycle,2)==1&&("grove".equals(theme)||"ember".equals(theme));
        double outer=phaseTwo?(hard?4.6:4.0):(hard?3.8:3.2);
        double inner=ring?(phaseTwo?1.7:1.9):0;
        if(ring)outer+=1;
        return new BossAttack(inner,outer,damage,followup?20:ring?40:30,phaseTwo,ring?Shape.RING:Shape.DISK);
    }
    boolean ring(){return shape==Shape.RING;}
    boolean signature(){return shape!=Shape.DISK&&!ring();}
    boolean hits(double dx,double dy,double dz){
        if(Math.abs(dy)>=2.5)return false;
        double x=Math.abs(dx),z=Math.abs(dz);
        if(x>outer||z>outer)return false;
        return switch(shape){
            case CROSS -> Math.min(x,z)<=inner;
            case FIRE -> Math.min(x,Math.abs(x-3.5))<=inner;
            case ROOTS -> {
                double nearest=Math.min(x,Math.abs(x-3.5));
                yield nearest*nearest+z*z<=inner*inner;
            }
            case DISK -> x*x+z*z<=outer*outer;
            case RING -> x*x+z*z<=outer*outer&&x*x+z*z>=inner*inner;
        };
    }
    String name(){return shape.name;}
    String hint(){return shape.hint;}
}

package kr.jsp.rpg;

import org.bukkit.entity.Player;

/** Only stable medal and species IDs are saved. Kill counts remain in the bestiary. */
record JournalHunt(JournalMedal medal, int species) {
    static JournalHunt resolve(String key,String preferred,int[] kills){
        JournalMedal medal=JournalMedal.fromKey(key);
        if(medal==null)return null;
        int start=Bestiary.IDS.indexOf(preferred);
        if(start<medal.start()||start>=medal.end())start=medal.start();
        int size=medal.end()-medal.start();
        for(int i=0;i<size;i++){
            int index=medal.start()+(start-medal.start()+i)%size;
            if(kills[index]<medal.goal())return new JournalHunt(medal,index);
        }
        return new JournalHunt(medal,-1);
    }

    boolean done(){return species<0;}
    String label(){return done()?"보상 수령 가능":Bestiary.LABELS.get(species);}
    String destination(){
        if(done())return "";
        return switch(Bestiary.IDS.get(species)){
            case "sprout","crab" -> "woods";
            case "hornbeast" -> "ruins";
            case "treant","forest_lord" -> "abyss";
            case "frost","guardian_frost" -> "frost";
            case "dunes","guardian_dunes" -> "dunes";
            case "volcano","volcano_lord","guardian_volcano" -> "volcano";
            default -> Bestiary.IDS.get(species).split("_")[0];
        };
    }
    String line(int[] kills){
        return done()?medal.title()+" · 보상 수령 가능":label()+" · "+kills[species]+"/"+medal.goal();
    }
    double fraction(int[] kills){
        int total=0;
        for(int i=medal.start();i<medal.end();i++)total+=Math.min(kills[i],medal.goal());
        return (double)total/((medal.end()-medal.start())*medal.goal());
    }
    JournalHunt next(int[] kills){
        if(done())return this;
        int index=species+1==medal.end()?medal.start():species+1;
        return resolve(medal.key(),Bestiary.IDS.get(index),kills);
    }

    private static String path(RpgPlugin p,Player a){return p.playerPath(a)+".bestiary.hunt.";}
    static JournalHunt read(RpgPlugin p,Player a,int[] kills){
        String base=path(p,a);
        String key=p.getConfig().getString(base+"medal","");
        if(key.isEmpty())return null;
        return resolve(key,p.getConfig().getString(base+"species",""),kills);
    }
    static boolean enabled(RpgPlugin p,Player a){return p.getConfig().isString(path(p,a)+"medal");}
    static void save(RpgPlugin p,Player a,JournalHunt hunt){
        String base=path(p,a);
        p.getConfig().set(base+"medal",hunt==null?null:hunt.medal.key());
        p.getConfig().set(base+"species",hunt==null||hunt.done()?null:Bestiary.IDS.get(hunt.species));
        p.changed();
    }
}

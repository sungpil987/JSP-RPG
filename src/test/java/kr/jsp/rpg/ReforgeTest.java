package kr.jsp.rpg;

import org.junit.Test;
import static org.junit.Assert.*;

public class ReforgeTest {
    @Test public void everyCandidateIsUniqueAndReachable(){
        for(int stat=0;stat<3;stat++)for(int base=stat==2?0:1;base<=32;base++){
            var first=new Reforge(stat,base,base);
            for(int at=first.low();at<=first.high();at++){
                var q=new Reforge(stat,base,at);
                var seen=new java.util.HashSet<Integer>();
                int improvements=0;
                for(int i=0;i<q.choices();i++){
                    int v=q.result(i);
                    assertTrue(q.accepts(v));
                    assertTrue(seen.add(v));
                    if(v>at)improvements++;
                    var next=new Reforge(stat,base,v);
                    assertEquals(first.high(),next.high());
                    assertEquals(first.low(),next.low());
                }
                assertEquals(q.better(),improvements);
                assertEquals(q.high()-q.low(),seen.size());
            }
        }
    }
    @Test public void noMissingAttackOrDefense(){
        assertThrows(IllegalArgumentException.class,()->new Reforge(0,0,0));
        assertThrows(IllegalArgumentException.class,()->new Reforge(1,0,0));
        assertEquals(1,new Reforge(0,1,1).low());
        assertEquals(0,new Reforge(2,0,0).low());
    }
    @Test public void capAndBadData(){
        assertEquals(0,new Reforge(2,4,7).better());
        assertThrows(IllegalArgumentException.class,()->new Reforge(2,4,8));
        assertThrows(IllegalArgumentException.class,()->new Reforge(3,4,4));
        assertThrows(IllegalArgumentException.class,()->new Reforge(0,4,4).result(4));
    }
}

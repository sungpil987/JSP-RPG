package kr.jsp.rpg;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class JournalMedalTest {
    @Test public void oneMissingSpeciesBlocksItsGroupAndFullCollection(){
        var keys=new HashSet<String>();
        for(int slot=-1;slot<=54;slot++){
            var medal=JournalMedal.at(slot);
            if(medal==null)continue;
            assertTrue(keys.add(medal.key()));
            assertTrue(medal.shards()>0 && medal.gold()>0);
            int[] kills=new int[24];
            Arrays.fill(kills,medal.goal());
            assertTrue(medal.eligible(kills));
            for(int i=0;i<kills.length;i++){
                kills[i]--;
                assertEquals(i<medal.start()||i>=medal.end(),medal.eligible(kills));
                kills[i]++;
            }
        }
        assertEquals(21,keys.size());
        assertEquals(24,Bestiary.LABELS.size());
        assertEquals("crypt.1",JournalMedal.at(13).key());
        assertEquals("all.15",JournalMedal.at(34).key());
        assertNull(JournalMedal.at(40));
    }
}

package kr.jsp.rpg;

import org.junit.Test;
import static org.junit.Assert.*;

public class JournalHuntTest {
    @Test public void everyMedalRotatesOnlyThroughIncompleteSpecies(){
        for(int slot=10;slot<=34;slot++){
            var medal=JournalMedal.at(slot);
            if(medal==null)continue;
            int[] kills=new int[24];
            var hunt=JournalHunt.resolve(medal.key(),"unknown",kills);
            assertEquals(medal.start(),hunt.species());
            assertEquals(0,hunt.fraction(kills),0);
            for(int i=medal.start();i<medal.end();i++){
                assertEquals(i,hunt.species());
                assertFalse(hunt.destination().isBlank());
                assertEquals(i+1==medal.end()?i:i+1,hunt.next(kills).species());
                kills[i]=Integer.MAX_VALUE;
                hunt=JournalHunt.resolve(medal.key(),Bestiary.IDS.get(i),kills);
            }
            assertTrue(hunt.done());
            assertEquals(1,hunt.fraction(kills),0);
        }
    }
    @Test public void wrapsWithoutLosingThePreferredTarget(){
        int[] kills=new int[24];
        kills[17]=4;
        var hunt=JournalHunt.resolve("grove.5","grove_3",kills);
        assertEquals(19,hunt.species());
        assertEquals(16,hunt.next(kills).species());
        assertEquals("grove",hunt.destination());
        assertEquals(.2,hunt.fraction(kills),.0001);
        assertNull(JournalHunt.resolve("invalid","",kills));
    }
}

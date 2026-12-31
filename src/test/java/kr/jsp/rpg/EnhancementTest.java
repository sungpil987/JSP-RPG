package kr.jsp.rpg;

import org.junit.Test;
import static org.junit.Assert.*;

public class EnhancementTest {
    @Test public void originalPricesAndOdds() {
        for (int level=0; level<10; level++) {
            var q=new Enhancement(level,0);
            assertEquals(30+level*20,q.gold());
            assertEquals(2+level,q.shards());
            assertEquals(Math.max(40,100-level*7),q.chance());
        }
    }

    @Test public void worstRollAlwaysFinishesWithinBudget() {
        for (int level=0; level<10; level++) {
            var start=new Enhancement(level,0);
            assertTrue(start.attemptsLeft()<=5);
            for (int misses=0; misses<start.attemptsLeft(); misses++) {
                var q=new Enhancement(level,misses);
                assertEquals(start.attemptsLeft()-misses,q.attemptsLeft());
                assertEquals(q.attemptsLeft()==1,q.succeeds(99));
                assertTrue(q.succeeds(q.chance()-1));
                if(q.chance()<100) assertFalse(q.succeeds(q.chance()));
            }
        }
    }

    @Test public void safeBounds() {
        assertEquals(40,new Enhancement(9,-1).chance());
        assertEquals(100,new Enhancement(9,Integer.MAX_VALUE).chance());
        assertThrows(IllegalArgumentException.class,()->new Enhancement(10,0));
        assertThrows(IllegalArgumentException.class,()->new Enhancement(-1,0));
    }
}

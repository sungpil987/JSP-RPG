package kr.jsp.rpg;

import org.junit.Test;
import static org.junit.Assert.*;

public class CombatFeedTest {
    @Test public void clientSnapshotsReuseTheDisplayedBurst() {
        var feed = new CombatFeed();
        feed.hit(1,1.25,true,true);
        feed.hit(2,2.25,true,false);
        feed.hit(3,.01,false,true);
        assertEquals("HIT1|O|3.5|2|1",feed.snapshot(true));
        assertEquals("HIT1|I|<0.1|1|0",feed.snapshot(false));
    }

    @Test public void retaliationKeepsBothNumbersWithIndependentExpiry() {
        var feed = new CombatFeed();
        feed.hit(0,12,true,true);
        String both = feed.hit(400,3,false,false);
        assertTrue(both.contains("준 피해 12.0"));
        assertTrue(both.contains("받은 피해 3.0"));
        assertEquals("§c♥ 받은 피해 3.0",feed.render(1300));
        assertEquals("",feed.render(1700));
    }

    @Test public void piercingSumsFinalAmountsAndCountsOnlyActualCrits() {
        var feed = new CombatFeed();
        feed.hit(1,1.25,true,true);
        String summary = feed.hit(1,2.25,true,false);
        assertEquals("§e⚔ 준 피해 3.5 §f2회 §6✦ 치명타 1",summary);
        assertEquals("§e⚔ 준 피해 2.0",feed.hit(252,2,true,false));
    }

    @Test public void sustainedDamageStartsFreshEverySecond() {
        var feed = new CombatFeed();
        for(int t=0;t<1000;t+=200) feed.hit(t,1,false,false);
        assertTrue(feed.render(999).contains("5회"));
        assertEquals("§c♥ 받은 피해 1.0",feed.hit(1000,1,false,false));
    }

    @Test public void rejectsInvalidDamageAndPreservesTinyHits() {
        var feed = new CombatFeed();
        for(double n : new double[]{0,-1,Double.NaN,Double.POSITIVE_INFINITY})
            assertEquals("",feed.hit(0,n,true,true));
        assertEquals("§e⚔ 준 피해 <0.1",feed.hit(100,.01,true,false));
    }
}

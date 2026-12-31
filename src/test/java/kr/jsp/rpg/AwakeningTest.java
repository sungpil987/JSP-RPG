package kr.jsp.rpg;

import org.junit.Test;
import static org.junit.Assert.*;

public class AwakeningTest {
    @Test public void allBranchesHaveDistinctBoundedBonuses() {
        var effects=new java.util.HashSet<Awakening>();
        for(int job=0;job<8;job++){
            assertNull(Awakening.of(job,0));
            assertNull(Awakening.of(job,3));
            for(int branch=1;branch<=2;branch++){
                Awakening a=Awakening.of(job,branch);
                assertTrue(effects.add(a));
                assertTrue(a.mana>=0 && a.mana<TalentProfile.cost(job,branch,1));
                assertTrue(a.health>=0 && a.health<=3);
                assertEquals(a.buff==Awakening.Buff.NONE,a.seconds==0);
                assertEquals(a.buff==Awakening.Buff.NONE,a.strength==0);
                long[] ready={3000,8000,4000,45000};
                assertEquals(Math.min(100,95+a.mana),a.applyResources(ready,95,100));
                assertEquals(a.reset==Awakening.Reset.PRIMARY?0:3000,ready[0]);
                assertEquals(a.reset==Awakening.Reset.DODGE?0:4000,ready[2]);
                assertEquals(8000,ready[1]);
                assertEquals(45000,ready[3]);
            }
        }
        assertEquals(16,effects.size());
        assertEquals(Awakening.BLADE,Awakening.of(0,1));
        assertTrue(Awakening.of(0,2).targetsEnemies());
        assertFalse(Awakening.of(7,2).targetsEnemies());
    }
}

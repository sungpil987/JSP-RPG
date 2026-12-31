package kr.jsp.rpg;

import org.junit.Test;
import static org.junit.Assert.*;

public class TalentProfileTest {
    @Test public void allSixteenBranchesHaveOneSpecialty(){
        int[] normal={15,30,12,60};
        for(int job=0;job<8;job++){
            int focused=TalentProfile.focus(job,1);
            assertNotEquals(2,focused);
            int discount=TalentProfile.focus(job,2);
            for(int slot=0;slot<4;slot++){
                assertEquals(normal[slot],TalentProfile.cost(job,0,slot));
                assertEquals(normal[slot],TalentProfile.cost(job,1,slot));
                assertEquals(slot==discount?(normal[slot]*4+4)/5:normal[slot],TalentProfile.cost(job,2,slot));
                assertEquals(1.6,TalentProfile.damage(job,2,slot,5),1e-9);
                assertEquals(1.6+(slot==2?0:.15)+(slot==focused?.15:0),TalentProfile.damage(job,1,slot,5),1e-9);
            }
        }
    }
    @Test public void ranksAndCooldownsStayBounded(){
        assertEquals(1,TalentProfile.damage(0,0,0,-1),1e-9);
        assertEquals(1.6,TalentProfile.damage(0,0,0,Integer.MAX_VALUE),1e-9);
        assertEquals(3000,TalentProfile.cooldown(0));
        assertEquals(8000,TalentProfile.cooldown(1));
        assertEquals(4000,TalentProfile.cooldown(2));
        assertEquals(45000,TalentProfile.cooldown(3));
        assertThrows(IllegalArgumentException.class,()->TalentProfile.focus(8,1));
    }
}

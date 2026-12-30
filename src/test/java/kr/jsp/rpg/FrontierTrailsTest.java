package kr.jsp.rpg;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class FrontierTrailsTest {
    @Test public void rewardsAreIndependentOfZoneOrder(){
        int[] counts=new int[3];
        int total=0,gold=0,xp=0;
        for(int zone:new int[]{2,0,0,1,2,1,1,2,0}){
            int local=++counts[zone];
            gold+=FrontierTrails.goldReward(local,++total);
            xp+=FrontierTrails.xpReward(local);
        }
        assertEquals(1020,gold);
        assertEquals(225,xp);
        assertEquals(460,FrontierTrails.goldReward(3,9));
    }
}

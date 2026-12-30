package kr.jsp.rpg;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class FrontierTrailsTest {
    @Test public void telegraphsMatchTheirDamageBoundaries(){
        assertEquals(false,RuinGuardians.inside("dunes",1.99));
        assertEquals(true,RuinGuardians.inside("dunes",2));
        assertEquals(true,RuinGuardians.inside("dunes",5));
        assertEquals(false,RuinGuardians.inside("dunes",5.01));
        assertEquals(true,RuinGuardians.inside("frost",3));
        assertEquals(false,RuinGuardians.inside("frost",3.01));
        assertEquals(true,RuinGuardians.inside("volcano",4));
        assertEquals(false,RuinGuardians.inside("volcano",4.01));
        assertEquals("반지",RuinGuardians.part("frost"));
        assertEquals("목걸이",RuinGuardians.part("dunes"));
        assertEquals("망토",RuinGuardians.part("volcano"));
    }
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

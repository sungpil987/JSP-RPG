package kr.jsp.rpg;

import org.junit.Test;
import static org.junit.Assert.*;

public class BossAttackTest {
    @Test public void allThemesAndPhasesAreBounded(){
        for(String theme:new String[]{"crypt","grove","ember"})for(boolean hard:new boolean[]{false,true})for(boolean phase:new boolean[]{false,true}){
            BossAttack disk=BossAttack.plan(theme,hard,phase,false,0);
            assertFalse(disk.ring());assertEquals(30,disk.warningTicks());
            assertTrue(disk.hits(0,0,0));assertTrue(disk.hits(disk.outer(),0,0));
            assertFalse(disk.hits(disk.outer()+.01,0,0));assertFalse(disk.hits(0,2.5,0));
            BossAttack follow=BossAttack.plan(theme,hard,phase,true,1);
            assertFalse(follow.ring());assertEquals(20,follow.warningTicks());
            BossAttack alternate=BossAttack.plan(theme,hard,phase,false,1);
            assertEquals(!theme.equals("crypt"),alternate.ring());
            if(alternate.ring()){
                assertEquals(40,alternate.warningTicks());
                assertFalse(alternate.hits(0,0,0));
                assertTrue(alternate.hits(alternate.inner(),0,0));
                assertTrue(alternate.hits(alternate.outer(),0,0));
                assertFalse(alternate.hits(alternate.outer()+.01,0,0));
            }
        }
    }
    @Test public void difficultyChangesDamageAndRadius(){
        BossAttack normal=BossAttack.plan("crypt",false,false,false,0);
        BossAttack hard=BossAttack.plan("crypt",true,true,false,0);
        assertEquals(10,normal.damage(),0);assertEquals(18,hard.damage(),0);
        assertTrue(hard.outer()>normal.outer());
    }
}

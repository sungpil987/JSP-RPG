package kr.jsp.rpg;

import org.junit.Test;
import static org.junit.Assert.*;

public class BossAttackTest {
    @Test public void allThemesAndPhasesAreBounded(){
        for(String theme:new String[]{"crypt","grove","ember"})for(boolean hard:new boolean[]{false,true})for(boolean phase:new boolean[]{false,true}){
            BossAttack disk=BossAttack.plan(theme,hard,phase,false,2);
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
        BossAttack normal=BossAttack.plan("crypt",false,false,false,2);
        BossAttack hard=BossAttack.plan("crypt",true,true,false,2);
        assertEquals(10,normal.damage(),0);assertEquals(18,hard.damage(),0);
        assertTrue(hard.outer()>normal.outer());
    }
    @Test public void eachOpenerLeavesAnEscapeEvenAtTheWall(){
        for(String theme:new String[]{"crypt","grove","ember"})
            for(boolean hard:new boolean[]{false,true})for(boolean phase:new boolean[]{false,true}){
                var a=BossAttack.plan(theme,hard,phase,false,0);
                assertTrue(a.signature());
                assertEquals(hard?35:40,a.warningTicks());
                assertEquals(a,BossAttack.plan(theme,hard,phase,false,4));
                assertTrue(a.hits(0,0,0));
                assertFalse(a.hits(0,2.5,0));
                assertFalse(a.hits(0,-2.5,0));
                assertFalse(a.hits(5.51,0,0));
                assertFalse(BossAttack.plan(theme,hard,phase,true,0).signature());
                for(int sign:new int[]{-1,1}){
                    assertEquals(!theme.equals("grove"),a.hits(0,0,sign*3));
                    assertEquals(theme.equals("ember"),a.hits(sign*3.5,0,3));
                    assertTrue(a.hits(sign*3.5,0,0));
                    assertFalse(a.hits(sign*2,0,2));
                    assertFalse(a.hits(sign*2,0,-2));
                }
            }
    }
    @Test public void dangerEdgesMatchTheShape(){
        var cross=BossAttack.plan("crypt",false,false,false,0);
        var roots=BossAttack.plan("grove",false,false,false,0);
        var fire=BossAttack.plan("ember",false,false,false,0);
        assertTrue(cross.hits(4,0,1.1));
        assertFalse(cross.hits(4,0,1.11));
        assertTrue(roots.hits(3.5,0,1.65));
        assertFalse(roots.hits(3.5,0,1.66));
        assertTrue(fire.hits(4.25,0,4));
        assertFalse(fire.hits(4.26,0,4));
    }
}

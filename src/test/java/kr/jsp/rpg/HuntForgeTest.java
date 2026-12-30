package kr.jsp.rpg;

import org.junit.Test;
import static org.junit.Assert.*;

public class HuntForgeTest {
    @Test public void onlyFieldAndGuardianKillsSupplyMaterials(){
        int[] sources=new int[6];
        for(String id:Bestiary.IDS){
            int i=HuntForge.material(id);
            if(i>=0)sources[i]++;
            else assertEquals(0,HuntForge.yieldFor(id));
        }
        assertArrayEquals(new int[]{2,1,2,2,2,3},sources);
        assertEquals(3,HuntForge.yieldFor("forest_lord"));
        assertEquals(3,HuntForge.yieldFor("guardian_frost"));
        assertEquals(1,HuntForge.yieldFor("hornbeast"));
        assertEquals(0,HuntForge.yieldFor("unknown"));
    }
    @Test public void recipesRequireAllCostsAndStorage(){
        assertNull(HuntForge.recipe(-1));
        assertNull(HuntForge.recipe(15));
        for(int i=0;i<15;i++){
            var r=HuntForge.recipe(i);
            assertEquals(i>=12,r.weapon());
            if(r.weapon()){
                assertEquals(i-12,r.group());
                assertEquals(8+3*r.group(),r.attack());
                assertEquals(0,r.defense());
            }
            int a=r.first(),b=r.second(),g=r.gold(),l=r.level();
            assertEquals("",HuntForge.check(r,l,g,a,b,35,true));
            assertFalse(HuntForge.check(r,l-1,g,a,b,0,true).isEmpty());
            assertFalse(HuntForge.check(r,l,g-1,a,b,0,true).isEmpty());
            assertFalse(HuntForge.check(r,l,g,a-1,b,0,true).isEmpty());
            assertFalse(HuntForge.check(r,l,g,a,b-1,0,true).isEmpty());
            assertFalse(HuntForge.check(r,l,g,a,b,-1,true).isEmpty());
            assertFalse(HuntForge.check(r,l,g,a,b,36,true).isEmpty());
            assertFalse(HuntForge.check(r,l,g,a,b,0,false).isEmpty());
        }
    }
}

package kr.jsp.rpg;
import org.junit.Test;
import static org.junit.Assert.*;
public class SkillStyleTest {
    @Test public void eightClassesUseBoundedDistinctProfiles(){
        var seen=new java.util.HashSet<SkillStyle>();
        for(int job=0;job<8;job++){
            var p=SkillStyle.of(job);
            assertTrue(seen.add(p));
            assertTrue(p.primaryRange()>=4&&p.primaryRange()<=18);
            assertTrue(p.secondaryRadius()>=3&&p.secondaryRadius()<=5);
            assertTrue(p.secondaryOffset()>=0&&p.secondaryOffset()<=5);
            assertTrue(p.secondaryMultiplier()>=.8&&p.secondaryMultiplier()<=1.2);
            assertTrue(p.secondaryDescription().contains("반경"));
        }
        assertTrue(SkillStyle.of(2).primaryRay());
        assertFalse(SkillStyle.of(0).primaryRay());
        assertTrue(SkillStyle.of(2).secondaryOffset()>SkillStyle.of(6).secondaryOffset());
        assertTrue(SkillStyle.of(4).secondaryMultiplier()<SkillStyle.of(3).secondaryMultiplier());
    }
}

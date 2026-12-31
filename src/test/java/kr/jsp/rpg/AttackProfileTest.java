package kr.jsp.rpg;

import java.util.UUID;
import org.junit.Test;
import static org.junit.Assert.*;

public class AttackProfileTest {
    private final UUID shooter=new UUID(1,2);
    private final AttackProfile bow=new AttackProfile(shooter,6,1.25,90);

    @Test public void piercingHitsUseOriginalBonuses(){
        assertEquals(12.5,bow.damage(4,false),0.0001);
        assertEquals(18.75,bow.damage(4,true),0.0001);
        assertTrue(bow.belongsTo(shooter));
        assertFalse(bow.belongsTo(new UUID(2,1)));
    }

    @Test public void criticalCapAndZeroDamage(){
        assertTrue(bow.critical(74));
        assertFalse(bow.critical(75));
        assertEquals(0,bow.damage(0,true),0);
        assertFalse(new AttackProfile(shooter,0,1,0).critical(0));
    }
}

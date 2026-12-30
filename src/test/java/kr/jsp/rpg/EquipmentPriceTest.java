package kr.jsp.rpg;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class EquipmentPriceTest {
    @Test public void resaleUsesRankAndEnhancement(){
        assertEquals(10,Equipment.salePrice(0,0));
        assertEquals(42,Equipment.salePrice(2,0));
        assertTrue(Equipment.salePrice(4,5)>Equipment.salePrice(4,4));
        assertEquals(0,Equipment.salePrice(-1,3));
        assertEquals(0,Equipment.salePrice(6,0));
        assertEquals(0,Equipment.salePrice(1,11));
    }
}

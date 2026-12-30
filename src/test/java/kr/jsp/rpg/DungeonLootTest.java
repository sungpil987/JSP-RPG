package kr.jsp.rpg;

import org.junit.Test;
import static org.junit.Assert.*;

public class DungeonLootTest {
    @Test public void categoryAndDifficultyBoundaries(){
        assertEquals(0,DungeonLoot.WEAPON.itemKind(100));
        assertEquals(4,DungeonLoot.ARMOR.itemKind(3));
        assertEquals(7,DungeonLoot.ACCESSORY.itemKind(2));
        assertEquals(DungeonLoot.WEAPON,DungeonLoot.read("bad"));
        assertEquals(2,DungeonLoot.rank(false,999));
        assertEquals(3,DungeonLoot.rank(true,999));
        assertEquals(4,DungeonLoot.rank(true,259));
        assertEquals(5,DungeonLoot.rank(true,39));
        assertEquals(new DungeonLoot.Reward(750,550,13),DungeonLoot.Reward.of(true,true));
        assertEquals(new DungeonLoot.Reward(500,100,5),DungeonLoot.Reward.of(false,false));
    }
}

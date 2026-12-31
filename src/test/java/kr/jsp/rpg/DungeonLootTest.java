package kr.jsp.rpg;

import org.junit.Test;
import static org.junit.Assert.*;

public class DungeonLootTest {
    @Test public void guaranteeAcrossAllRolls() {
        for (boolean hard : new boolean[]{false, true}) {
            int limit = hard ? 6 : 10;
            assertEquals(limit, new DungeonLoot.Guarantee(hard, -1).remaining());
            assertEquals(1, new DungeonLoot.Guarantee(hard, Integer.MAX_VALUE).remaining());
            var state = new DungeonLoot.Guarantee(hard, 0);
            for (int left = limit; left >= 1; left--) {
                assertEquals(left, state.remaining());
                for (int roll = 0; roll < 1000; roll++) {
                    int base = DungeonLoot.rank(hard, roll);
                    int awarded = state.awardRank(roll);
                    assertEquals(left == 1 ? Math.max(4, base) : base, awarded);
                    assertEquals(awarded >= 4 ? limit : left - 1, state.after(awarded).remaining());
                }
                state = state.after(state.awardRank(999));
            }
            assertEquals(limit, state.remaining());
        }
    }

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

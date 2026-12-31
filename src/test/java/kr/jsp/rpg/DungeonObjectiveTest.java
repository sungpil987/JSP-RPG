package kr.jsp.rpg;

import org.junit.Test;
import static org.junit.Assert.*;

public class DungeonObjectiveTest {
    @Test public void oathReversesOrderWithoutSkippingEitherSeal() {
        for (boolean investigate : new boolean[]{false, true}) {
            var first = DungeonObjective.forQuest("m8", investigate);
            var second = DungeonObjective.forQuest("m9", investigate);
            assertEquals(investigate ? "crypt" : "grove", first.theme());
            assertEquals(investigate ? "grove" : "crypt", second.theme());
            assertFalse(second.accepts(first.theme(), true));
            assertTrue(DungeonObjective.forQuest("m10", investigate).accepts("ember", false));
        }
    }

    @Test public void onlyFinaleRequiresHardMode() {
        var finale = DungeonObjective.forQuest("m11", false);
        var weekly = DungeonObjective.forQuest("w1", false);
        assertTrue(finale.distinct());
        assertTrue(weekly.distinct());
        assertFalse(weekly.accepts("unknown", true));
        for (int i = 0; i < 3; i++) {
            String theme = DungeonObjective.THEMES.get(i);
            assertFalse(finale.accepts(theme, false));
            assertTrue(finale.accepts(theme, true));
            assertTrue(weekly.accepts(theme, false));
            for (String id : new String[]{"d" + (4+i), "s" + (7+i)}) {
                var objective = DungeonObjective.forQuest(id, false);
                for (String cleared : DungeonObjective.THEMES) {
                    assertEquals(theme.equals(cleared), objective.accepts(cleared, false));
                    assertEquals(theme.equals(cleared), objective.accepts(cleared, true));
                }
            }
        }
        assertNull(DungeonObjective.forQuest("d3", false));
        assertNull(DungeonObjective.forQuest("m7", false));
    }
}

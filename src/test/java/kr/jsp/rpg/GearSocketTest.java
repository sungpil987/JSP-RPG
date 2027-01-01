package kr.jsp.rpg;

import org.junit.Test;
import static org.junit.Assert.*;

public class GearSocketTest {
    @Test public void legacyCapacityIsDerivedFromRarityWithoutMigration() {
        assertEquals(0, GearSocket.capacityForRank(0));
        assertEquals(0, GearSocket.capacityForRank(1));
        assertEquals(1, GearSocket.capacityForRank(2));
        assertEquals(1, GearSocket.capacityForRank(3));
        assertEquals(2, GearSocket.capacityForRank(4));
        assertEquals(2, GearSocket.capacityForRank(5));
    }

    @Test public void installationAddsOnlyItsChosenStatAndStopsAtCapacity() {
        GearSocket empty = new GearSocket(2, 0, 0);
        GearSocket attack = empty.install(1);
        assertEquals(2, attack.attack());
        assertEquals(0, attack.defense());
        assertEquals(0, attack.critical());
        assertEquals(50, GearSocket.goldCost(2));
        assertEquals(2, GearSocket.SHARDS);
        assertTrue(attack.canInstall(3));
        assertFalse(new GearSocket(1, 1, 2).canInstall(1));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsCorruptLegacySocketState() {
        new GearSocket(9, 0, 0);
    }
}

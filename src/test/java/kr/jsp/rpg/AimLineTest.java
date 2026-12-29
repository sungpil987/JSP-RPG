package kr.jsp.rpg;

import java.util.List;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.junit.Test;
import static org.junit.Assert.*;

public class AimLineTest {
    private AimLine<String> line(double wall) {
        return new AimLine<>(new Vector(0,1,0), new Vector(0,0,1), 3.2, wall);
    }

    private BoundingBox body(double front) {
        return new BoundingBox(-1,0,front,1,2,front+1);
    }

    @Test public void wallBehindMobDoesNotBlockIt() {
        var ray = line(3);
        ray.consider("near", body(2), 0);
        ray.consider("flush", body(3), 0);
        ray.consider("hidden", body(3.1), 0);
        assertEquals(List.of("near"), ray.hits());
        assertEquals(3, ray.length(), 0);
    }

    @Test public void rangeAndEmptyRay() {
        var ray = line(Double.POSITIVE_INFINITY);
        ray.consider("far", body(3.3), 0);
        assertNull(ray.first());
        ray.consider("edge", body(3.2), 0);
        assertEquals("edge", ray.first());
    }

    @Test public void piercingIsOrderedAndUniqueEvenInsideModel() {
        var ray = line(3);
        ray.consider("far", body(2), 0);
        ray.consider("close", body(.2), 0);
        ray.consider("inside", body(-.5), 0);
        ray.consider("far", body(2), 0);
        assertEquals("inside", ray.first());
        assertEquals(List.of("inside","close","far"), ray.hits());
    }

    @Test public void skillWidthDoesNotChangeMeleeBox() {
        var ray = line(3);
        var side = new BoundingBox(.4,0,2,1,2,3);
        ray.consider("skill", side, .7);
        ray.consider("melee", side, 0);
        assertEquals(List.of("skill"), ray.hits());
    }
}

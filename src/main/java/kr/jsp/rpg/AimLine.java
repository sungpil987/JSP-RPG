package kr.jsp.rpg;

import java.util.*;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

/** One eye ray. The range endpoint is inclusive, the obstruction face is exclusive. */
final class AimLine<T> {
    private final Vector start, direction;
    private final double range, obstruction;
    private final Map<T,Double> distances = new LinkedHashMap<>();

    AimLine(Vector start, Vector direction, double range, double obstruction) {
        this.start = start.clone();
        this.direction = direction.clone().normalize();
        this.range = range;
        this.obstruction = obstruction;
    }

    double length() { return Math.min(range, obstruction); }

    void consider(T target, BoundingBox body, double padding) {
        if (length() <= 0) return;
        BoundingBox box = padding == 0 ? body : body.clone().expand(padding);
        double distance = 0;
        if (!box.contains(start)) {
            var hit = box.rayTrace(start, direction, length());
            if (hit == null) return;
            distance = start.distance(hit.getHitPosition());
        }
        if (distance < obstruction && distance <= range)
            distances.merge(target, distance, Math::min);
    }

    List<T> hits() {
        return distances.entrySet().stream().sorted(Map.Entry.comparingByValue())
            .map(Map.Entry::getKey).toList();
    }

    T first() {
        if (distances.isEmpty()) return null;
        return Collections.min(distances.entrySet(), Map.Entry.comparingByValue()).getKey();
    }
}

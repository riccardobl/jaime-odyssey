package org.jmonkeyengine.jaimeodyssey.race;

import com.jme3.math.FastMath;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Node;
import java.util.IdentityHashMap;
import org.jmonkeyengine.jaimeodyssey.terrain.Channel;
import org.jmonkeyengine.jaimeodyssey.terrain.Coast;
import org.jmonkeyengine.jaimeodyssey.terrain.Riverbanks;

/**
 * A rolling set of gates and pickups. Only the counters grow during a run.
 */
final class Course {
    private static final int[] LANES = { 0, -6, 5, 10, -5, -11, 3, 10, 0, -10, 6, 0, -9, -4, 7, 11, 2, -11,
            -7, 6, 10, -3, -9, 0 };
    static final int GAP = 61;
    private final Node[] gates = new Node[6];
    private final Bananas.Bunch[] fruit = new Bananas.Bunch[9];
    private long firstFruit;
    private long origin;
    private int chain;
    private int combo;
    private long next;
    private long passed;
    private long points;
    private int bananas;

    Course(Coast coast, Node root, boolean instancing, Bananas bananas) {
        Node model = coast.gate();
        Node markers = Riverbanks.group("Moorings", instancing);
        markers.setShadowMode(ShadowMode.CastAndReceive);
        for (int i = 0; i < gates.length; i++) {
            gates[i] = model.clone(false);
            markers.attachChild(gates[i]);
        }
        Riverbanks.batch(markers, new IdentityHashMap<>());
        root.attachChild(markers);
        for (int i = 0; i < fruit.length; i++) {
            fruit[i] = bananas.new Bunch();
            fruit[i].setShadowMode(ShadowMode.CastAndReceive);
            root.attachChild(fruit[i]);
        }
    }

    long gatesCleared() {
        return passed;
    }

    long points() {
        return points;
    }

    int bananas() {
        return bananas;
    }

    void scoreFlip() {
        points += 200;
    }

    void reset() {
        next = passed = points = firstFruit = origin = 0;
        bananas = chain = combo = 0;
    }

    void rebase() {
        origin += Channel.LENGTH;
    }

    long metres(float distance) {
        return origin + Math.round(distance);
    }

    private float station(long gate) {
        return 23 + (gate * GAP - origin);
    }

    private static float lane(long gate) {
        return gate == -1 ? 0 : LANES[(int) (gate % LANES.length)];
    }

    float toGate(float distance) {
        return station(next) - distance;
    }

    float gateX() {
        return lane(next);
    }

    private static float fraction(long index) {
        return .48f + .2f * (index % 3);
    }

    private float fruitStation(long index) {
        return station(index / 3) - (1 - fraction(index)) * (index < 3 ? 23 : GAP);
    }

    private float fruitLane(long index) {
        long gate = index / 3;
        return FastMath.interpolateLinear(fraction(index), lane(gate - 1), lane(gate));
    }

    void collect(float x, float distance, RaceState game) {
        while (true) {
            float gap = fruitStation(firstFruit) - distance;
            if (gap < -1.65f) {
                chain = 0;
            } else if (gap < 1.45f && Math.abs(fruitLane(firstFruit) - x) < 2.7f) {
                bananas++;
                points += 10;
                game.collectBanana(++chain);
                System.out.println("SUNWAKE_FRUIT " + bananas);
            } else {
                break;
            }
            firstFruit++;
        }
    }

    String cross(float x) {
        boolean clear = Math.abs(x - gateX()) < Channel.GATE_HALF_WIDTH - .5f;
        next++;
        System.out.println("SUNWAKE_GATE " + next + " clear=" + clear + " x=" + x);
        if (!clear) {
            combo = 0;
            return "Missed gate";
        }
        passed++;
        combo++;
        points += 50;
        return combo > 1 ? "Clean run   x" + combo : "Gate clear   +50";
    }

    int spill(int count) {
        int lost = Math.min(count, bananas);
        bananas -= lost;
        combo = chain = 0;
        return lost;
    }

    void render(float time, float travel) {
        // Keep the previous structure until even the portrait camera has cleared it.
        long first = next > 0 && travel - station(next - 1) < 18 ? next - 1 : next;
        for (int i = 0; i < gates.length; i++) {
            float s = station(first + i);
            gates[i].setLocalTranslation(Channel.center(s) + lane(first + i), 0, -s);
        }
        for (int i = 0; i < fruit.length; i++) {
            long index = firstFruit + i;
            float s = fruitStation(index);
            float phase = index % 6;
            Bananas.Bunch item = fruit[i];
            item.hover(s, time * 1.35f + phase);
            item.setLocalTranslation(Channel.center(s) + fruitLane(index),
                    1.34f + .2f * FastMath.sin(time * 3 + phase), -s);
        }
    }
}

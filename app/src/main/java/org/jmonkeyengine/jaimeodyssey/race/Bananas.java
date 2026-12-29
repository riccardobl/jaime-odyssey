package org.jmonkeyengine.jaimeodyssey.race;

import com.jme3.math.FastMath;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import org.jmonkeyengine.jaimeodyssey.terrain.Channel;

/**
 * Select the entire pickup by its position, including fruit spilled during a flip.
 */
final class Bananas {
    private final Geometry[] models = new Geometry[Channel.SPACE + 1];
    final Node templates = new Node("Regional fruit");

    Bananas(Geometry original, RaceKit kit) {
        models[Channel.FOREST] = original;
        models[Channel.DELTA] = kit.take("FruitLily");
        models[Channel.SEA] = kit.take("FruitStar");
        models[Channel.VENICE] = kit.take("FruitCarnevale");
        models[Channel.ALPINE] = kit.take("FruitHazel");
        models[Channel.SNOW] = kit.take("FruitSplit");
        models[Channel.CITY] = kit.take("FruitBass");
        models[Channel.RUINS] = kit.take("FruitSalvage");
        models[Channel.MOON] = kit.take("FruitLuna");
        models[Channel.SPACE] = kit.take("FruitComet");
        for (Geometry model : models) {
            templates.attachChild(model);
        }
    }

    final class Bunch extends Node {
        private final Geometry body = new Geometry("Pickup");
        private Geometry current;

        Bunch() {
            super("Bananas");
            at(0);
            attachChild(body);
        }

        void at(float station) {
            Geometry next = models[Channel.region(station)];
            if (current == next) {
                return;
            }
            current = next;
            body.setMesh(next.getMesh());
            body.setMaterial(next.getMaterial());
            body.setLocalScale(next.getLocalScale());
        }

        void hover(float station, float phase) {
            at(station);
            // Keep the sculpted fronts readable even on bends. The original
            // bunch has fruit on all sides and can spin through a full turn.
            if (current == models[Channel.FOREST]) {
                setLocalRotation(getLocalRotation().fromAngles(.16f, phase, .25f));
            } else {
                float yaw = Channel.yaw(station) + .43f * FastMath.sin(phase);
                setLocalRotation(getLocalRotation().fromAngles(-.12f, yaw, .13f * FastMath.cos(phase)));
            }
        }
    }
}

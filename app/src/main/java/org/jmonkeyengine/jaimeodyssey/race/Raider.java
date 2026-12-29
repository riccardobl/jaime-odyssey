package org.jmonkeyengine.jaimeodyssey.race;

import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial.CullHint;
import org.jmonkeyengine.jaimeodyssey.terrain.Channel;
import org.jmonkeyengine.jaimeodyssey.terrain.River;

/**
 * A single upstream boat. It commits to a crossing line once the red beacon flashes.
 */
final class Raider {
    private static final float APPROACH = 60;
    private static final float SPEED = 7;
    private final Node boat = new Node("River raider");
    private final Geometry[] rivals = new Geometry[Channel.SPACE + 1];
    private final Material light;
    private final Geometry rider = new Geometry("Crossing crew");
    final Node templates = new Node("Regional crews");
    private final Quaternion rotation = new Quaternion();
    private float next;
    private float x;
    private float s;
    private float side;
    private float drift;
    private float impact;
    private boolean active;
    private boolean hit;

    Raider(RaceKit kit) {
        rivals[Channel.FOREST] = kit.take("RivalJaguar");
        rivals[Channel.DELTA] = kit.take("RivalCaiman");
        rivals[Channel.SEA] = kit.take("RivalShark");
        rivals[Channel.VENICE] = kit.take("RivalGondolier");
        rivals[Channel.ALPINE] = kit.take("RivalIbex");
        rivals[Channel.SNOW] = kit.take("RivalPolar");
        rivals[Channel.CITY] = kit.take("RivalLynx");
        rivals[Channel.RUINS] = kit.take("RivalBoar");
        rivals[Channel.MOON] = kit.take("RivalHare");
        rivals[Channel.SPACE] = kit.take("RivalMartian");
        boat.setShadowMode(ShadowMode.CastAndReceive);
        for (Geometry rival : rivals) {
            templates.attachChild(rival);
        }
        selectCrew(Channel.FOREST);
        boat.attachChild(rider);
        boat.setCullHint(CullHint.Always);
        Geometry beacon = kit.take("RivalBeacon");
        boat.attachChild(beacon);
        light = beacon.getMaterial();
        // Select the flashing beacon shader before the first encounter.
        light.setColor("Emissive", ColorRGBA.Black);
    }

    private void selectCrew(int region) {
        Geometry crew = rivals[region];
        rider.setMesh(crew.getMesh());
        rider.setMaterial(crew.getMaterial());
    }

    Node model() {
        return boat;
    }

    void rebase() {
        next -= Channel.LENGTH;
        s -= Channel.LENGTH;
    }

    void reset() {
        next = 110;
        active = false;
        impact = 0;
        boat.setCullHint(CullHint.Always);
    }

    boolean advance(float dt, float distance, float lane, float speed) {
        impact = Math.max(0, impact - dt);
        if (!active && distance >= next) {
            active = true;
            hit = false;
            side = lane < 0 ? 1 : -1;
            x = side * 14;
            s = next + APPROACH;
            // Velocity is fixed at the warning. A last-minute change in speed or lane can dodge it.
            float seconds = APPROACH / (Math.max(14, speed) + SPEED);
            drift = (lane - x) / seconds;
            // Keep the same crew for the whole crossing, even at a region boundary.
            selectCrew(Channel.region(s - SPEED * seconds));
            next += 224;
            boat.setCullHint(CullHint.Inherit);
            System.out.println("SUNWAKE_RAID side=" + side + " rider=" + rider.getMaterial().getName());
        }
        if (!active) {
            return false;
        }
        s -= SPEED * dt;
        x += drift * dt;
        if (s - distance < -10 || Math.abs(x) > 16) {
            active = false;
            boat.setCullHint(CullHint.Always);
        } else if (!hit && Math.abs(s - distance) < 2.5f && Math.abs(lane - x) < 1.85f) {
            hit = true;
            impact = 1;
            return true;
        }
        return false;
    }

    void render(float time) {
        if (!active) {
            return;
        }
        float wx = Channel.center(s) + x;
        boat.setLocalTranslation(wx, River.height(time, wx, -s), -s);
        boat.setLocalRotation(rotation.fromAngles(.04f,
                FastMath.PI + FastMath.atan(drift / SPEED - Channel.slope(s)), .12f * side));
        light.setColor("Emissive", (time * 6 % 1) < .56f ? ColorRGBA.Red : ColorRGBA.Black);
    }

    float push() {
        return -side * 14;
    }

    float roll() {
        return -side * impact * FastMath.sin((1 - impact) * 9) * 1.14f;
    }

    String warning(float distance) {
        if (!active || hit || s <= distance) {
            return "";
        }
        return side < 0 ? "Raider from left!" : "Raider from right!";
    }
}

package org.jmonkeyengine.jaimeodyssey.race;

import com.jme3.bullet.PhysicsSpace;
import com.jme3.bullet.collision.PhysicsCollisionEvent;
import com.jme3.bullet.collision.shapes.BoxCollisionShape;
import com.jme3.bullet.objects.PhysicsRigidBody;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import org.jmonkeyengine.jaimeodyssey.player.BoatMotion;
import org.jmonkeyengine.jaimeodyssey.terrain.Channel;
import org.jmonkeyengine.jaimeodyssey.terrain.Coast;
import org.jmonkeyengine.jaimeodyssey.terrain.River;

/**
 * Fixed-step contact handling in straightened river coordinates.
 */
final class Obstacles {
    private static final float HALF_LENGTH = 1.86f;
    private static final float CONTACT = HALF_LENGTH + .4f;
    private final PhysicsSpace physics;
    private final Vector3f position = new Vector3f();
    private final Vector3f velocity = new Vector3f();
    private final PhysicsRigidBody hull;
    private final PhysicsRigidBody[] logs = new PhysicsRigidBody[5];
    private final Node[] wood = new Node[logs.length];
    private final int[] index = new int[logs.length];
    private final Spatial[] chips = new Spatial[12];
    private float breakX;
    private float breakS;
    private float age;
    private float stop;
    private float slide;
    private int struck;
    private float x;
    private float distance;

    Obstacles(Coast coast, Node root, PhysicsSpace physics) {
        this.physics = physics;
        physics.setGravity(Vector3f.ZERO);
        hull = body(.86f, HALF_LENGTH, 8);
        Node small = coast.driftwood(false);
        for (int i = 0; i < logs.length; i++) {
            logs[i] = body(i == 0 ? 2.84f : 1.13f, .57f, 2);
            wood[i] = i == 0 ? coast.driftwood(true) : small.clone(false);
            wood[i].setShadowMode(ShadowMode.CastAndReceive);
            root.attachChild(wood[i]);
        }
        physics.addCollisionListener((PhysicsCollisionEvent contact) -> {
            for (int i = 0; i < logs.length; i++) {
                if (contact.getObjectA() == hull && contact.getObjectB() == logs[i]
                        || contact.getObjectB() == hull && contact.getObjectA() == logs[i]) {
                    struck = i;
                }
            }
        });
        Spatial piece = coast.splinter();
        for (int i = 0; i < chips.length; i++) {
            chips[i] = piece.clone(false);
            chips[i].setLocalScale(.6f + .2f * (i % 3), .6f + .17f * (i % 5), .7f);
            root.attachChild(chips[i]);
        }
    }

    private PhysicsRigidBody body(float rx, float rz, float mass) {
        PhysicsRigidBody b = new PhysicsRigidBody(new BoxCollisionShape(new Vector3f(rx, .5f, rz)), mass);
        b.setAngularFactor(0);
        b.setSleepingThresholds(0, 0);
        physics.add(b);
        return b;
    }

    float lanePosition() {
        return x;
    }

    float distance() {
        return distance;
    }

    void reset() {
        x = distance = stop = 0;
        age = 4;
        hull.setPhysicsLocation(Vector3f.ZERO);
        hull.setLinearVelocity(Vector3f.ZERO);
        for (int i = 0; i < logs.length; i++) {
            place(i, 49 + 40 * i, i);
        }
    }

    private void place(int slot, float s, int id) {
        index[slot] = id;
        float lane = (id % 2 == 0 ? -1 : 1) * (id % 3 == 0 ? 12 : 7);
        logs[slot].setPhysicsLocation(position.set(lane, 0, -s));
        logs[slot].setLinearVelocity(Vector3f.ZERO);
    }

    void rebase() {
        distance -= Channel.LENGTH;
        breakS -= Channel.LENGTH;
        hull.setPhysicsLocation(position.set(x, 0, -distance));
        for (PhysicsRigidBody log : logs) {
            log.getPhysicsLocation(position);
            position.z += Channel.LENGTH;
            log.setPhysicsLocation(position);
        }
    }

    String move(float dt, BoatMotion motion, Course course) {
        age += dt;
        if (stop > 0) {
            stop -= dt;
            motion.deflect(slide);
        }
        struck = -1;
        hull.setLinearVelocity(velocity.set(motion.drift(), 0, -motion.speed()));
        physics.update(dt, 1);
        physics.distributeEvents();
        hull.getPhysicsLocation(position);
        x = FastMath.clamp(position.x, -14.8f, 14.8f);
        if (x != position.x) {
            position.x = x;
            hull.setPhysicsLocation(position);
            motion.stopDrift();
        }
        distance = -position.z;
        // The hull cannot travel its own length in a fixed tick. Stop at
        // the front of the piles, then deflect sideways until clear.
        float gap = course.toGate(distance);
        float lane = x - course.gateX();
        float overlap = Math.abs(lane) - Channel.GATE_HALF_WIDTH;
        if (stop <= 0 && gap <= CONTACT && gap > 0 && overlap > -1.24f && overlap < 1.85f) {
            distance -= CONTACT - gap;
            hull.setPhysicsLocation(position.set(x, 0, -distance));
            motion.reset();
            hull.setLinearVelocity(Vector3f.ZERO);
            stop = .44f;
            float outward = Math.signum(lane);
            slide = overlap > .28f && Math.abs(x + outward * 2.6f) < 14.8f ? outward * 6 : -outward * 6;
            System.out.println("SUNWAKE_PILE speed=0");
            return "Hit a pile!";
        }
        for (int i = 0; i < logs.length; i++) {
            logs[i].getPhysicsLocation(position);
            if (i == struck || -position.z < distance - 20) {
                if (i == struck) {
                    breakX = position.x;
                    breakS = -position.z;
                    age = 0;
                }
                place(i, -position.z + logs.length * 40, index[i] + logs.length);
            }
        }
        if (struck < 0) {
            return null;
        }
        motion.hitDriftwood();
        System.out.println("SUNWAKE_SPLIT pieces=" + chips.length);
        return "Driftwood!";
    }

    void render(float time) {
        for (int i = 0; i < wood.length; i++) {
            logs[i].getPhysicsLocation(position);
            float wx = Channel.center(-position.z) + position.x;
            wood[i].setLocalTranslation(wx, River.height(time, wx, position.z), position.z);
        }
        for (int i = 0; i < chips.length; i++) {
            Spatial piece = chips[i];
            piece.setCullHint(age > 2.2f ? Spatial.CullHint.Always : Spatial.CullHint.Inherit);
            if (age > 2.2f) {
                continue;
            }
            float spread = (i % 2 == 0 ? -1 : 1) * (1 + i * .24f);
            float xw = Channel.center(breakS) + breakX + spread * (.26f + Math.min(age, .9f));
            float z = -breakS - age * (2 + i % 4);
            float arc = age * (3 + i % 4 - 9 * age);
            float sink = Math.max(0, age - .42f - .09f * (i % 4));
            piece.setLocalTranslation(xw, River.height(time, xw, z) + .1f + Math.max(0, arc) - sink, z);
            piece.setLocalRotation(
                    piece.getLocalRotation().fromAngles(age * spread, i + age, spread * age * 2));
        }
    }
}

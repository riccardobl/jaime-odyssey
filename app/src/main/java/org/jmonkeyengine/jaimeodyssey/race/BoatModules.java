package org.jmonkeyengine.jaimeodyssey.race;

import com.jme3.asset.AssetManager;
import com.jme3.effect.ParticleEmitter;
import com.jme3.effect.ParticleMesh;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import java.util.ArrayList;
import java.util.List;
import org.jmonkeyengine.jaimeodyssey.terrain.Channel;
import org.jmonkeyengine.jaimeodyssey.terrain.Weather;

/**
 * Environment loadouts. Parts share an atlas and never replace the painted hull.
 */
final class BoatModules {
    private enum State {
        HIDDEN, ARRIVING, LOCKED, RELEASING, FALLING
    }

    private final List<Part> parts = new ArrayList<>();
    private final Node world;
    private final Node head;
    private final Part helmet;
    private final ParticleEmitter sparks = new ParticleEmitter("Coupling sparks", ParticleMesh.Type.Triangle,
            144);
    private final Vector3f jet = new Vector3f();

    BoatModules(AssetManager assets, Node world, Node hull, Node head, RaceKit pieces) {
        this.world = world;
        this.head = head;
        // Each kit can span adjoining regions. The order controls the latch sequence.
        Kit coast = new Kit(pieces, Channel.DELTA, Channel.SEA);
        coast.mount(hull, 0, 0, .63f, 1.68f, "Rescue");

        Kit venice = new Kit(pieces, Channel.VENICE);
        venice.mount(hull, 0, 0, .65f, -2.72f, "Ferro");
        venice.mount(hull, 1, -1, .54f, .4f, "GunwalePort");
        venice.mount(hull, 1, 1, .54f, .4f, "GunwaleStarboard");
        venice.mount(hull, 2, 0, .53f, 2.14f, "Coda");
        venice.mount(hull, 3, 1.14f, .76f, 1.3f, "Oar");
        venice.mount(head, 4, 0, .51f, 0, "Boater");

        Kit mountain = new Kit(pieces, Channel.ALPINE, Channel.SNOW);
        Kit city = new Kit(pieces, Channel.CITY);
        Kit ruins = new Kit(pieces, Channel.RUINS);
        Kit orbit = new Kit(pieces, Channel.MOON, Channel.SPACE);
        for (int side : new int[] { -1, 1 }) {
            String tag = side < 0 ? "Port" : "Starboard";
            mountain.mount(hull, 1, side, .39f, .73f, "Ski" + tag);
            city.mount(hull, 1, side, .51f, 1.38f, "City" + tag, "Neon" + tag);
            ruins.mount(hull, 1, side, .39f, 1.29f, "Salvage" + tag);
            Part drive = orbit.mount(hull, 1, side, .55f, .88f, "Drive" + tag, "Ion" + tag);
            drive.exhaust(assets);
            orbit.mount(hull, 3, side * 1.72f, .54f, 1.24f, "Wing" + tag);
        }
        helmet = orbit.mount(head, 2, 0, .28f, 0, "Helmet", "Visor");

        Material hot = new Material(assets, "Common/MatDefs/Misc/Particle.j3md");
        hot.setTexture("Texture", Weather.sprite(6));
        hot.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.AlphaAdditive);
        hot.getAdditionalRenderState().setDepthWrite(false);
        sparks.setMaterial(hot);
        sparks.setInWorldSpace(true);
        sparks.setFacingVelocity(true);
        sparks.setStartColor(new ColorRGBA(1, .84f, .32f, 1));
        sparks.setEndColor(new ColorRGBA(1, .12f, .018f, 0));
        sparks.setLowLife(.14f);
        sparks.setHighLife(.43f);
        sparks.setStartSize(.15f);
        sparks.setEndSize(.047f);
        sparks.setGravity(0, -13, 0);
        sparks.setParticlesPerSec(0);
        sparks.getParticleInfluencer().setVelocityVariation(.35f);
        world.attachChild(sparks);
    }

    private final class Kit {
        private final RaceKit pieces;
        private final int[] regions;

        private Kit(RaceKit pieces, int... regions) {
            this.pieces = pieces;
            this.regions = regions;
        }

        private Part mount(Node anchor, int order, float x, float y, float z, String... names) {
            Part part = new Part(anchor, regions, order, new Vector3f(x, y, z), names[0]);
            for (String name : names) {
                Geometry mesh = pieces.take(name);
                mesh.setLocalTranslation(-x, -y, -z);
                part.pivot.attachChild(mesh);
            }
            parts.add(part);
            return part;
        }
    }

    void reset() {
        for (Part part : parts) {
            part.hide();
        }
        sparks.killAllParticles();
    }

    boolean wearingHelmet() {
        return helmet.state == State.LOCKED || helmet.state == State.RELEASING
                || (helmet.state == State.ARRIVING && helmet.time >= 1.04f);
    }

    void update(float dt, float travel, float speed, boolean paused) {
        sparks.setEnabled(!paused);
        for (Part part : parts) {
            if (!paused) {
                part.advance(dt, travel, speed);
            }
            if (part.plume != null) {
                part.plume.setEnabled(!paused);
                part.plume.setParticlesPerSec(part.state == State.LOCKED ? 40 + speed * 3 : 0);
            }
        }
    }

    private final class Part {
        private final Node anchor;
        private final Node pivot;
        private final int[] regions;
        private final Vector3f socket;
        private final float side;
        private final float threshold;
        private final Vector3f position = new Vector3f();
        private final Vector3f velocity = new Vector3f();
        private final Quaternion rotation = new Quaternion();
        private ParticleEmitter plume;
        private State state;
        private float time;

        private Part(Node anchor, int[] regions, int order, Vector3f socket, String name) {
            this.anchor = anchor;
            this.regions = regions;
            this.socket = socket;
            this.side = Math.signum(socket.x);
            threshold = .46f + order * .085f;
            pivot = new Node(name);
            hide();
        }

        private void exhaust(AssetManager assets) {
            plume = new ParticleEmitter("Ion exhaust", ParticleMesh.Type.Triangle, 48);
            Material m = new Material(assets, "Common/MatDefs/Misc/Particle.j3md");
            m.setTexture("Texture", Weather.sprite(1));
            m.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.AlphaAdditive);
            m.getAdditionalRenderState().setDepthWrite(false);
            plume.setMaterial(m);
            plume.setInWorldSpace(false);
            plume.setStartColor(new ColorRGBA(.026f, .49f, .95f, .45f));
            plume.setEndColor(new ColorRGBA(.28f, .012f, .82f, 0));
            plume.setLocalTranslation(side * .48f, .069f, 1.52f);
            plume.setLowLife(.14f);
            plume.setHighLife(.25f);
            plume.setStartSize(.23f);
            plume.setEndSize(.043f);
            plume.setGravity(0, 0, 0);
            plume.getParticleInfluencer().setInitialVelocity(new Vector3f(0, 0, 5));
            plume.getParticleInfluencer().setVelocityVariation(.09f);
            plume.setParticlesPerSec(0);
            pivot.attachChild(plume);
        }

        private void hide() {
            if (plume != null) {
                plume.killAllParticles();
            }
            anchor.attachChild(pivot);
            pivot.setLocalTranslation(socket);
            pivot.setLocalRotation(Quaternion.IDENTITY);
            pivot.setLocalScale(1);
            pivot.setCullHint(Spatial.CullHint.Always);
            state = State.HIDDEN;
        }

        private void advance(float dt, float travel, float speed) {
            float weight = 0;
            for (int region : regions) {
                weight += Channel.weight(travel, region);
            }
            time += dt;
            switch (state) {
                case HIDDEN:
                    if (weight < threshold) {
                        return;
                    }
                    state = State.ARRIVING;
                    time = 0;
                    pivot.setCullHint(Spatial.CullHint.Inherit);
                    arrive(0);
                    break;
                case ARRIVING:
                    float t = Math.min(1, time / 1.24f);
                    arrive(t);
                    if (t == 1) {
                        state = State.LOCKED;
                        flash(speed);
                        System.out.println("SUNWAKE_LOCK " + pivot.getName());
                    }
                    break;
                case LOCKED:
                    if (weight < threshold - .04f) {
                        state = State.RELEASING;
                        time = 0;
                        flash(speed);
                    }
                    break;
                case RELEASING:
                    float u = Math.min(1, time / .34f);
                    pivot.setLocalTranslation(socket.x + side * .17f * u, socket.y + .16f * u, socket.z);
                    pivot.setLocalRotation(rotation.fromAngles(-.12f * u, 0, .22f * side * u));
                    if (u == 1) {
                        release(speed);
                    }
                    break;
                case FALLING:
                    velocity.y -= 9.81f * dt;
                    position.addLocal(velocity.x * dt, velocity.y * dt, velocity.z * dt);
                    pivot.setLocalTranslation(position);
                    pivot.rotate(dt * 2.5f, dt * side, dt * 3.3f * side);
                    if (time > 1.8f) {
                        hide();
                    }
                    break;
                default:
                    throw new AssertionError(state);
            }
        }

        private void arrive(float t) {
            // Drop headgear vertically. Slide fittings in from their own side of the hull.
            float f = 1 - t * t * (3 - 2 * t);
            float lift = anchor == head ? 2.8f * f : .83f * FastMath.sin(t * FastMath.PI) + .36f * f;
            if (anchor == head && t > .72f) {
                lift -= .052f * FastMath.sin((t - .72f) * FastMath.TWO_PI / .28f);
            }
            pivot.setLocalTranslation(socket.x + 2.9f * side * f, socket.y + lift,
                    socket.z + Math.signum(socket.z) * 2.6f * f);
            pivot.setLocalRotation(rotation.fromAngles(.28f * f, -.53f * side * f, .81f * side * f));
            pivot.setLocalScale(1 - .97f * f * f);
        }

        private void flash(float speed) {
            if (anchor == head) {
                return;
            }
            sparks.setLocalTranslation(pivot.getWorldTranslation());
            jet.set(side * 2.8f, 2.6f, -speed * .84f);
            sparks.getParticleInfluencer().setInitialVelocity(jet);
            sparks.emitParticles(32);
        }

        private void release(float speed) {
            // Preserve the world pose when leaving the moving hull or animated joint.
            position.set(pivot.getWorldTranslation());
            rotation.set(pivot.getWorldRotation());
            float scale = pivot.getWorldScale().x;
            world.attachChild(pivot);
            pivot.setLocalTranslation(position);
            pivot.setLocalRotation(rotation);
            pivot.setLocalScale(scale);
            velocity.set(4.5f * side, side == 0 ? 3.3f : 2.1f, -speed * .67f);
            state = State.FALLING;
            time = 0;
            System.out.println("SUNWAKE_RELEASE " + pivot.getName());
        }
    }
}

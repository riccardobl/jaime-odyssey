package org.jmonkeyengine.jaimeodyssey.terrain;

import com.jme3.asset.AssetManager;
import com.jme3.bounding.BoundingBox;
import com.jme3.effect.Particle;
import com.jme3.effect.ParticleEmitter;
import com.jme3.effect.ParticleMesh;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.VertexBuffer.Type;
import com.jme3.scene.mesh.MorphTarget;
import com.jme3.shader.VarType;
import com.jme3.texture.Image;
import com.jme3.texture.Image.Format;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.Random;

/**
 * Ordinary PBR water with geometric swells and a particle wake.
 */
public final class River {
    // One static grid. Leave 0xffff unused (fixed primitive restart in WebGL2).
    private static final int COLS = 153;
    private static final int ROWS = 428;
    private static final int VERTICES = COLS * ROWS;
    private static final float[] AMPLITUDE = { .19f, .096f, .046f };
    private static final float[] KX = { .15f, -.74f, .97f };
    // Whole wave cycles keep the water and buoyancy continuous at a course rebase.
    private static final float UNIT = FastMath.TWO_PI / Channel.LENGTH;
    private static final float[] KZ = { 241 * UNIT, 396 * UNIT, 1274 * UNIT };
    private static final float[] RATE = { 2, -3, 4 };
    private static final float FREQUENCY = .43f;
    // Keep the sum below one so stock PBR applies the same weights to normals and positions.
    private static final float GAIN = 5;
    private static final float GRAVITY = 9.81f;
    private final ColorRGBA glow = new ColorRGBA();
    private final ColorRGBA tint = new ColorRGBA();
    private final float[] weights = new float[2 * AMPLITUDE.length];
    private final Mesh grid = new Mesh();
    private final Geometry water = new Geometry("River", grid);
    private final ParticleEmitter[] wake = new ParticleEmitter[2];
    private final ParticleEmitter[] spray = new ParticleEmitter[2];
    private boolean airborne;
    private float settleTime;
    private final Vector3f jet = new Vector3f();
    private final Spring lift = new Spring();
    private final Spring pitch = new Spring();
    private final Spring roll = new Spring();

    River(AssetManager assets, Node world, Surfaces surfaces) {
        short[] triangles = new short[(COLS - 1) * (ROWS - 1) * 6];
        int i = 0;
        for (int row = 1; row < ROWS; row++) {
            for (int col = 1; col < COLS; col++) {
                int v = (row - 1) * COLS + col - 1;
                triangles[i++] = (short) v;
                triangles[i++] = (short) (v + 1);
                triangles[i++] = (short) (v + COLS);
                triangles[i++] = (short) (v + COLS);
                triangles[i++] = (short) (v + 1);
                triangles[i++] = (short) (v + COLS + 1);
            }
        }
        grid.setBuffer(Type.Index, 3, triangles);
        FloatBuffer positions = BufferUtils.createFloatBuffer(VERTICES * 3);
        FloatBuffer uvs = BufferUtils.createFloatBuffer(VERTICES * 2);
        FloatBuffer tangents = BufferUtils.createFloatBuffer(VERTICES * 4);
        FloatBuffer normals = BufferUtils.createFloatBuffer(VERTICES * 3);
        for (int row = 0; row < ROWS; row++) {
            float z = depth(row);
            for (int col = 0; col < COLS; col++) {
                float x = column(col, z);
                positions.put(x).put(0).put(z);
                normals.put(0).put(1).put(0);
                uvs.put(x / 17).put(-z / 17);
                tangents.put(1).put(0).put(0).put(1);
            }
        }
        grid.setBuffer(Type.Position, 3, positions.flip());
        grid.setBuffer(Type.Normal, 3, normals.flip());
        grid.setBuffer(Type.TexCoord, 2, uvs.flip());
        grid.setBuffer(Type.Tangent, 4, tangents.flip());
        for (int target = 0; target < weights.length; target++) {
            bindWave(target);
        }
        grid.setStatic();
        grid.setBound(
                new BoundingBox(new Vector3f(0, 0, -315), column(COLS - 1, depth(ROWS - 1)) + 1, 2, 340));
        Material material = new Material(assets, "Common/MatDefs/Light/PBRLighting.j3md");
        material.setColor("BaseColor", Coast.color(0x74c9c4));
        material.setTexture("NormalMap", surfaces.tile("WaterNormal", 4));
        material.setFloat("NormalScale", .125f);
        material.setFloat("NormalType", 1f);
        material.setTexture("MetallicRoughnessMap", surfaces.tile("WaterORM", 4));
        material.setFloat("Roughness", .19f);
        material.setFloat("Metallic", .48f);
        material.setColor("Emissive", glow);
        material.setFloat("EmissiveIntensity", 1f);
        material.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Alpha);
        material.getAdditionalRenderState().setDepthWrite(true);
        water.setQueueBucket(Bucket.Transparent);
        water.setShadowMode(ShadowMode.Receive);
        material.setInt("NumberOfMorphTargets", weights.length);
        material.setInt("NumberOfTargetsBuffers", 2);
        material.setParam("MorphWeights", VarType.FloatArray, weights);
        water.setMaterial(material);
        world.attachChild(water);

        Material foam = new Material(assets, "Common/MatDefs/Misc/Particle.j3md");
        foam.setTexture("Texture", spray());
        foam.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Alpha);
        for (int k = 0; k < wake.length; k++) {
            ParticleEmitter p = new ParticleEmitter("Prop wash", ParticleMesh.Type.Triangle, 128);
            p.setMaterial(foam);
            p.setInWorldSpace(true);
            p.setRandomAngle(true);
            p.setFaceNormal(Vector3f.UNIT_Y);
            p.setStartColor(new ColorRGBA(.79f, .98f, 1, .84f));
            p.setEndColor(new ColorRGBA(.42f, .82f, .81f, 0));
            p.setLowLife(.26f);
            p.setHighLife(.56f);
            p.setStartSize(.32f);
            p.setEndSize(.94f);
            p.setGravity(0, -6.5f, 0);
            p.getParticleInfluencer().setVelocityVariation(.19f);
            p.setParticlesPerSec(0);
            wake[k] = p;
            world.attachChild(p);

            ParticleEmitter burst = new ParticleEmitter("Chine spray", ParticleMesh.Type.Triangle, 48);
            burst.setMaterial(foam);
            burst.setInWorldSpace(true);
            burst.setRandomAngle(true);
            burst.setStartColor(new ColorRGBA(.88f, .98f, 1, .95f));
            burst.setEndColor(new ColorRGBA(.64f, .92f, 1, 0));
            burst.setLowLife(.26f);
            burst.setHighLife(.55f);
            burst.setEndSize(.13f);
            burst.setGravity(0, 15, 0);
            burst.getParticleInfluencer().setVelocityVariation(.26f);
            burst.setParticlesPerSec(0);
            spray[k] = burst;
            world.attachChild(burst);
        }
    }

    private Texture2D spray() {
        // A small cluster of bubbles per sprite breaks up the two foam trails.
        float[] bubbles = new float[64 * 64];
        Random random = new Random(720);
        for (int i = 0; i < 145; i++) {
            float angle = random.nextFloat() * FastMath.TWO_PI;
            float radius = random.nextFloat() * 29;
            float cx = 32 + radius * FastMath.cos(angle);
            float cy = 32 + radius * FastMath.sin(angle);
            float size = 1 + random.nextFloat() * 4 * (1 - radius / 32);
            for (int y = (int) (cy - size); y <= cy + size; y++) {
                for (int x = (int) (cx - size); x <= cx + size; x++) {
                    float d = ((x - cx) * (x - cx) + (y - cy) * (y - cy)) / (size * size);
                    int pixel = 64 * y + x;
                    bubbles[pixel] = Math.max(bubbles[pixel], 1 - d);
                }
            }
        }
        ByteBuffer pixels = BufferUtils.createByteBuffer(64 * 64 * 4);
        for (float a : bubbles) {
            pixels.put((byte) 255).put((byte) 255).put((byte) 255).put((byte) (255 * a));
        }
        return new Texture2D(new Image(Image.Format.RGBA8, 64, 64, pixels.flip(), ColorSpace.Linear));
    }

    private static float column(int i, float z) {
        // Widen the centre with the view frustum, then fan out toward the horizon.
        int n = i - COLS / 2;
        float d = Math.abs(n);
        float spacing = .2f + .425f * FastMath.clamp((-z - 16) / 44, 0, 1);
        float extra = Math.max(0, d - 34);
        return Math.signum(n) * (d * spacing + .034f * extra * extra + 32 * Math.max(0, d - 68));
    }

    private static float depth(int row) {
        // Keep 20 cm cells from the stern camera to 16 m ahead. The outer
        // strips preserve coverage through bends and on open water.
        if (row <= 12) {
            return 20 - row;
        }
        if (row <= 132) {
            return 8 - (row - 12) * .2f;
        }
        if (row <= 192) {
            return -16 - (row - 132) * .4f;
        }
        if (row <= 246) {
            return -40 - (row - 192) * .625f;
        }
        if (row <= 379) {
            return -73.75f - (row - 246) * 1.25f;
        }
        return -240 - (row - 379) * 8.5f;
    }

    private void bindWave(int index) {
        // A quadrature pair gives an exact loop without keyframe seams. Bind the
        // six signed targets once. MorphControl normally drops negative weights.
        int i = index / 2;
        float shift = index % 2 == 0 ? 0 : FastMath.HALF_PI;
        float scale = AMPLITUDE[i] * GAIN;
        FloatBuffer offsets = BufferUtils.createFloatBuffer(VERTICES * 3);
        FloatBuffer slopes = BufferUtils.createFloatBuffer(VERTICES * 3);
        FloatBuffer positions = grid.getFloatBuffer(Type.Position);
        for (int vertex = 0; vertex < VERTICES; vertex++) {
            float x = positions.get(3 * vertex);
            float z = positions.get(3 * vertex + 2);
            float phase = KX[i] * x + KZ[i] * z + shift;
            float gradient = -scale * FastMath.cos(phase);
            offsets.put(0).put(scale * FastMath.sin(phase)).put(0);
            slopes.put(KX[i] * gradient).put(0).put(KZ[i] * gradient);
        }
        MorphTarget target = new MorphTarget("Swell " + index);
        target.setBuffer(Type.Position, offsets.flip());
        target.setBuffer(Type.Normal, slopes.flip());
        grid.addMorphTarget(target);
        int start = Type.MorphTarget0.ordinal() + 2 * index;
        grid.setBuffer(Type.values()[start], 3, offsets);
        grid.setBuffer(Type.values()[start + 1], 3, slopes);
    }

    /**
     * Samples the same wave phases used to animate the surface.
     *
     * @param time
     *            race time in seconds
     * @param x
     *            world X in metres
     * @param z
     *            world Z in metres
     * @return surface height in metres
     */
    public static float height(float time, float x, float z) {
        float y = 0;
        for (int i = 0; i < AMPLITUDE.length; i++) {
            y += AMPLITUDE[i] * FastMath.sin(KX[i] * x + KZ[i] * z + time * FREQUENCY * RATE[i]);
        }
        return y;
    }

    private void waves(float t, float x, float z) {
        Channel.waterColor(-z, tint);
        float orbit = Channel.weight(-z, Channel.SPACE);
        float moon = Channel.weight(-z, Channel.MOON);
        float sea = Channel.weight(-z, Channel.SEA);
        Material surface = water.getMaterial();
        surface.setColor("BaseColor", tint);
        surface.setFloat("Metallic", .53f - .34f * sea - .3f * orbit);
        surface.setFloat("Roughness", .285f + .057f * sea + .081f * orbit);
        surface.setColor("Emissive", glow.set(.093f * moon + .082f * orbit, .095f * moon + .028f * orbit,
                .26f * moon + .4f * orbit, 1));
        water.setLocalTranslation(x, 0, z);
        for (int i = 0; i < AMPLITUDE.length; i++) {
            float phase = KX[i] * x + KZ[i] * z + t * FREQUENCY * RATE[i];
            weights[2 * i] = FastMath.cos(phase) / GAIN;
            weights[2 * i + 1] = FastMath.sin(phase) / GAIN;
        }
    }

    // The cockpit follows the water with inertia. Sample the bow, stern and
    // both chines in world space so turning into a swell changes the response.
    private float buoyancy(float dt, float time, float x, float z, float yaw, float speed) {
        float sin = FastMath.sin(yaw);
        float cos = FastMath.cos(yaw);
        float bow = height(time, x - 1.62f * sin, z - 1.62f * cos);
        float stern = height(time, x + 1.62f * sin, z + 1.62f * cos);
        float port = height(time, x - .78f * cos, z + .78f * sin);
        float starboard = height(time, x + .78f * cos, z - .78f * sin);
        float surface = (bow + stern + port + starboard) * .25f;
        float impact = 0;
        if (airborne) {
            lift.value += (lift.velocity - .5f * GRAVITY * dt) * dt;
            lift.velocity -= GRAVITY * dt;
            if (lift.velocity < 0 && lift.value <= surface) {
                if (lift.velocity < -1) {
                    impact = FastMath.clamp((-lift.velocity - 1) / 2.4f, 0, 1);
                }
                lift.value = surface;
                lift.velocity *= .24f;
                airborne = false;
                settleTime = 1.1f;
            }
        } else {
            settleTime -= dt;
            lift.follow(surface, dt, 28);
            // Launch only on a steep rising swell while the boat is planing.
            if (speed > 14 && settleTime <= 0 && surface > .125f && lift.value > .073f
                    && lift.velocity > .97f) {
                airborne = true;
                lift.velocity = Math.min(2.85f, 1.34f * lift.velocity + .022f * speed);
            }
        }
        float trim = airborne ? .055f * lift.velocity : FastMath.atan((bow - stern) / 3.24f);
        pitch.follow(trim, dt, 21);
        roll.follow(airborne ? 0 : FastMath.atan((starboard - port) / 1.56f), dt, 16);
        return impact;
    }

    float elevation() {
        return lift.value;
    }

    float pitch() {
        return pitch.value;
    }

    float roll() {
        return roll.value;
    }

    void rebase() {
        water.move(0, 0, Channel.LENGTH);
        for (ParticleEmitter[] group : new ParticleEmitter[][] { wake, spray }) {
            for (ParticleEmitter p : group) {
                for (Particle drop : p.getParticles()) {
                    drop.position.z += Channel.LENGTH;
                }
            }
        }
    }

    void reset() {
        lift.reset();
        pitch.reset();
        roll.reset();
        settleTime = 0;
        airborne = false;
        for (ParticleEmitter p : wake) {
            p.killAllParticles();
        }
        for (ParticleEmitter p : spray) {
            p.killAllParticles();
        }
    }

    float update(float dt, float time, float travel, float x, float yaw, float speed, boolean paused) {
        float impact = 0;
        if (!paused) {
            // Sample between rendered poses so a late frame cannot skip a crest.
            Vector3f from = water.getLocalTranslation();
            int steps = Math.max(1, (int) Math.ceil(dt * 50));
            for (int step = 1; step <= steps; step++) {
                float f = (float) step / steps;
                float px = FastMath.interpolateLinear(f, from.x, x);
                float pz = FastMath.interpolateLinear(f, from.z, -travel);
                impact = Math.max(impact, buoyancy(dt / steps, time - (1 - f) * dt, px, pz, yaw, speed));
            }
            waves(time, x, -travel);
        }
        float sin = FastMath.sin(yaw);
        float cos = FastMath.cos(yaw);
        for (int i = 0; i < wake.length; i++) {
            ParticleEmitter p = wake[i];
            p.setEnabled(!paused);
            int side = i == 0 ? -1 : 1;
            float px = x + sin * 1.74f + side * cos * .73f;
            float pz = -travel + cos * 1.74f - side * sin * .73f;
            p.setLocalTranslation(px, .09f + height(time, px, pz), pz);
            p.setParticlesPerSec(airborne ? 0 : speed * 6.5f);
            jet.set(side * speed * .32f * cos + 1.4f * sin, .59f + .018f * speed,
                    1.4f * cos - side * speed * .32f * sin);
            p.getParticleInfluencer().setInitialVelocity(jet);

            ParticleEmitter burst = spray[i];
            burst.setEnabled(!paused);
            if (impact > 0) {
                // Spread a fan along each chine. The leading edge carries more forward momentum.
                for (int band = 0; band < 3; band++) {
                    float along = .9f - .63f * band;
                    float out = side * (4 + 5 * impact + band);
                    float forward = speed * (.71f - .16f * band);
                    burst.setLocalTranslation(x - along * sin + side * .76f * cos, lift.value + .08f,
                            -travel - along * cos - side * .76f * sin);
                    jet.set(out * cos - forward * sin, 4 + 4 * impact - band, -out * sin - forward * cos);
                    burst.getParticleInfluencer().setInitialVelocity(jet);
                    burst.setStartSize(.19f + impact * .19f);
                    burst.emitParticles(6 + Math.round(10 * impact));
                }
            }
        }
        return impact;
    }

    private static final class Spring {
        private float value;
        private float velocity;

        private void reset() {
            value = velocity = 0;
        }

        // Closed-form critically damped step, stable even when a frame is late.
        private void follow(float target, float dt, float rate) {
            float decay = FastMath.exp(-rate * dt);
            float offset = value - target;
            float impulse = velocity + rate * offset;
            value = target + (offset + impulse * dt) * decay;
            velocity = (velocity - rate * impulse * dt) * decay;
        }
    }
}

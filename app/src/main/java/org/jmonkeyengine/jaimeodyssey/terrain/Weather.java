package org.jmonkeyengine.jaimeodyssey.terrain;

import com.jme3.asset.AssetManager;
import com.jme3.effect.ParticleEmitter;
import com.jme3.effect.ParticleMesh;
import com.jme3.effect.shapes.EmitterBoxShape;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.texture.Image;
import com.jme3.texture.Image.Format;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import java.nio.ByteBuffer;

/**
 * A single sky shader blends the daylight cube, weather and orbital sky.
 */
public final class Weather {
    private final Material sky;
    private final Vector4f climate = new Vector4f();
    private final Vector2f orbit = new Vector2f();
    private final ParticleEmitter snow;
    private final ParticleEmitter rain;
    private final ParticleEmitter embers;

    Weather(AssetManager assets, Node root, Geometry dome) {
        sky = new Material(assets, "MatDefs/Sunwake/Journey.j3md");
        sky.setTexture("Texture", dome.getMaterial().getTextureParam("Texture").getTextureValue());
        sky.setVector3("NormalScale", new Vector3f(-1, -1, -1));
        sky.setVector4("Climate", climate);
        sky.setVector2("Orbit", orbit);
        dome.setMaterial(sky);
        snow = emitter(assets, "Snow", .067f, -4.7f, new ColorRGBA(.95f, .98f, 1, .95f));
        rain = emitter(assets, "Rain", .38f, -28, new ColorRGBA(.7f, .86f, 1, .46f));
        embers = emitter(assets, "Embers", .066f, 2.8f, new ColorRGBA(1, .26f, .05f, .9f));
        for (ParticleEmitter p : new ParticleEmitter[] { snow, rain, embers }) {
            root.attachChild(p);
        }
    }

    /**
     * @param stretch
     *            vertical elongation of a particle
     * @return a soft alpha mask for the particle material
     */
    public static Texture2D sprite(float stretch) {
        ByteBuffer pixels = BufferUtils.createByteBuffer(32 * 32 * 4);
        for (int j = 0; j < 32; ++j) {
            for (int i = 0; i < 32; ++i) {
                float x = (i - 15.5f) / 16;
                float y = (j - 15.5f) / 16;
                float alpha = FastMath.clamp(1 - x * x * stretch * stretch - y * y, 0, 1);
                pixels.put((byte) 255).put((byte) 255).put((byte) 255).put((byte) (255 * alpha));
            }
        }
        return new Texture2D(new Image(Image.Format.RGBA8, 32, 32, pixels.flip(), ColorSpace.Linear));
    }

    private static ParticleEmitter emitter(AssetManager assets, String name, float radius, float speed,
            ColorRGBA color) {
        boolean streak = speed < -10;
        ParticleEmitter p = new ParticleEmitter(name, ParticleMesh.Type.Triangle, 1600);
        Material m = new Material(assets, "Common/MatDefs/Misc/Particle.j3md");
        m.setTexture("Texture", sprite(streak ? 11 : 1));
        m.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Alpha);
        m.getAdditionalRenderState().setDepthWrite(false);
        p.setMaterial(m);
        p.setInWorldSpace(true);
        p.setShape(new EmitterBoxShape(new Vector3f(-15, 0, -38), new Vector3f(15, 2, 6)));
        p.setGravity(0, 0, 0);
        p.getParticleInfluencer().setInitialVelocity(new Vector3f(streak ? -4 : 1.6f, speed, 0));
        p.getParticleInfluencer().setVelocityVariation(streak ? .035f : .23f);
        p.setFacingVelocity(false);
        p.setStartColor(color);
        p.setEndColor(new ColorRGBA(color.r, color.g, color.b, .12f));
        p.setStartSize(radius);
        p.setEndSize(radius * .78f);
        p.setLowLife(streak ? .5f : 2.65f);
        p.setHighLife(streak ? .58f : 3.4f);
        p.setParticlesPerSec(0);
        return p;
    }

    void update(float travel, float x, boolean paused) {
        float cold = Channel.weight(travel, Channel.SNOW);
        float storm = Channel.weight(travel, Channel.CITY);
        float ash = Channel.weight(travel, Channel.RUINS);
        float stars = Channel.weight(travel, Channel.SPACE);
        float night = Channel.weight(travel, Channel.MOON) + stars;
        sky.setVector4("Climate", climate.set(cold, storm, ash, 0));
        sky.setVector2("Orbit", orbit.set(night, stars));
        snow.setEnabled(!paused);
        rain.setEnabled(!paused);
        embers.setEnabled(!paused);
        if (paused) {
            return;
        }
        snow.setLocalTranslation(x, 11, -travel - 15);
        rain.setLocalTranslation(x, 12, -travel);
        embers.setLocalTranslation(x, .12f, -travel - 11);
        snow.setParticlesPerSec(570 * cold);
        rain.setParticlesPerSec(2650 * storm);
        embers.setParticlesPerSec(135 * ash + 82 * stars);
        embers.setStartColor(
                stars > ash ? new ColorRGBA(.2f, .8f, 1, .94f) : new ColorRGBA(1, .22f, .04f, .89f));
    }

    void reset() {
        snow.killAllParticles();
        rain.killAllParticles();
        embers.killAllParticles();
    }
}

package org.jmonkeyengine.jaimeodyssey.terrain;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.shape.Box;
import com.jme3.util.mikktspace.MikktspaceTangentGenerator;
import java.util.IdentityHashMap;

/**
 * Reusable schools swim in world space with the current. Only submerged groups wrap around.
 */
final class Shoals {
    private static final int GROUPS = 6;
    private static final int COUNT = 5;
    private static final int[] TINT = { 0xffcd39, 0x7fdb9a, 0x8acbff, 0xff9f42, 0xe89584, 0xbbefff, 0x8aa3b0,
            0xf58442, 0xaaedff, 0xff87f5 };
    private final Spatial[] schools = new Spatial[COUNT * GROUPS];
    private final Material[] scales = new Material[2];
    private final Geometry bed;
    private final ColorRGBA color = new ColorRGBA();
    private final ColorRGBA floorTint = new ColorRGBA();
    private final ColorRGBA light = new ColorRGBA();

    Shoals(AssetManager assets, Node world, Surfaces surfaces, boolean instancing) {
        Box floor = new Box(210, .4f, 290);
        floor.scaleTextureCoordinates(new Vector2f(105, 145));
        MikktspaceTangentGenerator.generate(floor);
        bed = new Geometry("Sand and silt", floor);
        bed.setMaterial(surfaces.make("Gravel", 0x548875, 1, 0));
        world.attachChild(bed);
        Node fish = Riverbanks.group("Schools", instancing);
        IdentityHashMap<Material, Material> variants = new IdentityHashMap<>();
        for (int type = 0; type < 2; type++) {
            Spatial original = assets
                    .loadModel(type == 0 ? "Models/Sunwake/Shoal.glb" : "Models/Sunwake/Ray.glb");
            for (int i = 0; i < COUNT * GROUPS; i++) {
                if (i / COUNT % 2 != type) {
                    continue;
                }
                schools[i] = original.clone(false);
                fish.attachChild(schools[i]);
            }
        }
        Riverbanks.batch(fish, variants);
        for (int i = 0; i < 2; i++) {
            int type = i;
            schools[type * COUNT].depthFirstTraversal((Spatial s) -> {
                if (s instanceof Geometry) {
                    scales[type] = ((Geometry) s).getMaterial();
                }
            });
            scales[i].setFloat("EmissiveIntensity", 1f);
            scales[i].setColor("Emissive", ColorRGBA.Black);
        }
        world.attachChild(fish);
    }

    void update(float travel, float time) {
        float space = Channel.weight(travel, Channel.SPACE);
        float moon = Channel.weight(travel, Channel.MOON);
        float sea = Channel.weight(travel, Channel.SEA);
        float rays = FastMath.clamp(moon + space + .7f * sea, 0, 1);
        Channel.waterColor(travel, floorTint);
        bed.getMaterial().setColor("BaseColor", floorTint.multLocal(.22f).setAlpha(1));
        bed.setLocalTranslation(0, -4.3f - space * 62, -Math.round(travel / 8) * 8 - 180);
        bed.setCullHint(space > .94f ? Spatial.CullHint.Always : Spatial.CullHint.Inherit);

        int region = Channel.region(travel);
        color.set(Coast.color(TINT[region]));
        int left = (region + TINT.length - 1) % TINT.length;
        int right = (region + 1) % TINT.length;
        color.interpolateLocal(Coast.color(TINT[left]), Channel.weight(travel, left));
        color.interpolateLocal(Coast.color(TINT[right]), Channel.weight(travel, right));
        for (int type = 0; type < 2; type++) {
            scales[type].setColor("BaseColor", color);
            float glow = .25f + .72f * (moon + space);
            scales[type].setColor("Emissive", light.set(color.r * glow, color.g * glow, color.b * glow, 1));
        }
        for (int g = 0; g < GROUPS; g++) {
            float cycle = Channel.LENGTH / 100f;
            float drift = g * cycle / GROUPS + time * cycle / (FastMath.TWO_PI * 10) - travel;
            float ahead = drift - cycle * FastMath.floor(drift / cycle) - 9;
            float s = travel + ahead;
            float a = g * 1.47f + .68f * time;
            float lane = 6.7f * FastMath.sin(a);
            float heading = 1.3f * FastMath.cos(a);
            for (int k = 0; k < COUNT; k++) {
                int i = g * COUNT + k;
                float wiggle = FastMath.sin(time * 6 + i * 1.8f);
                float x = lane + (k % 3 - 1) * 1.86f + .14f * wiggle;
                float z = -s + k * 1.02f;
                float depth = .69f + .12f * (i % 3) + .1f * FastMath.sin(time * 2 + i);
                int type = g % 2;
                float size = .79f + .113f * (i % 4);
                size *= type == 1 ? .02f + rays * 1.17f : 1 - rays * .7f;
                size *= FastMath.clamp((40 - ahead) * .17f, .01f, 1);
                Spatial fish = schools[i];
                fish.setLocalScale(size);
                fish.setLocalTranslation(Channel.center(-z) + x, -depth, z);
                fish.setLocalRotation(fish.getLocalRotation().fromAngles(.06f * wiggle,
                        -heading + .16f * wiggle, (type == 1 ? .23f : .07f) * wiggle));
            }
        }
    }
}

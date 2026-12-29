package org.jmonkeyengine.jaimeodyssey.terrain;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.texture.Texture;
import java.util.HashMap;
import java.util.Map;

/**
 * One set of albedo, tangent normal and packed AO/roughness/metal maps per surface.
 */
final class Surfaces {
    private final AssetManager assets;
    private final Map<String, Material> bases = new HashMap<>();

    Surfaces(AssetManager assets) {
        this.assets = assets;
    }

    Texture tile(String name, int anisotropy) {
        Texture t = assets.loadTexture("Textures/Sunwake/" + name + ".jpg");
        t.setWrap(Texture.WrapMode.Repeat);
        t.setMinFilter(Texture.MinFilter.Trilinear);
        t.setAnisotropicFilter(anisotropy);
        return t;
    }

    Material make(String surface, int tint, float roughness, float metallic) {
        Material base = bases.get(surface);
        if (base == null) {
            base = new Material(assets, "Common/MatDefs/Light/PBRLighting.j3md");
            base.setTexture("BaseColorMap", tile(surface, 2));
            base.setTexture("NormalMap", tile(surface + "Normal", 2));
            base.setTexture("MetallicRoughnessMap", tile(surface + "ORM", 2));
            base.setBoolean("AoPackedInMRMap", true);
            base.setFloat("NormalType", 1);
            bases.put(surface, base);
        }
        Material result = base.clone();
        result.setColor("BaseColor", Coast.color(tint));
        result.setFloat("Metallic", metallic);
        result.setFloat("Roughness", roughness);
        return result;
    }

    Material colored(String surface) {
        Material m = make(surface, 0xffffff, 1, 1);
        m.setBoolean("UseVertexColor", true);
        return m;
    }
}

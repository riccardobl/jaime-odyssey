package org.jmonkeyengine.jaimeodyssey.terrain;

import com.jme3.asset.AssetManager;
import com.jme3.environment.baker.IBLGLEnvBakerLight;
import com.jme3.light.LightProbe;
import com.jme3.material.Material;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.shape.Quad;
import com.jme3.texture.Image;
import com.jme3.texture.Image.Format;

/**
 * Bake one shared PBR environment from a miniature river away from the race.
 */
final class RiverLight {
    private static final float FLOOR = -256;

    private RiverLight() {
    }

    static LightProbe bake(AssetManager assets, RenderManager renderer, ViewPort main, Node sample,
            Spatial sky) {
        // Narrow and lengthen the sample to fill the sides of the probe
        // with foliage and retain a sliver of sky along the racing line.
        sample.setLocalScale(.81f, 1, 1.94f);
        sample.attachChild(sky.clone(false));
        Geometry pool = new Geometry("Water below probe", new Quad(136, 136));
        Material material = new Material(assets, "Common/MatDefs/Misc/Unshaded.j3md");
        material.setColor("Color", Coast.color(0x12514c));
        pool.setMaterial(material);
        pool.rotate(-FastMath.HALF_PI, 0, 0);
        pool.setLocalTranslation(-68, 0, 68);
        sample.attachChild(pool);
        sample.setLocalTranslation(0, FLOOR, 0);
        sample.updateGeometricState();

        IBLGLEnvBakerLight baker = new IBLGLEnvBakerLight(renderer, assets, Image.Format.RGBA8,
                Image.Format.Depth, 256, 128);
        try {
            baker.setTexturePulling(false);
            baker.setSphericalHarmonicsFastPathSampleCount(1024);
            baker.bakeEnvironment(sample, new Vector3f(0, FLOOR + 2, 0), .1f, 130, null);
            baker.bakeSpecularIBL();
            baker.bakeSphericalHarmonicsCoefficients();
            LightProbe probe = new LightProbe();
            probe.setPrefilteredMap(baker.getSpecularIBL());
            probe.setNbMipMaps(baker.getSpecularIBL().getImage().getMipMapSizes().length);
            probe.setShCoeffs(baker.getSphericalHarmonicsCoefficients());
            probe.setPosition(Vector3f.ZERO);
            probe.getArea().setRadius(100000);
            probe.setReady(true);
            System.out.println(
                    "SUNWAKE_PROBE mips=" + probe.getNbMipMaps() + " diffuse=" + probe.getShCoeffs()[0]);
            return probe;
        } finally {
            renderer.getRenderer().setFrameBuffer(main.getOutputFrameBuffer());
            renderer.setCamera(main.getCamera(), false);
            baker.clean();
        }
    }
}

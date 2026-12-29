package org.jmonkeyengine.jaimeodyssey.terrain;

import com.jme3.asset.AssetManager;
import com.jme3.light.LightList;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.renderer.Caps;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.Renderer;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Geometry;
import com.jme3.texture.FrameBuffer;
import com.jme3.texture.Texture;

/**
 * Depth-writing PBR leaves. Coverage is scoped to the current draw, including instanced draws.
 */
final class FoliageMaterial extends Material {
    private static final float CUTOUT = .42f;
    private static final float COVERAGE = .09f;
    private final ViewPort scene;
    private boolean multisampled;

    FoliageMaterial(AssetManager assets, Surfaces surfaces, ViewPort scene) {
        super(assets, "Common/MatDefs/Light/PBRLighting.j3md");
        this.scene = scene;
        Texture spray = assets.loadTexture("Textures/Sunwake/Sprays.png");
        spray.setMinFilter(Texture.MinFilter.Trilinear);
        spray.setAnisotropicFilter(4);
        setTexture("BaseColorMap", spray);
        setTexture("NormalMap", surfaces.tile("SpraysNormal", 4));
        setTexture("MetallicRoughnessMap", surfaces.tile("SpraysORM", 4));
        setBoolean("AoPackedInMRMap", true);
        setBoolean("UseVertexColor", true);
        setFloat("NormalType", 1f);
        setFloat("NormalScale", .58f);
        setFloat("Metallic", 0f);
        setFloat("Roughness", 1f);
        setFloat("AlphaDiscardThreshold", CUTOUT);
        getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);
    }

    @Override
    public void render(Geometry geometry, LightList lights, RenderManager manager) {
        Renderer renderer = manager.getRenderer();
        // The WebGL canvas override is single-sampled. Use the actual scene
        // target selected by FilterPostProcessor, excluding probe and shadow passes.
        FrameBuffer target = scene.getOutputFrameBuffer();
        boolean coverage = manager.getCurrentCamera() == scene.getCamera()
                && manager.getForcedTechnique() == null && target != null && target.getSamples() > 1
                && renderer.getCaps().contains(Caps.Multisample);
        if (coverage != multisampled) {
            setFloat("AlphaDiscardThreshold", coverage ? COVERAGE : CUTOUT);
            multisampled = coverage;
        }
        if (!coverage) {
            super.render(geometry, lights, manager);
            return;
        }
        renderer.setAlphaToCoverage(true);
        try {
            super.render(geometry, lights, manager);
        } finally {
            renderer.setAlphaToCoverage(false);
        }
    }
}

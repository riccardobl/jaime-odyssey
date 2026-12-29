package org.jmonkeyengine.jaimeodyssey.terrain;

import com.jme3.asset.AssetManager;
import com.jme3.light.DirectionalLight;
import com.jme3.light.LightProbe;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.post.FilterPostProcessor;
import com.jme3.post.filters.FXAAFilter;
import com.jme3.post.filters.KHRToneMapFilter;
import com.jme3.post.filters.LightScatteringFilter;
import com.jme3.post.ssao.SSAOFilter;
import com.jme3.renderer.Renderer;
import com.jme3.renderer.RendererException;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Node;
import com.jme3.shadow.CompareMode;
import com.jme3.shadow.DirectionalLightShadowRenderer;
import com.jme3.shadow.EdgeFilteringMode;
import com.jme3.texture.FrameBuffer;
import com.jme3.texture.Image.Format;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jmonkeyengine.jaimeodyssey.JaimeOdyssey;

/**
 * All passes share the sunset direction sampled from the forward cubemap face.
 */
public final class RaceLighting {
    private static final Logger LOGGER = Logger.getLogger(RaceLighting.class.getName());
    private final Renderer renderer;
    private final ViewPort view;
    private final Node root;
    private final Vector3f sunPosition = new Vector3f();
    private final DirectionalLight sun;
    private final DirectionalLightShadowRenderer shadows;
    private final SSAOFilter occlusion = new SSAOFilter(1.7f, 1.25f, .29f, .12f);
    private final LightScatteringFilter rays = new LightScatteringFilter(sunPosition);
    private final FilterPostProcessor post;
    private LightProbe probe;
    private boolean casting;
    private boolean environment = true;

    RaceLighting(AssetManager assets, ViewPort view, Node root, JaimeOdyssey game, int samples) {
        renderer = game.getRenderer();
        this.view = view;
        this.root = root;
        sun = new DirectionalLight(new Vector3f(.27f, -.18f, 1).normalizeLocal(),
                new ColorRGBA(2.28f, 1.98f, 1.55f, 1));
        root.addLight(sun);
        root.addLight(new DirectionalLight(new Vector3f(-.5f, -.73f, -.83f).normalizeLocal(),
                new ColorRGBA(1.12f, 1.25f, 1.36f, 1)));
        shadows = new DirectionalLightShadowRenderer(assets, 1536, 1);
        shadows.setLight(sun);
        shadows.setShadowCompareMode(CompareMode.Software);
        shadows.setEdgeFilteringMode(EdgeFilteringMode.PCF4);
        shadows.setShadowIntensity(.46f);
        shadows.setShadowZExtend(62);
        shadows.setShadowZFadeLength(20);
        shadows.setEnabledStabilization(true);

        post = new FilterPostProcessor(assets);
        post.setFrameBufferFormat(renderer.getBestColorTargetFormat(true, false, false));
        // Keep the four menu presets stable even if the settings file contains an invalid count.
        setSamples(samples == 1 || samples == 2 || samples == 8 ? samples : 4);
        occlusion.setApproximateNormals(true);
        post.addFilter(occlusion);
        rays.setNbSamples(22);
        rays.setLightDensity(.61f);
        rays.setEnabled(false);
        post.addFilter(rays);
        // Preserve the colours of bright glints before FXAA evaluates luminance.
        KHRToneMapFilter tone = new KHRToneMapFilter();
        tone.setExposure(new Vector3f(.28f, .28f, .28f));
        post.addFilter(tone);
        post.addFilter(new FXAAFilter());

    }

    /**
     * Adds the race passes in shadow, scene and post-processing order.
     */
    public void attach() {
        if (casting) {
            view.addProcessor(shadows);
        }
        view.addProcessor(post);
    }

    /**
     * Releases viewport resources when the mode leaves the screen.
     */
    public void detach() {
        if (casting) {
            view.removeProcessor(shadows);
        }
        view.removeProcessor(post);
    }

    Format colorFormat() {
        return post.getDefaultPassTextureFormat();
    }

    /**
     * @return requested scene sample count, or one when disabled
     */
    public int samples() {
        return post.getNumSamples();
    }

    /**
     * Cycles through Off, 2x, 4x and 8x. The renderer caps renderbuffer allocations on each device.
     */
    public void cycleMsaa() {
        int next = samples() == 8 ? 1 : samples() * 2;
        setSamples(next);
        if (next > 1 && post.isInitialized()) {
            // Allocate the new scene target while the menu can still reflect a failed allocation.
            FrameBuffer previous = renderer.getCurrentFrameBuffer();
            try {
                bindTarget(view.getOutputFrameBuffer());
            } finally {
                renderer.setFrameBuffer(previous);
            }
        }
    }

    /**
     * @param target
     *            preload or scene framebuffer ready for rendering
     * @return false if the renderer rejected the multisampled target and a single-sample retry is needed
     */
    boolean bindTarget(FrameBuffer target) {
        try {
            renderer.setFrameBuffer(target);
            return true;
        } catch (IllegalStateException | RendererException failure) {
            if (target.getSamples() <= 1) {
                throw failure;
            }
            LOGGER.log(Level.WARNING, "Cannot allocate the multisampled target. Disabling MSAA.", failure);
            setSamples(1);
            return false;
        }
    }

    private void setSamples(int samples) {
        // Only the scene needs MSAA. The canvas receives a full-screen blit.
        post.setNumSamples(samples);
        if (post.isInitialized()) {
            post.reshape(view, view.getRenderTargetWidth(), view.getRenderTargetHeight());
        }
        System.out.println("SUNWAKE_MSAA " + samples);
    }

    void setProbe(LightProbe probe) {
        this.probe = probe;
        root.addLight(probe);
    }

    /**
     * Adjusts the sunlight after the chase camera has moved.
     *
     * @param travel
     *            downstream position in metres
     */
    public void update(float travel) {
        float sea = Channel.weight(travel, Channel.SEA);
        float cold = Channel.weight(travel, Channel.ALPINE) + Channel.weight(travel, Channel.SNOW);
        float rust = Channel.weight(travel, Channel.RUINS);
        float dark = Channel.weight(travel, Channel.SPACE) + Channel.weight(travel, Channel.MOON);
        float evening = Channel.weight(travel, Channel.CITY);
        sun.getColor().set(2.28f - cold * .32f - 1.22f * dark + .52f * rust,
                1.98f + .29f * sea - .72f * evening - 1.2f * (rust + dark),
                1.55f + .72f * sea + .8f * cold - .47f * evening + dark * .79f - rust * 1.2f, 1);
        sunPosition.set(sun.getDirection()).multLocal(-1000).addLocal(view.getCamera().getLocation());
    }

    /**
     * @param index
     *            menu entry for shadows, ambient occlusion, rays or the probe
     * @return whether the corresponding pass or light is active
     */
    public boolean enabled(int index) {
        switch (index) {
            case 0:
                return casting;
            case 1:
                return occlusion.isEnabled();
            case 2:
                return rays.isEnabled();
            case 3:
                return environment;
            default:
                throw new IllegalArgumentException();
        }
    }

    /**
     * @param index
     *            menu entry for shadows, ambient occlusion, rays or the probe
     */
    public void toggle(int index) {
        boolean on = !enabled(index);
        switch (index) {
            case 0:
                // The shadow pass must precede the post-processing chain.
                if (view.getProcessors().contains(post)) {
                    if (on) {
                        view.getProcessors().add(0, shadows);
                    } else {
                        view.removeProcessor(shadows);
                    }
                }
                casting = on;
                break;
            case 1:
                occlusion.setEnabled(on);
                break;
            case 2:
                rays.setEnabled(on);
                break;
            case 3:
                if (on) {
                    root.addLight(probe);
                } else {
                    root.removeLight(probe);
                }
                environment = on;
                break;
            default:
                throw new IllegalArgumentException();
        }
        System.out.println("SUNWAKE_EFFECT " + index + " " + on);
    }
}

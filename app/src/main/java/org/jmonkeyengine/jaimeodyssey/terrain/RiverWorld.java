package org.jmonkeyengine.jaimeodyssey.terrain;

import com.jme3.app.Application;
import com.jme3.asset.AssetManager;
import com.jme3.light.AmbientLight;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Quaternion;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import org.jmonkeyengine.jaimeodyssey.JaimeOdyssey;

/**
 * Owns the river surface, scenery, weather and light probe for a single course.
 */
public final class RiverWorld {
    private final Quaternion hullRotation = new Quaternion();
    private final Coast coast;
    private final RaceLighting lighting;
    private final River river;
    private final Riverbanks banks;
    private final Shoals shoals;
    private final Weather weather;
    private RacePreload preload;

    /**
     * Builds the reusable course sections and captures the environment before the first frame.
     *
     * @param app
     *            active renderer and asset manager
     * @param root
     *            detached race scene
     * @param samples
     *            requested scene sample count
     * @param instancing
     *            whether the renderer supports hardware instancing
     */
    public RiverWorld(JaimeOdyssey app, Node root, int samples, boolean instancing) {
        AssetManager assets = app.getAssetManager();
        ViewPort view = app.getViewPort();
        view.setBackgroundColor(Coast.color(0x365735));
        lighting = new RaceLighting(assets, view, root, app, samples);
        coast = new Coast(assets, view);
        Spatial sky = coast.sky(root);
        river = new River(assets, root, coast.surfaces);
        root.addLight(new AmbientLight(ColorRGBA.White));

        // Collect the off-screen meshes as the riverbanks generate each bend.
        shoals = new Shoals(assets, root, coast.surfaces, instancing);
        preload = new RacePreload(instancing, lighting);
        banks = new Riverbanks(assets, app.getRenderManager(), coast, root, view, sky, lighting, instancing,
                preload);
        weather = new Weather(assets, root, (Geometry) sky);
    }

    /**
     * @return shared models and materials for this course
     */
    public Coast coast() {
        return coast;
    }

    /**
     * @return lighting and post-processing controls for this course
     */
    public RaceLighting lighting() {
        return lighting;
    }

    /**
     * Warms the renderer with the scene and all variants, then releases the staging meshes.
     *
     * @param app
     *            current application
     * @param root
     *            race scene with lights
     * @param opponents
     *            regional raider models
     * @param pickups
     *            regional fruit models
     */
    public void preload(Application app, Node root, Node opponents, Node pickups) {
        preload.run(app.getRenderManager(), app.getViewPort(), root, opponents, pickups);
        preload = null;
    }

    /**
     * Resets water motion and weather at the dock.
     */
    public void reset() {
        river.reset();
        weather.reset();
    }

    /**
     * Wraps the visible river with the physics coordinate system.
     */
    public void rebase() {
        river.rebase();
        banks.rebase();
    }

    /**
     * Moves the visible river window and places the hull on the sampled waves.
     *
     * @param boat
     *            hull to position
     * @param dt
     *            elapsed frame time in seconds
     * @param time
     *            simulation time in seconds
     * @param travel
     *            interpolated downstream distance in metres
     * @param x
     *            world X coordinate of the hull
     * @param yaw
     *            hull heading in radians
     * @param pitch
     *            pitch from acceleration in radians
     * @param roll
     *            roll from steering and collisions in radians
     * @param speed
     *            forward speed in metres per second
     * @param paused
     *            whether the water and weather are frozen
     * @return landing intensity, zero when the boat did not land
     */
    public float update(Node boat, float dt, float time, float travel, float x, float yaw, float pitch,
            float roll, float speed, boolean paused) {
        float impact = river.update(dt, time, travel, x, yaw, speed, paused);
        boat.setLocalTranslation(x, -.026f + river.elevation(), -travel);
        boat.setLocalRotation(hullRotation.fromAngles(pitch + river.pitch(), yaw, roll + river.roll()));
        banks.update(travel);
        shoals.update(travel, time);
        weather.update(travel, x, paused);
        return impact;
    }
}

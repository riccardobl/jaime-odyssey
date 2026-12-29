package org.jmonkeyengine.jaimeodyssey.race;

import com.jme3.asset.AssetManager;
import com.jme3.bullet.PhysicsSpace;
import com.jme3.material.Material;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.renderer.Caps;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import org.jmonkeyengine.jaimeodyssey.JaimeOdyssey;
import org.jmonkeyengine.jaimeodyssey.player.BoatMotion;
import org.jmonkeyengine.jaimeodyssey.player.DriverControl;
import org.jmonkeyengine.jaimeodyssey.player.Stunt;
import org.jmonkeyengine.jaimeodyssey.terrain.Channel;
import org.jmonkeyengine.jaimeodyssey.terrain.Coast;
import org.jmonkeyengine.jaimeodyssey.terrain.RaceLighting;
import org.jmonkeyengine.jaimeodyssey.terrain.RiverWorld;

/**
 * Owns the scene graph and presents the interpolated results of the race simulation.
 */
final class RaceScene {
    private static final int[] PAINT = { 0xff762b, 0xff3559, 0x04cfaf, 0x318cff, 0xb96cff, 0xffd73d };
    private static final float[] HUES = { 0, -.052f, .422f, .593f, .732f, .104f };
    private final Node root = new Node("River course");
    private final Node boat = new Node("Racer");
    private final RaceCamera camera = new RaceCamera();
    private final Quaternion rotation = new Quaternion();
    private final Bananas.Bunch[] spilled = new Bananas.Bunch[3];
    private final DriverControl driver;
    private final BoatModules modules;
    private final RiverWorld world;
    private final Stunt stunt;
    private final BoatMotion motion;
    private Material hullPaint;
    private int paint;
    private int lost;
    final GhostFleet ghosts;
    final RaceLighting lighting;
    final RaceAudio audio;
    final Course course;
    final Obstacles obstacles;
    final Raider raider;

    /**
     * @param app
     *            initialized game host
     * @param preferences
     *            saved paint, sound and lighting choices
     * @param physics
     *            fixed-step race space
     * @param motion
     *            current hull dynamics
     * @param stunt
     *            flight and landing state
     */
    RaceScene(JaimeOdyssey app, RaceSettings preferences, PhysicsSpace physics, BoatMotion motion,
            Stunt stunt) {
        this.motion = motion;
        this.stunt = stunt;
        AssetManager assetManager = app.getAssetManager();
        boolean instancing = app.getRenderer().getCaps().contains(Caps.MeshInstancing);
        world = new RiverWorld(app, root, preferences.number("Samples", 1), instancing);
        lighting = world.lighting();
        Coast coast = world.coast();
        ghosts = new GhostFleet(assetManager, coast, root, app.getSettings().getString("GhostHost"));

        // The hull owns the wheel and the driver. Only the enamel receives the selected hue.
        Spatial hullModel = assetManager.loadModel("Models/Sunwake/Racer.glb");
        boat.attachChild(hullModel);
        hullModel.depthFirstTraversal((Spatial s) -> {
            if (s instanceof Geometry && s.getName().startsWith("Enamel")) {
                hullPaint = ((Geometry) s).getMaterial();
            }
        });
        int selected = preferences.number("Paint", 0);
        choosePaint(selected >= 0 && selected < PAINT.length ? selected : 0);
        Node wheel = coast.wheel();
        Spatial model = assetManager.loadModel("Models/Sunwake/Jaime.glb");
        Node seat = new Node("Jaime");
        driver = new DriverControl(model, wheel, stunt);
        seat.addControl(driver);
        seat.attachChild(model);
        boat.attachChild(seat);
        boat.attachChild(wheel);
        boat.setShadowMode(ShadowMode.CastAndReceive);
        root.attachChild(boat);
        RaceKit kit = new RaceKit(assetManager);
        raider = new Raider(kit);
        root.attachChild(raider.model());
        modules = new BoatModules(assetManager, root, boat, driver.head(), kit);

        // The kit shares meshes between equipment, regional fruit and opponents.
        Bananas bunch = new Bananas(coast.bananas(), kit);
        kit.checkAssignments();
        course = new Course(coast, root, instancing, bunch);
        for (int i = 0; i < spilled.length; i++) {
            spilled[i] = bunch.new Bunch();
            spilled[i].scale(.65f);
            boat.attachChild(spilled[i]);
        }
        obstacles = new Obstacles(coast, root, physics);
        audio = new RaceAudio(assetManager, preferences);
        preferences.restoreEffects(lighting);

        // Warm up every variant before the launcher hands over the first frame.
        world.preload(app, root, raider.templates, bunch.templates);
    }

    int boatTriangles() {
        return boat.getTriangleCount();
    }

    void attach(Node parent) {
        parent.attachChild(root);
        lighting.attach();
        audio.start();
    }

    void detach() {
        audio.stop();
        lighting.detach();
        root.removeFromParent();
    }

    void reset() {
        lost = 0;
        camera.reset();
        world.reset();
        raider.reset();
        modules.reset();
        course.reset();
        obstacles.reset();
    }

    void rebase() {
        obstacles.rebase();
        course.rebase();
        raider.rebase();
        world.rebase();
    }

    static int paintCount() {
        return PAINT.length;
    }

    static int paintColor(int index) {
        return PAINT[index];
    }

    int selectedPaint() {
        return paint;
    }

    void choosePaint(int index) {
        paint = index;
        hullPaint.setVector3("HSVOffset", new Vector3f(HUES[index], 0, 0));
        System.out.println("SUNWAKE_PAINT " + paint);
    }

    void spill(int count, float distance) {
        lost = count;
        for (Bananas.Bunch bunch : spilled) {
            bunch.at(distance);
        }
    }

    private void updateSpill() {
        for (int i = 0; i < spilled.length; i++) {
            boolean visible = i < lost && stunt.recovery() > 0;
            spilled[i].setCullHint(visible ? Spatial.CullHint.Inherit : Spatial.CullHint.Always);
            if (visible) {
                float f = 1 - stunt.recovery();
                spilled[i].setLocalTranslation((i == 0 ? -1 : i == 1 ? 1 : .22f) * (1 + 2.4f * f),
                        1 + f * (4 + i - 8 * f), 1.25f + 4.5f * f);
                spilled[i].setLocalRotation(rotation.fromAngles(f * 9, f * 6 + i, .6f));
            }
        }
    }

    /**
     * Renders one sample between two completed simulation ticks.
     *
     * @param cam
     *            application camera
     * @param dt
     *            capped frame time in seconds
     * @param time
     *            race clock in seconds
     * @param boatX
     *            channel-relative hull position in metres
     * @param travel
     *            downstream distance in metres
     * @param lateral
     *            sideways speed in metres per second
     * @param running
     *            whether the race has started
     * @param paused
     *            whether the pause menu is open
     * @return the closest threat's steering warning, or an empty string
     */
    String present(Camera cam, float dt, float time, float boatX, float travel, float lateral,
            boolean running, boolean paused) {
        float speed = motion.speed();
        float intro = camera.follow(cam, dt, time, boatX, travel, lateral, speed, running, paused);

        // Position the hull using the same waves that move the floating obstacles.
        float yaw = Channel.yaw(travel) - .020f * lateral;
        float impact = world.update(boat, dt, time, travel, Channel.center(travel) + boatX, yaw,
                motion.acceleration() * .0039f, raider.roll() - .009f * lateral, speed, paused);
        if (impact > 0 && running) {
            audio.land(impact);
            System.out.println("SUNWAKE_LANDING " + impact);
        }

        // Animate the visible course and queue the driver pose for the scene's logical update.
        raider.render(time);
        audio.update(running ? speed : 0, paused);
        course.render(time, travel);
        obstacles.render(time);
        modules.update(dt, travel, speed, paused);
        driver.setPose(time, speed, lateral, intro, paused, modules.wearingHelmet());
        updateSpill();
        lighting.update(travel);
        return raider.warning(travel);
    }
}

package org.jmonkeyengine.jaimeodyssey.player;

import com.jme3.anim.AnimComposer;
import com.jme3.anim.Joint;
import com.jme3.anim.SkinningControl;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.control.AbstractControl;

/**
 * The GLB owns the poses. Gameplay supplies steering, wind and stunt timing.
 */
public final class DriverControl extends AbstractControl {
    private final Stunt stunt;
    private float time;
    private float speed;
    private float turn;
    private float intro;
    private boolean paused;
    private final Quaternion rotation = new Quaternion();
    private final Node wheel;
    private AnimComposer clips;
    private SkinningControl skin;
    private Geometry ribbon;
    private float windPhase;
    private String wind;
    private boolean jumping;

    /**
     * Binds the seated model and the separate steering wheel to the same animation input.
     *
     * @param model
     *            loaded Jaime hierarchy
     * @param wheel
     *            helm in hull coordinates
     * @param stunt
     *            flight and recovery state
     */
    public DriverControl(Spatial model, Node wheel, Stunt stunt) {
        this.stunt = stunt;
        this.wheel = wheel;
        model.setLocalScale(1.37f);
        model.setLocalTranslation(0, -1.03f, 0);
        model.depthFirstTraversal((Spatial s) -> {
            AnimComposer composer = s.getControl(AnimComposer.class);
            if (composer != null) {
                clips = composer;
            }
            SkinningControl control = s.getControl(SkinningControl.class);
            if (control != null) {
                skin = control;
            }
            if (s instanceof Geometry && "Scarlet silk".equals(((Geometry) s).getMaterial().getName())) {
                ribbon = (Geometry) s;
            }
        });
        if (clips == null || skin == null) {
            throw new IllegalArgumentException("Missing Jaime animations");
        }
        clips.setGlobalSpeed(0);
        clips.setCurrentAction("Steer");
        clips.makeLayer("Gaze",
                (Object target) -> target instanceof Joint && "Head".equals(((Joint) target).getName()));
        clips.setCurrentAction("Look", "Gaze");
        clips.makeLayer("Wind", (Object target) -> target instanceof Joint
                && ((Joint) target).getName().startsWith("Ribbon"));
    }

    /**
     * @return the head joint attachment for equipment that follows the driver
     */
    public Node head() {
        return skin.getAttachmentsNode("Head");
    }

    /**
     * Supplies an interpolated pose without advancing animation outside the scene graph.
     *
     * @param time
     *            race time in seconds
     * @param speed
     *            speed in metres per second
     * @param turn
     *            lateral velocity in metres per second
     * @param intro
     *            dock camera blend from zero to one
     * @param paused
     *            whether wind animation is suspended
     * @param covered
     *            whether a helmet hides the bandana
     */
    public void setPose(float time, float speed, float turn, float intro, boolean paused, boolean covered) {
        this.time = time;
        this.speed = speed;
        this.turn = turn;
        this.intro = intro;
        this.paused = paused;
        if (ribbon != null) {
            ribbon.setCullHint(covered ? Spatial.CullHint.Always : Spatial.CullHint.Inherit);
        }
    }

    @Override
    protected void controlRender(RenderManager manager, ViewPort view) {
        // The pose is shared by the main view and the shadow pass.
    }

    @Override
    protected void controlUpdate(float tpf) {
        float dt = paused ? 0 : Math.min(.133f, tpf);
        // Keep the hands on the wheel while switching to the airborne clip.
        float steering = FastMath.clamp(turn / 14, -1, 1);
        wheel.setLocalRotation(rotation.fromAngleAxis(-.78f * steering, Vector3f.UNIT_Z));
        float flight = stunt.progress();
        if (jumping != (flight > 0)) {
            jumping = flight > 0;
            clips.setCurrentAction(jumping ? "Somersault" : "Steer");
        }
        clips.setTime(jumping ? flight : .5f + .4999f * steering);
        float gaze = .5f + .08f * FastMath.sin(time * 1.76f) - .32f * steering - intro * .36f;
        clips.setTime("Gaze", FastMath.clamp(gaze, .001f, .999f));
        String state = speed < 5 ? "BandanaIdle" : speed < 26 ? "BandanaCruise" : "BandanaBoost";
        if (!state.equals(wind)) {
            wind = state;
            clips.setCurrentAction(wind, "Wind");
        }
        windPhase = (windPhase + dt * (.75f + .076f * speed)) % 1;
        clips.setTime("Wind", windPhase);

        // Physical separation from the boat still determines where the jump lands.
        float recovery = stunt.recovery();
        float drift = stunt.withinReach() ? Math.min(1, 5 * (1 - flight)) : 1;
        if (!jumping) {
            drift = recovery * recovery * (3 - 2 * recovery);
        }
        float dx = FastMath.clamp(stunt.offsetX(), -2.7f, 2.7f);
        float dz = FastMath.clamp(stunt.offsetZ(), -2.8f, 3f);
        float height = .75f - .58f * recovery + .66f * FastMath.sin(recovery * FastMath.PI);
        spatial.setLocalTranslation(dx * drift, height, .66f + dz * drift);
        spatial.setLocalRotation(rotation.fromAngles(recovery * .85f, 0, 0));
    }
}

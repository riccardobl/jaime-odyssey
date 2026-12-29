package org.jmonkeyengine.jaimeodyssey.race;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import com.jme3.bullet.BulletAppState;
import com.jme3.math.FastMath;
import org.jmonkeyengine.jaimeodyssey.JaimeOdyssey;
import org.jmonkeyengine.jaimeodyssey.player.BoatMotion;
import org.jmonkeyengine.jaimeodyssey.player.Stunt;
import org.jmonkeyengine.jaimeodyssey.terrain.Channel;

/**
 * Advances gameplay at 60 Hz. The dock and pause menu keep their own frame updates.
 */
final class RaceState extends BaseAppState {
    private final RaceSettings preferences;
    private final RaceInputState input;
    private final BulletAppState physics;
    private final RaceClock clock = new RaceClock();
    private final BoatMotion motion = new BoatMotion();
    private final Stunt stunt = new Stunt();
    private JaimeOdyssey app;
    private RaceScene scene;
    private String notification = "";
    private String trickResult = "";
    private float resultTime;
    private float bonus;
    private boolean braking;
    private boolean boosting;
    private float previousX;
    private float previousDistance;
    private float previousDrift;
    private float time;
    private float hitTimer;
    private float x;
    private float distance;
    private float energy;
    private boolean showGhosts;
    private boolean running;
    private boolean paused;
    private String flash = "";

    RaceState(RaceSettings preferences, RaceInputState input, BulletAppState physics) {
        this.preferences = preferences;
        showGhosts = preferences.enabled("Ghosts", true);
        this.input = input;
        this.physics = physics;
    }

    @Override
    protected void initialize(Application application) {
        app = (JaimeOdyssey) application;
        scene = new RaceScene(app, preferences, physics.getPhysicsSpace(), motion, stunt);
        reset();
    }

    @Override
    protected void onEnable() {
        scene.attach(app.getRootNode());
    }

    @Override
    protected void onDisable() {
        scene.ghosts.stop();
        scene.detach();
    }

    @Override
    protected void cleanup(Application application) {
        scene = null;
        app = null;
    }

    RaceScene scene() {
        return scene;
    }

    String notification() {
        return notification;
    }

    /**
     * Persists the current menu choices separately from the race.
     *
     * @param stats
     *            whether to display engine statistics
     * @return whether the settings were saved
     */
    boolean saveSettings(boolean stats) {
        return preferences.save(scene.selectedPaint(), scene.lighting, scene.audio, stats, showGhosts,
                app.getSettings());
    }

    /**
     * @param chain
     *            consecutive pickups used to tune the collection sound
     */
    void collectBanana(int chain) {
        energy = Math.min(1, energy + .075f);
        scene.audio.collect(chain);
    }

    boolean riskyFlip() {
        return stunt.risky(motion);
    }

    float distance() {
        return distance;
    }

    float lanePosition() {
        return x;
    }

    float boostLevel() {
        return energy;
    }

    boolean ghostsEnabled() {
        return showGhosts;
    }

    void toggleGhosts() {
        showGhosts = !showGhosts;
        if (!showGhosts) {
            scene.ghosts.stop();
        }
    }

    boolean isRunningRace() {
        return running;
    }

    boolean isRacePaused() {
        return paused;
    }

    boolean isBraking() {
        return braking;
    }

    boolean isBoosting() {
        return boosting;
    }

    boolean canFlip() {
        return stunt.ready(motion);
    }

    void flip() {
        if (running && !paused && canFlip()) {
            stunt.launch(x, distance, motion);
            System.out.println("SUNWAKE_FLIP speed=" + speedKmh());
        }
    }

    /**
     * Returns to the dock without rebuilding the course or losing menu settings.
     */
    void reset() {
        running = paused = braking = boosting = false;
        input.clear();
        motion.reset();
        stunt.reset();
        clock.reset();
        scene.ghosts.stop();
        scene.reset();
        x = distance = hitTimer = bonus = resultTime = 0;
        previousX = previousDistance = previousDrift = 0;
        energy = 1;
        flash = "";
    }

    void go() {
        System.out.println("SUNWAKE_GO");
        running = true;
        paused = false;
    }

    void togglePause() {
        if (running) {
            paused = !paused;
            System.out.println("SUNWAKE_PAUSE " + paused);
            input.clear();
        }
    }

    int speedKmh() {
        return Math.round(motion.speed() * 3.6f);
    }

    /**
     * Resolves score, temporary boost and spilled fruit for a landing.
     *
     * @param dt
     *            elapsed simulation time in seconds
     */
    private void resolveStunt(float dt) {
        resultTime -= dt;
        switch (stunt.advance(dt, x, distance)) {
            case LANDED:
                energy = Math.min(1, energy + .26f);
                scene.course.scoreFlip();
                bonus = 1.35f;
                trickResult = "Clean flip!   + BOOST";
                resultTime = bonus;
                scene.audio.collect(8);
                System.out.println("SUNWAKE_TRICK_BOOST");
                break;
            case MISSED:
                int lost = scene.course.spill(Stunt.PENALTY);
                scene.spill(lost, distance);
                bonus = 0;
                trickResult = lost == 0 ? "Splash!" : "Splash!   -" + lost + " BANANAS";
                resultTime = 1.65f;
                scene.audio.hit();
                System.out.println("SUNWAKE_TRICK_MISS lost=" + lost + " bananas=" + scene.course.bananas());
                break;
            default:
                break;
        }
    }

    /**
     * @param dt
     *            one fixed physics interval in seconds
     */
    private void advance(float dt) {
        // Resolve brake and recovery before spending the player's finite boost.
        input.sample();
        bonus -= dt;
        if (braking != input.braking()) {
            braking = input.braking();
            System.out.println("SUNWAKE_BRAKE " + braking + " speed=" + speedKmh());
        }
        boolean slowing = braking || stunt.recovery() > .36f;
        boosting = !slowing && (bonus > 0 || input.throttle() && energy > 0);
        if (boosting && bonus <= 0) {
            energy = Math.max(0, energy - dt * .34f);
        }
        motion.advance(dt, input.steering(), slowing, boosting, bonus > 0);

        // Step JBullet exactly once and use its corrected hull position for scoring.
        hitTimer = Math.max(0, hitTimer - dt);
        String impact = scene.obstacles.move(dt, motion, scene.course);
        if (impact != null) {
            scene.audio.hit();
            flash = impact;
            hitTimer = .85f;
            bonus = 0;
        }
        x = scene.obstacles.lanePosition();
        distance = scene.obstacles.distance();
        scene.course.collect(x, distance, this);
        if (scene.course.toGate(distance) <= 0) {
            long passed = scene.course.gatesCleared();
            flash = scene.course.cross(x);
            if (passed != scene.course.gatesCleared()) {
                energy = Math.min(1, energy + .21f);
            }
            hitTimer = 1;
        }
        if (scene.raider.advance(dt, distance, x, motion.speed())) {
            int penalty = scene.course.spill(2);
            motion.rammed(scene.raider.push());
            flash = penalty == 0 ? "Rammed!" : "Rammed!   -" + penalty;
            hitTimer = 1;
            scene.audio.hit();
            System.out.println("SUNWAKE_RAID_HIT lost=" + penalty);
        }
        resolveStunt(dt);
        if (distance >= Channel.LENGTH) {
            // Periodic world coordinates preserve single-precision physics on long runs.
            previousDistance -= Channel.LENGTH;
            distance -= Channel.LENGTH;
            scene.rebase();
            stunt.rebase();
            System.out.println("SUNWAKE_LAP metres=" + scene.course.metres(distance));
        }
    }

    @Override
    public void update(float tpf) {
        float dt = Math.min(.133f, tpf);
        if (!paused) {
            time = (time + dt) % (FastMath.TWO_PI * 100);
        }

        // Retain the last full tick so the renderer can interpolate at any refresh rate.
        if (running && !paused) {
            int steps = clock.ticks(dt);
            for (int i = 0; i < steps; i++) {
                previousX = x;
                previousDistance = distance;
                previousDrift = motion.drift();
                advance(RaceClock.STEP);
            }
        }
        float alpha = clock.alpha();
        float boatX = FastMath.interpolateLinear(alpha, previousX, x);
        float travel = FastMath.interpolateLinear(alpha, previousDistance, distance);
        float lateral = FastMath.interpolateLinear(alpha, previousDrift, motion.drift());
        String warning = scene.present(app.getCamera(), dt, time, boatX, travel, lateral, running, paused);

        if (running && showGhosts) {
            scene.ghosts.update(dt, time, travel, boatX, paused ? 0 : motion.speed(), paused ? 0 : lateral,
                    scene.selectedPaint());
        }

        // Keep the landing cue visible even while the next rival approaches.
        if (stunt.progress() > 0) {
            notification = stunt.cue();
        } else if (!warning.isEmpty()) {
            notification = warning;
        } else if (resultTime > 0) {
            notification = trickResult;
        } else {
            notification = hitTimer > 0 ? flash : "";
        }
    }
}

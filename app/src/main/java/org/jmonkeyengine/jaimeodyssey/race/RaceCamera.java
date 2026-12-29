package org.jmonkeyengine.jaimeodyssey.race;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import org.jmonkeyengine.jaimeodyssey.terrain.Channel;

/**
 * Blends the dock orbit into a damped chase with a look-ahead along the channel.
 */
final class RaceCamera {
    private final Vector3f position = new Vector3f();
    private float chase;
    private float cameraX;
    private float lookAhead;

    void reset() {
        chase = cameraX = lookAhead = 0;
    }

    /**
     * @param cam
     *            application camera
     * @param dt
     *            elapsed frame time in seconds
     * @param time
     *            race clock in seconds
     * @param boatX
     *            lateral displacement from the channel centre in metres
     * @param travel
     *            downstream distance in metres
     * @param lateral
     *            sideways speed in metres per second
     * @param speed
     *            forward speed in metres per second
     * @param running
     *            whether the boat has left the dock
     * @param paused
     *            whether to hold the camera still
     * @return how much of the intro pose remains
     */
    float follow(Camera cam, float dt, float time, float boatX, float travel, float lateral, float speed,
            boolean running, boolean paused) {
        // Damp position and heading independently to avoid a snap when reversing the helm.
        if (!paused) {
            cameraX += (boatX - cameraX) * (1 - FastMath.exp(-10f * dt));
            lookAhead += (lateral - lookAhead) * (1 - FastMath.exp(-6.5f * dt));
        }
        float bend = Channel.center(travel);
        int width = Math.max(1, cam.getWidth());
        int height = Math.max(1, cam.getHeight());
        float aspect = (float) width / height;
        float zoom = Math.min(1.65f, Math.max(1, .94f / aspect));
        if (running && !paused) {
            chase = Math.min(1, chase + dt * 1.4f);
        }
        float intro = 1 - chase * chase * (3 - 2 * chase);

        // Widen the view on narrow screens while preserving the horizon.
        float orbit = intro * ((4.96f + FastMath.sin(time * .39f) * .67f) * zoom);
        float fov = 55 + 5 * FastMath.clamp((speed - 20) / 13, 0, 1);
        cam.setFrustumPerspective(fov + (zoom - 1) * 11, aspect, .22f, 2400);
        float setback = 8.6f - intro * (6.2f + FastMath.sin(time * .31f) * 2.95f);
        float turn = Channel.slope(travel) * (1 - intro);
        cam.setLocation(position.set(bend + cameraX + orbit - turn * setback * zoom,
                (3.46f - intro * 1.35f) * zoom, setback * zoom - travel));
        cam.lookAt(
                position.set(bend + turn * 8 + cameraX + lookAhead * .145f - orbit * .12f,
                        1.47f - intro * (.92f + (zoom - 1) * .8f), -travel - 8 + intro * 7.68f),
                Vector3f.UNIT_Y);
        return intro;
    }
}

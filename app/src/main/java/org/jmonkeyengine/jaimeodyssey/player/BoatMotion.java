package org.jmonkeyengine.jaimeodyssey.player;

/**
 * Velocities in metres per second. Advance once per fixed physics tick.
 */
public final class BoatMotion {
    private static final float CRUISE = 20;
    private static final float BOOST = 33;
    private static final float TURBO = 38;
    private float speed;
    private float drift;
    private float acceleration;
    private float rudder;

    /**
     * @return forward velocity in metres per second
     */
    public float speed() {
        return speed;
    }

    /**
     * @return lateral velocity in metres per second, positive to the right
     */
    public float drift() {
        return drift;
    }

    /**
     * @return forward acceleration in metres per second squared
     */
    public float acceleration() {
        return acceleration;
    }

    /**
     * Bleeds speed when the hull breaks a log.
     */
    public void hitDriftwood() {
        speed *= .57f;
    }

    /**
     * Applies the speed loss and sideways impact of a raider.
     *
     * @param push
     *            signed lateral velocity in metres per second
     */
    public void rammed(float push) {
        speed *= .58f;
        drift = push;
    }

    /**
     * Stops forward motion and slides away from a mooring pile.
     *
     * @param sidewaysSpeed
     *            signed escape velocity in metres per second
     */
    public void deflect(float sidewaysSpeed) {
        reset();
        drift = sidewaysSpeed;
    }

    /**
     * Cancels motion into the bank while preserving forward speed.
     */
    public void stopDrift() {
        drift = 0;
    }

    /**
     * Returns the hull and rudder to rest.
     */
    public void reset() {
        speed = drift = acceleration = rudder = 0;
    }

    /**
     * Integrates one fixed step. Braking takes priority over both kinds of boost.
     *
     * @param dt
     *            step duration in seconds
     * @param steer
     *            helm input from -1 (left) to 1 (right)
     * @param braking
     *            whether the player or stunt recovery is braking
     * @param boost
     *            whether the engine is using the boost reserve
     * @param turbo
     *            whether a landed flip is supplying free boost
     */
    public void advance(float dt, float steer, boolean braking, boolean boost, boolean turbo) {
        float target = braking ? 0 : turbo ? TURBO : boost ? BOOST : CRUISE;
        float rate = braking ? 12.5f : speed > target ? 5.4f : turbo ? 16 : 12;
        float change = Math.min(rate, Math.abs(target - speed) * 3);
        float wanted = Math.signum(target - speed) * change;
        // The engine spools up and the hull pitches before it picks up speed.
        acceleration += (wanted - acceleration) * dt * 8;
        speed = Math.max(0, Math.min(TURBO, speed + acceleration * dt));
        if (braking && speed < .25f) {
            speed = 0;
        }
        // As the helm returns to centre the hull keeps sliding across the water.
        rudder += (steer - rudder) * dt * 6.4f;
        float authority = Math.min(1, speed / 14);
        drift += (rudder * 14 * authority - drift) * dt * (steer == 0 ? 5.1f : 4.4f);
    }
}

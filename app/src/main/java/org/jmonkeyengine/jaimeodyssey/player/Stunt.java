package org.jmonkeyengine.jaimeodyssey.player;

import org.jmonkeyengine.jaimeodyssey.terrain.Channel;

/**
 * Jaime inherits the launch velocity. Only the boat can steer or change thrust in mid-air.
 */
public final class Stunt {
    public enum Result {
        NONE, LANDED, MISSED
    }

    public static final int PENALTY = 20;
    private static final float FLIGHT = 1.05f;
    private static final float RECOVERY = .8f;
    private static final float DRAG = .0036f;
    private static final float SIDE = 1.35f;
    private static final float LENGTH = 1.55f;
    private float originX;
    private float originDistance;
    private float forward;
    private float sideways;
    private float airTime;
    private float recovery;
    private float cooldown;
    private boolean airborne;
    private float offsetX;
    private float offsetZ;

    float offsetX() {
        return offsetX;
    }

    float offsetZ() {
        return offsetZ;
    }

    /**
     * Shifts the launch point with the hull when the endless course wraps.
     */
    public void rebase() {
        originDistance -= Channel.LENGTH;
    }

    /**
     * Clears any flight, recovery and cooldown in progress.
     */
    public void reset() {
        airTime = recovery = cooldown = offsetX = offsetZ = 0;
        airborne = false;
    }

    /**
     * @param boat
     *            current hull dynamics
     * @return whether a new jump can start
     */
    public boolean ready(BoatMotion boat) {
        return cooldown <= 0 && boat.speed() > 8;
    }

    /**
     * @param boat
     *            current hull dynamics
     * @return whether holding the current course risks missing the cockpit
     */
    public boolean risky(BoatMotion boat) {
        // Estimate the separation if the current throttle and helm are held.
        float lag = .5f * (DRAG * boat.speed() * boat.speed() + boat.acceleration()) * FLIGHT * FLIGHT;
        return Math.abs(lag) > LENGTH || Math.abs(boat.drift()) > 5;
    }

    /**
     * Captures the launch velocity independently of subsequent steering.
     *
     * @param x
     *            lateral position relative to the channel centre in metres
     * @param distance
     *            downstream position in metres
     * @param boat
     *            hull dynamics at takeoff
     */
    public void launch(float x, float distance, BoatMotion boat) {
        originX = x;
        originDistance = distance;
        forward = boat.speed();
        sideways = boat.drift();
        airTime = 0;
        airborne = true;
        cooldown = 4;
    }

    /**
     * Advances the airborne driver and resolves a landing once.
     *
     * @param dt
     *            fixed time step in seconds
     * @param x
     *            current channel-relative hull position in metres
     * @param distance
     *            downstream hull position in metres
     * @return landing outcome or NONE if no landing occurred
     */
    public Result advance(float dt, float x, float distance) {
        cooldown -= dt;
        recovery = Math.max(0, recovery - dt);
        if (!airborne) {
            return Result.NONE;
        }
        airTime += dt;
        // Allow for rounding at the last fixed step, even when using 32-bit floats.
        if (airTime > FLIGHT - 1e-5f) {
            airTime = FLIGHT;
        }
        offsetX = originX - x + sideways * airTime;
        // Wind resistance pulls the driver further aft at high speeds.
        float travel = forward * airTime;
        offsetZ = distance - originDistance - travel + .5f * DRAG * travel * travel;
        if (airTime < FLIGHT) {
            return Result.NONE;
        }
        airborne = false;
        if (withinReach()) {
            return Result.LANDED;
        }
        recovery = RECOVERY;
        return Result.MISSED;
    }

    boolean withinReach() {
        float dx = offsetX / SIDE;
        float dz = offsetZ / LENGTH;
        return dx * dx + dz * dz <= 1;
    }

    /**
     * @return normalized flight time, or zero when grounded
     */
    public float progress() {
        return airborne ? airTime / FLIGHT : 0;
    }

    /**
     * @return fraction of the recovery interval remaining after a missed landing
     */
    public float recovery() {
        return recovery / RECOVERY;
    }

    /**
     * @return a steering correction during flight, or an empty string on the boat
     */
    public String cue() {
        if (!airborne) {
            return "";
        }
        if (Math.abs(offsetX) > SIDE * .55f) {
            return offsetX > 0 ? "STEER RIGHT" : "STEER LEFT";
        }
        if (offsetZ > LENGTH * .55f) {
            return "SLOW DOWN";
        }
        if (offsetZ < -LENGTH * .55f) {
            return "SPEED UP";
        }
        return "HOLD STEADY";
    }
}

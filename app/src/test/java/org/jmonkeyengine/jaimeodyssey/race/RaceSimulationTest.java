package org.jmonkeyengine.jaimeodyssey.race;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.jmonkeyengine.jaimeodyssey.player.BoatMotion;
import org.jmonkeyengine.jaimeodyssey.player.Stunt;
import org.jmonkeyengine.jaimeodyssey.terrain.Channel;
import org.junit.jupiter.api.Test;

/**
 * Checks the simulation independently of rendering, input devices and real time.
 */
final class RaceSimulationTest {

    @Test
    void steeringIsIndependentOfRefreshRate() {
        BoatMotion reference = drive(60);
        for (int fps : new int[] { 30, 120 }) {
            BoatMotion boat = drive(fps);
            assertEquals(reference.speed(), boat.speed());
            assertEquals(reference.drift(), boat.drift());
        }
    }

    /**
     * Simulates one second of acceleration into a turn.
     *
     * @param fps
     *            render frames per second
     * @return the resulting boat motion
     */
    private static BoatMotion drive(int fps) {
        RaceClock clock = new RaceClock();
        BoatMotion boat = new BoatMotion();
        int ticks = 0;
        for (int frame = 0; frame < fps; frame++) {
            int steps = clock.ticks(1f / fps);
            for (int i = 0; i < steps; i++) {
                boat.advance(RaceClock.STEP, .5f, false, false, false);
                ticks++;
            }
        }
        assertEquals(60, ticks);
        assertTrue(boat.drift() > 0);
        return boat;
    }

    @Test
    void stallIsBoundedAndResetClearsInterpolation() {
        RaceClock clock = new RaceClock();
        assertEquals(7, clock.ticks(5));
        assertTrue(clock.alpha() > 0 && clock.alpha() < 1);
        clock.reset();
        assertEquals(0, clock.ticks(RaceClock.STEP / 2));
        assertEquals(.5f, clock.alpha());
    }

    @Test
    void brakingTakesTimeAndOverridesBoost() {
        BoatMotion boat = drive(60);
        float speed = boat.speed();
        for (int i = 0; i < 12; i++) {
            boat.advance(RaceClock.STEP, 0, true, true, true);
        }
        assertTrue(boat.speed() > 0 && boat.speed() < speed);
        for (int i = 0; i < 120; i++) {
            boat.advance(RaceClock.STEP, 0, true, true, true);
        }
        assertEquals(0f, boat.speed());
    }

    @Test
    void landingDependsOnHullPositionAcrossTheLapBoundary() {
        BoatMotion boat = new BoatMotion();
        Stunt stunt = new Stunt();
        assertFalse(stunt.ready(boat));
        for (int i = 0; i < 300; i++) {
            boat.advance(RaceClock.STEP, 0, false, false, false);
        }

        // Launch a metre before the seam. Rebase the airborne driver with the course.
        assertTrue(stunt.ready(boat));
        stunt.launch(0, Channel.LENGTH - 1, boat);
        stunt.rebase();
        float landing = boat.speed() * 1.05f - 1;
        assertEquals(Stunt.Result.LANDED, stunt.advance(1.05f, 0, landing));
        assertFalse(stunt.ready(boat));

        // Steering away during the same jump must produce a miss and a recovery interval.
        stunt.reset();
        stunt.launch(0, 0, boat);
        assertEquals(Stunt.Result.MISSED, stunt.advance(1.05f, 3, landing + 1));
        assertTrue(stunt.recovery() > 0);
        assertEquals(Stunt.Result.NONE, stunt.advance(RaceClock.STEP, 3, landing + 1));
    }
}

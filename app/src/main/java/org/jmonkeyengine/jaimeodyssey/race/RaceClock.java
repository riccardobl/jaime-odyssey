package org.jmonkeyengine.jaimeodyssey.race;

/**
 * Accumulates real frame time for 60 Hz simulation and bounds catch-up after a stall.
 */
final class RaceClock {
    static final float STEP = 1f / 60;
    private float remaining;

    void reset() {
        remaining = 0;
    }

    /**
     * @param seconds
     *            elapsed time in seconds while the race is running
     * @return number of complete physics steps due this frame
     */
    int ticks(float seconds) {
        remaining += Math.min(.133f, seconds);
        int count = 0;
        while (remaining >= STEP) {
            remaining -= STEP;
            count++;
        }
        return count;
    }

    /**
     * @return fraction between the previous and current simulation samples
     */
    float alpha() {
        return remaining / STEP;
    }
}

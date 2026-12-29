package org.jmonkeyengine.jaimeodyssey.terrain;

import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;

/**
 * All scenery, water and collision positions share this downstream coordinate.
 */
public final class Channel {
    public static final float GATE_HALF_WIDTH = 5.2f;
    static final int BEND = 122;
    static final int REGION = 4 * BEND;
    public static final int LENGTH = 10 * REGION;
    public static final int FOREST = 0;
    public static final int DELTA = 1;
    public static final int SEA = 2;
    public static final int VENICE = 3;
    public static final int ALPINE = 4;
    public static final int SNOW = 5;
    public static final int CITY = 6;
    public static final int RUINS = 7;
    public static final int MOON = 8;
    public static final int SPACE = 9;
    private static final int OFFSET = 140;
    private static final int HALF_BLEND = 132;
    static final int RIALTO = VENICE * REGION + 305 - OFFSET;
    private static final String[] NAMES = { "RIO VERDE", "THE DELTA", "ADRIATIC", "CANAL GRANDE",
            "ALPINE RIVER", "FROSTFALL", "METROPOLIS", "THE ASHES", "MARE LUNAE", "STAR CURRENT" };
    private static final float[] CURVES = { 34, 24, 4, 17, 35, 27, 24, 21, 14, 17 };
    private static final float[] WIDTHS = { 18, 30, 116, 22, 19, 21, 24, 28, 38, 21 };
    private static final int[] WATER = { 0x11cde6, 0x3caa98, 0x073f9c, 0x1d9962, 0x36b8cd, 0x97eaff, 0x355376,
            0xab5226, 0x7d7acb, 0x36129e };

    private static final float[] OPACITY = { .64f, .73f, .84f, .66f, .61f, .63f, .74f, .8f, .58f, .19f };

    private Channel() {
    }

    static float local(float s) {
        return s - LENGTH * (float) Math.floor(s / LENGTH);
    }

    /**
     * @param s
     *            downstream position in metres, including positions outside the current lap
     * @return index of the prevailing region
     */
    public static int region(float s) {
        return (int) (local(s + OFFSET) / REGION);
    }

    /**
     * @param s
     *            downstream position in metres, including positions outside the current lap
     * @return region label shown in the dock menu
     */
    public static String name(float s) {
        return region(s) == VENICE && local(s + OFFSET) < VENICE * REGION + 145 ? "VENETIAN LAGOON"
                                                                                : NAMES[region(s)];
    }

    // Ease between the middle of adjacent regions, leaving a stable central stretch.
    private static float mix(float s) {
        float t = FastMath.clamp((local(s + OFFSET + HALF_BLEND) % REGION) / (2 * HALF_BLEND), 0, 1);
        return t * t * (3 - 2 * t);
    }

    /**
     * @param s
     *            downstream position in metres
     * @param region
     *            region index from FOREST through SPACE
     * @return relative contribution of the region during the transition
     */
    public static float weight(float s, int region) {
        int to = region(s + HALF_BLEND);
        if (to == region) {
            return mix(s);
        }
        if ((region + 1) % NAMES.length == to) {
            return 1 - mix(s);
        }
        return 0;
    }

    private static float sample(float s, float[] values) {
        int to = region(s + HALF_BLEND);
        return FastMath.interpolateLinear(mix(s), values[(to + values.length - 1) % values.length],
                values[to]);
    }

    static float width(float s) {
        return sample(s, WIDTHS);
    }

    static void waterColor(float s, ColorRGBA store) {
        int to = region(s + HALF_BLEND);
        int a = WATER[(to + WATER.length - 1) % WATER.length];
        int b = WATER[to];
        float f = mix(s);
        store.setAsSrgb(FastMath.interpolateLinear(f, a >> 16, b >> 16) / 255,
                FastMath.interpolateLinear(f, a >> 8 & 255, b >> 8 & 255) / 255,
                FastMath.interpolateLinear(f, a & 255, b & 255) / 255, sample(s, OPACITY));
    }

    /**
     * @param s
     *            downstream position in metres, including positions outside the current lap
     * @return world X coordinate of the channel centre in metres
     */
    public static float center(float s) {
        return sample(s, CURVES) * FastMath.cos(local(s) * (FastMath.PI / BEND));
    }

    /**
     * @param s
     *            downstream position in metres, including positions outside the current lap
     * @return change in centre X per metre downstream
     */
    public static float slope(float s) {
        return (center(s + .5f) - center(s - .5f));
    }

    /**
     * @param s
     *            downstream position in metres, including positions outside the current lap
     * @return heading in radians along the channel
     */
    public static float yaw(float s) {
        return -FastMath.atan(slope(s));
    }
}

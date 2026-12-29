package org.jmonkeyengine.jaimeodyssey.terrain;

import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer.Type;
import com.jme3.util.BufferUtils;
import java.nio.FloatBuffer;

/**
 * A continuous bank cross-section sampled at the same stations on adjacent tiles.
 */
final class Shore {
    private static final float[] OFFSET = { -6, -2.1f, .19f, 1, 6, 11, 17, 24, 34, 43, 58, 76 };
    private static final float[] HEIGHT = { -4.56f, -1.51f, .09f, .55f, 1.5f, 5, 12, 21, 28, 37, 33, 41 };
    private static final int ROWS = 12;

    private Shore() {
    }

    // Use route-periodic harmonics so the normals meet across the lap seam.
    private static float relief(float s, int side, int k) {
        float a = FastMath.TWO_PI * s / Channel.LENGTH;
        return .92f + .19f * FastMath.sin(a * 43 + side + k * .37f)
                + .094f * FastMath.sin(a * 98 - k * 1.28f + side) + .038f * FastMath.cos(a * 174 + k * .73f);
    }

    private static float elevation(float s, int side, int k, float ridge) {
        return OFFSET[k] <= 6 ? HEIGHT[k] : 1.5f + HEIGHT[k] * ridge * relief(s, side, k - 1);
    }

    static Geometry mesh(float center, Material material) {
        int columns = OFFSET.length;
        int count = 2 * (ROWS + 1) * columns;
        FloatBuffer xyz = BufferUtils.createFloatBuffer(count * 3);
        FloatBuffer normal = BufferUtils.createFloatBuffer(count * 3);
        FloatBuffer tangent = BufferUtils.createFloatBuffer(count * 4);
        FloatBuffer uv = BufferUtils.createFloatBuffer(count * 2);
        FloatBuffer color = BufferUtils.createFloatBuffer(count * 4);
        short[] triangles = new short[12 * ROWS * (columns - 1)];
        int ptr = 0;
        for (int side : new int[] { -1, 1 }) {
            for (int row = 0; row <= ROWS; row++) {
                float offset = Riverbanks.STEP * ((float) row / ROWS - .5f);
                float s = Channel.local(center + offset);
                float forest = Channel.weight(s, Channel.FOREST);
                float alpine = Channel.weight(s, Channel.ALPINE);
                float sea = Channel.weight(s, Channel.SEA);
                float delta = Channel.weight(s, Channel.DELTA);
                float snow = Channel.weight(s, Channel.SNOW);
                float lunar = Channel.weight(s, Channel.MOON);
                float ruins = Channel.weight(s, Channel.RUINS);
                float space = Channel.weight(s, Channel.SPACE);
                float ridge = forest + alpine * 1.56f + snow * 1.84f + delta * .18f + lunar * .62f
                        + ruins * .23f;
                float slope = Channel.slope(s) + side * (Channel.width(s + .5f) - Channel.width(s - .5f));
                ColorRGBA silt = new ColorRGBA();
                Channel.waterColor(s, silt);
                silt.multLocal(.22f).setAlpha(1);
                for (int k = 0; k < columns; k++) {
                    int i = xyz.position() / 3;
                    float x = Channel.center(s) + side * (Channel.width(s) + OFFSET[k]);
                    float y = elevation(s, side, k, ridge) - sea * 2.25f - space * 105;
                    xyz.put(x).put(y).put(-offset);
                    int left = Math.max(0, k - 1);
                    int right = Math.min(k + 1, columns - 1);
                    float steep = (elevation(s, side, right, ridge) - elevation(s, side, left, ridge))
                            / (OFFSET[right] - OFFSET[left]);
                    float dy = elevation(s + .5f, side, k, ridge) - elevation(s - .5f, side, k, ridge);
                    Vector3f n = new Vector3f(-side * steep, 1, dy - side * steep * slope).normalizeLocal();
                    normal.put(n.x).put(n.y).put(n.z);
                    float inv = FastMath.invSqrt(1 + slope * slope + dy * dy);
                    tangent.put(slope * inv).put(dy * inv).put(-inv).put(-side);
                    uv.put((center + offset) * (1220f / Channel.LENGTH)).put((OFFSET[k] + y) * .25f);
                    ColorRGBA tint = Coast.color(OFFSET[k] < 1 ? 0x927c58 : 0xbabb9e);
                    tint.interpolateLocal(Coast.color(OFFSET[k] < 1 ? 0x524732 : 0x467445),
                            forest + delta * .6f);
                    tint.interpolateLocal(Coast.color(OFFSET[k] >= 43 ? 0xe7eef4 : 0x64726c), alpine);
                    tint.interpolateLocal(Coast.color(0x812d16), ruins);
                    tint.interpolateLocal(Coast.color(0x8c8ba4), lunar);
                    float frost = FastMath.clamp(
                            snow * 1.24f + alpine * (k - 6.36f) * .44f - Math.max(0, steep - 1.42f) * .49f, 0,
                            1);
                    tint.interpolateLocal(Coast.color(0xf1fbff), frost);
                    float light = (.96f + .095f * FastMath.sin(s * .53f + (k - 1) * 17))
                            * (OFFSET[k] < 1 ? .54f : 1);
                    // Continue below the sand bed and fade towards its material
                    // before the intersection, especially on snow-covered banks.
                    tint.multLocal(light);
                    if (OFFSET[k] < 0) {
                        tint.interpolateLocal(silt, k == 0 ? 1 : .86f);
                    }
                    color.put(tint.r).put(tint.g).put(tint.b).put(1);
                    if (row > 0 && k > 0) {
                        int outer = side > 0 ? i - columns : i - 1;
                        int inner = side > 0 ? i - 1 : i - columns;
                        triangles[ptr++] = (short) (i - columns - 1);
                        triangles[ptr++] = (short) outer;
                        triangles[ptr++] = (short) i;
                        triangles[ptr++] = (short) (i - columns - 1);
                        triangles[ptr++] = (short) i;
                        triangles[ptr++] = (short) inner;
                    }
                }
            }
        }
        Mesh mesh = new Mesh();
        mesh.setBuffer(Type.Position, 3, xyz.flip());
        mesh.setBuffer(Type.Normal, 3, normal.flip());
        mesh.setBuffer(Type.Tangent, 4, tangent.flip());
        mesh.setBuffer(Type.TexCoord, 2, uv.flip());
        mesh.setBuffer(Type.Color, 4, color.flip());
        mesh.setBuffer(Type.Index, 3, triangles);
        mesh.updateBound();
        mesh.setStatic();
        Geometry strip = new Geometry("Valley", mesh);
        strip.setMaterial(material);
        return strip;
    }
}

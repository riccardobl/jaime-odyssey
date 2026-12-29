package org.jmonkeyengine.jaimeodyssey.terrain;

import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.VertexBuffer.Type;
import com.jme3.texture.Texture;
import com.jme3.util.BufferUtils;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;
import java.util.Random;

/**
 * Builds reusable tree meshes. Each ring, frond and vine has a fixed position in the world.
 */
final class Jungle {
    private static final float GOLDEN_ANGLE = 2.399963f;
    private final Random rng = new Random(351729);
    private final FloatBuffer xyz = BufferUtils.createFloatBuffer(44000 * 3);
    private final FloatBuffer normals = BufferUtils.createFloatBuffer(44000 * 3);
    private final FloatBuffer colors = BufferUtils.createFloatBuffer(44000 * 4);
    private final FloatBuffer uv = BufferUtils.createFloatBuffer(44000 * 2);
    private final ShortBuffer wood = BufferUtils.createShortBuffer(44000);
    private final ShortBuffer foliage = BufferUtils.createShortBuffer(44000 * 6);
    private final ShortBuffer sprays = BufferUtils.createShortBuffer(44000 * 3);
    private final Material cutouts;
    private ShortBuffer indices;
    private final Material bark;
    private final Material leaves;
    private final FloatBuffer tangent = BufferUtils.createFloatBuffer(44000 * 4);

    Jungle(Material cutouts, Surfaces surfaces, Material rootWood) {
        this.cutouts = cutouts;
        bark = rootWood.clone();
        bark.setColor("BaseColor", Coast.color(0xb39472));
        bark.setBoolean("UseVertexColor", true);
        bark.setFloat("NormalScale", .63f);
        bark.setFloat("Roughness", 1.04f);
        // Repeat across the trunk and mirror along the grain to hide end seams.
        for (String slot : new String[] { "BaseColorMap", "NormalMap", "MetallicRoughnessMap" }) {
            Texture map = bark.getTextureParam(slot).getTextureValue();
            map.setWrap(Texture.WrapAxis.S, Texture.WrapMode.MirroredRepeat);
            map.setWrap(Texture.WrapAxis.T, Texture.WrapMode.Repeat);
            map.setAnisotropicFilter(2);
        }
        leaves = surfaces.colored("Leaf");
        leaves.setFloat("Metallic", 0f);
        leaves.setFloat("Roughness", 1f);
        leaves.setFloat("NormalScale", .67f);
        leaves.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);
    }

    private float random(float min, float max) {
        return min + (max - min) * rng.nextFloat();
    }

    private int vertex(Vector3f p, Vector3f normal, Vector3f alongU, float sign, ColorRGBA c, float gain,
            float u, float v) {
        int i = xyz.position() / 3;
        xyz.put(p.x).put(p.y).put(p.z);
        normal.normalizeLocal();
        normals.put(normal.x).put(normal.y).put(normal.z);
        colors.put(c.r * gain).put(c.g * gain).put(c.b * gain).put(1);
        Vector3f t = alongU.subtract(normal.mult(normal.dot(alongU))).normalizeLocal();
        tangent.put(t.x).put(t.y).put(t.z).put(sign);
        uv.put(u).put(v);
        return i;
    }

    private void face(int a, int b, int c, int d) {
        indices.put((short) a).put((short) c).put((short) b);
        indices.put((short) c).put((short) d).put((short) b);
    }

    private void limb(Vector3f start, Vector3f end, float base, float tip, int sides) {
        indices = wood;
        float length = start.distance(end);
        Vector3f axis = end.subtract(start).normalizeLocal();
        Vector3f u = axis.cross(Math.abs(axis.y) < .94f ? Vector3f.UNIT_Y : Vector3f.UNIT_Z).normalizeLocal();
        Vector3f v = axis.cross(u);
        ColorRGBA bark = Coast.color(base < .1f ? 0x767935 : 0xa28458);
        int wraps = Math.max(1, Math.round((base + tip) * FastMath.PI * .72f));
        // Duplicate the seam so the grain wraps around each tapered branch.
        for (int i = 0; i <= sides; i++) {
            float fraction = (float) i / sides;
            float a = FastMath.TWO_PI * fraction;
            Vector3f dir = u.mult(FastMath.cos(a)).addLocal(v.mult(FastMath.sin(a)));
            Vector3f normal = dir.add(axis.mult((base - tip) / length));
            Vector3f tangent = axis;
            int j = vertex(start.add(dir.mult(base)), normal, tangent, -1, bark, 1.88f, 0, fraction * wraps);
            vertex(end.add(dir.mult(tip)), normal, tangent, -1, bark, 2.41f, length * .81f, fraction * wraps);
            if (i != 0) {
                face(j - 2, j - 1, j, j + 1);
            }
        }
    }

    // Curved midrib with independently folded sides, taper and serrated tips.
    private void blade(Vector3f stem, float a, float length, float rise, float drop, float width, int steps,
            int tint) {
        indices = foliage;
        float dx = FastMath.cos(a);
        float dz = FastMath.sin(a);
        ColorRGBA color = Coast.color(tint);
        float bend = random(-.37f, .37f);
        float flip = rng.nextBoolean() ? 1 : -1;
        Vector3f across = new Vector3f(flip * dz, 0, -flip * dx);
        for (int k = 0; k <= steps; k++) {
            float t = (float) k / steps;
            float w = width * FastMath.sin(t * FastMath.PI) * random(.8f, 1.17f);
            float x = length * t;
            Vector3f mid = stem.add(dx * x - dz * bend * t * t, rise * t - drop * t * t,
                    dz * x + dx * bend * t * t);
            float slope = (2 * drop * t - rise) / length;
            Vector3f up = new Vector3f(dx * slope, 1, dz * slope).normalizeLocal();
            float v = .01f + t * .98f;
            float radius = flip * .49f * FastMath.sin(FastMath.PI * t);
            int j = vertex(mid.add(-dz * w, -.48f * w, dx * w), up.add(-dz * .53f, 0, dx * .53f), across,
                    -flip, color, 3.7f * (.50f + t * .40f), .5f - radius, v);
            vertex(mid, up, across, -flip, color, 3.7f * (.85f + t * .65f), .5f, v);
            vertex(mid.add(dz * w, -.54f * w, -dx * w), up.add(dz * .53f, 0, -dx * .53f), across, -flip,
                    color, 3.7f * (.58f + t * .31f), .5f + radius, v);
            if (k > 0) {
                face(j - 3, j - 2, j, j + 1);
                face(j - 2, j - 1, j + 1, j + 2);
            }
        }
    }

    // These are curved strips attached to real branches, never camera-facing.
    // The atlas holds a palm frond on the left and two square sprays on the right.
    private enum Spray {
        PALM, TWIG, FIR
    }

    private void spray(Spray type, Vector3f stem, float a, float length, float rise, float drop, float width,
            int steps, int tint, float gain, float frost) {
        indices = sprays;
        float dx = FastMath.cos(a);
        float dz = FastMath.sin(a);
        float bend = length * random(-.115f, .115f);
        float twist = random(-.35f, .35f);
        float u0 = type == Spray.PALM ? 0 : .5f;
        float v0 = type == Spray.FIR ? .5f : 0;
        float span = type == Spray.PALM ? 1 : .5f;
        ColorRGBA base = Coast.color(tint);
        ColorRGBA snow = Coast.color(0xe0f3ff);
        Vector3f across = new Vector3f(dz, 0, -dx);
        for (int k = 0; k <= steps; k++) {
            float t = (float) k / steps;
            float slope = (2 * drop * t - rise) / length;
            Vector3f mid = stem.add(dx * length * t, rise * t - drop * t * t, dz * length * t);
            mid.addLocal(across.mult(bend * t * t));
            float light = gain * (.72f + t * .61f);
            float fold = type == Spray.PALM ? .42f : .31f;
            float bank = twist * (2 * t - 1);
            for (int j = -1; j <= 1; j++) {
                float offset = j * width;
                Vector3f p = mid.add(across.mult(offset));
                p.y += bank * offset - fold * Math.abs(offset);
                Vector3f n = new Vector3f(dx * slope, 1, dz * slope);
                n.addLocal(across.mult(j * fold - bank));
                // Snow gathers on the crest, exposing dark green undersides and tips.
                float cap = frost * (j == 0 ? 1 - .41f * t : .058f + .091f * t);
                ColorRGBA color = base.clone().interpolateLocal(snow, cap);
                float shade = FastMath.interpolateLinear(cap, light, 1.64f) * (j == 0 ? 1 : .79f);
                int i = vertex(p, n, across, -1, color, shade, u0 + .25f + j * .249f, v0 + span * t);
                if (k > 0 && j > -1) {
                    face(i - 4, i - 3, i - 1, i);
                }
            }
        }
    }

    private void vine(Vector3f end, float length) {
        Vector3f prev = end;
        for (int i = 1; i <= 16; i++) {
            float t = i / 16f;
            Vector3f p = end.add(.37f * FastMath.sin(t * 7), -length * t, .19f * FastMath.sin(t * 13));
            limb(prev, p, .046f, .039f, 7);
            blade(p, i * GOLDEN_ANGLE, random(.26f, .52f), .04f, .32f, .18f, 3, 0x63ac39);
            prev = p;
        }
    }

    Node palm() {
        Vector3f p = new Vector3f();
        for (int i = 1; i <= 26; i++) {
            float t = i / 26f;
            Vector3f joint = new Vector3f(3.9f * t * t, 11 * t, 1.1f * FastMath.sin(t * 3));
            float r = .41f - .19f * t;
            limb(p, joint, r * 1.09f, r, 16);
            p = joint;
        }
        for (int i = 0; i < 17; i++) {
            float a = GOLDEN_ANGLE * i;
            float d = random(4, 6);
            float rise = 1.5f + i * .29f;
            float drop = random(3.4f, 5);
            spray(Spray.PALM, p, a, d, rise, drop, random(1.13f, 1.57f), 12, i < 7 ? 0x427334 : 0x8db539,
                    random(1.28f, 1.91f), 0);
        }
        return finish("Coconut palm");
    }

    // Sweep one connected, fluted surface from the root to the tip. Adjacent
    // rings share normals and UVs, even where the tangent changes direction.
    private Vector3f bough(Vector3f start, Vector3f end, float base, float tip, int sides) {
        indices = wood;
        Vector3f bend = new Vector3f(random(-.47f, .47f), -.52f, random(-.45f, .45f));
        Vector3f span = end.subtract(start);
        float length = span.length();
        Vector3f across = span.cross(Math.abs(span.y) < .94f * length ? Vector3f.UNIT_Y : Vector3f.UNIT_Z);
        ColorRGBA tint = Coast.color(0x9b8054);
        int steps = base > .5f ? 11 : 6;
        int wraps = Math.max(1, Math.round((base + tip) * FastMath.PI * .82f));
        for (int k = 0; k <= steps; k++) {
            float t = (float) k / steps;
            Vector3f center = start.add(span.mult(t)).addLocal(bend.mult(FastMath.sin(t * FastMath.PI)));
            Vector3f axis = span.add(bend.mult(FastMath.PI * FastMath.cos(t * FastMath.PI))).normalizeLocal();
            Vector3f around = axis.cross(across).normalizeLocal();
            across = around.cross(axis);
            float radius = FastMath.interpolateLinear(t, base * 1.05f, tip);
            float gain = 1.83f + .38f * t;
            for (int j = 0; j <= sides; j++) {
                float f = (float) j / sides;
                float a = FastMath.TWO_PI * f;
                Vector3f radial = across.mult(FastMath.cos(a)).addLocal(around.mult(FastMath.sin(a)));
                float rib = 5 * a + .93f * t;
                float profile = 1 + .067f * FastMath.sin(rib) + .038f * FastMath.cos(3 * a);
                float slope = .335f * FastMath.cos(rib) - .114f * FastMath.sin(3 * a);
                Vector3f normal = radial.subtract(axis.cross(radial).multLocal(slope / profile));
                normal.addLocal(axis.mult((base - tip) / length));
                Vector3f pos = center.add(radial.mult(radius * profile));
                int i = vertex(pos, normal, axis, -1, tint, gain * profile, t * length * .86f, f * wraps);
                if (k > 0 && j > 0) {
                    face(i - sides - 2, i - 1, i - sides - 1, i);
                }
            }
        }
        return bend;
    }

    Node broadleaf() {
        Vector3f low = new Vector3f(1, 6, 0);
        Vector3f high = new Vector3f(1.7f, 13, .8f);
        bough(new Vector3f(0, -1, 0), low, 1.6f, .93f, 28);
        for (int j = 0; j < 8; j++) {
            float a = j * GOLDEN_ANGLE;
            bough(new Vector3f(.4f, 2.7f, 0),
                    new Vector3f(3.2f * FastMath.cos(a), -.7f, 3.2f * FastMath.sin(a)), .62f, .18f, 10);
        }
        bough(low, high, 1.01f, .53f, 19);
        for (int i = 0; i < 10; i++) {
            float a = i * GOLDEN_ANGLE;
            Vector3f base = low.clone().interpolateLocal(high, i * .093f);
            Vector3f fork = base.add(FastMath.cos(a) * 4, random(1.7f, 5), FastMath.sin(a) * 4);
            bough(base, fork, .63f, .31f, 13);
            for (int j = 0; j < 4; j++) {
                float angle = a + random(-.96f, .96f);
                Vector3f tip = fork.add(FastMath.cos(angle) * 3.75f, random(-.8f, 3.2f),
                        FastMath.sin(angle) * 3.75f);
                Vector3f bend = bough(fork, tip, .34f, .066f, 9);
                if (j == 0 && i % 2 == 0) {
                    vine(tip, Math.min(tip.y - 4.65f, random(4.5f, 8.6f)));
                }
                // Sprays emerge along the branch, not from points floating around its tip.
                for (int k = 0; k < 9; k++) {
                    float f = .42f + .58f * k / 8;
                    Vector3f bud = fork.clone().interpolateLocal(tip, f);
                    bud.addLocal(bend.mult(FastMath.sin(f * FastMath.PI)));
                    float size = random(1.52f, 2.37f);
                    spray(Spray.TWIG, bud, angle + k * GOLDEN_ANGLE, size, random(-.17f, 2.16f),
                            random(.62f, 1.42f), size * .482f, 4, k % 3 == 0 ? 0x8db543 : 0x34754b,
                            random(.91f, 1.66f), 0);
                }
            }
        }
        return finish("Rain tree");
    }

    Node fir(boolean winter) {
        limb(Vector3f.ZERO, new Vector3f(0, 14.67f, 0), .51f, .045f, 20);
        for (int tier = 0; tier < 17; tier++) {
            float h = tier / 16f;
            int arms = 9 - tier / 4;
            for (int arm = 0; arm < arms; arm++) {
                float a = tier * GOLDEN_ANGLE + arm * FastMath.TWO_PI / arms + random(-.16f, .16f);
                Vector3f trunk = new Vector3f(0, 1.85f + 12.69f * h + random(-.32f, .29f), 0);
                float length = (.39f + 4.1f * (1 - h)) * random(.77f, 1.15f);
                Vector3f branch = new Vector3f(FastMath.cos(a), -.24f + h * .37f, FastMath.sin(a));
                limb(trunk, trunk.add(branch.mult(length)), .102f * (1 - .63f * h), .016f, 6);
                float snow = winter ? random(.42f, .93f) : 0;
                for (int pair = 0; pair < 3; pair++) {
                    Vector3f joint = trunk.add(branch.mult(length * (.125f + pair * .291f)));
                    float size = (.58f + length * .35f) * (1 - pair * .083f);
                    for (int side : new int[] { -1, 1 }) {
                        float angle = a + side * random(.41f, 1.07f);
                        spray(Spray.FIR, joint, angle, size, size * (.24f + .86f * h),
                                size * random(.41f, .77f), .48f * size, 4, tier < 6 ? 0x22624d : 0x38795d,
                                1.18f + h, snow);
                    }
                }
            }
        }
        return finish(winter ? "Frosted fir" : "Silver fir");
    }

    // Broad leaves have a raised central rib, drooping edges and small splits.
    private void bananaLeaf(Vector3f stem, float a, float length, float rise, float drop, float width,
            int tint) {
        indices = foliage;
        float dx = FastMath.cos(a);
        float dz = FastMath.sin(a);
        float bend = random(-.38f, .38f);
        ColorRGBA color = Coast.color(tint);
        Vector3f across = new Vector3f(dz, 0, -dx);
        int steps = 30;
        for (int k = 0; k <= steps; k++) {
            float t = (float) k / steps;
            float radius = Math.max(.002f, FastMath.sin(t * FastMath.PI));
            float w = width * radius;
            float slope = (2 * drop * t - rise) / length;
            Vector3f mid = stem.add(dx * length * t - dz * bend * t * t, rise * t - drop * t * t,
                    dz * length * t + dx * bend * t * t);
            float notch = random(0, 1);
            for (int j = -3; j <= 3; j++) {
                float f = j / 3f;
                float edge = Math.abs(f);
                if (edge == 1 && (f < 0 ? notch < .1f : notch > .9f)) {
                    f *= .711f;
                }
                float fold = FastMath.sin(t * 34 + f * 2.7f) * .095f;
                Vector3f p = mid.add(across.mult(w * f));
                p.y += w * (.065f - .51f * f * f + fold * edge);
                Vector3f n = new Vector3f(dx * slope, 1, dz * slope).addLocal(across.mult(f - fold));
                float light = (1.69f - edge * .37f) * (.64f + .64f * t);
                int i = vertex(p, n, across, -1, color, light, .5f + f * .49f * radius, .01f + .98f * t);
                if (k > 0 && j > -3) {
                    face(i - 8, i - 7, i - 1, i);
                }
            }
        }
    }

    Node bananaPlant() {
        for (int i = 0; i < 12; i++) {
            float angle = i * GOLDEN_ANGLE;
            Vector3f base = new Vector3f(.48f * FastMath.cos(angle), random(1, 2.2f),
                    .48f * FastMath.sin(angle));
            limb(Vector3f.ZERO, base, .12f, .09f, 5);
            bananaLeaf(base, angle, random(2.1f, 4.2f), 2 + i * .55f, random(2.4f, 3.9f), random(.53f, .82f),
                    i % 4 == 0 ? 0xaac737 : i % 2 == 0 ? 0x349d58 : 0x20805a);
        }
        return finish("Banana plant");
    }

    // Low shoreline plants break up the bare seam between rock and water.
    Node heliconia() {
        for (int plant = 0; plant < 7; plant++) {
            float a = plant * GOLDEN_ANGLE;
            Vector3f root = new Vector3f(FastMath.cos(a) * .69f, -.21f, (plant - 3) * .57f);
            for (int i = 0; i < 13; i++) {
                float size = random(.76f, 1.62f);
                blade(root, a + GOLDEN_ANGLE * i, size * .72f, size * 2.07f, size * 1.26f,
                        random(.08f, .177f), 8, i % 4 == 0 ? 0x7d9d25 : 0x237742);
            }
            if (plant % 2 == 0) {
                continue;
            }
            float top = random(1.76f, 2.35f);
            limb(root, root.add(0, top, 0), .033f, .021f, 6);
            for (int i = 0; i < 8; i++) {
                Vector3f joint = root.add(0, top - .095f * i, 0);
                blade(joint, a + i * 2.93f, .18f + i * .023f, .066f, -.137f, .104f, 6,
                        i < 2 ? 0xffaa0c : 0xff280a);
            }
        }
        return finish("Heliconia");
    }

    private Node finish(String name) {
        Mesh mesh = new Mesh();
        mesh.setBuffer(Type.Position, 3, copy(xyz));
        mesh.setBuffer(Type.Normal, 3, copy(normals));
        mesh.setBuffer(Type.Color, 4, copy(colors));
        mesh.setBuffer(Type.TexCoord, 2, copy(uv));
        mesh.setBuffer(Type.Tangent, 4, copy(tangent));
        mesh.updateBound();
        Node tree = new Node(name);
        attach(tree, mesh.clone(), wood, bark);
        if (sprays.position() > 0) {
            attach(tree, mesh.clone(), sprays, cutouts);
        }
        if (foliage.position() > 0) {
            attach(tree, mesh, foliage, leaves);
        }
        return tree;
    }

    private static FloatBuffer copy(FloatBuffer source) {
        FloatBuffer result = BufferUtils.createFloatBuffer(source.position()).put(source.flip()).flip();
        source.clear();
        return result;
    }

    private static void attach(Node tree, Mesh mesh, ShortBuffer faces, Material material) {
        mesh.setBuffer(Type.Index, 3,
                BufferUtils.createShortBuffer(faces.position()).put(faces.flip()).flip());
        faces.clear();
        mesh.setStatic();
        Geometry part = new Geometry(tree.getName(), mesh);
        part.setMaterial(material);
        tree.attachChild(part);
    }
}

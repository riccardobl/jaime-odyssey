package org.jmonkeyengine.jaimeodyssey.terrain;

import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.VertexBuffer.Type;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Cylinder;
import com.jme3.scene.shape.Sphere;
import com.jme3.util.BufferUtils;
import com.jme3.util.mikktspace.MikktspaceTangentGenerator;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import jme3tools.optimize.GeometryBatchFactory;

/**
 * Compact, reusable models. Dimensions are half-extents in metres, with facades facing +Z.
 */
final class Architecture {
    private static final int MARBLE = 0xffebcc;
    private static final int TILE = 0xb54a2c;
    private static final int TEAL = 0x28505b;
    private static final int SHADE = 0x172b32;
    private static final int[] STUCCO = { 0xef9a72, 0xffd294, 0xf3b5a4, 0xc98a6e };
    private final Mesh cube = new Box(1, 1, 1);
    private final Mesh drum = new Cylinder(3, 32, 1, 2, true);
    private final Mesh globe = new Sphere(22, 36, 1);
    private final List<Geometry> parts = new ArrayList<>();
    private final Map<Geometry, ColorRGBA> colors = new IdentityHashMap<>();
    private final Mesh blossom = new Sphere(6, 8, 1);
    private final Map<Float, Mesh> arches = new LinkedHashMap<>();
    private final Material stone;
    private final Material glass;
    private final Material lit;
    private final Material tile;
    private final Material timber;
    private final Material surface;
    private final Node[] houses = new Node[4];
    private final Node[] towers = new Node[3];
    final Node rialto;
    final Node salute;
    final Node gold;
    final Node beacon;
    final Node quay;
    final Node ruin;
    final Node observatory;
    final Node refinery;
    final Node antenna;

    Architecture(Surfaces surfaces) {
        surface = surfaces.colored("Plaster");
        stone = surfaces.colored("Limestone");
        glass = surfaces.colored("Casement");
        lit = glass.clone();
        lit.setTexture("EmissiveMap", surfaces.tile("CasementGlow", 2));
        lit.setColor("Emissive", new ColorRGBA(.96f, .46f, .125f, 1));
        lit.setFloat("EmissiveIntensity", 1f);
        tile = surfaces.colored("Coppi");
        timber = surfaces.colored("Timber");
        for (Mesh shape : new Mesh[] { cube, drum, globe, blossom }) {
            MikktspaceTangentGenerator.generate(shape);
        }
        for (int i = 0; i < houses.length; i++) {
            houses[i] = palazzo(i, false);
        }
        for (int i = 0; i < towers.length; i++) {
            towers[i] = tower(i);
        }
        gold = palazzo(0, true);
        salute = basilica();
        rialto = bridge();
        for (int i = 0; i < 5; i++) {
            column(i % 2 == 0 ? MARBLE : TILE, 0, i * 4 + 1, 0, 3 - i * .26f, 2);
        }
        column(SHADE, 0, 19, 0, 2.8f, .34f);
        column(0xffbf55, 0, 20, 0, 1.75f, 1.2f);
        part(globe, TILE, 0, 21.3f, 0, 2.2f, 1.25f, 2.2f);
        beacon = finish("Lighthouse");
        box(0xb89777, 0, 0, 0, 8.6f, 1.3f, 4).setMaterial(stone);
        box(0xf2e5cf, 0, 1.3f, 0, 8.65f, .18f, 4.12f).setMaterial(stone);
        for (int i = -2; i <= 2; i++) {
            float x = 3.3f * i;
            part(drum, 0x9b6845, x, .6f, 4.3f, .21f, .21f, 1.7f).rotate(-FastMath.HALF_PI, 0, 0)
                    .setMaterial(timber);
            column(0x382921, x, 2.19f, 4.3f, .235f, .055f);
            column(0x382921, x, 1.75f, 4.3f, .235f, .045f);
        }
        for (int i = -4; i <= 4; i++) {
            box(0xd0c3ab, i * 1.91f, .9f, 4.07f, .94f, .26f, .1f).setMaterial(stone);
            box(0x7d8163, i * 1.91f, .31f, 4.07f, .94f, .28f, .1f).setMaterial(stone);
        }
        // The quay is repeated on both canals. Keep the hardware inside the
        // outer stone lip, with one warm lantern per section.
        column(SHADE, -3.1f, 1.94f, 3.48f, .192f, .49f);
        column(TEAL, -3.1f, 3.07f, 3.48f, .081f, 1.53f);
        column(SHADE, -3.1f, 4.52f, 3.48f, .292f, .082f);
        box(0xffcc79, -3.1f, 4.961f, 3.48f, .241f, .376f, .241f).setMaterial(lit);
        for (int ax : new int[] { -1, 1 }) {
            for (int az : new int[] { -1, 1 }) {
                box(SHADE, -3.1f + ax * .235f, 4.961f, 3.48f + az * .235f, .023f, .383f, .023f);
            }
        }
        part(blossom, TEAL, -3.1f, 5.34f, 3.48f, .447f, .161f, .447f);
        part(blossom, MARBLE, -3.1f, 5.52f, 3.48f, .078f, .127f, .078f);
        quay = finish("Quay");
        ruin = ruin();
        refinery = refinery();
        observatory = observatory();
        antenna = satellite();
    }

    private Geometry part(Mesh shape, int color, float x, float y, float z, float w, float h, float d) {
        Geometry g = new Geometry("Detail", shape);
        g.setLocalTranslation(x, y, z);
        g.setLocalScale(w, h, d);
        g.setMaterial(surface);
        colors.put(g, Coast.color(color));
        parts.add(g);
        return g;
    }

    private Geometry box(int color, float x, float y, float z, float w, float h, float d) {
        return part(cube, color, x, y, z, w, h, d);
    }

    private void column(int color, float x, float y, float z, float radius, float height) {
        part(drum, color, x, y, z, radius, radius, height).rotate(-FastMath.HALF_PI, 0, 0);
    }

    private Node finish(String name) {
        // Merge once per finish. All instances of a building share these buffers.
        Node model = new Node(name);
        Map<Material, List<Geometry>> groups = new LinkedHashMap<>();
        for (Geometry part : parts) {
            groups.computeIfAbsent(part.getMaterial(), (Material m) -> new ArrayList<>()).add(part);
        }
        for (Map.Entry<Material, List<Geometry>> group : groups.entrySet()) {
            model.attachChild(merge(name, group.getKey(), group.getValue()));
        }
        parts.clear();
        colors.clear();
        return model;
    }

    private Geometry merge(String name, Material material, List<Geometry> pieces) {
        Mesh mesh = new Mesh();
        GeometryBatchFactory.mergeGeometries(pieces, mesh);
        FloatBuffer tint = BufferUtils.createFloatBuffer(mesh.getVertexCount() * 4);
        FloatBuffer uv = mesh.getFloatBuffer(Type.TexCoord);
        int start = 0;
        for (Geometry part : pieces) {
            ColorRGBA c = colors.get(part);
            Vector3f half = part.getLocalScale();
            FloatBuffer normals = part.getMesh().getFloatBuffer(Type.Normal);
            float repeat = material == tile ? 1.8f : 3;
            for (int v = 0; v < part.getVertexCount(); v++) {
                tint.put(c.r).put(c.g).put(c.b).put(1);
                // Keep one framed window per opening and tile large masonry in metre units.
                if (material == glass || material == lit) {
                    continue;
                }
                if (part.getMesh() == cube) {
                    int u = 2 * (start + v);
                    float width = normals.get(3 * v) == 0 ? half.x : half.z;
                    float height = normals.get(3 * v + 1) == 0 ? half.y : half.z;
                    uv.put(u, uv.get(u) * (width * 2 / repeat));
                    uv.put(u + 1, uv.get(u + 1) * (height * 2 / repeat));
                } else if (part.getMesh() == drum) {
                    int u = 2 * (start + v);
                    uv.put(u, uv.get(u) * Math.max(1, Math.round(half.x * FastMath.TWO_PI / repeat)));
                    uv.put(u + 1, uv.get(u + 1) * Math.max(1, half.z * 2 / repeat));
                }
            }
            start += part.getVertexCount();
        }
        mesh.setBuffer(Type.Color, 4, tint.flip());
        mesh.updateBound();
        mesh.setStatic();
        Geometry g = new Geometry(name, mesh);
        g.setMaterial(material);
        return g;
    }

    private void arch(float x, float y, float z, float radius, float rise, float depth, int segments) {
        Mesh mesh = arches.computeIfAbsent(radius,
                (Float r) -> new Arch(r, rise, r * .066f, depth, Math.max(20, segments * 2)));
        part(mesh, MARBLE, x, y, z, 1, 1, 1).setMaterial(stone);
    }

    private Node palazzo(int variant, boolean ornate) {
        int floors = ornate ? 3 : 3 + variant % 2;
        float height = floors * 3.8f;
        box(ornate ? 0xe7c7a6 : STUCCO[variant], 0, height / 2, 0, 7.6f, height / 2, 4.8f);
        box(0xc9a17c, 0, .35f, 0, 7.72f, .61f, 5.12f).setMaterial(stone);
        int shutters = new int[] { 0x204f43, 0x7d352b, 0x155060, 0x344452 }[variant];
        for (int side : new int[] { -1, 1 }) {
            box(0xffeed9, side * 7.41f, height * .5f, 4.77f, .27f, height * .5f, .28f).setMaterial(stone);
            for (int k = 1; k < floors * 6; k += 2) {
                box(0xead6b2, side * 7.36f, k * .633f, 4.78f, .36f, .155f, .34f);
            }
            column(0x6a4839, side * 7.024f, height * .5f, 5.04f, .062f, height * .5f);
        }
        for (int i = 0; i < floors; i++) {
            float y = 2 + 3.8f * i;
            box(MARBLE, 0, y - 1.58f, 4.9f, 7.7f, .15f, .36f);
            for (int side : new int[] { -1, 1 }) {
                box(MARBLE, 7.56f * side, y - 1.58f, 0, .12f, .14f, 5);
                for (int q = -1; q <= 1; q++) {
                    float z = q * 2.68f;
                    box(0x514330, side * 7.61f, y, z, .074f, 1.19f, .74f);
                    box(0xffefcf, side * 7.692f, y, z, .018f, 1.12f, .622f).setMaterial(glass);
                    box(MARBLE, side * 7.69f, y - 1.19f, z, .23f, .085f, .79f);
                    box(MARBLE, side * 7.69f, y + 1.24f, z, .19f, .122f, .74f);
                    for (int sign : new int[] { -1, 1 }) {
                        box(shutters, side * 7.72f, y, z + sign * .923f, .065f, 1.13f, .229f)
                                .rotate(0, .31f * side * sign, 0).setMaterial(timber);
                        box(MARBLE, side * 7.695f, y, z + sign * .655f, .1f, 1.16f, .047f);
                    }
                }
            }
            for (int k = -3; k <= 3; k++) {
                float x = 2.08f * k;
                box(0x422f28, x, y, 4.84f, .718f, 1.29f, .08f);
                int tint = (i * 3 + k + variant) % 4 == 0 ? 0xffc583 : 0xe6f8ff;
                box(tint, x, y, 4.927f, .643f, 1.194f, .022f).setMaterial(glass);
                box(0xffebce, x, y, 4.978f, .027f, 1.21f, .039f);
                box(0xf4d2a4, x, y + .436f, 4.981f, .672f, .034f, .037f);
                box(0x866043, x, y + 1.275f, 4.89f, .79f, .11f, .126f);
                box(MARBLE, x, y + 1.36f, 5.03f, .84f, .087f, .28f);
                if (i == 1 && (ornate || Math.abs(k) < 2)) {
                    box(MARBLE, x, y - 1.35f, 5.33f, 1.04f, .09f, .72f);
                    box(MARBLE, x, y - .57f, 5.9f, 1.04f, .08f, .12f);
                    for (int post = -3; post <= 3; post++) {
                        float px = x + post * .304f;
                        box(MARBLE, px, y - .94f, 5.9f, .042f, .37f, .057f);
                        part(blossom, MARBLE, px, y - 1.07f, 5.9f, .086f, .154f, .086f);
                    }
                    if (!ornate && k == 0) {
                        box(0xa32e2a, x, y - .5f, 5.92f, .46f, .74f, .1f);
                    }
                }
                if (!ornate && i == 0 && k % 3 == 0) {
                    arch(x, y + .61f, 5.03f, .818f, .71f, .15f, 12);
                    for (int f = -3; f <= 3; f++) {
                        box(f % 2 == 0 ? MARBLE : STUCCO[variant], x + f * .25f, y + .27f, 5.56f, .126f,
                                .068f, .61f).rotate(.44f, 0, 0);
                    }
                }
                if (!ornate && (i == 1 || i == 2 && (variant + k) % 2 == 0)) {
                    float z = i == 1 && Math.abs(k) < 2 ? 6.05f : 5.42f;
                    box(0xb64928, x, y - 1, z, .571f, .108f, .164f);
                    for (int f = -2; f <= 2; f++) {
                        float px = x + f * .226f;
                        part(blossom, 0x316227, px, y - .853f, z, .192f, .145f, .201f);
                        part(blossom, f % 2 == 0 ? 0xf02c40 : 0xff8e99, px + .035f, y - .75f, z + .103f,
                                .086f, .086f, .093f);
                    }
                }
                if (ornate) {
                    column(MARBLE, x - .96f, y - .22f, 5.2f, .105f, 1.4f);
                    arch(x, y + .48f, 5.15f, .97f, 1.1f, .24f, 9);
                    box(MARBLE, x, y - 1, 5.43f, 1.04f, .28f, .09f);
                    box(0xffbe44, x, y + 1.62f, 5.2f, .24f, .24f, .23f).rotate(0, 0, .785f);
                } else {
                    for (int sign : new int[] { -1, 1 }) {
                        float sx = x + sign * .83f;
                        box(shutters, sx, y, 5, .15f, 1.18f, .1f).setMaterial(timber);
                        for (int r = -3; r <= 3; r++) {
                            box(shutters, sx, y + r * .274f, 5.12f, .138f, .074f, .065f).rotate(.36f, 0, 0);
                        }
                    }
                    box(MARBLE, x, y - 1.22f, 5.03f, .96f, .095f, .27f);
                }
            }
        }
        box(MARBLE, 0, height, 0, 7.74f, .18f, 5);
        for (int side : new int[] { -1, 1 }) {
            box(0xffbb95, 0, height + .74f, side * 2.56f, 7.85f, .22f, 2.74f).rotate(.21f * side, 0, 0)
                    .setMaterial(tile);
            box(0x653a2a, 0, height + .07f, side * 5.26f, 7.85f, .087f, .088f);
        }
        for (int side : new int[] { -1, 1 }) {
            box(0xc0ad90, side * 5.3f, height + 1.55f, .43f, .48f, 1.21f, .39f);
            box(TILE, side * 5.3f, height + 2.81f, .43f, .61f, .115f, .53f);
            box(MARBLE, 0, height - .36f, side * 4.98f, 7.72f, .067f, .36f);
            for (int j = -11; j <= 11; j++) {
                box(MARBLE, j * .675f, height - .18f, side * 5.17f, .097f, .22f, .19f);
            }
        }
        return finish(ornate ? "Ca' d'Oro" : "Palazzo");
    }

    private Node basilica() {
        part(drum, MARBLE, 0, 7, 0, 10.4f, 10.4f, 7).rotate(-FastMath.HALF_PI, 0, 0).setMaterial(stone);
        for (int i = 0; i < 3; i++) {
            column(MARBLE, 0, 13.7f + i * .29f, 0, 10.63f + i * .26f, .14f);
        }
        column(0xb5b7a9, 0, 16, 0, 7.8f, 3.1f);
        part(globe, 0x719398, 0, 19, 0, 8.6f, 9.5f, 8.6f);
        column(MARBLE, 0, 29, 0, 1.45f, 2);
        part(globe, 0x72908d, 0, 31, 0, 1.66f, 1.66f, 1.66f);
        for (int j = 0; j < 12; j++) {
            float a = j * FastMath.TWO_PI / 12;
            float x = FastMath.cos(a);
            float z = FastMath.sin(a);
            column(MARBLE, 8 * x, 16, 8 * z, .54f, 3.4f);
            for (int k = 0; k < 10; k++) {
                float v = k * FastMath.HALF_PI / 10;
                float r = 8.67f * FastMath.cos(v);
                box(0xaccbc2, r * x, 19 + 9.56f * FastMath.sin(v), r * z, .118f, .83f, .122f).rotate(0, -a, 0)
                        .rotate(0, 0, v);
            }
            float mid = a + FastMath.PI / 12;
            box(TEAL, FastMath.cos(mid) * 7.9f, 16, FastMath.sin(mid) * 7.9f, .21f, 1.88f, .64f).rotate(0,
                    -mid, 0);
            box(0x252327, x * 12.37f, 7, z * 12.37f, .18f, 2.78f, .819f).rotate(0, -a, 0);
            box(0xa6c8c8, x * 12.55f, 7, z * 12.55f, .038f, 2.61f, .737f).rotate(0, -a, 0).setMaterial(glass);
            for (int sign : new int[] { -1, 1 }) {
                float px = x * 12.36f - z * sign * 1.09f;
                float pz = z * 12.36f + x * sign * 1.09f;
                column(MARBLE, px, 6, pz, .231f, 5.49f);
                column(MARBLE, px, 11.48f, pz, .346f, .218f);
                column(MARBLE, px, .961f, pz, .387f, .71f);
            }
            column(MARBLE, 10.1f * x, 12, 10.1f * z, 2.54f, .21f);
            part(drum, MARBLE, 10 * x, 6, 10 * z, 2.4f, 2.4f, 6).rotate(-FastMath.HALF_PI, 0, 0)
                    .setMaterial(stone);
            column(0xb39878, 10 * x, 2.82f, 10 * z, 2.5f, .102f);
            column(MARBLE, 10 * x, 3.09f, 10 * z, 2.64f, .182f);
            column(MARBLE, 10 * x, 1.13f, 10 * z, 2.72f, .58f);
            part(globe, 0x8daba4, 10 * x, 11.6f, 10 * z, 2.57f, 3.66f, 2.57f);
        }
        return finish("Santa Maria della Salute");
    }

    private Node bridge() {
        arch(0, -.2f, 0, 22, 11, 3.4f, 44);
        for (int k = -10; k <= 10; k++) {
            float x = k * 2.08f;
            float base = FastMath.sqrt(1 - x * x / 484) * 11;
            float y = 14.5f - .31f * Math.abs(x);
            for (int side : new int[] { -1, 1 }) {
                box(MARBLE, x, y + .75f, side * 3.25f, 1.09f, .45f, .16f);
                for (int j = -1; j <= 1; j++) {
                    box(0xdec399, x + .55f * j, y + .72f, side * 3.48f, .081f, .52f, .086f);
                }
                box(MARBLE, x, y + 1.34f, side * 3.47f, 1.04f, .083f, .14f);
                arch(x + 1.04f, y + 2.19f, side * 1.84f, .96f, .86f, .26f, 8);
                box(0xdaae83, x, y + 3.06f, side * 1.8f, 1.07f, .29f, .3f);
                column(MARBLE, x, y + 1.84f, side * 1.8f, .22f, 1.57f);
            }
            float slope = -.301f * Math.signum(x);
            box(0xffe6bc, x, (base + y) / 2, 0, 1.06f, (y - base) / 2, 3.23f).setMaterial(stone);
            box(MARBLE, x, y, 0, 1.113f, .23f, 3.68f).rotate(0, 0, slope);
            column(MARBLE, x, y + 1.6f, 0, .26f, 1.8f);
            box(0xffc6a9, x, y + 3.5f, 0, 1.14f, .32f, 2.34f).rotate(0, 0, slope).setMaterial(tile);
        }
        for (int side : new int[] { -1, 1 }) {
            arch(0, 17.2f, side * 1.8f, 2.8f, 1.76f, .34f, 14);
            box(MARBLE, side * 1.65f, 18.91f, 0, 1.8f, .25f, 2.35f).rotate(0, 0, -.33f * side);
        }
        return finish("Ponte di Rialto");
    }

    Node houseFor(int seed) {
        return houses[seed % houses.length];
    }

    Node towerFor(int seed) {
        return towers[seed % towers.length];
    }

    private Node tower(int variant) {
        int floors = 9 + variant * 5;
        box(0x1d475c, 0, floors * 1.7f, 0, 7, floors * 1.7f, 6);
        for (int i = 1; i <= floors; i++) {
            box(variant == 1 ? 0x92b5bb : 0xe2d6c3, 0, i * 3.4f, 0, 7.21f, .21f, 6.3f);
        }
        for (int floor = 0; floor < floors; floor++) {
            for (int pane = 0; pane < 6; pane++) {
                float px = -5.48f + 2.19f * pane;
                boolean warm = (pane * 41 + floor * 19 + variant) % 11 < 2;
                int tint = warm ? 0xffc15e : (pane + floor) % 3 == 0 ? 0xb6dfeb : 0x7094b9;
                box(tint, px, 1.7f + floor * 3.4f, 6.05f, 1, 1.27f, .09f).setMaterial(warm ? lit : glass);
            }
        }
        for (int i = -3; i <= 3; i++) {
            box(0x93bac7, i * 2.19f, floors * 1.7f, 6.19f, .085f, floors * 1.7f, .12f);
        }
        for (int side : new int[] { -1, 1 }) {
            for (int pane = -2; pane <= 2; pane++) {
                box(0x99aebe, side * 7.06f, floors * 1.7f, pane * 2.16f, .12f, floors * 1.7f, .073f);
                for (int i = 0; i < floors; i++) {
                    int light = (pane * 7 + i * 19 + variant * 23) % 8;
                    box(light == 1 ? 0xffc15e : light < 4 ? 0x6799bb : 0xb6d5e4, side * 7.02f,
                            1.7f + 3.4f * i, pane * 2.16f + .93f, .052f, 1.28f, .85f)
                            .setMaterial(light == 1 ? lit : glass);
                }
            }
        }
        for (int i = 0; i < floors; i += 3) {
            box(0x7d939c, 0, i * 3.4f + .17f, 6.62f, 6.85f, .17f, .62f);
            box(0x152939, 0, i * 3.4f + 1.42f, 7.15f, 6.85f, .047f, .06f);
            for (int j = -8; j <= 8; j++) {
                box(SHADE, j * .815f, i * 3.4f + .84f, 7.15f, .033f, .56f, .035f);
            }
        }
        box(TEAL, 0, floors * 3.4f + 1.43f, 0, 4.25f, 1.47f, 3.9f);
        column(SHADE, 2, floors * 3.4f + 4, 2, .14f, 5);
        return finish("Waterfront tower");
    }

    private Node ruin() {
        for (int floor = 0; floor < 9; floor++) {
            float y = floor * 3.48f;
            float w = 7.4f - Math.max(0, floor - 3) * .78f;
            box(0x827065, 7.4f - w, y, 0, w, .29f, 5.3f).rotate(0, 0, -.035f * (floor % 4));
            for (int i = -2; i <= 2; i++) {
                float x = 3.3f * i;
                if (x < 7 - 2 * w) {
                    continue;
                }
                box(0x503931, x, y + 1.77f, 4.92f, .21f, 1.76f, .23f);
                box(0x664136, x, y + 1.69f, -4.92f, .19f, 1.76f, .19f);
                if ((i + floor) % 3 == 0) {
                    box(0xd05d27, x, y + 1.46f, .6f, .6f, .61f, .49f);
                }
                if ((i - floor) % 2 == 0) {
                    box(0x8c5841, x + 1.37f, y + 1.39f, 5.3f, .094f, 2.21f, .17f).rotate(0, 0, -.78f);
                }
                for (int j = -1; j <= 1; j++) {
                    box(0x462e2a, x + j * .26f, y + 3.6f, 5.21f, .044f, 1.18f, .043f).rotate(0, 0, .39f * j);
                }
            }
        }
        return finish("Broken viaduct");
    }

    private Node refinery() {
        for (int i = -1; i <= 1; i++) {
            float x = i * 5.68f;
            int floors = 6 - i;
            for (int j = 0; j < floors; j++) {
                column(j % 2 == 0 ? 0xa94526 : 0x806253, x, j * 5, 0, 2.7f - .15f * j, 2.5f);
                column(0x3e302e, x, j * 5 + 2, 0, 2.89f - .15f * j, .17f);
            }
            for (int j = 0; j < 19; j++) {
                box(0xb37238, x, j * 1.35f, 2.69f, .63f, .052f, .085f);
            }
        }
        return finish("Rust stacks");
    }

    private Node observatory() {
        column(0xd7d8e6, 0, 1.35f, 0, 5.36f, 2);
        part(globe, 0x9caec9, 0, 2.79f, 0, 5.18f, 4.8f, 5.18f);
        for (int i = 0; i < 21; i++) {
            float a = FastMath.TWO_PI * i / 21;
            box(i % 3 == 0 ? 0xff8034 : 0x1d3853, 5.31f * FastMath.sin(a), 2.7f, 5.31f * FastMath.cos(a),
                    .71f, .41f, .19f).rotate(0, a, 0);
        }
        column(MARBLE, 6, 6, 1, .186f, 6);
        part(globe, 0xd1d8d9, 6, 11, 1, 3.11f, .48f, 3.11f).rotate(.66f, 0, .39f);
        return finish("Lunar station");
    }

    private Node satellite() {
        part(drum, MARBLE, 0, 0, 0, 1.46f, 1.46f, 2.85f);
        part(drum, 0xc98d36, 0, 0, 2.75f, 1.15f, 1.15f, .56f);
        part(globe, 0x96a6ad, 0, 0, 3.43f, 1.51f, 1.51f, .36f);
        for (int side : new int[] { -1, 1 }) {
            box(0xae9e87, side * 5, 0, 0, 5, .1f, .11f);
            for (int i = 0; i < 8; i++) {
                for (int j = -1; j <= 1; j++) {
                    box(i % 2 == 0 ? 0x325cd6 : 0x24316f, side * (2.96f + i * 1.05f), j * 1.17f, .22f, .5f,
                            .54f, .1f);
                }
            }
        }
        return finish("Orbital array");
    }
}

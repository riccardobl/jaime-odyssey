package org.jmonkeyengine.jaimeodyssey.terrain;

import com.jme3.asset.AssetManager;
import com.jme3.asset.TextureKey;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.shape.Cylinder;
import com.jme3.scene.shape.Torus;
import com.jme3.texture.Texture;
import com.jme3.util.SkyFactory;
import com.jme3.util.mikktspace.MikktspaceTangentGenerator;
import java.util.Random;
import jme3tools.optimize.GeometryBatchFactory;

/**
 * Places the 3-D riverbank meshes and batches the timber markers.
 */
public final class Coast {
    final Surfaces surfaces;
    private final AssetManager assets;
    private final Random random = new Random(9631);
    private final Material wood;
    private final Material rope;
    private final Material paint;
    private final Material brass;
    private final Material rubber;
    private final Spatial fern;
    private final Spatial stone;
    private final Spatial tree;
    private final Spatial roots;
    private final Spatial palm;
    private final Spatial bananaPlant;
    private final Spatial fir;
    private final Spatial frosted;
    private final Spatial flowers;
    private final Jungle jungle;

    Coast(AssetManager assets, ViewPort scene) {
        this.assets = assets;
        surfaces = new Surfaces(assets);
        wood = surfaces.make("Timber", 0xffdfbd, 1, 0);
        rope = finish(0xc49356, .86f, 0);
        paint = finish(0xffb425, .43f, .12f);
        paint.setColor("Emissive", new ColorRGBA(.27f, .071f, .003f, 1));
        brass = finish(0xf4af48, .29f, .74f);
        rubber = finish(0x291e1a, .53f, .09f);
        roots = model("Roots");
        Spatial rootMesh = roots;
        while (rootMesh instanceof Node) {
            rootMesh = ((Node) rootMesh).getChild(0);
        }
        jungle = new Jungle(new FoliageMaterial(assets, surfaces, scene), surfaces,
                ((Geometry) rootMesh).getMaterial());
        tree = jungle.broadleaf();
        palm = jungle.palm();
        fir = jungle.fir(false);
        frosted = jungle.fir(true);
        bananaPlant = jungle.bananaPlant();
        flowers = jungle.heliconia();
        fern = model("Fern");
        stone = model("Boulder");
    }

    /**
     * @param rgb
     *            packed sRGB value
     * @return the corresponding opaque linear colour
     */
    public static ColorRGBA color(int rgb) {
        return new ColorRGBA().setAsSrgb((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f,
                (rgb & 255) / 255f, 1);
    }

    private Material finish(int tint, float roughness, float metallic) {
        return metallic > .1f ? surfaces.make("Metal", tint, roughness * 2.4f, metallic)
                              : surfaces.make("Plaster", tint, roughness * 1.24f, metallic);
    }

    private Spatial model(String name) {
        Spatial result = assets.loadModel("Models/Sunwake/" + name + ".glb");
        result.depthFirstTraversal((Spatial s) -> {
            if (s instanceof Geometry) {
                Material m = ((Geometry) s).getMaterial();
                if (name.equals("Fern")) {
                    m.setColor("BaseColor", new ColorRGBA(.60f, .97f, .71f, 1));
                } else if (name.equals("Boulder")) {
                    m.setColor("BaseColor", new ColorRGBA(.86f, .95f, .79f, 1));
                    m.setFloat("Roughness", .92f);
                    m.setFloat("NormalScale", 1.28f);
                }
            }
        });
        return result;
    }

    private static Geometry add(Node parent, Mesh mesh, Material material, float x, float y, float z) {
        MikktspaceTangentGenerator.generate(mesh);
        Geometry g = new Geometry("Detail", mesh);
        g.setMaterial(material);
        g.setLocalTranslation(x, y, z);
        parent.attachChild(g);
        return g;
    }

    private float between(float min, float max) {
        return FastMath.interpolateLinear(random.nextFloat(), min, max);
    }

    private void plant(Node n, Spatial source, float x, float y, float z, float size) {
        Spatial s = source.clone(false);
        s.setLocalScale(size);
        s.rotate(0, random.nextFloat() * FastMath.TWO_PI, 0);
        s.setLocalTranslation(x, y, z);
        n.attachChild(s);
    }

    Node grove(int index, int side, float forest, float delta, float alpine, float snow) {
        alpine += .85f * snow;
        random.setSeed(9631L + 137L * index + side);
        Node n = new Node("Riverbank");
        float edge = 2.6f + random.nextFloat();
        if (forest + alpine > .08f) {
            float h = forest + alpine;
            plant(n, stone, side * (edge + 1), -1.32f, -3.2f, 4.65f * h);
            plant(n, stone, side * (edge + 7), -1.35f, 3.2f, (6.7f + random.nextFloat() * 2) * h);
            if ((index & 1) == 0) {
                plant(n, roots, side * (edge - .85f), -.26f, .4f, 2.3f * h);
            }
        }
        if (alpine > .06f) {
            plant(n, snow > between(.12f, .8f) ? frosted : fir, side * 4.7f, -.3f, 1,
                    alpine * (1.22f + random.nextFloat() * .49f));
            plant(n, snow > between(.04f, .61f) ? frosted : fir, side * 11.6f, 2f, -4,
                    alpine * (1.7f + random.nextFloat() * .8f));
        }
        float green = Math.min(1, forest + delta * .74f);
        if (green > .06f) {
            plant(n, bananaPlant, side * (edge + 1), .21f, 2, 1.25f * green);
            plant(n, fern, side * (edge - 1.6f), .56f, -2, 6 * green);
            plant(n, palm, side * (edge + 1), 0, -.5f, (1.1f + random.nextFloat() * .33f) * green);
            plant(n, bananaPlant, side * (edge + 6), 1.56f, 1, 1.91f * green);
            plant(n, tree, side * (edge + 8), -.35f, -3, (1.56f + random.nextFloat() * .5f) * green);
            if ((index & 1) != 0) {
                plant(n, tree, side * (edge + 2), -.25f, 5.76f, 1.21f * green);
            }
            plant(n, flowers, side * 1.25f, .54f, 4.3f, green * between(.89f, 1.36f));
            plant(n, flowers, side * 1.16f, .44f, -4.85f, green * between(.64f, 1.19f));
        }
        return n;
    }

    Node probeGrove(int index, int side) {
        Node trees = grove(index, side, 1, 0, 0, 0);
        trees.setLocalTranslation(side * 18, 0, index == 0 ? -8 : 8);
        return trees;
    }

    /**
     * @return the original jungle pickup mesh
     */
    public Geometry bananas() {
        Spatial model = model("Bananas");
        while (model instanceof Node) {
            model = ((Node) model).getChild(0);
        }
        Geometry bunch = (Geometry) model;
        bunch.setLocalScale(6.6f);
        Material m = bunch.getMaterial();
        m.setColor("Emissive", new ColorRGBA(.36f, .12f, .003f, 1));
        m.setFloat("EmissiveIntensity", 1f);
        m.setFloat("Roughness", .44f);
        return bunch;
    }

    private void post(Node n, float x, float z, float radius, float height, Material stripe) {
        add(n, new Cylinder(3, 24, radius, height + .6f, true), wood, x, height * .5f - .3f, z)
                .rotate(-FastMath.HALF_PI, 0, 0);
        for (int i = 0; i < 6; i++) {
            add(n, new Torus(24, 6, .039f, radius + .026f), rope, x, height - .79f + i * .072f, z)
                    .rotate(FastMath.HALF_PI, 0, .034f);
        }
        if (stripe != null) {
            add(n, new Cylinder(2, 24, radius + .008f, .24f, false), stripe, x, height - .19f, z)
                    .rotate(-FastMath.HALF_PI, 0, 0);
        }
    }

    /**
     * @return a pair of mooring piles centred on the channel
     */
    public Node gate() {
        Node n = new Node("Mooring piles");
        for (int side : new int[] { -1, 1 }) {
            float x = side * Channel.GATE_HALF_WIDTH;
            post(n, x, 0, .39f, 3.8f, paint);
            post(n, x + side * .69f, -.18f, .29f, 2.6f, paint);
            post(n, x + side * .45f, .53f, .24f, 1.8f, null);
        }
        GeometryBatchFactory.optimize(n);
        return n;
    }

    /**
     * @return a fragment used when a log breaks
     */
    public Spatial splinter() {
        Node n = new Node("Broken timber");
        add(n, new Cylinder(4, 14, .14f, .96f, true), wood, 0, 0, 0);
        return n;
    }

    /**
     * @param forked
     *            whether to build the larger branched log
     * @return a driftwood obstacle
     */
    public Node driftwood(boolean forked) {
        Node log = new Node("Driftwood");
        add(log, new Cylinder(6, 32, .45f, 2.65f, true), wood, 0, .15f, 0).rotate(.15f, 1.2f, 0);
        add(log, new Cylinder(2, 12, .14f, 1.37f, true), wood, -.13f, .54f, 0).rotate(-.95f, -.66f, 0);
        if (forked) {
            add(log, new Cylinder(3, 24, .37f, 3.3f, true), wood, -1.32f, .32f, .2f).rotate(.08f, 1.6f, .18f);
            add(log, new Cylinder(3, 20, .2f, 2.55f, true), wood, 1.55f, .36f, -.18f).rotate(-.4f, 1.37f,
                    .32f);
            add(log, new Cylinder(2, 16, .12f, 1.34f, true), wood, -2.13f, .6f, .33f).rotate(-1, .46f, 0);
        }
        GeometryBatchFactory.optimize(log);
        return log;
    }

    /**
     * @return the steering wheel in hull coordinates
     */
    public Node wheel() {
        Node helm = new Node("Helm");
        add(helm, new Torus(56, 14, .032f, .235f), rubber, 0, 0, 0);
        add(helm, new Cylinder(2, 20, .072f, .13f, true), brass, 0, 0, 0);
        for (int i = 0; i < 3; i++) {
            float a = i * FastMath.TWO_PI / 3;
            add(helm, new Cylinder(2, 8, .019f, .26f, true), brass, .13f * FastMath.sin(a),
                    -.13f * FastMath.cos(a), 0).rotate(FastMath.HALF_PI, 0, a);
        }
        helm.setLocalTranslation(0, .85f, .021f);
        helm.rotate(-.43f, 0, 0);
        return helm;
    }

    /**
     * Cubemap faces use OpenGL order and the original top-to-bottom scanlines.
     */
    Spatial sky(Node parent) {
        Texture[] faces = new Texture[6];
        String[] names = { "px", "nx", "py", "ny", "pz", "nz" };
        for (int i = 0; i < faces.length; i++) {
            faces[i] = assets.loadTexture(new TextureKey("Textures/Sunwake/Sky/" + names[i] + ".jpg", false));
        }
        // SkyFactory uses inward normals and accepts west, east, north, south, up, down.
        Spatial sky = SkyFactory.createSky(assets, faces[0], faces[1], faces[5], faces[4], faces[3], faces[2],
                new Vector3f(-1, -1, -1), 10);
        parent.attachChild(sky);
        return sky;
    }
}

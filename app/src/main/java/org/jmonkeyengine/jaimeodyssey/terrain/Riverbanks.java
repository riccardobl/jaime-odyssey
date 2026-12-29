package org.jmonkeyengine.jaimeodyssey.terrain;

import com.jme3.asset.AssetManager;
import com.jme3.light.Light;
import com.jme3.material.Material;
import com.jme3.math.FastMath;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.instancing.InstancedNode;
import java.util.IdentityHashMap;

/**
 * Only the visible window of the prebuilt course belongs to the scene graph.
 */
public final class Riverbanks {
    static final float STEP = Channel.BEND / 8f;
    private static final int CYCLE = Channel.LENGTH / Channel.BEND * 8;
    private final Node scenery;
    private final IdentityHashMap<Material, Material> variants = new IdentityHashMap<>();
    private final Coast coast;
    private final Architecture kit;
    private final Material ground;
    private final Spatial cutter;
    private final Spatial basalt;
    private final Node[] sections = new Node[CYCLE];
    private int first;
    private int end;

    Riverbanks(AssetManager assets, RenderManager renderer, Coast coast, Node root, ViewPort main,
            Spatial sky, RaceLighting lighting, boolean instancing, RacePreload preload) {
        this.coast = coast;
        Node sample = new Node("Probe forest");
        for (Light light : root.getLocalLightList()) {
            sample.addLight(light);
        }
        for (int i = 0; i < 2; i++) {
            sample.attachChild(coast.probeGrove(i, -1));
            sample.attachChild(coast.probeGrove(i, 1));
        }
        lighting.setProbe(RiverLight.bake(assets, renderer, main, sample, sky));
        cutter = assets.loadModel("Models/Sunwake/Cutter.glb");
        basalt = assets.loadModel("Models/Sunwake/Boulder.glb").clone(true);
        basalt.depthFirstTraversal((Spatial s) -> {
            if (s instanceof Geometry) {
                ((Geometry) s).getMaterial().setColor("BaseColor", Coast.color(0xbacaff));
            }
        });
        kit = new Architecture(coast.surfaces);
        ground = coast.surfaces.colored("Gravel");
        scenery = group("Shoreline", instancing);
        scenery.setShadowMode(ShadowMode.Cast);
        root.attachChild(scenery);
        for (int i = 0; i < CYCLE; i++) {
            Node section = build(i);
            if (instancing) {
                prepareMaterials(section, variants);
            }
            sections[i] = section;
            preload.addSection(section);
        }
        System.out.println("SUNWAKE_SECTIONS " + CYCLE);
        System.out.println("SUNWAKE_INSTANCING " + instancing);
    }

    /**
     * @param name
     *            label for the geometry group
     * @param instance
     *            whether hardware instancing is supported
     * @return an empty container ready for batching
     */
    public static Node group(String name, boolean instance) {
        return instance ? new InstancedNode(name) : new Node(name);
    }

    // Keep ordinary and instanced material variants separate, even when e.g.
    // the same timber is also used for moving pieces of driftwood.
    /**
     * Prepares instance-safe material variants and groups repeated meshes.
     *
     * @param node
     *            container created by group
     * @param variants
     *            cache shared by the generated sections
     */
    public static void batch(Node node, IdentityHashMap<Material, Material> variants) {
        if (!(node instanceof InstancedNode)) {
            return;
        }
        prepareMaterials(node, variants);
        ((InstancedNode) node).instance();
    }

    private static void prepareMaterials(Node node, IdentityHashMap<Material, Material> variants) {
        node.depthFirstTraversal((Spatial s) -> {
            if (!(s instanceof Geometry)) {
                return;
            }
            Geometry g = (Geometry) s;
            Material original = g.getMaterial();
            if (g.getBatchHint() == Spatial.BatchHint.Never || original.getParam("UseInstancing") != null) {
                return;
            }
            Material m = variants.computeIfAbsent(original, (Material key) -> {
                Material copy = key.clone();
                copy.setBoolean("UseInstancing", true);
                return copy;
            });
            g.setMaterial(m);
        });
    }

    private void add(Node section, Spatial source, float x, float y, float scale, float yaw) {
        Spatial copy = source.clone(false);
        copy.setLocalScale(scale);
        copy.rotate(0, yaw, 0);
        copy.setLocalTranslation(x, y, 0);
        section.attachChild(copy);
    }

    private void populate(Node part, int index, float s, int side) {
        float forest = Channel.weight(s, Channel.FOREST);
        float delta = Channel.weight(s, Channel.DELTA);
        float alpine = Channel.weight(s, Channel.ALPINE);
        float snow = Channel.weight(s, Channel.SNOW);
        float ruins = Channel.weight(s, Channel.RUINS);
        float moon = Channel.weight(s, Channel.MOON);
        float space = Channel.weight(s, Channel.SPACE);
        float urban = Channel.weight(s, Channel.CITY);
        float venice = Channel.weight(s, Channel.VENICE);
        float sea = Channel.weight(s, Channel.SEA);
        float bank = Channel.width(s);
        int seed = index * 13 + (side + 1) * 23;
        float angle = -side * FastMath.HALF_PI;
        Node grove = coast.grove(index, side, forest, delta, alpine, snow);
        for (Spatial plant : grove.getChildren()) {
            float station = s - plant.getLocalTranslation().z;
            plant.move(Channel.center(station) + side * Channel.width(station), 0, 0);
        }
        if (grove.getQuantity() > 0) {
            part.attachChild(grove);
        }
        float x = Channel.center(s) + side * bank;
        if (ruins > .1f) {
            Node wreck = (seed % 5 == 0) ? kit.refinery : kit.ruin;
            add(part, wreck, x + 7 * side, -.75f, (.7f + .19f * (seed % 4)) * ruins,
                    angle + (seed % 3) * .14f);
            part.getChild(part.getQuantity() - 1).rotate(.13f * (seed % 3), 0, -.18f);
            add(part, basalt, x, -1.32f, 6 * ruins, seed);
        }
        if (moon > .09f) {
            add(part, basalt, x + side * 4, -.72f, (4 + seed % 9) * moon, seed);
            if (seed % 7 == 0) {
                add(part, kit.observatory, x + 10 * side, 1.15f, moon * 1.25f, angle);
            }
        }
        if (space > .06f) {
            add(part, basalt, x + side * (seed % 23), (seed % 21) - 6, (3 + seed % 7) * space, seed);
            part.getChild(part.getQuantity() - 1).rotate(seed, 0, seed * .3f);
            if (seed % 6 == 0) {
                add(part, kit.antenna, x + 11 * side, 9 + seed % 15, space, side * .76f);
                part.getChild(part.getQuantity() - 1).rotate(0, 0, side * .6f);
            }
        }
        if (sea > .18f && seed % 4 == 0) {
            add(part, cutter, Channel.center(s) + side * Math.min(bank - 4, 23 + seed % 22), 0, 1,
                    side * (1.1f + seed % 7 * .09f));
        }
        if ((index == 56 && side < 0) || (index == 87 && side > 0)) {
            add(part, kit.beacon, x + side * 2, .4f, 1.16f, 0);
        }
        if (venice + urban > .18f) {
            add(part, kit.quay, x + side * 3, -.12f, 1, angle);
        }
        if (venice > .18f) {
            if (side > 0 && index == 94) {
                add(part, kit.salute, x + side * 11, 1, 1.2f, angle);
            } else if (side < 0 && index == 101) {
                add(part, kit.gold, x + side * 6, 1.2f, 1.26f, angle);
            } else if (index > 94 || seed % 3 == 0) {
                add(part, kit.houseFor(seed), x + side * 7, .85f, .65f + .41f * venice, angle);
            }
        }
        if (urban > .18f) {
            add(part, kit.towerFor(seed), x + side * 9, .8f, .48f + .65f * urban, angle);
            add(part, kit.towerFor(seed + 1), x + side * 29, 1, 1.62f * urban, angle);
        }
    }

    private Node build(int index) {
        float s = (index + .5f) * STEP;
        Node section = new Node("Shore section");
        populate(section, index, s, -1);
        populate(section, index, s, 1);
        if (index == (int) (Channel.RIALTO / STEP)) {
            add(section, kit.rialto, Channel.center(s), 0, 1, 0);
        }
        Geometry strip = Shore.mesh(s, ground);
        strip.setBatchHint(Spatial.BatchHint.Never);
        strip.setShadowMode(ShadowMode.Off);
        section.attachChild(strip);
        return section;
    }

    private Node section(int tile) {
        return sections[Math.floorMod(tile, CYCLE)];
    }

    private void append() {
        Node part = section(end);
        part.setLocalTranslation(0, 0, -(end + .5f) * STEP);
        scenery.attachChild(part);
        end++;
    }

    private void retire() {
        section(first++).removeFromParent();
    }

    void rebase() {
        for (int i = first; i < end; i++) {
            section(i).move(0, 0, Channel.LENGTH);
        }
        first -= CYCLE;
        end -= CYCLE;
    }

    // Open water has no bank to hide the leading edge. Lower distant
    // geometry below the horizon, continuously restoring it on approach.
    private void horizon(float travel) {
        for (int i = first; i < end; i++) {
            Node section = section(i);
            float d = -section.getLocalTranslation().z - travel;
            float t = FastMath.clamp((d - 161) / 163, 0, 1);
            float drop = 126 * t * t * t;
            if (section.getLocalTranslation().y != -drop) {
                section.setLocalTranslation(0, -drop, section.getLocalTranslation().z);
            }
        }
    }

    void update(float travel) {
        // The extra 20 m keep the chase camera and the back of a tree clear.
        int rear = (int) Math.floor((travel - 20) / STEP);
        if (rear < first || rear > end) {
            while (first < end) {
                retire();
            }
            first = end = rear;
        }
        while (first < rear) {
            retire();
        }
        // Bring in the next reach while its entrance is still hidden. A wider
        // channel needs more lead time because there is no blind corner at sea.
        int bend = (int) Math.floor((travel + 66) / Channel.BEND);
        int target = (bend + 2) * 8 - 2;
        if (Channel.weight(travel + 120, Channel.FOREST) < .96f) {
            target = Math.max(target, rear + 24);
        }
        if (end >= target) {
            horizon(travel);
            return;
        }
        int budget = first == end ? target - end : 1;
        while (end < target && budget-- > 0) {
            append();
        }
        if (scenery instanceof InstancedNode) {
            ((InstancedNode) scenery).instance();
        }
        horizon(travel);
    }
}

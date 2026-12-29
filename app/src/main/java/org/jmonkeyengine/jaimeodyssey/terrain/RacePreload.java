package org.jmonkeyengine.jaimeodyssey.terrain;

import com.jme3.light.Light;
import com.jme3.light.LightList;
import com.jme3.material.Material;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.Renderer;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.instancing.InstancedGeometry;
import com.jme3.scene.instancing.InstancedNode;
import com.jme3.texture.FrameBuffer;
import com.jme3.texture.FrameBuffer.FrameBufferTarget;
import com.jme3.texture.Image.Format;
import java.util.IdentityHashMap;

/**
 * One startup pass over the actual race meshes, including those outside the initial view.
 */
final class RacePreload {
    private final Node scenery;
    private final RaceLighting lighting;
    private final IdentityHashMap<Mesh, IdentityHashMap<Material, Boolean>> seen = new IdentityHashMap<>();
    private int draws;

    RacePreload(boolean instancing, RaceLighting lighting) {
        this.lighting = lighting;
        scenery = Riverbanks.group("Scenery preload", instancing);
    }

    private boolean first(Geometry g) {
        return seen.computeIfAbsent(g.getMesh(), (Mesh key) -> new IdentityHashMap<>()).put(g.getMaterial(),
                Boolean.TRUE) == null;
    }

    void addSection(Node section) {
        section.depthFirstTraversal((Spatial s) -> {
            if (s instanceof Geometry && first((Geometry) s)) {
                scenery.attachChild(s.clone(false));
            }
        });
    }

    private FrameBuffer createTarget() {
        // Match the real scene attachments so the driver sees the same pipeline.
        FrameBuffer target = new FrameBuffer(8, 8, lighting.samples());
        target.addColorTarget(FrameBufferTarget.newTarget(lighting.colorFormat()));
        target.setDepthTarget(FrameBufferTarget.newTarget(Format.Depth));
        return target;
    }

    void run(RenderManager manager, ViewPort view, Node world, Node opponent, Node fruit) {
        if (scenery instanceof InstancedNode) {
            ((InstancedNode) scenery).instance();
        }
        seen.clear();
        // Material.preload has no scene lights. A small real draw also warms
        // the PBR probe variant, its textures and the instanced vertex layout.
        Renderer renderer = manager.getRenderer();
        FrameBuffer previous = renderer.getCurrentFrameBuffer();
        FrameBuffer target = createTarget();
        LightList lights = new LightList(world);
        try {
            if (!lighting.bindTarget(target)) {
                target.dispose();
                target = createTarget();
                renderer.setFrameBuffer(target);
            }
            manager.setCamera(view.getCamera(), false, 8, 8);
            renderer.clearBuffers(true, true, true);
            for (Node group : new Node[] { scenery, world, opponent, fruit }) {
                group.updateGeometricState();
                group.depthFirstTraversal((Spatial s) -> {
                    if (!(s instanceof Geometry)) {
                        return;
                    }
                    Geometry g = (Geometry) s;
                    if (g.isGrouped() || !first(g)) {
                        return;
                    }
                    if (g instanceof InstancedGeometry) {
                        ((InstancedGeometry) g).updateInstances(null);
                    }
                    lights.clear();
                    for (Light light : world.getLocalLightList()) {
                        lights.add(light);
                    }
                    manager.renderGeometry(g, lights);
                    draws++;
                });
            }
        } finally {
            renderer.setFrameBuffer(previous);
            manager.setCamera(view.getCamera(), false);
            target.dispose();
        }
        System.out.println("SUNWAKE_PRELOADED scenery=" + scenery.getTriangleCount() + " meshes="
                + seen.size() + " draws=" + draws);
    }
}

package org.jmonkeyengine.jaimeodyssey.race;

import com.jme3.asset.AssetManager;
import com.jme3.scene.Geometry;
import com.jme3.scene.Spatial;
import java.util.HashMap;
import java.util.Map;

/**
 * One GLB and one shared PBR atlas for removable parts, rivals and pickups.
 */
final class RaceKit {
    private final Map<String, Geometry> pieces = new HashMap<>();

    RaceKit(AssetManager assets) {
        Spatial model = assets.loadModel("Models/Sunwake/Modules.glb");
        model.depthFirstTraversal((Spatial s) -> {
            if (s instanceof Geometry) {
                Geometry g = (Geometry) s;
                pieces.put(g.getMaterial().getName(), g);
            }
        });
    }

    Geometry take(String name) {
        Geometry mesh = pieces.remove(name);
        if (mesh == null) {
            throw new IllegalArgumentException("Missing module " + name);
        }
        return mesh;
    }

    void checkAssignments() {
        if (!pieces.isEmpty()) {
            throw new IllegalStateException("Unassigned kit parts " + pieces.keySet());
        }
    }
}

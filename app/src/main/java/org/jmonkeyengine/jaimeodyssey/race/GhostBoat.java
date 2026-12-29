package org.jmonkeyengine.jaimeodyssey.race;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.material.RenderState.BlendMode;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Quaternion;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import org.jmonkeyengine.jaimeodyssey.player.DriverControl;
import org.jmonkeyengine.jaimeodyssey.player.Stunt;
import org.jmonkeyengine.jaimeodyssey.terrain.Channel;
import org.jmonkeyengine.jaimeodyssey.terrain.Coast;
import org.jmonkeyengine.jaimeodyssey.terrain.River;

/**
 * A purely visual racer sharing cached meshes with the player. No physics or pickups.
 */
final class GhostBoat {
    private final Node boat = new Node("Passing racer");
    private final Quaternion rotation = new Quaternion();
    private final Material enamel;
    private final Material trim;
    private final ColorRGBA ice = Coast.color(0xbdefff);
    private final DriverControl driver;
    private int paint = -1;
    private ColorRGBA tint;

    GhostBoat(AssetManager assets, Coast coast) {
        enamel = translucent(assets);
        trim = translucent(assets);
        boat.attachChild(assets.loadModel("Models/Sunwake/Racer.glb"));
        Node seat = new Node("Ghost driver");
        Spatial pilot = assets.loadModel("Models/Sunwake/Jaime.glb");
        Node wheel = coast.wheel();
        driver = new DriverControl(pilot, wheel, new Stunt());
        seat.addControl(driver);
        seat.attachChild(pilot);
        boat.attachChild(seat);
        boat.attachChild(wheel);
        boat.depthFirstTraversal((Spatial part) -> {
            if (part instanceof Geometry) {
                part.setMaterial(part.getName().startsWith("Enamel") ? enamel : trim);
                part.setQueueBucket(Bucket.Transparent);
                part.setShadowMode(ShadowMode.Off);
            }
        });
    }

    private static Material translucent(AssetManager assets) {
        Material material = new Material(assets, "Common/MatDefs/Misc/Unshaded.j3md");
        material.getAdditionalRenderState().setBlendMode(BlendMode.Alpha);
        material.getAdditionalRenderState().setDepthWrite(false);
        material.setTransparent(true);
        return material;
    }

    void show(Node parent, GhostPose pose, float travel, float time, float alpha) {
        if (paint != pose.paint()) {
            paint = pose.paint();
            tint = Coast.color(RaceScene.paintColor(paint));
        }
        tint.a = alpha;
        ice.a = .56f * alpha;
        enamel.setColor("Color", tint);
        trim.setColor("Color", ice);
        float x = Channel.center(travel) + pose.lane();
        float yaw = Channel.yaw(travel) - .020f * pose.drift();
        float height = River.height(time, x, -travel);
        boat.setLocalTranslation(x, height + .07f, -travel);
        boat.setLocalRotation(rotation.fromAngles(0, yaw, -.009f * pose.drift()));
        driver.setPose(time, pose.speed(), pose.drift(), 0, false, false);
        if (boat.getParent() == null) {
            parent.attachChild(boat);
        }
    }

    void hide() {
        boat.removeFromParent();
    }
}

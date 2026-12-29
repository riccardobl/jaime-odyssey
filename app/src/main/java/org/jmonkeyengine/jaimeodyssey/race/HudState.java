package org.jmonkeyengine.jaimeodyssey.race;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import com.jme3.renderer.Camera;
import org.jmonkeyengine.jaimeodyssey.JaimeOdyssey;

/**
 * Owns the GUI node and refreshes the dock, pause screen or race instruments after simulation.
 */
final class HudState extends BaseAppState {
    private final RaceState race;
    private RaceHud hud;
    private int width;
    private int height;

    HudState(RaceState race) {
        this.race = race;
    }

    @Override
    protected void initialize(Application app) {
        hud = new RaceHud((JaimeOdyssey) app, race, race.scene());
        System.out.println("SUNWAKE_READY triangles=" + race.scene().boatTriangles());
    }

    @Override
    protected void onEnable() {
        ((JaimeOdyssey) getApplication()).getGuiNode().attachChild(hud.board());
        width = height = 0;
    }

    @Override
    protected void onDisable() {
        hud.board().removeFromParent();
    }

    @Override
    protected void cleanup(Application app) {
        hud = null;
    }

    RaceHud controls() {
        return hud;
    }

    @Override
    public void update(float tpf) {
        Camera camera = getApplication().getCamera();
        if (width != camera.getWidth() || height != camera.getHeight()) {
            width = Math.max(1, camera.getWidth());
            height = Math.max(1, camera.getHeight());
            hud.layout(width, height);
        }
        hud.refresh(race.notification());
    }
}

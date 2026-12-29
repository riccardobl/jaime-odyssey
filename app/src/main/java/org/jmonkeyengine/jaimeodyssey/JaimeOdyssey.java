package org.jmonkeyengine.jaimeodyssey;

import com.jme3.app.SimpleApplication;
import com.jme3.system.AppSettings;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.event.MouseAppState;
import org.jmonkeyengine.jaimeodyssey.race.RaceMode;

/**
 * Starts Jaime Odyssey and installs the shared game states.
 */
public final class JaimeOdyssey extends SimpleApplication {
    private RaceMode mode;
    private boolean windowControls;

    /**
     * Starts a desktop window or browser canvas. Mobile hosts start the application themselves.
     *
     * @param settings
     *            platform-specific renderer and display settings
     */
    public void launch(AppSettings settings) {
        windowControls = true;
        mode = new RaceMode();
        mode.applyDisplaySettings(settings);
        settings.setResizable(true);
        settings.setEmulateMouse(false);
        setSettings(settings);
        setShowSettings(false);
        start();
    }

    /**
     * @return whether the host exposes window and frame scheduling controls
     */
    public boolean hasWindowControls() {
        return windowControls;
    }

    @Override
    public void simpleInitApp() {
        // Mobile storage becomes available only after the host has created its view.
        if (mode == null) {
            mode = new RaceMode();
        }
        flyCam.setEnabled(false);
        inputManager.setCursorVisible(true);
        if (inputManager.hasMapping(INPUT_MAPPING_EXIT)) {
            inputManager.deleteMapping(INPUT_MAPPING_EXIT);
        }
        setDisplayFps(mode.showStats());
        setDisplayStatView(mode.showStats());

        // Lemur installs touch picking on hybrid devices. Keep physical mouse picking too.
        GuiGlobals.initialize(this);
        if (windowControls && getContext().getTouchInput() != null) {
            stateManager.attach(new MouseAppState(this));
        }
        stateManager.attach(mode);
    }

    @Override
    public void loseFocus() {
        super.loseFocus();
        if (mode != null) {
            enqueue(mode::releaseInput);
        }
    }
}

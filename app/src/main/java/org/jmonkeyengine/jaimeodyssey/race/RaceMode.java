package org.jmonkeyengine.jaimeodyssey.race;

import com.jme3.app.state.CompositeAppState;
import com.jme3.bullet.BulletAppState;
import com.jme3.system.AppSettings;

/**
 * Attaches the physics space, race, Lemur interface and input as one playable mode.
 */
public final class RaceMode extends CompositeAppState {
    private final RaceSettings preferences = new RaceSettings();
    private final RaceInputState input = new RaceInputState();

    /**
     * Wires the states in initialization order. The race advances Bullet at fixed ticks, so its automatic
     * render-time step must remain disabled even after re-enabling the mode.
     */
    public RaceMode() {
        BulletAppState physics = new BulletAppState();
        physics.setEnabled(false);
        addChild(physics, true);
        RaceState race = addChild(new RaceState(preferences, input, physics));
        addChild(new HudState(race));
        addChild(input);
    }

    /**
     * Applies the player's display preferences before the context is created.
     *
     * @param settings
     *            the launcher's initial settings
     */
    public void applyDisplaySettings(AppSettings settings) {
        settings.setVSync(preferences.enabled("VSync", true));
        settings.setFullscreen(preferences.enabled("Fullscreen", settings.isFullscreen()));
        System.out.println("SUNWAKE_VSYNC " + settings.isVSync());
        System.out.println("SUNWAKE_FULLSCREEN " + settings.isFullscreen());
    }

    /**
     * @return whether the player enabled jME statistics
     */
    public boolean showStats() {
        return preferences.enabled("Stats", false);
    }

    /**
     * Clears held keyboard, mouse and controller inputs on the application thread after losing focus.
     */
    public void releaseInput() {
        input.clear();
    }
}

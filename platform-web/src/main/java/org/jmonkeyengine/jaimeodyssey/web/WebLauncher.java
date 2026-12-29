package org.jmonkeyengine.jaimeodyssey.web;

import com.jme3.system.AppSettings;
import org.jmonkeyengine.jaimeodyssey.JaimeOdyssey;

public final class WebLauncher {
    private WebLauncher() {
    }

    public static void main(String[] args) {
        AppSettings settings = new AppSettings(true);
        // Web creates the virtual device on request. The game activates it during touch races.
        settings.setVirtualJoystick(AppSettings.VIRTUAL_JOYSTICK_ENABLED);
        settings.putString("GhostHost", "wss://odyssey.jmonkeyengine.org/");
        new JaimeOdyssey().launch(settings);
    }
}

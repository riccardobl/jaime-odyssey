package org.jmonkeyengine.jaimeodyssey.web;

import com.jme3.system.AppSettings;
import org.jmonkeyengine.jaimeodyssey.JaimeOdyssey;

public final class WebLauncher {
    private WebLauncher() {
    }

    public static void main(String[] args) {
        AppSettings settings = new AppSettings(true);
        settings.putString("GhostHost", "wss://odyssey.jmonkeyengine.org/");
        new JaimeOdyssey().launch(settings);
    }
}

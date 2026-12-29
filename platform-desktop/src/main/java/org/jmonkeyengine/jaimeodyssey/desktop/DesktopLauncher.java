package org.jmonkeyengine.jaimeodyssey.desktop;

import com.jme3.system.AppSettings;
import org.jmonkeyengine.jaimeodyssey.JaimeOdyssey;

public final class DesktopLauncher {
    private DesktopLauncher() {
    }

    public static void main(String[] args) {
        AppSettings settings = new AppSettings(true);
        settings.setTitle("Jaime Odyssey");
        settings.setResolution(1280, 720);
        settings.setRenderer(AppSettings.ANGLE_GLES3);
        if (args.length > 0 && args[0].startsWith("--server=")) {
            settings.putString("GhostHost", args[0].substring("--server=".length()));
        }
        new JaimeOdyssey().launch(settings);
    }
}

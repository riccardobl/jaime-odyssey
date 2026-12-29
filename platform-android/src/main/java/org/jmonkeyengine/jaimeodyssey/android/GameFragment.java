package org.jmonkeyengine.jaimeodyssey.android;

import com.jme3.app.AndroidHarnessFragment;
import com.jme3.app.LegacyApplication;
import com.jme3.system.AppSettings;
import org.jmonkeyengine.jaimeodyssey.JaimeOdyssey;

public final class GameFragment extends AndroidHarnessFragment {
    @Override
    protected LegacyApplication createApplication() {
        JaimeOdyssey game = new JaimeOdyssey();
        AppSettings settings = new AppSettings(true);
        settings.setEmulateMouse(false);
        game.setSettings(settings);
        game.setShowSettings(false);
        return game;
    }
}

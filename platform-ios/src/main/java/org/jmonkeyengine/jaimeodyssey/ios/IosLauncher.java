package org.jmonkeyengine.jaimeodyssey.ios;

import com.jme3.app.Application;
import com.jme3.app.IosApplicationLauncher;
import org.jmonkeyengine.jaimeodyssey.JaimeOdyssey;

public final class IosLauncher extends IosApplicationLauncher {
    @Override
    protected Application createApplication() {
        return new JaimeOdyssey();
    }
}

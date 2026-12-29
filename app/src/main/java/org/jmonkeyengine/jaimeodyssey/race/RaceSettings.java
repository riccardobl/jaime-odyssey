package org.jmonkeyengine.jaimeodyssey.race;

import com.jme3.system.AppSettings;
import com.jme3.system.JmeSystem;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jmonkeyengine.jaimeodyssey.terrain.RaceLighting;

/**
 * Persists menu preferences independently of the current run and the browser's display size.
 */
final class RaceSettings {
    private static final Logger LOGGER = Logger.getLogger(RaceSettings.class.getName());
    private static final String[] EFFECTS = { "Shadows", "SSAO", "Rays", "Probe" };
    private final File file = new File(JmeSystem.getStorageFolder(), "jaime-odyssey.properties");
    private final AppSettings values = new AppSettings(false);

    RaceSettings() {
        if (file.isFile()) {
            try (FileInputStream input = new FileInputStream(file)) {
                values.load(input);
            } catch (IOException | IllegalArgumentException e) {
                values.clear();
                LOGGER.log(Level.WARNING, "Cannot load game settings", e);
            }
        }
    }

    boolean enabled(String name, boolean fallback) {
        Object value = values.get(name);
        return value instanceof Boolean ? (Boolean) value : fallback;
    }

    int number(String name, int fallback) {
        Object value = values.get(name);
        return value instanceof Integer ? (Integer) value : fallback;
    }

    void restoreEffects(RaceLighting lighting) {
        for (int i = 0; i < EFFECTS.length; i++) {
            boolean current = lighting.enabled(i);
            if (enabled(EFFECTS[i], current) != current) {
                lighting.toggle(i);
            }
        }
    }

    boolean save(int paint, RaceLighting lighting, RaceAudio audio, boolean stats, boolean ghosts,
            AppSettings display) {
        values.putBoolean("Ghosts", ghosts);
        values.putInteger("Paint", paint);
        values.putInteger("Samples", lighting.samples());
        values.putBoolean("Music", audio.musicOn());
        values.putBoolean("Sound", audio.soundOn());
        values.putBoolean("Stats", stats);
        values.setVSync(display.isVSync());
        values.setFullscreen(display.isFullscreen());
        for (int i = 0; i < EFFECTS.length; i++) {
            values.putBoolean(EFFECTS[i], lighting.enabled(i));
        }

        // Keep the previous settings if a write fails, for example when storage is full.
        File temporary = new File(file.getParentFile(), file.getName() + ".tmp");
        try {
            try (FileOutputStream stream = new FileOutputStream(temporary)) {
                values.save(stream);
            }
            // Windows File.renameTo cannot replace an existing settings file.
            if (File.separatorChar == '\\') {
                Files.move(Paths.get(temporary.getPath()), Paths.get(file.getPath()),
                        StandardCopyOption.REPLACE_EXISTING);
            } else if (!temporary.renameTo(file)) {
                throw new IOException("Cannot replace " + file);
            }
            return true;
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Cannot save game settings", e);
            return false;
        }
    }
}

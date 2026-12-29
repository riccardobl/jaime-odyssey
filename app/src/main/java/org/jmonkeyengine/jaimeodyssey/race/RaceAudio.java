package org.jmonkeyengine.jaimeodyssey.race;

import com.jme3.asset.AssetManager;
import com.jme3.audio.AudioData;
import com.jme3.audio.AudioNode;

final class RaceAudio {
    private final AudioNode theme;
    private final AudioNode motor;
    private final AudioNode pickup;
    private final AudioNode splash;
    private final AudioNode slap;
    private boolean musicOn;
    private boolean soundOn;

    RaceAudio(AssetManager assets, RaceSettings preferences) {
        musicOn = preferences.enabled("Music", true);
        soundOn = preferences.enabled("Sound", true);
        theme = load(assets, "River.ogg", true, musicOn ? .39f : 0);
        motor = load(assets, "Outboard.wav", true, soundOn ? .25f : 0);
        pickup = load(assets, "Fruit.wav", false, .47f);
        splash = load(assets, "Impact.wav", false, .7f);
        slap = load(assets, "HullSlap.wav", false, .6f);
    }

    void start() {
        theme.play();
        motor.play();
    }

    void stop() {
        theme.stop();
        motor.stop();
        pickup.stop();
        splash.stop();
        slap.stop();
    }

    private AudioNode load(AssetManager assets, String name, boolean loop, float volume) {
        AudioNode audio = new AudioNode(assets, "Sounds/Sunwake/" + name, AudioData.DataType.Buffer);
        audio.setPositional(false);
        audio.setLooping(loop);
        audio.setVolume(volume);
        return audio;
    }

    boolean musicOn() {
        return musicOn;
    }

    boolean soundOn() {
        return soundOn;
    }

    void toggleMusic() {
        musicOn = !musicOn;
    }

    void toggleSound() {
        soundOn = !soundOn;
    }

    void update(float speed, boolean paused) {
        if (paused || speed == 0 || !soundOn) {
            slap.stop();
        }
        theme.setVolume(musicOn ? paused ? .19f : .39f : 0);
        motor.setVolume(soundOn && !paused ? .21f + speed * .013f : 0);
        motor.setPitch(.62f + speed * .036f);
    }

    void collect(int chain) {
        if (soundOn) {
            pickup.setPitch(.94f + Math.min(chain, 7) * .075f);
            pickup.playInstance();
        }
    }

    void land(float force) {
        if (!soundOn) {
            return;
        }
        slap.setVolume(.32f + .5f * force);
        slap.setPitch(1.13f - .29f * force);
        slap.play();
    }

    void hit() {
        if (soundOn) {
            splash.playInstance();
        }
    }
}

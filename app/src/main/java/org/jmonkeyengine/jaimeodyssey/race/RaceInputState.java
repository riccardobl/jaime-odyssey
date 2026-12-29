package org.jmonkeyengine.jaimeodyssey.race;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.math.FastMath;

/**
 * Combines keyboard, mouse and controller inputs into helm, brake and throttle requests.
 */
final class RaceInputState extends BaseAppState implements ActionListener {
    private static final String[] ACTIONS = { "left", "right", "boost", "brake", "flip", "pause", "reset",
            "go", "pointer" };
    private InputManager inputManager;
    private RaceState race;
    private RaceHud hud;
    private float turn;
    private boolean braking;
    private boolean throttle;
    private boolean left;
    private boolean right;
    private boolean boost;
    private boolean brake;
    private boolean pointer;
    private RaceGamepad pad;

    @Override
    protected void initialize(Application app) {
        inputManager = app.getInputManager();
        race = getState(RaceState.class, true);
        hud = getState(HudState.class, true).controls();
    }

    @Override
    protected void onEnable() {
        bind("left", KeyInput.KEY_A, KeyInput.KEY_LEFT);
        bind("right", KeyInput.KEY_D, KeyInput.KEY_RIGHT);
        bind("boost", KeyInput.KEY_W, KeyInput.KEY_UP);
        bind("brake", KeyInput.KEY_S, KeyInput.KEY_DOWN);
        bind("flip", KeyInput.KEY_SPACE);
        bind("pause", KeyInput.KEY_P, KeyInput.KEY_ESCAPE);
        bind("reset", KeyInput.KEY_R);
        bind("go", KeyInput.KEY_RETURN);
        inputManager.addMapping("pointer", new MouseButtonTrigger(MouseInput.BUTTON_LEFT));
        inputManager.addListener(this, "pointer");
        pad = new RaceGamepad(inputManager, race, getApplication().getContext().getTouchInput() != null);
    }

    @Override
    public void update(float tpf) {
        pad.update();
    }

    @Override
    protected void onDisable() {
        pad.detach();
        pad = null;
        inputManager.removeListener(this);
        for (String action : ACTIONS) {
            if (inputManager.hasMapping(action)) {
                inputManager.deleteMapping(action);
            }
        }
        clear();
    }

    @Override
    protected void cleanup(Application app) {
        inputManager = null;
        race = null;
        hud = null;
    }

    void clear() {
        left = right = pointer = boost = brake = braking = throttle = false;
        if (pad != null) {
            pad.clear();
        }
        turn = 0;
    }

    private int width() {
        return Math.max(1, getApplication().getCamera().getWidth());
    }

    private void bind(String name, int... keys) {
        for (int key : keys) {
            inputManager.addMapping(name, new KeyTrigger(key));
        }
        inputManager.addListener(this, name);
    }

    @Override
    public void onAction(String name, boolean down, float tpf) {
        switch (name) {
            case "reset":
                if (down) {
                    race.reset();
                }
                return;
            case "pause":
                if (down) {
                    race.togglePause();
                }
                return;
            case "go":
                if (down) {
                    race.go();
                }
                return;
            case "left":
                left = down;
                break;
            case "right":
                right = down;
                break;
            case "boost":
                boost = down;
                break;
            case "brake":
                brake = down;
                return;
            case "flip":
                if (down) {
                    race.flip();
                }
                return;
            case "pointer":
                pointer = down && race.isRunningRace() && !race.isRacePaused();
                return;
            default:
                return;
        }
        if (down && !race.isRunningRace()) {
            race.go();
        }
    }

    /**
     * Resolves the latest pointer position against the Lemur controls before each physics tick.
     */
    void sample() {
        float mx = inputManager.getCursorPosition().x;
        float my = inputManager.getCursorPosition().y;
        boolean pressingBrake = pointer && hud.onBrake(mx, my);
        boolean steer = pointer && !pressingBrake && !hud.onFlip(mx, my);
        turn = left == right ? pad.steering() : left ? -1 : 1;
        if (steer) {
            float offset = mx / width() - .5f;
            turn = Math.signum(offset) * FastMath.clamp((Math.abs(offset) - .1f) / .21f, 0, 1);
        }
        braking = brake || pad.braking() || pressingBrake;
        throttle = boost || pad.boosting() || steer && turn == 0;
    }

    float steering() {
        return turn;
    }

    boolean braking() {
        return braking;
    }

    boolean throttle() {
        return throttle;
    }
}

package org.jmonkeyengine.jaimeodyssey.race;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.TouchInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.input.controls.TouchListener;
import com.jme3.input.controls.TouchTrigger;
import com.jme3.input.event.TouchEvent;
import com.jme3.math.FastMath;

/**
 * Converts keys, mouse presses and independent fingers into helm, brake and throttle requests.
 */
final class RaceInputState extends BaseAppState implements ActionListener, TouchListener {
    private static final String[] ACTIONS = { "left", "right", "boost", "brake", "flip", "pause", "reset",
            "go", "pointer", "steer" };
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
    private int helmFinger = -1;
    private int brakeFinger = -1;
    private int boostFinger = -1;
    private float touchX;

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
        if (getApplication().getContext().getTouchInput() != null) {
            inputManager.addMapping("steer", new TouchTrigger(TouchInput.ALL));
            inputManager.addListener(this, "steer");
        }
    }

    @Override
    protected void onDisable() {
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
        helmFinger = brakeFinger = boostFinger = -1;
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

    @Override
    public void onTouch(String name, TouchEvent event, float tpf) {
        int id = event.getPointerId();
        switch (event.getType()) {
            case DOWN:
                if (!race.isRunningRace() || race.isRacePaused()) {
                    break;
                }
                float px = event.getX();
                float py = event.getY();
                // Capture each control independently until its own pointer lifts.
                if (hud.onBrake(px, py)) {
                    if (brakeFinger < 0) {
                        brakeFinger = id;
                    }
                } else if (hud.onFlip(px, py)) {
                    // Lemur owns the flip button.
                    break;
                } else if (hud.onBoost(px, py) || Math.abs(px / width() - .5f) <= .1f) {
                    if (boostFinger < 0) {
                        boostFinger = id;
                    }
                } else if (helmFinger < 0) {
                    helmFinger = id;
                    touchX = px;
                }
                break;
            case MOVE:
                if (id == helmFinger) {
                    touchX = event.getX();
                }
                break;
            case UP:
                if (id == helmFinger) {
                    helmFinger = -1;
                }
                if (id == brakeFinger) {
                    brakeFinger = -1;
                }
                if (id == boostFinger) {
                    boostFinger = -1;
                }
                break;
            default:
                break;
        }
    }

    /**
     * Resolves the latest pointer position against the Lemur controls before each physics tick.
     */
    void sample() {
        float mx = inputManager.getCursorPosition().x;
        float my = inputManager.getCursorPosition().y;
        float px = helmFinger == -1 ? mx : touchX;
        boolean pressingBrake = brakeFinger >= 0 || pointer && hud.onBrake(mx, my);
        boolean steer = helmFinger >= 0
                || pointer && !pressingBrake && !hud.onFlip(mx, my) && !hud.onBoost(mx, my);
        turn = (right ? 1 : 0) - (left ? 1 : 0);
        if (steer) {
            float offset = px / width() - .5f;
            turn = Math.signum(offset) * FastMath.clamp((Math.abs(offset) - .1f) / .21f, 0, 1);
        }
        braking = brake || pressingBrake;
        throttle = boost || boostFinger >= 0 || pointer && (hud.onBoost(mx, my) || steer && turn == 0);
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

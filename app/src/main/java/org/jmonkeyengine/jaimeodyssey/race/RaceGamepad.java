package org.jmonkeyengine.jaimeodyssey.race;

import com.jme3.input.InputManager;
import com.jme3.input.Joystick;
import com.jme3.input.JoystickAxis;
import com.jme3.input.JoystickButton;
import com.jme3.input.JoystickConnectionListener;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.AnalogListener;
import com.jme3.input.controls.JoyAxisTrigger;
import com.jme3.input.virtual.VirtualJoystick;
import com.jme3.input.virtual.VirtualJoystickDynamicLayout;
import com.jme3.input.virtual.VirtualJoystickTheme.TextureKey;
import com.jme3.math.FastMath;
import java.util.ArrayList;
import java.util.List;

/**
 * Gives a physical controller priority over jME's virtual controller. Only the active pad has bindings.
 */
final class RaceGamepad implements JoystickConnectionListener, ActionListener, AnalogListener {
    private static final float DEAD_ZONE = .12f;
    private static final String[] ACTIONS = { "stickLeft", "stickRight", "padLeft", "padRight", "padBoost",
            "padBrake", "padFlip", "padMenu", "rightTrigger", "leftTrigger" };
    private final List<Joystick> controllers = new ArrayList<>();
    private final InputManager input;
    private final RaceState race;
    private final boolean touch;
    private VirtualJoystick virtual;
    private Joystick active;
    private float stick;
    private boolean left;
    private boolean right;
    private boolean boost;
    private boolean brake;
    private boolean rightTrigger;
    private boolean leftTrigger;

    RaceGamepad(InputManager input, RaceState race, boolean touch) {
        this.input = input;
        this.race = race;
        this.touch = touch;
        input.addJoystickConnectionListener(this);
        Joystick[] devices = input.getJoysticks();
        if (devices != null) {
            for (Joystick device : devices) {
                onConnected(device);
            }
        }
    }

    @Override
    public void onConnected(Joystick pad) {
        if (pad instanceof VirtualJoystick) {
            virtual = (VirtualJoystick) pad;
            virtual.setEnabled(false);
            if (touch) {
                virtual.setLayout(new BoatLayout());
            }
        } else if (pad.getButtonCount() > 0 && pad.getXAxis() != null && !controllers.contains(pad)) {
            controllers.add(pad);
        }
        update();
    }

    @Override
    public void onDisconnected(Joystick pad) {
        controllers.remove(pad);
        if (pad == virtual) {
            virtual = null;
        }
        update();
    }

    void update() {
        boolean driving = race.isRunningRace() && !race.isRacePaused();
        Joystick preferred = touch && driving ? virtual : null;
        select(controllers.isEmpty() ? preferred : controllers.get(0));
    }

    private void select(Joystick next) {
        if (active == next) {
            return;
        }
        if (active instanceof VirtualJoystick) {
            ((VirtualJoystick) active).setEnabled(false);
        }
        if (active != null) {
            input.removeListener(this);
            for (String action : ACTIONS) {
                input.deleteMapping(action);
            }
            clear();
        }
        active = next;
        if (next == null) {
            return;
        }

        input.addListener(this, ACTIONS);
        next.getXAxis().assignAxis("stickRight", "stickLeft");
        bind(JoystickButton.BUTTON_XBOX_A, "padBoost");
        bind(JoystickButton.BUTTON_XBOX_B, "padBrake");
        bind(JoystickButton.BUTTON_XBOX_X, "padFlip");
        if (next == virtual) {
            virtual.setEnabled(true);
        } else {
            bind(JoystickButton.BUTTON_XBOX_START, "padMenu");
            bind(JoystickButton.BUTTON_XBOX_DPAD_LEFT, "padLeft");
            bind(JoystickButton.BUTTON_XBOX_DPAD_RIGHT, "padRight");
            bindTrigger(JoystickButton.BUTTON_XBOX_RT, JoystickAxis.AXIS_XBOX_RIGHT_TRIGGER, "rightTrigger");
            bindTrigger(JoystickButton.BUTTON_XBOX_LT, JoystickAxis.AXIS_XBOX_LEFT_TRIGGER, "leftTrigger");
        }
    }

    private void bindTrigger(String buttonId, String axisId, String action) {
        // Some backends only expose analog triggers. Bind one source to avoid duplicate presses.
        if (bind(buttonId, action)) {
            return;
        }
        JoystickAxis axis = active.getAxis(axisId);
        if (axis != null) {
            input.addMapping(action, new JoyAxisTrigger(active.getJoyId(), axis.getAxisId(), false));
        }
    }

    private boolean bind(String logicalId, String action) {
        JoystickButton button = active.getButton(logicalId);
        if (button == null) {
            return false;
        }
        button.assignButton(action);
        return true;
    }

    void detach() {
        input.removeJoystickConnectionListener(this);
        select(null);
    }

    void clear() {
        stick = 0;
        left = right = false;
        brake = boost = false;
        leftTrigger = rightTrigger = false;
    }

    @Override
    public void onAnalog(String name, float value, float tpf) {
        if (tpf > 0 && ("stickLeft".equals(name) || "stickRight".equals(name))) {
            // jME scales analog callbacks by frame time. Physics needs a normalized wheel position.
            float strength = FastMath.clamp((value / tpf - DEAD_ZONE) / (1 - DEAD_ZONE), 0, 1);
            stick = "stickLeft".equals(name) ? -strength : strength;
        }
    }

    @Override
    public void onAction(String name, boolean down, float tpf) {
        switch (name) {
            case "stickLeft":
            case "stickRight":
                if (!down) {
                    stick = 0;
                }
                break;
            case "padLeft":
                left = down;
                break;
            case "padRight":
                right = down;
                break;
            case "padBoost":
                if (down && (!race.isRunningRace() || race.isRacePaused())) {
                    race.go();
                } else {
                    boost = down;
                }
                break;
            case "rightTrigger":
                rightTrigger = down;
                break;
            case "padBrake":
                brake = down;
                break;
            case "leftTrigger":
                leftTrigger = down;
                break;
            case "padFlip":
                if (down) {
                    race.flip();
                }
                break;
            case "padMenu":
                if (down) {
                    if (race.isRunningRace()) {
                        race.togglePause();
                    } else {
                        race.go();
                    }
                }
                break;
            default:
                break;
        }
    }

    float steering() {
        return left == right ? stick : left ? -1 : 1;
    }

    boolean braking() {
        return brake || leftTrigger;
    }

    boolean boosting() {
        return boost || rightTrigger;
    }

    /**
     * Positions the dynamic controls below the horizon, clear of the HUD in both orientations.
     */
    private static final class BoatLayout extends VirtualJoystickDynamicLayout {
        private BoatLayout() {
            super(false);
            setScale(1.34f);
            setAxisPosition(JoystickAxis.AXIS_XBOX_LEFT_THUMB_STICK_X, .18f, .38f);
            addButtonElement(JoystickButton.BUTTON_XBOX_A, "", .79f, .38f, 0, -.10f, .092f, TextureKey.BUTTON,
                    TextureKey.BUTTON_A_ICON);
            addButtonElement(JoystickButton.BUTTON_XBOX_B, "", .79f, .38f, .10f, 0, .092f, TextureKey.BUTTON,
                    TextureKey.BUTTON_B_ICON);
            addButtonElement(JoystickButton.BUTTON_XBOX_X, "", .79f, .38f, -.10f, 0, .092f, TextureKey.BUTTON,
                    TextureKey.BUTTON_X_ICON);
        }
    }
}

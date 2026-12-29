package org.jmonkeyengine.jaimeodyssey.race;

import com.jme3.app.StatsAppState;
import com.jme3.font.BitmapFont;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.jme3.system.AppSettings;
import com.jme3.texture.Texture;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.HAlignment;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.Panel;
import com.simsilica.lemur.VAlignment;
import com.simsilica.lemur.component.QuadBackgroundComponent;
import java.util.function.Consumer;
import org.jmonkeyengine.jaimeodyssey.JaimeOdyssey;
import org.jmonkeyengine.jaimeodyssey.player.Stunt;
import org.jmonkeyengine.jaimeodyssey.terrain.Channel;
import org.jmonkeyengine.jaimeodyssey.terrain.Coast;
import org.jmonkeyengine.jaimeodyssey.terrain.RaceLighting;

/**
 * All interface elements are drawn by Lemur in the game's GUI viewport.
 */
final class RaceHud {
    private static final String[] EFFECTS = { "SHADOWS", "SSAO", "RAYS", "PROBE" };
    private static final int INK = 0x061818;
    private static final int WHITE = 0xfff9e9;
    private static final int MINT = 0x86ffdc;
    private static final int GOLD = 0xffce56;
    private static final int CORAL = 0xff8163;
    private static final int MUTED = 0x62726c;
    private final JaimeOdyssey app;
    private final RaceState game;
    private final boolean touch;
    private final Course course;
    private final RaceAudio audio;
    private final RaceLighting lighting;
    private final Node board = new Node("Jaime Odyssey UI");
    private final BitmapFont race;
    private final BitmapFont body;
    private final StatsAppState stats;
    private final Texture fade;
    private final Texture slant;
    private int w;
    private int h;
    private int state = -1;
    private Label score;
    private Label progress;
    private Label speed;
    private Label target;
    private Label toast;
    private Panel gauge;
    private Label flip;
    private Label brake;
    private Label throttle;
    private int flipColor;
    private int controlPad;
    private boolean braking;
    private boolean boosting;
    private Panel leg;
    private boolean showingStats;

    RaceHud(JaimeOdyssey app, RaceState game, RaceScene scene) {
        this.app = app;
        touch = app.getContext().getTouchInput() != null;
        this.game = game;
        this.course = scene.course;
        this.audio = scene.audio;
        this.lighting = scene.lighting;
        stats = app.getStateManager().getState(StatsAppState.class);
        String dir = "Interface/Sunwake/";
        race = app.getAssetManager().loadFont(dir + "Race.fnt");
        body = app.getAssetManager().loadFont(dir + "Text.fnt");
        fade = app.getAssetManager().loadTexture(dir + "Fade.png");
        slant = app.getAssetManager().loadTexture(dir + "Slant.png");
    }

    Node board() {
        return board;
    }

    private void place(Panel panel, int x, int y, int width, int height, int layer) {
        Vector3f size = new Vector3f(width, height, 1);
        panel.setPreferredSize(size);
        panel.setSize(size);
        panel.setLocalTranslation(x, y, layer);
        board.attachChild(panel);
    }

    private void shade(int height, boolean top) {
        Panel panel = new Panel();
        panel.setBackground(new QuadBackgroundComponent(fade));
        place(panel, top ? w : 0, top ? h - height : height, w, height, 1);
        if (top) {
            panel.rotate(0, 0, FastMath.PI);
        }
    }

    private QuadBackgroundComponent shape(int color, float alpha) {
        QuadBackgroundComponent bg = new QuadBackgroundComponent(slant);
        ColorRGBA tint = Coast.color(color);
        tint.a = alpha;
        bg.setColor(tint);
        return bg;
    }

    private Panel bar(int x, int y, int width, int height, int color, int z) {
        Panel p = new Panel();
        p.setBackground(new QuadBackgroundComponent(Coast.color(color)));
        place(p, x, y, width, height, z);
        return p;
    }

    private Label text(String value, int x, int y, int width, int height, int size, int color,
            HAlignment align) {
        Label label = new Label(value);
        label.setFont(size >= 24 ? race : body);
        label.setFontSize(size);
        label.setTextHAlignment(align);
        label.setTextVAlignment(VAlignment.Center);
        label.setColor(Coast.color(color));
        label.setShadowOffset(new Vector3f(1, -2, -1));
        label.setShadowColor(new ColorRGBA(.001f, .008f, .006f, .82f));
        place(label, x, y, width, height, 12);
        return label;
    }

    private void action(String value, int x, int y, int width, boolean primary, Runnable listener) {
        Button button = new Button(value);
        button.setFont(primary ? race : body);
        button.setFontSize(primary ? 26 : width < 125 ? 15 : 17);
        button.setTextHAlignment(HAlignment.Center);
        button.setTextVAlignment(VAlignment.Center);
        button.setBackground(shape(primary ? GOLD : INK, primary ? 1 : .72f));
        button.setColor(
                Coast.color(primary ? INK : (value.endsWith("  ON") || value.endsWith("X")) ? MINT : WHITE));
        button.setHighlightColor(Coast.color(primary ? 0x894010 : GOLD));
        button.addClickCommands((Button source) -> listener.run());
        place(button, x, y, width, primary ? 54 : 38, 16);
    }

    void layout(int pixelsX, int pixelsY) {
        float scale = Math.max(.54f, Math.min(pixelsX / 400f, pixelsY / 510f));
        scale = Math.min(scale, Math.max(1, pixelsX / 1280f));
        w = Math.round(pixelsX / scale);
        h = Math.round(pixelsY / scale);
        board.setLocalScale(scale);
        state = -1;
    }

    private void paintSelector(boolean narrow) {
        int tile = (w - 24) / 3;
        int step = narrow ? Math.min(45, tile * 2 / RaceScene.paintCount()) : 45;
        int start = narrow ? (w - tile - step * RaceScene.paintCount()) / 2 : w - 292;
        int top = h - (narrow ? 158 : 17);
        if (!narrow) {
            text("HULL", start - 65, top, 55, 38, 17, WHITE, HAlignment.Right);
        }
        for (int i = 0; i < RaceScene.paintCount(); i++) {
            int paintIndex = i;
            Button swatch = new Button("");
            swatch.setBackground(shape(RaceScene.paintColor(i), 1));
            swatch.addClickCommands((Button source) -> {
                game.scene().choosePaint(paintIndex);
                saveSettings();
                state = -1;
            });
            place(swatch, start + i * step, top, step - 3, 38, 16);
            if (i == game.scene().selectedPaint()) {
                bar(start + i * step + 3, top - 42, step - 12, 3, WHITE, 17);
            }
        }
    }

    private boolean saveSettings() {
        return game.saveSettings(stats.getStatsView().isEnabled());
    }

    private void displaySetting(String name, boolean on, int x, int top, int width, Consumer<Boolean> apply) {
        action(name + (on ? "  ON" : "  OFF"), x, h - top, width, false, () -> {
            apply.accept(!on);
            // Restarting the web context reloads the page. Save the choice first.
            if (!saveSettings()) {
                apply.accept(on);
                return;
            }
            state = -1;
            app.restart();
        });
    }

    private void setting(String name, boolean on, int x, int top, int width, Runnable change) {
        action(name + (on ? "  ON" : "  OFF"), x, h - top, width, false, () -> {
            change.run();
            saveSettings();
            state = -1;
        });
    }

    private void settings(boolean narrow) {
        int tile = narrow ? (w - 24) / 3 : Math.min(140, (w - 380) / 4);
        int start = narrow ? (w - tile * 3) / 2 : 16;
        setting("MUSIC", audio.musicOn(), start, 17, tile - 3, audio::toggleMusic);
        setting("SFX", audio.soundOn(), start + tile, 17, tile - 3, audio::toggleSound);
        setting("STATS", showingStats, start + 2 * tile, 17, tile - 3, () -> {
            stats.toggleStats();
            System.out.println("SUNWAKE_STATS " + stats.getStatsView().isEnabled());
        });
        int cols = narrow ? 3 : 4;
        for (int i = 0; i < EFFECTS.length; i++) {
            int effect = i;
            setting(EFFECTS[i], lighting.enabled(i), start + i % cols * tile, 63 + i / cols * 46, tile - 3,
                    () -> lighting.toggle(effect));
        }
        if (app.hasWindowControls()) {
            AppSettings display = app.getSettings();
            displaySetting("VSYNC", display.isVSync(), start + (narrow ? 1 : 3) * tile, narrow ? 109 : 17,
                    tile - 3, display::setVSync);
            displaySetting("FULLSCREEN", display.isFullscreen(), narrow ? start + 2 * tile : w - 188,
                    narrow ? 109 : 67, narrow ? tile - 3 : 163, display::setFullscreen);
        }
        int samples = lighting.samples();
        String msaa = samples > 1 ? samples + "X" : "OFF";
        int x = narrow ? start + 2 * tile : w - 328;
        int y = h - (narrow ? 158 : 67);
        int width = narrow ? tile - 3 : 137;
        action("MSAA  " + msaa, x, y, width, false, () -> {
            lighting.cycleMsaa();
            saveSettings();
            state = -1;
        });
    }

    private void dock() {
        boolean narrow = w < 800;
        int pad = narrow ? 24 : w / 19;
        int bottom = narrow ? 89 : 26;
        int width = w - pad * 2;
        shade(bottom + 235, false);
        shade(narrow ? 235 : 149, true);
        settings(narrow);
        paintSelector(narrow);
        boolean paused = game.isRacePaused();
        String heading = paused ? "PAUSED" : "JAIME ODYSSEY";
        String detail = paused ? course.bananas() + " bananas    /    " + course.points() + " pts    /    "
                + course.gatesCleared() + " gates    /    " + course.metres(game.distance()) + " m"
                               : "Bananas +10     /     Gates +50     /     Flips +200";
        String keys = touch ? "Left stick   /   A  Boost   /   B  Brake   /   X  Flip"
                            : "A/D or stick    W/RT  Boost    S/LT  Brake    Space/X  Flip    Esc/Start  Menu";
        String tip = "Flip for turbo. A miss costs up to " + Stunt.PENALTY + " bananas.";
        bar(pad, bottom + 158, 28, 3, GOLD, 4);
        text(Channel.name(game.distance()), pad + 39, bottom + 169, width - 40, 24, 16, GOLD,
                HAlignment.Left);
        if (game.scene().ghosts.available()) {
            setting("GHOSTS", game.ghostsEnabled(), w - pad - 132, h - bottom - 177, 132, game::toggleGhosts);
        }
        text(heading, pad, bottom + 148, width, 81, narrow ? 51 : 75, WHITE, HAlignment.Left);
        text(detail, pad, bottom + 65, width, 31, narrow ? 16 : 21, WHITE, HAlignment.Left);
        text(keys, pad, bottom + 37, width, 23, 16, MINT, HAlignment.Left);
        text(tip, pad, bottom + 16, width, 23, 16, GOLD, HAlignment.Left);
        action(paused ? "CONTINUE" : "START RACE", narrow ? w / 2 - 107 : w - pad - 214, narrow ? 74 : 101,
                214, true, game::go);
    }

    private void statistics() {
        stats.setDarkenBehind(false);
        // Use the engine's StatsView and FPS counter inside the scaled HUD.
        boolean racing = state == 1;
        boolean narrow = w < 800;
        int top = h - (racing ? 107 : narrow ? 218 : 124);
        float available = top - (racing ? 142 : narrow ? 270 : 207);
        float scale = Math.min(1, Math.max(.4f, available / (stats.getStatsView().getHeight() + 40)));
        int left = racing ? 18 : w - Math.round(211 * scale) - 14;
        float line = stats.getFpsText().getLineHeight();
        float bottom = top - scale * (stats.getStatsView().getHeight() + line);
        Panel frame = new Panel();
        ColorRGBA dark = Coast.color(INK);
        dark.a = .83f;
        frame.setBackground(new QuadBackgroundComponent(dark));
        place(frame, left - 6, top + 5, Math.round(211 * scale), Math.round(top - bottom + 12), 22);
        board.attachChild(stats.getFpsText());
        board.attachChild(stats.getStatsView());
        stats.getFpsText().setLocalScale(scale);
        stats.getStatsView().setLocalScale(scale);
        stats.getFpsText().setLocalTranslation(left, bottom + line * scale, 23);
        stats.getStatsView().setLocalTranslation(left, bottom + line * scale, 23);
    }

    private void instruments() {
        boolean narrow = w < 650;
        int pad = narrow ? 17 : 32;
        int x = w / 2;
        int size = narrow ? 35 : 46;
        shade(148, true);
        shade(122, false);
        text("BANANAS", pad, h - 14, 110, 22, 16, GOLD, HAlignment.Left);
        progress = text("", pad, h - 30, 149, 54, size, WHITE, HAlignment.Left);
        text("SCORE", x - 60, h - 14, 120, 22, 16, WHITE, HAlignment.Center);
        score = text("", x - 70, h - 30, 140, 54, size, GOLD, HAlignment.Center);
        action("II", w - pad - 60, h - 21, 60, false, game::togglePause);
        int length = narrow ? 122 : 190;
        bar(pad, 29, length, 5, MUTED, 4);
        leg = bar(pad, 29, length, 5, GOLD, 6);
        target = text("", pad, 62, length + 15, 28, 19, WHITE, HAlignment.Left);
        toast = text("", x - 135, h - 78, 270, 36, 24, WHITE, HAlignment.Center);
        int right = w - pad;
        speed = text("", right - 130, 79, 87, 50, 37, WHITE, HAlignment.Right);
        text("KM/H", right - 38, 64, 40, 28, 16, WHITE, HAlignment.Right);
        bar(right - 115, 29, 115, 5, MUTED, 4);
        gauge = bar(right - 115, 29, 115, 5, MINT, 6);
        text("BOOST", right - 175, 40, 52, 26, 15, MINT, HAlignment.Right);
        flipColor = MUTED;
        braking = boosting = false;
        if (touch) {
            // A compact legend mirrors the virtual buttons without adding a second row of controls.
            flip = text("X  FLIP", x - 127, 114, 84, 28, 17, MUTED, HAlignment.Center);
            throttle = text("A  BOOST", x - 42, 114, 84, 28, 17, WHITE, HAlignment.Center);
            brake = text("B  BRAKE", x + 43, 114, 84, 28, 17, WHITE, HAlignment.Center);
        } else {
            controlPad = pad;
            brake = text("BRAKE", pad, 122, 94, 38, 18, WHITE, HAlignment.Center);
            brake.setBackground(shape(INK, .74f));
            Button button = new Button("FLIP");
            button.setFont(body);
            button.setFontSize(18);
            button.setTextHAlignment(HAlignment.Center);
            button.setTextVAlignment(VAlignment.Center);
            button.setColor(Coast.color(INK));
            button.setHighlightColor(Coast.color(0x235354));
            button.setBackground(shape(MUTED, .86f));
            button.addClickCommands((Button source) -> game.flip());
            place(button, right - 94, 122, 94, 38, 16);
            flip = button;
        }
    }

    // Mouse coordinates are in viewport pixels, the board uses scaled units.
    private boolean over(float x, float y, int left) {
        float scale = board.getLocalScale().x;
        return x >= left * scale && x <= (left + 94) * scale && Math.abs(y / scale - 103) <= 19;
    }

    boolean onBrake(float x, float y) {
        return !touch && over(x, y, controlPad);
    }

    boolean onFlip(float x, float y) {
        return !touch && over(x, y, w - controlPad - 94);
    }

    private static void write(Label label, String message) {
        if (!message.equals(label.getText())) {
            label.setText(message);
        }
    }

    void refresh(String notification) {
        int current = game.isRacePaused() ? 2 : game.isRunningRace() ? 1 : 0;
        boolean enabled = stats.getStatsView().isEnabled();
        if (state != current || showingStats != enabled) {
            showingStats = enabled;
            state = current;
            board.detachAllChildren();
            if (state == 1) {
                instruments();
            } else {
                dock();
            }
            if (showingStats) {
                statistics();
            }
        }
        if (state != 1) {
            return;
        }
        int tint = !game.canFlip() ? MUTED : game.riskyFlip() ? CORAL : GOLD;
        if (tint != flipColor) {
            flipColor = tint;
            if (touch) {
                flip.setColor(Coast.color(tint));
            } else {
                flip.setBackground(shape(tint, .93f));
            }
            flip.setText((touch ? "X   " : "") + (tint == CORAL ? "FLIP  !" : "FLIP"));
        }
        if (braking != game.isBraking()) {
            braking = game.isBraking();
            if (touch) {
                brake.setColor(Coast.color(braking ? CORAL : WHITE));
            } else {
                brake.setBackground(shape(braking ? CORAL : INK, .86f));
            }
        }
        if (touch && boosting != game.isBoosting()) {
            boosting = game.isBoosting();
            throttle.setColor(Coast.color(boosting ? MINT : WHITE));
        }
        write(score, Long.toString(course.points()));
        write(progress, Integer.toString(course.bananas()));
        write(speed, Integer.toString(game.speedKmh()));
        float off = course.gateX() - game.lanePosition();
        int metres = Math.max(0, Math.round(course.toGate(game.distance())));
        leg.setLocalScale(Math.max(.001f, 1 - (float) metres / Course.GAP), 1, 1);
        String direction = Math.abs(off) < 3.8f ? "GATE" : off > 0 ? "RIGHT >" : "< LEFT";
        write(target, direction + "     " + metres + " m");
        if (!notification.equals(toast.getText())) {
            write(toast, notification);
            boolean warning = notification.startsWith("Hit") || notification.startsWith("Missed")
                    || notification.startsWith("Splash") || notification.startsWith("STEER")
                    || notification.startsWith("SLOW") || notification.startsWith("SPEED");
            toast.setColor(Coast.color(warning ? CORAL : MINT));
        }
        gauge.setLocalScale(Math.max(.001f, game.boostLevel()), 1, 1);
    }
}

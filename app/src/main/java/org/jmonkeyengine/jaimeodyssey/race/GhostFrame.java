package org.jmonkeyengine.jaimeodyssey.race;

import com.jme3.network.AbstractMessage;
import com.jme3.network.serializing.Serializable;
import org.jmonkeyengine.jaimeodyssey.terrain.Channel;

/**
 * A boat's pose in river coordinates. Only the server assigns the player ID.
 */
@Serializable(id = GhostFrame.TYPE)
public final class GhostFrame extends AbstractMessage {
    static final short TYPE = 3101;
    static final String GAME = "Jaime Odyssey";
    static final int VERSION = 1;
    static final int PORT = 5110;
    static final float PERIOD = .2f;
    static final int MAX_NEIGHBORS = 6;
    int player;
    int sequence;
    float distance;
    float lane;
    float speed;
    float drift;
    byte paint;

    /**
     * Used by SpiderMonkey's field serializer.
     */
    public GhostFrame() {
        super(false);
    }

    GhostFrame(int sequence, float distance, float lane, float speed, float drift, int paint) {
        this();
        this.sequence = sequence;
        this.distance = distance;
        this.lane = lane;
        this.speed = speed;
        this.drift = drift;
        this.paint = (byte) paint;
    }

    boolean valid() {
        return distance >= 0 && distance < Channel.LENGTH && Math.abs(lane) <= 64 && speed >= 0 && speed <= 45
                && Math.abs(drift) <= 35 && paint >= 0 && paint < 6;
    }

    static float separation(float from, float to) {
        float delta = to - from;
        if (delta > Channel.LENGTH / 2f) {
            return delta - Channel.LENGTH;
        }
        if (delta < -Channel.LENGTH / 2f) {
            return delta + Channel.LENGTH;
        }
        return delta;
    }
}

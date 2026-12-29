package org.jmonkeyengine.jaimeodyssey.race;

import org.jmonkeyengine.jaimeodyssey.terrain.Channel;

/**
 * Interpolates corrections on the short arc of the course. Prediction stops after a missed update.
 */
final class GhostPose {
    private GhostFrame sample;
    private float age;
    private float fade;
    private float distance;
    private float lane;
    private float drift;

    void accept(GhostFrame next) {
        if (sample != null && next.sequence <= sample.sequence) {
            return;
        }
        if (sample == null || Math.abs(GhostFrame.separation(distance, next.distance)) > 22) {
            distance = next.distance;
            lane = next.lane;
            drift = next.drift;
            fade = 0;
        }
        sample = next;
        age = 0;
    }

    void update(float dt) {
        float horizon = GhostFrame.PERIOD * 1.5f;
        float step = Math.min(dt, Math.max(0, horizon - age));
        age += dt;
        float ahead = Math.min(age, horizon);
        float blend = 1 - (float) Math.exp(-10 * dt);
        distance += sample.speed * step;
        distance += blend * GhostFrame.separation(distance, sample.distance + sample.speed * ahead);
        distance = (distance + Channel.LENGTH) % Channel.LENGTH;
        lane += drift * step;
        lane += blend * (sample.lane + sample.drift * ahead - lane);
        drift += blend * (sample.drift - drift);
        fade = Math.max(0, Math.min(1, fade + (age < 1 ? 3 : -2) * dt));
    }

    boolean expired() {
        return age > 1.6f;
    }

    float travel(float viewer) {
        return viewer + GhostFrame.separation(viewer, distance);
    }

    float opacity(float viewer, float viewerLane) {
        float delta = Math.abs(GhostFrame.separation(viewer, distance));
        float near = Math.min(1, .2f * delta + .35f * Math.abs(viewerLane - lane));
        float far = Math.max(0, Math.min(1, (90 - delta) / 18));
        return .58f * fade * far * near;
    }

    float lane() {
        return lane;
    }

    float drift() {
        return drift;
    }

    float speed() {
        return sample.speed;
    }

    int paint() {
        return sample.paint;
    }
}

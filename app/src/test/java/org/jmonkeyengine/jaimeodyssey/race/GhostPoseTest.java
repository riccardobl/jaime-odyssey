package org.jmonkeyengine.jaimeodyssey.race;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.jmonkeyengine.jaimeodyssey.terrain.Channel;
import org.junit.jupiter.api.Test;

final class GhostPoseTest {
    @Test
    void wrapsAcrossTheLapBoundaryInBothDirections() {
        assertEquals(5, GhostFrame.separation(Channel.LENGTH - 3, 2));
        assertEquals(-5, GhostFrame.separation(2, Channel.LENGTH - 3));
        GhostPose pose = new GhostPose();
        pose.accept(new GhostFrame(1, Channel.LENGTH - 1, 0, 20, 0, 2));
        pose.update(.1f);
        assertEquals(Channel.LENGTH + 1, pose.travel(Channel.LENGTH - 2), .01f);
        assertEquals(1, pose.travel(2), .01f);
    }

    @Test
    void blendsCorrectionsAndIgnoresOutOfOrderUpdates() {
        GhostPose pose = new GhostPose();
        pose.accept(new GhostFrame(1, 10, 0, 0, 0, 0));
        pose.accept(new GhostFrame(3, 12, 4, 0, 0, 2));
        pose.accept(new GhostFrame(2, 200, 8, 0, 0, 4));
        pose.update(.05f);
        assertTrue(pose.lane() > 0 && pose.lane() < 4);
        assertTrue(pose.travel(10) > 10 && pose.travel(10) < 12);
        assertEquals(2, pose.paint());
        assertFalse(pose.expired());
    }

    @Test
    void boundsPredictionAndFadesStaleBoats() {
        GhostPose pose = new GhostPose();
        pose.accept(new GhostFrame(1, 30, 0, 20, 0, 0));
        pose.update(.5f);
        assertEquals(36, pose.travel(0), .01f);
        assertEquals(0, pose.opacity(36, 0), .01f);
        assertTrue(pose.opacity(20, 0) > 0);
        pose.update(1.2f);
        assertEquals(36, pose.travel(0), .01f);
        assertEquals(0, pose.opacity(20, 0));
        assertTrue(pose.expired());
    }

    @Test
    void rejectsInvalidSamples() {
        assertTrue(new GhostFrame(1, 0, 12, 38, 0, 5).valid());
        assertFalse(new GhostFrame(2, Float.NaN, 0, 0, 0, 0).valid());
        assertFalse(new GhostFrame(3, 1, 0, Float.POSITIVE_INFINITY, 0, 0).valid());
        assertFalse(new GhostFrame(4, 1, 0, 1, 0, 6).valid());
    }
}

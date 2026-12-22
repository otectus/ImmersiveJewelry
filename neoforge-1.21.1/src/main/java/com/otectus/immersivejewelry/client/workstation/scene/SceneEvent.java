package com.otectus.immersivejewelry.client.workstation.scene;

import org.jetbrains.annotations.Nullable;
import org.joml.Vector3fc;

/**
 * What the pointer did in a station's scene, as the station's behaviour hears it. Node ids are the scene's pick zones; points
 * are in scene pixels of the north-facing station.
 */
public sealed interface SceneEvent permits SceneEvent.Hover, SceneEvent.Click, SceneEvent.Stroke {
    /** The pointer now rests over {@code node} (null: over none). Sent when it changes. */
    record Hover(@Nullable String node) implements SceneEvent {}

    /** A press of {@code button} (0 left, 1 right) on a node that takes clicks. */
    record Click(String node, int button) implements SceneEvent {}

    /**
     * A stroke on a node that takes strokes: {@code HOVER} every frame the free pointer rests over it, {@code START} on the press,
     * {@code MOVE} every frame while held, {@code END} on the release (or when the stroke is cut short). {@code point} is where the
     * pointer's ray meets the upright plane through the node that faces the camera.
     */
    record Stroke(String node, Phase phase, int button, Vector3fc point) implements SceneEvent {
        public enum Phase { HOVER, START, MOVE, END }
    }
}

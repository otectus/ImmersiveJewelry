package com.otectus.immersivejewelry.client.workstation.scene;

import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * One node of a station's scene on this client: where the behaviour put it (scene pixels), whether it takes the pointer now, the
 * tooltip it shows (the scene's, or one the behaviour set), a painter (the {@code work} node draws the station's moving parts)
 * and a short shake (the wheel's jolt on a chip).
 */
public final class NodeView {
    private final StationView station;
    private final SceneDefinition.Node definition;
    private final Vector3f position = new Vector3f(8F, 8F, 8F);
    private boolean enabled = true;
    @Nullable
    private Component tooltip;
    @Nullable
    private NodePainter painter;
    private float shakeAmount;
    private float shakeLeft;
    private float shakeTotal;

    NodeView(StationView station, SceneDefinition.Node definition) {
        this.station = station;
        this.definition = definition;
    }

    public String id() {
        return definition.id();
    }

    public SceneDefinition.Node definition() {
        return definition;
    }

    /** Moves the node to {@code x, y, z} (scene pixels). {@code seconds} is accepted for the old signature; moves are immediate. */
    public void moveTo(float x, float y, float z, float seconds) {
        position.set(x, y, z);
    }

    public Vector3fc position() {
        return position;
    }

    /** Where the node is in the scene now (a copy; scene pixels). */
    public Vector3f scenePosition() {
        return new Vector3f(position);
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    /** A tooltip in place of the scene's own (an empty one shows none); null puts the scene's back. */
    public void setTooltip(@Nullable Component text) {
        tooltip = text;
    }

    /** What the pointer shows over this node: the behaviour's tooltip if it set one, else the scene's, else nothing. */
    @Nullable
    public Component tooltip() {
        if (tooltip != null) return tooltip;
        return definition.tooltip() == null ? null : Component.translatable(definition.tooltip());
    }

    /** Whether the node says anything under the pointer (a tooltip of its own or the scene's). */
    boolean hasTooltip() {
        return tooltip != null || definition.tooltip() != null;
    }

    public void setPainter(@Nullable NodePainter painter) {
        this.painter = painter;
    }

    @Nullable
    NodePainter painter() {
        return painter;
    }

    /** A jolt of {@code amount} scene pixels that dies away over {@code seconds}. */
    public void shake(float amount, float seconds) {
        shakeAmount = Math.max(0F, amount);
        shakeTotal = shakeLeft = Math.max(0.01F, seconds);
    }

    void frame(float dt) {
        if (shakeLeft > 0F) shakeLeft = Math.max(0F, shakeLeft - dt);
    }

    /** The shake's offset now (scene pixels). */
    Vector3f shakeOffset(float age) {
        if (shakeLeft <= 0F || shakeAmount <= 0F) return new Vector3f();
        float strength = shakeAmount * (shakeLeft / shakeTotal);
        return new Vector3f(Mth.sin(age * 91F) * strength, Mth.sin(age * 73F + 1.3F) * strength * 0.5F, Mth.cos(age * 83F) * strength);
    }

    /** Where the node is in the world. */
    public Vec3 worldPosition() {
        return station.toWorld(position.x, position.y, position.z);
    }

    public boolean isHovered() {
        return FocusInput.hovered() == this;
    }
}

package com.otectus.immersivejewelry.client.workstation.scene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.otectus.immersivejewelry.config.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * One station's scene particles: spawned in scene pixels, moved every frame, drawn by the station's renderer as camera-facing
 * sprites in the station's own frame (so they turn with it and stay put on it). At most {@value #MAX} live at once.
 */
final class SceneParticles {
    private static final int DEFAULT_MAX = 12;
    private static final int ABSOLUTE_MAX = 24;
    private static final RenderType TYPE = RenderType.entityTranslucent(TextureAtlas.LOCATION_PARTICLES);
    private final List<Particle> particles = new ArrayList<>();
    private final RandomSource random = RandomSource.create();

    private static final class Particle {
        final ParticleStyle style;
        final Vector3f pos;
        final Vector3f vel;
        final float life, size, seed;
        final int color;
        float age;

        Particle(ParticleStyle style, Vector3f pos, Vector3f vel, float life, float size, int color, float seed) {
            this.style = style;
            this.pos = pos;
            this.vel = vel;
            this.life = life;
            this.size = size;
            this.color = color;
            this.seed = seed;
        }
    }

    boolean isEmpty() {
        return particles.isEmpty();
    }

    void clear() {
        particles.clear();
    }

    private static int budget() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.particles().get() == ParticleStatus.MINIMAL) return 0;
        double density = ClientConfig.get(ClientConfig.PARTICLE_DENSITY);
        if (density <= 0D) return 0;
        double vanilla = mc.options.particles().get() == ParticleStatus.DECREASED ? 0.5D : 1.0D;
        return Mth.clamp((int) Math.round(DEFAULT_MAX * density * vanilla), 1, ABSOLUTE_MAX);
    }

    void spawn(ParticleStyle style, Vector3fc at, Vector3fc velocity, float spread, int count, int color) {
        int max = budget();
        if (max <= 0) {
            particles.clear();
            return;
        }
        for (int i = 0; i < count; i++) {
            while (particles.size() >= max) particles.remove(0);
            Vector3f pos = new Vector3f(at).add(gauss() * spread, gauss() * spread, gauss() * spread);
            float jitter = Math.max(0.3F, velocity.length() * 0.25F);
            Vector3f vel = new Vector3f(velocity).add(gauss() * jitter, gauss() * jitter, gauss() * jitter);
            float life = Mth.lerp(random.nextFloat(), style.minLife(), style.maxLife());
            float size = Mth.lerp(random.nextFloat(), style.minSize(), style.maxSize());
            particles.add(new Particle(style, pos, vel, Math.max(0.05F, life), size, color != 0 ? color : style.color(), random.nextFloat() * 100F));
        }
    }

    private float gauss() {
        return (float) random.nextGaussian() * 0.5F;
    }

    void update(float dt) {
        Iterator<Particle> it = particles.iterator();
        while (it.hasNext()) {
            Particle p = it.next();
            p.age += dt;
            if (p.age >= p.life) {
                it.remove();
                continue;
            }
            ParticleStyle style = p.style;
            p.vel.y += style.gravity() * dt;
            p.vel.mul((float) Math.pow(1F - Mth.clamp(style.drag(), 0F, 0.999F), dt));
            if (style.wobble() > 0F) {
                float t = p.age * 6F + p.seed;
                p.vel.x += Mth.sin(t) * style.wobble() * dt * 6F;
                p.vel.z += Mth.cos(t * 1.3F) * style.wobble() * dt * 6F;
            }
            p.pos.fma(dt, p.vel);
        }
    }

    /**
     * Draws the particles; {@code pose} is the station's frame in scene pixels, {@code right} and {@code up} the camera's axes in
     * that frame, {@code view} the direction it looks.
     */
    void render(PoseStack pose, MultiBufferSource buffers, Vector3fc right, Vector3fc up, Vector3fc view, int light) {
        if (particles.isEmpty()) return;
        if (!(Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES) instanceof TextureAtlas atlas)) return;
        VertexConsumer consumer = buffers.getBuffer(TYPE);
        Matrix4f matrix = pose.last().pose();
        Vector3f a = new Vector3f(), b = new Vector3f();
        for (Particle p : particles) {
            ParticleStyle style = p.style;
            float t = p.age / p.life;
            int frame = Math.min(style.sprites().size() - 1, (int) (t * style.sprites().size()));
            TextureAtlasSprite sprite = atlas.getSprite(style.sprites().get(frame));
            float half = p.size / 2F;
            float alpha = (p.color >>> 24) / 255F * (style.fade() ? 1F - t * t : 1F);
            if (style.stretch() && p.vel.lengthSquared() > 0.01F) {
                Vector3f along = new Vector3f(p.vel).normalize();
                a.set(along).mul(half * (1F + p.vel.length() * 0.06F));
                b.set(along).cross(view).normalize().mul(half * 0.5F);
            } else {
                a.set(up).mul(half);
                b.set(right).mul(half);
            }
            int packed = style.emissive() ? LightTexture.FULL_BRIGHT : light;
            Vector3f c = p.pos;
            corner(consumer, matrix, c.x - b.x - a.x, c.y - b.y - a.y, c.z - b.z - a.z, sprite.getU1(), sprite.getV1(), p.color, alpha, packed);
            corner(consumer, matrix, c.x - b.x + a.x, c.y - b.y + a.y, c.z - b.z + a.z, sprite.getU1(), sprite.getV0(), p.color, alpha, packed);
            corner(consumer, matrix, c.x + b.x + a.x, c.y + b.y + a.y, c.z + b.z + a.z, sprite.getU0(), sprite.getV0(), p.color, alpha, packed);
            corner(consumer, matrix, c.x + b.x - a.x, c.y + b.y - a.y, c.z + b.z - a.z, sprite.getU0(), sprite.getV1(), p.color, alpha, packed);
        }
    }

    private static void corner(VertexConsumer consumer, Matrix4f matrix, float x, float y, float z, float u, float v, int color, float alpha, int light) {
        consumer.addVertex(matrix, x, y, z)
                .setColor((color >> 16 & 0xFF) / 255F, (color >> 8 & 0xFF) / 255F, (color & 0xFF) / 255F, alpha)
                .setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0F, 1F, 0F);
    }
}

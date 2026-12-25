package com.auranite.abloom.client;

import com.auranite.abloom.AbloomMod;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public class TextParticle extends Particle {
    private static final List<TextParticle> VISIBLE_TEXT = new ArrayList<>();

    // Keep normal depth testing while preventing overlapping text from occluding other text.
    private static final Function<RenderType, RenderType> TEXT_RENDER_TYPES =
            Util.memoize(
                    original ->
                            new RenderType(
                                    "abloom_text_particle",
                                    original.format(),
                                    original.mode(),
                                    original.bufferSize(),
                                    original.affectsCrumbling(),
                                    original.sortOnUpload(),
                                    () -> {
                                        original.setupRenderState();
                                        RenderSystem.depthMask(false);
                                    },
                                    () -> {
                                        original.clearRenderState();
                                        RenderSystem.depthMask(true);
                                    }) {});

    private String text;
    private ResourceLocation icon;
    private boolean isPrismatic = false;
    private boolean isBreak = false;
    private int ticksAlive = 0;
    private int originalColor = 0xFFFFFF;
    private static final double BREAK_SHIMMER_SPEED = 0.6;
    private static final float BREAK_SHIMMER_INTENSITY = 1.0f;

    public TextParticle(ClientLevel world, Vec3 pos, Vec3 velocity) {
        super(world, pos.x, pos.y, pos.z, velocity.x, velocity.y, velocity.z);
        this.friction = 0.99F;
        this.gravity = 0.40F;
        this.lifetime = 32;
        this.rCol = 1.0F;
        this.gCol = 1.0F;
        this.bCol = 1.0F;
        this.alpha = 1.0F;
    }

    public void setText(@NotNull String text) {
        this.text = text;
    }

    void setIcon(ResourceLocation icon) {
        this.icon = icon;
    }

    public void setColor(@NotNull Color color) {
        this.rCol = color.r();
        this.gCol = color.g();
        this.bCol = color.b();
        this.alpha = color.a();
    }

    public void setPrismatic(boolean prismatic) {
        this.isPrismatic = prismatic;
    }

    public void setBreak(boolean isBreak) {
        this.isBreak = isBreak;
        if (isBreak) {
            this.originalColor = new Color(this.rCol, this.gCol, this.bCol, this.alpha).getValue();
        }
    }

    public ParticleRenderType getRenderType() {
        return ParticleRenderType.CUSTOM;
    }

    @Override
    public void tick() {
        super.tick();
        this.ticksAlive++;
    }

    @Override
    public void render(VertexConsumer vertexConsumer, Camera camera, float tickDelta) {
        // Let the particle engine handle culling, but draw after clouds and transparency resolve.
        VISIBLE_TEXT.add(this);
    }

    static void clearVisible() {
        VISIBLE_TEXT.clear();
    }

    static void renderVisible(Camera camera, float tickDelta, Matrix4f modelView) {
        try {
            for (TextParticle particle : VISIBLE_TEXT) {
                particle.drawText(camera, tickDelta, modelView);
            }
        } finally {
            VISIBLE_TEXT.clear();
        }
    }

    private void drawText(Camera camera, float tickDelta, Matrix4f modelView) {
        Vec3 cameraPos = camera.getPosition();
        float particleX = (float) (this.xo + (this.x - this.xo) * (double) tickDelta - cameraPos.x);
        float particleY = (float) (this.yo + (this.y - this.yo) * (double) tickDelta - cameraPos.y);
        float particleZ = (float) (this.zo + (this.z - this.zo) * (double) tickDelta - cameraPos.z);
        Matrix4f matrix = new Matrix4f(modelView).translate(particleX, particleY, particleZ);
        matrix = matrix.rotate(camera.rotation());
        matrix = matrix.rotate((float) Math.PI, 0.0F, 1.0F, 0.0F);
        matrix = matrix.scale(-0.025F, -0.025F, -0.025F);
        Minecraft client = Minecraft.getInstance();
        Font textRenderer = client.font;
        MultiBufferSource.BufferSource vertexConsumers = client.renderBuffers().bufferSource();
        MultiBufferSource textBuffers =
                renderType -> vertexConsumers.getBuffer(TEXT_RENDER_TYPES.apply(renderType));
        float textX = (float) textRenderer.width(this.text) / -2.0F;
        float textY = 0.0F;
        int textColor;
        float finalAlpha = this.alpha;
        float renderAge = ticksAlive + tickDelta;

        // Create bold component for rendering (bold without shadow)
        net.minecraft.network.chat.Component boldComponent =
                net.minecraft.network.chat.Component.literal(this.text)
                        .withStyle(Style.EMPTY.withBold(true));

        if (isPrismatic) {
            float hue = (renderAge * 20.0F) % 360.0F;
            int[] rgb = hsbToRgb((int) hue, 1.0F, 1.0F);
            textColor = (rgb[0] << 16) | (rgb[1] << 8) | rgb[2];
        } else if (isBreak && originalColor != 0) {
            double pulse = (Math.sin(renderAge * BREAK_SHIMMER_SPEED) + 1.0) / 2.0;
            int r = (originalColor >> 16) & 0xFF;
            int g = (originalColor >> 8) & 0xFF;
            int b = originalColor & 0xFF;
            int shimmerR = (int) (r + (255 - r) * pulse * BREAK_SHIMMER_INTENSITY);
            int shimmerG = (int) (g + (255 - g) * pulse * BREAK_SHIMMER_INTENSITY);
            int shimmerB = (int) (b + (255 - b) * pulse * BREAK_SHIMMER_INTENSITY);
            textColor = (shimmerR << 16) | (shimmerG << 8) | shimmerB;
        } else {
            textColor = (new Color(this.rCol, this.gCol, this.bCol, this.alpha)).getValue();
        }

        // Interpolate the fade between ticks to avoid visible steps in opacity.
        int fadeStartTick = (int) (lifetime * 0.7);
        if (renderAge >= fadeStartTick) {
            int fadeTicks = lifetime - fadeStartTick;
            float fadeAlpha = (lifetime - renderAge) / fadeTicks;
            finalAlpha *= Math.max(0.0f, Math.min(1.0f, fadeAlpha));
        }
        int opacity = (int) (finalAlpha * 255);
        // Font treats alpha values below 4 as unspecified and makes them fully opaque.
        if (opacity < 4) {
            return;
        }
        textColor = (opacity << 24) | (textColor & 0x00FFFFFF);

        try {
            if (icon != null) {
                textX = (10f - textRenderer.width(boldComponent)) / 2f;
                ElementIcons.draw(icon, matrix, textBuffers, textX - 10f, textY, 8f, opacity);
            }
            textRenderer.drawInBatch(
                    boldComponent,
                    textX,
                    textY,
                    textColor,
                    false,
                    matrix,
                    textBuffers,
                    DisplayMode.NORMAL,
                    0,
                    15728880);
            vertexConsumers.endLastBatch();
        } catch (Exception e) {
            AbloomMod.LOGGER.warn("Failed to render text particle: {}", e.getMessage());
        } finally {
            RenderSystem.depthMask(true);
        }
    }

    /** Converts HSB color to RGB */
    private static int[] hsbToRgb(int hue, float saturation, float brightness) {
        int h = hue % 360;
        float s = saturation;
        float b = brightness;

        float c = b * s;
        float x = c * (1 - Math.abs((h / 60f) % 2 - 1));
        float m = b - c;

        float r, g, bVal;

        if (h < 60) {
            r = c;
            g = x;
            bVal = 0;
        } else if (h < 120) {
            r = x;
            g = c;
            bVal = 0;
        } else if (h < 180) {
            r = 0;
            g = c;
            bVal = x;
        } else if (h < 240) {
            r = 0;
            g = x;
            bVal = c;
        } else if (h < 300) {
            r = x;
            g = 0;
            bVal = c;
        } else {
            r = c;
            g = 0;
            bVal = x;
        }

        int red = (int) ((r + m) * 255);
        int green = (int) ((g + m) * 255);
        int blue = (int) ((bVal + m) * 255);

        return new int[] {red, green, blue};
    }
}

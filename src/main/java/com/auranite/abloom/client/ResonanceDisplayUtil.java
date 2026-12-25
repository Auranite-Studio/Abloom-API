package com.auranite.abloom.client;

import com.auranite.abloom.handler.BuiltinResonance;
import com.auranite.abloom.registries.CustomElementRegistry;
import com.auranite.abloom.handler.ElementDamageHandler;
import com.auranite.abloom.util.ElementResistanceManager;
import com.auranite.abloom.util.ElementResistanceManager.Resistance;
import com.auranite.abloom.util.IElementalType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;

import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ResonanceDisplayUtil {

    private static final int THRESHOLD = ElementDamageHandler.getThreshold();
    private static final float ICON_BASE_SIZE = 10.0F;
    private static final float ICON_SPACING = 2.0F;
    private static final float TEXT_SCALE = 0.5F;
    private static final float ROW_GAP = 4.0F;
    private static final float MARKER_HEIGHT = 4.5F;
    private static final float MARKER_HALF_WIDTH = 3.5F;
    private static final float MARKER_PADDING = 1.5F;

    public static float markedIconStep(Font font) {
        // Reserve both digits even as the countdown changes from 10s to 9s.
        return (font.width("00s") + 2 * (MARKER_HALF_WIDTH + MARKER_PADDING)) * TEXT_SCALE;
    }

    /**
     * Renders accumulated resonance points below existing MobEffect icons. Must be called WHILE
     * poseStack is still in the transformed state (inside push/pop block).
     */
    public static void renderResonanceAccumulation(
            Entity entity,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int entityId,
            Map<IElementalType, Integer> points,
            float iconWidth,
            float iconHeight,
            Font font,
            Minecraft minecraft) {
        if (points.isEmpty()) return;

        float scale =
                (float) com.auranite.abloom.config.AbloomConfig.CLIENT_CONFIG.getRenderScale();
        float scaledIconWidth = ICON_BASE_SIZE * scale;
        float scaledIconHeight = ICON_BASE_SIZE * scale;

        // Collect visible elements (points > 0) in order: built-in first, then custom
        List<IElementalType> visibleElements = new ArrayList<>();
        for (com.auranite.abloom.util.ElementType type :
                com.auranite.abloom.util.ElementType.values()) {
            if (points.getOrDefault(type, 0) > 0) {
                visibleElements.add(type);
            }
        }
        for (String customName : com.auranite.abloom.util.ElementType.getCustomTypeNames()) {
            IElementalType custom =
                    com.auranite.abloom.util.ElementType.getCustomTypeByName(customName)
                            .orElse(null);
            if (custom != null && points.getOrDefault(custom, 0) > 0) {
                visibleElements.add(custom);
            }
        }

        int visibleCount = visibleElements.size();
        if (visibleCount == 0) return;

        // Calculate max icons per row (same logic as EffectRenderUtil)
        int maxIconsPerRow =
                Math.max(
                        1,
                        (int)
                                Math.floor(
                                        (entity.getBbWidth() / 0.0267F * 3.0F + ICON_SPACING)
                                                / (scaledIconWidth + ICON_SPACING)));
        int totalRows = (int) Math.ceil((double) visibleCount / maxIconsPerRow);

        // Position resonance row BELOW all effect rows + gap
        float rowHeight = scaledIconHeight + ICON_SPACING;
        float resonanceRowStartY = -(float) (totalRows - 1) * rowHeight - ROW_GAP;

        for (int row = 0; row < totalRows; row++) {
            int rowStartIdx = row * maxIconsPerRow;
            int rowEndIdx = Math.min(rowStartIdx + maxIconsPerRow, visibleElements.size());

            float rowWidth =
                    (rowEndIdx - rowStartIdx) * scaledIconWidth
                            + Math.max(0, (rowEndIdx - rowStartIdx - 1)) * ICON_SPACING;
            float startX = -rowWidth / 2.0F + scaledIconWidth / 2.0F;
            float rowY = resonanceRowStartY - (float) row * rowHeight;

            for (int i = rowStartIdx; i < rowEndIdx; i++) {
                IElementalType type = visibleElements.get(i);
                int pointsVal = points.getOrDefault(type, 0);
                float halfSize = scaledIconWidth / 2.0F;
                float iconX = startX + (i - rowStartIdx) * (scaledIconWidth + ICON_SPACING);

                PoseStack iconPose = new PoseStack();
                iconPose.mulPose(poseStack.last().pose());
                iconPose.translate(iconX, rowY, 0.0F);

                // Draw element icon
                drawMobElementIcon(iconPose, ElementResistanceManager.getTagResistance(entity.getType(), type),
                        type, halfSize, buffers, minecraft);

                // Draw percentage text
                drawPercentageText(iconPose, pointsVal, halfSize, font, buffers);
            }
        }
    }

    public static void drawMobElementIcon(PoseStack poseStack, Resistance resistance, IElementalType type,
            float halfSize, MultiBufferSource buffers, Minecraft minecraft) {
        drawElementIcon(poseStack, type, halfSize, buffers, minecraft);
        if (resistance == Resistance.ZERO) return;

        // Point in the direction of the damage change, level with the lower number.
        boolean weak = resistance == Resistance.WEAKNESS;
        float step = weak ? -TEXT_SCALE : TEXT_SCALE;
        float x = -halfSize + MARKER_HALF_WIDTH * TEXT_SCALE;
        // Text stays at a fixed scale even when the icon is shrunk in the client settings.
        if (halfSize < ICON_BASE_SIZE / 2.0F) {
            x -= (ICON_BASE_SIZE / 2.0F - halfSize) * (1.0F + TEXT_SCALE);
        }
        float base = halfSize * TEXT_SCALE - MARKER_HEIGHT * step / 2.0F;
        var vertices = buffers.getBuffer(RenderType.gui());
        var matrix = poseStack.last().pose();
        drawTriangle(vertices, matrix, x, base, step, 0xFF201B29);
        drawTriangle(vertices, matrix, x, base + step * 0.65F, step * 0.65F,
                weak ? 0xFF54FF77 : 0xFFFF4848);
    }

    private static void drawTriangle(VertexConsumer vertices, Matrix4f matrix, float x, float y,
            float step, int color) {
        // RenderType.gui uses quads, so the two vertices at the tip coincide.
        vertices.addVertex(matrix, x - MARKER_HALF_WIDTH * step, y, 0).setColor(color);
        vertices.addVertex(matrix, x, y + MARKER_HEIGHT * step, 0).setColor(color);
        vertices.addVertex(matrix, x, y + MARKER_HEIGHT * step, 0).setColor(color);
        vertices.addVertex(matrix, x + MARKER_HALF_WIDTH * step, y, 0).setColor(color);
    }

    public static void drawElementIcon(
            PoseStack poseStack,
            IElementalType type,
            float halfSize,
            MultiBufferSource buffers,
            Minecraft minecraft) {
        var texture = ElementIcons.tooltip(type);
        if (texture == null) {
            drawColoredSquare(poseStack, halfSize, type, buffers);
            return;
        }
        ElementIcons.draw(texture, poseStack.last().pose(), buffers, -halfSize, -halfSize, halfSize * 2, 255);
    }

    /** @deprecated Use {@link ElementIcons#tooltip(IElementalType)} for the actual PNG. */
    @Deprecated
    public static Holder<MobEffect> resolveIcon(IElementalType type) {
        if (type instanceof com.auranite.abloom.util.ElementType builtin) return BuiltinResonance.effectFor(builtin);
        return CustomElementRegistry.getResonanceDisplayEffect(type).orElse(null);
    }

    private static void drawColoredSquare(
            PoseStack poseStack, float halfSize, IElementalType type, MultiBufferSource buffers) {
        int color = ElementDamageHandler.getDamageColor(type);
        float r = ((color >> 16) & 0xFF) / 255.0F;
        float g = ((color >> 8) & 0xFF) / 255.0F;
        float b = (color & 0xFF) / 255.0F;

        VertexConsumer buffer = buffers.getBuffer(RenderType.gui());
        Matrix4f matrix = poseStack.last().pose();
        buffer.addVertex(matrix, -halfSize, -halfSize, 0.0F).setColor(r, g, b, 1.0F);
        buffer.addVertex(matrix, -halfSize, halfSize, 0.0F).setColor(r, g, b, 1.0F);
        buffer.addVertex(matrix, halfSize, halfSize, 0.0F).setColor(r, g, b, 1.0F);
        buffer.addVertex(matrix, halfSize, -halfSize, 0.0F).setColor(r, g, b, 1.0F);
    }

    private static void drawPercentageText(
            PoseStack poseStack, int points, float halfSize, Font font, MultiBufferSource buffers) {
        // Calculate percentage
        int percentage = THRESHOLD > 0 ? (points * 100) / THRESHOLD : 0;
        String text = percentage + "%";

        PoseStack textPose = new PoseStack();
        textPose.mulPose(poseStack.last().pose());
        textPose.scale(TEXT_SCALE, TEXT_SCALE, 1.0F);

        float tw = font.width(text) * TEXT_SCALE;
        float th = 9.0F * TEXT_SCALE;
        // Position text at bottom center of the icon
        font.drawInBatch(
                text,
                halfSize - tw,
                halfSize - th,
                0xFFFFFFFF,
                false,
                textPose.last().pose(),
                buffers,
                DisplayMode.NORMAL,
                0,
                15728880);
    }
}

package com.auranite.abloom.util;

import com.auranite.abloom.config.AbloomConfig;
import com.auranite.abloom.handler.BuiltinResonance;
import com.auranite.abloom.client.ResonanceDisplayUtil;
import com.auranite.abloom.registries.CustomElementRegistry;
import com.auranite.abloom.network.ClientEntityEffectsStorage;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import org.joml.AxisAngle4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class EffectRenderUtil {

    private static final float ICON_BASE_SIZE = 10.0F;
    private static final float ICON_SPACING = 2.0F;
    private static final float SCALE_FACTOR = 0.0267F;
    private static final float TEXT_SCALE = 0.5F;
    private static final int WARNING_THRESHOLD_SECONDS = 5;
    private static final int THRESHOLD = com.auranite.abloom.handler.ElementDamageHandler.getThreshold();

    public static void renderAllMobEffects(
            Entity entity,
            PoseStack poseStack,
            MultiBufferSource buffers,
            Camera camera,
            EntityRenderer<? super Entity> entityRenderer,
            float partialTicks,
            double x,
            double y,
            double z,
            List<MobEffectInstance> effects,
            boolean isGuiEnvironment) {
        renderAllMobEffects(
                entity,
                poseStack,
                buffers,
                camera,
                entityRenderer,
                partialTicks,
                x,
                y,
                z,
                effects,
                isGuiEnvironment,
                null);
    }

    public static void renderAllMobEffects(
            Entity entity,
            PoseStack poseStack,
            MultiBufferSource buffers,
            Camera camera,
            EntityRenderer<? super Entity> entityRenderer,
            float partialTicks,
            double x,
            double y,
            double z,
            List<MobEffectInstance> effects,
            boolean isGuiEnvironment,
            Map<IElementalType, Integer> resonancePoints) {
        int entityId = entity.getId();
        Vec3 renderOffset = entityRenderer.getRenderOffset(entity, partialTicks);

        poseStack.pushPose();
        poseStack.translate(x + renderOffset.x(), y + renderOffset.y(), z + renderOffset.z());
        poseStack.translate(0.0F, getVerticalOffset(entity, poseStack), 0.0F);
        if (!isGuiEnvironment) {
            poseStack.mulPose(camera.rotation());
        }
        poseStack.translate(AbloomConfig.CLIENT_CONFIG.getHorizontalOffset(), 0.0F, 0.0F);
        poseStack.mulPose(
                new Quaternionf(
                        new AxisAngle4f(180.0F * (float) Math.toRadians(1.0), 0.0F, 1.0F, 0.0F)));
        poseStack.scale(-SCALE_FACTOR, -SCALE_FACTOR, SCALE_FACTOR);

        Minecraft minecraft = Minecraft.getInstance();
        Font font = minecraft.font;
        float scale = (float) AbloomConfig.CLIENT_CONFIG.getRenderScale();
        float iconWidth = ICON_BASE_SIZE * scale;
        float iconHeight = ICON_BASE_SIZE * scale;
        int maxIconsPerRow =
                Math.max(
                        1,
                        (int)
                                Math.floor(
                                        (entity.getBbWidth() / SCALE_FACTOR * 3.0F + ICON_SPACING)
                                                / (iconWidth + ICON_SPACING)));

        // Build map: IElementalType -> icon data (effect or points)
        Map<IElementalType, IconData> iconMap = buildIconMap(effects, resonancePoints);

        List<IElementalType> sortedTypes = new ArrayList<>(iconMap.keySet());
        int totalRows = (int) Math.ceil((double) sortedTypes.size() / maxIconsPerRow);
        for (int row = 0; row < totalRows; ++row) {
            renderRow(
                    sortedTypes,
                    row,
                    maxIconsPerRow,
                    iconWidth,
                    iconHeight,
                    entityId,
                    font,
                    buffers,
                    minecraft,
                    poseStack,
                    iconMap,
                    resonancePoints);
        }

        poseStack.popPose();
    }

    private static Map<IElementalType, IconData> buildIconMap(
            List<MobEffectInstance> effects, Map<IElementalType, Integer> resonancePoints) {
        Map<IElementalType, IconData> map = new HashMap<>();

        Map<ResourceLocation, MobEffectInstance> active = new HashMap<>();
        for (var effect : effects) {
            var holder = effect.getEffect();
            var type = BuiltinResonance.typeFor(holder);
            if (type != null && isDisplayEffect(holder)) map.put(type, new IconData(effect, null));
            holder.unwrapKey().ifPresent(key -> active.put(key.location(), effect));
        }
        if (!active.isEmpty()) {
            for (var name : ElementType.getCustomTypeNames()) {
                ElementType.getCustomTypeByName(name).ifPresent(type ->
                        CustomElementRegistry.getResonanceEffectConfig(type)
                                .map(config -> active.get(config.effect()))
                                .ifPresent(effect -> map.put(type, new IconData(effect, null))));
            }
        }
        if (resonancePoints != null) {
            resonancePoints.forEach((type, points) -> {
                if (points > 0 && (!type.isCustom() || ElementType.hasCustomType(type.name()))) {
                    map.putIfAbsent(type, new IconData(null, points));
                }
            });
        }
        return map;
    }

    private static void renderRow(
            List<IElementalType> types,
            int row,
            int maxIconsPerRow,
            float iconWidth,
            float iconHeight,
            int entityId,
            Font font,
            MultiBufferSource buffers,
            Minecraft minecraft,
            PoseStack basePoseStack,
            Map<IElementalType, IconData> iconMap,
            Map<IElementalType, Integer> resonancePoints) {
        int startIndex = row * maxIconsPerRow;
        int endIndex = Math.min(startIndex + maxIconsPerRow, types.size());

        float rowWidth =
                (endIndex - startIndex) * iconWidth
                        + Math.max(0, (endIndex - startIndex - 1)) * ICON_SPACING;
        float startX = -rowWidth / 2.0F + iconWidth / 2.0F;
        float rowY = -(float) row * (iconHeight + ICON_SPACING);

        for (int i = startIndex; i < endIndex; i++) {
            IElementalType type = types.get(i);
            IconData data = iconMap.get(type);
            float halfSize = iconWidth / 2.0F;
            float iconX = startX + (i - startIndex) * (iconWidth + ICON_SPACING);

            PoseStack iconPose = new PoseStack();
            iconPose.mulPose(basePoseStack.last().pose());
            iconPose.translate(iconX, rowY, 0.0F);

            ResonanceDisplayUtil.drawElementIcon(iconPose, type, halfSize, buffers, minecraft);

            if (data.effect != null) {
                // Active effect: percentage above, duration below
                int points = resonancePoints != null ? resonancePoints.getOrDefault(type, 0) : 0;
                drawResonanceAbove(iconPose, halfSize, points, font, buffers);
                drawDurationBelow(iconPose, halfSize, entityId, data.effect, font, buffers);
            } else {
                // No effect: percentage below
                drawResonanceBelow(iconPose, halfSize, data.points, font, buffers);
            }
        }
    }

    private static void drawResonanceAbove(
            PoseStack poseStack, float halfSize, int points, Font font, MultiBufferSource buffers) {
        if (points <= 0) return;
        int percentage = THRESHOLD > 0 ? (points * 100) / THRESHOLD : 0;
        String text = percentage + "";

        PoseStack textPose = new PoseStack();
        textPose.mulPose(poseStack.last().pose());
        textPose.scale(TEXT_SCALE, TEXT_SCALE, 1.0F);

        float tw = font.width(text) * TEXT_SCALE;
        float th = 9.0F * TEXT_SCALE;
        float offsetY = -(halfSize + th);
        float offsetX = halfSize - tw + 2.0F;
        font.drawInBatch(
                text,
                offsetX,
                offsetY,
                0xFFFFFFFF,
                false,
                textPose.last().pose(),
                buffers,
                DisplayMode.NORMAL,
                0,
                15728880);
    }

    private static void drawDurationBelow(
            PoseStack poseStack,
            float halfSize,
            int entityId,
            MobEffectInstance effectInstance,
            Font font,
            MultiBufferSource buffers) {
        int realDuration =
                ClientEntityEffectsStorage.getRemainingTicks(
                        entityId, effectInstance.getEffect(), effectInstance.getDuration());
        int seconds = realDuration > 0 ? (realDuration + 9) / 20 : 0;
        String text = seconds > 0 ? seconds + "s" : "--";
        int color = seconds > WARNING_THRESHOLD_SECONDS ? -1 : 0xFF0000;

        PoseStack textPose = new PoseStack();
        textPose.mulPose(poseStack.last().pose());
        textPose.scale(TEXT_SCALE, TEXT_SCALE, 1.0F);

        float tw = font.width(text) * TEXT_SCALE;
        float th = 9.0F * TEXT_SCALE;
        font.drawInBatch(
                text,
                halfSize - tw + 2.0F,
                halfSize - th,
                color,
                false,
                textPose.last().pose(),
                buffers,
                DisplayMode.NORMAL,
                0,
                15728880);
    }

    private static void drawResonanceBelow(
            PoseStack poseStack, float halfSize, int points, Font font, MultiBufferSource buffers) {
        if (points <= 0) return;
        int percentage = THRESHOLD > 0 ? (points * 100) / THRESHOLD : 0;
        String text = percentage + "";

        PoseStack textPose = new PoseStack();
        textPose.mulPose(poseStack.last().pose());
        textPose.scale(TEXT_SCALE, TEXT_SCALE, 1.0F);

        float tw = font.width(text) * TEXT_SCALE;
        float th = 9.0F * TEXT_SCALE;
        font.drawInBatch(
                text,
                halfSize - tw + 2.0F,
                halfSize - th,
                0xFFFFFFFF,
                false,
                textPose.last().pose(),
                buffers,
                DisplayMode.NORMAL,
                0,
                15728880);
    }

    public static float getVerticalOffset(Entity entity, PoseStack poseStack) {
        return entity.getBbHeight() + 0.6F + (float) AbloomConfig.CLIENT_CONFIG.getVerticalOffset();
    }

    private static boolean isDisplayEffect(Holder<MobEffect> effectHolder) {
        return effectHolder
                .unwrap()
                .left()
                .map(key -> AbloomConfig.DISPLAY_EFFECTS.contains(key.location().getPath()))
                .orElse(false);
    }

    private static class IconData {
        final MobEffectInstance effect;
        final int points;

        IconData(MobEffectInstance effect, Integer points) {
            this.effect = effect;
            this.points = points != null ? points : 0;
        }
    }
}

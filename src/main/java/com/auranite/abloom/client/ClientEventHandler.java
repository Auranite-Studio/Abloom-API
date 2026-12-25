package com.auranite.abloom.client;

import com.auranite.abloom.config.AbloomConfig;
import com.auranite.abloom.network.ClientEntityEffectsStorage;
import com.auranite.abloom.network.ClientResonanceAccumulationStorage;
import com.auranite.abloom.util.EffectRenderUtil;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;

@OnlyIn(Dist.CLIENT)
public class ClientEventHandler {

    @SubscribeEvent
    public void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != Stage.AFTER_LEVEL) return;

        // The level renderer has already popped the camera transform at AFTER_LEVEL.
        var poseStack = new PoseStack();
        poseStack.mulPose(event.getModelViewMatrix());
        var mc = Minecraft.getInstance();
        var buffers = mc.renderBuffers().bufferSource();
        var camera = event.getCamera();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);

        var level = mc.level;
        if (level == null) return;

        var camPos = camera.getPosition();

        var config = AbloomConfig.CLIENT_CONFIG;
        double max = config.MAX_DISTANCE.get();
        double visible = config.MAX_DISTANCE_WITHOUT_LINE_OF_SIGHT.get();
        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living)) continue;
            int id = living.getId();
            if (!ClientEntityEffectsStorage.hasEntityEffects(id)
                    && !ClientResonanceAccumulationStorage.hasEntityAccumulation(id)) continue;
            if (living instanceof Player && !(living == mc.player
                    ? config.SHOW_SELF_POTION.get() : config.SHOW_OTHER_POTION.get())) continue;

            var position = living.getPosition(partialTick);
            double distance = position.distanceToSqr(camPos);
            if (distance > max * max) continue;
            if (distance > visible * visible && !living.hasLineOfSight(camera.getEntity())) continue;
            EffectRenderUtil.renderAllMobEffects(living, poseStack, buffers, camera,
                    mc.getEntityRenderDispatcher().getRenderer(entity), partialTick,
                    position.x - camPos.x, position.y - camPos.y, position.z - camPos.z,
                    ClientEntityEffectsStorage.getEntityEffects(id), false,
                    ClientResonanceAccumulationStorage.getEntityAccumulation(id));
        }
        buffers.endLastBatch();
        TextParticle.renderVisible(camera, partialTick, event.getModelViewMatrix());
    }

    @SubscribeEvent
    public void onLeave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide() || !(event.getEntity() instanceof LivingEntity living)) return;
        ClientEntityEffectsStorage.removeEntityEffects(living.getId());
        ClientResonanceAccumulationStorage.removeEntityAccumulation(living.getId());
        DamageNumbersImpl.statusTextOffsets.remove(living.getId());
    }

    @SubscribeEvent
    public void onUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) clearDisplay();
    }

    @SubscribeEvent
    public void onDisconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        clearDisplay();
    }

    private static void clearDisplay() {
        ClientEntityEffectsStorage.clearAll();
        ClientResonanceAccumulationStorage.clearAll();
        DamageNumbers.clearParticles();
    }
}

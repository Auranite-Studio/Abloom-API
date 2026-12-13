package com.auranite.abloom.handler;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.component.ElementalWeaponComponent;
import com.auranite.abloom.init.AbloomModAttachments;
import com.auranite.abloom.util.DamageModificationManager;
import com.auranite.abloom.util.ElementResistanceManager;
import com.auranite.abloom.util.ElementType;
import com.auranite.abloom.util.IElementalType;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Map;

/**
 * Public elemental damage API and NeoForge event entry points.
 *
 * <p>Calculation, resonance, accumulation, stage progression and display state are owned by the
 * package-private collaborators in this package. Existing integrations can continue to use this
 * facade, including the binary-compatible {@link ElementType} overloads.
 *
 * <p>Register callbacks through {@link DamageModificationManager}: positive priorities run before
 * elemental processing, and zero/negative priorities run afterwards.
 */
@EventBusSubscriber(modid = AbloomMod.MODID)
public class ElementDamageHandler {
    static final java.util.concurrent.CopyOnWriteArrayList<ElementalCombatListener> LISTENERS =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    /** Register once during mod initialization. Listeners run in registration order. */
    public static void registerCombatListener(ElementalCombatListener listener) {
        LISTENERS.addIfAbsent(java.util.Objects.requireNonNull(listener));
    }

    private static final int CLEANUP_INTERVAL = 20;
    private static MinecraftServer currentServer;
    private static int cleanupTickCounter;

    /** Mutable enchantment overrides shared with the element resolver. */
    public static final Map<ResourceLocation, IElementalType> ENCHANTMENT_ELEMENT_MAP =
            ElementTypeResolver.ENCHANTMENT_ELEMENT_MAP;

    /** Preserves earlier event changes and passes the original base damage to every callback. */
    public static float processDamageWithPriority(
            LivingEntity target, DamageSource source, float baseDamage, float modifiedDamage) {
        if (target == null || source == null) return modifiedDamage;
        float beforeAbloom =
                DamageModificationManager.processHighPriorityDamage(
                        target, source, baseDamage, modifiedDamage);
        float afterAbloom = ElementDamageProcessor.processLivingHurt(target, source, beforeAbloom);
        return DamageModificationManager.processLowPriorityDamage(
                target, source, baseDamage, afterAbloom);
    }

    public static boolean isProcessingDamage() {
        return ElementDamageProcessor.isProcessingDamage();
    }

    /** @deprecated Use {@link #initEnchantmentElementMapping()}. Colors need no initialization. */
    @Deprecated
    public static void initDamageColors() {
        initEnchantmentElementMapping();
    }

    public static void initEnchantmentElementMapping() {
        ElementTypeResolver.initEnchantmentElementMapping();
    }

    /** Includes enchantment overrides and is safe on both the client and server. */
    public static IElementalType getEffectiveElementType(ItemStack stack) {
        return ElementTypeResolver.getEffectiveElementType(stack);
    }

    public static IElementalType getOverrideElementTypeFromEnchantments(LivingEntity attacker) {
        return ElementTypeResolver.getOverrideFromEnchantments(attacker);
    }

    public static IElementalType getOverrideFromStack(ItemStack stack) {
        return ElementTypeResolver.getOverrideFromStack(stack);
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        clearTransientState();
        currentServer = event.getServer();
        cleanupTickCounter = 0;
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        currentServer = null;
        cleanupTickCounter = 0;
        clearTransientState();
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (currentServer == null) return;
        if (++cleanupTickCounter >= CLEANUP_INTERVAL) {
            cleanupTickCounter = 0;
            long currentTime = currentServer.overworld().getGameTime();
            ResonanceAccumulator.resetInactivePoints(currentTime);
            WeaponStageTracker.cleanupStale(currentTime);
        }
    }

    /** NeoForge priority and the numeric callback priorities are separate ordering systems. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onLivingHurt(LivingDamageEvent.Pre event) {
        if (isProcessingDamage()) return;
        event.setNewDamage(
                processDamageWithPriority(
                        event.getEntity(),
                        event.getSource(),
                        event.getOriginalDamage(),
                        event.getNewDamage()));
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!event.getEntity().level().isClientSide) removeEntityState(event.getEntity());
    }

    @SubscribeEvent
    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof LivingEntity entity) {
            removeEntityState(entity);
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) removeEntityState(player);
    }

    private static void removeEntityState(LivingEntity entity) {
        ResonanceHandler.removeEntity(entity);
        ResonanceAccumulator.removeEntity(entity);
        WeaponStageTracker.removeEntity(entity);
    }

    private static void clearTransientState() {
        ResonanceHandler.clear();
        ResonanceAccumulator.clear();
        WeaponStageTracker.clear();
    }

    public static IElementalType getElementTypeFromItem(ItemStack stack) {
        return ElementTypeResolver.getElementTypeFromItem(stack);
    }

    public static ItemStack createElementalItem(Item item, IElementalType type, int count) {
        return ElementalWeaponComponent.withElement(new ItemStack(item, count), type);
    }

    public static ItemStack createElementalItemWithAccum(
            Item item, IElementalType type, int count, float accumPoints) {
        return ElementalWeaponComponent.withElementAndAccum(
                new ItemStack(item, count), type, accumPoints);
    }

    public static void spawnStatusText(LivingEntity entity, Component textComponent, int color) {
        ElementDamageDisplay.spawnStatusText(entity, textComponent, color);
    }

    public static void spawnStatusText(LivingEntity entity, String text, int color) {
        spawnStatusText(entity, Component.literal(text), color);
    }

    public static int getDamageColor(IElementalType type) {
        return ElementDamageDisplay.getDamageColor(type);
    }

    public static int getThreshold() {
        return ResonanceAccumulator.THRESHOLD;
    }

    /** @deprecated The threshold is fixed. Use {@link #getThreshold()} to read it. */
    @Deprecated
    public static void setThreshold(int threshold) {
        throw new UnsupportedOperationException(
                "THRESHOLD is a compile-time constant. Change the THRESHOLD field in"
                        + " ResonanceAccumulator and rebuild.");
    }

    public static void setBaseAccumulation(float value) {
        ResonanceAccumulator.setBaseAccumulation(value);
    }

    public static float getBaseAccumulation() {
        return ResonanceAccumulator.getBaseAccumulation();
    }

    public static void dealElementDamage(Entity target, IElementalType type, float amount) {
        dealElementDamage(target, type, amount, 1.0f, null);
    }

    public static void dealElementDamage(
            Entity target, IElementalType type, float amount, int accumulationPoints) {
        dealElementDamage(
                target,
                type,
                amount,
                accumulationPoints >= 0 ? accumulationPoints : -accumulationPoints,
                null);
    }

    public static void dealElementDamage(
            Entity target,
            IElementalType type,
            float amount,
            float accumMultiplier,
            Entity attacker) {
        dealElementDamage(target, type, amount, accumMultiplier, attacker, false);
    }

    /**
     * Direct API path used by DoT; the resulting hurt call is protected from repeated elemental
     * processing.
     */
    public static void dealElementDamage(
            Entity target,
            IElementalType type,
            float amount,
            float accumMultiplier,
            Entity attacker,
            boolean bypassKnockback) {
        ElementDamageProcessor.dealElementDamage(
                target, type, amount, accumMultiplier, attacker, bypassKnockback);
    }

    // Keep these descriptors for mods compiled against the original ElementType API.
    public static void dealElementDamage(Entity target, ElementType type, float amount) {
        dealElementDamage(target, (IElementalType) type, amount);
    }

    public static void dealElementDamage(
            Entity target, ElementType type, float amount, int accumulationPoints) {
        dealElementDamage(target, (IElementalType) type, amount, accumulationPoints);
    }

    public static void dealElementDamage(
            Entity target, ElementType type, float amount, float accumMultiplier) {
        dealElementDamage(target, (IElementalType) type, amount, accumMultiplier, null);
    }

    public static void dealElementDamage(
            Entity target, ElementType type, float amount, float accumMultiplier, Entity attacker) {
        dealElementDamage(target, (IElementalType) type, amount, accumMultiplier, attacker);
    }

    public static void dealElementDamage(
            Entity target,
            ElementType type,
            float amount,
            float accumMultiplier,
            Entity attacker,
            boolean bypassKnockback) {
        dealElementDamage(
                target, (IElementalType) type, amount, accumMultiplier, attacker, bypassKnockback);
    }

    public static void addElementPoints(LivingEntity entity, IElementalType type, int points) {
        ResonanceAccumulator.addElementPoints(entity, type, points);
    }

    public static int getElementPoints(LivingEntity entity, IElementalType type) {
        return ResonanceAccumulator.getPoints(entity, type);
    }

    public static void resetElementPoints(LivingEntity entity, IElementalType type) {
        ResonanceAccumulator.resetElementPoints(entity, type);
    }

    public static void resetAllElementPoints(LivingEntity entity) {
        ResonanceAccumulator.resetAllElementPoints(entity);
    }

    /**
     * Sends positive point counts to tracking players and the entity itself, including an empty
     * reset.
     */
    public static void syncAccumulationToClients(LivingEntity entity) {
        ResonanceAccumulator.sync(entity);
    }

    public static int getAccumulationProgress(LivingEntity entity, IElementalType type) {
        return (ResonanceAccumulator.getPoints(entity, type) * 100)
                / ResonanceAccumulator.THRESHOLD;
    }

    public static ElementResistanceManager.Resistance getEntityResistance(
            Entity entity, IElementalType type) {
        return ElementResistanceManager.getResistance(entity, type);
    }

    public static void markProjectileAsElemental(Entity projectile, IElementalType type) {
        if (projectile != null && !projectile.level().isClientSide) {
            AbloomModAttachments.setProjectileElement(projectile, type);
        }
    }

    public static void applyElementalDamageInstant(
            Entity target,
            Entity source,
            IElementalType elementalType,
            float baseDamage,
            float accumPoints) {
        ElementDamageProcessor.dealElementDamage(
                target, elementalType, baseDamage, accumPoints, source, false);
    }

    public static boolean isCritical(CritResult critResult) {
        return critResult != null && critResult.isCrit();
    }

    public static boolean isDoubleCritical(CritResult critResult) {
        return critResult != null && critResult.isMultiCrit();
    }

    public static float triggerShatteredResonanceExplosion(
            LivingEntity target, IElementalType type, float baseDamage) {
        return triggerShatteredResonanceExplosion(target, type, baseDamage, 0.0f, null);
    }

    public static float triggerShatteredResonanceExplosion(
            LivingEntity target, IElementalType type, float baseDamage, float resonanceFrequency) {
        return triggerShatteredResonanceExplosion(
                target, type, baseDamage, resonanceFrequency, null);
    }

    /**
     * Applies a half-duration resonance and its crit without consuming the target's accumulated
     * points.
     */
    public static float triggerShatteredResonanceExplosion(
            LivingEntity target,
            IElementalType type,
            float baseDamage,
            float resonanceFrequency,
            LivingEntity attacker) {
        return ResonanceHandler.triggerShattered(
                target, type, baseDamage, resonanceFrequency, attacker);
    }
}

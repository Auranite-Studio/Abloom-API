package com.auranite.abloom.registries;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.handler.ElementDamageHandler;
import com.auranite.abloom.init.AbloomModAttachments;
import com.auranite.abloom.util.ElementType;
import com.auranite.abloom.util.IElementalType;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registry for elemental projectile types and their accumulation multipliers. Allows registration
 * of projectile types, class-based projectile detection, and inherited elemental properties from
 * shooters.
 */
public class ElementalProjectileRegistry {

    private record Registration(IElementalType element, float accumulation, boolean allowOverride) {}

    private static final Map<EntityType<?>, Registration> TYPES = new ConcurrentHashMap<>();
    private static final Map<Class<? extends Entity>, Registration> CLASSES = new ConcurrentHashMap<>();

    private static boolean inheritElementFromShooter = true;

    /**
     * Initializes the projectile registry.
     *
     * @param modEventBus the mod event bus
     */
    public static void register(IEventBus modEventBus) {
        AbloomMod.LOGGER.info("ElementalProjectileRegistry initialized");
    }

    /**
     * Registers a projectile type with its elemental type and accumulation multiplier. By default,
     * attachment data does NOT override registered type.
     *
     * @param entityType the projectile entity type
     * @param element the elemental type
     * @param accumulationMultiplier the accumulation multiplier
     */
    public static void registerProjectile(
            EntityType<?> entityType, IElementalType element, float accumulationMultiplier) {
        registerProjectile(entityType, element, accumulationMultiplier, false);
    }

    /**
     * Registers a projectile type with its built-in element type and accumulation multiplier.
     *
     * <p>Convenience overload for backward compatibility with mods compiled against older API
     * versions that used {@code ElementType} directly instead of {@code IElementalType}.
     *
     * @param entityType the projectile entity type
     * @param element the built-in element type (e.g. {@code ElementType.FIRE})
     * @param accumulationMultiplier the accumulation multiplier
     */
    public static void registerProjectile(
            EntityType<?> entityType, ElementType element, float accumulationMultiplier) {
        registerProjectile(entityType, (IElementalType) element, accumulationMultiplier, false);
    }

    /**
     * Registers a projectile type with its elemental type and accumulation multiplier.
     *
     * @param entityType the projectile entity type
     * @param element the elemental type
     * @param accumulationMultiplier the accumulation multiplier
     * @param allowOverride if true, projectile can override its element via {@link
     *     AbloomModAttachments#setProjectileElement} (e.g. from shooter's weapon)
     */
    public static void registerProjectile(
            EntityType<?> entityType,
            IElementalType element,
            float accumulationMultiplier,
            boolean allowOverride) {
        if (entityType == null || element == null) {
            AbloomMod.LOGGER.warn("Cannot register null projectile type or element");
            return;
        }
        TYPES.put(entityType, new Registration(element, accumulationMultiplier, allowOverride));
    }

    /**
     * Registers a projectile class with its elemental type and accumulation multiplier. Useful for
     * custom projectile classes that extend base classes.
     *
     * @param entityClass the projectile class
     * @param element the elemental type
     * @param accumulationMultiplier the accumulation multiplier
     */
    public static void registerProjectileByClass(
            Class<? extends Entity> entityClass,
            IElementalType element,
            float accumulationMultiplier) {
        if (entityClass == null || element == null) {
            AbloomMod.LOGGER.warn("Cannot register null projectile class or element");
            return;
        }
        CLASSES.put(entityClass, new Registration(element, accumulationMultiplier, false));
    }

    public static Optional<IElementalType> getElementForType(EntityType<?> entityType) {
        return entityType == null ? Optional.empty() : Optional.ofNullable(TYPES.get(entityType))
                .map(Registration::element);
    }

    private static Registration registration(Entity entity) {
        var exact = TYPES.get(entity.getType());
        if (exact != null || CLASSES.isEmpty()) return exact;
        // Prefer the most specific registered superclass, independent of map iteration order.
        for (Class<?> type = entity.getClass(); type != null; type = type.getSuperclass()) {
            var match = CLASSES.get(type);
            if (match != null) return match;
        }
        return null;
    }

    /** A fixed registration wins. Unregistered projectiles retain their launch-time element. */
    public static Optional<IElementalType> getElementForEntity(Entity entity) {
        if (entity == null) return Optional.empty();
        var registered = registration(entity);
        if (registered == null || registered.allowOverride()) {
            var attached = AbloomModAttachments.getProjectileElement(entity);
            if (attached != null) return Optional.of(attached);
        }
        return Optional.ofNullable(registered).map(Registration::element);
    }

    public static Optional<Float> getAccumulationMultiplierForEntity(Entity entity) {
        return entity == null ? Optional.empty() : Optional.ofNullable(registration(entity))
                .map(Registration::accumulation);
    }

    /**
     * Checks if a projectile is elemental.
     *
     * @param entity the projectile entity
     * @return true if the projectile has an elemental type
     */
    public static boolean isElementalProjectile(Entity entity) {
        return getElementForEntity(entity).isPresent();
    }

    /**
     * Gets the count of registered projectile types.
     *
     * @return number of registered projectile types
     */
    public static int getRegisteredCount() {
        return TYPES.size();
    }

    /**
     * Applies elemental property to a projectile. First checks registered element, then falls back
     * to shooter's weapon element.
     *
     * @param projectile the projectile entity
     * @param shooter the shooter entity
     * @return true if element was applied, false otherwise
     */
    public static boolean applyElementToProjectile(Entity projectile, LivingEntity shooter) {
        if (projectile == null || projectile.level().isClientSide) return false;

        var data = registration(projectile);
        IElementalType type = getElementForEntity(projectile).orElse(null);
        if (inheritElementFromShooter && shooter != null && (data == null || data.allowOverride())
                && !AbloomModAttachments.hasProjectileElement(projectile)) {
            var inherited = ElementDamageHandler.getElementTypeFromItem(shooter.getMainHandItem());
            if (inherited != null) type = inherited;
        }
        if (type == null) return false;
        AbloomModAttachments.setProjectileElement(projectile, type);
        return true;
    }

    /**
     * Sets whether projectiles should inherit element from shooter's weapon.
     *
     * @param value true to enable inheritance, false to disable
     */
    public static void setInheritElementFromShooter(boolean value) {
        inheritElementFromShooter = value;
    }

    /**
     * Checks if projectiles inherit element from shooter.
     *
     * @return true if inheritance is enabled
     */
    public static boolean getInheritElementFromShooter() {
        return inheritElementFromShooter;
    }

    /**
     * Creates and launches a elemental projectile with element from registry or shooter.
     *
     * @param level the server level
     * @param shooter the shooter
     * @param projectileType the projectile entity type
     * @param velocity the launch velocity
     * @param inaccuracy the launch inaccuracy
     * @return the created projectile, or null if creation failed
     */
    public static <T extends Entity> T createAndLaunchElementalProjectile(
            net.minecraft.server.level.ServerLevel level,
            LivingEntity shooter,
            EntityType<T> projectileType,
            float velocity,
            float inaccuracy) {
        return launch(level, shooter, projectileType, velocity, inaccuracy,
                projectile -> applyElementToProjectile(projectile, shooter));
    }

    /**
     * Creates a elemental projectile with a forced elemental type override.
     *
     * @param level the server level
     * @param shooter the shooter
     * @param projectileType the projectile entity type
     * @param forcedElement the forced elemental type
     * @param velocity the launch velocity
     * @param inaccuracy the launch inaccuracy
     * @return the created projectile, or null if creation failed
     */
    public static <T extends Entity> T createElementalProjectileWithOverride(
            net.minecraft.server.level.ServerLevel level,
            LivingEntity shooter,
            EntityType<T> projectileType,
            IElementalType forcedElement,
            float velocity,
            float inaccuracy) {
        return launch(level, shooter, projectileType, velocity, inaccuracy,
                projectile -> AbloomModAttachments.setProjectileElement(projectile, forcedElement));
    }

    private static <T extends Entity> T launch(net.minecraft.server.level.ServerLevel level,
            LivingEntity shooter, EntityType<T> projectileType, float velocity, float inaccuracy,
            java.util.function.Consumer<T> configure) {
        T projectile = projectileType.create(level);
        if (projectile == null) return null;

        projectile.moveTo(
                shooter.getX(),
                shooter.getEyeY() - 0.1,
                shooter.getZ(),
                shooter.getYHeadRot(),
                shooter.getXRot());

        configure.accept(projectile);

        if (projectile instanceof net.minecraft.world.entity.projectile.Projectile proj) {
            proj.shootFromRotation(
                    shooter, shooter.getXRot(), shooter.getYHeadRot(), 0.0F, velocity, inaccuracy);
            proj.setOwner(shooter);
        }

        level.addFreshEntity(projectile);
        return projectile;
    }
}

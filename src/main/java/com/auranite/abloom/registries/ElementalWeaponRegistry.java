package com.auranite.abloom.registries;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.handler.WeaponStageTracker;
import com.auranite.abloom.datapack.ElementalWeaponData;
import com.auranite.abloom.util.IElementalType;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class ElementalWeaponRegistry {

    private static final ItemDefinitions<Definition> WEAPONS = new ItemDefinitions<>();
    private static final Set<ResourceLocation> BUILTIN_REGISTRATIONS = ConcurrentHashMap.newKeySet();

    /** Stats describe the first attack. The tooltip base may differ from any attack stage. */
    private record Definition(WeaponData stats, IElementalType base, List<StageData> stages) {
        static Definition simple(IElementalType type, float points, float chance, float bonus, float frequency) {
            return new Definition(new WeaponData(type, Math.max(0, points), chance, bonus, frequency),
                    type, List.of());
        }

        static Definition staged(IElementalType base, List<StageData> stages,
                float chance, float bonus, float frequency) {
            StageData first = stages.getFirst();
            WeaponData stats = new WeaponData(first.element(), Math.max(0, first.accumulation()),
                    chance, bonus, frequency);
            return new Definition(stats, base != null ? base : first.element(), List.copyOf(stages));
        }
    }

    private static final float DEFAULT_ATTACK_SPEED = 1.6f;

    private ElementalWeaponRegistry() {}

    public static void registerWeapon(
            Item item, IElementalType type, float accumulationMultiplier) {
        registerWeapon(item, type, accumulationMultiplier, 0.0f, 0.0f, 0.0f);
    }

    public static void registerWeapon(
            Item item,
            IElementalType type,
            float accumulationMultiplier,
            float critChance,
            float critDamage) {
        registerWeapon(item, type, accumulationMultiplier, critChance, critDamage, 0.0f);
    }

    public static void registerWeapon(
            Item item,
            IElementalType type,
            float accumulationMultiplier,
            float critChance,
            float critDamage,
            float resonanceFrequency) {
        if (item == null || type == null) return;

        // Check for duplicates
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        var definition = Definition.simple(type, accumulationMultiplier, critChance, critDamage, resonanceFrequency);
        if (WEAPONS.registered.putIfAbsent(id, definition) != null) {
            AbloomMod.LOGGER.warn("Weapon {} already registered, skipping duplicate registration", id);
        }
    }

    public static void registerWeapon(Item item, IElementalType type) {
        registerWeapon(item, type, 1.0f);
    }

    /** Register weapon from datapack (builtin) */
    public static void registerBuiltinWeapon(
            ResourceLocation itemLocation, IElementalType type, float accumulationMultiplier) {
        registerBuiltinWeapon(itemLocation, type, accumulationMultiplier, 0.0f, 0.0f, 0.0f);
    }

    public static void registerBuiltinWeapon(
            ResourceLocation itemLocation,
            IElementalType type,
            float accumulationMultiplier,
            float critChance,
            float critDamage) {
        registerBuiltinWeapon(
                itemLocation, type, accumulationMultiplier, critChance, critDamage, 0.0f);
    }

    public static void registerBuiltinWeapon(
            ResourceLocation itemLocation,
            IElementalType type,
            float accumulationMultiplier,
            float critChance,
            float critDamage,
            float resonanceFrequency) {
        if (itemLocation == null || type == null) return;
        if (!BuiltInRegistries.ITEM.containsKey(itemLocation)) {
            AbloomMod.LOGGER.warn("Unknown builtin weapon {}", itemLocation);
            return;
        }
        if (BUILTIN_REGISTRATIONS.add(itemLocation)) {
            WEAPONS.registered.putIfAbsent(itemLocation, Definition.simple(type, accumulationMultiplier,
                    critChance, critDamage, resonanceFrequency));
        }
    }

    /** Resolve the entire reload before publishing it, including shared stats and sorted stages. */
    public static void replaceDatapackWeapons(Map<ResourceLocation, ElementalWeaponData> weapons) {
        Map<ResourceLocation, Definition> resolved = new HashMap<>();
        weapons.forEach((id, data) -> {
            var base = data.getBaseElementType().orElseThrow();
            if (!data.hasStages()) {
                resolved.put(id, Definition.simple(base, data.getAccumulationMultiplier(),
                        data.getCritChance(), data.getCritDamage(), data.getResonanceFrequency()));
                return;
            }
            List<StageData> stages = data.getStages().stream()
                    .map(stage -> new StageData(stage.getStageNumber(),
                            stage.getStageElementType().orElse(com.auranite.abloom.util.ElementType.PHYSICAL),
                            stage.getAccumulationMultiplier(), stage.getDamageMultiplier()))
                    .sorted(Comparator.comparingInt(StageData::stageNumber)).toList();
            resolved.put(id, Definition.staged(base, stages, data.getCritChance(),
                    data.getCritDamage(), data.getResonanceFrequency()));
        });
        WEAPONS.replace(resolved);
    }

    public static void registerDatapackWeapon(
            ResourceLocation itemLocation,
            IElementalType type,
            float accumulationMultiplier,
            float critChance,
            float critDamage,
            float resonanceFrequency) {
        if (itemLocation == null || type == null) return;
        WEAPONS.datapack().put(itemLocation, Definition.simple(type, accumulationMultiplier,
                critChance, critDamage, resonanceFrequency));
    }

    public static void removeDatapackWeapon(ResourceLocation itemLocation) {
        if (itemLocation != null) WEAPONS.datapack().remove(itemLocation);
    }

    public static void registerDatapackWeaponWithStage(
            ResourceLocation itemLocation,
            int stageNumber,
            IElementalType stageElement,
            float stageAccumulation,
            float stageDamageMultiplier,
            float critChance,
            float critDamage,
            float resonanceFrequency) {
        addStage(WEAPONS.datapack(), itemLocation,
                new StageData(stageNumber, stageElement, stageAccumulation, stageDamageMultiplier),
                critChance, critDamage, resonanceFrequency);
    }

    private static void addStage(Map<ResourceLocation, Definition> layer, ResourceLocation id,
            StageData stage, float chance, float bonus, float frequency) {
        if (id == null || stage.element() == null || stage.stageNumber() < 0
                || stage.stageNumber() >= ElementalWeaponData.MAX_STAGES) return;
        layer.compute(id, (key, previous) -> {
            List<StageData> stages = new ArrayList<>();
            if (previous != null) stages.addAll(previous.stages());
            stages.removeIf(old -> old.stageNumber() == stage.stageNumber());
            stages.add(stage);
            stages.sort(Comparator.comparingInt(StageData::stageNumber));
            // Code registrations historically take shared stats from the first registration.
            if (layer == WEAPONS.registered && previous != null && previous.stats() != null) {
                var stats = previous.stats();
                return Definition.staged(previous.base(), stages, stats.critChance(),
                        stats.critDamage(), stats.resonanceFrequency());
            }
            return Definition.staged(previous == null ? null : previous.base(), stages, chance, bonus, frequency);
        });
    }

    public static void clearDatapackRegistrations() {
        WEAPONS.replace(Map.of());
    }

    public static void registerBuiltinWeaponWithStage(
            ResourceLocation itemLocation,
            int stageNumber,
            IElementalType stageElement,
            float stageAccumulation,
            float stageDamageMultiplier,
            float critChance,
            float critDamage) {
        registerBuiltinWeaponWithStage(
                itemLocation,
                stageNumber,
                stageElement,
                stageAccumulation,
                stageDamageMultiplier,
                critChance,
                critDamage,
                0.0f);
    }

    /**
     * Register a multi-stage elemental weapon with resonance frequency.
     *
     * @param itemLocation The item resource location
     * @param stageNumber The stage number (0-based, max 6, i.e. 0-5)
     * @param stageElement The element type for this stage
     * @param stageAccumulation The accumulation multiplier for this stage
     * @param stageDamageMultiplier The damage multiplier for this stage (e.g., 0.2f = 20%, 1.0f =
     *     100%)
     * @param critChance Critical hit chance (shared across all stages)
     * @param critDamage Critical hit damage multiplier (shared across all stages)
     * @param resonanceFrequency Resonance frequency that adds to threshold damage multiplier
     */
    public static void registerBuiltinWeaponWithStage(
            ResourceLocation itemLocation,
            int stageNumber,
            IElementalType stageElement,
            float stageAccumulation,
            float stageDamageMultiplier,
            float critChance,
            float critDamage,
            float resonanceFrequency) {
        if (itemLocation == null || stageElement == null || stageNumber < 0
                || stageNumber >= ElementalWeaponData.MAX_STAGES) return;
        addStage(WEAPONS.registered, itemLocation,
                new StageData(stageNumber, stageElement, stageAccumulation, stageDamageMultiplier),
                critChance, critDamage, resonanceFrequency);
        BUILTIN_REGISTRATIONS.add(itemLocation);
    }

    public static boolean hasStages(ResourceLocation itemLocation) {
        return !getStages(itemLocation).isEmpty();
    }

    private static void setBase(Map<ResourceLocation, Definition> layer,
            ResourceLocation id, IElementalType base) {
        if (id == null || base == null) return;
        layer.compute(id, (key, old) -> old == null ? new Definition(null, base, List.of())
                : new Definition(old.stats(), base, old.stages()));
    }

    public static void setBaseElement(ResourceLocation itemLocation, IElementalType baseElement) {
        setBase(WEAPONS.registered, itemLocation, baseElement);
    }

    public static void setDatapackBaseElement(ResourceLocation itemLocation, IElementalType baseElement) {
        setBase(WEAPONS.datapack(), itemLocation, baseElement);
    }

    public static IElementalType getBaseElement(ResourceLocation itemLocation) {
        Definition value = WEAPONS.get(itemLocation);
        return value == null ? null : value.base();
    }

    private static Definition definition(ResourceLocation id) {
        Definition value = WEAPONS.get(id);
        return value != null && value.stats() == null ? WEAPONS.registered.get(id) : value;
    }

    public static List<StageData> getStages(ResourceLocation itemLocation) {
        Definition value = definition(itemLocation);
        return value != null ? value.stages() : List.of();
    }

    /** @deprecated A definition has no combat progress. Use {@link #getFirstStage(ResourceLocation)}. */
    @Deprecated
    public static StageData getCurrentStage(ResourceLocation itemLocation) {
        return getFirstStage(itemLocation);
    }

    public static StageData getFirstStage(ResourceLocation itemLocation) {
        List<StageData> stages = getStages(itemLocation);
        return stages.isEmpty() ? null : stages.get(0); // Return first stage by default
    }

    /** Get stage data by stage number. */
    public static StageData getStageByNumber(ResourceLocation itemLocation, int stageNumber) {
        List<StageData> stages = getStages(itemLocation);
        return stages.stream().filter(s -> s.stageNumber() == stageNumber).findFirst().orElse(null);
    }

    /** Get total accumulation multiplier for all stages (for tooltip display). */
    public static float getTotalAccumulationMultiplier(ResourceLocation itemLocation) {
        List<StageData> stages = getStages(itemLocation);
        float total = 0f;
        for (StageData stage : stages) {
            total += stage.accumulation();
        }
        return total > 0 ? total : 1f;
    }

    public static WeaponData getWeaponData(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return getWeaponDataById(itemId);
    }

    public static boolean hasWeaponData(ItemStack stack) {
        return getWeaponData(stack) != null;
    }

    public static IElementalType getRegisteredElementType(ItemStack stack) {
        WeaponData data = getWeaponData(stack);
        return data != null ? data.type() : null;
    }

    public static WeaponData getWeaponDataById(ResourceLocation itemLocation) {
        if (itemLocation == null) return null;
        Definition value = definition(itemLocation);
        return value == null ? null : value.stats();
    }

    public static IElementalType getElementType(ItemStack stack) {
        if (stack != null && !stack.isEmpty()) {
            var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            var type = hasStages(id) ? getBaseElement(id) : getRegisteredElementType(stack);
            if (type != null) return type;
        }
        return com.auranite.abloom.util.ElementType.PHYSICAL;
    }

    public static float getCritChance(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0.0f;
        WeaponData data = getWeaponData(stack);
        return data != null ? data.critChance() : 0.0f;
    }

    public static float getCritDamage(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0.0f;
        WeaponData data = getWeaponData(stack);
        return data != null ? data.critDamage() : 0.0f;
    }

    public static float getResonanceFrequency(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0.0f;
        WeaponData data = getWeaponData(stack);
        return data != null ? data.resonanceFrequency() : 0.0f;
    }

    public static boolean isBuiltinRegistered(ResourceLocation itemLocation) {
        return BUILTIN_REGISTRATIONS.contains(itemLocation)
                || WEAPONS.datapack().containsKey(itemLocation);
    }

    public static float getAccumulationMultiplier(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 1.0f;

        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());

        // If weapon has stages, return total accumulation
        if (hasStages(itemId)) {
            return getTotalAccumulationMultiplier(itemId);
        }

        WeaponData data = getWeaponData(stack);
        return data != null ? data.accumulationMultiplier() : 1.0f;
    }

    public static boolean canDealDamage(ItemStack stack) {
        return true;
    }

    @Deprecated
    public static boolean isElementalWeapon(ItemStack stack) {
        return getElementType(stack) != null;
    }

    public static void clear() {
        WEAPONS.registered.clear();
        BUILTIN_REGISTRATIONS.clear();
        clearDatapackRegistrations();
    }

    public static int getRegisteredCount() {
        return (int) WEAPONS.snapshot().keySet().stream().filter(id -> getWeaponDataById(id) != null).count();
    }

    public record WeaponData(
            IElementalType type,
            float accumulationMultiplier,
            float critChance,
            float critDamage,
            float resonanceFrequency) {
        @Override
        public String toString() {
            return String.format(
                    "WeaponData{type=%s, accum=x%.2f, crit=%.0f%%/%.0f%%, rf=%s}",
                    type.getDisplayName(),
                    accumulationMultiplier,
                    critChance * 100,
                    critDamage * 100,
                    resonanceFrequency);
        }
    }

    /** Represents a single stage of a multi-stage elemental weapon. */
    public record StageData(
            int stageNumber, IElementalType element, float accumulation, float damageMultiplier) {
        @Override
        public String toString() {
            return String.format(
                    "Stage%d{%s, accum=x%.2f, dmg=%.0f%%}",
                    stageNumber, element.getDisplayName(), accumulation, damageMultiplier * 100f);
        }
    }

    /**
     * Get the attack cooldown based on entity's attack speed plus 1.5 seconds.
     *
     * @param attacker the attacking entity
     * @return cooldown in ticks
     */
    public static int getAttackCooldownTicks(LivingEntity attacker) {
        if (attacker == null || !attacker.getAttributes().hasAttribute(Attributes.ATTACK_SPEED)) {
            return (int) ((1.0f / DEFAULT_ATTACK_SPEED + 1.5f) * 20);
        }

        float attackSpeed = (float) attacker.getAttributeValue(Attributes.ATTACK_SPEED);
        if (attackSpeed <= 0) attackSpeed = DEFAULT_ATTACK_SPEED;

        // Cooldown = (1 / attackSpeed) + 1.5 seconds, converted to ticks (20 ticks/second)
        return (int) ((1.0f / attackSpeed + 1.5f) * 20);
    }

    /** Generate a unique key for cooldown tracking. */
    public static String getCooldownKey(LivingEntity attacker, LivingEntity target) {
        return attacker.getId() + "_" + target.getId();
    }

    /**
     * Check if cooldown has expired for a (attacker, target) pair.
     *
     * @param attacker the attacking entity
     * @param target the target entity
     * @param currentGameTime current game time in ticks
     * @return true if enough time has passed to reset stages
     */
    public static boolean isCooldownExpired(
            LivingEntity attacker, LivingEntity target, long currentGameTime) {
        return WeaponStageTracker.expired(attacker, target, currentGameTime);
    }

    /** @deprecated Only refreshes the timestamp. Use {@link WeaponStageTracker#markAttack}. */
    @Deprecated
    public static void resetStagesAndCooldown(
            LivingEntity attacker, LivingEntity target, long currentGameTime) {
        WeaponStageTracker.markAttack(attacker, target, currentGameTime);
    }

    public static void clearCooldownTracking() {
        WeaponStageTracker.clear();
    }

    public static void cleanupEntityCooldowns(LivingEntity entity) {
        WeaponStageTracker.removeEntity(entity);
    }
}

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
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class ElementalWeaponRegistry {

    private static final Map<Item, WeaponData> WEAPON_DATA = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, WeaponData> WEAPON_DATA_BY_ID = new ConcurrentHashMap<>();
    private static final Set<ResourceLocation> BUILTIN_REGISTRATIONS = ConcurrentHashMap.newKeySet();

    // Stage tracking: maps weapon item location to list of stage data
    private static final Map<ResourceLocation, List<StageData>> WEAPON_STAGES = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, WeaponData> DATAPACK_WEAPON_DATA =
            new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, List<StageData>> DATAPACK_WEAPON_STAGES =
            new ConcurrentHashMap<>();

    // Base element tracking for multi-stage weapons (used for tooltip display)
    private static final Map<ResourceLocation, IElementalType> WEAPON_BASE_ELEMENTS =
            new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, IElementalType> DATAPACK_WEAPON_BASE_ELEMENTS =
            new ConcurrentHashMap<>();

    // Default attack speed if entity doesn't have the attribute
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
        if (WEAPON_DATA.containsKey(item)) {
            AbloomMod.LOGGER.warn(
                    "Weapon {} already registered, skipping duplicate registration",
                    item.getDescriptionId());
            return;
        }

        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
        if (WEAPON_DATA_BY_ID.containsKey(itemId)) {
            AbloomMod.LOGGER.warn(
                    "Weapon {} already registered by ID, skipping duplicate registration", itemId);
            return;
        }

        WEAPON_DATA.put(
                item,
                new WeaponData(
                        type,
                        Math.max(0f, accumulationMultiplier),
                        critChance,
                        critDamage,
                        resonanceFrequency));
        WEAPON_DATA_BY_ID.put(
                itemId,
                new WeaponData(
                        type,
                        Math.max(0f, accumulationMultiplier),
                        critChance,
                        critDamage,
                        resonanceFrequency));
        AbloomMod.LOGGER.debug(
                "Registered elemental weapon: {} -> {} (accum: x{}, crit: {:.0f}%/{:.0f}%, rf: {})",
                item.getDescriptionId(),
                type.getDisplayName(),
                accumulationMultiplier,
                critChance * 100,
                critDamage * 100,
                resonanceFrequency);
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
        if (DATAPACK_WEAPON_DATA.containsKey(itemLocation)) return;

        // Check for conflicts
        if (BUILTIN_REGISTRATIONS.contains(itemLocation)) {
            AbloomMod.LOGGER.warn("Duplicate builtin registration for {}: skipping", itemLocation);
            return;
        }

        // Try to get the item from registry
        var optionalItem = BuiltInRegistries.ITEM.getOptional(itemLocation);
        if (optionalItem.isPresent()) {
            Item item = optionalItem.get();
            registerWeapon(
                    item, type, accumulationMultiplier, critChance, critDamage, resonanceFrequency);
            BUILTIN_REGISTRATIONS.add(itemLocation);
            WEAPON_DATA_BY_ID.put(
                    itemLocation,
                    new WeaponData(
                            type,
                            Math.max(0f, accumulationMultiplier),
                            critChance,
                            critDamage,
                            resonanceFrequency));
            AbloomMod.LOGGER.info(
                    "Registered builtin elemental weapon: {} -> {} (accum: x{}, crit:"
                            + " {:.0f}%/{:.0f}%, rf: {})",
                    itemLocation,
                    type.getDisplayName(),
                    accumulationMultiplier,
                    critChance * 100,
                    critDamage * 100,
                    resonanceFrequency);
        } else {
            AbloomMod.LOGGER.warn("Item not found for builtin registration: {}", itemLocation);
        }
    }

    /** Replaces a single-element weapon definition contributed by the active datapack set. */
    public static void registerDatapackWeapon(
            ResourceLocation itemLocation,
            IElementalType type,
            float accumulationMultiplier,
            float critChance,
            float critDamage,
            float resonanceFrequency) {
        if (itemLocation == null || type == null) return;
        DATAPACK_WEAPON_STAGES.remove(itemLocation);
        DATAPACK_WEAPON_DATA.put(
                itemLocation,
                new WeaponData(
                        type,
                        Math.max(0f, accumulationMultiplier),
                        critChance,
                        critDamage,
                        resonanceFrequency));
        DATAPACK_WEAPON_BASE_ELEMENTS.put(itemLocation, type);
    }

    /** Removes all data for one item before applying a higher-priority datapack override. */
    public static void removeDatapackWeapon(ResourceLocation itemLocation) {
        if (itemLocation == null) return;
        DATAPACK_WEAPON_DATA.remove(itemLocation);
        DATAPACK_WEAPON_STAGES.remove(itemLocation);
        DATAPACK_WEAPON_BASE_ELEMENTS.remove(itemLocation);
    }

    /** Registers one stage of a datapack-defined weapon. */
    public static void registerDatapackWeaponWithStage(
            ResourceLocation itemLocation,
            int stageNumber,
            IElementalType stageElement,
            float stageAccumulation,
            float stageDamageMultiplier,
            float critChance,
            float critDamage,
            float resonanceFrequency) {
        if (itemLocation == null
                || stageElement == null
                || stageNumber < 0
                || stageNumber >= ElementalWeaponData.MAX_STAGES) return;

        List<StageData> stages =
                DATAPACK_WEAPON_STAGES.computeIfAbsent(
                        itemLocation, key -> new java.util.concurrent.CopyOnWriteArrayList<>());
        synchronized (stages) {
            stages.removeIf(stage -> stage.stageNumber() == stageNumber);
            stages.add(
                    new StageData(
                            stageNumber, stageElement, stageAccumulation, stageDamageMultiplier));
            stages.sort((left, right) -> Integer.compare(left.stageNumber(), right.stageNumber()));
            StageData first = stages.get(0);
            DATAPACK_WEAPON_DATA.put(
                    itemLocation,
                    new WeaponData(
                            first.element(),
                            Math.max(0f, first.accumulation()),
                            critChance,
                            critDamage,
                            resonanceFrequency));
            DATAPACK_WEAPON_BASE_ELEMENTS.putIfAbsent(itemLocation, first.element());
        }
    }

    /**
     * Removes definitions from the previous datapack reload without touching Java registrations.
     */
    public static void clearDatapackRegistrations() {
        DATAPACK_WEAPON_DATA.clear();
        DATAPACK_WEAPON_STAGES.clear();
        DATAPACK_WEAPON_BASE_ELEMENTS.clear();
    }

    /**
     * Register a multi-stage elemental weapon. Each stage has its own element type, accumulation
     * multiplier, and damage percentage.
     *
     * @param itemLocation The item resource location
     * @param stageNumber The stage number (0-based, max 6, i.e. 0-5)
     * @param stageElement The element type for this stage
     * @param stageAccumulation The accumulation multiplier for this stage
     * @param stageDamageMultiplier The damage multiplier for this stage (e.g., 0.2f = 20%, 1.0f =
     *     100%)
     * @param critChance Critical hit chance (shared across all stages)
     * @param critDamage Critical hit damage multiplier (shared across all stages)
     */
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
        if (itemLocation == null || stageElement == null) return;
        if (DATAPACK_WEAPON_DATA.containsKey(itemLocation)) return;
        if (stageNumber < 0 || stageNumber >= ElementalWeaponData.MAX_STAGES) {
            AbloomMod.LOGGER.warn(
                    "Invalid stage number {} for weapon {}, must be 0-{}",
                    stageNumber,
                    itemLocation,
                    ElementalWeaponData.MAX_STAGES - 1);
            return;
        }

        // Skip duplicate check - stages can be registered multiple times
        // We only want to add to BUILTIN_REGISTRATIONS once after all stages are registered

        StageData stageData =
                new StageData(stageNumber, stageElement, stageAccumulation, stageDamageMultiplier);

        // Get or create stages list
        List<StageData> stages =
                WEAPON_STAGES.computeIfAbsent(itemLocation, k -> new ArrayList<>());

        // Check if this stage already exists
        boolean stageFound = false;
        for (int i = 0; i < stages.size(); i++) {
            if (stages.get(i).stageNumber() == stageNumber) {
                stages.set(i, stageData);
                stageFound = true;
                break;
            }
        }
        if (!stageFound) {
            stages.add(stageData);
        }

        // Sort stages by number
        stages.sort((a, b) -> Integer.compare(a.stageNumber(), b.stageNumber()));

        // Clamp to max stages
        while (stages.size() > ElementalWeaponData.MAX_STAGES) {
            stages.remove(stages.size() - 1);
        }

        // Mark as builtin registered and register weapon with first stage only once
        if (!BUILTIN_REGISTRATIONS.contains(itemLocation)) {
            BUILTIN_REGISTRATIONS.add(itemLocation);

            var optionalItem = BuiltInRegistries.ITEM.getOptional(itemLocation);
            if (optionalItem.isPresent()) {
                Item item = optionalItem.get();
                // For multi-stage weapons, register with first stage as fallback
                StageData firstStage = stages.get(0);
                registerWeapon(
                        item,
                        firstStage.element(),
                        firstStage.accumulation(),
                        critChance,
                        critDamage,
                        resonanceFrequency);
                WEAPON_DATA_BY_ID.put(
                        itemLocation,
                        new WeaponData(
                                firstStage.element(),
                                Math.max(0f, firstStage.accumulation()),
                                critChance,
                                critDamage,
                                resonanceFrequency));
                AbloomMod.LOGGER.info(
                        "Registered multi-stage weapon: {} with {} stages (0-{}), rf={}",
                        itemLocation,
                        stages.size(),
                        stages.size() - 1,
                        resonanceFrequency);
            }
        }

        // Set base element from first stage as fallback (only if not already set by provider)
        if (!stages.isEmpty() && !WEAPON_BASE_ELEMENTS.containsKey(itemLocation)) {
            StageData firstStage = stages.get(0);
            setBaseElement(itemLocation, firstStage.element());
        }
    }

    /** Check if a weapon has stage-based attacks. */
    public static boolean hasStages(ResourceLocation itemLocation) {
        if (DATAPACK_WEAPON_DATA.containsKey(itemLocation)) {
            List<StageData> datapackStages = DATAPACK_WEAPON_STAGES.get(itemLocation);
            return datapackStages != null && !datapackStages.isEmpty();
        }
        List<StageData> datapackStages = DATAPACK_WEAPON_STAGES.get(itemLocation);
        if (datapackStages != null) return !datapackStages.isEmpty();
        return WEAPON_STAGES.containsKey(itemLocation)
                && !WEAPON_STAGES.get(itemLocation).isEmpty();
    }

    /** Set the base element for a multi-stage weapon. */
    public static void setBaseElement(ResourceLocation itemLocation, IElementalType baseElement) {
        if (itemLocation != null && baseElement != null) {
            WEAPON_BASE_ELEMENTS.put(itemLocation, baseElement);
        }
    }

    /** Sets the tooltip/base element for a datapack-defined weapon. */
    public static void setDatapackBaseElement(
            ResourceLocation itemLocation, IElementalType baseElement) {
        if (itemLocation != null && baseElement != null)
            DATAPACK_WEAPON_BASE_ELEMENTS.put(itemLocation, baseElement);
    }

    /** Get the base element for a multi-stage weapon. */
    public static IElementalType getBaseElement(ResourceLocation itemLocation) {
        IElementalType datapackResult = DATAPACK_WEAPON_BASE_ELEMENTS.get(itemLocation);
        if (datapackResult != null) return datapackResult;
        IElementalType result = WEAPON_BASE_ELEMENTS.get(itemLocation);
        if (result != null) {
            return result;
        }
        // Fallback to first stage's element if base_element not set
        if (hasStages(itemLocation)) {
            List<StageData> stages = getStages(itemLocation);
            if (!stages.isEmpty()) {
                return stages.get(0).element();
            }
        }
        return null;
    }

    /** Get the list of stages for a weapon. */
    public static List<StageData> getStages(ResourceLocation itemLocation) {
        if (DATAPACK_WEAPON_DATA.containsKey(itemLocation)) {
            List<StageData> datapackStages = DATAPACK_WEAPON_STAGES.get(itemLocation);
            return datapackStages != null ? List.copyOf(datapackStages) : Collections.emptyList();
        }
        List<StageData> datapackStages = DATAPACK_WEAPON_STAGES.get(itemLocation);
        if (datapackStages != null) return List.copyOf(datapackStages);
        List<StageData> stages = WEAPON_STAGES.get(itemLocation);
        return stages != null ? List.copyOf(stages) : Collections.emptyList();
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
        WeaponData datapackData = DATAPACK_WEAPON_DATA.get(itemId);
        return datapackData != null ? datapackData : WEAPON_DATA.get(stack.getItem());
    }

    /** True only when an actual datapack or API registration exists for this item. */
    public static boolean hasWeaponData(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return DATAPACK_WEAPON_DATA.containsKey(itemId)
                || WEAPON_DATA.containsKey(stack.getItem())
                || hasStages(itemId);
    }

    /**
     * Returns a type only for a registered weapon; unlike getElementType, does not default to
     * PHYSICAL.
     */
    public static IElementalType getRegisteredElementType(ItemStack stack) {
        WeaponData data = getWeaponData(stack);
        return data != null ? data.type() : null;
    }

    public static WeaponData getWeaponDataById(ResourceLocation itemLocation) {
        if (itemLocation == null) return null;
        WeaponData datapackData = DATAPACK_WEAPON_DATA.get(itemLocation);
        return datapackData != null ? datapackData : WEAPON_DATA_BY_ID.get(itemLocation);
    }

    public static IElementalType getElementType(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return com.auranite.abloom.util.ElementType.PHYSICAL;
        }

        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());

        // If weapon has stages, return base element if set, otherwise first stage element
        if (hasStages(itemId)) {
            IElementalType baseElement = getBaseElement(itemId);
            if (baseElement != null) {
                return baseElement;
            }
            // Fallback to first stage's element
            List<StageData> stages = getStages(itemId);
            if (!stages.isEmpty()) {
                return stages.get(0).element();
            }
            return com.auranite.abloom.util.ElementType.PHYSICAL;
        }

        WeaponData data = getWeaponData(stack);
        return data != null ? data.type() : com.auranite.abloom.util.ElementType.PHYSICAL;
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
                || DATAPACK_WEAPON_DATA.containsKey(itemLocation);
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
        WEAPON_DATA.clear();
        WEAPON_DATA_BY_ID.clear();
        BUILTIN_REGISTRATIONS.clear();
        WEAPON_STAGES.clear();
        WEAPON_BASE_ELEMENTS.clear();
        clearDatapackRegistrations();
    }

    public static int getRegisteredCount() {
        Set<ResourceLocation> itemIds = new HashSet<>(WEAPON_DATA_BY_ID.keySet());
        itemIds.addAll(DATAPACK_WEAPON_DATA.keySet());
        return itemIds.size();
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

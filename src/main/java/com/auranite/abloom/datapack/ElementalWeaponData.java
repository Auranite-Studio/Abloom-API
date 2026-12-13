package com.auranite.abloom.datapack;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.util.IElementalType;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Data class representing elemental weapon configuration from datapack JSON. Supports both legacy
 * single-element format and new multi-stage attack format.
 *
 * <p><b>Element resolution rules:</b>
 *
 * <ul>
 *   <li><b>base_element</b>: primary element for tooltip display and general use (applies to all
 *       weapons)
 *   <li><b>stages[].element</b>: element used for damage calculation for each specific stage
 * </ul>
 */
public class ElementalWeaponData {

    /** Maximum number of attack stages (0-based: 0-5, displayed as 1-6) */
    public static final int MAX_STAGES = 6;

    private final String item;
    private final String baseElement; // primary element for tooltip display and general use
    private final float accumulationMultiplier; // total accumulation for tooltip display
    private final float critChance;
    private final float critDamage;
    private final float
            resonanceFrequency; // resonance frequency that adds to threshold damage multiplier

    private final List<WeaponStage> stages;

    /**
     * Represents a single attack stage with its element, accumulation multiplier, and damage
     * percentage. Stage numbers are 0-based (0-5). Displayed as 1-6 to users.
     */
    public static class WeaponStage {
        private final int stageNumber; // 0-based (0-5)
        private final String stageElement; // element for damage calculation of this stage
        private final float accumulationMultiplier;
        private final float
                damageMultiplier; // percentage of base weapon damage (e.g., 0.2f = 20%, 1.0f =

        // 100%)

        public WeaponStage(int stageNumber, String stageElement, float accumulationMultiplier) {
            this(stageNumber, stageElement, accumulationMultiplier, 1.0f);
        }

        public WeaponStage(
                int stageNumber,
                String stageElement,
                float accumulationMultiplier,
                float damageMultiplier) {
            this.stageNumber = stageNumber;
            this.stageElement = stageElement;
            this.accumulationMultiplier = accumulationMultiplier;
            this.damageMultiplier = damageMultiplier;
        }

        public int getStageNumber() {
            return stageNumber;
        }

        /** Stage number displayed to user (1-based) */
        public int getDisplayStageNumber() {
            return stageNumber + 1;
        }

        public String getStageElementString() {
            return stageElement;
        }

        @SuppressWarnings("unchecked")
        public Optional<IElementalType> getStageElementType() {
            return (Optional<IElementalType>)
                    (Optional<? extends IElementalType>) IElementalType.byName(stageElement);
        }

        public float getAccumulationMultiplier() {
            return accumulationMultiplier;
        }

        /**
         * Gets the damage multiplier for this stage. Represents the percentage of base weapon
         * damage dealt at this stage.
         *
         * @return damage multiplier (e.g., 0.2f = 20%, 1.0f = 100%)
         */
        public float getDamageMultiplier() {
            return damageMultiplier;
        }
    }

    public ElementalWeaponData(
            String item,
            String baseElement,
            float accumulationMultiplier,
            float critChance,
            float critDamage) {
        this(item, baseElement, accumulationMultiplier, critChance, critDamage, 0.0f);
    }

    public ElementalWeaponData(
            String item,
            String baseElement,
            float accumulationMultiplier,
            float critChance,
            float critDamage,
            float resonanceFrequency) {
        this(
                item,
                baseElement,
                accumulationMultiplier,
                critChance,
                critDamage,
                resonanceFrequency,
                Collections.emptyList());
    }

    public ElementalWeaponData(
            String item,
            String baseElement,
            float accumulationMultiplier,
            float critChance,
            float critDamage,
            List<WeaponStage> stages) {
        this(item, baseElement, accumulationMultiplier, critChance, critDamage, 0.0f, stages);
    }

    public ElementalWeaponData(
            String item,
            String baseElement,
            float accumulationMultiplier,
            float critChance,
            float critDamage,
            float resonanceFrequency,
            List<WeaponStage> stages) {
        this.item = item;
        this.baseElement = baseElement;
        this.accumulationMultiplier = accumulationMultiplier;
        this.critChance = critChance;
        this.critDamage = critDamage;
        this.resonanceFrequency = resonanceFrequency;
        this.stages = stages;
    }

    public String getItem() {
        return item;
    }

    public String getBaseElement() {
        return baseElement;
    }

    @SuppressWarnings("unchecked")
    public Optional<IElementalType> getBaseElementType() {
        if (baseElement == null || baseElement.isEmpty()) {
            return Optional.empty();
        }
        return (Optional<IElementalType>)
                (Optional<? extends IElementalType>)
                        IElementalType.byName(baseElement.toUpperCase());
    }

    public float getAccumulationMultiplier() {
        return accumulationMultiplier;
    }

    public float getCritChance() {
        return critChance;
    }

    public float getCritDamage() {
        return critDamage;
    }

    public float getResonanceFrequency() {
        return resonanceFrequency;
    }

    public Optional<ResourceLocation> getItemResourceLocation() {
        try {
            return Optional.of(ResourceLocation.parse(item));
        } catch (Exception e) {
            AbloomMod.LOGGER.warn("Invalid item registry name: {}", item, e);
            return Optional.empty();
        }
    }

    /**
     * Gets the base element type for this weapon. Used for tooltip display and general element
     * determination.
     */
    public Optional<IElementalType> getElementType() {
        return getBaseElementType();
    }

    public boolean hasStages() {
        return !stages.isEmpty();
    }

    public List<WeaponStage> getStages() {
        return Collections.unmodifiableList(stages);
    }

    public WeaponStage getCurrentStage() {
        if (!hasStages()) return null;
        return stages.get(0); // First stage (index 0)
    }

    public WeaponStage getStageByNumber(int stageNumber) {
        return stages.stream()
                .filter(s -> s.getStageNumber() == stageNumber)
                .findFirst()
                .orElse(null);
    }

    /**
     * Parse ElementalWeaponData from JSON object. Supports both legacy format (base_element) and
     * multi-stage format (stages array or object).
     *
     * <p>Element resolution:
     *
     * <ul>
     *   <li><b>base_element</b>: primary element for tooltip display (required)
     *   <li><b>stages[].element</b>: element used per-stage for damage calculation
     * </ul>
     */
    public static ElementalWeaponData fromJson(JsonObject json) {
        String item = GsonHelper.getAsString(json, "item");

        // base_element can be on top level OR inside stages object
        String baseElement = null;
        if (json.has("base_element")) {
            baseElement = GsonHelper.getAsString(json, "base_element", null);
        } else if (json.has("stages") && json.get("stages").isJsonObject()) {
            JsonObject stagesObj = json.getAsJsonObject("stages");
            if (stagesObj.has("base_element")) {
                baseElement = GsonHelper.getAsString(stagesObj, "base_element", null);
            }
        }
        if (baseElement == null || baseElement.isEmpty()) {
            baseElement = "PHYSICAL";
        }

        // Read crit_chance and crit_damage - can be on top level OR inside stages object
        float critChance = GsonHelper.getAsFloat(json, "crit_chance", 0.0f);
        float critDamage = GsonHelper.getAsFloat(json, "crit_damage", 0.0f);
        if (critChance == 0.0f
                && critDamage == 0.0f
                && json.has("stages")
                && json.get("stages").isJsonObject()) {
            JsonObject stagesObj = json.getAsJsonObject("stages");
            if (stagesObj.has("crit_chance"))
                critChance = GsonHelper.getAsFloat(stagesObj, "crit_chance", 0.0f);
            if (stagesObj.has("crit_damage"))
                critDamage = GsonHelper.getAsFloat(stagesObj, "crit_damage", 0.0f);
        }

        // Create stages list
        List<WeaponStage> stages = Collections.emptyList();
        if (json.has("stages")) {
            JsonElement stagesElem = json.get("stages");
            if (stagesElem.isJsonArray()) {
                // Array format: [ {...}, {...}, ... ]
                stages = parseStagesArray(stagesElem.getAsJsonArray());
            } else if (stagesElem.isJsonObject()) {
                // Object format: { "1": {...}, "2": {...}, ... }
                stages = parseStagesObject(stagesElem.getAsJsonObject());
            }
        }

        return new ElementalWeaponData(
                item,
                baseElement,
                GsonHelper.getAsFloat(json, "accumulation_multiplier", 1.0f),
                critChance,
                critDamage,
                GsonHelper.getAsFloat(json, "resonance_frequency", 0.0f),
                stages);
    }

    /** Calculate total accumulation across all stages. */
    private static float getTotalAccumulation(List<WeaponStage> stages) {
        float total = 0f;
        for (WeaponStage stage : stages) {
            total += stage.getAccumulationMultiplier();
        }
        return total > 0 ? total : 1.0f;
    }

    private static List<WeaponStage> parseStagesArray(JsonArray stagesArray) {
        List<WeaponStage> stageList = new ArrayList<>();
        for (int i = 0; i < stagesArray.size() && i < MAX_STAGES; i++) {
            JsonObject stageData = stagesArray.get(i).getAsJsonObject();
            String stageElement = GsonHelper.getAsString(stageData, "element", "PHYSICAL");
            float accumMultiplier =
                    GsonHelper.getAsFloat(stageData, "accumulation_multiplier", 1.0f);
            float damageMultiplier = GsonHelper.getAsFloat(stageData, "damage_multiplier", 1.0f);
            // 0-based stage number
            stageList.add(new WeaponStage(i, stageElement, accumMultiplier, damageMultiplier));
        }
        return stageList;
    }

    private static List<WeaponStage> parseStagesObject(JsonObject stagesObj) {
        List<WeaponStage> stageList = new ArrayList<>();

        for (String stageKey : stagesObj.keySet()) {
            try {
                // Key is 1-based (1-6), convert to 0-based (0-5)
                int stageKeyNumber = Integer.parseInt(stageKey);
                if (stageKeyNumber < 1 || stageKeyNumber > MAX_STAGES) {
                    AbloomMod.LOGGER.warn(
                            "Invalid stage number {} for weapon, must be 1-{}, skipping",
                            stageKeyNumber,
                            MAX_STAGES);
                    continue;
                }

                JsonObject stageData = stagesObj.getAsJsonObject(stageKey);
                String stageElement = GsonHelper.getAsString(stageData, "element", "PHYSICAL");
                float accumMultiplier =
                        GsonHelper.getAsFloat(stageData, "accumulation_multiplier", 1.0f);
                float damageMultiplier =
                        GsonHelper.getAsFloat(stageData, "damage_multiplier", 1.0f);

                if (IElementalType.byName(stageElement).isEmpty()) {
                    AbloomMod.LOGGER.warn(
                            "Unknown element type '{}' for stage {} of weapon, defaulting to"
                                    + " PHYSICAL",
                            stageElement,
                            stageKeyNumber);
                }

                // Store as 0-based
                stageList.add(
                        new WeaponStage(
                                stageKeyNumber - 1,
                                stageElement,
                                accumMultiplier,
                                damageMultiplier));
            } catch (NumberFormatException e) {
                // These weapon-level fields are supported inside the legacy stages object
                // format as well; they are metadata, not malformed attack stages.
                if (!stageKey.equals("base_element")
                        && !stageKey.equals("crit_chance")
                        && !stageKey.equals("crit_damage")
                        && !stageKey.equals("resonance_frequency")) {
                    AbloomMod.LOGGER.warn(
                            "Invalid stage key '{}' in stages object, skipping", stageKey);
                }
            }
        }

        // Sort stages by number
        stageList.sort((a, b) -> Integer.compare(a.getStageNumber(), b.getStageNumber()));
        if (stageList.size() > MAX_STAGES) {
            AbloomMod.LOGGER.warn(
                    "Weapon has more than {} stages, truncating to {}", MAX_STAGES, MAX_STAGES);
            stageList = stageList.subList(0, MAX_STAGES);
        }

        // Validate sequential stages (1, 2, 3... without gaps)
        if (!stageList.isEmpty()) {
            int expectedNumber = 0;
            List<WeaponStage> validStages = new ArrayList<>();
            boolean hasGaps = false;

            for (WeaponStage stage : stageList) {
                if (stage.getStageNumber() == expectedNumber) {
                    validStages.add(stage);
                    expectedNumber++;
                } else {
                    hasGaps = true;
                    AbloomMod.LOGGER.warn(
                            "Missing stage {} for weapon (expected after stage {}), "
                                    + "gaps in stage sequence may cause unexpected behavior",
                            expectedNumber,
                            stage.getStageNumber() - 1);
                }
            }

            if (hasGaps) {
                AbloomMod.LOGGER.info(
                        "Weapon has non-sequential stages, keeping {} of {} defined stages",
                        validStages.size(),
                        stageList.size());
                return validStages;
            }
        }

        return stageList;
    }
}

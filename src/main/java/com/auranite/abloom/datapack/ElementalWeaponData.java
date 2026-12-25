package com.auranite.abloom.datapack;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.util.IElementalType;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;

import java.util.ArrayList;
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

        public Optional<IElementalType> getStageElementType() {
            return IElementalType.byName(stageElement).map(type -> type);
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
                List.of());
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
        this.stages = List.copyOf(stages);
    }

    public String getItem() {
        return item;
    }

    public String getBaseElement() {
        return baseElement;
    }

    public Optional<IElementalType> getBaseElementType() {
        if (baseElement == null || baseElement.isEmpty()) return Optional.empty();
        return IElementalType.byName(baseElement.toUpperCase(java.util.Locale.ROOT)).map(type -> type);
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
        return stages;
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

        JsonElement stages = json.get("stages");
        JsonObject legacy = stages != null && stages.isJsonObject() ? stages.getAsJsonObject() : new JsonObject();
        String base = GsonHelper.getAsString(json.has("base_element") ? json : legacy, "base_element", "PHYSICAL");
        float chance = GsonHelper.getAsFloat(json, "crit_chance", 0f);
        float bonus = GsonHelper.getAsFloat(json, "crit_damage", 0f);
        if (chance == 0 && bonus == 0) {
            chance = GsonHelper.getAsFloat(legacy, "crit_chance", 0f);
            bonus = GsonHelper.getAsFloat(legacy, "crit_damage", 0f);
        }
        return new ElementalWeaponData(item, base.isEmpty() ? "PHYSICAL" : base,
                GsonHelper.getAsFloat(json, "accumulation_multiplier", 1f), chance, bonus,
                GsonHelper.getAsFloat(json, "resonance_frequency", 0f), parseStages(stages));
    }

    /** Both JSON forms share one decoder. Object keys are one-based and stop at the first gap. */
    private static List<WeaponStage> parseStages(JsonElement value) {
        if (value == null || !value.isJsonArray() && !value.isJsonObject()) return List.of();
        List<WeaponStage> result = new ArrayList<>();
        for (int i = 0; i < MAX_STAGES; i++) {
            JsonElement entry;
            if (value.isJsonArray()) {
                if (i >= value.getAsJsonArray().size()) break;
                entry = value.getAsJsonArray().get(i);
            } else {
                entry = value.getAsJsonObject().get(Integer.toString(i + 1));
                if (entry == null) break;
            }
            JsonObject stage = entry.getAsJsonObject();
            String element = GsonHelper.getAsString(stage, "element", "PHYSICAL");
            if (IElementalType.byName(element).isEmpty()) {
                AbloomMod.LOGGER.warn("Unknown element {} in stage {}, using PHYSICAL", element, i + 1);
            }
            result.add(new WeaponStage(i, element,
                    GsonHelper.getAsFloat(stage, "accumulation_multiplier", 1f),
                    GsonHelper.getAsFloat(stage, "damage_multiplier", 1f)));
        }
        return result;
    }
}

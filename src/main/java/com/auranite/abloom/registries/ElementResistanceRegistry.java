package com.auranite.abloom.registries;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.util.ElementResistanceManager;
import com.auranite.abloom.util.IElementalType;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.neoforged.fml.ModList;

import java.util.HashMap;
import java.util.Map;

public class ElementResistanceRegistry {

    private ElementResistanceRegistry() {}

    public static TagKey<EntityType<?>> createEntityTag(String element, String modifier) {
        return TagKey.create(
                Registries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(
                        AbloomMod.MODID,
                        "element_resistance/" + element.toLowerCase() + "/" + modifier));
    }

    public static void init(net.minecraft.core.HolderLookup.Provider lookupProvider) {
        AbloomMod.LOGGER.info("Initializing Element Resistance Registry (Tag-based)...");

        ElementResistanceManager.clearTagResistances();

        try {
            // Initialize built-in element types from all mods
            for (com.auranite.abloom.util.ElementType elementType :
                    com.auranite.abloom.util.ElementType.values()) {
                String tagName = elementType.name().toLowerCase();

                // Load from abloom mod (default)
                ElementResistanceManager.loadFromTag(
                        elementType,
                        createEntityTag(tagName, "resistance"),
                        ElementResistanceManager.Resistance.HALF_RESIST,
                        lookupProvider);

                ElementResistanceManager.loadFromTag(
                        elementType,
                        createEntityTag(tagName, "weakness"),
                        ElementResistanceManager.Resistance.WEAKNESS,
                        lookupProvider);

                // Load from all other mods
                loadTagsFromAllMods(elementType, tagName, lookupProvider);
            }

            // Initialize custom element types from datapacks
            for (String customName : com.auranite.abloom.util.ElementType.getCustomTypeNames()) {
                com.auranite.abloom.util.ElementType.CustomElementType customType =
                        com.auranite.abloom.util.ElementType.getCustomTypeByName(customName)
                                .orElse(null);

                if (customType != null) {
                    String tagName =
                            CustomElementRegistry.getData(customType)
                                    .map(data -> data.elementId().getPath())
                                    .orElse(customType.name().toLowerCase(java.util.Locale.ROOT));

                    try {
                        ElementResistanceManager.loadFromTag(
                                customType,
                                createEntityTag(tagName, "resistance"),
                                ElementResistanceManager.Resistance.HALF_RESIST,
                                lookupProvider);

                        ElementResistanceManager.loadFromTag(
                                customType,
                                createEntityTag(tagName, "weakness"),
                                ElementResistanceManager.Resistance.WEAKNESS,
                                lookupProvider);

                        AbloomMod.LOGGER.debug(
                                "Loaded resistance tags for custom element: {}", customName);
                    } catch (Exception e) {
                        AbloomMod.LOGGER.warn(
                                "Failed to load resistance tags for custom element '{}': {}",
                                customName,
                                e.getMessage());
                    }
                }
            }

            AbloomMod.LOGGER.info(
                    "Element Resistance Registry initialized! Total: {} entities",
                    ElementResistanceManager.getRegisteredEntityCount());

        } catch (Exception e) {
            AbloomMod.LOGGER.error("Failed to initialize Element Resistance Registry!", e);
        }
    }

    /**
     * Loads resistance/weakness tags from all mods for a given element type. Scans for tags in
     * format {modid}:element_resistance/{element}/{resistance|weakness}
     */
    private static void loadTagsFromAllMods(
            com.auranite.abloom.util.ElementType elementType,
            String tagName,
            net.minecraft.core.HolderLookup.Provider lookupProvider) {
        var modList = ModList.get();
        for (var modInfo : modList.getMods()) {
            String modId = modInfo.getModId();
            if (modId.equals(AbloomMod.MODID)) {
                continue; // Already loaded above
            }

            try {
                TagKey<EntityType<?>> resistTag =
                        TagKey.create(
                                Registries.ENTITY_TYPE,
                                ResourceLocation.fromNamespaceAndPath(
                                        modId, "element_resistance/" + tagName + "/resistance"));

                ElementResistanceManager.loadFromTag(
                        elementType,
                        resistTag,
                        ElementResistanceManager.Resistance.HALF_RESIST,
                        lookupProvider);

                TagKey<EntityType<?>> weaknessTag =
                        TagKey.create(
                                Registries.ENTITY_TYPE,
                                ResourceLocation.fromNamespaceAndPath(
                                        modId, "element_resistance/" + tagName + "/weakness"));

                ElementResistanceManager.loadFromTag(
                        elementType,
                        weaknessTag,
                        ElementResistanceManager.Resistance.WEAKNESS,
                        lookupProvider);
            } catch (Exception e) {
                // Tag doesn't exist for this mod, skip silently
                AbloomMod.LOGGER.debug(
                        "No resistance tags found for '{}' in mod '{}': {}",
                        tagName,
                        modId,
                        e.getMessage());
            }
        }
    }

    private static ElementResistanceManager.Resistance toResistance(float value) {
        if (value >= 1.0f) return ElementResistanceManager.Resistance.IMMUNE;
        if (value >= 0.5f) return ElementResistanceManager.Resistance.HALF_RESIST;
        if (value <= -0.5f) return ElementResistanceManager.Resistance.WEAKNESS;
        return ElementResistanceManager.Resistance.ZERO;
    }

    @SafeVarargs
    public static void registerUniform(
            IElementalType elementType, float resistance, EntityType<?>... entityTypes) {
        if (elementType == null || entityTypes == null) return;

        for (EntityType<?> type : entityTypes) {
            if (type == null) continue;
            ElementResistanceManager.registerResistance(
                    type, Map.of(elementType, toResistance(resistance)));
        }
    }

    public static void registerSingle(
            EntityType<?> entityType, IElementalType elementType, float resistance) {
        if (entityType == null || elementType == null) return;
        ElementResistanceManager.registerResistance(
                entityType, Map.of(elementType, toResistance(resistance)));
    }

    public static void registerSingleUniform(
            EntityType<?> entityType, IElementalType elementType, float resistance) {
        registerSingle(entityType, elementType, resistance);
    }

    public static void registerMultiple(
            EntityType<?> entityType,
            Map<IElementalType, ElementResistanceManager.Resistance> resistanceMap) {
        if (entityType == null || resistanceMap == null || resistanceMap.isEmpty()) return;
        ElementResistanceManager.registerResistance(entityType, new HashMap<>(resistanceMap));
    }

    public static boolean hasResistances(EntityType<?> entityType) {
        return ElementResistanceManager.hasResistanceFor(entityType);
    }

    public static boolean hasResistances(Entity entity) {
        if (entity == null) return false;
        return ElementResistanceManager.hasResistanceFor(entity.getType());
    }

    public static boolean hasResistance(EntityType<?> entityType, IElementalType elementType) {
        return ElementResistanceManager.hasResistanceFor(entityType, elementType);
    }

    public static ElementResistanceManager.Resistance getResistance(
            EntityType<?> entityType, IElementalType elementType) {
        return ElementResistanceManager.getResistance(entityType, elementType);
    }

    public static void clearAll() {
        ElementResistanceManager.clearAllResistances();
    }

    public static void debugPrint() {
        ElementResistanceManager.debugPrintRegistry();
    }

    public static final class Tags {
        private Tags() {}

        public static final TagKey<EntityType<?>> FIRE_RESISTANCE =
                createEntityTag("fire", "resistance");
        public static final TagKey<EntityType<?>> FIRE_WEAKNESS =
                createEntityTag("fire", "weakness");

        public static final TagKey<EntityType<?>> WATER_RESISTANCE =
                createEntityTag("water", "resistance");
        public static final TagKey<EntityType<?>> WATER_WEAKNESS =
                createEntityTag("water", "weakness");

        public static final TagKey<EntityType<?>> EARTH_RESISTANCE =
                createEntityTag("earth", "resistance");
        public static final TagKey<EntityType<?>> EARTH_WEAKNESS =
                createEntityTag("earth", "weakness");

        public static final TagKey<EntityType<?>> WIND_RESISTANCE =
                createEntityTag("wind", "resistance");
        public static final TagKey<EntityType<?>> WIND_WEAKNESS =
                createEntityTag("wind", "weakness");

        public static final TagKey<EntityType<?>> ICE_RESISTANCE =
                createEntityTag("ice", "resistance");
        public static final TagKey<EntityType<?>> ICE_WEAKNESS = createEntityTag("ice", "weakness");

        public static final TagKey<EntityType<?>> ELECTRIC_RESISTANCE =
                createEntityTag("electric", "resistance");
        public static final TagKey<EntityType<?>> ELECTRIC_WEAKNESS =
                createEntityTag("electric", "weakness");

        public static final TagKey<EntityType<?>> PHYSICAL_RESISTANCE =
                createEntityTag("physical", "resistance");
        public static final TagKey<EntityType<?>> PHYSICAL_WEAKNESS =
                createEntityTag("physical", "weakness");

        public static final TagKey<EntityType<?>> SOURCE_RESISTANCE =
                createEntityTag("energy", "resistance");
        public static final TagKey<EntityType<?>> SOURCE_WEAKNESS =
                createEntityTag("energy", "weakness");

        public static final TagKey<EntityType<?>> NATURAL_RESISTANCE =
                createEntityTag("natural", "resistance");
        public static final TagKey<EntityType<?>> NATURAL_WEAKNESS =
                createEntityTag("natural", "weakness");

        public static final TagKey<EntityType<?>> QUANTUM_RESISTANCE =
                createEntityTag("quantum", "resistance");
        public static final TagKey<EntityType<?>> QUANTUM_WEAKNESS =
                createEntityTag("quantum", "weakness");

        public static final TagKey<EntityType<?>> ETHER_RESISTANCE =
                createEntityTag("ether", "resistance");
        public static final TagKey<EntityType<?>> ETHER_WEAKNESS =
                createEntityTag("ether", "weakness");

        public static final TagKey<EntityType<?>> LIGHT_RESISTANCE =
                createEntityTag("light", "resistance");
        public static final TagKey<EntityType<?>> LIGHT_WEAKNESS =
                createEntityTag("light", "weakness");

        public static final TagKey<EntityType<?>> SHADOW_RESISTANCE =
                createEntityTag("shadow", "resistance");
        public static final TagKey<EntityType<?>> SHADOW_WEAKNESS =
                createEntityTag("shadow", "weakness");

        public static final TagKey<EntityType<?>> PRISMATIC_RESISTANCE =
                createEntityTag(
                        "prismatic", "resistance"); // Don't use prismatic resistance and weakness
        public static final TagKey<EntityType<?>> PRISMATIC_WEAKNESS =
                createEntityTag("prismatic", "weakness");
    }
}

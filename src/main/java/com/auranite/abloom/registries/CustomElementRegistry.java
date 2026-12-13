package com.auranite.abloom.registries;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.datapack.CustomElementData;
import com.auranite.abloom.datapack.CustomElementProvider;
import com.auranite.abloom.util.ElementType;
import com.auranite.abloom.util.IElementalType;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import javax.annotation.Nullable;

/**
 * Registry for custom elemental types loaded from datapacks. Provides lookup and management of
 * custom element types.
 *
 * <p>This registry works in conjunction with {@link ElementType} custom type support to provide a
 * unified API for accessing both built-in and custom element types.
 */
public class CustomElementRegistry {

    /** Thread-safe registry mapping element ID -> element data */
    private static final Map<ResourceLocation, CustomElementData> ELEMENT_DATA_BY_ID =
            new ConcurrentHashMap<>();

    /** Thread-safe registry mapping element name -> element data */
    private static final Map<String, CustomElementData> ELEMENT_DATA_BY_NAME =
            new ConcurrentHashMap<>();

    /** Damage type registry key -> custom element, including aliases configured by datapacks. */
    private static final Map<ResourceLocation, IElementalType> ELEMENT_BY_DAMAGE_TYPE =
            new ConcurrentHashMap<>();

    private static final Set<ResourceLocation> DATAPACK_ELEMENT_IDS = ConcurrentHashMap.newKeySet();

    private CustomElementRegistry() {
        // Utility class
    }

    /**
     * Registers custom element data loaded from a datapack.
     *
     * @param elementData the element data to register
     * @return true if the element was newly registered, false if a duplicate was detected
     */
    public static boolean register(CustomElementData elementData) {
        return registerInternal(elementData, false);
    }

    /** Registers element data loaded from the currently active datapack set. */
    public static boolean registerDatapack(CustomElementData elementData) {
        return registerInternal(elementData, true);
    }

    private static boolean registerInternal(CustomElementData elementData, boolean datapack) {
        if (elementData == null || elementData.elementId() == null) return false;
        ResourceLocation elementId = elementData.elementId();
        String elementName = elementData.getRegistryName();

        if (ELEMENT_DATA_BY_ID.containsKey(elementId)) {
            AbloomMod.LOGGER.warn(
                    "Duplicate custom element registration for ID '{}' (from mod '{}'), skipping",
                    elementId,
                    elementData.elementId().getNamespace());
            return false;
        }

        IElementalType elementType = ElementType.getCustomTypeByName(elementName).orElse(null);
        if (elementType == null) {
            // Preserve compatibility for code that registered custom types by their old path-only
            // name.
            elementType =
                    ElementType.getCustomTypeByName(elementData.getElementName()).orElse(null);
        }
        if (elementType == null) {
            AbloomMod.LOGGER.warn(
                    "Custom element type '{}' is not registered; skipping its data", elementName);
            return false;
        }
        elementName = elementType.name();

        if (ELEMENT_DATA_BY_NAME.containsKey(elementName)) {
            AbloomMod.LOGGER.warn(
                    "Duplicate custom element registration for name '{}' (from mod '{}'), skipping",
                    elementName,
                    elementData.elementId().getNamespace());
            return false;
        }

        ELEMENT_DATA_BY_ID.put(elementId, elementData);
        ELEMENT_DATA_BY_NAME.put(elementName, elementData);
        registerDamageType(
                ResourceLocation.fromNamespaceAndPath(
                        elementId.getNamespace(), elementId.getPath() + "_dmg"),
                elementType);
        for (ResourceLocation damageType : elementData.overrideDamageTypes()) {
            registerDamageType(damageType, elementType);
        }
        if (datapack) DATAPACK_ELEMENT_IDS.add(elementId);

        AbloomMod.LOGGER.debug(
                "Registered custom element data: {} (name: {})", elementId, elementName);
        return true;
    }

    private static void registerDamageType(
            ResourceLocation damageType, IElementalType elementType) {
        IElementalType previous = ELEMENT_BY_DAMAGE_TYPE.putIfAbsent(damageType, elementType);
        if (previous != null && !previous.equals(elementType)) {
            AbloomMod.LOGGER.warn(
                    "Damage type '{}' is already assigned to element {}; keeping the first"
                            + " registration",
                    damageType,
                    previous.name());
        }
    }

    /**
     * Replaces custom definitions from the active datapacks while preserving code registrations.
     */
    public static void replaceDatapackElements(java.util.Collection<CustomElementData> elements) {
        clearDatapackElements();
        if (elements == null) return;

        for (CustomElementData elementData : elements) {
            String elementName = elementData.getRegistryName();
            boolean typeRegistered =
                    ElementType.registerDatapackCustomElementType(
                            elementName,
                            elementData.getDamageTypeId(),
                            elementData.getDisplayName(),
                            elementData.getRawElementTranslationKey(),
                            elementData.getRawResonanceTranslationKey(),
                            elementData.baseElement());
            if (typeRegistered) {
                registerDatapack(elementData);
            } else {
                AbloomMod.LOGGER.warn(
                        "Duplicate custom element '{}' from datapacks; skipping",
                        elementData.elementId());
            }
        }
    }

    /** Removes datapack definitions and their element types, leaving code registrations intact. */
    public static void clearDatapackElements() {
        for (ResourceLocation elementId : DATAPACK_ELEMENT_IDS) {
            CustomElementData removed = ELEMENT_DATA_BY_ID.remove(elementId);
            if (removed != null) ELEMENT_DATA_BY_NAME.remove(removed.getRegistryName(), removed);
        }
        DATAPACK_ELEMENT_IDS.clear();
        ElementType.clearDatapackCustomElementTypes();
        rebuildDamageTypeIndex();
    }

    private static void rebuildDamageTypeIndex() {
        ELEMENT_BY_DAMAGE_TYPE.clear();
        for (CustomElementData data : ELEMENT_DATA_BY_ID.values()) {
            IElementalType type =
                    ElementType.getCustomTypeByName(data.getRegistryName())
                            .orElseGet(
                                    () ->
                                            ElementType.getCustomTypeByName(data.getElementName())
                                                    .orElse(null));
            if (type == null) continue;
            registerDamageType(data.elementId(), type);
            registerDamageType(
                    ResourceLocation.fromNamespaceAndPath(
                            data.elementId().getNamespace(), data.elementId().getPath() + "_dmg"),
                    type);
            for (ResourceLocation damageType : data.overrideDamageTypes()) {
                registerDamageType(damageType, type);
            }
        }
    }

    /** Looks up a custom element by the registry key of the incoming damage type. */
    public static Optional<IElementalType> getElementForDamageType(ResourceLocation damageType) {
        return damageType == null
                ? Optional.empty()
                : Optional.ofNullable(ELEMENT_BY_DAMAGE_TYPE.get(damageType));
    }

    /** Returns the generated damage type used when the API creates damage for this element. */
    public static Optional<ResourceLocation> getDamageTypeForElement(IElementalType type) {
        if (type == null || !type.isCustom()) return Optional.empty();
        CustomElementData data = ELEMENT_DATA_BY_NAME.get(type.name());
        if (data == null) return Optional.empty();
        return Optional.of(
                ResourceLocation.fromNamespaceAndPath(
                        data.elementId().getNamespace(), data.elementId().getPath() + "_dmg"));
    }

    /**
     * Looks up custom element data by element ID.
     *
     * @param elementId the element ID to look up
     * @return Optional containing the element data, or empty if not found
     */
    public static Optional<CustomElementData> byElementId(ResourceLocation elementId) {
        if (elementId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(ELEMENT_DATA_BY_ID.get(elementId));
    }

    /**
     * Looks up custom element data by element name.
     *
     * @param elementName the element name to look up
     * @return Optional containing the element data, or empty if not found
     */
    public static Optional<CustomElementData> byElementName(String elementName) {
        if (elementName == null || elementName.isEmpty()) {
            return Optional.empty();
        }
        Optional<ElementType.CustomElementType> type = ElementType.getCustomTypeByName(elementName);
        if (type.isPresent())
            return Optional.ofNullable(ELEMENT_DATA_BY_NAME.get(type.get().name()));
        return Optional.empty();
    }

    /**
     * Gets the color for a custom element type.
     *
     * @param type the elemental type
     * @return the color value, or 0xFFFFFF (white) if not found
     */
    public static int getColor(IElementalType type) {
        if (type == null || !type.isCustom()) {
            return 0xFFFFFF;
        }
        String elementName = type.name();
        CustomElementData data = ELEMENT_DATA_BY_NAME.get(elementName);
        if (data != null) {
            return data.color();
        }
        return 0xFFFFFF;
    }

    /**
     * Gets the resonance damage multiplier for a custom element.
     *
     * @param type the elemental type
     * @return the resonance multiplier, or 1.0 if not found or custom element doesn't support
     *     resonance
     */
    public static float getResonanceMultiplier(IElementalType type) {
        if (type == null || !type.isCustom()) {
            return 1.0f;
        }
        String elementName = type.name();
        CustomElementData data = ELEMENT_DATA_BY_NAME.get(elementName);
        if (data != null) {
            return (float) data.resonanceDmgMultiplier();
        }
        return 1.0f;
    }

    /**
     * Gets the CustomElementData for a custom elemental type.
     *
     * @param type the elemental type (must be custom)
     * @return Optional containing the element data, or empty if not found
     */
    public static Optional<CustomElementData> getData(IElementalType type) {
        if (type == null || !type.isCustom()) {
            return Optional.empty();
        }
        String elementName = type.name();
        return Optional.ofNullable(ELEMENT_DATA_BY_NAME.get(elementName));
    }

    /**
     * Gets the base element for a custom elemental type. The base element is used for damage bonus
     * attributes and threshold multipliers.
     *
     * @param type the elemental type (must be custom)
     * @return the base element name (e.g., "FIRE", "ICE"), or null if not set or type is not custom
     */
    public static @Nullable String getBaseElement(IElementalType type) {
        if (type == null || !type.isCustom()) {
            return null;
        }
        String elementName = type.name();
        CustomElementData data = ELEMENT_DATA_BY_NAME.get(elementName);
        if (data != null) {
            return data.baseElement();
        }
        return null;
    }

    /**
     * Gets the resonance effect config for a custom elemental type.
     *
     * @param type the elemental type (must be custom)
     * @return Optional containing the resonance effect config, or empty if not found or no
     *     resonance effect
     */
    public static Optional<CustomElementData.ResonanceEffectConfig> getResonanceEffectConfig(
            IElementalType type) {
        Optional<CustomElementData> data = getData(type);
        return data.flatMap(
                elementData -> {
                    if (elementData.resonanceEffect() != null) {
                        return Optional.of(elementData.resonanceEffect());
                    }
                    return Optional.empty();
                });
    }

    /**
     * Gets the resonance display effect for a custom elemental type. Priority: explicit
     * resonanceDisplayEffect field -> auto-generated {name}_resonance. This effect's texture is
     * used for rendering resonance icons.
     *
     * @param type the elemental type (must be custom)
     * @return Optional containing the display effect holder, or empty if not set
     */
    public static Optional<Holder<MobEffect>> getResonanceDisplayEffect(IElementalType type) {
        Optional<CustomElementData> data = getData(type);
        return data.flatMap(
                elementData -> {
                    // Priority 1: explicit resonance_display_effect from JSON
                    if (elementData.resonanceDisplayEffect() != null) {
                        var effect =
                                BuiltInRegistries.MOB_EFFECT.getOptional(
                                        elementData.resonanceDisplayEffect());
                        if (effect.isPresent()) return effect.map(BuiltInRegistries.MOB_EFFECT::wrapAsHolder);
                    }
                    // Priority 2: auto-generate {element_name}_resonance in same namespace
                    String elementName =
                            elementData.elementId().getPath().toUpperCase(java.util.Locale.ROOT);
                    String autoGeneratedId =
                            elementData.elementId().getNamespace()
                                    + ":"
                                    + elementName.toLowerCase(java.util.Locale.ROOT)
                                    + "_resonance";
                    var effect =
                            BuiltInRegistries.MOB_EFFECT.getOptional(
                                    ResourceLocation.tryParse(autoGeneratedId));
                    return effect.map(BuiltInRegistries.MOB_EFFECT::wrapAsHolder);
                });
    }

    /**
     * Gets the resonance display effect for a built-in elemental type. Auto-generates by looking
     * for effect named "{element_name}_resonance" (e.g., "wind_resonance", "fire_resonance").
     *
     * @param type the built-in elemental type
     * @return Optional containing the display effect holder, or empty if not found
     */
    public static Optional<Holder<MobEffect>> getBuiltInResonanceDisplayEffect(ElementType type) {
        String displayName = type.name().toLowerCase(java.util.Locale.ROOT) + "_resonance";
        var effect =
                BuiltInRegistries.MOB_EFFECT.getOptional(
                        ResourceLocation.tryParse("abloom:" + displayName));
        return effect.map(BuiltInRegistries.MOB_EFFECT::wrapAsHolder);
    }

    /**
     * Checks if a custom element with the given ID exists.
     *
     * @param elementId the element ID to check
     * @return true if the element exists
     */
    public static boolean hasElement(ResourceLocation elementId) {
        return ELEMENT_DATA_BY_ID.containsKey(elementId);
    }

    /**
     * Checks if a custom element with the given name exists.
     *
     * @param elementName the element name to check
     * @return true if the element exists
     */
    public static boolean hasElement(String elementName) {
        return byElementName(elementName).isPresent();
    }

    /** Returns the number of custom elements currently registered. */
    public static int getRegisteredCount() {
        return ELEMENT_DATA_BY_ID.size();
    }

    /** Returns an unmodifiable map of all registered element data by ID. */
    public static Map<ResourceLocation, CustomElementData> getAllElementData() {
        return Map.copyOf(ELEMENT_DATA_BY_ID);
    }

    /**
     * Clears all registered custom element data. Intended for testing or config reload scenarios.
     */
    public static void clearAll() {
        ELEMENT_DATA_BY_ID.clear();
        ELEMENT_DATA_BY_NAME.clear();
        ELEMENT_BY_DAMAGE_TYPE.clear();
        DATAPACK_ELEMENT_IDS.clear();
        ElementType.clearCustomTypes();
        AbloomMod.LOGGER.info("Cleared all custom element data");
    }

    /**
     * Loads custom elements from datapacks and registers them. This is the main entry point for
     * datapack loading.
     */
    public static void loadFromDatapacks() {
        AbloomMod.LOGGER.info("Loading custom elemental types from datapacks...");

        // CustomElementProvider.loadFromResources() handles the actual loading
        // and registration with ElementType.registerCustomElementType()
        CustomElementProvider.loadFromResources();

        AbloomMod.LOGGER.info(
                "Custom elemental types loading complete. Total registered: {}",
                getRegisteredCount());
    }
}

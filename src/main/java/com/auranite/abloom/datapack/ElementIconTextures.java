package com.auranite.abloom.datapack;

import com.auranite.abloom.util.ElementType;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/** Tooltips and resonance indicators always share a texture. Damage numbers can use a larger icon. */
public record ElementIconTextures(@Nullable ResourceLocation tooltip, @Nullable ResourceLocation damage) {
    private static final EnumMap<ElementType, ResourceLocation> BUILTINS = new EnumMap<>(ElementType.class);
    private static final Map<ResourceLocation, ResourceLocation> LEGACY_ICONS = new HashMap<>();

    static {
        // Match font/elements.json so one resource pack texture covers all views.
        for (ElementType type : ElementType.values()) {
            String name = type.name().toLowerCase(Locale.ROOT);
            var icon = ResourceLocation.fromNamespaceAndPath("abloom", "textures/element/" + name + ".png");
            BUILTINS.put(type, icon);
            LEGACY_ICONS.put(ResourceLocation.fromNamespaceAndPath("abloom",
                    "textures/mob_effect/" + name + "_resonance.png"), icon);
        }
    }

    /** @deprecated The tooltip and resonance indicator now share one texture. */
    @Deprecated
    public ElementIconTextures(@Nullable ResourceLocation tooltip, @Nullable ResourceLocation resonance,
            @Nullable ResourceLocation damage) {
        this(tooltip != null ? tooltip : resonance, damage);
    }

    public static ResourceLocation builtin(ElementType type) {
        return BUILTINS.get(type);
    }

    public @Nullable ResourceLocation resonance() {
        return tooltip;
    }

    public static ElementIconTextures resolve(CustomElementData data, Predicate<ResourceLocation> exists) {
        ResourceLocation primary = available(data.icon(), exists);
        if (primary == null) {
            primary = available(data.elementId().withPath(path -> "textures/element/" + path + ".png"), exists);
        }
        ResourceLocation shared = available(data.tooltipIcon(), exists);
        if (shared == null) shared = primary;
        // Older packs may only supply a dedicated resonance PNG or the ID of a display effect.
        // Translate that ID to a file path without requiring anything in the effect registry.
        if (shared == null) shared = available(data.resonanceIcon(), exists);
        if (shared == null && data.resonanceDisplayEffect() != null) {
            shared = available(data.resonanceDisplayEffect().withPath(path -> "textures/mob_effect/" + path + ".png"), exists);
        }
        if (primary == null) {
            ElementType base = ElementType.safeValueOf(data.baseElement());
            if (base != null) primary = available(builtin(base), exists);
        }
        return new ElementIconTextures(shared != null ? shared : primary, primary);
    }

    private static @Nullable ResourceLocation available(@Nullable ResourceLocation id, Predicate<ResourceLocation> exists) {
        if (id == null || exists.test(id)) return id;
        // Older custom element definitions may reference a built-in PNG by its former path.
        var migrated = LEGACY_ICONS.get(id);
        return migrated != null && exists.test(migrated) ? migrated : null;
    }
}

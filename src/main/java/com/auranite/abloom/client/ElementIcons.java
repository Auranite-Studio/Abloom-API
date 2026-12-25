package com.auranite.abloom.client;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.datapack.CustomElementData;
import com.auranite.abloom.datapack.ElementIconTextures;
import com.auranite.abloom.registries.CustomElementRegistry;
import com.auranite.abloom.util.ElementType;
import com.auranite.abloom.util.IElementalType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = AbloomMod.MODID, value = Dist.CLIENT)
public final class ElementIcons {
    private static final ElementIconTextures EMPTY = new ElementIconTextures(null, null);
    // Reloading datapacks replaces definitions. A resource pack reload can also change missing PNGs.
    private static final Map<CustomElementData, ElementIconTextures> CACHE = new WeakHashMap<>();

    private ElementIcons() {}

    @SubscribeEvent
    public static void registerReload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> CACHE.clear());
    }

    public static ElementIconTextures custom(IElementalType type) {
        var data = CustomElementRegistry.getData(type).orElse(null);
        if (data == null) return EMPTY;
        return CACHE.computeIfAbsent(data, definition -> {
            var resources = Minecraft.getInstance().getResourceManager();
            return ElementIconTextures.resolve(definition, id -> resources.getResource(id).isPresent());
        });
    }

    public static @Nullable ResourceLocation tooltip(@Nullable IElementalType type) {
        return type instanceof ElementType builtin ? ElementIconTextures.builtin(builtin) : custom(type).tooltip();
    }

    static @Nullable ResourceLocation damage(@Nullable IElementalType type) {
        return type instanceof ElementType builtin ? ElementIconTextures.builtin(builtin) : custom(type).damage();
    }

    public static void draw(ResourceLocation texture, Matrix4f matrix, MultiBufferSource buffers,
            float x, float y, float size, int alpha) {
        var vertices = buffers.getBuffer(RenderType.text(texture));
        int color = alpha << 24 | 0xFFFFFF;
        vertices.addVertex(matrix, x, y, 0).setColor(color).setUv(0, 0).setUv2(240, 240);
        vertices.addVertex(matrix, x, y + size, 0).setColor(color).setUv(0, 1).setUv2(240, 240);
        vertices.addVertex(matrix, x + size, y + size, 0).setColor(color).setUv(1, 1).setUv2(240, 240);
        vertices.addVertex(matrix, x + size, y, 0).setColor(color).setUv(1, 0).setUv2(240, 240);
    }
}

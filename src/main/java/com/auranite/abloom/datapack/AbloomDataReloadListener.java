package com.auranite.abloom.datapack;

import com.auranite.abloom.network.SyncAbloomDataMessage;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.profiling.InactiveProfiler;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.fml.util.thread.SidedThreadGroups;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.Map;

/** Loads Abloom's related JSON directories together so custom elements exist before weapon data. */
public final class AbloomDataReloadListener extends SimpleJsonResourceReloadListener {
    public AbloomDataReloadListener() {
        super(new GsonBuilder().create(), CustomElementProvider.DATAPACK_PATH);
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> customElements,
            ResourceManager resourceManager,
            ProfilerFiller profiler) {
        if (Thread.currentThread().getThreadGroup() != SidedThreadGroups.SERVER) return;
        if (ServerLifecycleHooks.getCurrentServer() == null) return;
        PacketDistributor.sendToAllPlayers(publish(customElements, resourceManager));
    }

    /** WorldLoader may prepare the initial server resources on the launcher or render thread.
     * Publish them on the server thread before levels load and before the first player logs in. */
    public static void loadInitial(MinecraftServer server) {
        var resources = server.getResourceManager();
        var elements = new AbloomDataReloadListener().prepare(resources, InactiveProfiler.INSTANCE);
        publish(elements, resources);
    }

    private static SyncAbloomDataMessage publish(Map<ResourceLocation, JsonElement> customElements,
            ResourceManager resources) {
        var weapons = DatapackJsonResources.read(resources, ElementalWeaponProvider.DATAPACK_PATH);
        var armor = DatapackJsonResources.read(resources, ArmorResistanceProvider.DATAPACK_PATH);
        var snapshot = SyncAbloomDataMessage.fromJsonResources(customElements, weapons, armor);
        install(customElements, weapons, armor);
        SyncAbloomDataMessage.setActive(snapshot);
        return snapshot;
    }

    /** Server and remote clients share the same dependency order. */
    public static void install(Map<ResourceLocation, JsonElement> elements,
            Map<ResourceLocation, JsonElement> weapons, Map<ResourceLocation, JsonElement> armor) {
        CustomElementProvider.loadFromJsonResources(elements);
        ElementalWeaponProvider.loadFromJsonResources(weapons);
        ArmorResistanceProvider.loadFromJsonResources(armor);
    }
}

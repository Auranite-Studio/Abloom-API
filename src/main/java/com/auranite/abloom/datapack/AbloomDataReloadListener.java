package com.auranite.abloom.datapack;

import com.auranite.abloom.network.SyncAbloomDataMessage;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;

import net.minecraft.resources.ResourceLocation;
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
        // Resource reload listeners also run on the client. In an integrated server both sides
        // share these static registries, so a client reload must not clear server datapack data.
        // The server thread check also works during initial server startup, before the lifecycle
        // hook has published the current server instance.
        if (Thread.currentThread().getThreadGroup() != SidedThreadGroups.SERVER) return;

        var weapons =
                DatapackJsonResources.read(resourceManager, ElementalWeaponProvider.DATAPACK_PATH);
        var armor =
                DatapackJsonResources.read(resourceManager, ArmorResistanceProvider.DATAPACK_PATH);
        SyncAbloomDataMessage syncMessage =
                SyncAbloomDataMessage.fromJsonResources(customElements, weapons, armor);

        CustomElementProvider.loadFromJsonResources(customElements);
        ElementalWeaponProvider.loadFromJsonResources(weapons);
        ArmorResistanceProvider.loadFromJsonResources(armor);
        SyncAbloomDataMessage.setActive(syncMessage);

        // During initial world startup, the server reload can finish before its lifecycle hook
        // is published. Keep the active snapshot for PlayerLoggedInEvent, but only broadcast
        // immediately when a server already exists (for example, after /reload).
        if (ServerLifecycleHooks.getCurrentServer() != null) {
            PacketDistributor.sendToAllPlayers(syncMessage);
        }
    }
}

package dev.etrnlnight1.tinkersovergeared.client;

import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/** Registers client-only cache invalidation when resource packs are reloaded. */
@EventBusSubscriber(modid = "tinkers_overgeared", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class HeatedTextureReloadListener {
    private HeatedTextureReloadListener() {}

    @SubscribeEvent
    public static void register(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) ignored -> HeatedTextureService.invalidate());
    }
}

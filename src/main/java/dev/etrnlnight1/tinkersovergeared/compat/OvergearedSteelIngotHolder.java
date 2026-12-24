package dev.etrnlnight1.tinkersovergeared.compat;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.stirdrem.overgeared.registry.DeferredItem;

/** A holder matching Overgeared's expected type, but resolving to Tinkers' steel item. */
public final class OvergearedSteelIngotHolder extends DeferredItem<Item> {
    private static final ResourceLocation STEEL = ResourceLocation.fromNamespaceAndPath("tconstruct", "steel_ingot");

    public OvergearedSteelIngotHolder() {
        super(ResourceKey.create(Registries.ITEM, STEEL));
    }

    public static void registerAlias(RegisterEvent event) {
        if (event.getRegistryKey().equals(Registries.ITEM)) {
            // Additive tags validate every required entry, including Overgeared's original ID.
            // Resolve that ID without registering a second item or replacing other mods' tags.
            event.getRegistry(Registries.ITEM).addAlias(
                    ResourceLocation.fromNamespaceAndPath("overgeared", "steel_ingot"), STEEL);
        }
    }
}

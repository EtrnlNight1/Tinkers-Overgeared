package dev.etrnlnight1.tinkersovergeared.compat;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.stirdrem.overgeared.registry.DeferredItem;

/** A holder matching Overgeared's expected type, but resolving to Tinkers' steel item. */
public final class OvergearedSteelIngotHolder extends DeferredItem<Item> {
    public OvergearedSteelIngotHolder() {
        super(ResourceKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath("tconstruct", "steel_ingot")));
    }
}

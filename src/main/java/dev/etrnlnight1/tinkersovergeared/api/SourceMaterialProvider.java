package dev.etrnlnight1.tinkersovergeared.api;

import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/** Resolves a cold source item to a Tinkers material using evidence supplied by one compatibility provider. */
public interface SourceMaterialProvider extends CompatibilityProvider {
    /**
     * Returns empty when this provider has no mapping. Providers must not mutate the supplied stack and must
     * base their answer on {@link ItemStack#getItem()} only. Component- or count-dependent mappings are not
     * supported: the heated-ingot state preserves the source item ID, and material resolution is cached by
     * source item and part. Implementations should be cheap, thread-safe, and side-effect free because
     * resolution can occur during recipe matching and viewer generation.
     */
    Optional<MaterialEvidence> resolve(ItemStack source);
}

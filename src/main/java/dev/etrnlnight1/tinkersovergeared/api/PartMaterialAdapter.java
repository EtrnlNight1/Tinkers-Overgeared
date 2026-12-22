package dev.etrnlnight1.tinkersovergeared.api;

import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.materials.definition.MaterialId;

import java.util.Optional;

/** Adapts a material-bearing part stack to the shared forging and quality pipeline. */
public interface PartMaterialAdapter extends CompatibilityProvider {
    /** Returns the material already stored on this part, or empty when the adapter does not recognize it. */
    Optional<MaterialId> getMaterial(ItemStack part);

    /**
     * Returns whether this part can use the material and has whatever stats/data its model requires.
     * Implementations should be cheap, thread-safe, and side-effect free because this may run repeatedly
     * during recipe matching, material application, and viewer generation.
     */
    boolean supports(ItemStack part, MaterialId material);

    /** Returns a new stack with the material applied. Implementations must leave the input stack unchanged. */
    ItemStack withMaterial(ItemStack part, MaterialId material);
}

package dev.etrnlnight1.tinkersovergeared.api;

import net.minecraft.resources.ResourceLocation;

/** Shared stable identity contract for an add-on compatibility provider. */
public interface CompatibilityProvider {
    /** A stable, namespaced ID unique within the provider kind. */
    ResourceLocation id();
}

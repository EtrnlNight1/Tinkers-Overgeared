package dev.etrnlnight1.tinkersovergeared.api;

import net.minecraft.resources.ResourceLocation;
import slimeknights.tconstruct.library.materials.definition.MaterialId;

import java.util.Objects;

/** A provider's material answer and the registry/tag/route that supports it. */
public record MaterialEvidence(MaterialId material, ResourceLocation evidence) {
    public MaterialEvidence {
        Objects.requireNonNull(material, "material");
        Objects.requireNonNull(evidence, "evidence");
    }
}

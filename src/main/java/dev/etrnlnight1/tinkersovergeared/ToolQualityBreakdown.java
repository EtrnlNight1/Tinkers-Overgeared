package dev.etrnlnight1.tinkersovergeared;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationContainer;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;

import java.util.ArrayList;
import java.util.List;

/** Immutable explanation of the part qualities used when a Tinkers tool was assembled. */
public record ToolQualityBreakdown(int partCount, int rawSum, boolean unpolishedPenalty,
                                   int finalTier, List<Part> parts) {
    public static final Codec<Part> PART_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("item").forGetter(Part::itemId),
            Codec.STRING.fieldOf("material").forGetter(Part::materialId),
            Codec.INT.fieldOf("quality").forGetter(Part::quality),
            Codec.INT.fieldOf("polished").forGetter(Part::polishedState)
    ).apply(instance, Part::new));

    public static final Codec<ToolQualityBreakdown> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("part_count").forGetter(ToolQualityBreakdown::partCount),
            Codec.INT.fieldOf("raw_sum").forGetter(ToolQualityBreakdown::rawSum),
            Codec.BOOL.fieldOf("unpolished_penalty").forGetter(ToolQualityBreakdown::unpolishedPenalty),
            Codec.INT.fieldOf("final_tier").forGetter(ToolQualityBreakdown::finalTier),
            PART_CODEC.listOf().fieldOf("parts").forGetter(ToolQualityBreakdown::parts)
    ).apply(instance, ToolQualityBreakdown::new));

    public record Part(String itemId, String materialId, int quality, int polishedState) {
        /** quality is -1 when no Overgeared quality is present; polishedState is -1 when absent. */
        public boolean hasQuality() { return quality >= 0; }
        public boolean isPolished() { return polishedState == 1; }
        public boolean isUnpolished() { return polishedState == 0; }
    }

    /** Computes the same arithmetic for both native and mapped-part station recipes. */
    @SuppressWarnings("unchecked")
    public static ToolQualityBreakdown from(ITinkerStationContainer station, int partCount) {
        return from(station, station, partCount);
    }

    /** Reads quality/polish from physical inputs and item/material identity from resolved builder inputs. */
    @SuppressWarnings("unchecked")
    public static ToolQualityBreakdown from(ITinkerStationContainer source, ITinkerStationContainer resolved, int partCount) {
        int count = Math.max(0, Math.min(partCount, Math.min(source.getInputCount(), resolved.getInputCount())));
        var qualityType = BuiltInRegistries.DATA_COMPONENT_TYPE.get(
                ResourceLocation.fromNamespaceAndPath("overgeared", "polished"));
        DataComponentType<Boolean> polishedType = qualityType == null ? null : (DataComponentType<Boolean>) qualityType;
        List<Part> parts = new ArrayList<>(count);
        int rawSum = 0;
        boolean hasQuality = false;
        boolean penalty = false;
        for (int i = 0; i < count; i++) {
            ItemStack sourceStack = source.getInput(i);
            ItemStack resolvedStack = resolved.getInput(i);
            ItemStack identityStack = resolvedStack.isEmpty() ? sourceStack : resolvedStack;
            String itemId = identityStack.isEmpty() ? "minecraft:air" : BuiltInRegistries.ITEM.getKey(identityStack.getItem()).toString();
            String materialId = "";
            if (!identityStack.isEmpty() && identityStack.getItem() instanceof IMaterialItem) {
                try {
                    MaterialVariantId material = IMaterialItem.getMaterialFromStack(identityStack);
                    if (material != null) materialId = material.toString();
                } catch (RuntimeException ignored) {
                    // Some third-party material items may not expose a valid material on every stack.
                }
            }
            String qualityName = sourceStack.isEmpty() ? null : MappedPartRecipe.getQuality(sourceStack);
            int quality = qualityName == null ? -1 : MappedPartRecipe.qualityValue(qualityName);
            if (quality >= 0) {
                hasQuality = true;
                rawSum += quality;
            }
            int polishedState = polishedType == null || sourceStack.isEmpty() || sourceStack.get(polishedType) == null
                    ? -1 : (Boolean.TRUE.equals(sourceStack.get(polishedType)) ? 1 : 0);
            if (polishedState == 0) penalty = true;
            parts.add(new Part(itemId, materialId, quality, polishedState));
        }
        int adjustedSum = penalty ? Math.max(0, rawSum - Math.max(1, partCount)) : rawSum;
        int finalTier = !hasQuality || partCount <= 0 ? -1
                : Math.max(0, Math.min(4, Math.round((float) adjustedSum / partCount)));
        return new ToolQualityBreakdown(partCount, rawSum, penalty, finalTier, List.copyOf(parts));
    }

    public boolean hasAnyQuality() {
        return parts.stream().anyMatch(Part::hasQuality);
    }

    public float average() {
        return partCount <= 0 ? 0 : (float) rawSum / partCount;
    }

    public int adjustedSum() {
        return unpolishedPenalty ? Math.max(0, rawSum - Math.max(1, partCount)) : rawSum;
    }

    /** Stores the breakdown and the legacy arithmetic fields used by attribute modifiers. */
    public void applyTo(ItemStack stack) {
        stack.set(TinkersOvergeared.TOOL_QUALITY_BREAKDOWN.get(), this);
        CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putInt("tinkers_overgeared_quality_sum", adjustedSum());
            tag.putInt("tinkers_overgeared_quality_parts", partCount);
        });
        if (finalTier >= 0) stack.set(TinkersOvergeared.ASSEMBLED_QUALITY, finalTier);
    }

}

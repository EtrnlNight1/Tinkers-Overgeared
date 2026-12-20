package dev.etrnlnight1.tinkersovergeared.materials;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/** Heated output used when Overgeared has no material-specific heated ingot item. */
public final class HeatedIngotItem extends Item {
    private final String displayMaterial;

    public HeatedIngotItem(String material, Properties properties) {
        super(properties);
        this.displayMaterial = Arrays.stream(material.replace('-', '_').split("_"))
                .filter(part -> !part.isBlank())
                .map(part -> part.substring(0, 1).toUpperCase(Locale.ROOT) + part.substring(1))
                .collect(Collectors.joining(" "));
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.literal("Heated " + displayMaterial + " Ingot");
    }
}

package dev.etrnlnight1.tinkersovergeared;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.network.codec.ByteBufCodecs;
import com.mojang.serialization.Codec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import slimeknights.mantle.recipe.helper.LoadableRecipeSerializer;

@Mod(TinkersOvergeared.MOD_ID)
public final class TinkersOvergeared {
    public static final String MOD_ID = "tinkers_overgeared";
    static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);
    private static final DeferredHolder<CreativeModeTab, CreativeModeTab> TEST_TAB =
            TABS.register("quality_test_parts", TinkersOvergeared::createTestTab);
    static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(MOD_ID);
    static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> PART_QUALITY =
            COMPONENTS.registerComponentType("part_quality", b -> b.persistent(Codec.STRING)
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8));

    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, MOD_ID);

    static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<MappedPartRecipe>> MAPPED_PART =
            SERIALIZERS.register("mapped_part", () -> LoadableRecipeSerializer.of(MappedPartRecipe.LOADER));
    static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<QualityToolBuildingRecipe>> QUALITY_TOOL_BUILDING =
            SERIALIZERS.register("quality_tool_building", () -> LoadableRecipeSerializer.of(QualityToolBuildingRecipe.LOADER));

    static final DeferredHolder<Item, Item> POOR_HEAD = testPart("poor_iron_small_axe_head", "poor");
    static final DeferredHolder<Item, Item> EXPERT_HEAD = testPart("expert_iron_small_axe_head", "expert");
    static final DeferredHolder<Item, Item> POOR_HANDLE = testPart("poor_iron_tool_handle", "poor");
    static final DeferredHolder<Item, Item> EXPERT_HANDLE = testPart("expert_iron_tool_handle", "expert");
    static final DeferredHolder<Item, Item> POOR_BINDING = testPart("poor_iron_tool_binding", "poor");
    static final DeferredHolder<Item, Item> EXPERT_BINDING = testPart("expert_iron_tool_binding", "expert");
    static final String[] PART_IDS = {"poor_iron_small_axe_head","expert_iron_small_axe_head","poor_iron_tool_handle","expert_iron_tool_handle","poor_iron_tool_binding","expert_iron_tool_binding"};

    private static DeferredHolder<Item, Item> testPart(String id, String quality) {
        return ITEMS.register(id, () -> new Item(new Item.Properties().component(PART_QUALITY, quality)));
    }

    private static CreativeModeTab createTestTab() {
        return CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.tinkers_overgeared.quality_test_parts"))
                .icon(() -> new ItemStack(EXPERT_HEAD.get()))
                .displayItems((parameters, output) -> {
                    output.accept(POOR_HEAD.get()); output.accept(EXPERT_HEAD.get());
                    output.accept(POOR_HANDLE.get()); output.accept(EXPERT_HANDLE.get());
                    output.accept(POOR_BINDING.get()); output.accept(EXPERT_BINDING.get());
                }).build();
    }

    public TinkersOvergeared(IEventBus modBus) {
        SERIALIZERS.register(modBus);
        ITEMS.register(modBus);
        TABS.register(modBus);
        COMPONENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener(TinkersOvergeared::tooltip);
        NeoForge.EVENT_BUS.addListener(TinkersOvergeared::applyQualityAttributes);
    }

    private static void applyQualityAttributes(ItemAttributeModifierEvent event) {
        ItemStack stack=event.getItemStack();
        if (!stack.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA)) return;
        var data=stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag();
        if (!data.contains("tinkers_overgeared_quality_sum")) return;
        double average=data.getInt("tinkers_overgeared_quality_sum")/(double)Math.max(1,data.getInt("tinkers_overgeared_quality_parts"));
        int tier=(int)Math.round(average);
        double damage=switch(tier) { case 0 -> -1.0; case 1 -> 0.0; case 2 -> 1.5; case 3 -> 2.0; default -> 3.0; };
        double speed=switch(tier) { case 0 -> -0.5; case 1 -> 0.0; case 2 -> 0.25; case 3 -> 0.5; default -> 1.0; };
        if(damage!=0) event.addModifier(Attributes.ATTACK_DAMAGE,
                new AttributeModifier(ResourceLocation.fromNamespaceAndPath(MOD_ID,"quality_attack_damage"),damage,AttributeModifier.Operation.ADD_VALUE),EquipmentSlotGroup.MAINHAND);
        if(speed!=0) event.addModifier(Attributes.ATTACK_SPEED,
                new AttributeModifier(ResourceLocation.fromNamespaceAndPath(MOD_ID,"quality_attack_speed"),speed,AttributeModifier.Operation.ADD_VALUE),EquipmentSlotGroup.MAINHAND);
    }

    private static void tooltip(ItemTooltipEvent event) {
        String q=event.getItemStack().get(PART_QUALITY);
        if(q!=null) event.getToolTip().add(Component.literal("Test quality: "+q));
        if(event.getItemStack().has(net.minecraft.core.component.DataComponents.CUSTOM_DATA)) {
            var data=event.getItemStack().get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag();
            if(data.contains("tinkers_overgeared_quality_sum")) {
                double avg=data.getInt("tinkers_overgeared_quality_sum")/(double)data.getInt("tinkers_overgeared_quality_parts");
                event.getToolTip().add(Component.literal("Part quality average: "+String.format(java.util.Locale.ROOT,"%.2f",avg)+" (poor 0, expert 2)"));
            }
        }
    }
}

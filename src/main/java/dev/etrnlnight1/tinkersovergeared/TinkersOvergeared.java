package dev.etrnlnight1.tinkersovergeared;

import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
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
import net.minecraft.ChatFormatting;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationContainer;
import slimeknights.mantle.recipe.helper.LoadableRecipeSerializer;

import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import dev.etrnlnight1.tinkersovergeared.materials.HeatedIngotItem;
import dev.etrnlnight1.tinkersovergeared.materials.ForgeMaterialResolver;
import dev.etrnlnight1.tinkersovergeared.materials.MetalIngotDetector;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import dev.etrnlnight1.tinkersovergeared.commands.CompatInspectCommand;
import dev.etrnlnight1.tinkersovergeared.api.CompatibilityProviders;
import dev.etrnlnight1.tinkersovergeared.diagnostics.CompatibilityDiagnostics;
import java.time.Duration;

@Mod(TinkersOvergeared.MOD_ID)
public final class TinkersOvergeared {
    public static final String MOD_ID = "tinkers_overgeared";
    static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    private static final Map<String, DeferredHolder<Item,Item>> HEATED_INGOTS = registerHeatedIngots();
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);
    private static final DeferredHolder<CreativeModeTab, CreativeModeTab> TEST_TAB =
            TABS.register("test_tools", TinkersOvergeared::createTestTab);
    static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MOD_ID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> COOLING_DURATION =
            COMPONENTS.registerComponentType("cooling_duration", b -> b.persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.INT));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> HEATED_SOURCE_ITEM =
            COMPONENTS.registerComponentType("heated_source_item", b -> b.persistent(Codec.STRING)
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> ASSEMBLED_QUALITY =
            COMPONENTS.registerComponentType("assembled_quality", b -> b.persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.INT));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ToolQualityBreakdown>> TOOL_QUALITY_BREAKDOWN =
            COMPONENTS.registerComponentType("tool_quality_breakdown", b -> b.persistent(ToolQualityBreakdown.CODEC)
                    .networkSynchronized(ByteBufCodecs.fromCodec(ToolQualityBreakdown.CODEC)));

    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, MOD_ID);

    static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<MappedPartRecipe>> MAPPED_PART =
            SERIALIZERS.register("mapped_part", () -> LoadableRecipeSerializer.of(MappedPartRecipe.LOADER));
    public static final DeferredHolder<Item, Item> CREATIVE_PERFECT_HAMMER =
            ITEMS.registerSimpleItem("creative_perfect_hammer");

    private static Map<String,DeferredHolder<Item,Item>> registerHeatedIngots() {
        Map<String,DeferredHolder<Item,Item>> registered = new LinkedHashMap<>();
        for (String material : MetalIngotDetector.knownMaterials()) {
            String materialPath = MetalIngotDetector.registryMaterialPath(material);
            registered.computeIfAbsent(materialPath, ignored -> ITEMS.register(
                    "heated_" + materialPath + "_ingot",
                    () -> new HeatedIngotItem(material, new Item.Properties())));
        }
        return Map.copyOf(registered);
    }

    public static Item heatedIngot(String material) {
        DeferredHolder<Item,Item> holder = HEATED_INGOTS.get(MetalIngotDetector.registryMaterialPath(material));
        return holder == null ? null : holder.get();
    }

    /** Resolves the heated output for a detected source, including an existing Overgeared alias. */
    public static Item heatedIngotForSource(ItemStack source, String material) {
        if (source == null || source.isEmpty()) return null;
        Item configured = material == null ? null : heatedIngot(material);
        if (configured != null) return configured;

        ResourceLocation sourceId = BuiltInRegistries.ITEM.getKey(source.getItem());
        if (!sourceId.getPath().endsWith("_ingot")) return null;
        ResourceLocation heatedId = ResourceLocation.fromNamespaceAndPath(
                "overgeared", "heated_" + sourceId.getPath());
        Item existing = BuiltInRegistries.ITEM.get(heatedId);
        if (existing == null || existing == net.minecraft.world.item.Items.AIR
                || !existing.builtInRegistryHolder().is(net.minecraft.tags.TagKey.create(
                Registries.ITEM, ResourceLocation.fromNamespaceAndPath("overgeared", "heated_metals")))) {
            return null;
        }
        return existing;
    }

    private static CreativeModeTab createTestTab() {
        return CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.tinkers_overgeared.test_tools"))
                .icon(() -> new ItemStack(CREATIVE_PERFECT_HAMMER.get()))
                .displayItems((parameters, output) -> {
                    output.accept(CREATIVE_PERFECT_HAMMER.get());
                }).build();
    }

    public TinkersOvergeared(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER,
                dev.etrnlnight1.tinkersovergeared.heat.HeatSettings.SPEC);
        SERIALIZERS.register(modBus);
        ITEMS.register(modBus);
        LOGGER.info("Registered {} configured heated ingot item types", HEATED_INGOTS.size());
        TABS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(dev.etrnlnight1.tinkersovergeared.compat.OvergearedSteelIngotHolder::registerAlias);
        NeoForge.EVENT_BUS.addListener(TinkersOvergeared::tooltip);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,
                dev.etrnlnight1.tinkersovergeared.heat.HeatTooltip::add);
        NeoForge.EVENT_BUS.addListener(CompatibilityDiagnostics::started);
        NeoForge.EVENT_BUS.addListener(CompatibilityDiagnostics::synced);
        // Also runs after a client receives a different server's material definitions.
        NeoForge.EVENT_BUS.addListener((slimeknights.tconstruct.library.events.MaterialsLoadedEvent event) ->
                ForgeMaterialResolver.clearCaches());
        NeoForge.EVENT_BUS.addListener(TinkersOvergeared::applyQualityAttributes);
        NeoForge.EVENT_BUS.addListener(CompatInspectCommand::register);
        modBus.addListener(TinkersOvergeared::freezeCompatibilityProviders);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) -> event.addListener(
                (ResourceManagerReloadListener) ignored -> {
                    long started = System.nanoTime();
                    ForgeMaterialResolver.clearCaches();
                    dev.etrnlnight1.tinkersovergeared.heat.MaterialCooling.clearCache();
                    CompatibilityDiagnostics.cachesInvalidated("server datapack", Duration.ofNanos(
                            System.nanoTime() - started), 3);
                }));
    }

    private static void freezeCompatibilityProviders(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            CompatibilityProviders.Snapshot snapshot = CompatibilityProviders.freeze();
            CompatibilityDiagnostics.startupSummary(snapshot.apiVersion(),
                    snapshot.sourceProviders().size(), snapshot.partAdapters().size(),
                    snapshot.recipeFamilyProviders().size());
        });
    }

    private static void applyQualityAttributes(ItemAttributeModifierEvent event) {
        ItemStack stack=event.getItemStack();
        Integer tier = stack.get(ASSEMBLED_QUALITY);
        if (tier == null) {
            var data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            if (data == null) return;
            var tag = data.copyTag();
            if (!tag.contains("tinkers_overgeared_quality_sum")) return;
            tier = Math.round((float) tag.getInt("tinkers_overgeared_quality_sum")
                    / Math.max(1, tag.getInt("tinkers_overgeared_quality_parts")));
        }
        if (tier < 0 || tier > 4) return;
        double damage=switch(tier) { case 0 -> -1.0; case 1 -> 0.0; case 2 -> 1.5; case 3 -> 2.0; default -> 3.0; };
        double speed=switch(tier) { case 0 -> -0.5; case 1 -> 0.0; case 2 -> 0.25; case 3 -> 0.5; default -> 1.0; };
        if(damage!=0) event.addModifier(Attributes.ATTACK_DAMAGE,
                new AttributeModifier(ResourceLocation.fromNamespaceAndPath(MOD_ID,"quality_attack_damage"),damage,AttributeModifier.Operation.ADD_VALUE),EquipmentSlotGroup.MAINHAND);
        if(speed!=0) event.addModifier(Attributes.ATTACK_SPEED,
                new AttributeModifier(ResourceLocation.fromNamespaceAndPath(MOD_ID,"quality_attack_speed"),speed,AttributeModifier.Operation.ADD_VALUE),EquipmentSlotGroup.MAINHAND);
    }

    private static void tooltip(ItemTooltipEvent event) {
        String heatedSource = event.getItemStack().get(HEATED_SOURCE_ITEM);
        if (heatedSource != null) {
            try {
                Item sourceItem = BuiltInRegistries.ITEM.get(ResourceLocation.parse(heatedSource));
                if (sourceItem != net.minecraft.world.item.Items.AIR) {
                    event.getToolTip().add(Component.literal("Source ingot: ")
                            .append(new ItemStack(sourceItem).getHoverName()).withStyle(ChatFormatting.GRAY));
                }
            } catch (RuntimeException ignored) {
                event.getToolTip().add(Component.literal("Source ingot: " + heatedSource).withStyle(ChatFormatting.GRAY));
            }
        }
        Integer assembledQuality = event.getItemStack().get(ASSEMBLED_QUALITY);
        if (assembledQuality != null) {
            String qualityKey = switch (Math.max(0, Math.min(4, assembledQuality))) {
                case 0 -> "poor";
                case 1 -> "well";
                case 2 -> "expert";
                case 3 -> "perfect";
                default -> "master";
            };
            ChatFormatting color = switch (Math.max(0, Math.min(4, assembledQuality))) {
                case 0 -> ChatFormatting.RED;
                case 1 -> ChatFormatting.YELLOW;
                case 2 -> ChatFormatting.BLUE;
                case 3 -> ChatFormatting.GOLD;
                default -> ChatFormatting.LIGHT_PURPLE;
            };
            event.getToolTip().add(Math.min(1, event.getToolTip().size()),
                    Component.translatable("tooltip.overgeared." + qualityKey).withStyle(color));
        }
        ToolQualityBreakdown breakdown = event.getItemStack().get(TOOL_QUALITY_BREAKDOWN);
        if (breakdown != null && breakdown.hasAnyQuality()) {
            event.getToolTip().add(Component.translatable("tooltip.tinkers_overgeared.quality_breakdown").withStyle(ChatFormatting.GRAY));
            for (int i = 0; i < breakdown.parts().size(); i++) {
                ToolQualityBreakdown.Part part = breakdown.parts().get(i);
                String partQuality = part.hasQuality()
                        ? Component.translatable("tooltip.overgeared." + switch (part.quality()) {
                            case 0 -> "poor"; case 1 -> "well"; case 2 -> "expert"; case 3 -> "perfect"; default -> "master";
                        }).getString()
                        : Component.translatable("tooltip.tinkers_overgeared.no_quality").getString();
                String polish = part.isUnpolished()
                        ? Component.translatable("tooltip.tinkers_overgeared.unpolished").getString()
                        : part.isPolished() ? Component.translatable("tooltip.tinkers_overgeared.polished").getString() : "";
                String partName = partDisplayName(part.itemId());
                event.getToolTip().add(Component.translatable("tooltip.tinkers_overgeared.quality_part",
                        i + 1, partName, part.materialId().isBlank() ? "?" : part.materialId(), partQuality, polish)
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
            event.getToolTip().add(Component.translatable("tooltip.tinkers_overgeared.quality_average",
                    String.format(java.util.Locale.ROOT, "%.2f", breakdown.average())).withStyle(ChatFormatting.GRAY));
            if (breakdown.unpolishedPenalty()) {
                event.getToolTip().add(Component.translatable("tooltip.tinkers_overgeared.quality_penalty").withStyle(ChatFormatting.RED));
            }
            String finalQuality = breakdown.finalTier() < 0 ? "?" : Component.translatable("tooltip.overgeared." + switch (breakdown.finalTier()) {
                case 0 -> "poor"; case 1 -> "well"; case 2 -> "expert"; case 3 -> "perfect"; default -> "master";
            }).getString();
            event.getToolTip().add(Component.translatable("tooltip.tinkers_overgeared.quality_final", finalQuality)
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    private static String partDisplayName(String itemId) {
        try {
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(itemId));
            return item == net.minecraft.world.item.Items.AIR ? itemId : new ItemStack(item).getHoverName().getString();
        } catch (RuntimeException ignored) {
            return itemId.isBlank() ? "?" : itemId;
        }
    }

    @SuppressWarnings("unchecked")
    public static boolean setAssembledCreators(ItemStack result, ITinkerStationContainer station, int partCount) {
        var rawType = net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE.get(
                ResourceLocation.fromNamespaceAndPath("overgeared", "creator"));
        if (rawType == null) return false;
        DataComponentType<String> creatorType = (DataComponentType<String>) rawType;
        LinkedHashSet<String> creators = new LinkedHashSet<>();
        for (int i = 0; i < Math.min(partCount, station.getInputCount()); i++) {
            String creator = station.getInput(i).get(creatorType);
            if (creator != null && !creator.isBlank()) creators.add(creator);
        }
        if (creators.isEmpty()) return false;
        result.set(creatorType, String.join(", ", creators));
        return true;
    }
}

package dev.etrnlnight1.tinkersovergeared.heat;

import dev.etrnlnight1.tinkersovergeared.TinkersOvergeared;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import slimeknights.tconstruct.smeltery.block.FaucetBlock;
import slimeknights.tconstruct.smeltery.block.entity.CastingBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.component.DrainBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.controller.AlloyerBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.controller.HeatingStructureBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.controller.MelterBlockEntity;

/** Per-fluid last successful melt, scoped to one controller. Never modify the fluid stack. */
public final class CastingTemperature {
    private static final String MELTS = "tinkers_overgeared:melts";
    private static final String POUR = "tinkers_overgeared:pour_temperature";

    private CastingTemperature() {}

    public static void record(BlockEntity controller, FluidStack output, int temperature) {
        if (temperature <= 0 || output.isEmpty()) return;
        var data = controller.getPersistentData();
        var melts = data.getCompound(MELTS);
        melts.putInt(BuiltInRegistries.FLUID.getKey(output.getFluid()).toString(), temperature);
        data.put(MELTS, melts);
        controller.setChanged();
    }

    public static void pour(BlockEntity faucet, FluidStack fluid) {
        var level = faucet.getLevel();
        if (level == null || level.isClientSide || fluid.isEmpty()
                || !(level.getBlockEntity(faucet.getBlockPos().below()) instanceof CastingBlockEntity table)) return;
        var data = table.getPersistentData();
        if (data.contains(POUR)) return;
        var input = faucet.getBlockPos().relative(faucet.getBlockState().getValue(FaucetBlock.FACING).getOpposite());
        if (!level.hasChunkAt(input)) return;
        var source = level.getBlockEntity(input);
        if (source instanceof DrainBlockEntity drain) {
            var master = drain.getMasterPos();
            if (master == null || !level.hasChunkAt(master)) return;
            source = level.getBlockEntity(master);
        }
        if (source == null) return;
        String id = BuiltInRegistries.FLUID.getKey(fluid.getFluid()).toString();
        int temperature = source.getPersistentData().getCompound(MELTS).getInt(id);
        // An alloy or imported fluid may have no individual melt record.
        if (temperature <= 0) {
            var fuel = switch (source) {
                case HeatingStructureBlockEntity structure -> structure.getFuelModule();
                case MelterBlockEntity melter -> melter.getFuelModule();
                case AlloyerBlockEntity alloyer -> alloyer.getFuelModule();
                default -> null;
            };
            if (fuel != null && fuel.hasFuel()) temperature = fuel.getTemperature();
        }
        if (temperature > 0) {
            data.putInt(POUR, temperature);
            table.setChanged();
        }
    }

    public static void reset(BlockEntity table) {
        table.getPersistentData().remove(POUR);
    }

    public static ItemStack apply(ItemStack result, ItemStack cold, BlockEntity table, BlockState source) {
        if (table.getLevel() != null && !table.getLevel().isClientSide) {
            int temperature = table.getPersistentData().getInt(POUR);
            int melting = temperature > 0 && HeatSettings.materialCooling()
                    ? MaterialCooling.meltingPoint(table.getLevel(), cold) : 0;
            int cost = result.has(TinkersOvergeared.HEATED_SOURCE_ITEM) ? 1 : MaterialCooling.cost(cold);
            result.set(TinkersOvergeared.COOLING_DURATION, HeatSettings.duration(
                    temperature, melting, cost, HeatSettings.multiplier(source)));
        }
        return result;
    }
}

package dev.etrnlnight1.tinkersovergeared.mixin;

import dev.etrnlnight1.tinkersovergeared.tank.ConnectedTank;
import dev.etrnlnight1.tinkersovergeared.tank.TankShape;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import slimeknights.mantle.item.BlockTooltipItem;
import slimeknights.tconstruct.smeltery.block.entity.component.TankBlockEntity;
import slimeknights.tconstruct.smeltery.item.TankItem;

import java.util.ArrayList;

/** Keep all placements in one NeoForge item-use transaction, including inventory rollback. */
@Mixin(TankItem.class)
abstract class FuelTankItemMixin extends BlockTooltipItem {
    protected FuelTankItemMixin(Block block, Properties properties) { super(block, properties); }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        InteractionResult result = super.place(context);
        if (result.consumesAction() && context.getPlayer() instanceof ServerPlayer player
                && !(player instanceof FakePlayer) && player.getAbilities().mayBuild && !player.isShiftKeyDown()
                && context.getClickedFace().getAxis().isVertical() && !context.replacingClickedOnBlock()
                && !context.getItemInHand().isEmpty()) {
            tinkersOvergeared$finishLayer(context, player);
        }
        return result;
    }

    @Unique
    private void tinkersOvergeared$finishLayer(BlockPlaceContext context, ServerPlayer player) {
        var level = context.getLevel();
        var direction = context.getClickedFace();
        var placed = context.getClickedPos();
        var support = placed.relative(direction.getOpposite());
        if (!(level.getBlockEntity(support) instanceof TankBlockEntity base)
                || !base.getBlockState().is(getBlock())
                || !(base.getFluidHandler(null) instanceof ConnectedTank storage)) return;

        TankShape shape = ConnectedTank.shapeOf(base);
        if (shape.area() == 1 || shape.height() >= TankShape.MAX_HEIGHT || !shape.outside(direction)) return;
        var first = placed.offset(-shape.x(), 0, -shape.z());
        var last = first.offset(shape.width() - 1, 0, shape.depth() - 1);
        var held = context.getItemInHand();
        var extras = new ArrayList<BlockPlaceContext>(shape.area() - 1);
        var fluid = storage.getFluidInTank(0);

        // The clicked block is already in the world and paid for. Validate the entire
        // remaining footprint before spending any more of the player's held stack.
        for (var cursor : BlockPos.betweenClosed(first, last)) {
            var pos = cursor.immutable();
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos.relative(direction.getOpposite())).is(getBlock()))
                return;
            if (level.getBlockState(pos).is(getBlock())) {
                if (!(level.getBlockEntity(pos) instanceof TankBlockEntity existing)
                        || !(existing.getFluidHandler(null) instanceof ConnectedTank tank)) return;
                var contents = tank.getFluidInTank(0);
                if (!contents.isEmpty()) {
                    if (!fluid.isEmpty() && !FluidStack.isSameFluidSameComponents(fluid, contents)) return;
                    fluid = contents;
                }
                continue;
            }
            if (pos.equals(placed) || !level.mayInteract(player, pos) || !player.mayUseItemAt(pos, direction, held))
                return;
            var extra = BlockPlaceContext.at(context, pos, direction);
            if (!extra.replacingClickedOnBlock() || getPlacementState(extra) == null) return;
            extras.add(extra);
        }
        if (!player.getAbilities().instabuild && held.getCount() < extras.size()) return;
        for (var extra : extras) {
            // A neighbor update could have occupied the cell since the preflight.
            if (held.isEmpty() || !level.getBlockState(extra.getClickedPos()).canBeReplaced(extra)) break;
            if (!super.place(extra).consumesAction()) break;
        }
    }
}

package dev.etrnlnight1.tinkersovergeared.tank;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import slimeknights.tconstruct.smeltery.TinkerSmeltery;
import slimeknights.tconstruct.smeltery.block.component.SearedTankBlock.TankType;
import slimeknights.tconstruct.smeltery.block.entity.component.TankBlockEntity;

import java.util.List;

/**
 * Stable capability per block. The native Tinkers tanks remain the only fluid storage,
 * so ordinary block drops, chunk saves and removal never need a second copy of the fluid.
 */
public final class ConnectedTank implements IFluidHandler {
    final TankBlockEntity tile;
    private final Group single;
    private Group group;
    private volatile TankShape shape = TankShape.SINGLE;

    public ConnectedTank(TankBlockEntity tile) {
        this.tile = tile;
        this.single = this.group = new Group(List.of(this), 1);
    }

    public static boolean supported(TankBlockEntity tile) {
        return isFuelTank(tile.getBlockState().getBlock());
    }

    static boolean isFuelTank(Block block) {
        return block == TinkerSmeltery.searedTank.get(TankType.FUEL_TANK)
                || block == TinkerSmeltery.scorchedTank.get(TankType.FUEL_TANK);
    }

    public static TankShape shapeOf(TankBlockEntity tile) {
        return tile.getFluidHandler(null) instanceof ConnectedTank tank ? tank.shape : TankShape.SINGLE;
    }

    public BlockPos origin() {
        if (group == single && !client()) return tile.getBlockPos();
        return shape.origin(tile.getBlockPos());
    }

    public void clientShape(TankShape next) {
        if (!shape.equals(next) && tile.getLevel() != null && tile.getLevel().isClientSide) {
            shape = next;
            tile.requestModelDataUpdate();
            var state = tile.getBlockState();
            tile.getLevel().sendBlockUpdated(tile.getBlockPos(), state, state, 8);
        }
    }

    void join(Group next, TankShape layout) {
        group = next.members.size() == 1 ? single : next;
        if (!shape.equals(layout)) {
            shape = layout;
            var state = tile.getBlockState();
            tile.getLevel().sendBlockUpdated(tile.getBlockPos(), state, state, 2);
        }
    }

    public void detach() {
        if (group != single) {
            for (ConnectedTank member : group.members) member.group = member.single;
        }
        TankConnections.schedule(tile);
    }

    public void changedExternally() {
        if (!group.writing) detach();
    }

    private boolean client() {
        Level level = tile.getLevel();
        return level != null && level.isClientSide;
    }

    public int signal() {
        int capacity = getTankCapacity(0);
        int amount = getFluidInTank(0).getAmount();
        return amount == 0 || capacity == 0 ? 0 : 1 + (14 * amount / capacity);
    }

    // The client receives each physical share from Tinkers. Only menus and interaction
    // previews need the total. Never request a chunk merely to answer a capability query.
    private FluidStack clientContents() {
        Level level = tile.getLevel();
        BlockPos min = origin();
        FluidStack result = FluidStack.EMPTY;
        for (BlockPos pos : BlockPos.betweenClosed(min, min.offset(shape.width()-1, shape.height()-1, shape.depth()-1))) {
            if (level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof TankBlockEntity part
                    && part.getBlockState().is(tile.getBlockState().getBlock())) {
                FluidStack local = part.getTank().getFluid();
                if (local.isEmpty()) continue;
                if (result.isEmpty()) result = local.copy();
                else if (FluidStack.isSameFluidSameComponents(result, local)) result.grow(local.getAmount());
            }
        }
        return result;
    }

    @Override public int getTanks() { return 1; }

    @Override public FluidStack getFluidInTank(int index) {
        if (index != 0 || tile.isRemoved()) return FluidStack.EMPTY;
        if (client() && shape.size() > 1) return clientContents();
        if (group == single) return tile.getTank().getFluid().copy();
        return group.contents();
    }

    @Override public int getTankCapacity(int index) {
        if (index != 0 || tile.isRemoved()) return 0;
        return (client() ? shape.size() : group.members.size()) * tile.getTank().getCapacity();
    }

    @Override public boolean isFluidValid(int index, FluidStack stack) {
        return index == 0 && !tile.isRemoved() && tile.getTank().isFluidValid(stack);
    }

    @Override public int fill(FluidStack resource, FluidAction action) {
        if (resource.isEmpty() || !isFluidValid(0, resource) || group.writing) return 0;
        FluidStack current = getFluidInTank(0);
        if (current.isEmpty() && !client() && group.members.size() > 1) {
            for (var part : group.members) {
                if (!part.tile.getTank().isEmpty()) {
                    detach();
                    return 0;
                }
            }
        }
        if (!current.isEmpty() && !FluidStack.isSameFluidSameComponents(current, resource)) return 0;
        int amount = Math.min(resource.getAmount(), getTankCapacity(0) - current.getAmount());
        if (amount <= 0) return 0;
        if (action.execute() && !client()) group.store(resource, current.getAmount() + amount);
        return amount;
    }

    @Override public FluidStack drain(FluidStack resource, FluidAction action) {
        if (resource.isEmpty()) return FluidStack.EMPTY;
        return extract(resource, resource.getAmount(), action);
    }

    @Override public FluidStack drain(int maxDrain, FluidAction action) {
        return extract(FluidStack.EMPTY, maxDrain, action);
    }

    private FluidStack extract(FluidStack filter, int max, FluidAction action) {
        if (group.writing || max <= 0) return FluidStack.EMPTY;
        FluidStack current = getFluidInTank(0);
        if (current.isEmpty() || (!filter.isEmpty() && !FluidStack.isSameFluidSameComponents(current, filter)))
            return FluidStack.EMPTY;
        int amount = Math.min(max, current.getAmount());
        if (action.execute() && !client()) {
            group.store(current, current.getAmount() - amount);
            if (current.getAmount() == amount) TankConnections.schedule(tile);
        }
        return current.copyWithAmount(amount);
    }

    /** Members are in Y, Z, X order. One level is always completed before starting another. */
    static final class Group {
        final List<ConnectedTank> members;
        final int area;
        boolean writing;

        Group(List<ConnectedTank> members, int area) {
            this.members = members;
            this.area = area;
        }

        FluidStack contents() {
            FluidStack first = FluidStack.EMPTY;
            int amount = 0;
            for (var part : members) {
                FluidStack stack = part.tile.getTank().getFluid();
                if (stack.isEmpty()) continue;
                if (first.isEmpty()) first = stack;
                else if (!FluidStack.isSameFluidSameComponents(first, stack)) {
                    // An external mod bypassed the capability. Refuse writes until regrouped.
                    return FluidStack.EMPTY;
                }
                amount += stack.getAmount();
            }
            return first.copyWithAmount(amount);
        }

        void store(FluidStack fluid, int total) {
            int capacity = members.getFirst().tile.getTank().getCapacity();
            var changed = new java.util.ArrayList<TankBlockEntity>();
            writing = true;
            try {
                for (int i = 0; i < members.size(); i++) {
                    var part = members.get(i).tile;
                    int layer = Math.clamp(total - (i / area) * area * capacity, 0, area * capacity);
                    int share = layer / area + (i % area < layer % area ? 1 : 0);
                    if (share == part.getTank().getFluidAmount()) continue;
                    part.getTank().setFluid(share == 0 ? FluidStack.EMPTY : fluid.copyWithAmount(share));
                    changed.add(part);
                }
                // Notify only after every share has been committed. Comparator and pipe
                // callbacks can synchronously query the same capability from another face.
                for (var part : changed) part.getTank().onContentsChanged();
                updateComparators(total);
            } finally {
                writing = false;
            }
        }

        void updateComparators(int total) {
            int capacity = members.size() * members.getFirst().tile.getTank().getCapacity();
            int signal = total == 0 ? 0 : 1 + (14 * total / capacity);
            for (var member : members) {
                var tile = member.tile;
                // Members on other floors can change output even when their local share stays the same.
                if (!tile.isRemoved() && tile.getLastStrength() != signal) {
                    tile.setLastStrength(signal);
                    tile.getLevel().updateNeighbourForOutputSignal(tile.getBlockPos(), tile.getBlockState().getBlock());
                }
            }
        }
    }
}

package dev.etrnlnight1.tinkersovergeared.tank;

import dev.etrnlnight1.tinkersovergeared.TinkersOvergeared;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import slimeknights.tconstruct.smeltery.block.entity.component.TankBlockEntity;
import slimeknights.tconstruct.smeltery.item.TankItem;

import java.util.*;

/** Rebuild only after a placement, removal, chunk transition or externally changed tank. */
@EventBusSubscriber(modid = TinkersOvergeared.MOD_ID)
public final class TankConnections {
    private static final Map<ServerLevel, Set<BlockPos>> PENDING = new WeakHashMap<>();

    private TankConnections() {}

    // Mantle also recognizes a held tank as a fluid container, even when both tanks
    // are empty. Let the block item handle this click on both client and server.
    @SubscribeEvent
    public static void placeTank(PlayerInteractEvent.RightClickBlock event) {
        if (event.getItemStack().getItem() instanceof TankItem item && ConnectedTank.isFuelTank(item.getBlock())
                && ConnectedTank.isFuelTank(event.getLevel().getBlockState(event.getPos()).getBlock())) {
            event.setUseBlock(TriState.FALSE);
        }
    }

    @SubscribeEvent
    public static void inspect(PlayerInteractEvent.RightClickBlock event) {
        var player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || !player.isShiftKeyDown()
                || !player.getMainHandItem().isEmpty() || !(event.getLevel() instanceof ServerLevel level)) return;
        var tank = at(level, event.getPos());
        if (tank == null) return;
        var stack = tank.getFluidInTank(0);
        Component name = stack.isEmpty() ? Component.translatable("tank.tinkers_overgeared.empty") : stack.getHoverName();
        player.displayClientMessage(Component.translatable("tank.tinkers_overgeared.contents", name,
                stack.getAmount(), tank.getTankCapacity(0)), true);
    }

    public static void schedule(TankBlockEntity tile) {
        if (tile.getLevel() instanceof ServerLevel level) {
            PENDING.computeIfAbsent(level, key -> new HashSet<>()).add(tile.getBlockPos().immutable());
        }
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Set<BlockPos> dirty = PENDING.remove(level);
        if (dirty == null) return;
        Set<BlockPos> visited = new HashSet<>();
        for (var pos : dirty) {
            rebuild(level, pos, visited);
            for (Direction direction : Direction.values()) rebuild(level, pos.relative(direction), visited);
        }
    }

    private static ConnectedTank at(ServerLevel level, BlockPos pos) {
        if (level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof TankBlockEntity tile
                && !tile.isRemoved() && tile.getFluidHandler(null) instanceof ConnectedTank tank) return tank;
        return null;
    }

    private static void rebuild(ServerLevel level, BlockPos start, Set<BlockPos> visited) {
        if (visited.contains(start)) return;
        var first = at(level, start);
        if (first == null) return;
        var type = first.tile.getBlockState().getBlock();
        var open = new ArrayDeque<BlockPos>();
        var remaining = new TreeMap<BlockPos, ConnectedTank>(); // Y, Z, X
        open.add(start);
        visited.add(start);
        remaining.put(start, first);
        while (!open.isEmpty()) {
            BlockPos pos = open.removeFirst();
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (visited.contains(next)) continue;
                var part = at(level, next);
                if (part == null || !part.tile.getBlockState().is(type)) continue;
                remaining.put(next, part);
                visited.add(next);
                open.add(next);
            }
        }
        while (!remaining.isEmpty()) new Rectangle(remaining).form();
    }

    // An unfinished row or a bend in a controller wall leaves the other rectangles usable.
    // Grow a complete X row, then full Z rows, then full floors.
    private static final class Rectangle {
        private final Map<BlockPos, ConnectedTank> remaining;
        private final BlockPos base;
        private final List<ConnectedTank> members = new ArrayList<>();
        private FluidStack fluid = FluidStack.EMPTY;

        Rectangle(TreeMap<BlockPos, ConnectedTank> remaining) {
            this.remaining = remaining;
            base = remaining.firstKey();
        }

        private boolean add(int x, int y, int z, int columns, int rows) {
            var next = new ArrayList<ConnectedTank>();
            var candidate = fluid;
            for (var pos : BlockPos.betweenClosed(base.offset(x, y, z),
                    base.offset(x + columns - 1, y, z + rows - 1))) {
                var tank = remaining.get(pos);
                if (tank == null) return false;
                FluidStack stack = tank.tile.getTank().getFluid();
                if (!stack.isEmpty()) {
                    if (!candidate.isEmpty() && !FluidStack.isSameFluidSameComponents(candidate, stack)) return false;
                    candidate = stack;
                }
                next.add(tank);
            }
            fluid = candidate;
            for (var part : next) remaining.remove(part.tile.getBlockPos());
            members.addAll(next);
            return true;
        }

        void form() {
            int w = 0, h = 1, d = 1;
            while (w < TankShape.MAX_SIDE && add(w, 0, 0, 1, 1)) w++;
            while (d < TankShape.MAX_SIDE && add(0, 0, d, w, 1)) d++;
            while (h < TankShape.MAX_HEIGHT && add(0, h, 0, w, d)) h++;
            var group = new ConnectedTank.Group(members, w * d);
            for (var tank : members) {
                var p = tank.tile.getBlockPos().subtract(base);
                tank.join(group, new TankShape(w, h, d, p.getX(), p.getY(), p.getZ()));
            }
            if (members.size() > 1 && !fluid.isEmpty()) {
                var contents = group.contents();
                group.store(contents, contents.getAmount());
            } else {
                group.updateComparators(fluid.getAmount());
            }
        }
    }
}

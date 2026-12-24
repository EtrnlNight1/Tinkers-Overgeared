package dev.etrnlnight1.tinkersovergeared.test;

import dev.etrnlnight1.tinkersovergeared.tank.ConnectedTank;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import slimeknights.tconstruct.smeltery.TinkerSmeltery;
import slimeknights.tconstruct.smeltery.item.TankItem;
import slimeknights.tconstruct.smeltery.block.component.SearedTankBlock.TankType;
import slimeknights.tconstruct.smeltery.block.entity.component.TankBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.controller.HeatingStructureBlockEntity;

import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.*;

/** Opt-in integrated client check, run with gradlew runClient -PtankSmoke. Uses only its own fresh world. */
@EventBusSubscriber(modid = "tinkers_overgeared", value = Dist.CLIENT)
public final class TankSmoke {
    static final String WORLD = "Tank test " + System.currentTimeMillis();
    static boolean opened;
    static int tick;
    static final BlockPos A = new BlockPos(0, 80, 0);
    static final BlockPos B = A.east(5);
    static final BlockPos C = A.west(10);
    static final BlockPos D = A.east(14);
    static final BlockPos E = A.north(10);
    static volatile boolean failed;
    static ItemStack dropped;
    static boolean reload;

    static void check(boolean value, String name) {
        System.out.println("TANKCHECK " + (value ? "PASS " : "FAIL ") + name);
        if (!value) failed = true;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("tinkers_overgeared.tankSmoke")) return;
        var mc = Minecraft.getInstance();
        if (!opened && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
            opened = true;
            mc.options.pauseOnLostFocus = false;
            var settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                    new GameRules(), WorldDataConfiguration.DEFAULT);
            System.out.println("TANKCHECK creating " + WORLD);
            mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(1L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions(), mc.screen);
            return;
        }
        if (reload && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
            reload = false;
            mc.createWorldOpenFlows().openWorld(WORLD, mc::stop);
            return;
        }
        var server = mc.getSingleplayerServer();
        if (!opened || server == null || mc.player == null || mc.level == null || mc.screen != null
                || !server.getWorldData().getLevelName().equals(WORLD)) return;
        mc.options.hideGui = true;
        int t = ++tick;
        if (t == 1 || t == 40 || t == 95 || t == 165 || t == 235 || t == 300 || t == 380) {
            var id = mc.player.getUUID();
            server.execute(() -> {
                try { test(server.overworld(), server.getPlayerList().getPlayer(id), t); }
                catch (Throwable ex) { ex.printStackTrace(); check(false, ex.toString()); }
            });
        }
        if (t == 130 || t == 210 || t == 285 || t == 415) {
            var tile = (TankBlockEntity)mc.level.getBlockEntity(A);
            check(tile != null && ConnectedTank.shapeOf(tile).size() == 18, "client 2x3x3 received");
            Screenshot.grab(mc.gameDirectory, "tanks-" + t + ".png", mc.getMainRenderTarget(),
                    line -> System.out.println("TANKCHECK " + line.getString()));
        }
        if (t == 330 && Boolean.getBoolean("tinkers_overgeared.tankReload")) {
            reload = true;
            mc.level.disconnect();
            mc.disconnect(new TitleScreen());
            mc.setScreen(new TitleScreen());
        }
        if (t == 450 || t == 330 && !Boolean.getBoolean("tinkers_overgeared.tankReload")) {
            System.out.println("TANKCHECK RESULT " + (failed ? "FAIL" : "PASS"));
            mc.stop();
        }
    }

    static void box(ServerLevel level, BlockPos base, int w, int h, int d, Block type) {
        for (var p : BlockPos.betweenClosed(base, base.offset(w-1, h-1, d-1)))
            level.setBlockAndUpdate(p, type.defaultBlockState());
    }

    static IFluidHandler fluid(Level level, BlockPos pos) {
        return level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP);
    }

    static int local(Level level, BlockPos pos) {
        return ((TankBlockEntity)level.getBlockEntity(pos)).getTank().getFluidAmount();
    }

    static void wall(ServerLevel level, BlockPos p, boolean foundry, Block tank) {
        Block brick = foundry ? TinkerSmeltery.scorchedBricks.get() : TinkerSmeltery.searedBricks.get();
        Block controller = foundry ? TinkerSmeltery.foundryController.get() : TinkerSmeltery.smelteryController.get();
        for (int x=-2; x<=2; x++) for (int z=0; z<=4; z++) for (int y=-1; y<=1; y++) {
            if (y < 0 || Math.abs(x)==2 || z==0 || z==4)
                level.setBlockAndUpdate(p.offset(x, y, z), brick.defaultBlockState());
        }
        box(level, p.offset(-1,0,4), 3,2,1,tank);
        level.setBlockAndUpdate(p, controller.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    static FluidStack lava(int amount) { return new FluidStack(Fluids.LAVA, amount); }

    // Isolate placement fixtures beneath the demonstration platform in this test world.
    static BlockPos floor(int i) {
        return new BlockPos(-10 + i % 5 * 5, 56, -10 + i / 5 * 5);
    }

    static void setupPlacement(ServerLevel level, Block seared, Block scorched) {
        for (int i = 0; i < 12; i++) {
            box(level, floor(i), i == 2 ? 2 : 3, 1, 3, i == 2 ? scorched : seared);
        }
        box(level, floor(1).above(), 1, 1, 1, seared);
        box(level, floor(2).above(), 1, 1, 2, scorched);
        box(level, floor(5).offset(2, 1, 2), 1, 1, 1, Blocks.STONE);
        box(level, floor(9).offset(2, 1, 2), 1, 1, 1, scorched);
        fluid(level, floor(10)).fill(lava(1000), EXECUTE);
        box(level, floor(12), 1, 1, 1, seared);
        box(level, floor(13), 1, 1, 3, scorched);
    }

    static int covered(ServerLevel level, BlockPos start, Block block) {
        int count = 0;
        for (var pos : BlockPos.betweenClosed(start, start.offset(2, 0, 2)))
            if (level.getBlockState(pos).is(block)) count++;
        return count;
    }

    static int place(ServerLevel level, ServerPlayer player, BlockPos support, Direction face, Block block, int count) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(block, count));
        rightClick(level, player, support, face);
        return count - player.getMainHandItem().getCount();
    }

    static void rightClick(ServerLevel level, ServerPlayer player, BlockPos support, Direction face) {
        var hit = new BlockHitResult(Vec3.atCenterOf(support).relative(face, 0.5), face, support, false);
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    @SubscribeEvent public static void denyFixture(BlockEvent.EntityMultiPlaceEvent event) {
        if (event.getPos().equals(floor(8).above()) && event.getLevel() instanceof ServerLevel level
                && WORLD.equals(level.getServer().getWorldData().getLevelName())) event.setCanceled(true);
    }

    static void testPlacement(ServerLevel level, ServerPlayer player, Block seared, Block scorched) {
        check(place(level, player, floor(0).offset(1,0,1), Direction.UP, seared, 18) == 9
                && covered(level, floor(0).above(), seared) == 9, "3x3 layer costs nine");
        var original = level.getBlockEntity(floor(1).above());
        check(place(level, player, floor(1).offset(2,0,2), Direction.UP, seared, 8) == 8
                && covered(level, floor(1).above(), seared) == 9 && original == level.getBlockEntity(floor(1).above()),
                "3x3 layer missing eight preserves existing block and uses exactly eight");
        check(place(level, player, floor(2).east(), Direction.UP, scorched, 10) == 4
                && covered(level, floor(2).above(), scorched) == 6, "2x3 Scorched layer with two existing costs four");
        player.setShiftKeyDown(true);
        check(place(level, player, floor(3), Direction.UP, seared, 16) == 1
                && covered(level, floor(3).above(), seared) == 1, "sneaking places one");
        player.setShiftKeyDown(false);
        check(place(level, player, floor(4), Direction.UP, seared, 8) == 1
                && covered(level, floor(4).above(), seared) == 1, "short stack places one");
        check(place(level, player, floor(5), Direction.UP, seared, 16) == 1
                && covered(level, floor(5).above(), seared) == 1 && level.getBlockState(floor(5).offset(2,1,2)).is(Blocks.STONE),
                "solid obstruction preserved");
        check(place(level, player, floor(6), Direction.DOWN, seared, 9) == 9
                && covered(level, floor(6).below(), seared) == 9, "underside full layer");
        check(place(level, player, floor(7), Direction.NORTH, seared, 16) == 1
                && level.getBlockState(floor(7).north()).is(seared), "horizontal click places one");
        check(place(level, player, floor(8), Direction.UP, seared, 16) == 0
                && covered(level, floor(8).above(), seared) == 0, "canceled multi-placement restores blocks and inventory");
        check(place(level, player, floor(9), Direction.UP, seared, 16) == 1
                && covered(level, floor(9).above(), seared) == 1 && covered(level, floor(9).above(), scorched) == 1,
                "other tank kind stays intact");
        check(place(level, player, floor(10), Direction.UP, seared, 16) == 9
                && covered(level, floor(10).above(), seared) == 9, "extend a tank containing lava");
        check(place(level, player, floor(12), Direction.UP, seared, 4) == 1
                && level.getBlockState(floor(12).above()).is(seared), "stack on a lone tank without Shift");
        check(place(level, player, floor(13).south(), Direction.UP, scorched, 4) == 3
                && covered(level, floor(13).above(), scorched) == 3, "1x3 layer without Shift");
        player.setGameMode(GameType.CREATIVE);
        check(place(level, player, floor(11), Direction.UP, seared, 1) == 0
                && covered(level, floor(11).above(), seared) == 9, "creative layer costs nothing");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    static void test(ServerLevel level, ServerPlayer player, int t) {
        Block seared = TinkerSmeltery.searedTank.get(TankType.FUEL_TANK);
        Block scorched = TinkerSmeltery.scorchedTank.get(TankType.FUEL_TANK);
        if (t == 1) {
            level.setDayTime(5500);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            box(level,A.offset(-19,-2,-18),43,2,32,Blocks.SMOOTH_STONE);
            setupPlacement(level, seared, scorched);
            box(level,A,2,3,3,seared);
            box(level,B,3,3,3,scorched);
            box(level,E,1,3,1,seared);
            var crossing = new BlockPos(-17,80,-9);
            box(level,crossing,3,1,2,seared);
            box(level,crossing.east(3),1,1,2,scorched);
            var separate = crossing.south(4);
            box(level,separate,2,1,1,seared);
            fluid(level,separate).fill(lava(830),EXECUTE);
            fluid(level,separate.east()).fill(new FluidStack(Fluids.WATER,420),EXECUTE);
            wall(level,C,false,seared);
            wall(level,D,true,scorched);
            for (int x=1;x<=3;x++) for (int z=1;z<=3;z++)
                box(level, E.offset(x*5,0,4-z*4), x,2,z,seared);
            player.setGameMode(GameType.SPECTATOR);
            player.teleportTo(level, 4, 84, -6.4, 0, 26);
            System.out.println("TANKCHECK placed");
        } else if (t == 40) {
            var a = fluid(level,A);
            var crossing = new BlockPos(-17,80,-9);
            check(fluid(level,crossing).getTankCapacity(0)==24000
                    && fluid(level,crossing.east(3)).getTankCapacity(0)==8000,"chunk boundary and separate casing types");
            var separate = crossing.south(4);
            check(fluid(level,separate).getTankCapacity(0)==4000 && local(level,separate)==830
                    && local(level,separate.east())==420,"adjacent incompatible filled tanks");
            fluid(level,separate.east()).drain(420,EXECUTE);
            System.out.println("TANKCHECK " + a + " " + a.getTankCapacity(0));
            int capacity = ((TankBlockEntity)level.getBlockEntity(A)).getTank().getCapacity();
            check(a.getTankCapacity(0)==capacity*18, "aggregate capacity");
            check(a.fill(lava(34567),SIMULATE)==34567 && local(level,A)==0,"simulated fill");
            check(a.fill(lava(34567),EXECUTE)==34567,"fill");
            check(a.fill(new FluidStack(Fluids.WATER,1000),EXECUTE)==0,"mixed fluid rejected");
            var other = fluid(level,A.offset(1,2,2));
            check(other.drain(567,SIMULATE).getAmount()==567 && a.getFluidInTank(0).getAmount()==34567,"simulate drain");
            check(other.drain(lava(567),EXECUTE).getAmount()==567 && a.getFluidInTank(0).getAmount()==34000,"opposite corner drain");
            check(local(level,A)==capacity && local(level,A.above(2))==0
                    && Math.abs(local(level,A.above())-local(level,A.offset(1,1,2)))<=1, "floor order and rounding");
            check(level.getBlockState(A).getAnalogOutputSignal(level,A)==7
                    && level.getBlockState(A.above(2)).getAnalogOutputSignal(level,A.above(2))==7,"shared comparator signal");
            player.setGameMode(GameType.SURVIVAL);
            player.setShiftKeyDown(true);
            NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, A,
                    new BlockHitResult(Vec3.atCenterOf(A), Direction.NORTH, A, false)));
            player.setShiftKeyDown(false);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
            rightClick(level, player, A.above(2), Direction.UP);
            check(player.getMainHandItem().is(Items.LAVA_BUCKET) && a.getFluidInTank(0).getAmount()==33000, "bucket from empty top");
            rightClick(level, player, A, Direction.NORTH);
            check(player.getMainHandItem().is(Items.BUCKET) && a.getFluidInTank(0).getAmount()==34000,"bucket into full lower block");
            testPlacement(level, player, seared, scorched);
            player.setGameMode(GameType.SPECTATOR);
            fluid(level,B).fill(lava(78000),EXECUTE);
            fluid(level,E).fill(lava(9000),EXECUTE);
            fluid(level,E).drain(1500,EXECUTE);
            check(local(level,E.above(2))==0 && local(level,E.above())==3500, "vertical drain from bottom port");
            dropped = Block.getDrops(level.getBlockState(E.above()), level, E.above(),level.getBlockEntity(E.above())).getFirst();
            check(TankItem.getTank(dropped,1).getFluidAmount()==3500,"drop stores only local fluid");
            level.removeBlock(E.above(),false);
            for (int x=1;x<=3;x++) for (int z=1;z<=3;z++)
                check(fluid(level,E.offset(x*5,0,4-z*4)).getTankCapacity(0)==capacity*x*z*2, "footprint "+x+"x"+z);
            for (var base : new BlockPos[]{C,D}) fluid(level,base.south(4)).fill(lava(16000),EXECUTE);
        } else if (t == 95) {
            check(fluid(level, floor(0)).getTankCapacity(0) == 72000
                    && fluid(level, floor(1)).getTankCapacity(0) == 72000
                    && fluid(level, floor(2)).getTankCapacity(0) == 48000, "new layers join existing storage");
            check(fluid(level, floor(10)).getFluidInTank(0).getAmount() == 1000, "layer placement preserves lava");
            var separate = new BlockPos(-17,80,-5);
            check(fluid(level,separate).getTankCapacity(0)==8000 && local(level,separate)==415
                    && local(level,separate.east())==415, "rejoin after emptying incompatible fluid");
            check(fluid(level,E).getTankCapacity(0)==4000 && local(level,E)==4000 && local(level,E.above(2))==0,"split on break");
            level.setBlockAndUpdate(E.above(),seared.defaultBlockState());
            seared.setPlacedBy(level, E.above(), level.getBlockState(E.above()), player, dropped);
            for (var p : new BlockPos[]{C,D}) {
                var tile = (HeatingStructureBlockEntity)level.getBlockEntity(p);
                var module = tile.getFuelModule();
                check(tile.getStructure()!=null,"formed "+tile.getClass().getSimpleName()+" "+tile.getStructureResult());
                var info = module.getFuelInfo();
                check(module.getTanks()==1 && module.getTankCapacity(0)==24000 && module.getFluidInTank(0).getAmount()==16000,
                        "one automation slot");
                check(module.fill(lava(31000),SIMULATE)==8000 && module.drain(24000,SIMULATE).getAmount()==16000
                                && module.drain(lava(24000),SIMULATE).getAmount()==16000,
                        "controller transfer simulation counts a tank once");
                check(info.getTotalAmount()==16000 && info.getCapacity()==24000,
                        "controller totals "+info.getTotalAmount()+" / "+info.getCapacity());
                int heat = module.findFuel(true);
                int after = fluid(level,p.south(4)).getFluidInTank(0).getAmount();
                check(heat>0 && after<16000 && local(level,p.south(4))==4000, "consumed from upper layer heat="+heat+" remaining="+after);
            }
        } else if (t == 165) {
            check(fluid(level,E).getFluidInTank(0).getAmount()==7500,"reconnect and restore item");
            player.teleportTo(level, 3.9, 87.5, 1.5, 180, 90);
        } else if (t == 235) {
            player.teleportTo(level,-2,82.6,-3.5, -32, 24);
        } else if (t == 300) {
            player.teleportTo(level, 0, 83.5, 8, 198, 23);
        } else if (t == 380) {
            check(fluid(level,A).getFluidInTank(0).getAmount()==34000 && fluid(level,A).getTankCapacity(0)==72000,
                    "reloaded seared volume");
            check(fluid(level,B).getFluidInTank(0).getAmount()==78000 && fluid(level,B).getTankCapacity(0)==108000,
                    "reloaded scorched volume");
            check(fluid(level,E).getFluidInTank(0).getAmount()==7500, "reloaded repaired column");
            for (var p : new BlockPos[]{C, D}) {
                var tile = (HeatingStructureBlockEntity)level.getBlockEntity(p);
                check(tile.getStructure()!=null && tile.getFuelModule().getFuelInfo().getTotalAmount()==15950,
                        "reloaded controller " + tile.getClass().getSimpleName());
            }
        }
    }
}

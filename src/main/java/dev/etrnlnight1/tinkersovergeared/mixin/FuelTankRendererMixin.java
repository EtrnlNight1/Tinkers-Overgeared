package dev.etrnlnight1.tinkersovergeared.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.etrnlnight1.tinkersovergeared.tank.ConnectedTank;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import slimeknights.mantle.client.render.FluidCuboid;
import slimeknights.mantle.client.render.FluidRenderer;
import slimeknights.tconstruct.smeltery.block.entity.component.TankBlockEntity;
import slimeknights.tconstruct.smeltery.client.render.TankBlockEntityRenderer;

@Mixin(TankBlockEntityRenderer.class)
abstract class FuelTankRendererMixin {
    @Unique private final FluidCuboid[] tinkersOvergeared$cubes = new FluidCuboid[128];

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void tinkersOvergeared$fluid(BlockEntity tile, float partialTicks, PoseStack pose,
                                          MultiBufferSource buffer, int light, int overlay, CallbackInfo ci) {
        if (!(tile instanceof TankBlockEntity tank)) return;
        var s = ConnectedTank.shapeOf(tank);
        if (s.size() == 1) return;
        ci.cancel();
        var local = tank.getTank();
        local.setRenderOffset(0);
        if (local.isEmpty()) return;
        boolean top = s.outside(Direction.UP) || local.getFluidAmount() < local.getCapacity()
                || !(tile.getLevel().getBlockEntity(tile.getBlockPos().above()) instanceof TankBlockEntity above)
                || above.getTank().isEmpty();
        int key = top ? 64 : 0;
        for (var face : Direction.values()) if (s.outside(face)) key |= 1 << face.ordinal();
        var cube = tinkersOvergeared$cubes[key];
        if (cube == null) {
            var builder = FluidCuboid.builder()
                    .from(s.x() == 0 ? .08f : 0, s.y() == 0 ? .08f : 0, s.z() == 0 ? .08f : 0)
                    .to(s.x() == s.width()-1 ? 15.92f : 16, s.y() == s.height()-1 ? 15.92f : 16,
                            s.z() == s.depth()-1 ? 15.92f : 16);
            if (key == 0) return;
            for (var face : Direction.values())
                if (face == Direction.UP ? top : s.outside(face)) builder.face(face);
            tinkersOvergeared$cubes[key] = cube = builder.build();
        }
        FluidRenderer.renderScaledCuboid(pose, buffer, cube, local.getFluid(), 0, local.getCapacity(), light, false);
    }
}

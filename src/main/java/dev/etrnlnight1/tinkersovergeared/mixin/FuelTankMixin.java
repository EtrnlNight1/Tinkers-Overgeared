package dev.etrnlnight1.tinkersovergeared.mixin;

import dev.etrnlnight1.tinkersovergeared.tank.ConnectedTank;
import dev.etrnlnight1.tinkersovergeared.tank.TankConnections;
import dev.etrnlnight1.tinkersovergeared.tank.TankShape;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.smeltery.block.entity.ITankBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.component.SmelteryComponentBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.component.TankBlockEntity;

@Mixin(TankBlockEntity.class)
abstract class FuelTankMixin extends SmelteryComponentBlockEntity implements ITankBlockEntity {
    @Unique private ConnectedTank tinkersOvergeared$handler;

    protected FuelTankMixin(BlockPos pos, BlockState state) { super(pos, state); }

    @Override public int comparatorStrength() {
        if (tinkersOvergeared$handler == null) return ITankBlockEntity.super.comparatorStrength();
        return tinkersOvergeared$handler.signal();
    }

    @Inject(method = "getFluidHandler", at = @At("HEAD"), cancellable = true)
    private void tinkersOvergeared$fluid(Direction side, CallbackInfoReturnable<IFluidHandler> cir) {
        var tile = (TankBlockEntity) (Object) this;
        if (tinkersOvergeared$handler == null && ConnectedTank.supported(tile))
            tinkersOvergeared$handler = new ConnectedTank(tile);
        if (tinkersOvergeared$handler != null) cir.setReturnValue(tinkersOvergeared$handler);
    }

    @Inject(method = "onLoad", at = @At("TAIL"))
    private void tinkersOvergeared$load(CallbackInfo ci) {
        var tile = (TankBlockEntity) (Object) this;
        if (tile.getFluidHandler(null) instanceof ConnectedTank) TankConnections.schedule(tile);
    }

    @Override public void setRemoved() {
        if (tinkersOvergeared$handler != null) tinkersOvergeared$handler.detach();
        super.setRemoved();
    }

    @Override public void onChunkUnloaded() {
        if (tinkersOvergeared$handler != null) tinkersOvergeared$handler.detach();
        super.onChunkUnloaded();
    }

    @Inject(method = "onTankContentsChanged", at = @At("TAIL"))
    private void tinkersOvergeared$changed(CallbackInfo ci) {
        if (tinkersOvergeared$handler != null) tinkersOvergeared$handler.changedExternally();
    }

    @Inject(method = "saveSynced", at = @At("TAIL"))
    private void tinkersOvergeared$send(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        if (tinkersOvergeared$handler != null) ConnectedTank.shapeOf((TankBlockEntity) (Object) this).write(tag);
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void tinkersOvergeared$receive(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        if (level != null && level.isClientSide
                && ((TankBlockEntity) (Object) this).getFluidHandler(null) instanceof ConnectedTank tank)
            tank.clientShape(TankShape.read(tag));
    }
}

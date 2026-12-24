package dev.etrnlnight1.tinkersovergeared.mixin;

import dev.etrnlnight1.tinkersovergeared.client.ConnectedTankModel;
import dev.etrnlnight1.tinkersovergeared.tank.ConnectedTank;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.smeltery.block.entity.component.TankBlockEntity;

@Mixin(TankBlockEntity.class)
abstract class FuelTankModelMixin {
    @Inject(method = "getModelData", at = @At("RETURN"), cancellable = true)
    private void tinkersOvergeared$layout(CallbackInfoReturnable<ModelData> cir) {
        var shape = ConnectedTank.shapeOf((TankBlockEntity) (Object) this);
        if (shape.size() > 1)
            cir.setReturnValue(cir.getReturnValue().derive().with(ConnectedTankModel.SHAPE, shape).build());
    }
}

package dev.etrnlnight1.tinkersovergeared.mixin;

import dev.etrnlnight1.tinkersovergeared.TinkersOvergeared;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.stirdrem.overgeared.compat.sable.SableCompat;
import net.stirdrem.overgeared.components.ModComponents;
import net.stirdrem.overgeared.config.ServerConfig;
import net.stirdrem.overgeared.heateditem.HeatedItem;
import net.stirdrem.overgeared.util.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Restores the source ingot when compatibility heated ingots quench or time out. */
@Pseudo
@Mixin(value = HeatedItem.class, remap = false)
abstract class OvergearedSourceCoolingMixin {
    // Material parts use Overgeared's own cooldown path. Preserve its normal checks,
    // including eternal heat, and override only the duration of a heated cast.
    @Redirect(method = "hasCooled(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Z)Z",
            at = @At(value = "INVOKE", target = "Ljava/lang/Integer;intValue()I"), remap = false)
    private static int tinkersOvergeared$partTicks(Integer fallback, ItemStack stack, Level level, boolean skip) {
        return stack.getOrDefault(TinkersOvergeared.COOLING_DURATION, fallback);
    }

    @Inject(method = "removeHeat", at = @At("HEAD"), remap = false)
    private static void tinkersOvergeared$clearDuration(ItemStack stack, CallbackInfo ci) {
        stack.remove(TinkersOvergeared.COOLING_DURATION);
    }

    @Inject(method = "setCooledSingle", at = @At("HEAD"), cancellable = true, remap = false)
    private static void tinkers_overgeared$quenchSourceInHand(ItemStack stack, Player player, CallbackInfo ci) {
        Item source = sourceItem(stack);
        if (source == null) return;

        if (stack.getCount() <= 1) {
            ItemStack cooled = cooledStack(stack, source, stack.getCount());
            boolean mainHand = stack == player.getMainHandItem();
            boolean offHand = stack == player.getOffhandItem();
            stack.setCount(0);
            if (mainHand) {
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, cooled);
            } else if (offHand) {
                player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, cooled);
            } else if (!player.getInventory().add(cooled)) {
                player.drop(cooled, false);
            }
        } else {
            ItemStack cooled = cooledStack(stack, source, 1);
            stack.shrink(1);
            if (!player.getInventory().add(cooled)) player.drop(cooled, false);
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH,
                SoundSource.PLAYERS, 0.7f, 1.0f);
        ci.cancel();
    }

    @Inject(method = "tickItemEntity", at = @At("HEAD"), cancellable = true, remap = false)
    private static void tinkers_overgeared$coolDroppedSource(ItemStack stack, Level level, ItemEntity entity,
                                                              CallbackInfo ci) {
        Item source = sourceItem(stack);
        if (source == null || level.isClientSide) return;

        boolean inWater = SableCompat.LOADED
                ? SableCompat.isWater(level, entity.position())
                : level.getBlockState(entity.blockPosition()).is(Blocks.WATER)
                    || level.getBlockState(entity.blockPosition()).is(Blocks.WATER_CAULDRON);
        // A newly cast item does not start its timer while it is sitting on the ground.
        // Once a player/container tick has initialized HEATED_TIME, the timer continues while dropped.
        boolean timerStarted = stack.has(ModComponents.HEATED_TIME.get());
        if (inWater || (timerStarted && hasExpired(stack, level, false))) {
            entity.setItem(cooledStack(stack, source, stack.getCount()));
            level.playSound(null, entity.blockPosition(), SoundEvents.FIRE_EXTINGUISH,
                    SoundSource.BLOCKS, 0.5f, 2.0f);
        }
        ci.cancel();
    }

    @Inject(method = "handleCoolingLivingEntity", at = @At("HEAD"), cancellable = true, remap = false)
    private static void tinkers_overgeared$coolHeldSource(ItemStack stack, Level level, LivingEntity entity,
                                                           CallbackInfo ci) {
        Item source = sourceItem(stack);
        if (source == null) return;
        if (!level.isClientSide && hasExpired(stack, level, false)) {
            ItemStack cooled = cooledStack(stack, source, stack.getCount());
            boolean mainHand = stack == entity.getMainHandItem();
            boolean offHand = stack == entity.getOffhandItem();
            if (mainHand) {
                stack.setCount(0);
                entity.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, cooled);
            } else if (offHand) {
                stack.setCount(0);
                entity.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, cooled);
            } else if (entity instanceof Player player) {
                stack.setCount(0);
                if (!player.getInventory().add(cooled)) player.drop(cooled, false);
            } else {
                net.minecraft.world.entity.EquipmentSlot occupiedSlot = null;
                for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values()) {
                    if (entity.getItemBySlot(slot) == stack) {
                        occupiedSlot = slot;
                        break;
                    }
                }
                if (occupiedSlot != null) {
                    stack.setCount(0);
                    entity.setItemSlot(occupiedSlot, cooled);
                }
            }
        }
        ci.cancel();
    }

    @Inject(method = "handleCoolingContainer(Lnet/minecraft/world/inventory/Slot;Lnet/minecraft/world/level/Level;Z)Z",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void tinkers_overgeared$coolContainerSlot(Slot slot, Level level, boolean skipThrottle,
                                                              CallbackInfoReturnable<Boolean> cir) {
        ItemStack stack = slot.getItem();
        Item source = sourceItem(stack);
        if (source == null) return;
        if (!level.isClientSide && hasExpired(stack, level, skipThrottle)) {
            slot.set(cooledStack(stack, source, stack.getCount()));
            cir.setReturnValue(true);
        } else {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "handleCoolingContainer(Lnet/stirdrem/overgeared/util/items/IItemHandler;ILnet/minecraft/world/level/Level;)Z",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void tinkers_overgeared$coolItemHandler(IItemHandler handler, int index, Level level,
                                                            CallbackInfoReturnable<Boolean> cir) {
        ItemStack stack = handler.getStackInSlot(index);
        Item source = sourceItem(stack);
        if (source == null) return;
        if (!level.isClientSide && hasExpired(stack, level, false)) {
            handler.extractItem(index, stack.getCount(), false);
            handler.insertItem(index, cooledStack(stack, source, stack.getCount()), false);
            cir.setReturnValue(true);
        } else {
            cir.setReturnValue(false);
        }
    }

    private static Item sourceItem(ItemStack stack) {
        String sourceId = stack.get(TinkersOvergeared.HEATED_SOURCE_ITEM);
        if (sourceId == null) return null;
        ResourceLocation id = ResourceLocation.tryParse(sourceId);
        if (id == null) return null;
        Item item = BuiltInRegistries.ITEM.get(id);
        return item == net.minecraft.world.item.Items.AIR ? null : item;
    }

    private static ItemStack cooledStack(ItemStack heated, Item source, int count) {
        ItemStack cooled = new ItemStack(source, count);
        cooled.applyComponents(heated.getComponentsPatch());
        cooled.remove(TinkersOvergeared.HEATED_SOURCE_ITEM);
        cooled.remove(TinkersOvergeared.COOLING_DURATION);
        cooled.remove(ModComponents.HEATED_COMPONENT.get());
        cooled.remove(ModComponents.HEATED_TIME.get());
        return cooled;
    }

    private static boolean hasExpired(ItemStack stack, Level level, boolean skipThrottle) {
        if (stack.isEmpty() || (!skipThrottle && level.getGameTime() % 10 != 0)) return false;
        long now = level.getGameTime();
        Long heatedSince = stack.get(ModComponents.HEATED_TIME.get());
        if (heatedSince == null) {
            stack.set(ModComponents.HEATED_TIME.get(), now);
            return false;
        }
        return now - heatedSince >= stack.getOrDefault(TinkersOvergeared.COOLING_DURATION,
                ServerConfig.HEATED_ITEM_COOLDOWN_TICKS.get());
    }
}

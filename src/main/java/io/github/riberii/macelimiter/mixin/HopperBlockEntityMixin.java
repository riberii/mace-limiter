package io.github.riberii.macelimiter.mixin;

import io.github.riberii.macelimiter.MaceSanitizer;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(HopperBlockEntity.class)
public abstract class HopperBlockEntityMixin {
	@Inject(method = "loadAdditional", at = @At("RETURN"))
	private void maceLimiter$sanitizeLoadedHopper(ValueInput valueInput, CallbackInfo ci) {
		MaceSanitizer.sanitizeContainer((Container)(Object)this);
	}

	@Inject(
		method = "addItem(Lnet/minecraft/world/Container;Lnet/minecraft/world/Container;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/core/Direction;)Lnet/minecraft/world/item/ItemStack;",
		at = @At("HEAD")
	)
	private static void maceLimiter$sanitizeTransferredItem(
		@Nullable Container source, Container destination, ItemStack itemStack, @Nullable Direction direction, CallbackInfoReturnable<ItemStack> cir
	) {
		MaceSanitizer.sanitizeStack(itemStack);
	}

	@Inject(method = "setItem", at = @At("HEAD"))
	private void maceLimiter$sanitizeSetItem(int slot, ItemStack itemStack, CallbackInfo ci) {
		MaceSanitizer.sanitizeStack(itemStack);
	}
}

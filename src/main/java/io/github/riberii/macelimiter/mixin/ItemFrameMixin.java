package io.github.riberii.macelimiter.mixin;

import io.github.riberii.macelimiter.MaceSanitizer;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemFrame.class)
public abstract class ItemFrameMixin {
	@Inject(method = "setItem(Lnet/minecraft/world/item/ItemStack;Z)V", at = @At("HEAD"))
	private void maceLimiter$sanitizeFramedItem(ItemStack itemStack, boolean updateNeighbours, CallbackInfo ci) {
		MaceSanitizer.sanitizeStack(itemStack);
	}

	@Inject(method = "readAdditionalSaveData", at = @At("RETURN"))
	private void maceLimiter$sanitizeLoadedFrame(ValueInput valueInput, CallbackInfo ci) {
		MaceSanitizer.sanitizeStack(((ItemFrame)(Object)this).getItem());
	}
}

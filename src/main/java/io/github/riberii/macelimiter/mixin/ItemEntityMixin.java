package io.github.riberii.macelimiter.mixin;

import io.github.riberii.macelimiter.MaceSanitizer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {
	@Inject(method = "setItem", at = @At("HEAD"))
	private void maceLimiter$sanitizeDroppedItem(ItemStack itemStack, CallbackInfo ci) {
		MaceSanitizer.sanitizeStack(itemStack);
	}

	@Inject(method = "readAdditionalSaveData", at = @At("RETURN"))
	private void maceLimiter$sanitizeLoadedItem(ValueInput valueInput, CallbackInfo ci) {
		MaceSanitizer.sanitizeStack(((ItemEntity)(Object)this).getItem());
	}

	@Inject(method = "playerTouch", at = @At("HEAD"))
	private void maceLimiter$sanitizeOnPickup(Player player, CallbackInfo ci) {
		MaceSanitizer.sanitizeStack(((ItemEntity)(Object)this).getItem());
	}
}

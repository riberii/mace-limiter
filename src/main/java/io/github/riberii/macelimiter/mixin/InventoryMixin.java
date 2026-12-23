package io.github.riberii.macelimiter.mixin;

import io.github.riberii.macelimiter.MaceSanitizer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Inventory.class)
public abstract class InventoryMixin {
	@Inject(method = "setItem", at = @At("HEAD"))
	private void maceLimiter$sanitizeInventorySetItem(int slot, ItemStack stack, CallbackInfo ci) {
		MaceSanitizer.sanitizeStack(stack);
	}

	@Inject(method = "setSelectedSlot", at = @At("RETURN"))
	private void maceLimiter$sanitizeSelectedSlot(int slot, CallbackInfo ci) {
		Inventory self = (Inventory)(Object)this;
		MaceSanitizer.sanitizeStack(self.getSelectedItem());
	}

	@Inject(method = "load", at = @At("RETURN"))
	private void maceLimiter$sanitizeLoadedInventory(ValueInput.TypedInputList<?> typedInputList, CallbackInfo ci) {
		Inventory self = (Inventory)(Object)this;
		MaceSanitizer.sanitizeContainer(self);
	}

	@Inject(method = "dropAll", at = @At("HEAD"))
	private void maceLimiter$sanitizeBeforeDropAll(CallbackInfo ci) {
		Inventory self = (Inventory)(Object)this;
		MaceSanitizer.sanitizeContainer(self);
	}
}

package io.github.riberii.macelimiter.mixin;

import io.github.riberii.macelimiter.MaceSanitizer;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GrindstoneMenu.class)
public abstract class GrindstoneMenuMixin {
	@Shadow
	@Final
	Container repairSlots;

	@Inject(method = "slotsChanged", at = @At("HEAD"))
	private void maceLimiter$sanitizeInputs(Container container, CallbackInfo ci) {
		if (container == this.repairSlots) {
			MaceSanitizer.sanitizeStack(this.repairSlots.getItem(0));
			MaceSanitizer.sanitizeStack(this.repairSlots.getItem(1));
		}
	}

	@Inject(method = "computeResult", at = @At("RETURN"))
	private void maceLimiter$sanitizeResult(ItemStack first, ItemStack second, CallbackInfoReturnable<ItemStack> cir) {
		ItemStack result = cir.getReturnValue();
		if (result != null && !result.isEmpty()) {
			MaceSanitizer.sanitizeStack(result);
		}
	}
}

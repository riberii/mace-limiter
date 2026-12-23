package io.github.riberii.macelimiter.mixin;

import io.github.riberii.macelimiter.MaceSanitizer;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DecoratedPotBlockEntity.class)
public abstract class DecoratedPotBlockEntityMixin {
	@Shadow
	private ItemStack item;

	@Inject(method = "loadAdditional", at = @At("RETURN"))
	private void maceLimiter$sanitizeLoadedPot(ValueInput valueInput, CallbackInfo ci) {
		MaceSanitizer.sanitizeStack(this.item);
	}

	@Inject(method = "applyImplicitComponents", at = @At("RETURN"))
	private void maceLimiter$sanitizePotComponents(DataComponentGetter getter, CallbackInfo ci) {
		MaceSanitizer.sanitizeStack(this.item);
	}

	@Inject(method = "getTheItem", at = @At("RETURN"))
	private void maceLimiter$sanitizePotGet(CallbackInfoReturnable<ItemStack> cir) {
		MaceSanitizer.sanitizeStack(cir.getReturnValue());
	}

	@Inject(method = "setTheItem", at = @At("HEAD"))
	private void maceLimiter$sanitizePotSet(ItemStack stack, CallbackInfo ci) {
		MaceSanitizer.sanitizeStack(stack);
	}
}

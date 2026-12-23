package io.github.riberii.macelimiter.mixin;

import io.github.riberii.macelimiter.MaceSanitizer;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.ShelfBlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ShelfBlockEntity.class)
public abstract class ShelfBlockEntityMixin {
	@Shadow
	@Final
	private NonNullList<ItemStack> items;

	@Inject(method = "loadAdditional", at = @At("RETURN"))
	private void maceLimiter$sanitizeLoadedShelf(ValueInput valueInput, CallbackInfo ci) {
		for (ItemStack stack : this.items) {
			MaceSanitizer.sanitizeStack(stack);
		}
	}

	@Inject(method = "applyImplicitComponents", at = @At("RETURN"))
	private void maceLimiter$sanitizeShelfComponents(DataComponentGetter getter, CallbackInfo ci) {
		for (ItemStack stack : this.items) {
			MaceSanitizer.sanitizeStack(stack);
		}
	}

	@Inject(method = "swapItemNoUpdate", at = @At("HEAD"))
	private void maceLimiter$sanitizeShelfSwapInput(int slot, ItemStack incoming, CallbackInfoReturnable<ItemStack> cir) {
		MaceSanitizer.sanitizeStack(incoming);
	}

	@Inject(method = "swapItemNoUpdate", at = @At("RETURN"))
	private void maceLimiter$sanitizeShelfSwapOutput(int slot, ItemStack incoming, CallbackInfoReturnable<ItemStack> cir) {
		MaceSanitizer.sanitizeStack(cir.getReturnValue());
	}
}

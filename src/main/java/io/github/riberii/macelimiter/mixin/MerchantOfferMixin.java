package io.github.riberii.macelimiter.mixin;

import io.github.riberii.macelimiter.MaceSanitizer;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MerchantOffer.class)
public abstract class MerchantOfferMixin {
	@Shadow
	@Final
	private ItemStack result;

	@Inject(
		method = "<init>(Lnet/minecraft/world/item/trading/ItemCost;Ljava/util/Optional;Lnet/minecraft/world/item/ItemStack;IIZIIFI)V",
		at = @At("RETURN")
	)
	private void maceLimiter$sanitizeOfferResultOnCreate(
		ItemCost baseCostA,
		Optional<ItemCost> costB,
		ItemStack result,
		int uses,
		int maxUses,
		boolean rewardExp,
		int specialPriceDiff,
		int demand,
		float priceMultiplier,
		int xp,
		CallbackInfo ci
	) {
		MaceSanitizer.sanitizeStack(this.result);
	}

	@Inject(method = "getResult", at = @At("HEAD"))
	private void maceLimiter$sanitizeOfferResultOnGet(CallbackInfoReturnable<ItemStack> cir) {
		MaceSanitizer.sanitizeStack(this.result);
	}

	@Inject(method = "assemble", at = @At("RETURN"))
	private void maceLimiter$sanitizeOfferResultOnAssemble(CallbackInfoReturnable<ItemStack> cir) {
		ItemStack out = cir.getReturnValue();
		if (out != null && !out.isEmpty()) {
			MaceSanitizer.sanitizeStack(out);
		}
	}
}

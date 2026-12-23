package io.github.riberii.macelimiter.mixin;

import io.github.riberii.macelimiter.MaceSanitizer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ArmorStand.class)
public abstract class ArmorStandMixin {
	@Inject(method = "readAdditionalSaveData", at = @At("RETURN"))
	private void maceLimiter$sanitizeLoadedStand(ValueInput valueInput, CallbackInfo ci) {
		MaceSanitizer.sanitizeEntityEquipment((LivingEntity)(Object)this);
	}

	@Inject(method = "swapItem", at = @At("HEAD"))
	private void maceLimiter$sanitizeStandSwap(
		Player player, EquipmentSlot slot, ItemStack incoming, InteractionHand hand, CallbackInfoReturnable<Boolean> cir
	) {
		MaceSanitizer.sanitizeStack(incoming);
		MaceSanitizer.sanitizeStack(((LivingEntity)(Object)this).getItemBySlot(slot));
	}
}

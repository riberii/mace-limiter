package io.github.riberii.macelimiter.mixin;

import io.github.riberii.macelimiter.MaceSanitizer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	@Inject(method = "setItemSlot", at = @At("HEAD"))
	private void maceLimiter$sanitizeEquippedItem(EquipmentSlot slot, ItemStack stack, CallbackInfo ci) {
		MaceSanitizer.sanitizeStack(stack);
	}

	@Inject(method = "readAdditionalSaveData", at = @At("RETURN"))
	private void maceLimiter$sanitizeLoadedEquipment(ValueInput valueInput, CallbackInfo ci) {
		MaceSanitizer.sanitizeEntityEquipment((LivingEntity)(Object)this);
	}

	@Inject(method = "dropAllDeathLoot", at = @At("HEAD"))
	private void maceLimiter$sanitizeBeforeDeathDrop(ServerLevel level, DamageSource source, CallbackInfo ci) {
		MaceSanitizer.sanitizeEntityEquipment((LivingEntity)(Object)this);
	}

	@Inject(method = "dropEquipment", at = @At("HEAD"))
	private void maceLimiter$sanitizeBeforeDropEquipment(ServerLevel level, CallbackInfo ci) {
		MaceSanitizer.sanitizeEntityEquipment((LivingEntity)(Object)this);
	}
}

package io.github.riberii.macelimiter.mixin;

import io.github.riberii.macelimiter.MaceSanitizer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Mob.class)
public abstract class MobMixin {
	@Inject(method = "enchantSpawnedWeapon", at = @At("RETURN"))
	private void maceLimiter$sanitizeSpawnedWeapon(
		ServerLevelAccessor level, RandomSource random, DifficultyInstance difficulty, CallbackInfo ci
	) {
		MaceSanitizer.sanitizeStack(((Mob)(Object)this).getItemBySlot(EquipmentSlot.MAINHAND));
	}

	@Inject(method = "equipItemIfPossible", at = @At("HEAD"))
	private void maceLimiter$sanitizeMobPickup(ServerLevel level, ItemStack stack, CallbackInfoReturnable<ItemStack> cir) {
		MaceSanitizer.sanitizeStack(stack);
	}

	@Inject(method = "doHurtTarget", at = @At("HEAD"))
	private void maceLimiter$sanitizeBeforeMobAttack(ServerLevel level, Entity target, CallbackInfoReturnable<Boolean> cir) {
		MaceSanitizer.sanitizeStack(((Mob)(Object)this).getWeaponItem());
		MaceSanitizer.sanitizeStack(((Mob)(Object)this).getMainHandItem());
	}
}

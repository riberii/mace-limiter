package io.github.riberii.macelimiter.mixin;

import io.github.riberii.macelimiter.MaceSanitizer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PlayerMixin {
	@Inject(method = "attack", at = @At("HEAD"))
	private void maceLimiter$sanitizeBeforePlayerAttack(Entity target, CallbackInfo ci) {
		Player self = (Player)(Object)this;
		MaceSanitizer.sanitizeStack(self.getWeaponItem());
		MaceSanitizer.sanitizeStack(self.getMainHandItem());
		MaceSanitizer.sanitizeStack(self.getOffhandItem());
	}
}

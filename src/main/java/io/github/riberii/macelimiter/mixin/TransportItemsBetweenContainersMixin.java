package io.github.riberii.macelimiter.mixin;

import io.github.riberii.macelimiter.MaceSanitizer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.behavior.TransportItemsBetweenContainers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TransportItemsBetweenContainers.class)
public abstract class TransportItemsBetweenContainersMixin {
	@Inject(method = "pickUpItems", at = @At("RETURN"))
	private void maceLimiter$sanitizePickedUp(PathfinderMob mob, Container container, CallbackInfo ci) {
		MaceSanitizer.sanitizeStack(mob.getMainHandItem());
	}

	@Inject(method = "putDownItem", at = @At("HEAD"))
	private void maceLimiter$sanitizeBeforePutDown(PathfinderMob mob, Container container, CallbackInfo ci) {
		MaceSanitizer.sanitizeStack(mob.getMainHandItem());
	}
}

package io.github.riberii.macelimiter.mixin;

import io.github.riberii.macelimiter.MaceSanitizer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.inventory.PlayerEnderChestContainer;
import net.minecraft.world.level.storage.ValueInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEnderChestContainer.class)
public abstract class PlayerEnderChestContainerMixin {
	@Inject(method = "fromSlots", at = @At("RETURN"))
	private void maceLimiter$sanitizeLoadedEnderChest(ValueInput.TypedInputList<?> typedInputList, CallbackInfo ci) {
		MaceSanitizer.sanitizeContainer((Container)(Object)this);
	}

	@Inject(method = "startOpen", at = @At("HEAD"))
	private void maceLimiter$sanitizeOpenedEnderChest(ContainerUser user, CallbackInfo ci) {
		MaceSanitizer.sanitizeContainer((Container)(Object)this);
	}
}

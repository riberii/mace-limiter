package io.github.riberii.macelimiter.mixin;

import io.github.riberii.macelimiter.MaceSanitizer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sanitizes every slot in a menu the moment a player opens it, so even an
 * illegal mace injected into an already-loaded container (e.g. via
 * {@code /give chest[block_entity_data=...]} or {@code /data modify}) is
 * cleaned before it is even sent to the client or clicked.
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
	@Inject(method = "initMenu", at = @At("HEAD"))
	private void maceLimiter$sanitizeOpenedMenu(AbstractContainerMenu menu, CallbackInfo ci) {
		for (Slot slot : menu.slots) {
			ItemStack stack = slot.getItem();
			if (!stack.isEmpty() && MaceSanitizer.sanitizeStack(stack)) {
				slot.setChanged();
			}
		}
		ItemStack carried = menu.getCarried();
		if (!carried.isEmpty()) {
			MaceSanitizer.sanitizeStack(carried);
		}
	}
}

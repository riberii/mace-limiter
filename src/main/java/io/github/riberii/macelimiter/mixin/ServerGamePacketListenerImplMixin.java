package io.github.riberii.macelimiter.mixin;

import com.llamalad7.mixinextras.injector.modifyexpressionvalue.ModifyExpressionValue;
import io.github.riberii.macelimiter.MaceSanitizer;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
	@Shadow
	public ServerPlayer player;

	@ModifyExpressionValue(
		method = "handleSetCreativeModeSlot",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/network/protocol/game/ServerboundSetCreativeModeSlotPacket;itemStack()Lnet/minecraft/world/item/ItemStack;"
		)
	)
	private ItemStack maceLimiter$sanitizeCreativePacket(ItemStack original) {
		MaceSanitizer.sanitizeStack(original);
		return original;
	}

	@Inject(method = "handleContainerClick", at = @At("HEAD"))
	private void maceLimiter$sanitizeBeforeClick(ServerboundContainerClickPacket packet, CallbackInfo ci) {
		int slotIdx = packet.slotNum();
		if (this.player.containerMenu != null) {
			ItemStack carried = this.player.containerMenu.getCarried();
			if (!carried.isEmpty()) {
				MaceSanitizer.sanitizeStack(carried);
			}
			if (this.player.containerMenu.isValidSlotIndex(slotIdx) && slotIdx >= 0) {
				ItemStack slotStack = this.player.containerMenu.getSlot(slotIdx).getItem();
				if (!slotStack.isEmpty()) {
					MaceSanitizer.sanitizeStack(slotStack);
				}
			}
		}
	}

	@Inject(method = "handleContainerClick", at = @At("RETURN"))
	private void maceLimiter$sanitizeAfterClick(ServerboundContainerClickPacket packet, CallbackInfo ci) {
		int slotIdx = packet.slotNum();
		if (this.player.containerMenu != null) {
			ItemStack carried = this.player.containerMenu.getCarried();
			if (!carried.isEmpty()) {
				MaceSanitizer.sanitizeStack(carried);
			}
			if (this.player.containerMenu.isValidSlotIndex(slotIdx) && slotIdx >= 0) {
				ItemStack slotStack = this.player.containerMenu.getSlot(slotIdx).getItem();
				if (!slotStack.isEmpty()) {
					MaceSanitizer.sanitizeStack(slotStack);
				}
			}
		}
	}

	@Inject(method = "handleSetCarriedItem", at = @At("RETURN"))
	private void maceLimiter$sanitizeSelectedHotbarItem(CallbackInfo ci) {
		ItemStack selected = this.player.getInventory().getSelectedItem();
		if (!selected.isEmpty()) {
			MaceSanitizer.sanitizeStack(selected);
		}
	}
}

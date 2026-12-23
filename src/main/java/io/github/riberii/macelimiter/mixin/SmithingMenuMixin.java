package io.github.riberii.macelimiter.mixin;

import io.github.riberii.macelimiter.MaceSanitizer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SmithingMenu.class)
public abstract class SmithingMenuMixin extends ItemCombinerMenu {
	public SmithingMenuMixin(
		@Nullable MenuType<?> menuType,
		int i,
		Inventory inventory,
		ContainerLevelAccess containerLevelAccess,
		ItemCombinerMenuSlotDefinition itemCombinerMenuSlotDefinition
	) {
		super(menuType, i, inventory, containerLevelAccess, itemCombinerMenuSlotDefinition);
	}

	@Inject(method = "createResult", at = @At("HEAD"))
	private void maceLimiter$sanitizeInputs(CallbackInfo ci) {
		MaceSanitizer.sanitizeStack(this.inputSlots.getItem(0));
		MaceSanitizer.sanitizeStack(this.inputSlots.getItem(1));
		MaceSanitizer.sanitizeStack(this.inputSlots.getItem(2));
	}

	@Inject(method = "createResult", at = @At("RETURN"))
	private void maceLimiter$sanitizeOutput(CallbackInfo ci) {
		ItemStack result = this.resultSlots.getItem(0);
		if (!result.isEmpty()) {
			MaceSanitizer.sanitizeStack(result);
		}
	}
}

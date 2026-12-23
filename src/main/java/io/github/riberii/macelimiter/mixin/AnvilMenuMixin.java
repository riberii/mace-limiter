package io.github.riberii.macelimiter.mixin;

import io.github.riberii.macelimiter.MaceSanitizer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin extends ItemCombinerMenu {
	@Shadow
	@Final
	private DataSlot cost;

	public AnvilMenuMixin(
		@Nullable MenuType<?> menuType,
		int i,
		Inventory inventory,
		ContainerLevelAccess containerLevelAccess,
		ItemCombinerMenuSlotDefinition itemCombinerMenuSlotDefinition
	) {
		super(menuType, i, inventory, containerLevelAccess, itemCombinerMenuSlotDefinition);
	}

	@Inject(method = "createResult", at = @At("HEAD"), cancellable = true)
	private void maceLimiter$validateAnvilInputs(CallbackInfo ci) {
		ItemStack left = this.inputSlots.getItem(0);
		if (!left.is(Items.MACE)) {
			return;
		}
		ItemStack right = this.inputSlots.getItem(1);
		if (!maceLimiter$isCombinationAllowed(left, right)) {
			this.resultSlots.setItem(0, ItemStack.EMPTY);
			this.cost.set(0);
			this.broadcastChanges();
			ci.cancel();
		}
	}

	@Inject(method = "createResult", at = @At("RETURN"))
	private void maceLimiter$validateAnvilOutput(CallbackInfo ci) {
		ItemStack result = this.resultSlots.getItem(0);
		if (result.is(Items.MACE) && !MaceSanitizer.isLegalMace(result)) {
			this.resultSlots.setItem(0, ItemStack.EMPTY);
			this.cost.set(0);
			this.broadcastChanges();
		}
	}

	@Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
	private void maceLimiter$guardAnvilPickup(Player player, boolean hasStack, CallbackInfoReturnable<Boolean> cir) {
		ItemStack result = this.resultSlots.getItem(0);
		ItemStack left = this.inputSlots.getItem(0);
		ItemStack right = this.inputSlots.getItem(1);
		if (result.is(Items.MACE) && !MaceSanitizer.isLegalMace(result)) {
			cir.setReturnValue(false);
			return;
		}
		if (left.is(Items.MACE) && !maceLimiter$isCombinationAllowed(left, right)) {
			cir.setReturnValue(false);
		}
	}

	@Unique
	private static boolean maceLimiter$isCombinationAllowed(ItemStack left, ItemStack right) {
		if (left.has(DataComponents.STORED_ENCHANTMENTS)) {
			return false;
		}
		if (!MaceSanitizer.isLegalMace(left)) {
			return false;
		}
		if (right.isEmpty()) {
			// Renaming a legal mace is allowed.
			return true;
		}
		if (left.isValidRepairItem(right)) {
			// Breeze Rod repair of a legal mace is allowed.
			return true;
		}
		if (right.is(Items.MACE)) {
			// Mace + mace: allow only when the combined result is legal
			// (plain+plain, Density I+plain, Wind Burst I+plain).
			if (right.has(DataComponents.STORED_ENCHANTMENTS)) {
				return false;
			}
			ItemEnchantments rightEnchants = right.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
			return MaceSanitizer.canCombineOnAnvil(left, rightEnchants);
		}
		if (right.has(DataComponents.STORED_ENCHANTMENTS)) {
			// Inspect the book's raw STORED_ENCHANTMENTS so mixed books (e.g. Wind Burst I + Unbreaking)
			// and illegal/over-level books are refused even when vanilla would silently skip incompatible entries.
			ItemEnchantments stored = right.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
			return MaceSanitizer.canCombineOnAnvil(left, stored);
		}
		return true;
	}
}

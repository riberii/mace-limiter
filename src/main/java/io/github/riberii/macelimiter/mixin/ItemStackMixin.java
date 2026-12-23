package io.github.riberii.macelimiter.mixin;

import io.github.riberii.macelimiter.MaceSanitizer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.PatchedDataComponentMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
	@Shadow
	@Final
	private @Nullable Item item;

	@Shadow
	@Final
	PatchedDataComponentMap components;

	@Inject(
		method = "<init>(Lnet/minecraft/core/Holder;ILnet/minecraft/core/component/DataComponentPatch;)V",
		at = @At("RETURN")
	)
	private void maceLimiter$sanitizeOnPatchConstruct(
		Holder<Item> holder, int count, DataComponentPatch patch, CallbackInfo ci
	) {
		MaceSanitizer.sanitizeStack((ItemStack)(Object)this);
	}

	@SuppressWarnings("unchecked")
	@Inject(
		method = "set(Lnet/minecraft/core/component/DataComponentType;Ljava/lang/Object;)Ljava/lang/Object;",
		at = @At("HEAD"),
		cancellable = true
	)
	private <T> void maceLimiter$sanitizeOnSet(
		DataComponentType<T> dataComponentType, @Nullable T value, CallbackInfoReturnable<@Nullable T> cir
	) {
		if (MaceSanitizer.isSanitizing() || this.item == null) {
			return;
		}
		if (this.item == Items.MACE) {
			if (dataComponentType == DataComponents.STORED_ENCHANTMENTS) {
				T prev = this.components.remove(dataComponentType);
				cir.setReturnValue(prev);
				return;
			}
			if (dataComponentType == DataComponents.ENCHANTMENTS) {
				ItemEnchantments incoming = value instanceof ItemEnchantments e ? e : ItemEnchantments.EMPTY;
				if (!MaceSanitizer.isLegalEnchantments(incoming)) {
					ItemEnchantments clean = MaceSanitizer.sanitizeEnchantments(incoming);
					T prev = this.components.set(dataComponentType, (T)clean);
					cir.setReturnValue(prev);
					return;
				}
			}
		}
		if (dataComponentType == DataComponents.CONTAINER && value instanceof ItemContainerContents contents) {
			ItemContainerContents clean = MaceSanitizer.sanitizeContainerContents(contents);
			if (clean != contents) {
				T prev = this.components.set(dataComponentType, (T)clean);
				cir.setReturnValue(prev);
			}
		} else if (dataComponentType == DataComponents.BUNDLE_CONTENTS && value instanceof BundleContents contents) {
			BundleContents clean = MaceSanitizer.sanitizeBundleContents(contents);
			if (clean != contents) {
				T prev = this.components.set(dataComponentType, (T)clean);
				cir.setReturnValue(prev);
			}
		}
	}

	@Inject(method = "applyComponentsAndValidate", at = @At("RETURN"))
	private void maceLimiter$sanitizeAfterApplyAndValidate(DataComponentPatch patch, CallbackInfo ci) {
		MaceSanitizer.sanitizeStack((ItemStack)(Object)this);
	}

	@Inject(method = "applyComponents(Lnet/minecraft/core/component/DataComponentPatch;)V", at = @At("RETURN"))
	private void maceLimiter$sanitizeAfterApplyPatch(DataComponentPatch patch, CallbackInfo ci) {
		MaceSanitizer.sanitizeStack((ItemStack)(Object)this);
	}

	@Inject(method = "applyComponents(Lnet/minecraft/core/component/DataComponentMap;)V", at = @At("RETURN"))
	private void maceLimiter$sanitizeAfterApplyMap(DataComponentMap map, CallbackInfo ci) {
		MaceSanitizer.sanitizeStack((ItemStack)(Object)this);
	}

	@Inject(method = "processDurabilityChange", at = @At("HEAD"))
	private void maceLimiter$sanitizeBeforeDurability(
		int amount, ServerLevel level, @Nullable ServerPlayer player, CallbackInfoReturnable<Integer> cir
	) {
		if (this.item == Items.MACE) {
			MaceSanitizer.sanitizeStack((ItemStack)(Object)this);
		}
	}
}

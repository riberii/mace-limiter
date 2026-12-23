package io.github.riberii.macelimiter.mixin;

import io.github.riberii.macelimiter.MaceSanitizer;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Layer 4 guarantee: sanitize any mace before EnchantmentHelper reads its
 * active enchantments, so an illegal enchantment can never take effect in
 * combat, armor-bypass, durability, XP repair, or death-drop checks — not
 * even for a single hit.
 */
@Mixin(EnchantmentHelper.class)
public abstract class EnchantmentHelperMixin {
	@Inject(method = "getItemEnchantmentLevel", at = @At("HEAD"))
	private static void maceLimiter$sanitizeBeforeLevelQuery(
		Holder<Enchantment> enchantment, ItemStack stack, CallbackInfoReturnable<Integer> cir
	) {
		if (stack.is(Items.MACE)) {
			MaceSanitizer.sanitizeStack(stack);
		}
	}

	@Inject(
		method = "runIterationOnItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/enchantment/EnchantmentHelper$EnchantmentVisitor;)V",
		at = @At("HEAD")
	)
	private static void maceLimiter$sanitizeBeforeItemIteration(
		ItemStack stack, EnchantmentHelper.EnchantmentVisitor visitor, CallbackInfo ci
	) {
		if (stack.is(Items.MACE)) {
			MaceSanitizer.sanitizeStack(stack);
		}
	}

	@Inject(
		method = "runIterationOnItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/EquipmentSlot;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/enchantment/EnchantmentHelper$EnchantmentInSlotVisitor;)V",
		at = @At("HEAD")
	)
	private static void maceLimiter$sanitizeBeforeSlotIteration(
		ItemStack stack,
		EquipmentSlot slot,
		LivingEntity entity,
		EnchantmentHelper.EnchantmentInSlotVisitor visitor,
		CallbackInfo ci
	) {
		if (stack.is(Items.MACE)) {
			MaceSanitizer.sanitizeStack(stack);
		}
	}

	@Inject(method = "hasTag", at = @At("HEAD"))
	private static void maceLimiter$sanitizeBeforeTagCheck(
		ItemStack stack, TagKey<Enchantment> tag, CallbackInfoReturnable<Boolean> cir
	) {
		if (stack.is(Items.MACE)) {
			MaceSanitizer.sanitizeStack(stack);
		}
	}

	@Inject(method = "getRandomItemWith", at = @At("HEAD"))
	private static void maceLimiter$sanitizeBeforeRandomItem(
		DataComponentType<?> componentType,
		LivingEntity entity,
		Predicate<ItemStack> predicate,
		CallbackInfoReturnable<Optional<EnchantedItemInUse>> cir
	) {
		MaceSanitizer.sanitizeEntityEquipment(entity);
	}
}

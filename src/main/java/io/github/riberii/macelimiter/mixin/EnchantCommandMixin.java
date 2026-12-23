package io.github.riberii.macelimiter.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.Dynamic2CommandExceptionType;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import io.github.riberii.macelimiter.MaceSanitizer;
import java.util.Collection;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Holder;
import net.minecraft.server.commands.EnchantCommand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnchantCommand.class)
public abstract class EnchantCommandMixin {
	@Shadow
	@Final
	private static DynamicCommandExceptionType ERROR_INCOMPATIBLE;

	@Shadow
	@Final
	private static Dynamic2CommandExceptionType ERROR_LEVEL_TOO_HIGH;

	@WrapOperation(
		method = "enchant",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/item/enchantment/Enchantment;canEnchant(Lnet/minecraft/world/item/ItemStack;)Z"
		)
	)
	private static boolean maceLimiter$restrictEnchantCommand(
		Enchantment instance,
		ItemStack itemStack,
		Operation<Boolean> original,
		@Local(argsOnly = true) Collection<? extends Entity> targets,
		@Local(argsOnly = true) Holder<Enchantment> holder,
		@Local(argsOnly = true) int level
	) throws CommandSyntaxException {
		if (itemStack.is(Items.MACE)) {
			if (!MaceSanitizer.isAllowedEnchantment(holder)) {
				if (targets.size() == 1) {
					throw ERROR_INCOMPATIBLE.create(itemStack.getHoverName().getString());
				}
				return false;
			}
			if (level != 1) {
				if (targets.size() == 1) {
					throw ERROR_LEVEL_TOO_HIGH.create(level, 1);
				}
				return false;
			}
			if (!MaceSanitizer.canApplySingleEnchant(itemStack, holder, level)) {
				if (targets.size() == 1) {
					throw ERROR_INCOMPATIBLE.create(itemStack.getHoverName().getString());
				}
				return false;
			}
		}
		return original.call(instance, itemStack);
	}
}

package io.github.riberii.macelimiter.mixin;

import io.github.riberii.macelimiter.MaceSanitizer;
import java.util.Collection;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.commands.ItemCommands;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemCommands.class)
public abstract class ItemCommandsMixin {
	@Inject(method = "setBlockItem", at = @At("HEAD"))
	private static void maceLimiter$sanitizeSetBlockItem(
		CommandSourceStack source, BlockPos pos, int slot, ItemStack stack, CallbackInfoReturnable<Integer> cir
	) {
		MaceSanitizer.sanitizeStack(stack);
	}

	@Inject(method = "setEntityItem", at = @At("HEAD"))
	private static void maceLimiter$sanitizeSetEntityItem(
		CommandSourceStack source, Collection<? extends Entity> targets, int slot, ItemStack stack, CallbackInfoReturnable<Integer> cir
	) {
		MaceSanitizer.sanitizeStack(stack);
	}

	@Inject(method = "applyModifier", at = @At("RETURN"))
	private static void maceLimiter$sanitizeModifiedItem(
		CommandSourceStack source, Holder<LootItemFunction> modifier, ItemStack stack, CallbackInfoReturnable<ItemStack> cir
	) {
		ItemStack result = cir.getReturnValue();
		if (result != null && !result.isEmpty()) {
			MaceSanitizer.sanitizeStack(result);
		}
	}
}

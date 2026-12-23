package io.github.riberii.macelimiter.mixin;

import io.github.riberii.macelimiter.MaceSanitizer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.CrafterBlock;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CrafterBlock.class)
public abstract class CrafterBlockMixin {
	@Inject(method = "dispenseItem", at = @At("HEAD"))
	private void maceLimiter$sanitizeCrafterOutput(
		ServerLevel serverLevel,
		BlockPos blockPos,
		CrafterBlockEntity crafterBlockEntity,
		ItemStack itemStack,
		BlockState blockState,
		RecipeHolder<?> recipeHolder,
		CallbackInfo ci
	) {
		MaceSanitizer.sanitizeStack(itemStack);
	}
}

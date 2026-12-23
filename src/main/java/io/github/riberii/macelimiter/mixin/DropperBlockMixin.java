package io.github.riberii.macelimiter.mixin;

import com.llamalad7.mixinextras.injector.modifyexpressionvalue.ModifyExpressionValue;
import io.github.riberii.macelimiter.MaceSanitizer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DropperBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DropperBlock.class)
public abstract class DropperBlockMixin {
	@ModifyExpressionValue(
		method = "dispenseFrom",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/block/entity/DispenserBlockEntity;getItem(I)Lnet/minecraft/world/item/ItemStack;"
		)
	)
	private ItemStack maceLimiter$sanitizeDroppedItem(ItemStack original) {
		MaceSanitizer.sanitizeStack(original);
		return original;
	}
}

package io.github.riberii.macelimiter.mixin;

import com.llamalad7.mixinextras.injector.modifyexpressionvalue.ModifyExpressionValue;
import io.github.riberii.macelimiter.MaceSanitizer;
import net.minecraft.server.commands.GiveCommand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GiveCommand.class)
public abstract class GiveCommandMixin {
	@ModifyExpressionValue(
		method = "giveItem",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/commands/arguments/item/ItemInput;createItemStack(IZ)Lnet/minecraft/world/item/ItemStack;"
		)
	)
	private static ItemStack maceLimiter$sanitizeGivenStack(ItemStack original) {
		MaceSanitizer.sanitizeStack(original);
		return original;
	}
}

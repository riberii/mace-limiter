package io.github.riberii.macelimiter.mixin;

import io.github.riberii.macelimiter.MaceSanitizer;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LootTable.class)
public abstract class LootTableMixin {
	@Inject(method = "createStackSplitter", at = @At("RETURN"), cancellable = true)
	private static void maceLimiter$sanitizeSplitLoot(
		ServerLevel serverLevel, Consumer<ItemStack> consumer, CallbackInfoReturnable<Consumer<ItemStack>> cir
	) {
		Consumer<ItemStack> original = cir.getReturnValue();
		cir.setReturnValue(stack -> {
			MaceSanitizer.sanitizeStack(stack);
			original.accept(stack);
		});
	}

	@ModifyVariable(
		method = "getRandomItemsRaw(Lnet/minecraft/world/level/storage/loot/LootContext;Ljava/util/function/Consumer;)V",
		at = @At("HEAD"),
		argsOnly = true
	)
	private Consumer<ItemStack> maceLimiter$sanitizeRawLootConsumer(Consumer<ItemStack> consumer) {
		return stack -> {
			MaceSanitizer.sanitizeStack(stack);
			consumer.accept(stack);
		};
	}
}

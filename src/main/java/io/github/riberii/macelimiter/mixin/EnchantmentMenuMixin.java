package io.github.riberii.macelimiter.mixin;

import io.github.riberii.macelimiter.MaceSanitizer;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EnchantmentMenu.class)
public abstract class EnchantmentMenuMixin {
	@Shadow
	@Final
	private Container enchantSlots;

	@Inject(method = "slotsChanged", at = @At("HEAD"))
	private void maceLimiter$sanitizeEnchantSlot(Container container, CallbackInfo ci) {
		if (container == this.enchantSlots) {
			ItemStack stack = container.getItem(0);
			if (stack.is(Items.MACE)) {
				MaceSanitizer.sanitizeStack(stack);
			}
		}
	}

	/**
	 * Both {@code slotsChanged} (hover clues) and {@code clickMenuButton} (actual result)
	 * call {@code getEnchantmentList}. Returning exactly {@code [Density I]} for maces
	 * guarantees:
	 * <ul>
	 *   <li>Every normally available slot ({@code costs[j] > 0}) offers Density I.</li>
	 *   <li>XP level and lapis costs remain completely unchanged.</li>
	 *   <li>Hover clue and actual result match identically.</li>
	 *   <li>No bonus/extra enchantments can ever be granted.</li>
	 * </ul>
	 */
	@Inject(method = "getEnchantmentList", at = @At("HEAD"), cancellable = true)
	private void maceLimiter$restrictMaceEnchantmentList(
		RegistryAccess registryAccess,
		ItemStack itemStack,
		int slot,
		int levelCost,
		CallbackInfoReturnable<List<EnchantmentInstance>> cir
	) {
		if (!itemStack.is(Items.MACE)) {
			return;
		}
		Optional<Holder.Reference<Enchantment>> density = registryAccess
			.lookupOrThrow(Registries.ENCHANTMENT)
			.get(Enchantments.DENSITY);
		cir.setReturnValue(density.map(holder -> List.of(new EnchantmentInstance(holder, 1))).orElse(List.of()));
	}
}

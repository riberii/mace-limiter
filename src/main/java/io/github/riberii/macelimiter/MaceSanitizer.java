package io.github.riberii.macelimiter;

import it.unimi.dsi.fastutil.objects.Object2IntMap.Entry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jspecify.annotations.Nullable;

/**
 * Single source of truth for the mace enchantment whitelist policy.
 *
 * <p>A {@link Items#MACE} may have:
 * <ul>
 *   <li>No enchantments, OR</li>
 *   <li>Exactly {@code minecraft:density} level I, OR</li>
 *   <li>Exactly {@code minecraft:wind_burst} level I.</li>
 * </ul>
 * Everything else (vanilla, datapack, or modded) is illegal.
 * {@link DataComponents#STORED_ENCHANTMENTS} is stripped from maces only;
 * enchanted books are never modified.
 */
public final class MaceSanitizer {
	private static final int MAX_CONTAINER_DEPTH = 16;

	/**
	 * Prevents re-entrant sanitization when calling {@link ItemStack#set} /
	 * {@link ItemStack#remove} from inside this class.
	 */
	private static final ThreadLocal<Boolean> SANITIZING = ThreadLocal.withInitial(() -> Boolean.FALSE);

	private MaceSanitizer() {
	}

	public static boolean isMace(@Nullable ItemStack stack) {
		return stack != null && !stack.isEmpty() && stack.is(Items.MACE);
	}

	public static boolean isAllowedEnchantment(Holder<Enchantment> holder) {
		return holder.is(Enchantments.DENSITY) || holder.is(Enchantments.WIND_BURST);
	}

	public static boolean isAllowedKey(ResourceKey<Enchantment> key) {
		return Enchantments.DENSITY.equals(key) || Enchantments.WIND_BURST.equals(key);
	}

	public static boolean isLegalEnchantments(@Nullable ItemEnchantments enchantments) {
		if (enchantments == null || enchantments.isEmpty()) {
			return true;
		}
		if (enchantments.size() > 1) {
			return false;
		}
		for (Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
			return isAllowedEnchantment(entry.getKey()) && entry.getIntValue() == 1;
		}
		return true;
	}

	public static boolean isLegalMace(@Nullable ItemStack stack) {
		if (!isMace(stack)) {
			return true;
		}
		if (stack.has(DataComponents.STORED_ENCHANTMENTS)) {
			return false;
		}
		return isLegalEnchantments(stack.get(DataComponents.ENCHANTMENTS));
	}

	/**
	 * Returns whether applying {@code enchantment} at {@code level} to {@code mace}
	 * via {@code /enchant} or similar single-enchant action would produce a legal mace.
	 */
	public static boolean canApplySingleEnchant(ItemStack mace, Holder<Enchantment> enchantment, int level) {
		if (!isMace(mace)) {
			return true;
		}
		if (!isAllowedEnchantment(enchantment) || level != 1) {
			return false;
		}
		if (mace.has(DataComponents.STORED_ENCHANTMENTS)) {
			return false;
		}
		ItemEnchantments current = mace.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		return current.isEmpty();
	}

	/**
	 * Checks whether adding {@code addition} (from an enchanted book's
	 * {@code STORED_ENCHANTMENTS} or a sacrificed mace's {@code ENCHANTMENTS}) onto
	 * {@code base} (a mace) is allowed in an anvil.
	 */
	public static boolean canCombineOnAnvil(ItemStack base, ItemEnchantments addition) {
		if (!isMace(base)) {
			return true;
		}
		if (base.has(DataComponents.STORED_ENCHANTMENTS)) {
			return false;
		}
		ItemEnchantments baseEnchants = base.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		if (!isLegalEnchantments(baseEnchants)) {
			return false;
		}
		if (addition.isEmpty()) {
			return true;
		}
		if (!isLegalEnchantments(addition)) {
			return false;
		}
		// Addition has exactly 1 legal enchant at level 1; base must be empty.
		return baseEnchants.isEmpty();
	}

	/**
	 * Sanitizes an {@link ItemEnchantments} instance for a mace.
	 * Returns the same instance if already legal (zero allocation fast path).
	 *
	 * <ul>
	 *   <li>Drops all non-whitelisted enchantments.</li>
	 *   <li>If both Density and Wind Burst are present, keeps Wind Burst I and drops Density.</li>
	 *   <li>Clamps any level &gt; 1 to 1.</li>
	 *   <li>Returns {@link ItemEnchantments#EMPTY} when nothing remains.</li>
	 * </ul>
	 */
	public static ItemEnchantments sanitizeEnchantments(@Nullable ItemEnchantments enchantments) {
		if (enchantments == null || enchantments.isEmpty()) {
			return ItemEnchantments.EMPTY;
		}
		if (isLegalEnchantments(enchantments)) {
			return enchantments;
		}

		Holder<Enchantment> windBurst = null;
		Holder<Enchantment> density = null;
		for (Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
			Holder<Enchantment> holder = entry.getKey();
			if (entry.getIntValue() <= 0) {
				continue;
			}
			if (holder.is(Enchantments.WIND_BURST)) {
				windBurst = holder;
			} else if (holder.is(Enchantments.DENSITY)) {
				density = holder;
			}
		}

		Holder<Enchantment> winner = windBurst != null ? windBurst : density;
		if (winner == null) {
			return ItemEnchantments.EMPTY;
		}

		ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
		mutable.set(winner, 1);
		return mutable.toImmutable();
	}

	/**
	 * Fast read-only check to avoid copying container/bundle lists on clean items.
	 */
	private static boolean needsSanitizing(ItemStack stack, int depth) {
		if (stack.isEmpty() || depth > MAX_CONTAINER_DEPTH) {
			return false;
		}
		if (stack.is(Items.MACE) && !isLegalMace(stack)) {
			return true;
		}
		ItemContainerContents container = stack.get(DataComponents.CONTAINER);
		if (container != null && containerNeedsSanitizing(container, depth + 1)) {
			return true;
		}
		BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
		if (bundle != null && bundleNeedsSanitizing(bundle, depth + 1)) {
			return true;
		}
		return false;
	}

	private static boolean containerNeedsSanitizing(ItemContainerContents contents, int depth) {
		if (depth > MAX_CONTAINER_DEPTH) {
			return false;
		}
		for (ItemStack slotStack : contents.nonEmptyItems()) {
			if (needsSanitizing(slotStack, depth)) {
				return true;
			}
		}
		return false;
	}

	private static boolean bundleNeedsSanitizing(BundleContents contents, int depth) {
		if (depth > MAX_CONTAINER_DEPTH || contents.isEmpty()) {
			return false;
		}
		for (ItemStack entry : contents.items()) {
			if (needsSanitizing(entry, depth)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Sanitizes a single {@link ItemStack} in place, including recursively
	 * sanitizing {@link DataComponents#CONTAINER} and {@link DataComponents#BUNDLE_CONTENTS}.
	 *
	 * @return {@code true} if any change was made.
	 */
	public static boolean sanitizeStack(@Nullable ItemStack stack) {
		if (stack == null || stack.isEmpty() || SANITIZING.get()) {
			return false;
		}
		if (!needsSanitizing(stack, 0)) {
			return false;
		}
		SANITIZING.set(Boolean.TRUE);
		try {
			return sanitizeStackInternal(stack, 0);
		} finally {
			SANITIZING.set(Boolean.FALSE);
		}
	}

	private static boolean sanitizeStackInternal(ItemStack stack, int depth) {
		if (stack.isEmpty() || depth > MAX_CONTAINER_DEPTH) {
			return false;
		}
		boolean changed = false;

		if (stack.is(Items.MACE)) {
			if (stack.has(DataComponents.STORED_ENCHANTMENTS)) {
				stack.remove(DataComponents.STORED_ENCHANTMENTS);
				changed = true;
			}
			ItemEnchantments current = stack.get(DataComponents.ENCHANTMENTS);
			if (current != null && !isLegalEnchantments(current)) {
				// IMPORTANT: set to EMPTY rather than remove() so Items.MACE keeps its
				// default prototype ENCHANTMENTS component (otherwise isEnchantable() and
				// EnchantmentHelper.canStoreEnchantments() return false).
				stack.set(DataComponents.ENCHANTMENTS, sanitizeEnchantments(current));
				changed = true;
			}
		}

		ItemContainerContents container = stack.get(DataComponents.CONTAINER);
		if (container != null && containerNeedsSanitizing(container, depth + 1)) {
			ItemContainerContents sanitized = sanitizeContainerContentsInternal(container, depth + 1);
			if (sanitized != container) {
				stack.set(DataComponents.CONTAINER, sanitized);
				changed = true;
			}
		}

		BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
		if (bundle != null && bundleNeedsSanitizing(bundle, depth + 1)) {
			BundleContents sanitized = sanitizeBundleContentsInternal(bundle, depth + 1);
			if (sanitized != bundle) {
				stack.set(DataComponents.BUNDLE_CONTENTS, sanitized);
				changed = true;
			}
		}

		return changed;
	}

	public static ItemContainerContents sanitizeContainerContents(ItemContainerContents contents) {
		if (SANITIZING.get() || !containerNeedsSanitizing(contents, 0)) {
			return contents;
		}
		SANITIZING.set(Boolean.TRUE);
		try {
			return sanitizeContainerContentsInternal(contents, 0);
		} finally {
			SANITIZING.set(Boolean.FALSE);
		}
	}

	private static ItemContainerContents sanitizeContainerContentsInternal(ItemContainerContents contents, int depth) {
		if (depth > MAX_CONTAINER_DEPTH) {
			return contents;
		}
		List<ItemStack> items = new ArrayList<>(contents.stream().toList());
		boolean changed = false;
		for (int i = 0; i < items.size(); i++) {
			ItemStack slotStack = items.get(i);
			if (!slotStack.isEmpty() && sanitizeStackInternal(slotStack, depth)) {
				items.set(i, slotStack);
				changed = true;
			}
		}
		return changed ? ItemContainerContents.fromItems(items) : contents;
	}

	public static BundleContents sanitizeBundleContents(BundleContents contents) {
		if (SANITIZING.get() || !bundleNeedsSanitizing(contents, 0)) {
			return contents;
		}
		SANITIZING.set(Boolean.TRUE);
		try {
			return sanitizeBundleContentsInternal(contents, 0);
		} finally {
			SANITIZING.set(Boolean.FALSE);
		}
	}

	private static BundleContents sanitizeBundleContentsInternal(BundleContents contents, int depth) {
		if (depth > MAX_CONTAINER_DEPTH || contents.isEmpty()) {
			return contents;
		}
		List<ItemStack> items = new ArrayList<>(contents.size());
		boolean changed = false;
		for (ItemStack entry : contents.items()) {
			ItemStack copy = entry.copy();
			if (!copy.isEmpty() && sanitizeStackInternal(copy, depth)) {
				changed = true;
			}
			items.add(copy);
		}
		return changed ? new BundleContents(List.copyOf(items)) : contents;
	}

	public static boolean sanitizeContainer(@Nullable Container container) {
		if (container == null) {
			return false;
		}
		boolean changed = false;
		int size = container.getContainerSize();
		for (int i = 0; i < size; i++) {
			ItemStack stack = container.getItem(i);
			if (!stack.isEmpty() && sanitizeStack(stack)) {
				changed = true;
			}
		}
		if (changed) {
			container.setChanged();
		}
		return changed;
	}

	public static void sanitizeEntityEquipment(@Nullable LivingEntity entity) {
		if (entity == null) {
			return;
		}
		for (EquipmentSlot slot : EquipmentSlot.VALUES) {
			ItemStack stack = entity.getItemBySlot(slot);
			if (!stack.isEmpty()) {
				sanitizeStack(stack);
			}
		}
	}

	public static void sanitizePlayer(@Nullable Player player) {
		if (player == null) {
			return;
		}
		Inventory inv = player.getInventory();
		boolean changed = false;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack stack = inv.getItem(i);
			if (!stack.isEmpty() && sanitizeStack(stack)) {
				changed = true;
			}
		}
		changed |= sanitizeContainer(player.getEnderChestInventory());
		if (player.containerMenu != null) {
			ItemStack carried = player.containerMenu.getCarried();
			if (!carried.isEmpty() && sanitizeStack(carried)) {
				changed = true;
			}
		}
		if (changed) {
			inv.setChanged();
		}
	}

	public static boolean isSanitizing() {
		return SANITIZING.get();
	}
}

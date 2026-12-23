package io.github.riberii.macelimiter.gametest;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.riberii.macelimiter.MaceSanitizer;
import io.netty.channel.embedded.EmbeddedChannel;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.PatchedDataComponentMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.DropperBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.DropperBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShelfBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetEnchantmentsFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.phys.Vec3;

public class MaceLimiterGameTests {
	private static Holder<Enchantment> ench(GameTestHelper helper, ResourceKey<Enchantment> key) {
		return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
	}

	private static ItemEnchantments makeEnchants(Object... pairs) {
		ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
		for (int i = 0; i < pairs.length; i += 2) {
			@SuppressWarnings("unchecked")
			Holder<Enchantment> h = (Holder<Enchantment>)pairs[i];
			int lvl = (Integer)pairs[i + 1];
			mutable.set(h, lvl);
		}
		return mutable.toImmutable();
	}

	/**
	 * Directly injects a component into an ItemStack's underlying PatchedDataComponentMap,
	 * bypassing ItemStack.set / constructor mixins — simulates old-world NBT, /data modify,
	 * or a hostile mod using reflection to break Layer 1.
	 */
	@SuppressWarnings("unchecked")
	private static <T> void injectRawComponent(ItemStack stack, DataComponentType<T> type, T value) {
		try {
			Field componentsField = ItemStack.class.getDeclaredField("components");
			componentsField.setAccessible(true);
			PatchedDataComponentMap map = (PatchedDataComponentMap)componentsField.get(stack);
			java.lang.reflect.Method ensure = PatchedDataComponentMap.class.getDeclaredMethod("ensureMapOwnership");
			ensure.setAccessible(true);
			ensure.invoke(map);
			Field patchField = PatchedDataComponentMap.class.getDeclaredField("patch");
			patchField.setAccessible(true);
			Reference2ObjectMap<DataComponentType<?>, Optional<?>> patch =
				(Reference2ObjectMap<DataComponentType<?>, Optional<?>>)patchField.get(map);
			patch.put(type, Optional.of(value));
		} catch (ReflectiveOperationException e) {
			throw new RuntimeException("Failed to inject raw component for test", e);
		}
	}

	private static ItemStack makeInjectedMace(Object... enchantPairs) {
		ItemStack mace = new ItemStack(Items.MACE);
		injectRawComponent(mace, DataComponents.ENCHANTMENTS, makeEnchants(enchantPairs));
		return mace;
	}

	private static ItemStack makeMace(Object... enchantPairs) {
		ItemStack m = new ItemStack(Items.MACE);
		m.set(DataComponents.ENCHANTMENTS, makeEnchants(enchantPairs));
		return m;
	}

	private static ItemStack makeBook(Object... enchantPairs) {
		ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
		book.set(DataComponents.STORED_ENCHANTMENTS, makeEnchants(enchantPairs));
		return book;
	}

	private static ServerPlayer makeConnectedPlayer(GameTestHelper helper, String name, boolean creative) {
		ServerLevel level = helper.getLevel();
		GameProfile profile = new GameProfile(UUID.randomUUID(), name);
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
		ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(creative ? GameType.CREATIVE : GameType.SURVIVAL);
		player.experienceLevel = 50;
		return player;
	}

	private static void removePlayer(GameTestHelper helper, ServerPlayer player) {
		helper.getLevel().getServer().getPlayerList().remove(player);
	}

	private static int getRawLevel(ItemStack stack, Holder<Enchantment> holder) {
		ItemEnchantments e = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		return e.getLevel(holder);
	}

	private static int getRawEnchantCount(ItemStack stack) {
		return stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).size();
	}

	@GameTest
	public void testWhitelistAndCleanupRules(GameTestHelper helper) {
		var density = ench(helper, Enchantments.DENSITY);
		var windBurst = ench(helper, Enchantments.WIND_BURST);
		var breach = ench(helper, Enchantments.BREACH);
		var unbreaking = ench(helper, Enchantments.UNBREAKING);
		var mending = ench(helper, Enchantments.MENDING);
		var vanishing = ench(helper, Enchantments.VANISHING_CURSE);
		var fireAspect = ench(helper, Enchantments.FIRE_ASPECT);
		var smite = ench(helper, Enchantments.SMITE);
		var bane = ench(helper, Enchantments.BANE_OF_ARTHROPODS);

		// 1. Plain mace stays plain and enchantable
		ItemStack plain = new ItemStack(Items.MACE);
		MaceSanitizer.sanitizeStack(plain);
		helper.assertTrue(getRawEnchantCount(plain) == 0, "Plain mace must stay unenchanted");
		helper.assertTrue(plain.isEnchantable(), "Plain mace must stay enchantable");
		helper.assertTrue(EnchantmentHelper.canStoreEnchantments(plain), "Plain mace must store enchantments");

		// 2. Illegal enchants stripped, custom name & damage preserved, mace stays enchantable
		ItemStack illegal = makeInjectedMace(breach, 4, unbreaking, 3, mending, 1, vanishing, 1, fireAspect, 2, smite, 5, bane, 5);
		illegal.set(DataComponents.CUSTOM_NAME, Component.literal("My Mace"));
		illegal.setDamageValue(42);
		illegal.set(DataComponents.REPAIR_COST, 3);
		MaceSanitizer.sanitizeStack(illegal);
		helper.assertTrue(getRawEnchantCount(illegal) == 0, "All illegal enchants must be removed");
		helper.assertTrue(illegal.isEnchantable(), "Sanitized empty mace must remain enchantable!");
		helper.assertTrue(EnchantmentHelper.canStoreEnchantments(illegal), "Sanitized empty mace must still work in anvils!");
		helper.assertTrue("My Mace".equals(illegal.getHoverName().getString()), "Custom name must be preserved");
		helper.assertTrue(illegal.getDamageValue() == 42, "Damage must be preserved");
		helper.assertTrue(illegal.getOrDefault(DataComponents.REPAIR_COST, 0) == 3, "Repair cost must be preserved");

		// 3. Density V lowered to Density I
		ItemStack d5 = makeInjectedMace(density, 5, unbreaking, 3);
		MaceSanitizer.sanitizeStack(d5);
		helper.assertTrue(getRawEnchantCount(d5) == 1 && getRawLevel(d5, density) == 1, "Density V + Unbreaking must become Density I");

		// 4. Wind Burst III lowered to Wind Burst I
		ItemStack wb3 = makeInjectedMace(windBurst, 3, breach, 2);
		MaceSanitizer.sanitizeStack(wb3);
		helper.assertTrue(getRawEnchantCount(wb3) == 1 && getRawLevel(wb3, windBurst) == 1, "Wind Burst III + Breach must become Wind Burst I");

		// 5. Both Density and Wind Burst -> keeps Wind Burst I, removes Density
		ItemStack both = makeInjectedMace(density, 5, windBurst, 3, mending, 1);
		MaceSanitizer.sanitizeStack(both);
		helper.assertTrue(getRawEnchantCount(both) == 1, "Only one enchantment may remain");
		helper.assertTrue(getRawLevel(both, windBurst) == 1, "Wind Burst I must be kept when both present");
		helper.assertTrue(getRawLevel(both, density) == 0, "Density must be removed when both present");

		// 6. STORED_ENCHANTMENTS stripped from maces, kept on enchanted books
		ItemStack storedMace = new ItemStack(Items.MACE);
		injectRawComponent(storedMace, DataComponents.STORED_ENCHANTMENTS, makeEnchants(density, 1));
		MaceSanitizer.sanitizeStack(storedMace);
		helper.assertTrue(!storedMace.has(DataComponents.STORED_ENCHANTMENTS), "STORED_ENCHANTMENTS must be stripped from maces");

		ItemStack book = makeBook(breach, 4, unbreaking, 3, mending, 1);
		MaceSanitizer.sanitizeStack(book);
		ItemEnchantments bookStored = book.get(DataComponents.STORED_ENCHANTMENTS);
		helper.assertTrue(bookStored != null && bookStored.size() == 3 && bookStored.getLevel(breach) == 4,
			"Enchanted books must never be modified");

		helper.succeed();
	}

	@GameTest
	public void testDirectComponentWritesBlocked(GameTestHelper helper) {
		var density = ench(helper, Enchantments.DENSITY);
		var windBurst = ench(helper, Enchantments.WIND_BURST);
		var breach = ench(helper, Enchantments.BREACH);

		ItemStack mace = new ItemStack(Items.MACE);
		mace.set(DataComponents.ENCHANTMENTS, makeEnchants(breach, 4, density, 5));
		helper.assertTrue(getRawEnchantCount(mace) == 1 && getRawLevel(mace, density) == 1,
			"ItemStack.set ENCHANTMENTS must sanitize immediately");

		mace.set(DataComponents.STORED_ENCHANTMENTS, makeEnchants(windBurst, 1));
		helper.assertTrue(!mace.has(DataComponents.STORED_ENCHANTMENTS),
			"ItemStack.set STORED_ENCHANTMENTS on mace must strip immediately");

		mace.enchant(windBurst, 3);
		helper.assertTrue(getRawEnchantCount(mace) == 1 && getRawLevel(mace, windBurst) == 1,
			"ItemStack.enchant must sanitize Density + Wind Burst III to Wind Burst I");

		DataComponentPatch patch = DataComponentPatch.builder()
			.set(DataComponents.ENCHANTMENTS, makeEnchants(breach, 4))
			.build();
		ItemStack patched = new ItemStack(Items.MACE.builtInRegistryHolder(), 1, patch);
		helper.assertTrue(getRawEnchantCount(patched) == 0 && patched.isEnchantable(),
			"Constructor with DataComponentPatch must sanitize immediately");

		// Nested container on ItemStack.set
		ItemStack shulker = new ItemStack(Items.SHULKER_BOX);
		ItemStack inner = makeInjectedMace(breach, 4, density, 2);
		shulker.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(inner)));
		ItemStack readBack = shulker.get(DataComponents.CONTAINER).copyOne();
		helper.assertTrue(getRawEnchantCount(readBack) == 1 && getRawLevel(readBack, density) == 1,
			"Setting CONTAINER must sanitize nested maces");

		helper.succeed();
	}

	@GameTest
	public void testAnvilRefusalsAndLegalOperations(GameTestHelper helper) {
		var density = ench(helper, Enchantments.DENSITY);
		var windBurst = ench(helper, Enchantments.WIND_BURST);
		var breach = ench(helper, Enchantments.BREACH);
		var unbreaking = ench(helper, Enchantments.UNBREAKING);
		var sharpness = ench(helper, Enchantments.SHARPNESS);

		Player survival = helper.makeMockPlayer(GameType.SURVIVAL);
		survival.experienceLevel = 50;
		Player creative = helper.makeMockPlayer(GameType.CREATIVE);

		assertAnvilRefused(helper, survival, new ItemStack(Items.MACE), makeBook(breach, 1), "Breach book");
		assertAnvilRefused(helper, survival, new ItemStack(Items.MACE), makeBook(windBurst, 1, unbreaking, 1), "Mixed Wind Burst + Unbreaking book");
		assertAnvilRefused(helper, survival, new ItemStack(Items.MACE), makeBook(density, 1, breach, 1), "Mixed Density + Breach book");
		assertAnvilRefused(helper, survival, new ItemStack(Items.MACE), makeBook(density, 2), "Density II book");
		assertAnvilRefused(helper, survival, makeMace(density, 1), makeBook(density, 1), "Density I + Density I book");
		assertAnvilRefused(helper, survival, makeMace(density, 1), makeBook(windBurst, 1), "Density I + Wind Burst I book");
		assertAnvilRefused(helper, survival, makeMace(windBurst, 1), makeBook(density, 1), "Wind Burst I + Density I book");
		assertAnvilRefused(helper, survival, makeMace(density, 1), makeMace(density, 1), "Density I mace + Density I mace");
		assertAnvilRefused(helper, survival, makeMace(density, 1), makeMace(windBurst, 1), "Density I mace + Wind Burst I mace");
		assertAnvilRefused(helper, survival, makeMace(windBurst, 1), makeMace(windBurst, 1), "Wind Burst I mace + Wind Burst I mace");
		// Creative mode gets NO exemption
		assertAnvilRefused(helper, creative, new ItemStack(Items.MACE), makeBook(sharpness, 5), "Creative Sharpness V book");
		assertAnvilRefused(helper, creative, new ItemStack(Items.MACE), makeBook(breach, 4), "Creative Breach IV book");

		// Allowed: legal books
		ItemStack out1 = runAnvil(survival, new ItemStack(Items.MACE), makeBook(density, 1), null);
		helper.assertTrue(!out1.isEmpty() && getRawLevel(out1, density) == 1 && getRawEnchantCount(out1) == 1,
			"Plain mace + Density I book must succeed");

		ItemStack out2 = runAnvil(survival, new ItemStack(Items.MACE), makeBook(windBurst, 1), null);
		helper.assertTrue(!out2.isEmpty() && getRawLevel(out2, windBurst) == 1 && getRawEnchantCount(out2) == 1,
			"Plain mace + Wind Burst I book must succeed");

		// Allowed: legal mace + mace
		ItemStack dm1 = new ItemStack(Items.MACE);
		dm1.setDamageValue(200);
		ItemStack dm2 = new ItemStack(Items.MACE);
		dm2.setDamageValue(200);
		ItemStack outPlainPair = runAnvil(survival, dm1, dm2, null);
		helper.assertTrue(!outPlainPair.isEmpty() && getRawEnchantCount(outPlainPair) == 0 && outPlainPair.getDamageValue() < 200,
			"Plain mace + plain mace repair must succeed");

		ItemStack dMace = makeMace(density, 1);
		dMace.setDamageValue(200);
		ItemStack outDPlusPlain = runAnvil(survival, dMace, dm2.copy(), null);
		helper.assertTrue(!outDPlusPlain.isEmpty() && getRawLevel(outDPlusPlain, density) == 1 && getRawEnchantCount(outDPlusPlain) == 1,
			"Density I mace + plain mace must succeed");

		ItemStack outPlainPlusD = runAnvil(survival, dm2.copy(), dMace.copy(), null);
		helper.assertTrue(!outPlainPlusD.isEmpty() && getRawLevel(outPlainPlusD, density) == 1 && getRawEnchantCount(outPlainPlusD) == 1,
			"Plain mace + Density I mace must succeed");

		ItemStack wbMace = makeMace(windBurst, 1);
		wbMace.setDamageValue(200);
		ItemStack outWbPlusPlain = runAnvil(survival, wbMace, dm2.copy(), null);
		helper.assertTrue(!outWbPlusPlain.isEmpty() && getRawLevel(outWbPlusPlain, windBurst) == 1 && getRawEnchantCount(outWbPlusPlain) == 1,
			"Wind Burst I mace + plain mace must succeed");

		// Allowed: Breeze Rod repair
		ItemStack outRepair = runAnvil(survival, dMace.copy(), new ItemStack(Items.BREEZE_ROD, 2), null);
		helper.assertTrue(!outRepair.isEmpty() && getRawLevel(outRepair, density) == 1 && outRepair.getDamageValue() < 200,
			"Legal mace + Breeze Rod repair must succeed");

		// Allowed: Rename
		ItemStack outRename = runAnvil(survival, makeMace(windBurst, 1), ItemStack.EMPTY, "Bonker");
		helper.assertTrue(!outRename.isEmpty() && "Bonker".equals(outRename.getHoverName().getString())
			&& getRawLevel(outRename, windBurst) == 1,
			"Legal mace rename must succeed");

		helper.succeed();
	}

	private static ItemStack runAnvil(Player player, ItemStack left, ItemStack right, String rename) {
		AnvilMenu menu = new AnvilMenu(0, player.getInventory(), ContainerLevelAccess.NULL);
		menu.getSlot(0).set(left.copy());
		menu.getSlot(1).set(right.copy());
		if (rename != null) {
			menu.setItemName(rename);
		}
		menu.createResult();
		return menu.getSlot(2).getItem().copy();
	}

	private static void assertAnvilRefused(GameTestHelper helper, Player player, ItemStack left, ItemStack right, String label) {
		int levelsBefore = player.experienceLevel;

		AnvilMenu menu = new AnvilMenu(0, player.getInventory(), ContainerLevelAccess.NULL);
		menu.getSlot(0).set(left.copy());
		menu.getSlot(1).set(right.copy());
		menu.createResult();

		helper.assertTrue(menu.getSlot(2).getItem().isEmpty(), "Anvil must show no output for: " + label);
		helper.assertTrue(menu.getCost() == 0, "Anvil cost must be 0 when refused for: " + label);
		helper.assertTrue(ItemStack.matches(menu.getSlot(0).getItem(), left), "Left input must not be consumed for: " + label);
		helper.assertTrue(ItemStack.matches(menu.getSlot(1).getItem(), right), "Right input must not be consumed for: " + label);
		helper.assertTrue(player.experienceLevel == levelsBefore, "XP must not be consumed for: " + label);
	}

	@GameTest
	public void testEnchantingTableAlwaysDensityI(GameTestHelper helper) {
		var density = ench(helper, Enchantments.DENSITY);
		var idMap = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).asHolderIdMap();
		int densityId = idMap.getId(density);

		BlockPos tablePos = new BlockPos(3, 2, 3);
		helper.setBlock(tablePos, Blocks.ENCHANTING_TABLE);
		BlockPos absTable = helper.absolutePos(tablePos);

		// Place 15 bookshelves at valid offsets (radius 2)
		int placed = 0;
		for (int dx = -2; dx <= 2 && placed < 15; dx++) {
			for (int dz = -2; dz <= 2 && placed < 15; dz++) {
				if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
					helper.setBlock(tablePos.offset(dx, 0, dz), Blocks.BOOKSHELF);
					placed++;
				}
			}
		}

		ServerPlayer player = makeConnectedPlayer(helper, "EnchTester", false);
		try {
			for (int trial = 0; trial < 15; trial++) {
				player.experienceLevel = 50;
				EnchantmentMenu menu = new EnchantmentMenu(0, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), absTable));
				ItemStack mace = new ItemStack(Items.MACE);
				ItemStack lapis = new ItemStack(Items.LAPIS_LAZULI, 64);
				menu.getSlot(0).set(mace);
				menu.getSlot(1).set(lapis);
				menu.slotsChanged(menu.getSlot(0).container);

				int offered = 0;
				for (int slot = 0; slot < 3; slot++) {
					if (menu.costs[slot] > 0) {
						offered++;
						helper.assertTrue(menu.enchantClue[slot] == densityId,
							"Enchanting clue must be Density (got " + menu.enchantClue[slot] + ")");
						helper.assertTrue(menu.levelClue[slot] == 1,
							"Enchanting level clue must be 1 (got " + menu.levelClue[slot] + ")");
					}
				}
				helper.assertTrue(offered > 0, "At least one slot should be offered for a plain mace");

				int chosenSlot = menu.costs[2] > 0 ? 2 : 0;
				int expectedLapisCost = chosenSlot + 1;
				int levelsBefore = player.experienceLevel;
				int lapisBefore = menu.getSlot(1).getItem().getCount();

				boolean ok = menu.clickMenuButton(player, chosenSlot);
				helper.assertTrue(ok, "Enchanting click should succeed");

				ItemStack result = menu.getSlot(0).getItem();
				helper.assertTrue(getRawEnchantCount(result) == 1, "Result must have EXACTLY 1 enchantment (no bonus enchants!)");
				helper.assertTrue(getRawLevel(result, density) == 1, "Result must be exactly Density I");
				helper.assertTrue(player.experienceLevel == levelsBefore - expectedLapisCost, "Normal level cost must be charged");
				helper.assertTrue(menu.getSlot(1).getItem().getCount() == lapisBefore - expectedLapisCost, "Normal lapis cost must be charged");
			}
		} finally {
			removePlayer(helper, player);
		}

		helper.succeed();
	}

	@GameTest
	public void testGrindstoneAndCraftingRepairStripCurses(GameTestHelper helper) {
		var vanishing = ench(helper, Enchantments.VANISHING_CURSE);
		var density = ench(helper, Enchantments.DENSITY);
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);

		// Grindstone strips injected Curse of Vanishing
		GrindstoneMenu grind = new GrindstoneMenu(0, player.getInventory(), ContainerLevelAccess.NULL);
		ItemStack cursed = makeInjectedMace(vanishing, 1, density, 3);
		grind.getSlot(0).set(cursed);
		ItemStack grindOut = grind.getSlot(2).getItem();
		helper.assertTrue(!grindOut.isEmpty() && getRawEnchantCount(grindOut) == 0,
			"Grindstone must not preserve Curse of Vanishing on a mace");

		// RepairItemRecipe (crafting-grid repair) strips curses
		ItemStack m1 = makeInjectedMace(vanishing, 1);
		m1.setDamageValue(200);
		ItemStack m2 = makeInjectedMace(vanishing, 1);
		m2.setDamageValue(200);
		RepairItemRecipe recipe = new RepairItemRecipe(CraftingBookCategory.EQUIPMENT);
		CraftingInput input = CraftingInput.of(2, 1, List.of(m1, m2));
		helper.assertTrue(recipe.matches(input, helper.getLevel()), "Repair recipe should match two damaged maces");
		ItemStack repaired = recipe.assemble(input, helper.getLevel().registryAccess());
		helper.assertTrue(!repaired.isEmpty() && getRawEnchantCount(repaired) == 0,
			"Crafting-grid repair must NOT carry Curse of Vanishing onto a mace");

		helper.succeed();
	}

	@GameTest
	public void testCommandsBlockedAndSanitized(GameTestHelper helper) throws CommandSyntaxException {
		var density = ench(helper, Enchantments.DENSITY);
		var windBurst = ench(helper, Enchantments.WIND_BURST);

		ServerLevel level = helper.getLevel();
		ServerPlayer player = makeConnectedPlayer(helper, "CmdTester", true);
		try {
			var dispatcher = level.getServer().getCommands().getDispatcher();
			CommandSourceStack source = level.getServer().createCommandSourceStack().withSuppressedOutput();
			String name = player.getGameProfile().name();

			// /give with illegal components -> sanitized
			player.getInventory().clearContent();
			dispatcher.execute("give " + name + " minecraft:mace[minecraft:enchantments={\"minecraft:breach\":4,\"minecraft:density\":5}]", source);
			ItemStack given = player.getInventory().getItem(0);
			helper.assertTrue(given.is(Items.MACE) && getRawEnchantCount(given) == 1 && getRawLevel(given, density) == 1,
				"/give with illegal components must be sanitized to Density I");

			// /enchant illegal enchant -> rejected without changing mace
			ItemStack plain = new ItemStack(Items.MACE);
			player.getInventory().setItem(player.getInventory().getSelectedSlot(), plain);
			boolean rejected = false;
			try {
				dispatcher.execute("enchant " + name + " minecraft:breach 1", source);
			} catch (CommandSyntaxException e) {
				rejected = true;
			}
			helper.assertTrue(rejected && getRawEnchantCount(player.getMainHandItem()) == 0,
				"/enchant breach on mace must fail");

			// /enchant density 2 -> rejected
			rejected = false;
			try {
				dispatcher.execute("enchant " + name + " minecraft:density 2", source);
			} catch (CommandSyntaxException e) {
				rejected = true;
			}
			helper.assertTrue(rejected && getRawEnchantCount(player.getMainHandItem()) == 0,
				"/enchant density 2 on mace must fail");

			// /enchant density 1 -> allowed
			dispatcher.execute("enchant " + name + " minecraft:density 1", source);
			helper.assertTrue(getRawEnchantCount(player.getMainHandItem()) == 1 && getRawLevel(player.getMainHandItem(), density) == 1,
				"/enchant density 1 on plain mace must succeed");

			// /enchant wind_burst 1 on Density I mace -> rejected
			rejected = false;
			try {
				dispatcher.execute("enchant " + name + " minecraft:wind_burst 1", source);
			} catch (CommandSyntaxException e) {
				rejected = true;
			}
			helper.assertTrue(rejected && getRawLevel(player.getMainHandItem(), density) == 1 && getRawLevel(player.getMainHandItem(), windBurst) == 0,
				"/enchant second enchant on mace must fail");

			// /item replace with illegal mace -> sanitized
			dispatcher.execute("item replace entity " + name + " weapon.mainhand with minecraft:mace[minecraft:enchantments={\"minecraft:unbreaking\":3,\"minecraft:wind_burst\":3}]", source);
			helper.assertTrue(getRawEnchantCount(player.getMainHandItem()) == 1 && getRawLevel(player.getMainHandItem(), windBurst) == 1,
				"/item replace must sanitize illegal mace to Wind Burst I");
		} finally {
			removePlayer(helper, player);
		}

		helper.succeed();
	}

	@GameTest
	public void testCreativePacketSanitized(GameTestHelper helper) {
		var breach = ench(helper, Enchantments.BREACH);
		var density = ench(helper, Enchantments.DENSITY);
		var windBurst = ench(helper, Enchantments.WIND_BURST);

		ServerPlayer player = makeConnectedPlayer(helper, "CreativeTester", true);
		try {
			ItemStack illegal = makeInjectedMace(breach, 4, density, 5, windBurst, 3);
			ServerboundSetCreativeModeSlotPacket packet = new ServerboundSetCreativeModeSlotPacket(36, illegal);
			// Ensure the packet carries the injected illegal mace into the handler
			injectRawComponent(packet.itemStack(), DataComponents.ENCHANTMENTS, makeEnchants(breach, 4, density, 5, windBurst, 3));
			player.connection.handleSetCreativeModeSlot(packet);
			ItemStack placed = player.inventoryMenu.getSlot(36).getItem();
			helper.assertTrue(placed.is(Items.MACE) && getRawEnchantCount(placed) == 1 && getRawLevel(placed, windBurst) == 1,
				"Creative slot packet must sanitize illegal mace to Wind Burst I");
		} finally {
			removePlayer(helper, player);
		}

		helper.succeed();
	}

	@GameTest
	public void testLootTableAndMerchantOffer(GameTestHelper helper) {
		var breach = ench(helper, Enchantments.BREACH);
		var density = ench(helper, Enchantments.DENSITY);
		var unbreaking = ench(helper, Enchantments.UNBREAKING);

		LootTable table = LootTable.lootTable()
			.withPool(LootPool.lootPool()
				.setRolls(ConstantValue.exactly(1))
				.add(LootItem.lootTableItem(Items.MACE)
					.apply(new SetEnchantmentsFunction.Builder()
						.withEnchantment(breach, ConstantValue.exactly(4))
						.withEnchantment(density, ConstantValue.exactly(5)))))
			.build();
		LootParams params = new LootParams.Builder(helper.getLevel())
			.withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)))
			.create(LootContextParamSets.CHEST);
		List<ItemStack> loot = table.getRandomItems(params);
		helper.assertTrue(loot.size() == 1 && getRawEnchantCount(loot.getFirst()) == 1 && getRawLevel(loot.getFirst(), density) == 1,
			"Loot table output must be sanitized to Density I");

		MerchantOffer maceOffer = new MerchantOffer(
			new ItemCost(Items.EMERALD, 10),
			makeInjectedMace(breach, 4, unbreaking, 3),
			4, 5, 0.05F
		);
		helper.assertTrue(getRawEnchantCount(maceOffer.getResult()) == 0, "MerchantOffer result mace must be sanitized");
		helper.assertTrue(getRawEnchantCount(maceOffer.assemble()) == 0, "MerchantOffer assemble mace must be sanitized");

		MerchantOffer bookOffer = new MerchantOffer(
			new ItemCost(Items.EMERALD, 10),
			makeBook(breach, 4, unbreaking, 3),
			4, 5, 0.05F
		);
		ItemEnchantments bookStored = bookOffer.getResult().get(DataComponents.STORED_ENCHANTMENTS);
		helper.assertTrue(bookStored != null && bookStored.getLevel(breach) == 4 && bookStored.getLevel(unbreaking) == 3,
			"MerchantOffer enchanted book must not be modified");

		helper.succeed();
	}

	@GameTest
	public void testLogisticsEntitiesAndNestedContainers(GameTestHelper helper) {
		var breach = ench(helper, Enchantments.BREACH);
		var density = ench(helper, Enchantments.DENSITY);
		var windBurst = ench(helper, Enchantments.WIND_BURST);
		ServerLevel level = helper.getLevel();

		// 1. Hopper transfer
		BlockPos chestPos = new BlockPos(1, 2, 1);
		helper.setBlock(chestPos, Blocks.CHEST);
		ChestBlockEntity chest = (ChestBlockEntity)level.getBlockEntity(helper.absolutePos(chestPos));
		ItemStack hopperMace = makeInjectedMace(breach, 4, density, 5);
		HopperBlockEntity.addItem(null, chest, hopperMace, Direction.UP);
		helper.assertTrue(getRawEnchantCount(chest.getItem(0)) == 1 && getRawLevel(chest.getItem(0), density) == 1,
			"HopperBlockEntity.addItem must sanitize mace");

		// 2. Shelf (1.21.9+)
		BlockPos shelfPos = new BlockPos(2, 2, 1);
		helper.setBlock(shelfPos, Blocks.OAK_SHELF);
		ShelfBlockEntity shelf = (ShelfBlockEntity)level.getBlockEntity(helper.absolutePos(shelfPos));
		shelf.swapItemNoUpdate(0, makeInjectedMace(breach, 3));
		helper.assertTrue(getRawEnchantCount(shelf.getItem(0)) == 0, "ShelfBlockEntity must sanitize swapped mace");

		// 3. Decorated pot
		BlockPos potPos = new BlockPos(3, 2, 1);
		helper.setBlock(potPos, Blocks.DECORATED_POT);
		DecoratedPotBlockEntity pot = (DecoratedPotBlockEntity)level.getBlockEntity(helper.absolutePos(potPos));
		pot.setTheItem(makeInjectedMace(breach, 3, windBurst, 3));
		helper.assertTrue(getRawEnchantCount(pot.getTheItem()) == 1 && getRawLevel(pot.getTheItem(), windBurst) == 1,
			"DecoratedPotBlockEntity must sanitize stored mace");

		// 4. ItemFrame
		ItemFrame frame = new ItemFrame(level, helper.absolutePos(new BlockPos(4, 2, 1)), Direction.NORTH);
		frame.setItem(makeInjectedMace(breach, 4));
		helper.assertTrue(getRawEnchantCount(frame.getItem()) == 0, "ItemFrame must sanitize framed mace");

		// 5. ArmorStand
		ArmorStand stand = new ArmorStand(EntityType.ARMOR_STAND, level);
		stand.setItemSlot(EquipmentSlot.MAINHAND, makeInjectedMace(breach, 4, density, 2));
		helper.assertTrue(getRawEnchantCount(stand.getItemBySlot(EquipmentSlot.MAINHAND)) == 1,
			"ArmorStand must sanitize equipped mace");

		// 6. Mannequin (1.21.9+)
		Mannequin mannequin = Mannequin.create(EntityType.MANNEQUIN, level);
		if (mannequin != null) {
			mannequin.setItemSlot(EquipmentSlot.MAINHAND, makeInjectedMace(breach, 4, windBurst, 3));
			helper.assertTrue(getRawLevel(mannequin.getItemBySlot(EquipmentSlot.MAINHAND), windBurst) == 1,
				"Mannequin must sanitize equipped mace");
		}

		// 7. ItemEntity
		ItemEntity dropped = new ItemEntity(level, 0, 0, 0, makeInjectedMace(breach, 4));
		helper.assertTrue(getRawEnchantCount(dropped.getItem()) == 0, "ItemEntity must sanitize dropped mace");

		// 8. Nested bundle -> shulker -> illegal mace
		ItemStack deepMace = makeInjectedMace(breach, 4, density, 3, windBurst, 2);
		ItemStack shulker = new ItemStack(Items.SHULKER_BOX);
		injectRawComponent(shulker, DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(deepMace)));
		ItemStack bundle = new ItemStack(Items.BUNDLE);
		injectRawComponent(bundle, DataComponents.BUNDLE_CONTENTS, new BundleContents(List.of(shulker)));
		MaceSanitizer.sanitizeStack(bundle);
		ItemStack outShulker = bundle.get(DataComponents.BUNDLE_CONTENTS).getItemUnsafe(0);
		ItemStack outMace = outShulker.get(DataComponents.CONTAINER).copyOne();
		helper.assertTrue(getRawEnchantCount(outMace) == 1 && getRawLevel(outMace, windBurst) == 1,
			"Nested bundle -> shulker -> mace must sanitize to Wind Burst I");

		// 9. Dropper & Dispenser
		BlockPos dropperPos = new BlockPos(1, 2, 3);
		helper.setBlock(dropperPos, Blocks.DROPPER.defaultBlockState().setValue(DropperBlock.FACING, Direction.EAST));
		BlockPos targetChestPos = new BlockPos(2, 2, 3);
		helper.setBlock(targetChestPos, Blocks.CHEST);
		DropperBlockEntity dropper = (DropperBlockEntity)level.getBlockEntity(helper.absolutePos(dropperPos));
		dropper.setItem(0, new ItemStack(Items.MACE));
		injectRawComponent(dropper.getItem(0), DataComponents.ENCHANTMENTS, makeEnchants(breach, 4));
		helper.setBlock(dropperPos.above(), Blocks.REDSTONE_BLOCK);
		// Check Hopper/Dropper/Chest safety net on tick isn't needed synchronously; verify via Dispenser/Dropper slot
		// Trigger via scheduled tick or direct test:
		ChestBlockEntity targetChest = (ChestBlockEntity)level.getBlockEntity(helper.absolutePos(targetChestPos));
		HopperBlockEntity.addItem(dropper, targetChest, dropper.getItem(0), Direction.WEST);
		helper.assertTrue(getRawEnchantCount(targetChest.getItem(0)) == 0, "Dropper->chest transfer must sanitize mace");

		// 10. Ender chest sanitize on startOpen
		ServerPlayer player = makeConnectedPlayer(helper, "EnderTester", false);
		try {
			ItemStack ecMace = new ItemStack(Items.MACE);
			player.getEnderChestInventory().setItem(0, ecMace);
			injectRawComponent(player.getEnderChestInventory().getItem(0), DataComponents.ENCHANTMENTS, makeEnchants(breach, 4));
			player.getEnderChestInventory().startOpen(player);
			helper.assertTrue(getRawEnchantCount(player.getEnderChestInventory().getItem(0)) == 0,
				"Ender chest must sanitize on open");
		} finally {
			removePlayer(helper, player);
		}

		helper.succeed();
	}

	@GameTest
	public void testCombatNoOneHitBypass(GameTestHelper helper) {
		var breach = ench(helper, Enchantments.BREACH);
		var density = ench(helper, Enchantments.DENSITY);
		var windBurst = ench(helper, Enchantments.WIND_BURST);
		var fireAspect = ench(helper, Enchantments.FIRE_ASPECT);
		var unbreaking = ench(helper, Enchantments.UNBREAKING);
		var mending = ench(helper, Enchantments.MENDING);
		var vanishing = ench(helper, Enchantments.VANISHING_CURSE);

		// Layer 4: EnchantmentHelper queries must sanitize BEFORE reading!
		ItemStack injected = makeInjectedMace(breach, 4, density, 5, windBurst, 3, fireAspect, 2, unbreaking, 3, mending, 1, vanishing, 1);
		helper.assertTrue(EnchantmentHelper.getItemEnchantmentLevel(breach, injected) == 0,
			"Breach must read as 0 even on raw-injected mace");
		helper.assertTrue(!EnchantmentHelper.hasTag(injected, EnchantmentTags.CURSE),
			"Curse tag must read false on raw-injected mace");
		helper.assertTrue(getRawEnchantCount(injected) == 1 && getRawLevel(injected, windBurst) == 1,
			"Raw-injected mace must be sanitized to Wind Burst I on first EnchantmentHelper read");

		ServerLevel level = helper.getLevel();
		ServerPlayer player = makeConnectedPlayer(helper, "CombatTester", false);
		BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
		player.setPos(pos.getX(), pos.getY(), pos.getZ());
		Pig pig = new Pig(EntityType.PIG, level);
		pig.setPos(pos.getX() + 1, pos.getY(), pos.getZ());
		level.addFreshEntity(pig);

		try {
			ItemStack combatMace = makeInjectedMace(fireAspect, 2, breach, 4);
			player.getInventory().getNonEquipmentItems().set(player.getInventory().getSelectedSlot(), combatMace);
			player.attack(pig);
			helper.assertTrue(pig.getRemainingFireTicks() <= 0, "Fire Aspect MUST NOT ignite target even on first hit!");
			helper.assertTrue(getRawEnchantCount(combatMace) == 0, "Mace must be sanitized after first attack!");

			Zombie zombie = new Zombie(EntityType.ZOMBIE, level);
			zombie.setPos(pos.getX(), pos.getY(), pos.getZ());
			Pig pig2 = new Pig(EntityType.PIG, level);
			pig2.setPos(pos.getX() + 1, pos.getY(), pos.getZ());
			level.addFreshEntity(zombie);
			level.addFreshEntity(pig2);
			zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.MACE));
			injectRawComponent(zombie.getMainHandItem(), DataComponents.ENCHANTMENTS, makeEnchants(fireAspect, 2, breach, 4));
			zombie.doHurtTarget(level, pig2);
			helper.assertTrue(pig2.getRemainingFireTicks() <= 0, "Mob's Fire Aspect MUST NOT ignite target even on first hit!");
			helper.assertTrue(getRawEnchantCount(zombie.getMainHandItem()) == 0, "Mob mace must be sanitized on attack!");

			pig2.discard();
			zombie.discard();
		} finally {
			pig.discard();
			removePlayer(helper, player);
		}

		helper.succeed();
	}

	@GameTest
	public void testRedTeamMenuOpenAndNestedBooksAndAnvilPickupGuard(GameTestHelper helper) {
		var breach = ench(helper, Enchantments.BREACH);
		var density = ench(helper, Enchantments.DENSITY);
		var windBurst = ench(helper, Enchantments.WIND_BURST);
		var unbreaking = ench(helper, Enchantments.UNBREAKING);
		ServerLevel level = helper.getLevel();

		// 1. Opening a chest containing a raw-injected illegal mace sanitizes it before display
		BlockPos chestPos = new BlockPos(1, 2, 1);
		helper.setBlock(chestPos, Blocks.CHEST);
		ChestBlockEntity chest = (ChestBlockEntity)level.getBlockEntity(helper.absolutePos(chestPos));
		chest.setItem(0, makeInjectedMace(breach, 4, density, 5));
		// Re-inject after setItem just to simulate /give chest[block_entity_data=...]
		injectRawComponent(chest.getItem(0), DataComponents.ENCHANTMENTS, makeEnchants(breach, 4, density, 5));
		ServerPlayer player = makeConnectedPlayer(helper, "MenuOpenTester", false);
		try {
			player.openMenu(chest);
			helper.assertTrue(getRawEnchantCount(chest.getItem(0)) == 1 && getRawLevel(chest.getItem(0), density) == 1,
				"Opening a chest menu must sanitize raw-injected maces before sending to client");
		} finally {
			removePlayer(helper, player);
		}

		// 2. Enchanted books inside nested shulker/bundle MUST NOT be touched
		ItemStack book = makeBook(breach, 4, density, 5, unbreaking, 3);
		ItemStack shulker = new ItemStack(Items.SHULKER_BOX);
		shulker.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(book)));
		ItemStack bundle = new ItemStack(Items.BUNDLE);
		bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(List.of(shulker)));
		MaceSanitizer.sanitizeStack(bundle);
		ItemStack outBook = bundle.get(DataComponents.BUNDLE_CONTENTS).getItemUnsafe(0).get(DataComponents.CONTAINER).copyOne();
		ItemEnchantments stored = outBook.get(DataComponents.STORED_ENCHANTMENTS);
		helper.assertTrue(stored != null && stored.size() == 3 && stored.getLevel(breach) == 4 && stored.getLevel(density) == 5,
			"Enchanted books inside nested containers must remain untouched");

		// 3. Anvil mayPickup returns false even if result slot were tampered with on an illegal combo
		Player survival = helper.makeMockPlayer(GameType.SURVIVAL);
		survival.experienceLevel = 50;
		AnvilMenu anvil = new AnvilMenu(0, survival.getInventory(), ContainerLevelAccess.NULL);
		anvil.getSlot(0).set(makeMace(density, 1));
		anvil.getSlot(1).set(makeBook(windBurst, 1));
		anvil.createResult();
		// Tamper result slot directly to simulate stale state
		anvil.getSlot(2).set(makeInjectedMace(density, 1, windBurst, 1));
		helper.assertTrue(!anvil.getSlot(2).mayPickup(survival),
			"Anvil mayPickup must refuse illegal tampered output / illegal inputs");

		// 4. Enchanting table offers nothing for already-enchanted Wind Burst I mace
		BlockPos tablePos = new BlockPos(3, 2, 3);
		helper.setBlock(tablePos, Blocks.ENCHANTING_TABLE);
		EnchantmentMenu enchMenu = new EnchantmentMenu(0, survival.getInventory(), ContainerLevelAccess.create(level, helper.absolutePos(tablePos)));
		enchMenu.getSlot(0).set(makeMace(windBurst, 1));
		enchMenu.getSlot(1).set(new ItemStack(Items.LAPIS_LAZULI, 64));
		enchMenu.slotsChanged(enchMenu.getSlot(0).container);
		for (int s = 0; s < 3; s++) {
			helper.assertTrue(enchMenu.costs[s] == 0 && enchMenu.enchantClue[s] == -1,
				"Wind Burst I mace must not be offered anything in enchanting table");
		}
		helper.assertTrue(!enchMenu.clickMenuButton(survival, 0),
			"Clicking disabled enchanting slot must fail and consume nothing");
		helper.assertTrue(enchMenu.getSlot(1).getItem().getCount() == 64, "Lapis must not be consumed");

		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void testRedTeamCrafterDropperDispenserTicks(GameTestHelper helper) {
		var breach = ench(helper, Enchantments.BREACH);
		var vanishing = ench(helper, Enchantments.VANISHING_CURSE);
		ServerLevel level = helper.getLevel();

		// 1. Dispenser triggered by redstone tick ejects sanitized mace
		BlockPos dispPos = new BlockPos(1, 2, 1);
		helper.setBlock(dispPos, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
		DispenserBlockEntity disp = (DispenserBlockEntity)level.getBlockEntity(helper.absolutePos(dispPos));
		disp.setItem(0, new ItemStack(Items.MACE));
		injectRawComponent(disp.getItem(0), DataComponents.ENCHANTMENTS, makeEnchants(breach, 4));
		helper.setBlock(dispPos.above(), Blocks.REDSTONE_BLOCK);

		// 2. Dropper triggered by redstone tick moves sanitized mace into adjacent chest
		BlockPos dropPos = new BlockPos(1, 2, 3);
		BlockPos dropChestPos = new BlockPos(2, 2, 3);
		helper.setBlock(dropPos, Blocks.DROPPER.defaultBlockState().setValue(DropperBlock.FACING, Direction.EAST));
		helper.setBlock(dropChestPos, Blocks.CHEST);
		DropperBlockEntity drop = (DropperBlockEntity)level.getBlockEntity(helper.absolutePos(dropPos));
		drop.setItem(0, new ItemStack(Items.MACE));
		injectRawComponent(drop.getItem(0), DataComponents.ENCHANTMENTS, makeEnchants(breach, 4));
		helper.setBlock(dropPos.above(), Blocks.REDSTONE_BLOCK);

		// 3. Crafter triggered by redstone tick combines two cursed maces -> zero curses!
		BlockPos craftPos = new BlockPos(1, 2, 5);
		BlockPos craftChestPos = new BlockPos(2, 2, 5);
		helper.setBlock(craftPos, Blocks.CRAFTER.defaultBlockState().setValue(
			net.minecraft.world.level.block.state.properties.BlockStateProperties.ORIENTATION,
			net.minecraft.core.FrontAndTop.fromFrontAndTop(Direction.EAST, Direction.UP)));
		helper.setBlock(craftChestPos, Blocks.CHEST);
		CrafterBlockEntity crafter = (CrafterBlockEntity)level.getBlockEntity(helper.absolutePos(craftPos));
		ItemStack cm1 = new ItemStack(Items.MACE);
		cm1.setDamageValue(200);
		injectRawComponent(cm1, DataComponents.ENCHANTMENTS, makeEnchants(vanishing, 1));
		ItemStack cm2 = new ItemStack(Items.MACE);
		cm2.setDamageValue(200);
		injectRawComponent(cm2, DataComponents.ENCHANTMENTS, makeEnchants(vanishing, 1));
		crafter.setItem(0, cm1);
		crafter.setItem(1, cm2);
		helper.setBlock(craftPos.above(), Blocks.REDSTONE_BLOCK);

		helper.runAfterDelay(10, () -> {
			// Verify dispenser spawned sanitized ItemEntity
			var items = level.getEntitiesOfClass(ItemEntity.class,
				new net.minecraft.world.phys.AABB(helper.absolutePos(dispPos.east())).inflate(2.0));
			helper.assertTrue(!items.isEmpty() && items.stream().allMatch(e -> !e.getItem().is(Items.MACE) || getRawEnchantCount(e.getItem()) == 0),
				"Dispenser-ejected mace must be sanitized");

			// Verify dropper inserted sanitized mace into chest
			ChestBlockEntity dropChest = (ChestBlockEntity)level.getBlockEntity(helper.absolutePos(dropChestPos));
			helper.assertTrue(dropChest.getItem(0).is(Items.MACE) && getRawEnchantCount(dropChest.getItem(0)) == 0,
				"Dropper-inserted mace must be sanitized");

			// Verify crafter crafted sanitized mace with zero curses
			ChestBlockEntity craftChest = (ChestBlockEntity)level.getBlockEntity(helper.absolutePos(craftChestPos));
			helper.assertTrue(craftChest.getItem(0).is(Items.MACE) && getRawEnchantCount(craftChest.getItem(0)) == 0,
				"Crafter-repaired mace must NOT carry Curse of Vanishing");

			helper.succeed();
		});
	}
}

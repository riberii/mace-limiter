# Enchantment Bypass Audit — `mace-limiter` (Minecraft 1.21.11)

> **Policy:** A `minecraft:mace` may have **no enchantments**, OR **exactly `minecraft:density` I**, OR **exactly `minecraft:wind_burst` I**.
> Whitelist only — every other enchantment (vanilla, datapack, or modded) is forbidden.
> Operators and creative players get **no exemption**.
> Never delete a mace; never consume inputs/XP/lapis on refusal.
>
> **Status:** Verified against real Minecraft 1.21.11 Mojang-mapped sources (`genSources` with Vineflower, Loom 1.20.2).

---

## Confirmed Design Decisions

1. **`minecraft:stored_enchantments` on maces:** Strip `DataComponents.STORED_ENCHANTMENTS` from `Items.MACE` only. Never touch `Items.ENCHANTED_BOOK`.
2. **Enchanting Table offering:** Offer `Density I` in every slot that would normally be available for a mace (`costs[j] > 0`), with normal XP level and lapis costs. Hover clue (`enchantClue`, `levelClue`) and actual result are both strictly `Density I` with zero bonus enchantments.
3. **Anvil `mace + mace`:** Allow when the result is legal (plain + plain, Density I + plain, Wind Burst I + plain). Refuse when the result would be illegal (Density + Wind Burst, Density I + Density I, Wind Burst I + Wind Burst I, or any illegal enchant), consuming nothing. Mace + Breeze Rod repair and renaming remain allowed.
4. **`fabric.mod.json` `environment`:** `"*"` so singleplayer testing works, with zero client code/entrypoints/mixins/packets so vanilla clients join dedicated servers without installing anything.
5. **Preserving `DataComponents.ENCHANTMENTS` default on `Items.MACE`:** Verified in `PatchedDataComponentMap` and `ItemStack.isEnchantable()` / `EnchantmentHelper.canStoreEnchantments()`. When stripping all enchantments from a mace, set `DataComponents.ENCHANTMENTS` to `ItemEnchantments.EMPTY` (which removes the patch cleanly and preserves the prototype default). Never call `remove(DataComponents.ENCHANTMENTS)`, as that stores `Optional.empty()` and permanently breaks enchanting/anvil/repair on the mace.

---

## Core Defense-in-Depth Strategy

1. **Layer 1 — Prevention (Source Blocking):** Stop illegal mace enchantments from being offered, crafted, rolled, or granted at the source without consuming inputs.
2. **Layer 2 — Central Sanitizer (`MaceSanitizer`):** Single idempotent helper that enforces the whitelist on an `ItemStack` (and recursively inside item containers `DataComponents.CONTAINER` and `DataComponents.BUNDLE_CONTENTS`, with a depth limit of 16). Preserves custom name, damage, repair cost, lore, and all non-enchantment components.
   - If both `minecraft:density` and `minecraft:wind_burst` are present → keep `wind_burst` I, remove `density`.
   - If `density` > I or `wind_burst` > I → clamp to I.
   - If empty after stripping → set `DataComponents.ENCHANTMENTS` to `ItemEnchantments.EMPTY` (restores default prototype, keeping the mace enchantable/anvilable).
   - Remove `DataComponents.STORED_ENCHANTMENTS` if present on a mace.
   - Never modifies enchanted books (`minecraft:stored_enchantments` on `minecraft:enchanted_book`).
3. **Layer 3 — Safety-Net Sanitization (Lazy, Zero World-Scan):** Sanitize whenever a mace is loaded, moved, opened, picked up, dropped, held, or used in combat/durability/XP events.
4. **Layer 4 — Combat & Effect Guarantee:** Sanitize before combat, damage, armor-bypass, smash, XP-repair (Mending), durability (Unbreaking), or death-drop (Curse of Vanishing) reads enchantments, so an illegal enchantment never takes effect even once.

---

## Bypass Matrix

### A. Enchanting & Item-Modification Stations

| Vector | How it can create/keep an illegal mace | Layer 1 (Source Block) | Layer 3/4 (Safety Net) |
|---|---|---|---|
| **Anvil** (`AnvilMenu`) | Applying illegal books (Breach, Smite, Bane, Fire Aspect, Unbreaking, Mending, Curse of Vanishing, modded/datapack), mixed books (e.g. Wind Burst I + Unbreaking where vanilla silently skips incompatible enchants), Density I + Density I → II, Wind Burst I + Wind Burst I → II, adding the second allowed enchant, illegal `mace + mace`, or creative-mode arbitrary enchanting (`player.hasInfiniteMaterials()`). | Mixin `AnvilMenu.createResult` (HEAD + RETURN): (1) When left is a mace and right is a book with `STORED_ENCHANTMENTS`, refuse if any stored enchant is disallowed, level != 1, or combined with left would be illegal. (2) When both inputs are maces, refuse if either input is illegal or combined result would be illegal; allow legal combos (plain + plain, Density I + plain, Wind Burst I + plain). (3) At RETURN, refuse if output is an illegal mace (catches creative-mode bypass). Keep renaming and Breeze Rod repair working. Guard `mayPickup` against stale/packet takes. Nothing consumed on refusal. | Sanitize output before pickup; sanitize inputs on inventory/menu transfer. |
| **Enchanting Table** (`EnchantmentMenu`) | Rolling Breach, Unbreaking, Fire Aspect, high-level Density (II–V), or *extra bonus enchantments* beyond the hover clue. | Mixin `EnchantmentMenu.getEnchantmentList`: for `Items.MACE`, return `List.of(new EnchantmentInstance(densityHolder, 1))` (or empty if `minecraft:density` is absent from the registry). Both `slotsChanged` (hover clue) and `clickMenuButton` (actual result) call this exact method, so every normally available slot (`costs[j] > 0`) offers `Density I` with normal XP level and lapis costs, matching clue and result with zero bonus enchantments. | Sanitize slot on change and result on click. |
| **Grindstone** (`GrindstoneMenu`) | Preserves curses (e.g. Curse of Vanishing) when disenchanting; could keep an already-illegal curse on a mace. | Allow disenchanting normally, sanitize the grindstone result so curses (and any other illegal enchants) are stripped too. | Sanitize inputs when placed and output before take. |
| **Smithing Table** (`SmithingMenu`) | No vanilla mace smithing recipe exists, but datapacks or mods could add a transform recipe that adds or preserves illegal enchantments. | Sanitize computed result stack in `SmithingMenu` (and refuse/sanitize if a smithing recipe produces an illegal mace). | Sanitize inputs on menu slot change. |
| **Crafting-Grid Repair** (`RepairItemRecipe`) | Repairing two maces in a 2×2 or 3×3 crafting grid combines them and carries over **curses** (e.g. Curse of Vanishing) and potentially other enchantments via data components / datapack recipes. | Sanitize result in `RepairItemRecipe.assemble` (and/or `CraftingMenu` / `CrafterBlock` output). Also keep illegal inputs from carrying curses through. | Sanitize output when moved/picked up/held. |
| **Crafter** (`CrafterBlock` / `CrafterMenu`) | Automated crafting-grid repair with two maces (carrying over curses) or custom datapack recipes outputting enchanted maces. | Sanitize result stack produced by `CrafterBlock.dispenseFrom` before ejecting or inserting into an adjacent container. | Sanitize on container insert / item entity spawn. |

### B. Commands, Packets & Operator/Creative Vectors

| Vector | How it can create/keep an illegal mace | Layer 1 (Source Block) | Layer 3/4 (Safety Net) |
|---|---|---|---|
| **`/enchant`** (`EnchantCommand`) | Operators/command blocks enchanting a held mace with illegal enchantments or levels > I. | Mixin `EnchantCommand`: reject illegal enchantments/levels/second-enchant on a mace with a command error; do not modify the mace. (No op exemption.) | Combat/tick-less safety net sanitizes even if another command bypasses it. |
| **`/give` with components** (`GiveCommand`) | Giving `mace[minecraft:enchantments={...}]`, or shulker boxes/bundles containing illegal maces via `CONTAINER` / `BUNDLE_CONTENTS`. | Sanitize stacks created in `GiveCommand` (recursively for nested containers) before adding to inventory or dropping. | Sanitize on player pickup, hotbar/equipment change, container open, combat. |
| **`/item modify` & `/item replace`** (`ItemCommands`) | Mutating an existing mace in a player or container slot with `set_enchantments`, `set_components`, `enchant_randomly`, etc., or replacing a slot with an illegal mace (or nested container). | Sanitize result in `ItemCommands` / loot modifier application when targeting players or block/entity slots. | Sanitize when item is moved, opened, held, dropped, or used. |
| **`/data merge` / `/data modify`** | Directly editing block entity, entity, or player NBT (`components."minecraft:enchantments"`) to inject an illegal mace. (Offline/arbitrary NBT mutation.) | Cannot cleanly block every raw NBT command path without side effects; handled by Layer 3 on load/access/move/use. *(Explicitly document in final report.)* | Sanitized when block entity/entity loads, container opens, hopper moves, player equips/attacks, or item drops. |
| **`/summon`** | Summoning an `item`, `zombie`, `armor_stand`, `item_frame`, `mannequin`, etc. with an illegal mace or a container holding one. | Sanitize on entity load/equipment set where practical. | Sanitized on entity load/spawn, drop, interaction, combat. |
| **Creative inventory packets** (`ServerboundSetCreativeModeSlotPacket`) | Creative clients can send arbitrary `ItemStack` components (illegal maces, or shulker boxes/bundles with illegal maces) directly to the server via `ServerGamePacketListenerImpl.handleSetCreativeModeSlot`. | Mixin `ServerGamePacketListenerImpl.handleSetCreativeModeSlot`: sanitize the incoming `ItemStack` recursively **before** placing it into the player's inventory or dropping it. No creative/op exemption. | Sanitize on subsequent slot move, hold, drop, or attack. |
| **Direct component/container packets** (`ServerboundContainerClickPacket`, etc.) | Moving an illegal mace (or bundle/shulker) from a chest/hopper/cursor. | Sanitize carried/clicked stacks before and after container clicks (`ServerGamePacketListenerImpl.handleContainerClick`) and sanitize every menu slot on open (`ServerPlayer.initMenu`). | Also sanitized on inventory move, hotbar select, and combat. |

### C. World Generation, Loot, Trades & Datapacks

| Vector | How it can create/keep an illegal mace | Layer 1 (Source Block) | Layer 3/4 (Safety Net) |
|---|---|---|---|
| **Loot tables & loot functions** (`enchant_randomly`, `enchant_with_levels`, `set_enchantments`, `set_components`, `copy_components`, trial chambers / vaults / ominous vaults / custom chest loot) | Vaults, ominous vaults, fishing, archaeology, or datapack loot tables rolling or injecting illegal maces (or containers holding them). | Sanitize output in `LootTable` item generation (or `LootItemFunction` / `LootPool` output collection) so loot tables never emit illegal maces, even via `set_components` or `copy_components`. Also check `LootTable.fill` for containers. | Sanitize when loot container is opened or broken. |
| **Datapacks** (custom enchantments, enchantment tags, `#enchantable/melee_weapon`, `#enchantable/mace`, `#in_enchanting_table`, recipes, trades, loot tables) | Adding custom enchantments targeting maces (including via 1.21.11's `#enchantable/melee_weapon` tag), adding `wind_burst` to enchanting table, or adding crafting/smithing recipes. | Whitelist (`minecraft:density` I or `minecraft:wind_burst` I only) automatically blocks all custom/datapack enchantments without needing to know their IDs. Enchanting table still only allows `Density I`. | Sanitizer applies the exact same whitelist everywhere. |
| **Villager trades & Wandering Trader** (`MerchantResultSlot` / `MerchantOffer` / `VillagerTrades`) | Custom trades (datapacks, commands, mods) selling enchanted maces or containers containing illegal maces. (Vanilla librarians still sell enchanted books normally.) | Sanitize `MerchantOffer` result / `Villager` trade output when generated or taken. Do **not** alter enchanted books offered by librarians. | Sanitize on trade pickup into inventory. |
| **Mob equipment & drops** (`Mob.populateDefaultEquipmentSlots`, `enchantSpawnedWeapon`, `LivingEntity.dropFromLootTable`, `dropAllDeathLoot`) | Mobs spawning with enchanted maces (or picking up dropped illegal maces), custom spawned mobs, and dropping them on death. | Sanitize in `Mob.enchantSpawnedWeapon` / `setItemSlot` and loot generation. | Sanitize before `Mob.doHurtTarget` (so mobs cannot hit with illegal enchants even for one hit) and on item drop/pickup. |

### D. Storage, Logistics, Entities & 1.21.9–1.21.11 Additions

| Vector | How it can create/keep an illegal mace | Layer 3 (Lazy Sanitization) |
|---|---|---|
| **Hoppers & Hopper Minecarts** (`HopperBlockEntity`) | Moving illegal maces (or containers holding them) between inventories without a player opening them. | Sanitize stacks transferred by `HopperBlockEntity` (`addItem` / `tryMoveInItem` / `tryTakeInItemFromSlot`). |
| **Droppers & Dispensers** (`DispenserBlock`, `DropperBlock`) | Dispensing, dropping, or injecting illegal maces into adjacent containers or onto entities (e.g. equipping a mob/armor stand). | Sanitize stack inside `DropperBlock.dispenseFrom` and `DispenserBlock.dispenseFrom` before firing/inserting. |
| **Item Frames & Glow Item Frames** (`ItemFrame`) | Storing an illegal mace inside an item frame (persisted in chunk data) to hide/transfer it. | Sanitize in `ItemFrame.setItem` and when loaded from NBT (`readAdditionalSaveData` / entity load). |
| **Armor Stands** (`ArmorStand`) | Holding/displaying an illegal mace in mainhand/offhand (or armor slots via commands). | Sanitize on `setItemSlot` / entity load / interaction swap. |
| **Mannequins** (`minecraft:mannequin`, added 1.21.9) | Player-like living entity that can hold/equip maces and take part in combat. | Covered by `LivingEntity` / entity load / `setItemSlot` / `doHurtTarget` sanitization. |
| **Shelves** (`ShelfBlock` / `ShelfBlockEntity`, added 1.21.9) | Holds up to 3 item stacks per block; supports single-item swap and powered hotbar swap via `ShelfBlockEntity.swapItemNoUpdate`. | Sanitize in `ShelfBlockEntity.loadAdditional`, `applyImplicitComponents`, and `swapItemNoUpdate`. |
| **Copper Chests & Copper Golems** (`CopperChestBlock` / `TransportItemsBetweenContainers`, added 1.21.9) | Copper chests store items; Copper Golems autonomously move items via `TransportItemsBetweenContainers.pickUpItems` / `putDownItem`. | Covered by `LivingEntity.setItemSlot` (for golem hands), `HopperBlockEntity`/container open, and `TransportItemsBetweenContainers` / block entity load sanitization. |
| **Dropped Items** (`ItemEntity`) | Illegal maces (or shulkers/bundles containing them) dropped on the ground, via `/summon`, chest breaks, death, etc. | Sanitize in `ItemEntity.setItem` / spawn / load and on `ItemEntity.playerTouch` (pickup). |
| **Shulker Boxes & Nested Containers** (`DataComponents.CONTAINER`) | Placing illegal maces inside shulker boxes (or chests/barrels/hoppers with `CONTAINER` data), nesting inside bundles or other containers. | `MaceSanitizer.sanitizeStack` walks `DataComponents.CONTAINER` (and `DataComponents.BUNDLE_CONTENTS`, depth cap 16) whenever the outer stack is sanitized, moved, picked up, dropped, or opened. *Note:* raw `DataComponents.BLOCK_ENTITY_DATA` NBT on placed container items is not parsed on the item stack itself; it is sanitized as soon as the container is opened (`ServerPlayer.initMenu`), chunk-loaded, dispensed, hopper-transferred, or the item is dropped/picked up/used. |
| **Bundles** (`DataComponents.BUNDLE_CONTENTS`) | Hiding illegal maces inside bundles (or bundles inside bundles / shulker boxes). | `MaceSanitizer.sanitizeStack` walks `DataComponents.BUNDLE_CONTENTS` with depth cap 16 whenever the outer stack is set, moved, picked up, dropped, or opened. |
| **Ender Chests** (`PlayerEnderChestContainer`) | Storing illegal maces (or shulker boxes/bundles) in ender chest across sessions or before mod install. | Sanitize all ender chest slots on player login and when opened/clicked. |
| **Chest Boats / Chest Minecarts / Llamas / Donkeys / Mules / Allays / Foxes / Dolphins / Piglins** | Other item-holding entities moving or storing maces. | Covered by entity load / container open / `setItemSlot` / item drop hooks; verify any special inventory classes in `genSources`. |
| **Decorated Pots, Chiseled Bookshelves, Vaults** | Decorated pots can hold 1 stack (including a mace); vaults hold loot tables. (Chiseled bookshelves only hold books.) | Sanitize decorated pot on load/insert/break; vaults covered by loot table sanitization. |

### E. Persistence, Cold Data & Other Mods

| Vector | How it can create/keep an illegal mace | Handling & Limits |
|---|---|---|
| **Offline player data** (`world/playerdata/*.dat`) | Existing players who logged off with illegal maces in inventory, ender chest, cursor, or nested containers. | Sanitized immediately on login (`PlayerList.placeNewPlayer` / `readAdditionalSaveData`) before the player can act, attack, or open menus. **Cold offline `.dat` files are not scanned/rewritten on disk while the player is offline** (avoids disk corruption risk and world-scan overhead). |
| **Unloaded chunks** (region files) | Existing chests, shulkers, item frames, armor stands, dropped items, shelves, copper chests, hoppers, etc. in unloaded chunks. | **Not scanned while unloaded.** Sanitized lazily on chunk/entity/block-entity load (`ServerEntityEvents` / `ServerBlockEntityEvents` / NBT load) and again when opened or moved. |
| **Other mods writing components directly** | Mods calling `ItemStack.enchant(...)`, `EnchantmentHelper.updateEnchantments(...)`, `EnchantmentHelper.setEnchantments(...)`, `ItemStack.set(DataComponents.ENCHANTMENTS, ...)`, `ItemStack.applyComponents(...)`, or mutating `PatchedDataComponentMap` directly. | Fast-path guard in `ItemStack.set` / `applyComponents` / `enchant` (only runs when `this.is(Items.MACE)` and `type == DataComponents.ENCHANTMENTS` — two reference checks for non-maces). **Limit:** A mod that mutates `PatchedDataComponentMap` internals via reflection/mixin or uses `Unsafe` could bypass Layer 1, so Layer 3/4 (inventory, move, pickup, combat, durability, XP) still catches and sanitizes it before it can take effect. |
| **Modded item-transfer APIs** (e.g. Fabric Transfer API) | Pipes/storage mods inserting or extracting stacks directly from `Container` / `Storage`. | Layer 3/4 catches on player pickup, menu open, hold, drop, and combat; we will check if hooking `Container.setItem` / block entity load is clean and low-overhead without hurting TPS. |

---

## Combat, Durability & Lifecycle Guarantees (No One-Hit Bypass)

Even if an illegal mace were somehow injected into a player's or mob's hand on the very tick of an action:

1. **Before Attack / Smash:** Sanitize attacker's weapon/mainhand/offhand at the start of `Player.attack` and `Mob.doHurtTarget` (covers mobs & mannequins).
2. **Enchantment Effect Queries:** Sanitize any `Items.MACE` at the start of `EnchantmentHelper.getItemEnchantmentLevel`, both `runIterationOnItem` overloads, `hasTag`, and `getRandomItemWith` — covering melee damage, armor effectiveness (Breach), fall-based damage (Density), post-attack effects (Fire Aspect, Wind Burst), durability (Unbreaking), XP repair (Mending), and curses (Curse of Vanishing).
3. **Durability (`processDurabilityChange`)**: Sanitize before Unbreaking is evaluated (`ItemStackMixin`).
4. **Death Drops (`dropAll` / `dropAllDeathLoot` / `dropEquipment`)**: Sanitize before Curse of Vanishing deletes the mace on death.
5. **Pickup, Open & Hold**: Sanitize on `ItemEntity.playerTouch`, `ServerPlayer.initMenu`, selected hotbar slot change, and `Inventory` / `LivingEntity.setItemSlot`.

# Mace Limiter

**A server-side Fabric mod that enforces strict mace enchantment restrictions in Minecraft 1.21.11.**

Mace Limiter prevents players from obtaining or using unauthorized mace enchantments, even through common vanilla mechanics, commands, item transfers, and various bypass attempts.

Designed for multiplayer servers, the mod requires installation only on the server. Vanilla clients can join without installing anything.

## Features

- **Strict enchantment whitelist:** Only Density I and Wind Burst I are permitted on maces.
- **Automatic sanitization:** Removes illegal enchantments and normalizes enchantment levels.
- **Enchanting table restrictions:** Maces can only receive Density I through the enchanting table.
- **Anvil restrictions:** Blocks illegal enchantments, incompatible combinations, and unauthorized upgrades without consuming items or experience.
- **Recursive container protection:** Handles nested containers, including bundles and shulker boxes.
- **Command protection:** Sanitizes items obtained through `/give`, `/item replace`, and other supported command paths.
- **Lifecycle protection:** Checks items during player login, chunk loading, entity loading, inventory interactions, and item transfers.
- **Combat protection:** Prevents illegal enchantments from affecting combat calculations through supported vanilla paths.
- **Vanilla compatibility:** No client-side installation, custom packets, or client modifications required.

## Enchantment Rules

| Enchantment | Allowed level | Result |
|---|---:|---|
| Density | I | Allowed |
| Wind Burst | I | Allowed |
| Breach | None | Removed |
| Fire Aspect | None | Removed |
| Sharpness | None | Removed |
| Smite | None | Removed |
| Other enchantments | None | Removed |

### Combination Rules

- Density I and Wind Burst I cannot coexist on the same mace.
- When both are present, Wind Burst I takes priority.
- Enchantments exceeding the permitted level are clamped to level I.
- Enchanted books are unaffected.
- Non-mace equipment retains its normal enchantment behavior.

## Requirements

| Component | Requirement |
|---|---|
| Minecraft | 1.21.11 |
| Fabric Loader | 0.20.1 or newer |
| Fabric API | 0.141.7+1.21.11 or compatible |
| Java | 21 or newer |

## Installation

1. Install Fabric Loader on your Minecraft 1.21.11 dedicated server.
2. Install a compatible Fabric API version.
3. Download the latest Mace Limiter release.
4. Place the Mace Limiter JAR inside your server's `mods/` directory.
5. Start or restart the server.

**Required server mods:**
- `mace-limiter-1.0.0.jar`
- `fabric-api-0.141.7+1.21.11.jar`

Clients do not need Mace Limiter or Fabric API specifically for this mod.

## Verification & Testing

Mace Limiter has undergone automated Fabric GameTests and a dedicated server boot test.

**Latest verification results:**

- 13/13 Fabric GameTests passed.
- Dedicated server boot test completed successfully.
- Zero Mace Limiter-related mixin warnings or errors during the verified boot.
- Java 21 production bytecode.
- Remapped production JAR.

### Tested Areas

- Enchantment whitelist and level normalization.
- Direct ItemStack component modifications.
- Anvil restrictions and item preservation.
- Enchanting table behavior.
- Grindstone and crafting-grid repairs.
- `/enchant`, `/give`, and `/item replace`.
- Creative inventory packet sanitization.
- Loot tables and merchant offers.
- Hoppers, shelves, decorated pots, item frames, and armor stands.
- Bundles and nested shulker boxes.
- Combat-related enchantment enforcement.
- Dispensers, droppers, and crafters.
- Red-team tests involving direct component injection.

## Known Limitations

Mace Limiter uses layered sanitization rather than continuously scanning every world file.

The following limitations are intentional:

- Offline player data and unloaded chunks are not scanned directly on disk. They are sanitized when loaded or accessed through supported lifecycle hooks.
- Raw block-entity data inside an unplaced container item is not immediately inspected. Sanitization occurs when the container enters supported placement, loading, transfer, or interaction paths.
- `/data merge` and `/data modify` are not intercepted at command execution time. Resulting items are sanitized when they enter supported handling paths.
- Mods that bypass normal ItemStack APIs using reflection or Unsafe may bypass the initial sanitization layer.
- Some third-party storage integrations and AI-driven interactions have not undergone complete live multiplayer testing.

### Not Yet Fully Verified In-Game

- Actual vanilla-client GUI hover rendering and multiplayer packet round-trips.
- Live villager and wandering-trader interaction flows.
- Copper Golem AI item transfers.
- Real in-world Ominous Vault loot generation.
- Third-party storage and transfer mod integrations.
- Actual synthetic datapack enchantment integration tests.

These areas should be considered unverified rather than guaranteed compatible.

## Building From Source

Clone the repository:

```bash
git clone https://github.com/riberii/mace-limiter.git
cd mace-limiter
```

Build the mod:

```bash
./gradlew build
```

Run automated GameTests:

```bash
./gradlew runGameTest
```

On Windows:

```powershell
.\gradlew.bat build runGameTest --no-daemon
```

The production JAR is generated under:

```text
build/libs/
```

## Compatibility

| Environment | Support |
|---|---|
| Dedicated Fabric server | Yes |
| Vanilla clients | Yes |
| Singleplayer testing | Yes |
| Minecraft 1.21.11 | Verified |
| Other Minecraft versions | Not verified |
| Other mod loaders | Not supported |

## License

See the repository's license file for distribution and modification terms.

---

**Mace Limiter**  
*Strict mace enchantment enforcement for Fabric servers.*

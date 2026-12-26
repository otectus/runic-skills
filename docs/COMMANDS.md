# Commands Reference

Runic Skills registers **9 top-level commands** (each also accessible under the `/runicskills <command>` alias, e.g., `/runicskills skillsreload`, `/runicskills powers list mark`) plus nested feature trees under `/skills`.

---

## Permission Legend

| Level | Meaning |
| :---: | :--- |
| **`0`** | Any player (multiplayer & singleplayer) |
| **`2`** | Server Operator (OP level 2+) or singleplayer with cheats enabled |
| **`Console / Cmd Block`** | OP `2` **non-player source only** (server console or command block; rejected if run by an in-game player) |

---

## Core Skill & Progression Commands

### `/skills <player> <skill> <action>`

Read or modify a player's level in any of the 10 registered skills (`strength`, `constitution`, `dexterity`, `endurance`, `intelligence`, `building`, `wisdom`, `magic`, `fortune`, `tinkering`).

| Subcommand | Perm | Arguments | Effect |
| :--- | :---: | :--- | :--- |
| `/skills <player> <skill> get` | `2` | `<player>`, `<skill>` | Prints the player's current level in `<skill>` |
| `/skills <player> <skill> set <level>` | `2` | `<level>` (`>= 1`) | Sets `<skill>` level cleanly and syncs capabilities |
| `/skills <player> <skill> add <level>` | `2` | `<level>` (`>= 1`) | Adds `<level>` points to `<skill>` (respecting caps) |
| `/skills <player> <skill> subtract <level>` | `2` | `<level>` (`>= 1`) | Subtracts `<level>` points from `<skill>` (floor `1`) |

### `/listskills <player>`

| Perm | Effect |
| :---: | :--- |
| `2` | Lists all 10 skill levels for `<player>` plus their combined global level |

### `/respec [player]`

| Subcommand | Perm | Effect |
| :--- | :---: | :--- |
| `/respec` | `0` (player) | Self-service full reset of your own progression (all skills back to `1`, passives/perks/Powers/cooldowns cleared, over-budget perk freezes cleared) |
| `/respec <player>` | `2` | Resets all skills, passives, perks, Powers, and cooldowns for `<player>` cleanly, firing `RespecEvent`, refreshing FTB Quests, and syncing updates |

### `/globallimit <level>`

| Perm | Arguments | Effect |
| :---: | :--- | :--- |
| `2` | `<level>` (`32..99999`) | Updates `playersMaxGlobalLevel` server-wide, persists it, and syncs clients |

### `/updateskilllevel <level>`

| Perm | Arguments | Effect |
| :---: | :--- | :--- |
| `Console / Cmd Block` | `<level>` (`2..1000`) | Updates `skillMaxLevel` server-wide; restricted to server console or command blocks |

---

## Titles & Powers Commands

### `/titles <player> <title> set <true|false>`

| Perm | Arguments | Effect |
| :---: | :--- | :--- |
| `2` | `<player>`, `<title>` (registered ID), `true` \| `false` | Grants or revokes a title (including revocable titles such as `administrator`) |

### `/powers`

Manage or inspect the 115 Tiered Powers (Marks, Seals, Crowns).

| Subcommand | Perm | Effect |
| :--- | :---: | :--- |
| `/powers list [mark\|seal\|crown]` | `2` | Lists all registered Powers (or only the specified tier), badging `[equipped]` and `[disabled]` |
| `/powers view` | `2` (player) | Shows the running player's equipped Marks, Seals, and Crown slot summary |
| `/powers equip <power>` | `2` (player) | Equips `<power>` (validating prerequisites, slots, disabled status, and Power Point budget) |
| `/powers unequip <power>` | `2` (player) | Unequips `<power>` (also accepts an unavailable/removed Power ID to free an orphaned slot) |

---

## Locks, Gates & Pack Mule Commands

### `/registeritem <skill> <level>`

| Perm | Arguments | Effect |
| :---: | :--- | :--- |
| `2` (player) | `<skill>`, `<level>` (int) | Modifies `config/RunicSkills/runicskills.lockItems.json5` for your held main-hand item: adds/updates `<skill>` to `<level>` (or passes `0` to remove that requirement) and reloads locks live |

### `/skills locks`

Inspect and manage item, block, spell, and Universal Automatic Gates.

| Subcommand | Perm | Effect |
| :--- | :---: | :--- |
| `/skills locks inspect [action]` | `0` (player) | Shows held-item lock decisions (default `USE`, or any `LockAction`: `use`, `attack`, `equip`, `craft`, `take`, `mine`, etc.), matched rules, and whether Runic Skills allows the action |
| `/skills locks inspect block [pos\|id]` | `0` | Inspects the block you are looking at (or specified block position/ID), showing winning layer, typed rules, and inference notes |
| `/skills locks inspect spell <id> [level]` | `0` | Checks spell gate requirements at `<level>` (`1..100`, default `1`) |
| `/skills locks explain <target>` | `2` | Explains the exact winning layer, rejected alternatives, and inference evidence for `<target>` (`namespace:id`) |
| `/skills locks coverage` | `2` | Prints summary counts of active gate sources, domains, authored rules, and generated automatic-gate breakdowns by namespace and role |
| `/skills locks preview` | `2` | Builds a staged preview catalog of automatic gates without publishing it, returning a short `<token>` |
| `/skills locks apply-preview <token>` | `2` | Publishes the staged preview catalog matching `<token>` |
| `/skills locks representation` | `0` | Shows active stack-representation mode (`RUNIC` / `EXTERNAL_DELEGATED` / `UNSUPPORTED_OVERLAP`), detected participants (version & SHA-256), per-operation owners (`save`/`packet`/`creative`/`capacity`/`menus`/`wrappers`), selected vs verified merged hooks, representable bounds, and `runicskills:stack_wire` signature |
| `/skills locks audit` | `2` | Exports the resolved gate audit across loaded registries and recipes (no player data) to `debug/runicskills-locks.json` |

### `/skills packmule`

| Subcommand | Perm | Effect |
| :--- | :---: | :--- |
| `/skills packmule status [player]` | `0` (`2` for another player) | Reports learned vs effective Pack Mule rank, active tier cap (`64 / 128 / 192 / 256` or deferred provider notice), recovery vs unresolved item counts, and retained over-limit cargo |
| `/skills packmule normalize [player]` | `0` (`2` for another player) | Safely splits oversized stacks in inventory back within the active rank limit (deferred notice when a foreign provider owns stack limits) |
| `/skills packmule retry [player]` | `0` (`2` for another player) | Idempotently re-attempts delivery of unresolved recovery records (`runicskills:pack_mule_unresolved`) when inventory space or stack capacity allows |

---

## Diagnostics, Tinkers & Reload Commands

### `/skills integrations`

| Subcommand | Perm | Effect |
| :--- | :---: | :--- |
| `/skills integrations status` | `0` | Prints active/unavailable/disabled/omitted status for loaded mod integrations (including ParCool `v3_verified` / `v4_verified` / `unsupported_version` hook counts, Epic Fight / Epic ParCool coexistence summaries, and on 1.21.1 NeoForge `EXCLUDED` rows for `OmittedIntegrations`) |
| `/skills integrations features [id]` | `0` | Without an id, counts the perks, passives, Powers and titles that are native, use a standalone fallback or are unavailable, with one line per cause. With an id, gives the state and reason for that feature. See [Feature Availability](FEATURE_AVAILABILITY.md) |
| `/skills integrations validate` | `2` | Runs strict compatibility checks and prints granular capability & hook-verification evidence (`parcool.*` and `epicfight.*` entries alongside four-mod capabilities) |
| `/skills integrations dump` | `2` | Writes detailed integration diagnostics (including `parcool` and `epicfight` capability objects, with zero private player data) to `debug/runicskills-integrations.json` |
| `/skills integrations explain <player> <action>` | `2` | Explains how active integration rules evaluate `<action>` on `<player>`'s held item |
| `/skills integrations inspect hand` | `0` (player) | Inspects existing held-item requirements and integration claims on the item in hand |
| `/skills integrations report` *(**1.21.1 NeoForge only**)* | `2` | Writes the machine-readable compatibility & mixin-audit report (including `stack_representation_detail`, `parcool_detail`, and `epicfight_detail`) to `debug/runicskills-integration-status.json` |

### `/skills tinkers` *(1.20.1 Forge)*

*(On 1.21.1 NeoForge, the command subtree stays registered for command-script compatibility but prints that Tinkers' Construct is `EXCLUDED`.)*

| Subcommand | Perm | Effect |
| :--- | :---: | :--- |
| `/skills tinkers inspect <player>` | `2` | Inspects `<player>`'s active Tinkers' Construct tool definitions, materials, roles, and workshop focus state |
| `/skills tinkers workshop focus` | `0` (player) | Claims Workshop Focus on the nearest Tinkers' Smeltery/Foundry controller within `tconstructWorkshopFocusRadius` (`16` blocks default) |
| `/skills tinkers workshop release` | `0` (player) | Releases your active Workshop Focus |
| `/skills tinkers compat` | `0` | Prints per-capability Tinkers' Construct compatibility status and reason strings |

### `/skillsreload`

| Perm | Effect |
| :---: | :--- |
| `2` | Re-reads all `ConfigHolder`-backed `.json5` files in `config/RunicSkills/`, rebuilds perk requirements & item locks, updates automatic gates, clamps active `perkSwapCooldownTicks` timers on online players immediately, and syncs connected clients live |

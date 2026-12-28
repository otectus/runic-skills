# Runic Skills — NeoForge 1.21.1 edition

An RPG-style progression mod for Minecraft 1.21.1 on NeoForge. Spend earned vanilla XP to level ten skills, unlock perks and passives, gate equipment behind skill thresholds, and earn titles for world milestones.

**This branch is the NeoForge 1.21.1 edition (2.5.4)**: a native port brought to full parity with
the Forge 1.20.1 `2.5.4` release (549 core + ParCool perks across optional integrations, 41 passives,
115 Powers). Where it differs, and why, is recorded item by item:

* [NeoForge 1.21.1 parity ledger](docs/NEOFORGE_1_21_1_PARITY.md) — content, platform mapping, every mixin, network, Pack Mule;
* [`compat/neoforge-1.21.1.json`](compat/neoforge-1.21.1.json) — every integration's status and exact artifacts (generated, checked on every build);
* [moving a Forge 1.20.1 world](docs/MIGRATING_TO_NEOFORGE_1_21_1.md) — what is imported automatically and what is not;
* [validation report](docs/VALIDATION_NEOFORGE_1_21_1.md) — what was run, against which artifacts, and what remains unverified.

The notes below for 2.4.0 and earlier describe the Forge 1.20.1 line, which this edition ports (see the root repository for Forge 1.20.1 `2.5.4`).

**2.5.4:** parity with Forge `2.5.4` — fixes `LockGen` false-positive gear locks on crafting templates and ingredients without un-locking real gear or dragon barding; permits `Sneak + Right-Click` rod preparation on `handson_fishing:rod` while keeping casting blocked; and harmonizes dragon perks (*Dragon Slayer*, *Mythic Fortitude*, *Draconic Fury*, *Dragon Heart*, *Dragon Lore*, *Beast Tamer*, *Dragon Breath Shield*) with `PartEntity` resolution and platform-aware `any_of` availability so *Draconic Fury* and *Dragon Heart* work natively with Ice and Fire on NeoForge 1.21.1. Protocol `23`, unchanged.

**2.5.3:** offers only the perks, passives, Powers and titles that work with the mods on your server. When a mod is removed, what depended on it is suspended and returns with the mod. Nine features have a standalone behaviour instead ([what each one needs](docs/FEATURE_AVAILABILITY.md)). Also stops log spam from titles that name missing content and from several integration fallbacks. Protocol `23` requires updating both clients and servers.

**2.5.2:** adds **ParCool `3.4.3.3-NF`** optional action gating and stamina passives alongside **ParCool `4.0.2.0`** Skill Tree takeover (`parcool_castaway` and `parcool_fast_run_speed` kept cleanly dormant on `3.4.3.3-NF` with `4 -> 3 -> 4` saved rank retention); integrates **Epic Fight** (`21.18.0`) and **Official Epic ParCool** coexistence (pre-stamina attack/skill/guard item gates, mid-swing swap backstop, multi-target sweep primary-proc deduplication, `DodgeSuccessEvent` -> *Phantom Strike*, *Titan's Grip* two-handed support, and single stamina pool arbitration); fixes budget-exempt ParCool perks bypassing `perkSwapCooldownTicks` and `PerkGroupManager`, adds localized swap-cooldown tooltips, footer countdown badge, rate-limited notices, and live `/skillsreload` clamping across all 17 locales; classifies Dungeons And Combat scepters as spell foci; and expands `/skills integrations status|validate|dump|report`. Protocol **22** + `runicskills:stack_wire`.

**2.5.1:** unified `StackRepresentationProvider` negotiation and early `runicskills:stack_wire` handshake (delegating cleanly to Bigger Stacks `1.21.1-1.0.2`, AllStacksInfinite `14.1.0.11`, Bigstacks `2.0.0`, Stackcraft `1.21.1-0.6.0`, and Stack Size Tweaks `0.3.4+1.21`; coexisting with Numismatic Overhaul `2.0.0`/`2.0.1`/`4.0.0` and Upstack `1.0.1` under `RUNIC`), independent `runicskills:count` sidecar migration across provider transitions, bounded recovery & `/skills packmule retry`, proportional Numismatic `Haggler` coin discounts + second-customer reputation fix, FTB Quests linear unlock/refresh, Ars Nouveau Tier `1/12/22` Magic floors, Apothic Enchanting Lore table perks, `ConvergencePerk#tryAward`, MCA: Reputation `0.7.3` API v2 with custom/datapack ladder support, and client teardown `Level` retention fix in `OreDetectorRenderer`. Protocol **21** + `runicskills:stack_wire`.

**2.4.0:** hooks for the RunicClasses class layer — per-player skill and global caps, perk and Power
availability by class, the `class` level-up cause, a level-up discount hook and `RespecEvent`. Nothing
changes unless an addon installs them. Protocol 19, unchanged.

**2.3.0:** Immersive Smithing, Tanning, Jewelry, Enchanting and Apotheosis are integrated when installed —
each optional and switchable live — with reviewed station, tool, jewelry and ritual gates, station-made gear
paying the crafting and Enchanting Lore perks, nineteen perks, four Artisan Powers and four titles. Protocol 19.

**2.2.2:** every perk, passive, skill-rank and Power icon is redrawn as shaded full-colour art at
the same size and file names.

**2.2.1:** Runic Skills now coexists with Bigger Stacks instead of fighting it for the stack count,
resolves item, block and spell gates through a typed seam, and gates unconfigured content
automatically — on by default, and reviewable before it reaches a live world with
`/skills locks preview`, `/skills locks explain` and `/skills locks coverage`. Iron's Spells 'n
Spellbooks moves to **3.16.3**, with spellbooks gated by capacity rather than by name and spells
gated separately from the book holding them. Apprentice's Codex is integrated. Protocol **18**
requires matching client and server builds.

**2.2.0:** Pack Mule raises ordinary player stacks to 128/192/256. The config editor now commits
a detached draft with visible failure and conflict handling. Progression presets can let every
skill reach its cap, and clients receive the server’s resolved equipment requirements.
Use `/skills locks inspect`, `/skills locks audit`, and `/skills packmule status` for diagnostics.

![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-62B47A)
![NeoForge 21.1.265+](https://img.shields.io/badge/NeoForge-21.1.265%2B-E68A00)
![Java 21](https://img.shields.io/badge/Java-21-F89820)
![License Apache-2.0](https://img.shields.io/badge/License-Apache--2.0-blue)

Forked from JustLevelingFork in v0.9.0, rebranded and reworked as Runic Skills in v0.9.1. First stable 1.0.0 release shipped the consolidated 0.9.x feature set (item-lock master toggle, perk/passive kill switches, perk-group datapacks) plus the tooltip-matches-enforcement fix. The magic tree grew across the 1.0.x and 1.2.x line — 78+ perks across Iron's Spells 'n Spellbooks (46), Apotheosis + Apothic Attributes (12), Ars Nouveau (11), and cross-mod synergies that activate only when multiple source mods are installed together. **1.1.0 ships the dedicated-server safety refactor** (YACL is now genuinely optional on servers — pre-1.1.0 the README claimed this but the code crashed at boot), the L2Tabs class-load fix, and a triage of CurseForge user reports including the `/globallimit` command bug and the Scholar/enchantment-hiding side effect. **1.2.0** introduces a public Forge event API (`SkillLevelUpEvent`, `PassiveLevelUpEvent`, `PerkToggleEvent.Pre`/`Post`, `TitleEarnedEvent`) so external Java mods and KubeJS scripts can hook level changes without reflection, plus four deferred-backlog perks (Apothic Apprentice, Gem-Threaded Armor, Spellsocket, Resonant Affixes), per-integration master-toggle booleans, tooltip word-wrap at GUI scale 4, named-layer HUD overlays so resource packs can relocate them, and bulk-level passives via Shift/Ctrl/Alt-click. **1.3.0** ships two data-driven features authors have been asking for: a custom-skill-visuals datapack layer (override per-skill overview/detail/background art via `data/<ns>/runicskills/skill_visuals/*.json` with full `namespace:path` ResourceLocation support) and an FTB Quests integration that registers six native task types (`skill_level`, `global_level`, `perk_rank`, `passive_level`, `title_unlocked`, `title_selected`) wired through an isolated quest bridge so the mod boots cleanly without FTB Quests installed; KubeJS perk/passive helpers also accept arbitrary `namespace:path` texture ids now. **1.5.0** trims the perk roster to match the target Runecraft pack — **all Botania, Blood Magic, and Enigmatic Legacy perks (and their integrations / lock providers) have been removed** — and fully wires Apotheosis: the APOTHEOSIS_WISDOM enchantment-cap perk is live, and socketing a gem now requires a Fortune level scaled by the gem's rarity (config toggle `apothEnableGemRarityGating`, default on). See [`CHANGELOG.md`](CHANGELOG.md) for the full breakdown.

---

## Table of contents

- [Overview](#overview)
- [Skills](#skills)
- [Perks, passives, and titles](#perks-passives-and-titles)
- [Controls](#controls)
- [Installation](#installation)
- [Supported mod integrations](#supported-mod-integrations)
- [Commands](#commands)
- [Configuration](#configuration)
- [Custom skill visuals](#custom-skill-visuals)
- [FTB Quests integration](#ftb-quests-integration)
- [Version matrix](#version-matrix)
- [Building from source](#building-from-source)
- [KubeJS scripting hook](#kubejs-scripting-hook)
- [Server / multiplayer notes](#server--multiplayer-notes)
- [Reporting bugs](#reporting-bugs)
- [Credits and licence](#credits-and-licence)

---

## Overview

Runic Skills adds an unobtrusive, vanilla-respecting progression layer on top of Minecraft. Ten core skills level independently, each bought with the vanilla experience you already earn: you spend XP on a skill from the Skills screen, at a cost that climbs with its level. Each skill funds two kinds of rewards:

- **Perks** — discrete, toggleable abilities you unlock at specific skill levels (some with multi-rank tiers — e.g. *Haggler I/II/III* for progressively deeper villager discounts).
- **Passives** — permanent stat modifiers you spend skill points into, e.g. +Attack Damage, +Max Health, +Mana Regen, +Armor Toughness.

On top of the skill system sits a **titles** subsystem: **79** active unconditional earnable prefixes on NeoForge 1.21.1 with configurable requirements (kill the Ender Dragon 10 times, mine 16 Ancient Debris, win 100 Raids) that players can pick to display above their name.

The mod is designed to feel flexible in custom modpacks — almost every number lives in a `ConfigHolder`/YACL-backed JSON5 config (`config/RunicSkills/`), condition types can be registered by other mods, and gate rules, perk groups, Power overrides, recycling rules, and skill artwork are datapack-driven.

---

## Skills

Ten core skills; the player UI calls these "Skills" (internally "aptitudes"):

| Skill | Typical benefits |
|---|---|
| **Strength** | Melee damage and martial perks |
| **Constitution** | Maximum health and defensive perks |
| **Dexterity** | Movement, critical hits and ranged combat |
| **Endurance** | Environmental survival and sustained activity |
| **Intelligence** | Enchanting, XP efficiency and research |
| **Building** | Mining, construction and utility access |
| **Wisdom** | Brewing, farming and support |
| **Magic** | Magical resistance and optional spell integrations |
| **Fortune** | Lucky drops, fishing and loot bonuses |
| **Tinkering** | Smithing, crafting refunds and tool durability |

These activities benefit from your build; they do not automatically raise its skill levels.
Purchase levels with vanilla XP in the Skills screen.

Total level is the sum of all ten; a global cap (`playersMaxGlobalLevel`) can be set via `/globallimit` or the config.

---

## Perks, passives, and titles

- **Perks** range from vanilla-friendly (Haggler, Scholar, Wormhole Storage) to heavily mod-integrated (Spell Echo for Irons Spellbooks, Glyph Mastery for Ars Nouveau, Ricochet for firearm mods). Most are toggleable from the skills screen so you can disable any perk you don't want active.
- **Passives** appear in the skill detail page — spend skill levels on them up to tier caps you unlock with skill level. Attribute additions come from the vanilla or Apothic Attributes registries, so they stack correctly with other gear and mods.
- **Titles** are earned, not chosen. Hide or reveal an individual title's unlock requirements via its `HideRequirements` field in `config/RunicSkills/runicskills.titles.json5`. Each title is a translation key so modpack makers can reskin them freely without touching code.

---

## Controls

- **Y** — default keybind to open the Skills screen (rebindable in Minecraft Controls).
- **In the inventory** — a Skills tab appears next to the inventory tab; integrates with **L2Tabs** and **Legendary Tabs** when either is installed (see [Supported mod integrations](#supported-mod-integrations)).
- **Hover a perk with `Shift` held** — reveals the description, level requirement, rank, and next-rank unlock level.

---

## Installation

### Players
1. Install **NeoForge 21.1.265 or newer** (within 21.1) for Minecraft **1.21.1**.
2. Drop `runicskills-2.5.4-neoforge-1.21.1.jar` into your `mods/` folder. One jar serves both sides.
3. Optionally install **[YACL (Yet Another Config Lib v3)](https://modrinth.com/mod/yacl)** 3.8.2+ for
   1.21.1 NeoForge — it powers the in-game configuration screen. Without it the mod runs normally and
   the Configure button explains that the screen needs YACL; every setting remains editable in
   `config/RunicSkills/`.
4. Optionally install any of the supported integration mods (see below). Runic Skills detects them and
   enables the matching perks, Powers and equipment gates.

Moving a world from the Forge 1.20.1 line: see [the migration guide](docs/MIGRATING_TO_NEOFORGE_1_21_1.md).
Player progression is imported the first time each player loads.

### Server operators
- Drop the same jar on the dedicated server. YACL is **not** required server-side.
- Skill, perk, passive, Power and title state, the resolved configuration and equipment rules are
  synchronised through typed NeoForge payloads, network protocol **23**, alongside an early
  `runicskills:stack_wire` configuration handshake that verifies matching stack-count representations
  before gameplay packets exchange. A client without Runic Skills, with another protocol, or with a
  mismatched stack provider is refused while it connects.
- `/skills integrations report` (operator) writes `debug/runicskills-integration-status.json`: every
  integration's state on this install (supported, absent, disabled, unavailable, unsupported-version,
  failed-verification, omitted) and every mixin's decision and merge evidence. The same report is
  written at every server start.
- Optional ops-only commands in `/skills`, `/titles`, `/globallimit` (see [Commands](#commands)).

---

## Supported mod integrations

Runic Skills detects installed mods at runtime. Integrations that link against another mod's API are
loaded reflectively, so their classes never load without the mod; a mixin into another mod applies
only to the exact build it was verified against, and any other build is reported
`unsupported-version` with only its public-API half active. The mods whose classes this jar names are
declared optional in `neoforge.mods.toml` with a floor at the verified version.

[`compat/neoforge-1.21.1.json`](compat/neoforge-1.21.1.json) lists every integration with its exact
artifact (coordinate, SHA-256), mod ids and versions, configuration toggle and the runtime profile
that exercises it. In summary:

| Area | Supported on NeoForge 1.21.1 (verified build) |
|---|---|
| Magic | Iron's Spells 'n Spellbooks `1.21.1-3.16.3`, Ars Nouveau `5.13.5`, Apprentice's Codex `1.0.1` |
| Apotheosis family | Apotheosis `8.9.0`, Apothic Attributes `2.11.0` (mod id `apothic_attributes`), Apothic Enchanting `1.6.4` |
| Combat & Movement | Epic Fight `21.18.0`, Official Epic ParCool `21.1.0`, ParCool `3.4.3.3-NF` & `4.0.2.0`, Better Combat `2.4.0+1.21.1` (Titan's Grip), Simply Swords `1.70.2-1.21.1`, Simply More `1.2.3`, Spartan Weaponry (unofficial port, `spartan_weaponry_unofficial` `1.2.3`) |
| Fishing and smithing | Tide `2.1.1`, Starcatcher `3.3.10`, Overgeared `1.6.20` |
| Guns | TaCZ `1.2.0`, Vic's Point Blank `2.2.0`, MrCrayfish's Gun Mod (unofficial port) `1.4.21`, Scorched Guns `1.5` |
| Progression and scripting | FTB Quests `2101.1.38`, KubeJS `2101.7.2`, MineColonies `1.1.1403`, MCA Reputation `0.7.3` (API v2 with custom/datapack ladders; floor `0.6.1+`) |
| UI | YACL `3.8.2`, JEI `19.64`, L2Tabs `3.0.6` (inside L2Library), Legendary Tabs `1.21.1-2.0`, CustomNPCs Unofficial |
| Equipment namespaces | Epic Knights and its eligible siblings, Ice and Fire CE, L_Ender's Cataclysm, Mowzie's Mobs, Aquaculture, Galosphere, The Undergarden, Deeper and Darker, Dragonsteel, Siege Machines, Fantasy Armor, Nature's Aura, Bosses of Mass Destruction, Nichirin Dynasty, Epic Samurais, Call of Yucatan, MoreVanillaTools, Locks Reforged, Dungeons And Combat spell foci |
| Culinary | Farmer's Delight and its Delight add-ons, Brewin' and Chewin', the Let's Do series |
| Stack sizes & currency | Coexists under `RUNIC` with Numismatic Overhaul Reforged Again (`2.0.0`/`2.0.1`), Numismatic Overhaul Neoforged (`4.0.0`), and Upstack (`1.0.1`); delegates cleanly (`EXTERNAL_DELEGATED`) to Bigger Stacks (unofficial `1.21.1-1.0.2`), AllStacksInfinite (`14.1.0.11`), Bigstacks (`2.0.0`), Stackcraft (`1.21.1-0.6.0`), and Stack Size Tweaks (`0.3.4+1.21`) |

**Omitted from this edition**, because no NeoForge 1.21.1 release of the original project was
established: Tinkers' Construct and its add-ons, the Immersive series, T.O. Magic 'n Extras (its only
1.21.1 file is a deprecated alpha), Jewelcraft, MoreVanillaArmor, Saints Dragons, Stalwart Dungeons,
Jet and Elia's Armors, Epic Knights: Japanese Armory and Ice and Fire, and the Spartan Weaponry add-ons.
Their saved ranks and Powers are kept dormant, and a different mod reusing one of their ids activates
nothing. Modern Foundry (a renamed Tinkers-derived mod) and the Mantle 1.21.1 alpha are recognised as
different projects and are not integrated. The Tinkering skill and its perks are core content and remain.

---

## Commands

Every root command is also mirrored under `/runicskills <command>`. Operator commands require OP level 2 unless noted.

| Command | Effect |
|---|---|
| `/skills <player> <skill> get\|set\|add\|subtract <level>` | Read or modify a player's skill level (`<level> >= 1`, OP 2). |
| `/skills locks inspect [block\|spell\|action]` | Inspect held-item, targeted-block, or spell gate decisions (all players). |
| `/skills locks representation` | Inspect active stack-count owner, participants, verified hooks, bounds, and `runicskills:stack_wire` signature (all players). |
| `/skills packmule status\|normalize\|retry [player]` | Inspect Pack Mule status, normalize oversized stacks, or retry unresolved recovery entries (self: all players; another player: OP 2). |
| `/listskills <player>` | Dump all ten skill levels for a player (OP 2). |
| `/skillsreload` | Re-read all `config/RunicSkills/*.json5` configs, rebuild locks/auto-gates, clamp active `perkSwapCooldownTicks` timers, and re-sync clients without a server restart (OP 2). |
| `/respec [player]` | Full progression reset: **every skill back to level 1**, all passives, perks, Powers, and cooldowns cleared. With no argument it resets the caller (all players); naming another player requires OP 2. |
| `/registeritem <skill> <level>` | Add, update, or remove (`0`) a requirement on the held main-hand item in `runicskills.lockItems.json5` (OP 2, player). |
| `/globallimit <cap>` | Set `playersMaxGlobalLevel` (`32..99999`, OP 2). |
| `/updateskilllevel <level>` | Set `skillMaxLevel` (`2..1000`, console or command block only). |
| `/titles <player> <title> set true\|false` | Grant or revoke a title (OP 2). |
| `/powers list [mark\|seal\|crown]\|view\|equip\|unequip` | Inspect and manage Tiered Powers (OP 2). |
| `/skills integrations features [id]` | Which perks, passives, Powers and titles work here, and why the rest do not (all players). |
| `/skills integrations status` | Per-integration state (all players); `validate`, `dump`, `explain`, and `report` (OP 2) add artifact evidence, four-mod capability dumps, and `debug/runicskills-integration-status.json`. |

---

## Configuration

Configuration surfaces (all five live under `config/RunicSkills/`):

1. **Common config** (`config/RunicSkills/runicskills.common.json5`) — `ConfigHolder`/YACL-managed, editable via **Mods → Runic Skills → Config**. Covers skill max-level, XP costs, perk budgets, `perkSwapCooldownTicks`, per-integration toggles, disabled/hidden perk/passive/power lists, and the `enableItemLocks` / `enableAutoGates` toggles.
2. **Lock-item list** (`config/RunicSkills/runicskills.lockItems.json5`) — per-item `LockItem` JSON objects (`Item`, `Skills`, optional `Allow`, optional `Source`). Edited directly in the file or with `/registeritem <skill> <level>`; **not** shown in the YACL screen.
3. **Titles config** (`config/RunicSkills/runicskills.titles.json5`) — `titleList` of `TitleModel` objects (`TitleId`, `Conditions`, `Default`, `HideRequirements`).
4. **Convergence items** (`config/RunicSkills/runicskills.convergence-items.json5`) — `convergenceItemList` for Fortune's *Convergence* perk.
5. **Client config** (`config/RunicSkills/runicskills-client.toml`) — NeoForge `ModConfigSpec`. Covers HUD overlays, sort orders, Powers VFX & accessibility settings, inventory tab placement, and Legendary Tabs / CustomNPCs tab options.

After editing any `.json5` config file in-world, apply it with `/skillsreload` (no restart needed) — this re-reads every config file, clamps active swap cooldowns, and re-syncs to clients. Datapacks (`data/<ns>/runicskills/gates/`, `recycling/`, `skill_visuals/`, `perk_groups/`, `powers/`) reload via `/reload`.

### Disabling vs. hiding perks, passives & powers

These are **two separate controls** in the common config, and it's worth understanding the difference:

- **Disable** — `disabledPerks`, `disabledPassives`, `disabledPowers` (lists of registry names, e.g. `"berserker"` or `"runicskills:berserker"`). A disabled entry is **blocked**: perks can't be enabled/ranked up, passives can't be leveled and lose their attribute modifier, powers can't be equipped. By default the entry is still **shown** in the UI (locked/greyed) so players can see it exists but is unavailable.
- **Hide** — `hideDisabledPerks`, `hideDisabledPassives`, `hideDisabledPowers` (booleans, default `false`). When a hide flag is `true`, entries in the *corresponding* `disabled*` list are omitted from the UI. **Equipped Powers remain visible until unequipped**, so their slots can always be reclaimed. A missing-addon recovery control also frees slots belonging to unavailable Powers. Hiding never changes server enforcement. Leaving these off shows disabled entries as locked.

Both are server-authoritative and synced to clients on join, so a dedicated server decides what its players can do *and* see. Apply changes with `/skillsreload`. Op-level admin commands like `/powers list` deliberately keep showing disabled entries (marked `[disabled]`) so operators retain full visibility.

### Disabling item locking

There are **four distinct actions** — pick the one that matches what you want:

1. **Turn the whole feature off (master toggle).** Set `enableItemLocks: false` in `config/RunicSkills/runicskills.common.json5`, or untick **Enable item locks** under **Mods → Runic Skills → Config → General**. Saving in the UI applies changes to a local world; dedicated servers require editing the server file and running `/skillsreload` or restarting. This disables *every* lock — config entries and integration-generated ones alike.
2. **Disable specific locked items.** Edit `config/RunicSkills/runicskills.lockItems.json5` and remove the entries you don't want (or run `/registeritem <skill> 0` while holding the item to drop a requirement). Apply with `/skillsreload`.
3. **Disable an integration's auto-generated locks.** Each integration has a per-lock toggle (e.g. `spartanEnableLockItems`) and a master toggle (e.g. `enableSpartanIntegration`) in the common config. Setting either off stops that integration's locks; the master toggle also disables the integration's other hooks.
4. **Deleting `runicskills.lockItems.json5` does NOT disable locking.** On the next launch the mod **regenerates the default lock list** (an `INFO` line names the file in the log). To turn locking off, use the master toggle in action 1 — not file deletion.

---

## Custom skill visuals

Since 1.3.0, the overview-grid icon, detail-page icon, and detail-page background of every skill can be overridden via datapack. Files live at `data/<namespace>/runicskills/skill_visuals/<id>.json`:

```json
{
  "skill": "magic",
  "overview_icon": "my_pack:textures/gui/runicskills/magic_overview.png",
  "detail_icon": "my_pack:textures/gui/runicskills/magic_detail.png",
  "background": "my_pack:textures/gui/runicskills/magic_bg.png"
}
```

- `skill` is required and identifies the target by its lowercase name (`strength`, `constitution`, `dexterity`, `endurance`, `intelligence`, `building`, `wisdom`, `magic`, `fortune`, `tinkering`).
- `overview_icon`, `detail_icon`, and `background` are all optional. Any field omitted falls back to the legacy hardcoded asset, so you can override a single slot without re-supplying the rest.
- Texture ids accept either a fully-qualified `namespace:path` or a bare path. Bare paths resolve to the `runicskills` namespace for parity with the legacy KubeJS helper.
- Reloads pick up overrides via the standard datapack reload path (`/reload` or world load). Removing the JSON restores the default on the next reload.
- Since 2.1.2, the server sends a full artwork snapshot on login and `/reload`; clients clear it on disconnect. Missing client textures fall back to the normal skill artwork.
- Invalid reloads retain the preceding snapshot. Limits: 128 files, 64 overrides and 256 characters per resource ID. The same file ID follows normal pack priority; different files targeting one skill resolve in resource-ID order (last wins, with a warning).

**Client-asset caveat.** Texture ids must point at assets the **client** actually has. Datapack overrides on a dedicated server don't conjure client textures out of thin air — ship the PNGs in a resource pack (or as part of the pack's overrides folder) alongside the JSON.

The same namespaced-texture rule applies to the `Perk.add` / `Passive.add` helpers, which take a
fully-qualified id since 1.3.0. Those helpers are a Java-side convenience used by the registry
itself — they are **not** reachable from a script; see the KubeJS note below.

The progressive 4-tier "locked icon" array on each skill (the icon that fills in as you level up) is **not** part of the override — it's a single static slot per skill. Pack authors who want progressive art can replace the underlying `runicskills:textures/skill/<name>/locked_*.png` files via a resource pack instead.

---

## FTB Quests integration

Since 1.3.0, with FTB Quests installed, Runic Skills registers six task types you can add directly in the FTB Quests editor:

| Task id | Fields | Completes when |
|---|---|---|
| `runicskills:skill_level` | `skill` (string), `required_level` (int) | named skill ≥ required level |
| `runicskills:global_level` | `required_total` (int) | sum of all skill levels ≥ required total |
| `runicskills:perk_rank` | `perk` (string), `required_rank` (int, default 1) | named perk's rank ≥ required rank |
| `runicskills:passive_level` | `passive` (string), `required_level` (int) | named passive ≥ required level |
| `runicskills:title_unlocked` | `title` (string) | named title unlocked on the player |
| `runicskills:title_selected` | `title` (string) | player is actively wearing the named title |

Example task SNBT / JSON:

```json
{ "type": "runicskills:skill_level",     "skill": "magic",        "required_level": 20 }
{ "type": "runicskills:global_level",    "required_total": 100 }
{ "type": "runicskills:perk_rank",       "perk": "berserker",      "required_rank": 1 }
{ "type": "runicskills:passive_level",   "passive": "magic_resist","required_level": 5 }
{ "type": "runicskills:title_unlocked",  "title": "administrator" }
{ "type": "runicskills:title_selected",  "title": "administrator" }
```

**Sticky completion is the default.** Once a task completes, it stays complete even if the player respecs or levels a passive back down — matches the "checked off, stays checked" UX players expect from FTB Quests. To opt into live-threshold semantics (task progress reflects current state, including regressions), add `"sticky": false` to the task block:

```json
{ "type": "runicskills:passive_level", "passive": "magic_resist", "required_level": 5, "sticky": false }
```

**Backfill on login.** When a player logs in (or respawns / is cloned after a death), every Runic Skills task is re-evaluated. Authors can ship FTB Quests data after players have already leveled past the threshold without leaving them with phantom-incomplete quests.

**Configuration.** Disable the integration entirely via `enableFTBQuestsIntegration = false` in `runicskills.common.json5` (or **Mods → Runic Skills → Config → Integrations**). Task types are not registered when the toggle is off; quests using these types will appear as "unknown" in the editor.

---

## Version matrix

| Runic Skills | Minecraft | Loader | Java | Network protocol |
|---|---|---|---|---|
| 2.5.4 (NeoForge edition) | 1.21.1 | NeoForge 21.1.265+ | 21 | 23 |
| 2.5.3 (NeoForge edition) | 1.21.1 | NeoForge 21.1.265+ | 21 | 23 |
| 2.5.2 (NeoForge edition) | 1.21.1 | NeoForge 21.1.265+ | 21 | 22 |
| 2.5.1 (NeoForge edition) | 1.21.1 | NeoForge 21.1.265+ | 21 | 21 |
| 2.4.8 (NeoForge edition) | 1.21.1 | NeoForge 21.1.265+ | 21 | 21 |
| 2.4.6 (NeoForge edition) | 1.21.1 | NeoForge 21.1.265+ | 21 | 21 |
| 2.4.1 (NeoForge edition) | 1.21.1 | NeoForge 21.1.265+ | 21 | 20 |

The Forge 1.20.1 line, which this edition ports:

| Runic Skills | Minecraft | Forge | Java | Network protocol | FTB Quests Forge (optional) |
|---|---|---|---|---|---|
| 2.4.0 | 1.20.1 | 47.3.0+ | 17 | 19 | `[2001.4,2002.0)` |
| 2.3.0 | 1.20.1 | 47.3.0+ | 17 | 19 | `[2001.4,2002.0)` |
| 2.2.2 | 1.20.1 | 47.3.0+ | 17 | 18 | `[2001.4,2002.0)` |
| 2.2.1 | 1.20.1 | 47.3.0+ | 17 | 18 | `[2001.4,2002.0)` |
| 2.2.0 | 1.20.1 | 47.3.0+ | 17 | 16 | `[2001.4,2002.0)` |
| 2.1.1 | 1.20.1 | 47.3.0+ | 17 | 14 | `[2001.4,2002.0)` |
| 2.0.7 | 1.20.1 | 47.3.0+ | 17 | 12 | `[2001.4,2002.0)` |
| 2.0.6 | 1.20.1 | 47.3.0+ | 17 | 11 | `[2001.4,2002.0)` |
| 2.0.5 | 1.20.1 | 47.3.0+ | 17 | 11 | `[2001.4,2002.0)` |
| 2.0.4 | 1.20.1 | 47.3.0+ | 17 | 11 | `[2001.4,2002.0)` |
| 2.0.3 | 1.20.1 | 47.3.0+ | 17 | 11 | `[2001.4,2002.0)` |
| 2.0.2 | 1.20.1 | 47.3.0+ | 17 | 11 | `[2001.4,2002.0)` |
| 2.0.1 | 1.20.1 | 47.3.0+ | 17 | 11 | `[2001.4,2002.0)` |
| 2.0.0 | 1.20.1 | 47.3.0+ | 17 | 10 | `[2001.4,2002.0)` |
| 1.8.x – 1.9.x | 1.20.1 | 47.3.0+ | 17 | 9 | `[2001.4,)` |
| 1.7.x | 1.20.1 | 47.3.0+ | 17 | 9 | `[2001.4,)` |
| 1.5.x – 1.6.x | 1.20.1 | 47.3.0+ | 17 | 8 | `[2001.4,)` (tested against 2001.4.22) |

The protocol column is the one that matters for a server: a client and server on different protocol
numbers are refused at connect, by design. **2.0.0 and 2.0.1 are each a breaking bump** — every
client and the server must be on the same one. 2.0.1 changed the shape of the Power proc packet and
added a configuration field, both of which live inside protocol 10, so it could not keep that number
without a 2.0.0 peer agreeing on the version and then misreading the wire.

**2.2.1 and 2.2.2 require protocol 18 on both sides.** Configuration sync includes action-scoped item,
block and spell rules and independent legacy fallbacks, installed atomically with the configuration
and display table. Existing progression IDs, configuration and saves remain compatible. Automatic gates are on by default and can add requirements to content a world
previously left ungated — review the change with `/skills locks preview` and
`/skills locks coverage`, or set `enableAutoGates = false`.

**2.2.0 requires protocol 16 on both sides.** Extended stack counts, paired config/lock revisions,
and authoritative stack inspection require matching builds. Existing progression IDs remain stable.
Normalize extended stacks before removing or downgrading the mod; see the upgrade notes.

The 2.1.1 four-mod catalogue implements all 32 perks and 24 Powers. See the [implementation record](docs/FOUR_MOD_INTEGRATION_2.1.1.md) for supported native paths, validation and remaining release checks.

Aqua Attunement requires the separate `runicskills-tom-compat-2.2.2.jar`, built with
`gradlew.bat tomCompatJar` under `build/compat-libs/`. Install the companion with the
matching core and pinned T.O./Iron's Spellbooks versions on both sides; see the
[T.O. companion guide](docs/integrations/tom-aqua-attunement.md).

---

## Building from source

**Requirements:** JDK **21**. The Gradle wrapper (9.2.1) and ModDevGradle download everything else.

```
./gradlew build
```

`build/libs/runicskills-<version>-neoforge-1.21.1.jar` is the mod. Nothing is bundled: NeoForge
provides MixinExtras, and every optional API is `compileOnly` against an exact pinned artifact
(`gradle/dependencies.gradle`), so a fresh clone needs no manually supplied jar.

**Tasks:**
- `./gradlew compileJava` — compile only.
- `./gradlew test` — unit tests (run inside a bootstrapped game, so mixins apply).
- `./gradlew runGameTestServer` — every GameTest on a headless server; fails unless the server logs that all required tests passed. Add `-P<profile>Profile=true` (one or several) to load an integration and the libraries it requires, e.g. `-PironsProfile=true -ParsProfile=true -PcodexProfile=true`. Profiles are listed in `gradle/dependencies.gradle`.
- `./gradlew runClient` / `runServer` — development client and server; the same profile flags apply.
- `./gradlew check` — includes `checkMixinTargets` (every mixin target, selector, call site and handler signature resolved against the pinned jars) and `checkCompatManifest` (the checked-in compatibility manifest matches what the pins generate).
- `./gradlew updateCompatManifest` — regenerate `compat/neoforge-1.21.1.json` after changing a pin.

---

## Scripting hooks and the public event API

Since **1.2.0**, Runic Skills fires public events on the game event bus (`NeoForge.EVENT_BUS` on this edition; `8` public events total as of 2.4.0+) that external Java mods can subscribe to. Since **2.0.5**, KubeJS `server_scripts` can also gate skill progression. The full reference is in [`docs/API_EVENTS.md`](docs/API_EVENTS.md) and [`docs/KUBEJS.md`](docs/KUBEJS.md); a summary:

| Event | Cancelable | Fires from |
|---|---|---|
| `SkillLevelUpEvent` | ✅ (`ICancellableEvent`) | `ProgressionService.setSkillLevel`, after clamping, before mutation |
| `PassiveLevelUpEvent` | ✅ (`ICancellableEvent`) | `AdjustPassiveSP.handle`, once per accepted batch |
| `PerkToggleEvent.Pre` | ✅ (`ICancellableEvent`) | `TogglePerkSP.handle`, after built-in validation, before state mutation |
| `PerkToggleEvent.Post` | ❌ | `TogglePerkSP.handle`, after state mutation |
| `TitleEarnedEvent` | ❌ | `Title.setRequirement` when a title unlocks for a player |
| `PowerProcEvent` | ❌ | `PowerDispatch.fireProc`, after a Power commits |
| `RespecEvent` | ❌ | `RespecCommand.respec`, after reset and before sync |
| `BlockBreakCommittedEvent` | ❌ | `ServerPlayerGameMode.destroyBlock` |

**KubeJS server script (new in 2.0.5):**
```js
// kubejs/server_scripts/runicskills_gates.js
RunicSkillsEvents.skillLevelUp(event => {
    // Only gate purchases, not admin commands
    if (event.cause !== 'purchase') return;
    
    if (event.skill.name === 'magic' && event.newLevel > 30) {
        event.deny('Magic is capped at 30');
    }
});
```

The server post is authoritative: a cancellation prevents the level-up and charges no XP. See [`docs/KUBEJS.md`](docs/KUBEJS.md) for advancement helpers, examples and full details.

**What KubeJS cannot do: register content.** Earlier versions of this README advertised registering
custom skills, perks, passives, titles and conditions from scripts. That was never wired up
(RS10-016). The KubeJS plugin registers two bindings and the level-up event group and nothing else,
and the underlying obstacle is not a missing binding: skills, perks, passives and Powers are registry
`DeferredRegister` content, frozen before any script runs. Making it real needs a startup registry
event feeding one data-driven catalog, with manifest sync and texture rules to match — a feature,
not a binding. Until that exists the claim is gone rather than left standing. Pack authors are not
without options in the meantime: titles, perk groups, Power overrides and skill artwork are all
datapack-driven, and every number is configurable.

---

## Server / multiplayer notes

- **Protocol version** — the payload channel is registered at version `23`, required, paired with the early `runicskills:stack_wire` configuration handshake; NeoForge refuses a client with another protocol, a mismatched stack-count provider, or without Runic Skills during connection. Running a mixed-version modpack server is not supported.
- **Config sync** — the server is authoritative for the common config. On join, the server pushes its values to each client; the local `runicskills.common.json5` on the client is read for display defaults only.
- **Title display** — titles are composed as a name prefix in `PlayerEvent.NameFormat`. **Nothing writes to a player's vanilla custom name**, so a nickname, chat, team or tab-list mod keeps ownership of the name and its styling; a name written by a pre-2.0.0 version is cleared once on login. `titlesUseCustomName` is deprecated and ignored — the conflict it existed to work around can no longer occur. Turn the prefix off entirely with `displayTitlesAsPrefix=false`.

---

## Known limitations

The mod keeps a machine-checked record of anything it does not fully deliver, and refuses to let
you spend a scarce slot on it unknowingly. The full list is in
[`docs/CONTENT_STATUS.md`](docs/CONTENT_STATUS.md); the shape of it:

- **0 Powers are `INERT`.** All `115` registered Powers have dispatchers (`105` `FULL`, `10` `APPROXIMATE`; omitted 1.20.1-only families such as Tinkers', Immersive, and T.O. remain safely dormant under `OMITTED_INTEGRATION`). See [`docs/CONTENT_STATUS.md`](docs/CONTENT_STATUS.md) for the status table.
- **10 Powers are `APPROXIMATE`.** Each ships a documented substitution for part of its design (due to upstream Iron's Spells `3.16.3` API limits), is badged in the Powers panel, and **has had its tooltip rewritten to describe the lever that actually ships**. An approximation you are told about is a design decision; one you are not told about is a bug.
- **Perks: none.** That backlog is closed and `PerkEffectCoverageTest` fails the build if it reopens.
- **Content gated on an absent mod** is hidden and cannot be selected, never advertised as available. Without other mods, `299` perks, `21` passives and `25` Powers work. See [Feature Availability](docs/FEATURE_AVAILABILITY.md).
- **Non-English locales are partially translated (`611` of `2,820` keys across 16 locales — ~22%).** Minecraft falls back to English for the rest, so nothing renders as a raw key, and `checkLangParity` keeps the gap declared rather than silent.

## Reporting bugs

- **Bug reports and feature requests:** use the [GitHub issues](https://github.com/otectus/runic-skills/issues) tracker.
- When reporting a crash, attach your `logs/latest.log` (or the crash report under `crash-reports/`) and your mod list (`mods.txt` output or a listing of your `mods/` directory). Include your `config/RunicSkills/runicskills.common.json5` if the bug is config-related.
- Security issues: open a private advisory instead of a public issue.

---

## Credits and licence

- Originally forked from **JustLevelingFork**, with significant reworks to the UI, perk/passive system, title system, and integration architecture.
- Title assets and the "Runic Skills" rebrand by [@otectus](https://github.com/otectus).
- GUI textures, panels, and card artwork by the Runic Skills authors.
- Released under the **Apache License 2.0**. See [`LICENSE`](LICENSE) (if present) or the [SPDX entry](https://choosealicense.com/licenses/apache-2.0/) for terms.

### Third-party mods tested against

Listed under [Supported mod integrations](#supported-mod-integrations). Runic Skills does not bundle any third-party code; each integration is a thin optional compat layer that respects the upstream mod's own licence.

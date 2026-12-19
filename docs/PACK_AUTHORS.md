# Pack Authors & Datapacks

This guide covers every datapack schema, tag, loot modifier, config-list syntax, FTB Quests task type, FROZEN catalog workflow, and 1.20.1 -> 1.21.1 NeoForge packaging note for modpack developers.

> [!NOTE]
> Use `pack_format: 15` in `pack.mcmeta` for **Minecraft 1.20.1 Forge** and `pack_format: 48` for **Minecraft 1.21.1 NeoForge**. All examples below are complete and copy-pasteable.

---

## Datapack Folder Overview

| Datapack Directory (`data/<namespace>/...`) | Loader / System | Validated Atomic Reload? |
| :--- | :--- | :---: |
| **`runicskills/gates/*.json`** | Action-scoped typed gate rules (`GateRulesLoader`) | Yes |
| **`runicskills/tconstruct_rules/*.json`** | Tinkers' Construct material/definition rules & craft reward policy (`TConstructRulesLoader`) | Yes |
| **`runicskills/recycling/*.json`** | Grindstone salvage rules (`RecyclingRuleLoader`) | Yes (per-file skip if absent) |
| **`runicskills/skill_visuals/*.json`** | Static icon & background overrides per skill (`SkillVisualsReloadListener`) | Synced via `SkillVisualsSyncCP` |
| **`powers/*.json`** | Power tier/school/requirement/budget/status overrides (`PowerOverridesReloadListener`) | Synced via `PowerOverridesSyncCP` |
| **`tags/items/...`, `tags/blocks/...`, `tags/damage_type/...`, `tags/worldgen/structure/...`** *(1.20.1)* | Auto-gate exclusions, workstations, tool eligibility, magic resistance, guard bypass, dungeons | Standard MC tags |

> [!IMPORTANT]
> **1.21.1 NeoForge Datapack Path Differences**: Vanilla-aligned folders drop the plural `s` in MC 1.21 (`tags/item/...`, `tags/block/...`, `recipe/...`, `loot_table/...`), and Forge global loot modifiers move to `data/neoforge/loot_modifiers/global_loot_modifiers.json`. Runic Skills' own custom folders (`data/<ns>/runicskills/gates/`, `data/<ns>/runicskills/recycling/`, `data/<ns>/runicskills/skill_visuals/`, `data/<ns>/powers/`) keep the same paths.

---

## Typed Action-Scoped Gate Rules (`data/<ns>/runicskills/gates/*.json`)

Allows fine-grained `USE`, `ATTACK`, `EQUIP`, `CRAFT`, `TAKE`, `MINE`, `CAST`, `INTERACT_BLOCK`, `PLACE_BLOCK`, and `MINE_BLOCK` rules, explicit `"allow"` exemptions, and `"exclude_from_inference"` suppressions.

- Unknown fields fail validation by name (`256 KiB` max per file, `2048` rules total across reload, `64` entries per selector).
- If `requires_mods` names an unloaded mod, the file stays harmlessly dormant; if an installed mod's item/block ID is misspelled, validation logs a clear error and retains the previous working rule set.

```json
{
  "schema_version": 1,
  "requires_mods": ["irons_spellbooks"],
  "rules": [
    {
      "id": "mypack:dragonskin_override",
      "target": { "kind": "item", "id": "irons_spellbooks:dragonskin_spell_book" },
      "actions": ["equip", "use"],
      "result": {
        "type": "requirements",
        "skills": { "magic": 24, "intelligence": 12 },
        "scaling": "absolute"
      }
    },
    {
      "id": "mypack:allow_obsidian_mine",
      "target": { "kind": "block", "id": "minecraft:enchanting_table" },
      "actions": ["mine_block", "place_block"],
      "result": { "type": "allow" }
    },
    {
      "id": "mypack:skip_auto_gate",
      "target": { "kind": "item", "id": "minecraft:spyglass" },
      "result": { "type": "exclude_from_inference" }
    }
  ]
}
```

- **`target.kind`**: `"item"`, `"block"`, or `"spell"`.
- **`result.type`**: `"requirements"`, `"allow"` *(explicit permission—never leave `skills` empty to mean allow)*, or `"exclude_from_inference"` *(stops Universal Automatic Gates without bypassing manual rules)*.
- **`result.scaling`**: `"absolute"` (literal), `"reference_32"` (scales proportionally from `skillMaxLevel = 32`), or `"native_cap_relative"`.

---

## Tinkers' Construct Rules (`data/<ns>/runicskills/tconstruct_rules/*.json`) *(1.20.1 Forge)*

Matches modular gear cleanly by tool definition, part material, equipment role, native material tier, or action without needing reflection or Java classes (`roles` accepts `mining` as an alias for `DIGGER`):

```json
{
  "schema_version": 1,
  "requires_mods": ["tconstruct"],
  "rules": [
    {
      "id": "mypack:broad_tier3_mining",
      "kind": "use_requirement",
      "priority": 100,
      "match": {
        "roles": ["mining"],
        "native_material_tiers": [3],
        "actions": ["mine", "use"]
      },
      "requirements": { "tinkering": 16, "endurance": 8 },
      "composition": "replace_automatic"
    },
    {
      "id": "mypack:no_bonus_craft_tools",
      "kind": "craft_reward_policy",
      "priority": 50,
      "match": { "roles": ["tool"] },
      "allow_extra_output": false
    }
  ]
}
```

- **`kind`**: `"use_requirement"` (`composition: "replace_automatic"`) or `"craft_reward_policy"` (`allow_extra_output: true|false`; note mandatory safety exclusions on stateful inventories/ammunition/modular tools still cannot be lifted by `allow_extra_output: true`).
- **`match` selectors**: `definitions`, `materials`, `roles` (`TOOL`, `DIGGER` / `mining`, `MELEE_WEAPON`, `RANGED_WEAPON`, `ARMOR`, `SHIELD`, `SHOVEL`, `HOE`, `FISHING_ROD`, `SPELL_CARRIER`, `NATIVE_ABILITY`), `native_material_tiers` (`>= 0`), `actions`, `equipment_provider`, `items`.
- **`runicskills:keystone` Recipe**: Add custom Tinkers' tools eligible for the Tinkers' Station **Keystone** bonus-slot upgrade via the `#runicskills:keystone_eligible` item tag (which includes `#tconstruct:modifiable/bonus_slots` by default).

---

## Grindstone Recycling Rules (`data/<ns>/runicskills/recycling/*.json`)

Controls **Resource Efficiency** and **Salvage Expert** grindstone outputs (`recyclingEnabled = true`). Unknown JSON fields fail loudly to protect against silent typos, while missing mod items skip cleanly:

```json
{
  "input": "minecraft:diamond_pickaxe",
  "consumed": 1,
  "outputs": [
    { "item": "minecraft:diamond", "count": 1 }
  ],
  "max_recovery": 1,
  "requires_empty_nbt": true
}
```

Built-in rules cover `anvil`, `blast_furnace`, `chipped_anvil`, `crafting_table`, `diamond_pickaxe`, `furnace`, `golden_pickaxe`, `golden_sword`, `grindstone`, `iron_pickaxe`, `iron_sword`, and `smoker`.

---

## Skill Visual Overrides (`data/<ns>/runicskills/skill_visuals/*.json`)

Override any skill's UI art server-wide (`SkillVisuals` record with nullable `overviewIcon`, `detailIcon`, `background`, synced to clients via `SkillVisualsSyncCP`):

```json
{
  "overviewIcon": "mypack:textures/gui/skills/magic_overview.png",
  "detailIcon": "mypack:textures/gui/skills/magic_detail.png",
  "background": "mypack:textures/gui/skills/magic_bg.png"
}
```

*(Note: overriding `overviewIcon` / `detailIcon` replaces the default progressive art with a single static texture; to customize 4-tier progressive art, override `runicskills:textures/skill/<name>/locked_*.png` via a Resource Pack. For reskinning the redesigned `2.4.7` Runic Powers button and menu atlas, see [Powers UI Sprites](POWERS_UI_SPRITES.md).)*

---

## Data Tags Reference

| Registry / Tag Path (`data/runicskills/tags/...`) | Purpose |
| :--- | :--- |
| `items/auto_gate/excluded` | Items skipped by Universal Automatic Gates (`AutoGateEngine`) |
| `items/auto_gate/spell_focus` *(1.21.1: `item/auto_gate/spell_focus`)* | Additional items recognized by inference as spell focuses; ships 8 optional entries: `darkermagic:sculk_rod`, `ironsbotany:livingwood_staff`, `ironsbotany:dreamwood_scepter`, `ironsbotany:gaia_spirit_wand`, `gtbcs_geomancy_plus:the_stonecaller`, `wind_spellbooks:wind_staff`, `alshanex_familiars:bard_harp`, `illageandspillage:spellbound_book` |
| `blocks/auto_gate/workstation` | Blocks eligible for `INTERACT_BLOCK` workstation inference (`18` vanilla blocks built-in) |
| `blocks/auto_gate/excluded` | Blocks excluded from Universal Automatic Gates |
| `items/keystone_eligible` | Tools allowed to receive the Tinkers' Station `runicskills:keystone` +1 upgrade slot (`#tconstruct:modifiable/bonus_slots`) |
| `items/lucky_break_eligible` / `lucky_break_ineligible` | Fine-tunes which modded tools trigger Building's `Lucky Break` (includes Tinkers' Katanas/Shuriken if present) |
| `blocks/dirt`, `blocks/obsidian`, `blocks/paths` | Block sets recognized by Building/Excavation perks |
| `damage_type/affected_by_magic_resistance` | Damage types reduced by Magic's `Magic Resistance` passive (`magic`, `indirect_magic`, `dragon_breath`, `wither`, `wither_skull`, `sonic_boom`) |
| `damage_type/bypasses_guard` | Damage types that bypass Runic Guard buffs (`#minecraft:bypasses_invulnerability`, `#minecraft:bypasses_effects`) |
| `worldgen/structure/dungeons` | Structure set (`11` vanilla structures built-in) recognized by dungeon loot/exploration perks |

---

## Legacy Config Lists, FTB Quests & FROZEN Snapshots

### Custom Config Formats (`config/RunicSkills/`)

- **`runicskills.lockItems.json5` (`lockItemList`)**: `<modid>:<item>#<skill>:<level>;<skill2>:<level>[<droppable>]`, e.g. `minecraft:totem_of_undying#constitution:16;magic:12<droppable>`.
- **`runicskills.convergence-items.json5` (`convergenceItemList`)**: `<input_mod>:<input_item>#<result_mod>:<result_item>`.
- **`runicskills.titles.json5` (`requiredCondition`)**: 4-segment rule `<Type>/<Variable>/<Comparator>/<Expected>` (case-insensitive comparators: `EQUALS`, `GREATER`, `LESS`, `GREATER_OR_EQUAL`, `LESS_OR_EQUAL`), e.g.:
  - `Skill/building/GREATER_OR_EQUAL/10`
  - `Advancement/minecraft:story/mine_stone/equals/true`
  - `Special/dimension/equals/pack:realms/deep`
  - Supported condition types: `Skill`, `GlobalLevel`, `Stat`, `Advancement`, `Dimension`, `EntityKilled`, `EntityKilledBy`, `BlockMined`, `ItemCrafted`, `ItemUsed`, `ItemBroken`, `ItemPickedUp`, `ItemDropped`, and `StandingTier` (MCA: Reputation).
- **`powers/*.json`**: Overrides registered Power metadata/tiers/limits server-side (`PowerOverridesReloadListener`), synchronized to clients cleanly within `PowerOverrideLimits`.

### FTB Quests Integration (`runicskills:*` Task Types)

When FTB Quests is installed, Runic Skills registers 6 reactive quest task types:

- `runicskills:skill_level`
- `runicskills:global_level`
- `runicskills:perk_rank`
- `runicskills:passive_level`
- `runicskills:title_unlocked`
- `runicskills:title_selected`

### Freezing Automatic Gates for Pack Release

1. Keep `autoGateMode = "LIVE"` while adding/removing mods and run `/skills locks coverage` and `/skills locks audit` (exports `debug/runicskills-locks.json`) to verify generated tiers.
2. Add any unwanted automatic locks to `autoGateExcludedItems` / `#runicskills:auto_gate/excluded`, or override them in `data/<ns>/runicskills/gates/*.json`.
3. Test changes safely with `/skills locks preview`, lock them in via `/skills locks apply-preview <token>`, and set `autoGateMode = "FROZEN"` before shipping your modpack.

---

## World Upgrades, Scripting & Uninstalling

- **KubeJS & Java APIs**: See [KubeJS Integration](KUBEJS.md) and [Java API & Forge Events](API_EVENTS.md) for server/startup script recipes, locks, and custom Java integrations.
- **Disabling Content Without Breaking Saves**: Prefer setting `<perk>RequiredLevel = -1` or adding entries to `disabledPerks` / `disabledPowers` / `disabledPassives` in `runicskills.common.json5`. Existing player NBT IDs stay valid and dormant instead of missing on login.
- **Upgrading 1.20.1 Forge -> 1.21.1 NeoForge**: Worlds migrate automatically via `LegacyForgeImport`; see [Compatibility & Ports](COMPATIBILITY.md#1211-neoforge-port-notes-248).
- **Removing the Mod**: Player skills, passives, perks, Powers, and titles are stored inside Runic Skills' capability/attachment data; extended Pack Mule stacks should be normalized with `/skills packmule normalize` before uninstalling on `1.20.1` if items above vanilla stack size remain in inventories.

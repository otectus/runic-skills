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
| **`runicskills/integrations/*.json`** | Four-mod diagnostic/integration rule documents (`IntegrationRulesReloadListener`, `64 KiB` max/file) | Yes |
| **`runicskills/recycling/*.json`** | Grindstone salvage rules (`RecyclingRuleLoader`) | Yes (per-file skip if absent) |
| **`runicskills/skill_visuals/*.json`** | Static icon & background overrides per skill (`SkillVisualsReloadListener`, `128` files / `64 KiB` max) | Yes (synced via `SkillVisualsSyncCP`) |
| **`perk_groups/*.json`** | Mutual-exclusion / capped perk groups (`PerkGroupsReloadListener`, `256 KiB` max) | Yes (synced via `PerkGroupsSyncCP`) |
| **`powers/*.json`** | Power `required_skill_level`, `icd_ticks`, and `values` overrides (`PowerOverridesReloadListener`) | Per-file (synced via `PowerOverridesSyncCP`) |
| **`feature_requirements/*.json`** | Extra mod or item requirements for perks, passives, Powers and titles, or switching them off (`FeatureRequirementsReloadListener`) | Per-entry (synced via `FeatureAvailabilityCP`) |
| **`tags/items/...`, `tags/blocks/...`, `tags/damage_type/...`, `tags/worldgen/structure/...`** *(1.20.1)* | Auto-gate exclusions, workstations, tool eligibility, magic resistance, guard bypass, dungeons | Standard MC tags |

> [!IMPORTANT]
> **1.21.1 NeoForge Datapack Path Differences**: Vanilla-aligned folders drop the plural `s` in MC 1.21 (`tags/item/...`, `tags/block/...`, `recipe/...`, `loot_table/...`), and Forge global loot modifiers move to `data/neoforge/loot_modifiers/global_loot_modifiers.json`. Runic Skills' own custom folders (`data/<ns>/runicskills/gates/`, `data/<ns>/runicskills/recycling/`, `data/<ns>/runicskills/skill_visuals/`, `data/<ns>/perk_groups/`, `data/<ns>/powers/`, `data/<ns>/feature_requirements/`) keep the same paths.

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

- **`target.kind`**: `"item"`, `"block"`, `"entity"`, or `"spell"`.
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

Override any skill's UI art server-wide (`SkillVisualsReloadListener`, atomic reload, synced to clients via `SkillVisualsSyncCP`). Unknown fields reject the reload and retain the previous snapshot (limits: `128` files, `64 KiB` per document, `256` characters per resource ID):

```json
{
  "skill": "magic",
  "overview_icon": "mypack:textures/gui/skills/magic_overview.png",
  "detail_icon": "mypack:textures/gui/skills/magic_detail.png",
  "background": "mypack:textures/gui/skills/magic_bg.png"
}
```

- **`skill`** *(required)*: lowercase skill ID (`strength`, `constitution`, `dexterity`, `endurance`, `intelligence`, `building`, `wisdom`, `magic`, `fortune`, `tinkering`).
- **`overview_icon`**, **`detail_icon`**, **`background`** *(optional / nullable)*: `namespace:path` texture IDs shipped in a client resource pack (bare paths default to `runicskills:`). Overriding `overview_icon` / `detail_icon` replaces the default progressive art with a single static texture; to customize 4-tier progressive art, override `runicskills:textures/skill/<name>/locked_*.png` via a Resource Pack. For reskinning the redesigned `2.4.7+` Runic Powers button and menu atlas, see [Powers UI Sprites](POWERS_UI_SPRITES.md).

---

## Perk Groups (`data/<ns>/perk_groups/*.json`) & Power Overrides (`data/<ns>/powers/*.json`)

### Mutual-Exclusion Perk Groups (`data/<ns>/perk_groups/*.json`)

Limit how many perks from a group may be active simultaneously (`PerkGroupsReloadListener`, atomic reload, `256 KiB` max/document, synced via `PerkGroupsSyncCP`). Note that budget-exempt ParCool perks still obey `perk_groups`:

```json
{
  "max_active": 1,
  "perks": ["berserker", "runicskills:diamond_skin"],
  "message": "mypack.perk_group.berserker_or_diamond_skin"
}
```

- **`max_active`** *(required, int `>= 1`)*: maximum simultaneously active perks from `perks`.
- **`perks`** *(required, non-empty string array)*: bare perk paths (`"berserker"`) or full IDs (`"runicskills:diamond_skin"`).
- **`message`** *(optional string)*: translation key or message shown when activation is blocked by the group.

### Power Overrides (`data/<ns>/powers/*.json`)

Tune any registered Power's governing skill level requirement, internal cooldown, or numeric effect parameters (`PowerOverridesReloadListener`, synced via `PowerOverridesSyncCP`; files whose `namespace:path` does not match a registered Power are ignored):

```json
{
  "required_skill_level": 18,
  "icd_ticks": 120,
  "values": {
    "damage_bonus": 0.25,
    "duration_ticks": 100
  }
}
```

- **`required_skill_level`** *(optional int `0..1000`)*: overrides the governing skill requirement.
- **`icd_ticks`** *(optional int `0..1728000`)*: overrides the internal cooldown in ticks.
- **`values`** *(optional object of string -> number)*: overrides named numeric parameters read by the Power's dispatcher.

---

## Feature Requirements (`data/<ns>/feature_requirements/*.json`)

Runic Skills already withdraws every perk, passive, Power and title whose mod is missing, so a pack does not need rules for that. Use this file to add requirements of your own or to switch a feature off:

```json
{
  "perks": {
    "berserker": { "all_of": ["farmersdelight"] },
    "cleave": { "items": ["#minecraft:axes"], "reason": "Needs an axe from the smithing chapter." }
  },
  "titles": {
    "warden_slayer": { "enabled": false }
  }
}
```

Players who already have a feature that a datapack takes away keep it suspended, and get it back when the requirement is met. A datapack cannot lift a built-in requirement. [Feature Availability](FEATURE_AVAILABILITY.md#adding-requirements-in-a-datapack) has every field and the error handling. Check the result with `/skills integrations features <id>`.

---

## Data Tags Reference

| Registry / Tag Path (`data/runicskills/tags/...`) | Purpose |
| :--- | :--- |
| `items/auto_gate/excluded` | Items skipped by Universal Automatic Gates (`AutoGateEngine`) |
| `items/auto_gate/spell_focus` *(1.21.1: `item/auto_gate/spell_focus`)* | Additional items recognized by inference as spell focuses (outranking generic `SwordItem`/`AxeItem`/`DiggerItem` inheritance in `RoleClassifier`); ships 13 optional entries: `darkermagic:sculk_rod`, `ironsbotany:livingwood_staff`, `ironsbotany:dreamwood_scepter`, `ironsbotany:gaia_spirit_wand`, `gtbcs_geomancy_plus:the_stonecaller`, `wind_spellbooks:wind_staff`, `alshanex_familiars:bard_harp`, `illageandspillage:spellbound_book`, `dungeons_and_combat:pyromancer_scepter`, `dungeons_and_combat:sanguine_scepter`, `dungeons_and_combat:fairy_scepter`, `dungeons_and_combat:scepter_of_compensation`, `dungeons_and_combat:corroding_flame` |
| `blocks/auto_gate/workstation` | Blocks eligible for `INTERACT_BLOCK` workstation inference (`18` vanilla blocks built-in) |
| `blocks/auto_gate/excluded` | Blocks excluded from Universal Automatic Gates |
| `items/keystone_eligible` | Tools allowed to receive the Tinkers' Station `runicskills:keystone` +1 upgrade slot (`#tconstruct:modifiable/bonus_slots`) |
| `items/lucky_break_eligible` / `lucky_break_ineligible` | Fine-tunes which modded tools trigger Building's `Lucky Break` (includes Tinkers' Katanas/Shuriken if present) |
| `blocks/dirt`, `blocks/obsidian`, `blocks/paths` | Block sets recognized by Building/Excavation perks |
| `damage_type/affected_by_magic_resistance` | Damage types reduced by Magic's `Magic Resistance` passive (`magic`, `indirect_magic`, `dragon_breath`, `wither`, `wither_skull`, `sonic_boom`) |
| `damage_type/bypasses_guard` | Damage types that bypass Runic Guard buffs (`#minecraft:bypasses_invulnerability`, `#minecraft:bypasses_effects`) |
| `damage_type/spell_damage` | What counts as spell damage for spell perks and for Spell Amplifier without a magic mod: vanilla `magic` and `indirect_magic`, `#forge:is_magic`, and Ars Nouveau and Iron's Spells types |
| `damage_type/elemental_damage`, `damage_type/eldritch_damage` | Fire, lightning and freezing damage with Iron's matching schools; Iron's eldritch damage |
| `items/standalone_meals` *(1.21.1: `item/standalone_meals`)* | Meals that Nourishing Meal and Comfort Food work on without a cooking mod (`5` vanilla stews, soups and pies) |
| `worldgen/structure/dungeons` | Structure set (`11` vanilla structures built-in) recognized by dungeon loot/exploration perks |

---

## Legacy Config Lists, FTB Quests & FROZEN Snapshots

### Custom Config Formats (`config/RunicSkills/`)

- **`runicskills.lockItems.json5` (`lockItemList`)**: JSON array of `LockItem` objects with `Item`, `Skills: [{ Skill, Level }]`, optional `Allow: true`, and optional `Source` (snake_case alternates `item`, `skills`, `skill`, `level`, `allow`, `source` also accepted). Example:
  ```json5
  { "Item": "minecraft:totem_of_undying", "Skills": [{ "Skill": "Constitution", "Level": 16 }, { "Skill": "Magic", "Level": 12 }] }
  ```
- **`runicskills.convergence-items.json5` (`convergenceItemList`)**: string entries `<input_mod>:<input_item>#<result_mod>:<result_item>`.
- **`runicskills.titles.json5` (`titleList`)**: JSON array of `TitleModel` objects with `TitleId` (alt `title_id`), `Conditions` (alt `conditions`), `Default` (alt `default`), and `HideRequirements` (alt `hide_requirements`). Each condition string uses the 4-segment rule `<Type>/<Variable>/<Comparator>/<Expected>` (case-insensitive comparators: `EQUALS`, `GREATER`, `LESS`, `GREATER_OR_EQUAL`, `LESS_OR_EQUAL`), e.g.:
  - `Skill/building/GREATER_OR_EQUAL/10`
  - `Advancement/minecraft:story/mine_stone/equals/true`
  - `Special/dimension/equals/minecraft:the_nether`
  - Supported condition types (`HandlerConditions`): `Skill`, `GlobalLevel`, `Stat`, `Advancement`, `Special` *(dimension checks)*, `EntityKilled`, `EntityKilledBy`, `BlockMined`, `ItemCrafted`, `ItemUsed`, `ItemBroken`, `ItemPickedUp`, `ItemDropped`, and `StandingTier` (alias `standing_tier`, MCA: Reputation).
  - A title whose condition names an entity, item, block, statistic, advancement or dimension that does not exist is hidden and cannot be earned until it does. The log names it once if the namespace belongs to an installed mod, because that is probably a typing mistake.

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
- **Disabling Content Without Breaking Saves**: Features of a mod you do not ship are withdrawn on their own. For the rest, prefer setting `<perk>RequiredLevel = -1` adding entries to `disabledPerks` / `disabledPowers` / `disabledPassives` in `runicskills.common.json5`, or a [feature requirements](#feature-requirements-datansfeature_requirementsjson) file. Existing player NBT IDs stay valid and dormant instead of missing on login.
- **Upgrading 1.20.1 Forge -> 1.21.1 NeoForge**: Worlds migrate automatically via `LegacyForgeImport`; see [Compatibility & Ports](COMPATIBILITY.md#1211-neoforge-port-notes-252).
- **Removing the Mod**: Player skills, passives, perks, Powers, and titles are stored inside Runic Skills' capability/attachment data; extended Pack Mule stacks should be normalized with `/skills packmule normalize` before uninstalling on `1.20.1` if items above vanilla stack size remain in inventories.

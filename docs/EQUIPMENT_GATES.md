# Equipment & Progression Gates

Runic Skills uses **action-scoped progression gates** to require specific skills before players can use, swing, wear, cast, craft, mine with, or operate advanced gear, spells, and workstations—including both hand-authored rules and the **Universal Automatic Gate** inference engine for modded content.

---

## How Action-Scoped Gates Work

Hold **`Shift`** over any item to see its exact requirements per action (`Use`, `Attack`, `Equip`, `Craft`, `Take`, `Mine`) along with which rule or system applied the lock.

![Weapon hover tooltip highlighting crimson Strength and Dexterity requirement gates](/screenshots/docs/runic-skills/equipment-skill-gate-tooltip.webp "Equipment tooltips clearly display red unmet or green satisfied Aptitude gates.")

Instead of one all-or-nothing item lock, Runic Skills tracks **10 distinct `LockAction` domains**:

| Domain | Action Constant | What It Controls |
| :--- | :--- | :--- |
| **Held Item Stack** | `USE` | Right-clicking / using an item (shields, bows, tools, totems, items) |
| **Held Item Stack** | `ATTACK` | Swinging a weapon at an entity |
| **Held Item Stack** | `EQUIP` | Wearing armor, Curios jewelry, or equipping into hands/off-hand (when enabled, `dropLockedItems = true` drops locked items from hands) |
| **Held Item Stack** | `CRAFT` | Crafting the item on tables/stations *(off for auto-gates by default so you can craft before unlocking)* |
| **Held Item Stack** | `TAKE` | Pulling a result or restricted item out of a container/station output slot |
| **Held Item Stack** | `MINE` | Breaking blocks with that tool (lets hybrid tools allow `ATTACK` before `MINE`, or vice versa) |
| **Spells** | `CAST` | Casting an Iron's Spells or Ars Nouveau spell *(separate from `EQUIP` on the spellbook itself!)* |
| **Blocks** | `INTERACT_BLOCK` | Right-clicking / opening / operating a placed workstation block |
| **Blocks** | `PLACE_BLOCK` | Placing a gated block into the world *(off for auto-gates by default)* |
| **Blocks** | `MINE_BLOCK` | Harvesting a target block type *(off for auto-gates by default)* |

> [!TIP]
> Separating `INTERACT_BLOCK` from `MINE_BLOCK` means you can always pick up and relocate a crafting station or anvil you placed by mistake even before you meet the skill requirement to **operate** it.

---

## Gate Resolution & Precedence Order

When multiple configurations, datapacks, or integrations speak about the same item, block, or spell for a given action, Runic Skills resolves them by strict layer precedence rather than load order:

1. **Pack Override** — Highest priority explicit rule override (`runicskills:override` / datapack rules using override precedence).
2. **Legacy Item Lock Config** (`config_lock`) — Entries in `config/RunicSkills/runicskills.lockItems.json5` (or added via `/registeritem` / KubeJS). Note: legacy action-blind IDs cover ordinary item actions, whereas explicit `"allow"` rules in typed datapacks can carve out per-action exemptions without hiding underlying locks elsewhere.
3. **Datapack Gate Rules** (`datapack`) — JSON rules in `data/<ns>/runicskills/gates/*.json` and `data/<ns>/runicskills/tconstruct_rules/*.json` (see [Pack Authors & Datapacks](PACK_AUTHORS.md)).
4. **Integration Providers** (`integration`) — Dedicated adapters for Tinkers' Construct, Immersive workstations/jewelry, Iron's Spells books & spells, Ars Nouveau glyphs, Apotheosis affixes/gems, ParCool gear, Tide, Simply Swords/More, etc.
5. **Universal Automatic Gates** (`inference`) — Inferred requirements generated for unconfigured modded content when `enableAutoGates = true`.
6. **Built-in Vanilla Defaults** (`builtin_default`) — Reviewed baseline gates for vanilla tiers (diamond, netherite, anvil, enchanting table, etc.).

Run [`/skills locks explain <target>`](COMMANDS.md#skills-locks) (while looking at a block with `/skills locks inspect block`, or checking a spell with `/skills locks inspect spell <id> [level]`) to inspect which exact layer won and why any alternatives were rejected.

---

## Universal Automatic Gates (`AutoGateEngine`)

When adding new content mods without manual lock scripts, Runic Skills' **Automatic Gate Engine** inspects items, blocks, and supported spell registries and assigns balanced requirements *only* where higher-precedence rules do not already decide the target and evidence confidence clears `autoGateMinimumConfidence` (`0.75` default).

### Default Coverage vs Opt-In Switches

| Setting (`runicskills.common.json5`) | Default | Effect |
| :--- | :---: | :--- |
| `enableAutoGates` | `true` | Master toggle for universal inference |
| `autoGateItems` | `true` | Discovers unconfigured modded tools, weapons, armor, shields, and spell focuses |
| `autoGateBlocks` | `true` | Discovers recognized workstations listed in `#runicskills:auto_gate/workstation` |
| `autoGateSpells` | `true` | Infers spell `CAST` requirements through supported native spell adapters |
| `autoGateCrafting` | `false` | Opt-in: leaves `CRAFT` ungated by inference so players can prepare/trade gear ahead of time |
| `autoGatePlacement` | `false` | Opt-in: leaves `PLACE_BLOCK` ungated by inference |
| `autoGateHarvestBlocks` | `false` | Opt-in: leaves `MINE_BLOCK` harvest targets ungated by inference beyond existing rules |
| `autoGateMinimumConfidence` | `0.75` | Minimum confidence (`0.0–1.0`) required before enforcing an inferred gate |
| `autoGateUseRoleFallbacks` | `true` | Applies a conservative low-tier profile when a role is clear but numeric tier stats are sparse |
| `autoGateRecipeEvidence` | `true` | Uses the **cheapest** crafting/upgrade route (never the costliest edge case) to nudge estimates |
| `autoGateLearnFromManualRules` | `false` | Keeps calibration anchored to `v1.json` (`reference_cap: 32`) rather than pack-specific overrides |

### Calibration & Fixed Reference Anchors

Inference compares unknown items against Runic Skills' built-in calibration corpus (`data/runicskills/gate_calibration/v1.json`) using fixed weights (**`45%` structural, `35%` intrinsic stats, `15%` recipe, `5%` tokens**) anchored at reference skill cap **`32`**. Crucially, the corpus includes **`explicit_ungated`** baseline rows (such as wooden tools) so weak modded gear never inherits diamond/gold requirements just for being the nearest gated neighbor, and feature ranges stay constant so an extreme late-game mod cannot skew the rest of the modpack.

### LIVE vs FROZEN Catalog Mode

- **`LIVE` (default)**: Rebuilds inferred gates dynamically on world load and `/skillsreload`.
- **`FROZEN`**: Keeps an accepted snapshot catalog locked even as surrounding configs shift. Pack authors can test changes safely with `/skills locks preview` and lock them in with `/skills locks apply-preview <token>`.

### Exclusions & Exceptions

To exempt specific items, blocks, spells, or entire mods from automatic inference without affecting manual rules:

- Config lists in `runicskills.common.json5`: `autoGateExcludedNamespaces`, `autoGateExcludedItems`, `autoGateExcludedBlocks`, `autoGateExcludedSpells`
- Datapack tags: `#runicskills:auto_gate/excluded` (items and blocks)
- Typed gate rule result: `"type": "exclude_from_inference"` in `data/<ns>/runicskills/gates/*.json`

---

## Scaling Policies & Special Protections

- **Skill-Cap Scaling (`scaleGeneratedLockRequirements`)**: Default `false`. When `true`, legacy generated requirements written against cap `32` scale proportionally when `skillMaxLevel` changes. Individual typed rules support explicit `"scaling"`: `"absolute"` (literal level), `"reference_32"` (scales from `32`), or `"native_cap_relative"`.
- **Master Item-Lock Toggle (`enableItemLocks`)**: Setting `enableItemLocks = false` disables all item locks globally (`runicskills.lockItems.json5` + integration item locks).
- **Apotheosis Rarity Gating**: Separate toggles `apothEnableAffixRarityGating` (default `true`, gates equipping/using affixed items by **Fortune**: Uncommon `4`, Rare `10`, Epic `18`, Mythic `26`, Ancient `32`) and `apothEnableGemRarityGating` (default `true`, gates gem socketing by the same Fortune thresholds).
- **`Scholar` Enchantment Tooltip Hiding**: Off by default (`enableScholarEnchantmentHiding = false`). When enabled by a pack, enchanted item tooltips conceal their enchantment names behind a *"requires Scholar"* line until the player unlocks the `Scholar` perk (Intelligence). When off, `Scholar` automatically marks itself disabled so nobody spends a slot on a no-op.

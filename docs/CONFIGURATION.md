# Configuration Reference

All Runic Skills configuration files live in the **`config/RunicSkills/`** subdirectory (on both `1.20.1 Forge` and `1.21.1 NeoForge`). Server-side `.json5` files are **server-authoritative**: when players join a server or LAN host, the server transmits effective settings, caps, perk requirements, disabled lists, and item locks automatically (`GameplayConfigCP`, `ConfigSyncCP`), and edits reload live via **`/skillsreload`**.

---

## Config Files Overview

| File (`config/RunicSkills/...`) | Format | Scope | Reload Behavior |
| :--- | :--- | :--- | :--- |
| **`runicskills.common.json5`** | JSON5 (`ConfigHolder`) | Server / World authoritative | Reloads live with `/skillsreload` (or transactional YACL UI on client/singleplayer) |
| **`runicskills.lockItems.json5`** | JSON5 (`ConfigHolder`) | Server / World authoritative | Custom item requirements; reloads live with `/skillsreload` and `/registeritem` |
| **`runicskills.titles.json5`** | JSON5 (`ConfigHolder`) | Server / World authoritative | Custom/modified title requirements; reloads live with `/skillsreload` |
| **`runicskills.convergence-items.json5`** | JSON5 (`ConfigHolder`) | Server / World authoritative | Fortune convergence item conversion table; reloads live with `/skillsreload` |
| **`runicskills-client.toml`** | TOML (Forge/NeoForge Client Spec) | Client-only UI & VFX | Applied locally on client; no server authority |

> [!TIP]
> For dedicated servers or modpack distribution, place pre-tuned `.json5` and `-client.toml` files inside your instance's `config/RunicSkills/` directory (or pack overrides; unlike Forge `*-server.toml` files inside `<world>/serverconfig/`, Runic Skills reads its `.json5` configs directly from `config/RunicSkills/`).

---

## Core Progression, Caps & Economy (`runicskills.common.json5`)

| Key | Type & Range | Default | Effect |
| :--- | :--- | :---: | :--- |
| `skillMaxLevel` | `int` (`2..1000`) | `32` | Maximum level of any individual skill |
| `playersMaxGlobalLevel` | `int` (`32..99999`) | `256` | Combined level budget across all 10 skills when `globalLevelCapMode = "custom"` |
| `globalLevelCapMode` | `"custom"` \| `"sum_of_skill_caps"` | `"custom"` | `"custom"` uses `playersMaxGlobalLevel`; `"sum_of_skill_caps"` sets budget automatically to `10 × skillMaxLevel` |
| `skillFirstCostLevel` | `int` (`1..1000`) | `5` | Starting offset in vanilla XP-point cost calculation |
| `skillLevelUpCostMultiplier` | `float` (`0.1..10.0`) | `1.0` | Global multiplier applied to skill level-up XP costs |
| `skillLevelUpMinCost` | `int` (`0..10000`) | `1` | Minimum non-creative XP points required per level-up (after multipliers/discounts) |
| `maxActivePerks` | `int` (`0..256`) | `0` | Flat maximum simultaneously active perks (`0` = unlimited) |
| `perksPerGlobalLevel` | `float` (`0.0..16.0`) | `0.0` | Scaled active-perk cap: `floor(earnedGlobalLevel * perksPerGlobalLevel)` |
| `maxPerkBudgetCap` | `int` (`0..256`) | `0` | Hard ceiling on the `perksPerGlobalLevel`-derived cap (`0` = uncapped) |
| `perkSwapCooldownTicks` | `int` (`0..72000`) | `0` | Cooldown in ticks (`20 = 1s`) between enabling perks (`off -> on`) |
| `disabledPerks` | `List<String>` | `[]` | Registry IDs or bare paths (`"berserker"`) to disable |
| `disabledPassives` | `List<String>` | `[]` | Passive registry paths to disable (removes modifiers on login/reload without deleting saved levels) |
| `disabledPowers` | `List<String>` | `[]` | Power IDs/paths to disable |
| `hideDisabledPerks` | `boolean` | `false` | Hide disabled perks from the Skills UI instead of showing locked buttons |
| `hideDisabledPassives` | `boolean` | `false` | Hide disabled passives from the Skills UI |
| `hideDisabledPowers` | `boolean` | `false` | Hide unequipped disabled Powers from the Powers Panel |
| `enablePackMule` | `boolean` | `true` | Enable extended 128/192/256 inventory stacking for Strength Pack Mule ranks |
| `packMuleExclusions` | `List<String>` | `[]` | Item IDs (`ns:item`) or tags (`#ns:tag`) excluded from Pack Mule stacking |
| `displayTitlesAsPrefix` | `boolean` | `true` | Display earned player titles as chat prefixes |
| `titlesUseCustomName` | `boolean` | `true` | Deprecated/ignored since `2.0.0` (kept only for schema compatibility) |
| `showPotionsHud` | `boolean` | `true` | Render active potion overlay inside the Skills screen |
| `checkForUpdates` | `boolean` | `true` | Automatically check for mod updates on startup |
| `craftRewardMaxExtraOutputs` | `int` (`0..4`) | `1` | Maximum bonus copies any single craft can yield across all crafting perks (`0` disables) |
| `recyclingEnabled` | `boolean` | `true` | Enable `Resource Efficiency` and `Salvage Expert` grindstone recovery |
| `autoRepairPointsPerSecondAt100` | `float` (`0.0..20.0`) | `4.0` | Durability points restored per second at 100% `Auto Repair` rate |

### Individual Perk & Passive Tuning Pattern

`HandlerCommonConfig` exposes **`550` `<perkName>RequiredLevel`** keys (range `-1..32`; negative disables the perk dynamically without removing its registry ID from save files) and **`422` `<perkName>Percent`** / numeric tuning keys (for probabilities, durations, windows, and bonus caps such as `hagglerPercent = 20`, `cleaveRangeBlocks = 3.0`, `cleaveMaxTargets = 6`, `manaShieldXpPerHalfHeart = 4`, `treasureHunterItemList`, etc.).

Every passive also has:
- `<passiveName>Value` — total bonus at maximum passive rank (e.g. `attackDamageValue = 1.5`, `maxHealthValue = 20.0`, `xpBonusValue = 0.25`, `magicResistValue = 0.5`).
- `<passiveName>PassiveLevels` (`int[]`) — skill levels required per rank (for example `[5, 8, 11, 14, 17, 20, 23, 26, 29, 32]` for 10-rank passives, or `[8, 14, 20, 26, 32]` for 5-rank passives). **Do not change the array length.**

---

## Powers & Gate Settings (`runicskills.common.json5`)

| Key | Type & Range | Default | Effect |
| :--- | :--- | :---: | :--- |
| `powerMarkSkillPercent` | `int` (`0..100`) | `40` | Governing-skill percentage of `skillMaxLevel` required for Tier 1 Marks (`Lvl 13` at `32`) |
| `powerSealSkillPercent` | `int` (`0..100`) | `65` | Governing-skill percentage required for Tier 2 Seals (`Lvl 21`) |
| `powerSealSecondarySkillPercent` | `int` (`0..100`) | `30` | Secondary Intelligence percentage required for Seals (`Lvl 10`) |
| `powerCrownSkillPercent` | `int` (`0..100`) | `90` | Governing-skill percentage required for Tier 3 Crowns (`Lvl 29`) |
| `powerCrownTotalSkillPercent` | `int` (`0..100`) | `70` | Total earned global skill % of `playersMaxGlobalLevel` for Crowns (`180` at `256`) |
| `powerRequirePrerequisiteChain` | `boolean` | `true` | Require equipped same-school Mark for Seal, and Seal for Crown |
| `powerEnforcePointBudget` | `boolean` | `true` | Enforce Power Point budget (`1/2/3` PP per Mark/Seal/Crown) |
| `powerPointBudgetMax` | `int` (`0..999`) | `14` | Maximum Power Points available at global level cap |
| `powerEnableExperimentalContent` | `boolean` | `false` | Show/allow `INERT` experimental Powers (none ship `INERT` by default) |
| `enableItemLocks` | `boolean` | `true` | Master toggle for `runicskills.lockItems.json5` and generated item locks |
| `dropLockedItems` | `boolean` | `false` | Force-drop locked items from player hands when held illegally |
| `scaleGeneratedLockRequirements` | `boolean` | `false` | Scale legacy generated requirements linearly when `skillMaxLevel != 32` |
| `enableScholarEnchantmentHiding` | `boolean` | `false` | Hide enchantment names behind *"requires Scholar"* unless `Scholar` perk is active |
| `enableAutoGates` | `boolean` | `true` | Enable Universal Automatic Gate engine |
| `autoGateItems` / `Blocks` / `Spells` | `boolean` | `true` / `true` / `true` | Enable automatic gate discovery per domain |
| `autoGateCrafting` / `Placement` / `HarvestBlocks` | `boolean` | `false` | Opt-in inference for `CRAFT`, `PLACE_BLOCK`, and target `MINE_BLOCK` |
| `autoGateMinimumConfidence` | `float` (`0.0..1.0`) | `0.75` | Confidence floor for enforcing an inferred requirement |
| `autoGateUseRoleFallbacks` / `RecipeEvidence` | `boolean` | `true` / `true` | Conservative role fallbacks & cheapest-recipe nudges |
| `autoGateLearnFromManualRules` | `boolean` | `false` | Include manual rules as calibration examples (off by default) |
| `autoGateExcludedNamespaces` / `Items` / `Blocks` / `Spells` | `List<String>` | `[]` | Exclusion lists for universal inference |
| `autoGateMode` | `"LIVE"` \| `"FROZEN"` | `"LIVE"` | `"LIVE"` rebuilds on reload; `"FROZEN"` keeps an accepted snapshot |
| `discoveredLockLevelMultiplier` | `float` (`0.1..3.0`) | `1.0` | Global multiplier for registry-discovered item locks |
| `disabledDiscoveredLockMods` / `Items` | `List<String>` | `[]` | Namespaces or item IDs excluded from registry-discovered item locks |
| `logTaczGunNames` / `logSpellIds` | `boolean` | `false` / `false` | Log fired TaCZ gun IDs or cast Iron's Spells IDs for easier rule authoring |

---

## Integration Toggles & Key Values (`runicskills.common.json5`)

| Family | Master & Lock Toggles | Key Tunables (Defaults) |
| :--- | :--- | :--- |
| **Iron's Spells** | `enableIronsSpellbooksIntegration` (`true`), `enableIronsSpellbooksLockItems` (`true`), `enableSpellLocks` (`true`), `ironsSpellGateModel` (`"METADATA"`) | `ironsBaseSpellGatingLevel` (`4`), `ironsSpellLevelScaleFactor` (`2.0`), `ironsSpellDamageScalePerLevel` (`0.02`), `ironsCooldownReductionPerLevel` (`0.01`, max `0.5`), `ironsSpellLevelBonusThreshold` (`24` / `32`), `wellspringManaBonus` (`50.0`), `spellEchoProbability` (`8`), `manaBulwarkManaPerDamage` (`2`) |
| **Ars Nouveau** | `enableArsNouveauIntegration` (`true`), `arsEnableSpellGating` (`true`), `arsEnableFamiliarGating` (`true`) | `arsBaseSpellGatingLevel` (`4`), `arsSpellComplexityScaleFactor` (`1.5`), `arsFamiliarRequiredMagicLevel` (`12`), `arsSpellDamageScalePerLevel` (`0.02`), `arsGlyphMasteryAmplification` (`1.0`) |
| **Apprentice's Codex** | `enableApprenticeCodexIntegration` (`true`), `codexAutomationGatePolicy` (`"DEVICE"`) | — |
| **Apotheosis & Apothic** | `enableApotheosisIntegration` (`true`), `apothEnableAffixRarityGating` (`true`), `apothEnableGemRarityGating` (`true`), `apothEnableGemBonusSlot` (`false`), `apothicDelegateCritDamage`/`MiningSpeed`/`ArrowDamage` (`true`) | `apothRarityUncommonLevel` (`4`), `Rare` (`10`), `Epic` (`18`), `Mythic` (`26`), `Ancient` (`32`), `apothEnchantingScalePerLevel` (`0.5`), `apothGemBonusSlotThreshold` (`28`), `socketVirtuosoBonus` (`1`), `apothicApprenticeBonus` (`2`), `gemThreadedArmorPerSocket` (`0.5`), `runicSalvagerProbability` (`4`, modifier `2.0`), `gemAttunementProbability` (`6`) |
| **Tinkers' Construct** *(1.20.1)* | `enableTConstructIntegration` (`true`), `Perks` (`true`), `Powers` (`true`), `LockItems` (`true`), `tconstructAllowAutomationRewards` (`false`), plus per-addon toggles (`enableTcIntegrationsIntegration`, `TinkersLevelling`, `TinkersDelight`, `TinkersAdvanced`, `TinkersThinking`, `TinkersJewelry`) | `tconstructRepairBonusCap` (`0.5`), `tconstructWorkshopFocusSeconds` (`60`), `Radius` (`16`), `tconstructWorkshopBonusCap` (`0.25`), `tconstructNewDamageBonusCap` (`0.30`), `Mining` (`0.25`), `ActionSpeed` (`0.20`), `WearAvoidance` (`0.25`), `DamageReduction` (`0.25`), `ResourceDiscount` (`0.25`) |
| **Immersive Suite** *(1.20.1)* | `enableImmersiveSmithingIntegration` / `Tanning` / `Enchanting` / `Jewelry` / `Apotheosis` (`true`), `enableImmersivePerks` / `Powers` / `LockItems` (`true`), `immersiveCraftGates` (`true`), `immersiveRitualTierGates` (`true`) | `immersiveLevelMultiplier` (`1.0`), `immersiveRitualBand0..5MagicLevel` (`0, 0, 6, 12, 18, 24`), `immersiveSmithingExperience` (`6`), `imsTrueTemperPoints` (`5`), `imsSecondHeatPercent` (`25`), `imeThriftyRitualPercent` (`50`), `imeAttunedHandsPercentPerRank` (`6`) |
| **ParCool 4.x** | `enableParCoolIntegration` (`true`), `ActionGating` (`true`), `parcoolEnforceSkillTreePrerequisites` (`true`), `parcoolPerksCountTowardBudget` (`false`), `enableParCoolLockItems` (`true`) | `parcoolMaxStaminaValue` (`1600.0`), `parcoolStaminaRecoveryValue` (`8.0`), `parcoolFastRunSpeedValue` (`0.016`); stamina passives auto-disable and hide when ParCool uses `parcool:hunger` or `parcool:none` |
| **Four-Mod Suite** | `<mod>IntegrationMode` (`"auto"` \| `"observe"` \| `"off"`), `AutomaticEquipmentGates` (`true`), `Perks` (`true`), `Powers` (`true`) for `simplySwords`, `simplyMore`, `tom`, `tide` | `tomAquaAttunementPercent` (`5`), `tideManyWatersPercent` (`10`), `tideSureLineHundredths` (`2`), `ssMeasuredSteelPercent` (`5`), `smCouchedDisciplinePercent` (`15`), `ssRelicCarePercent` (`10`) |
| **Arsenal / World Mods** | `enableSpartanIntegration`, `IceAndFire`, `Jewelcraft`, `Culinary`, `culinaryEnableFoodEffectBoost`, `Starcatcher`, `Overgeared`, `FTBQuests`, `McaReputation` (`true`) + per-mod `*EnableLockItems` | `spartanLevelMultiplier` / `iceFire` / `locks` / `samurai` / `moreVanilla` / `jewelcraft` (`1.0`), `spartanMasteryBonusPerLevel` (`0.01`), `locksmithProbability` (`4`), `CooldownMinutes` (`20`), `anglerLuckPercent` (`7`), `mcaReputationTierSkillLevels` (`1`), `trophyHunterBossNamespaces` (`["apotheosis", "cataclysm", "iceandfire", "mowziesmobs", "saintsdragons", "bosses_of_mass_destruction", "block_factorys_bosses", "legendary_monsters", "callfromthedepth_", "deeperdarker", "godforged"]`) |

---

## Custom List Config Files (`config/RunicSkills/*.json5`)

- **`runicskills.lockItems.json5`**: Holds `lockItemList` strings (`modid:item#skill:level;skill2:level<droppable>`). Append `<droppable>` if you only want to prevent held/used actions without locking drops. Manage interactively using `/registeritem <skill> <level>`.
- **`runicskills.convergence-items.json5`**: Holds `convergenceItemList` entries formatted `input_mod:input_item#result_mod:result_item` for the Fortune **Convergence** crafting bonus (grants 1 result item cleanly).
- **`runicskills.titles.json5`**: Holds JSON title definitions with `id`, `nameKey`, `descKey`, `alwaysOwned`, `removable`, `requiredCondition` (`Type/Variable/Comparator/Expected`, such as `Skill/strength/GREATER_OR_EQUAL/16` or `Advancement/mod:path/equals/true`), and enable flags.

---

## Client Preferences (`config/RunicSkills/runicskills-client.toml`)

Controls HUD visibility, tab positioning, sorting, and VFX intensity on each player's client:

![Runic Skills client configuration overlay customizing HUD position, alerts, and notifications](/screenshots/docs/runic-skills/client-config-settings-screen.webp "Personalize HUD XP overlays and toast alerts safely from the client menu.")

- **Inventory Tabs**: `inventoryTabsEnabled`, `inventoryTabsAnchor`, `inventoryTabsOffsetX`, `inventoryTabsOffsetY`, `inventoryTabsDragToMove`, `inventoryTabsAvoidRecipeBook`, `inventoryTabsAvoidEffects`, `legendaryTabsPriority`.
- **Skills UI Sorting & Labels**: `showPerkModName`, `showTitleModName`, `sortPassive`, `sortPerk`.
- **Powers VFX & Feedback**: `highContrastRunes`, `powerParticleMultiplier`, `powerVfxQuality`, `powerProcSounds`, `powerHudFeedback`.

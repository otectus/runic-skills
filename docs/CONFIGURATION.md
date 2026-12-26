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
| `perkSwapCooldownTicks` | `int` (`0..72000`) | `0` | Cooldown in ticks (`20 = 1s`, e.g. `1200 = 60s`) between enabling unspent perks (`0 -> 1+`). Rank-ups (`1 -> 2`) and disables (`>= 1 -> 0`) always bypass swap cooldown, rejected/canceled toggles never start it, budget-exempt ParCool perks still obey it, remaining seconds render in tooltips/detail footer/denial notices, and `/skillsreload` clamps active timers immediately |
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

Switching an integration off has the same effect on its perks, passives and Powers as removing the mod: they are hidden, have no effect, and stay suspended for players who own them until you switch it back on. Features with a standalone behaviour use that instead. `/skillsreload` applies the change, but Tinkers' Construct needs a restart if the game was started with it off. See [Feature Availability](FEATURE_AVAILABILITY.md).

| Family | Master & Lock Toggles | Key Tunables (Defaults) |
| :--- | :--- | :--- |
| **Iron's Spells** | `enableIronsSpellbooksIntegration` (`true`), `enableIronsSpellbooksLockItems` (`true`), `enableSpellLocks` (`true`), `ironsSpellGateModel` (`"METADATA"`) | `ironsBaseSpellGatingLevel` (`4`), `ironsSpellLevelScaleFactor` (`2.0`), `ironsSpellDamageScalePerLevel` (`0.02`), `ironsCooldownReductionPerLevel` (`0.01`, max `0.5`), `ironsSpellLevelBonusThreshold` (`24` / `32`), `wellspringManaBonus` (`50.0`), `spellEchoProbability` (`8`), `manaBulwarkManaPerDamage` (`2`) |
| **Ars Nouveau** | `enableArsNouveauIntegration` (`true`), `arsEnableSpellGating` (`true`), `arsEnableFamiliarGating` (`true`) | `arsBaseSpellGatingLevel` (`4`), `arsSpellComplexityScaleFactor` (`1.5`), `arsFamiliarRequiredMagicLevel` (`12`), `arsSpellDamageScalePerLevel` (`0.02`), `arsGlyphMasteryAmplification` (`1.0`) |
| **Apprentice's Codex** | `enableApprenticeCodexIntegration` (`true`), `codexAutomationGatePolicy` (`"DEVICE"`) | — |
| **Apotheosis & Apothic** | `enableApotheosisIntegration` (`true`), `apothEnableAffixRarityGating` (`true`), `apothEnableGemRarityGating` (`true`), `apothEnableGemBonusSlot` (`false`), `apothicDelegateCritDamage`/`MiningSpeed`/`ArrowDamage` (`true`) | `apothRarityUncommonLevel` (`4`), `Rare` (`10`), `Epic` (`18`), `Mythic` (`26`), `Ancient` (`32`), `apothEnchantingScalePerLevel` (`0.5`), `apothGemBonusSlotThreshold` (`28`), `socketVirtuosoBonus` (`1`), `apothicApprenticeBonus` (`2`), `gemThreadedArmorPerSocket` (`0.5`), `runicSalvagerProbability` (`4`, modifier `2.0`), `gemAttunementProbability` (`6`) |
| **Tinkers' Construct** *(1.20.1)* | `enableTConstructIntegration` (`true`), `Perks` (`true`), `Powers` (`true`), `LockItems` (`true`), `tconstructAllowAutomationRewards` (`false`), plus per-addon toggles (`enableTcIntegrationsIntegration`, `TinkersLevelling`, `TinkersDelight`, `TinkersAdvanced`, `TinkersThinking`, `TinkersJewelry`) | `tconstructRepairBonusCap` (`0.5`), `tconstructWorkshopFocusSeconds` (`60`), `Radius` (`16`), `tconstructWorkshopBonusCap` (`0.25`), `tconstructNewDamageBonusCap` (`0.30`), `Mining` (`0.25`), `ActionSpeed` (`0.20`), `WearAvoidance` (`0.25`), `DamageReduction` (`0.25`), `ResourceDiscount` (`0.25`) |
| **Immersive Suite** *(1.20.1)* | `enableImmersiveSmithingIntegration` / `Tanning` / `Enchanting` / `Jewelry` / `Apotheosis` (`true`), `enableImmersivePerks` / `Powers` / `LockItems` (`true`), `immersiveCraftGates` (`true`), `immersiveRitualTierGates` (`true`) | `immersiveLevelMultiplier` (`1.0`), `immersiveRitualBand0..5MagicLevel` (`0, 0, 6, 12, 18, 24`), `immersiveSmithingExperience` (`6`), `imsTrueTemperPoints` (`5`), `imsSecondHeatPercent` (`25`), `imeThriftyRitualPercent` (`50`), `imeAttunedHandsPercentPerRank` (`6`) |
| **ParCool (`3.4.3.3` & `4.0.2.0`)** | `enableParCoolIntegration` (`true`), `enableParCoolActionGating` (`true`), `parcoolEnforceSkillTreePrerequisites` (`true`), `parcoolPerksCountTowardBudget` (`false`), `enableParCoolLockItems` (`true`), `parcoolCompatibilityDiagnostics` (`true`) | `parcoolMaxStaminaValue` (`1600.0`), `parcoolStaminaRecoveryValue` (`8.0`), `parcoolFastRunSpeedValue` (`0.016`, `4.0.2.0` only); stamina passives auto-disable and hide when ParCool uses Hunger, None/Infinite, or Epic Fight stamina |
| **Epic Fight (`20.15.5` / `21.18.0`)** | `enableEpicFightIntegration` (`true`), `epicFightCompatibilityDiagnostics` (`true`) | Uses existing `enableItemLocks` / `apothEnableAffixRarityGating` for pre-stamina attack/skill/guard gates; delegates Epic Fight stamina, stun, and skillbooks upstream |
| **Four-Mod Suite** | `<mod>IntegrationMode` (`"auto"` \| `"observe"` \| `"off"`), `AutomaticEquipmentGates` (`true`), `Perks` (`true`), `Powers` (`true`) for `simplySwords`, `simplyMore`, `tom`, `tide` | `tomAquaAttunementPercent` (`5`), `tideManyWatersPercent` (`10`), `tideSureLineHundredths` (`2`), `ssMeasuredSteelPercent` (`5`), `smCouchedDisciplinePercent` (`15`), `ssRelicCarePercent` (`10`) |
| **Arsenal / World Mods** | `enableSpartanIntegration`, `IceAndFire`, `Jewelcraft`, `Culinary`, `culinaryEnableFoodEffectBoost`, `Starcatcher`, `Overgeared`, `FTBQuests`, `McaReputation` (`true`) + per-mod `*EnableLockItems` | `spartanLevelMultiplier` / `iceFire` / `locks` / `samurai` / `moreVanilla` / `jewelcraft` (`1.0`), `spartanMasteryBonusPerLevel` (`0.01`), `locksmithProbability` (`4`), `CooldownMinutes` (`20`), `anglerLuckPercent` (`7`), `mcaReputationTierSkillLevels` (`1`), `trophyHunterBossNamespaces` (`11` defaults on Forge 1.20.1: `["apotheosis", "cataclysm", "iceandfire", "mowziesmobs", "saintsdragons", "bosses_of_mass_destruction", "block_factorys_bosses", "legendary_monsters", "callfromthedepth_", "deeperdarker", "godforged"]`; `10` defaults on NeoForge 1.21.1, omitting `"saintsdragons"`) |

---

## Practical Interoperability Recipes (`runicskills.common.json5`)

- **Enable Runic parkour gating on legacy ParCool `3.4.3.3` (or `4.0.2.0`) without consuming combat perk slots *(default)*:**
  ```json5
  "enableParCoolIntegration": true,
  "enableParCoolActionGating": true,
  "parcoolEnforceSkillTreePrerequisites": true,
  "parcoolPerksCountTowardBudget": false
  ```
- **Keep ParCool stamina passives/gear gates active while letting players use all parkour moves freely without unlocking perks:**
  ```json5
  "enableParCoolIntegration": true,
  "enableParCoolActionGating": false
  ```
- **Epic Fight + ParCool shared stamina mode:** When ParCool is configured to consume Epic Fight stamina (`stamina_type = "epicfight:epicfight"` on `4.0.2.0` or `EPIC_FIGHT` on `3.4.3.3`), leave `enableEpicFightIntegration = true` and `enableParCoolIntegration = true`; Runic automatically stands down `parcool_max_stamina` and `parcool_stamina_recovery` so only Epic Fight's single stamina pool is used.
- **Require a 60-second cooldown between equipping new perks (while allowing instant disables and multi-rank upgrades):**
  ```json5
  "perkSwapCooldownTicks": 1200
  ```
  Run `/skillsreload` after editing to update or clear active swap timers across online players immediately.

---

## Custom List Config Files (`config/RunicSkills/*.json5`)

- **`runicskills.lockItems.json5`**: Holds `lockItemList`, a JSON array of `LockItem` objects (`Item`, `Skills: [{ Skill, Level }]`, optional `Allow: true`, optional `Source`; snake_case keys `item`/`skills`/`skill`/`level`/`allow`/`source` are also accepted for legacy compatibility). Example:
  ```json5
  {
    "lockItemList": [
      {
        "Item": "minecraft:totem_of_undying",
        "Skills": [
          { "Skill": "Constitution", "Level": 16 },
          { "Skill": "Magic", "Level": 12 }
        ]
      }
    ]
  }
  ```
  Manage entries interactively in-game using `/registeritem <skill> <level>` (or `/registeritem <skill> 0` to drop a requirement), or author action-scoped rules in `data/<ns>/runicskills/gates/*.json`.
- **`runicskills.convergence-items.json5`**: Holds `convergenceItemList` string entries formatted `input_mod:input_item#result_mod:result_item` for the Fortune **Convergence** crafting bonus (grants 1 result item cleanly).
- **`runicskills.titles.json5`**: Holds `titleList`, a JSON array of `TitleModel` objects with `TitleId` (alt `title_id`), `Conditions` (alt `conditions` — list of `<Type>/<Variable>/<Comparator>/<Expected>` strings such as `skill/Strength/greater_or_equal/16`, `advancement/mod:path/equals/true`, or `special/dimension/equals/minecraft:the_nether`), `Default` (alt `default`, boolean), and `HideRequirements` (alt `hide_requirements`, boolean).

---

## Client Preferences (`config/RunicSkills/runicskills-client.toml`)

Controls HUD overlays, sorting, Powers VFX/accessibility, and inventory tab positioning locally on each player's client (`ForgeConfigSpec` on 1.20.1 Forge / `ModConfigSpec` on 1.21.1 NeoForge):

![Runic Skills client configuration overlay customizing HUD position, alerts, and notifications](/screenshots/docs/runic-skills/client-config-settings-screen.webp "Personalize HUD XP overlays and toast alerts safely from the client menu.")

| Section | Key | Type / Valid Values | Default | Effect |
| :--- | :--- | :--- | :---: | :--- |
| `[general]` | `showCriticalRollPerkOverlay` | `boolean` | `true` | Show the critical-roll perk trigger overlay |
| `[general]` | `showLuckyDropPerkOverlay` | `boolean` | `true` | Show the lucky-drop perk trigger overlay |
| `[general]` | `showPerkModName` | `boolean` | `false` | Display the owning mod name on perk tooltips |
| `[general]` | `showTitleModName` | `boolean` | `false` | Display the owning mod name on title tooltips |
| `[general]` | `sortPassive` | `ByName` \| `ByReverseName` | `ByName` | Default sort order in the Passives list |
| `[general]` | `sortPerk` | `ByName` \| `ByReverseName` \| `ByLevel` | `ByLevel` | Default sort order in the Perks list |
| `[general]` | `legendaryTabsPriority` | `int` (`0..10000`) | `15` | Skills tab priority inside Legendary Tabs (`15` places it immediately after Inventory `10`) |
| `[powers]` | `powerVfxQuality` | `"OFF"` \| `"REDUCED"` \| `"FULL"` | `"FULL"` | World particle density for Power procs (`OFF` disables particles; `REDUCED` uses ~40%) |
| `[powers]` | `powerHudFeedback` | `boolean` | `true` | Show hotbar proc cards (up to 3 simultaneous; repeats increment a counter) |
| `[powers]` | `powerProcSounds` | `boolean` | `true` | Play short proc sounds (concurrency-capped) |
| `[powers]` | `powerScreenShake` | `boolean` | `false` | Allow camera shake on Power procs *(off by default for accessibility)* |
| `[powers]` | `powerFlashes` | `boolean` | `false` | Allow full-screen flashes on high-tier procs *(off by default for photosensitivity)* |
| `[powers]` | `highContrastRunes` | `boolean` | `false` | Render proc runes in white on a dark backing instead of school colors |
| `[powers]` | `powerParticleMultiplier` | `double` (`0.0..2.0`) | `1.0` | Scales proc particle counts (subject to hard manager caps) |
| `[tabs]` | `inventoryTabsEnabled` | `boolean` | `true` | Draw Runic Skills' built-in inventory tab strip (auto-suppressed when L2Tabs, Legendary Tabs, or CustomNPCs draws it) |
| `[tabs]` | `inventoryTabsAnchor` | `"AUTO"` \| `"TOP_LEFT"` \| `"TOP_RIGHT"` \| `"LEFT"` \| `"RIGHT"` \| `"BOTTOM_LEFT"` \| `"BOTTOM_RIGHT"` | `"AUTO"` | Anchor edge for the built-in tab strip (`AUTO` avoids overlaps dynamically) |
| `[tabs]` | `inventoryTabsOffsetX` | `int` (`-500..500`) | `0` | Horizontal pixel nudge from resolved anchor (updated by Shift-drag) |
| `[tabs]` | `inventoryTabsOffsetY` | `int` (`-500..500`) | `0` | Vertical pixel nudge from resolved anchor (reset by Shift-right-click) |
| `[tabs]` | `inventoryTabsAvoidRecipeBook` | `boolean` | `true` | Let `AUTO` avoid the open recipe book |
| `[tabs]` | `inventoryTabsAvoidEffects` | `boolean` | `true` | Let `AUTO` avoid the active potion effects panel |
| `[tabs]` | `inventoryTabsDragToMove` | `boolean` | `true` | Allow Shift-drag repositioning and Shift-right-click reset in inventory |
| `[tabs]` | `customNpcsNativeTabs` | `boolean` | `true` | Place the Skills tab inside CustomNPCs' native tab strip when CustomNPCs is installed |

# Mod Integrations

Runic Skills connects directly to over two dozen major content, magic, parkour, combat, smithing, culinary, and pack-management mods. Every integration loads conditionally based on installed mods, offers only the perks, passives, Powers, titles and locks that work in that pack, and respects server-authoritative toggles in `config/RunicSkills/runicskills.common.json5`.

> [!NOTE]
> Use [`/skills integrations status`](COMMANDS.md#skills-integrations) in-game at any time to verify which integrations are **ACTIVE**, **UNAVAILABLE**, **DISABLED**, or **OMITTED** (on 1.21.1 NeoForge), and why. Use `/skills integrations features` to see which perks, passives, Powers and titles that leaves you with. [Feature Availability](FEATURE_AVAILABILITY.md) lists the requirements of every one.

---

## Crafting, Smithing & Tinkers' Construct

### Tinkers' Construct (`tconstruct`) + 6 Add-ons *(1.20.1 Forge)*

When **Tinkers' Construct** (`3.11.2.166` stable or `3.12.0.220`+ beta) is installed:

- **Version Seam Behavior (`2.4.1`+)**: On Tinkers' Construct `3.11.2.166`, all `10/10` native mixins, all 16 Tinkers' perks, all 12 Artifice Powers, and Workshop Focus run in full. On Tinkers' Construct `3.12.x` (`3.12.0.220` / `3.12.1.237`), `TConstructProfile` applies the `3/3` core wear/station seams (`MixToolDamageUtil312` for **Precision Tools** and `MixTinkerStationBlockEntity` / `MixLazyResultContainer` for **Tinker's Touch**), while Tinkers'-specific perks, Keystone upgrade service, add-on perks, and the 12 Artifice Powers remain dormant under `Capability.NATIVE_CONTENT` (verified for `3.11` only).
- **Composite Tool & Material Gating (`enableTConstructLockItems`)**: Reads each Tinkers tool's actual part materials, definition roles, and tiers rather than relying on item ID alone. A hybrid mattock or broad weapon can require `Building`/`Tinkering` to mine while still letting `Strength` handle melee swings—and if some modded material cannot be identified, tooltips note *"Some native material data is unknown; known requirements still apply."*
- **Keystone Tinker & Bonus Upgrade Slot (`runicskills:keystone`)**: With the **Keystone Tinker** perk (`tc_keystone_tinker`, Tinkering) unlocked, craft the **Keystone** Tinkers' Station service (`minecraft:netherite_ingot` + `minecraft:amethyst_shard`) on `#runicskills:keystone_eligible` gear (`#tconstruct:modifiable/bonus_slots`) to gain **+1 permanent upgrade slot**.
- **Workshop Focus (`/skills tinkers workshop focus`)**: Stand within `16` blocks of a Smeltery, Foundry, or Melting controller (`tconstructWorkshopFocusRadius = 16`, up to `60s`, associating up to `8` casting tables/basins) to let active focus perks accelerate melting (`Thermal Rhythm`) and casting cooling (`Workshop Cadence`), capped combined by `tconstructWorkshopBonusCap = 0.25`. Unattended automation never claims player work (`tconstructAllowAutomationRewards = false`).
- **Tinkering Artifice Powers (`12` Powers)**: Four Marks, four Seals, and four Crowns dedicated to heat workflows, casting cadence, repair memory, and multi-material tools (`enableTConstructPowers`).
- **Bounded Repair & Additive Caps**: Runic repair bonuses cap at `+50%` (`tconstructRepairBonusCap = 0.5`), outgoing damage bonuses at `+30%`, mining at `+25%`, action/draw speed at `+20%`, incoming damage reduction at `25%`, resource discounts at `25%`, and wear avoidance at `25%` across new Tinkers add-on perks.
- **6 Add-on Compatibility Layers** (`14` dedicated perks total, independently toggleable):
  - **TCIntegrations**: *Mana Polisher* (waives Botania repair mana), *Source Tempering* (Empowers next Ars Nouveau spell after Ars source repair), *Clockwork Alternation* (main/offhand wear avoidance), *Soulsteel Resolve* (knockback resistance on Soul Stained hits).
  - **Tinkers' Levelling Addon**: *Seasoned Hands* (`+10%` native tool XP—never grants player XP or stacks exponentially).
  - **Tinkers' Delight**: *Banquet of Cinders* (`+3%` primary melee damage while its native food buff is active).
  - **Tinkers' Advanced**: *Charged Craft* (`10%` Forge Energy waiver on tool operations, minimum 1 FE if positive).
  - **Tinkers' Thinking**: *Last Thought* (temporary wear avoidance after native reprieve), *Studied Recall* (returns `15%` of consumed orb XP), *Embellished Focus* (`+4%` melee damage with Tinkers' Thinking melee modifiers).
  - **Tinkers' Jewelry**: *Jeweler's Setting* (wear avoidance on newly taken station jewelry), *Gem Attunement* (`+3%` melee damage while worn), *Undying Lustre* (`25%` wear avoidance while a ring charges its save), *Polished Facet* (`+8%` station repair durability).

> [!IMPORTANT]
> If your modpack uses **Tinkers' Construct `3.11.2.166` + Tinkers' Jewelry `1.2.0`**, pair it with **Mantle `1.11.113`** (`1.11.97` can deadlock during parallel initialization). See [Compatibility & Ports](COMPATIBILITY.md#companion-mod-compatibility-known-pins-1201-forge-1211-neoforge).

---

### Immersive Crafting Suite (`1.1.0`) *(1.20.1 Forge)*

Runic Skills natively integrates all five crafting mods (**Immersive Smithing**, **Immersive Tanning**, **Immersive Enchanting**, **Immersive Jewelry**, **Immersive Apotheosis**) plus **Immersive Brewing**'s *Master Brewer* title (`2.5.1+`), adding **19 perks**, **4 Artisan Powers** (`3` Marks, `1` Seal), **5 mastery titles**, and **station/ritual gates**:

- **Immersive Smithing (`immersive_smithing`)**: Quenching at the Smith's Trough awards `6 XP` at quality 50 (`0.5×` at `0` up to `1.5×` at `100`). Perks add forge/anvil quality points (*True Temper*, *Keen Edge*), fault rescues (*Second Heat*), metal savings (*Frugal Smith*), grindstone XP level reductions (*Patient Grinder*), and extra forging time (*Steady Hammer*). Unlocks **Master Smith** title (*Master Smith* adv. + Tinkering `16`) and **Quenching Breath** Power.
- **Immersive Tanning (`immersive_tanning`)**: Adds fleshing/stitching quality (*Clean Flesh*, *Tight Stitch*), leather scrap refunds (*Thrifty Cutter*), and longer fleshing time (*Sure Hand*). Unlocks **Master Tanner** title (*Master Tanner* adv. + Tinkering `16`) and **Tanner's Rhythm** Power.
- **Immersive Enchanting (`immersive_enchanting`)**: **Magic-band ritual tier gates** (`immersiveRitualTierGates = true`: Bands `0/1/2/3/4/5` require Magic `0/0/6/12/18/24`), `Attuned Hands` (`3` ranks, `-6% / -12% / -18%` ritual complexity), `Steadfast Binding` (`300s` cooldown Frayed rescue), and `Thrifty Ritual` (`50%` level & lapis refund on failed rituals). Unlocks **Runebinder** title and **Runebinder's Focus** Power.
- **Immersive Jewelry (`immersive_jewelry`)**: Stack-aware jewelry requirements scaled by form, metal, and gem; perks improve setting/cut hundredths (*Steady Setting*, *Lapidary's Eye*), strip defects (*Flawless Prong*), leave extra dust (*Gem Saver*), and ease cutting/setting difficulty (*Careful Facets*). Unlocks **Master Jeweler** title and **Lapidary Trance** Power.
- **Immersive Apotheosis (`immersive_apotheosis`)**: *Practiced Hands* widens performance windows by `15%`.
- **Immersive Brewing (`immersive_brewing`, `2.5.1+`)**: Registers the conditional **Master Brewer** title (`immersive_brewing:masterwork_batch` advancement + Wisdom `16`).
- **Convergence Crafting Synergy (`2.4.9+`)**: Fortune's **Convergence** perk (`ConvergencePerk#tryAward`) also triggers on non-faulty Immersive Smithing and Immersive Jewelry station crafts in addition to normal crafting.
- **Craft & Station Gates (`enableImmersiveLockItems`, `immersiveCraftGates`)**: Gates `INTERACT_BLOCK` on workstations and prevents crafting recipes you are not yet skilled enough to wield.

### Overgeared

`enableOvergearedIntegration = true` enables Overgeared smithing perks (*Steady Hammer* / *Blueprint* crafting/smithing synergies, `4` perks) and reviewed Overgeared equipment locks.

---

## Magic & Enchanting

### Iron's Spells 'n Spellbooks (`3.16.3+`)

![Spellbook tooltip showing Magic level gate for equipping high-tier grimoires](/screenshots/docs/runic-skills/spellbook-tier-requirement-tooltip.webp "Spellbooks, scrolls, and casting implements scale progression smoothly with Magic and Wisdom gates.")

- **Separate Book & Spell Gates**: Equipping a spellbook (including external addon `SpellBook` subclasses such as `darkermagic:volume_of_the_deep`, `ironsbotany:terrasteel_spellbook`, or `ironsbotany:arcane_codex`, plus `StaffItem` foci and built-in optional `#runicskills:auto_gate/spell_focus` entries: `darkermagic:sculk_rod`, `ironsbotany:livingwood_staff`, `ironsbotany:dreamwood_scepter`, `ironsbotany:gaia_spirit_wand`, `gtbcs_geomancy_plus:the_stonecaller`, `wind_spellbooks:wind_staff`, `alshanex_familiars:bard_harp`, `illageandspillage:spellbound_book`, and the five `dungeons_and_combat` spell scepters/foci `pyromancer_scepter`, `sanguine_scepter`, `fairy_scepter`, `scepter_of_compensation`, and `corroding_flame`) uses item `EQUIP` locks (`enableIronsSpellbooksLockItems = true`), while casting individual spells uses `CAST` gates (`enableSpellLocks = true`, `METADATA` or `LEGACY` model; base `Magic 4` + `2` per spell level above 1 by default). An allowed book carrying one high-level spell never blocks your lower spells inside it. Since `2.4.8`, `IronsSpellbooksIntegration#onSpellPreCast` (`allowsCastingImplement`) also enforces `enableItemLocks` across equipped Curios spellbooks, active scrolls, and mainhand/offhand/worn/curio imbued casting implements (`CastSource.SWORD`) so Iron's Cast/Quick-Cast keybinds and offhand casts cannot bypass item gates.
- **Scaling & Secondary Stats**: Magic scales spell damage (`+2%/lvl`), cooldown reduction (`-1%/lvl`, capped at `50%`), mana regen (`+0.1/lvl`), and bonus spell levels (`+1` at Magic `24`, `+2` at Magic `32`). Secondary skills also help: **Wisdom** adds flat spell damage (`+0.15/lvl`), **Intelligence** speeds mana regen (`+0.025/lvl`), **Constitution** grants spell damage reduction (`0.3%/lvl`, capped at `10%`), and `SchoolDescriptors` school affinities add `+1%/lvl` per matching secondary skill (`fire`->`strength`, `ice`->`endurance`, `lightning`->`dexterity`, `holy`->`wisdom`, `nature`->`constitution`, `blood`->`constitution`, `ender`->`intelligence`, `evocation`->`wisdom`, `eldritch`->`intelligence`, plus the addon schools: `ironsbotany:botany`->`constitution`, `gtbcs_geomancy_plus:geo`->`constitution`, `wind_spellbooks:wind`->`dexterity`, `familiarslib:sound`->`wisdom`, and `legendary_spellbooks:annihilation`->`intelligence` added in `2.4.8`).
- **Passives, Perks & Powers**: `3` passives (*Spell Power*, *Max Mana*, *Cast Time Reduction*), `60` perks (including *Wellspring*, *Quickening*, *Tempo*, *Reservoir*, *Mana Efficiency*, *Spell Echo*, *Spellweaver*, *Resonant Casting*, *Arcane Recovery/Reprieve*, *Mana Bulwark*, *Focus*, *Imbued Focus*, and 9 school catalysts/specialists), and **`45` school Powers + `30` cross-cutting Powers**.

### Apprentice's Codex (`0.9.7.1` Forge / `apprenticecodex 1.0.1` NeoForge)

`enableApprenticeCodexIntegration = true` reads true spell capacity from Apprentice's Codex spell containers, gates its reviewed gear roles, and applies `codexAutomationGatePolicy = "DEVICE"` to spell dispensers (gating player placement/configuration/interaction rather than interrupting autonomous firing).

### Ars Nouveau

`enableArsNouveauIntegration = true` adds **glyph-complexity & tier Magic gates** (`arsBaseSpellGatingLevel = 4`, `+1.5` Magic per glyph beyond the first, plus since `2.4.9` minimum Tier 1/2/3 Magic floors `1` / `12` / `22` while keeping novice spells accessible), **familiar summoning gating** (`Magic 12`), **3 passives** (*Spell Damage Bonus*, *Flat Mana Bonus*, *Warding*), and **30 perks** (including *Glyph Mastery*, school specialists, *Form Focus*, *Ars Familiar Attunement*, and *Sourcelink Affinity*) plus Magic/Intelligence max-mana & regen scaling.

### Apotheosis & Apothic Attributes

- **Fortune Rarity Gating**: Requires Fortune **`4` (Uncommon)**, **`10` (Rare)**, **`18` (Epic)**, **`26` (Mythic)**, and **`32` (Ancient)** for **Apotheosis affixed items** (`apothEnableAffixRarityGating = true`) and **gem socketing** (`apothEnableGemRarityGating = true`). *(Common gear and socketed relics without rarity remain ungated.)*
- **Enchanting Scaling, Enchanting Tables & Gem Perks (`22` perks)**: `Intelligence + Wisdom` scales enchanting power (`+0.5/lvl` default). Since `2.4.9`, Apotheosis enchantment menus (`MixApothEnchantmentMenu`) also apply *Enchanter's Insight* and *Experienced Enchanter* level discounts alongside *Lapis Conservation*, exact-point *Elder Knowledge* XP point refunds, *Enchantment Insight*, and *Tome of Knowledge*. Gem perks add effective gem sockets (`Socket Virtuoso +1`, `Apothic Apprentice +2`), `+0.5` Armor per socket (`Gem-Threaded Armor`), bonus spell levels per socket (`Spellsocket`), `+1` spell level with `4+` Rare+ items (`Affix Focus`), free gem reuse (`Gem Attunement`, 1-in-6), extra salvage (`Runic Salvager`, 1-in-4 for `2×`), and optional bonus socket at `Fortune 28` (`apothEnableGemBonusSlot = false` default).
- **11 Apothic Passives & Clean Delegation**: On `1.20.1` (`attributeslib`) and `1.21.1` (`apothic_attributes`), 11 passives map directly to Apothic stats (*Life Steal*, *Healing Received*, *Draw Speed*, *Dodge Chance*, *Experience Gained*, *Mining Speed*, *Cold Damage*, *Crit Chance*, *Fire Damage*, *Arrow Velocity*, *Armor Pierce*), and core *Critical Damage*, *Break Speed*, and *Projectile Damage* automatically delegate to Apothic equivalents so stats never double-dip.

---

## Movement, Combat & Boss Worlds

### ParCool `3.4.3.3` & `4.0.2.0` (`1.20.1` Forge & `1.21.1` NeoForge `2.5.2+`)

![Endurance tree showcasing optional ParCool stamina efficiency and parkour integration perks](/screenshots/docs/runic-skills/parcool-stamina-perk-integration.webp "Dynamic compatibility nodes unlock ParCool stamina, Iron's Spells, and Create tinkerer perks.")

Runic Skills inspects the installed ParCool archive via ASM before mixin transformation (`ParCoolPresence`: `ABSENT`, `V3_VERIFIED`, `V4_VERIFIED`, `UNSUPPORTED`) and activates at most one verified adapter per launch (`postApply`-verified in `ParCoolCompatibilityStatus`):

| Capability | ParCool `4.0.2.0` (`V4_VERIFIED`) | ParCool `3.4.3.3` / `3.4.3.3-NF` (`V3_VERIFIED`) | Unverified Build (`UNSUPPORTED`) |
| :--- | :--- | :--- | :--- |
| **Native Skill Tree** | Replaced by Runic Skills (native XP `unlock` blocked; Skill Tree UI redirected to Settings) | **Not applicable** (ParCool `3.4.3.3` has no native Skill Tree; labeled as Runic-managed optional action gating) | Untouched |
| **Action Gating (`enableParCoolActionGating`)** | **22 / 22** `parcool_*` perks (`Parkourability.learned(ActionEntry)`) | **21 / 22** `parcool_*` perks (`ActionInfo.can(Class)` + server-authoritative `Dodge` i-frame, `Breakfall`/`Tap` fall-damage, `HideInBlock`, `FastRun`, and `SyncActionStateMessage` / `ActionStatePayload` `Start` vs `Finish` filtering). `parcool_castaway` (introduced in `4.0`) stays explicitly **dormant** | Dormant (native ParCool untouched) |
| **Stamina Passives** | `parcool_max_stamina` (`+1600`) & `parcool_stamina_recovery` (`+8`) on `parcool:parcool.*`; auto-stand-down under Hunger, None, or Epic Fight stamina | `parcool_max_stamina` (`+1600`) & `parcool_stamina_recovery` (`+8`) on `parcool:max_stamina` & `parcool:stamina_recovery`; auto-stand-down under Hunger, Infinite, or Epic Fight stamina | Dormant |
| **Fast Run Speed Passive** | `parcool_fast_run_speed` (`+0.016` on `parcool:parcool.fast_run.speed`) | **Dormant** (`3.4.3.3` has no per-player `fast_run.speed` attribute; saved levels retained) | Dormant |
| **Parkour Gear Locks (`enableParCoolLockItems`)** | Typed `EQUIP`/`USE` gates on `traceur_gloves`, `traceur_boots`, `grappling_hook` + `parcool:` namespace claim | `parcool:` namespace claimed (`0` gear items exist in `3.4.3.3`; `parcool_guide` & ziplines stay ungated) | None |
| **`4.x <-> 3.x` Save Migration** | Restores retained `parcool_castaway` & `parcool_fast_run_speed` selections automatically | Preserves saved `parcool_castaway` & `parcool_fast_run_speed` ranks off-budget without deleting NBT | Preserves all saved `parcool_*` ranks |

- **Prerequisite Graph & Budget Exemption**: `parcoolEnforceSkillTreePrerequisites = true` enforces parent -> child trees (`crawl`, `hang`, `runs`) and cascades explicit parent disables on both `3.4.3.3` and `4.0.2.0`. `parcoolPerksCountTowardBudget = false` exempts active parkour perks from `maxActivePerks` / `perksPerGlobalLevel` slots by default (note: budget exemption does **not** exempt from `perkSwapCooldownTicks` or datapack `perk_groups`).

### Epic Fight (`20.15.5` Forge / `21.18.0` NeoForge) & Official Epic ParCool (`2.5.2+`)

When **Epic Fight** is installed (`enableEpicFightIntegration = true`, verified via ASM archive signatures in `EpicFightPresence`):

- **Pre-Stamina Attack, Weapon-Skill & Guard Item Gates**: Subscribes to `SKILL_CAST_EVENT` / `SkillCastEvent` and `BASIC_ATTACK_EVENT` / `ComboAttackEvent` to check `SkillCapability.canUseItem(player, stack, LockAction...)` and Apotheosis affix rarity gates on mainhand weapons, dual-wield offhand weapons, and guard shields/weapons **before** Epic Fight plays animations or deducts stamina. A damage-time backstop reads `EpicFightDamageSource#getUsedItem()` alongside current mainhand to catch mid-animation hotbar swaps and dual-wield offhand strikes.
- **Multi-Target Sweep Deduplication**: Primary per-swing effects (*Limit Breaker*, *Cleave*, *Chain Lightning Strike*, *Arcane Riposte*, and *Imbued Rhythm* cadence steps) claim once per Epic Fight attack animation phase (`ForeignCombatHooks#claimPrimarySwingEffect`), preventing multi-target sweeps from multiplying primary procs or cooldowns while scaling committed per-target health damage once.
- **Dodge & Titan's Grip Bridges**: `DODGE_SUCCESS_EVENT` / `DodgeSuccessEvent` opens Runic's *Phantom Strike* window without granting free dodges or altering Epic Fight's stamina/invulnerability frames; `EpicFightTwoHanded` registers a `TwoHandedWielding.Source` reading `CapabilityItem#canBePlacedOffhand()` so *Titan's Grip* recognizes Epic Fight two-handed weapons.
- **Upstream Resource Ownership & Three-Mod Coexistence (`Epic Fight` + `ParCool` + `Official Epic ParCool`)**: Epic Fight stamina, impact/stun, armor negation, skillbooks, and skill slots remain strictly Epic Fight-owned. When ParCool delegates stamina to Epic Fight (`epicfight:epicfight` on `4.0.2.0` or `EPIC_FIGHT` on `3.4.3.3`), Runic's ParCool stamina passives automatically stand down so a single authoritative stamina pool is charged and modified once. Official Epic ParCool (`20.13.0` on Forge `1.20.1` / `21.1.0` on NeoForge `1.21.1` for ParCool `4.0.2.0`; `20.12.0.1` / `21.0.0` for legacy ParCool `3.x` + matching older Epic Fight builds) owns parkour-to-battle animation transitions cleanly.

### Four-Mod Combat & Gathering Suite (`Simply Swords`, `Simply More`, `T.O. Magic 'n Extras`, `Tide 2.x`)

Each supports `IntegrationMode`: `"auto"` (default), `"observe"` (diagnostics only), or `"off"`, plus independent toggles for automatic gates, perks, and Powers:

- **Simply Swords**: Mastery perks (*Measured Steel*, *Spellsteel Discipline*, *Awake and Ready*, *Gemguard*, *Returning Grip*, *Patient Temper*, *Resonant Reading*, *Relic Care*) + Weapon Mastery Powers; checks `simplyswords` native wear/awakening/ability capabilities cleanly.
- **Simply More**: Weapon perks (*Long Measure*, *Breach Reader*, *Many Forms, One Hand*, *Countergrip*, *Measured Blows*, *Couched Discipline*, *Saddleward*, *Relic Care*) + shield-disable & mimicry Powers (*Broken Guard*, *Hold the Breach*, *The Changing Arsenal*, *Measured Reach*).
- **T.O. Magic 'n Extras (`traveloptics`, *1.20.1 Forge*)**: *Aqua Attunement* (requires verified T.O. companion; grants relative Aqua spell-power attribute multiplier + secondary Endurance scaling), *Pressure Reader*, *Artificer's Poise*, *Relic Discipline*, *Talent Composure*, *Measured Current*, *Changing Tides*, *Bound Companion*, plus `6` Aquamancy Powers.
- **Tide `2.x` (`tide`)**: *Many Waters*, *Sure Line* (expands normal catch bar without touching perfect window), *Baitkeeper*, *Patient Hands*, *Careful Landing*, *Measured Cast*, *Read the Water* / *Field Naturalist* (Tide journal field notes), plus `6` Angling Powers.

### Arsenals, Mobs, Guns & Locks

- **Spartan Weaponry / Shields / Fire / Cataclysm**: Automatic weapon/shield gating (`spartanLevelMultiplier`) + weapon mastery (`+1%/lvl` per primary skill by default). On `1.21.1 NeoForge`, targets `spartan_weaponry_unofficial` (Titan's Grip integrates via **Better Combat 2.4.0** instead of Spartan's removed two-handed trait).
- **Ice and Fire, Cataclysm, Deeper and Darker, Samurai Dynasty, Nichirin Dynasty, Saints' Dragons, Mowzie's Mobs, Stalwart Dungeons, Fantasy Armor, Epic Knights**: Boss slay titles, faction/mythic gear gates (`iceFireLevelMultiplier`, `samuraiLevelMultiplier`), explicit `DeeperDarkerLockRules` (`Resonarium 16`, `Warden 26`, `sonorous_staff` `20` Magic / `14` Intelligence, `soul_elytra` `30` Dexterity, with plates/carapace/smithing templates left unlocked), `IceAndFireIntegration` tiers (`Dragonsteel 28`, `Dragon/Dragonbone 22`, `Myrmex 14`/`16`, shared with `epic_knights_ice_and_fire`), and themed Strength/Endurance/Dexterity perks (`1.20.1` has full support; omitted families on `1.21.1` remain cleanly dormant under `OMITTED_INTEGRATION`—see [Compatibility](COMPATIBILITY.md)).
- **Gun Mods (`TaCZ`, `MrCrayfish's Gun Mod`, `Scorched Guns 2`, `Vic's Point Blank`)**: Enforces skill gates on firearm/gun firing & equip (`pointblank` supported on both 1.20.1 Forge and 1.21.1 NeoForge `2.2.0`; setting `logTaczGunNames = true` — default `false` — logs exact TaCZ gun IDs to help configure custom locks).
- **Locks & Locks Reforged**: *Locksmith* & *Safe Cracker* perks boost pick survival (`1-in-4`) and bypass lock complexity; automatic lock item gating scaled by `locksLevelMultiplier`.

---

## Culinary, Quests, Towns & UI

- **Culinary (`Farmer's Delight` & add-ons, `Let's Do` series)**: `CulinaryNamespaces` spans **`26`** culinary namespaces by default (`18` `FARMERS_DELIGHT_FAMILY` + `8` `LETS_DO_FAMILY`), backing `7` culinary/constitution perks highlighted by *Master Chef* (extends beneficial food effect durations when `culinaryEnableFoodEffectBoost = true`) and *Comfort Food* (chance to cleanse a harmful effect when eating modded meals).
- **Starcatcher**: `3` perks—*Angler's Luck* (`7%` bonus treasure roll), *Catch of the Day* (`60s` Luck on daily first catch), and *Angler's Insight* (`+3 XP` per catch)—plus automatic rod/tackle lock scaling (`1.20.1` + `1.21.1`).
- **FTB Quests**: Registers `6` native quest task types (`skill_level`, `global_level`, `perk_rank`, `passive_level`, `title_unlocked`, `title_selected`) evaluated reactively via quest bridges (with linear unlock gating and `ObjectCompletedEvent.QUEST` progression refreshes in `2.4.9+`).
- **MCA: Reputation (`0.7.3`)**: Resolves nearby communities via `McaReputationApi.resolveCommunity(..., 128)` and evaluates each community's custom/datapack reputation ladder (`McaReputationApi.getSnapshot(...)` / `ReputationTiers.getOrDefault(ladderId)` with score fallback; NeoForge API v2 on `1.21.1`) to back `StandingTier` title conditions and optional first-time tier skill grants (`mcaReputationTierSkillLevels` into `mcaReputationTierSkillIds`).
- **MineColonies**: Coordinates colony & player building checks without false blocks on colony citizens.
- **JEI, Stack-Size Mods, Numismatic Overhaul, Inventory Tabs / L2Tabs**: Full tab-strip integration (plus module-aware `TinkerStationPanel` layout & JEI exclusion on `1.20.1` Forge since `2.5.1`), unified `StackRepresentationProvider` coexistence + `runicskills:stack_wire` handshake (delegating cleanly to **Numismatic Overhaul `2.0.0`–`2.0.2`**, **Bigger Stacks `2026.06.17`**, **Mega Stacks `1.0.0`**, and **AllStacksInfinite `14.3.0.11`** on Forge `1.20.1`; delegating to **Bigger Stacks `1.21.1-1.0.2`**, **AllStacksInfinite `14.1.0.11`**, **Bigstacks `2.0.0`**, **Stackcraft `0.6.0`**, and **Stack Size Tweaks `0.3.4+1.21`** while coexisting under `RUNIC` with **Numismatic Overhaul `2.0.0`/`2.0.1`/`4.0.0`** and **Upstack `1.0.1`** on NeoForge `1.21.1`), and proportional **Numismatic Overhaul** `Haggler` coin discounts with second-customer reputation isolation (deferring to `RunecraftCore` when present); on `1.21.1 NeoForge`, Inventory Tabs updates to `l2tabs` 3 (`l2library`).

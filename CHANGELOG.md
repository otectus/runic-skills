# Changelog

## [2.5.4] - 2026-12-26 — LockGen crafting-ingredient audit, Hands-On Fishing + Tide integration, rod prep access & dragon perk harmonization

### Added
- **Hands-On Fishing (`1.4.0`) + Tide (`2.1.1`) integration (`HandsOnFishingPresence`, `HandsOnTideBridge`, `MixHandsOn*`):**
  - Integrates **11 of 14** Tide features onto Hands-On Fishing via ASM-verified, RunecraftCore-compatible `@Pseudo` hooks: *Read the Water*, *Field Naturalist*, and *The Angler's Almanac* evaluate live habitat conditions from the active `TackleEntity` via `TideBridge.context(...)`; *Measured Cast*, *Many Waters*, *The Stillwater Oath*, *Keeper of the Banks*, and *Between Ember and Star* reduce cast lure-wait preparation under the shared 25% cap / 6-tick floor; *Sure Line* and *Between Ember and Star* add bounded `FishFight` slack/tear forgiveness; *Baitkeeper* and *Keeper of the Banks* preserve bait on landed Tide fish (single roll per catch, 25% cap); and *A Favor from the Deep* applies its ×1.10 eligible-species weight boost inside `CatchRoll` → `TideBridge.pool`.
  - Cleanly suspends the **3** rod-durability features (*Patient Hands*, *Careful Landing*, *Unbroken Thread*) via `FeatureAvailability.Reason.OWNED_BY_OTHER_MOD` when Hands-On Fishing retires Tide's rods and disables rod damage — preserving purchased ranks and equipped Powers with zero duplicate refunds, while leaving standalone Tide 100% intact.
- **Rod preparation & tackle assembly below the fishing skill threshold:** Permits `Sneak + Right-Click` with `handson_fishing:rod` (when no line is cast) to open Hands-On Fishing's 3D `RodStation` tackle assembly view below Fortune 4, while still strictly blocking Right-Click and hand-swing rod casting server-authoritatively (`MixHandsOnCastGate` on `ProjectMmo.allows`) and preserving block/entity locks.
- **Cross-mod dragon perk harmonization (`DragonCompat`):** Harmonizes *Dragon Slayer*, *Mythic Fortitude*, *Draconic Fury*, *Dragon Heart*, *Dragon Lore*, *Beast Tamer*, and *Dragon Breath Shield* across both **Ice and Fire** and **Saint's Dragons** (`1.0.0b`) from a single subscriber (zero double-proccing when both mods are installed), with Forge `PartEntity` parent-chain resolution, `#saintsdragons:dragons` support, Saint's Dragons elemental/lightning damage recognition, `saintsdragons:ignivorus_heart` support, and `any_of(ICE_AND_FIRE, SAINTS_DRAGONS)` manifest availability while keeping Ice-and-Fire-specific equipment perks (*Dragon Bone Mastery*, *Dragon Scale Armor*, *Dragonhide*, *Dragon Magic*, *Myrmex Carapace*) scoped to Ice and Fire.

### Fixed
- **False-positive gear locks on crafting ingredients & templates (`LockGen`, `IronsSpellbooksLockProvider`):** Excludes `saintsdragons:dragon_armor_template` and comparable non-gear items discovered in a pack-wide audit (`*_template`, `*_decoration`, `bluff_rod`, `*_binding`, `blank_scroll`, `dummy_scroll`, `scroll_pouch`, `*_fragment`, `*_blade_half`, `*_armor_piece`, `guide_tome`, `*_spawn_egg`, `*_bucket`, `creative_*`, `*_blueprint`, `*_mold`/`*_mould`, `*_schematic`, `*_inlay`, `*_hilt`/`*_handle`/`*_shaft`/`*_head`, `*_scrap`, `repair_kit`) without un-locking genuine weapons, tools, armor, shields, pikes, spellbooks, scrapping tomes, or dragon barding (`raevyx_armor_set`, `varasuchus_armor_set`, `volitans_armor_set`).
- **Starcatcher moop fish compat warning (`PackDataCompatibility`):** Checks `data/saintsdragons/starcatcher/fish/moop_fish.json` alongside legacy `moop.json` and skips absent paths without logging a spurious startup warning on Saint's Dragons `1.0.0b`.

### Compatibility
- Network protocol **22**, unchanged from 2.5.3. Existing worlds, saves, and configs carry over cleanly.

## [2.5.3] - 2026-12-26 — Dependency-aware perks, passives, Powers and titles, and log spam fixes

### Added
- **Only features that work are offered.** Each perk, passive, Power and title now checks that the mod it works with is installed, supported, switched on and running. If not, it is hidden and cannot be unlocked, equipped, earned or granted, and it costs nothing. The server decides, so a client with other mods sees the same choices.
- **Removing a mod no longer costs you your choices.** Perks and Powers that needed it are suspended with a chat message, and return with the same rank or slot when the mod is back. Passives keep their level. Nothing is refunded, and titles you earned stay yours.
- **Nine features work without their mod.** Spell Amplifier, Spell Dodge, Brutal Swing, Nourishing Meal, Comfort Food, Catch of the Day, Angler's Insight, Angler's Luck and Folded Space do something of their own when it is missing. The tooltip describes the version you have.
- **Eighteen perks no longer need a mod at all**, because their effect never used one. They include Siege Breaker, Mythical Berserker, Dragon Rider, Farmer's Hand, Mana Shield, Hearty Feast and Summoner.
- **`/skills integrations features [id]`** shows what works on this server, and why the rest does not.
- **Datapack requirements.** `data/<namespace>/feature_requirements/*.json` can add mod or item requirements to any perk, passive, Power or title, or switch it off. Mistakes are logged by file and entry.
- **For addon authors:** `Availability.declare` adds such a condition in code.
- **Translated messages.** The reasons, tooltips, chat messages and command replies for unavailable features are translated in all 16 other languages. The descriptions of the nine standalone versions are English only.
- [`docs/FEATURE_AVAILABILITY.md`](docs/FEATURE_AVAILABILITY.md) lists what every feature needs and does without it.

### Fixed
- **An optional mod with a changed internal class could stop the game from loading.** Now only the features that use it become unavailable, and the log has the cause.
- **Gem-Threaded Armor kept its bonus** after the perk was switched off, until the player changed equipment.
- **Stack-wire log spam every five seconds.** With debug logging on, a server wrote `stack-wire negotiation rejected absent/vanilla peer` every five seconds, even with nobody connected. Forge asks every channel whether it is required each time it refreshes the server status, and Runic Skills logged each of those questions as a refused connection. They are now answered without logging.
- **Repeated mismatch warnings on the multiplayer screen.** A listed server running a different Runic Skills version or different stack-size mods warned again on every refresh. Each mismatched version is now logged once per session.
- **Title condition errors every ten seconds per player.** A title that referred to an advancement, item, block, entity or stat missing from the server logged an error on every title check. A title for a mod that is not installed is now hidden without logging. If the mod is installed but the content is not, which is probably a typing mistake, it is logged once per session.
- **Other repeating warnings.** Failures reading a crafting adjustment, an equipment adapter, Iron's Spells spell metadata, the Apprentice's Codex dispenser policy or MCA: Reputation standing are now logged once per cause instead of on every craft, cast or check.

### Changed
- **Four armor perks now need the armor they are named after.** Dragonhide needs dragonsteel, Dragon Scale Armor needs dragon scale armor, Myrmex Carapace needs myrmex armor and Fantasy Fortitude needs a Fantasy Armor piece. They used to work whatever you wore.
- **Spell perks now tell spells apart.** Spell Amplifier, Spell Dodge, Enchanted Missiles and Mystic Shield cover the spells of Iron's Spells and Ars Nouveau. Elemental Master also covers Iron's fire, ice and lightning spells. Eldritch Power covers only eldritch spells, and Spell Shield only Ars Nouveau spells; both used to cover all plain magic damage.
- **Dragon Breath Shield** reduces dragon breath, and no longer all fire damage.
- **Brutal Swing** also covers two-handed weapons when Better Combat, Epic Fight or Spartan Weaponry is installed.
- **Lingering Grace and Arcane Riposte** shorten the cooldown of your next Iron's spell. They used to shorten the cooldowns of your other Powers.
- **Folded Space** returns the ender pearl only without Iron's Spells. With it, your next teleport spell costs half mana.
- **Corrected descriptions.** Thirty-four perk and Power descriptions now say what the feature does. Potion Mastery, Apothecary, Runic Fortification and Obsidian Skin, for example, named items they never needed.
- Mismatch warnings now name the channel, both versions and what to change. A server still logs every client it refuses for a version mismatch.

### Compatibility
- Network protocol **22** adds feature availability sync. Update both clients and servers to 2.5.3. Stack-wire signatures and settings are unchanged. Existing worlds load as they are.

## [2.5.2] - 2026-12-25 — ParCool 3.4.3.3 & Epic Fight interoperability, perk swap cooldown UI feedback, Dungeons And Combat scepter classification & granular diagnostics

### Highlights
- **ParCool `3.4.3.3` support alongside `4.0.2.0`:** Players on legacy ParCool `1.20.1-3.4.3.3` now get Runic-managed optional parkour action gating and stamina passives using the same `parcool_*` IDs and config switches, without regressing ParCool `4.0.2.0`'s native Skill Tree replacement.
- **Epic Fight (`20.15.5`) & Official Epic ParCool interoperability:** Enforces item gates on Epic Fight attacks, weapon skills, and guards before stamina is spent, prevents multi-target sweeps from double-proccing primary combat effects, bridges Epic Fight dodges to *Phantom Strike*, connects two-handed Epic Fight weapons to *Titan's Grip*, and arbitrates a single stamina pool with ParCool.
- **Clear perk swap cooldown feedback (`perkSwapCooldownTicks`):** Shows remaining swap cooldowns in perk tooltips, the Skills detail footer, and rate-limited over-GUI denial notices while keeping rank-ups and disables unblocked.

### Added & Changed
- **Version-selected ParCool `3.4.3.3` + `4.0.2.0` adapter (`ParCoolPresence`, `ParCoolCompatibilityStatus`, `ParCoolV3ActionBridge`, `ParCoolV3PassiveHelper`, `MixParCoolV3*`, `ParCoolLockProvider`, `RunicSkillsMixinPlugin`):**
  - Resolves `ABSENT`, `V3_VERIFIED` (`3.4.3.3`), `V4_VERIFIED` (`4.0.2.0`), or `UNSUPPORTED` from archive bytecode signatures via ASM before mixin transformation and verifies merged injectors in `postApply`, leaving unverified ParCool builds natively untouched.
  - Maps `21/22` Runic `parcool_*` perks onto ParCool `3.4.3.3` actions (including `JumpFromBar` -> `parcool_hang_down`, `Flipping` -> `parcool_trick_jump`, `Tap` -> `parcool_breakfall`, `ClingToCliff` -> `parcool_wall_jump`, `QuickTurn` -> `parcool_wall_run`, and `SkyDive` -> `parcool_skydive`) via `ActionInfo.can` plus server-authoritative `Dodge` i-frame, `Breakfall`/`Tap` fall-damage, `HideInBlock`, `FastRun`, and `SyncActionStateMessage` (`Start` vs `Finish`) filtering.
  - Keeps `parcool_castaway` (introduced in ParCool `4.0`) and `parcool_fast_run_speed` (no per-player attribute in `3.4.3.3`) explicitly dormant with explanatory tooltips and `4 -> 3 -> 4` saved rank retention; binds `parcool_max_stamina` and `parcool_stamina_recovery` to `parcool:max_stamina` and `parcool:stamina_recovery` with automatic stand-down when Hunger, Infinite, or Epic Fight stamina is active; routes `ParCoolLockProvider` through `TypedGateProvider`.
- **Epic Fight combat & coexistence adapter (`EpicFightPresence`, `EpicFightCompatibilityStatus`, `EpicFightBootstrap`, `EpicFightTwoHanded`, `ForeignCombatHooks`, `CombatEventHandler`, `PerkEffectsHandler`, `WeaponCasterPowerHandler`):**
  - Validates `SkillCapability.canUseItem(..., LockAction...)` and Apotheosis affix rarity gates on mainhand, dual-wield offhand, and guard implements in `SKILL_CAST_EVENT` and `BASIC_ATTACK_EVENT` before animation or stamina consumption, plus a damage-time backstop reading `EpicFightDamageSource#getUsedItem()` and current mainhand to block mid-swing hotbar swaps.
  - Deduplicates primary per-swing procs (*Limit Breaker*, *Cleave*, *Chain Lightning Strike*, *Arcane Riposte*, *Imbued Rhythm* step) once per Epic Fight attack phase across multi-target sweeps while scaling committed per-target damage once; bridges `DODGE_SUCCESS_EVENT` to open *Phantom Strike*; registers `EpicFightTwoHanded` (`CapabilityItem#canBePlacedOffhand()`) for *Titan's Grip*; adds `enableEpicFightIntegration` and `epicFightCompatibilityDiagnostics` (live via `/skillsreload`).
- **Perk swap cooldown & progression UI feedback (`PerkSwapCooldownMath`, `TogglePerkSP`, `SkillsReloadCommand`, `RunicSkillsClient`, `PerkTooltip`, `RunicSkillsScreen`):**
  - Displays localized server-authoritative remaining seconds and configured swap intervals in `PerkTooltip`, renders a compact countdown badge in the `RunicSkillsScreen` detail footer, dims unspent rank-0 perks while blocked by swap cooldown or mutual-exclusion perk groups (leaving active perks undimmed for rank-up or disable), ticks local cooldown display smoothly on unpaused client ticks without extra packets, clamps active `COOLDOWN_PERK_SWAP` timers immediately on `/skillsreload`, enforces exact once-only `PerkToggleEvent.Pre`/`Post` state transitions, and translates all 16 new UI/overlay/YACL keys across all 17 shipped locales with zero new fallback debt.
- **Dungeons And Combat spell foci & granular integration diagnostics (`RoleClassifier`, `spell_focus.json`, `IntegrationsCommand`):**
  - Ranked `auto_gate/spell_focus` ahead of generic `SwordItem`/`AxeItem`/`DiggerItem` inheritance in `RoleClassifier` and added optional `spell_focus.json` entries for `dungeons_and_combat:pyromancer_scepter`, `sanguine_scepter`, `fairy_scepter`, `scepter_of_compensation`, and `corroding_flame` so caster scepters gate on Magic + Intelligence rather than Strength melee.
  - Expanded `/skills integrations status`, `validate`, and `dump` with granular `parcool` and `epicfight` profile, hook-verification, action/passive availability, and stamina-ownership fields.
- **Network protocol bumped from `20` to `21`** (syncing `enableEpicFightIntegration` and `epicFightCompatibilityDiagnostics` alongside the `2.5.1` `runicskills:stack_wire` handshake). Saved progression IDs and all `2.5.1` stack/recovery/economy/quest fixes remain fully compatible.

## [2.5.1] - 2026-12-23 — Pixel-art icon redesign, Numismatic & stack coexistence, recovery hardening, Tinker Station layout, MCA: Reputation 0.7.3 & client leak fixes

- **Redesigned skill, perk, passive, Power, and interface icons in native `16×16` pixel art.** Refreshed the icon set across `assets/runicskills/textures/` and re-pinned `tools/icongen/catalogue.json`.
- **Fixed startup crash with Numismatic Overhaul (`1.20.1` `2.0.0`/`2.0.1`/`2.0.2`) and unified stack-representation negotiation (`StackRepresentationProvider`, `StackCapacityMath`, `RunicSkillsMixinPlugin`, `ServerNetworking`, `LocksCommand`):**
  - Resolved the `InjectionError` / `@Redirect` conflict between `MixItemStackCount` and `numismaticoverhaul.mixins.json:ninetynine.ItemStackMixin#readBigStack` (which crashed even with `enablePackMule = false`). `StackRepresentationProvider` now inspects `LoadingModList` mixin configs lazily before stack mixins apply, selects a single verified owner per operation (`save`, `packet`, `creative`, `capacity`, `menus`, `wrappers`), fails closed to `UNSUPPORTED_OVERLAP` when `LoadingModList` is unavailable or multiple stack providers conflict, and delegates cleanly to verified Forge 1.20.1 providers: **Numismatic Overhaul `2.0.0`/`2.0.1`/`2.0.2`**, **Bigger Stacks `1.20.1-2026.06.17`**, **Mega Stacks `1.0.0`**, and **AllStacksInfinite `14.3.0.11`** (`EXTERNAL_DELEGATED`).
  - Added early handshake channel `runicskills:stack_wire` (`ServerNetworking`) so clients and servers with mismatched stack-count wire representations fail cleanly at login before play packets exchange; expanded `/skills locks representation` to print participants, operation owners, selected vs verified merged hooks, representable bounds, and wire signature.
- **Hardened Pack Mule persistence, provider transitions, recovery & anti-duplication (`InventoryReconciliation`, `StackDataRecovery`, `PlayerStackPolicy`, `PackMuleCommand`, `PerkTooltip`, `RunicSkillsScreen`, `MixInventory`, `MixItemStackCount`, `MixPackMuleDrops`, `MixLivingEntity`, `MixInvWrapper`, `MixPackMuleMenu`, `MixSlot`, `PlayerLifecycleHandler`, `RegistryPerks`):**
  - Preserved unreadable/over-cap raw NBT items before `ItemStack.of` in unified `runicskills:pack_mule_unresolved` storage (with owner + reason) so items are never silently dropped, added reverse-migration support in `MixItemStackCount` / `StackDataRecovery` for Bigger Stacks `1.20.1` `Count: 127b` + `BigCount` saves (preventing `256 -> 127` truncation when switching back from Bigger Stacks to standalone Runic), exported durably to `debug/runicskills-stack-recovery/` with atomic temp-file writes before hitting `UNRESOLVED_NBT_LIMIT = 4096` (retaining in NBT on export failure with 30s rate-limited operator alerts), copied both `RECOVERY` and `RECOVERY_UNRESOLVED` on `PlayerEvent.Clone`, added bounded `LIVE_BATCH_LIMIT = 128` round-robin live recovery and `MAX_SPLIT_DROPS_PER_CALL = 32` drop splitting, and prevented listener-returned drop duplication using `long` owned-item deltas (`countMatchingOwned`).
  - Retained learned Pack Mule rank across deferral/config changes, exempted deferred Pack Mule from `maxActivePerks` / `perksPerGlobalLevel` budgets, updated `PerkTooltip` & `RunicSkillsScreen` to show deferral reason and allow disabling retained ranks down to 0, added `/skills packmule status [player]` and `/skills packmule retry [player]`, and updated all 17 locale files.
  - Restricted `PlayerStackPolicy` currency exclusions to the exact 4 Numismatic Overhaul coin IDs, added setup baseline `Item#getDefaultMaxStackSize()` snapshots, narrowed `MixInvWrapper` pass-through, and guarded `MixPackMuleMenu` so `original.call(...)` always executes first.
- **Fixed Numismatic Overhaul `Haggler` proportional coin pricing & second-customer reputation leak (`VillagerTradePricing`, `MixVillager`):**
  - Added `VillagerTradePricing` reproducing `CurrencyHelper.getClosest` denomination rounding and reflective `numismatic$getReputation`/`numismatic$setReputation` bridging without compile-time dependencies, and reset/restored both `specialPriceDiff` and `numismatic$reputation` cleanly across `resetSpecialPrices` and `updateSpecialPrices` so opening a villager after a Haggler player no longer leaks discounted or inflated coin costs to subsequent customers.
- **Fixed Tinkers' Station keystone panel layout & JEI exclusion (`TinkerStationPanelLayout`, `TinkerStationPanel`, `RunicSkillsJeiPlugin`):**
  - Replaced hardcoded top-left/negative-X placement with module-area and widget-aware multi-side layout (`TinkerStationPanelLayout`), viewport clamping, compact reachable corner fallback with live tooltip, resize/status refresh, and registered `IGuiContainerHandler<AbstractContainerScreen<?>>` JEI exclusion so the panel never overlaps Tinkers' side modules, inventory widgets, or JEI overlays.
- **Updated MCA: Reputation integration to `0.7.3` API & custom/datapack ladder support (`McaReputationIntegration`):**
  - Switched position-based community lookup to public `McaReputationApi.resolveCommunity(..., 128)` and resolved tier indices through `McaReputationApi.getSnapshot(...)` against each community's own custom/datapack ladder (`ReputationTiers.getOrDefault(ladderId)`) with score fallback before falling back to the default ladder; synced the vendored compile API to `mcareputation-0.7.3-api.jar`.
- **Fixed typed block-gate tooltip display & datapack override precedence (`HandlerSkill`, `GateSource`, `RegistryClientEvents`):**
  - Ranked unmodified `built_in_default` rules as `CURATED_PROFILE` so datapack gate rules (`EXPLICIT_RULE`) cleanly override built-in defaults while operator-authored `manual` entries stay highest, and ensured typed `BLOCK` rules take precedence for `BlockItem` tooltip display.
- **Fixed client-side teardown memory leaks (`OreDetectorRenderer`, `CustomNpcsTabsClientIntegration`):**
  - Cleared `OreDetectorRenderer` marked-block state and level reference on `ClientPlayerNetworkEvent.LoggingOut` and matching `LevelEvent.Unload`.
  - Cleared `CustomNpcsTabsClientIntegration` `activeTab` and `activeScreen` references on `ScreenEvent.Closing` and `ClientPlayerNetworkEvent.LoggingOut`.
- **Respected per-player skill caps in `SkillCapability#addSkillLevel` & added Immersive Brewing `Master Brewer` title (`SkillCapability`, `HandlerTitlesConfig`):**
  - Routed `SkillCapability#addSkillLevel(Skill, int)` through the owner-aware cap clamp so per-player class skill caps (`SkillCapHooks`) apply consistently, and registered the `Master Brewer` title (`title.runicskills.master_brewer`) when optional `immersive_brewing` is installed.
- Network protocol 20 (plus early `runicskills:stack_wire` negotiation) and saved data remain compatible with 2.4.9.

## [2.4.9] - 2026-12-15 — Quest linear unlock fix, Numismatic coin Haggler parity, Ars tiers & Apotheosis enchanting perks

- **Fixed FTB Quests linear unlock progress lock and quest-completion refresh.** `AbstractRunicTask#evaluate` now skips locked quests (`!team.canStartTasks(getQuest())`), checks `team.isCompleted(this)` before sticky early-returns, and self-heals pre-unlock progress entries (`0L -> next`); `FTBQuestsIntegration` subscribes to `ObjectCompletedEvent.QUEST` with a re-entrancy guard to refresh Runic tasks when prerequisite quests complete.
- **Prevented fixed `-1` coin discounts on Numismatic Overhaul offers.** `MixVillager` now defers Numismatic Overhaul coin discounts to `RunecraftCore` when present and removes the `Math.max(..., 1)` floor on coin stacks.
- **Added tier floors to Ars Nouveau spell gating.** `ArsNouveauIntegration` now enforces Tier 1/2/3 minimum Magic levels (`1/12/22`) across recipe glyphs via `requiredMagicLevel` while keeping novice spells accessible.
- **Extended Enchanting Lore perks to Apotheosis tables.** `MixApothEnchantmentMenu` now applies `Enchanter's Insight` and `Experienced Enchanter` offer discounts in `slotsChanged` (broadcasting changes) and triggers `Lapis Conservation`, exact-point `Elder Knowledge` (`EnchantingLoreOutcome#elderKnowledgePoints`), `Enchantment Insight`, and `Tome of Knowledge` on `clickMenuButton`.
- **Routed Convergence through Immersive stations.** Extracted `ConvergencePerk#tryAward` and invoked it from `CraftingEventHandler`, non-faulty `SmithingCraftBridge#onSmithed`, and `JewelryCraftBridge#onCrafted`.
- **Added unit test coverage** for `ConfigSyncCP` block `INTERACT_BLOCK` round-trip display, Ars Nouveau tier floors, and Apotheosis XP point refunds.
- Network protocol 20 and saved data are unchanged from 2.4.8.

## [2.4.8] - 2026-12-14 — Annihilation school affinity, keybind implement gates & Godforged boss detection

- **Added Legendary Spellbooks Annihilation school affinity.** Registered `legendary_spellbooks:annihilation` (`intelligence`) in `SchoolDescriptors`, enabling `+1%/lvl` Intelligence secondary spell-damage scaling alongside existing custom Iron's Spellbooks addon schools (`IntegrationContractsTest`).
- **Enforced casting-implement item locks on keybind/imbued casts.** `IronsSpellbooksIntegration#onSpellPreCast` (`allowsCastingImplement`) now validates the equipped Curios spellbook (`LockAction.EQUIP`), active hand scroll (`LockAction.USE`), or mainhand/offhand/worn/curio imbued casting implement (`CastSource.SWORD` mapped via `IronsSpellbooksLockProvider#castImplementActionForSlot`) against `enableItemLocks`, preventing Iron's Cast / Quick-Cast keybinds and offhand imbued casts from bypassing item gates.
- **Expanded default Trophy Hunter boss namespaces.** Added `"godforged"` to `HandlerCommonConfig#trophyHunterBossNamespaces`.
- Network protocol 20 and saved data are unchanged from 2.4.7.

## [2.4.7] - 2026-12-13 — Texture-based Runic Powers button & menu redesign

- **Texture-backed Runic Powers overview button.** Redesigned `PowersIconButton` around `assets/runicskills/textures/gui/powers_button.png` (`128×32`), centering the untouched `16×16` `powers.png` rune on a raised vanilla-gray `20×20` button with crisp hover/focus highlights, a subdued disabled state, preserved tooltip/narration/click sound, and tightened overview-only visibility/active guards in `RunicSkillsScreen`.
- **Vanilla-styled Runic Powers menu (`PowersScreen`).** Replaced full-width dark/amber bands and custom `fill` chrome with a centered opaque light-gray container (`powers_menu.png`, `256×256`), nine-sliced via `PowersGuiSprites` at integral coordinates and laid out from `PowersScreenLayout`:
  - Three side-by-side recessed list wells (`Runic Mark`, `Runic Seal`, `Runic Crown`) with live `used/max` counters, clickable/draggable scrollbars, `18×18` recessed emblem slots, dark-socketed school color inlays, non-color row markers (`✓` equipped, padlock unavailable, `⊘` disabled, `!` content status), and a textured `ProcPulse` activation overlay.
  - Automatic responsive switch on narrow viewports to three vanilla-style top tabs above one wider list while preserving each tier's independent scroll offset and showing live counts.
  - Mutually exclusive tooltip routing, power-preserving keyboard focus across server sync (`PowerEquipSP` / `SyncSkillCapabilityCP`), resize, and arrow-key scrolling, localized `Equip %s` / `Unequip %s` narration across all 17 locale files, and resource-pack sprite documentation in `docs/POWERS_UI_SPRITES.md`.
- Network protocol 20 and saved data are unchanged from 2.4.6.

## [2.4.6] - 2026-12-06 — Mega Stacks 1.0.0 compatibility

- **Fixed startup crash with Mega Stacks (`megastacks` 1.0.0 via Sinytra Connector).** `StackRepresentationProvider` now detects `megastacks` from `LoadingModList` before class transformation on both physical sides, delegates NBT count persistence (`MixItemStackCount`), network packet count encoding (`MixFriendlyByteBuf`), and Pack Mule capacity/creative-slot hooks (`MixPackMulePacketListener`, `MixPackMuleMenu`, `MixInvWrapper`) to Mega Stacks `1.0.0`, and defers Pack Mule capacity rather than colliding on the `ServerGamePacketListenerImpl.handleSetCreativeModeSlot` stack limit.
- **Preserved independent Runic Skills behavior & diagnostics.** Item durability/Tinker's Touch/Scholar (`MixItemStack`), crafting-result locks (`MixSlot`), death-drop and canceled-toss ownership recovery (`MixInventory`, `MixPackMuleDrops`), Runic-only Pack Mule behavior, and Bigger Stacks compatibility remain intact; startup logs and `/skills locks representation` report the active provider, SHA-256, and creative-slot/capacity hook status.
- Network protocol 20 and saved data are unchanged from 2.4.5.

## [2.4.5] - 2026-12-06 — Additional Iron's Spellbooks addon schools & spell foci

- **Expanded `SchoolDescriptors` addon school affinities.** Registered qualified school descriptors and secondary-skill scaling (`+1%/lvl`) for *GTBC's Geomancy Plus* (`gtbcs_geomancy_plus:geo` -> `constitution`), *Wind's Spellbooks* (`wind_spellbooks:wind` -> `dexterity`), and *FamiliarsLib / Alshanex's Familiars* (`familiarslib:sound` -> `wisdom`), covered by `IntegrationContractsTest`.
- **Expanded `auto_gate/spell_focus` item tag coverage.** Added optional `data/runicskills/tags/items/auto_gate/spell_focus.json` entries for `gtbcs_geomancy_plus:the_stonecaller`, `wind_spellbooks:wind_staff`, `alshanex_familiars:bard_harp`, and `illageandspillage:spellbound_book` so Universal Automatic Gates (`AutoGateEngine`) classifies them as Magic + Intelligence casting foci rather than melee or untiered items.
- Network protocol 20 and saved data are unchanged from 2.4.4.

## [2.4.4] - 2026-12-05 — Runecraft RPG artwork refresh, integration parity & Ore Detector fix

- **Overhauled stat progression & ParCool icon artwork.** Transferred all **40** stat rank icons (`locked_{0,8,16,24}.png` across all 10 skills) and all **25** redesigned ParCool perk/passive icons from Runecraft RPG, and re-pinned `tools/icongen/catalogue.json` (`RunicIconIntegrityTest`).
- **ParCool non-stamina mode compatibility.** `ParCoolActionBridge.usesParCoolStamina()` now inspects ParCool's active `stamina_type` server config (`ParCoolStamina` vs `parcool:hunger` / `parcool:none`); when ParCool is not using its own stamina pool, `parcool_max_stamina` and `parcool_stamina_recovery` are disabled and hidden from the UI while keeping `parcool_fast_run_speed` active.
- **Iron's Spellbooks addon spellbook, focus & school coverage.**
  - `SchoolDescriptors` now registers `irons_spellbooks:eldritch` (`intelligence`) and `ironsbotany:botany` (`constitution`).
  - `IronsBookMetadata` & `IronsSpellbooksLockProvider` now discover external `SpellBook` subclasses (`darkermagic:volume_of_the_deep`, `ironsbotany:terrasteel_spellbook`, `ironsbotany:arcane_codex`, respecting dedicated owners like `traveloptics` / `apprenticecodex` / `tconstruct`) and addon `StaffItem` foci (keeping them gated on Magic + Intelligence instead of being classified as melee weapons), while `IronsSpellbooksIntegration#onSpellbookEquipDenied` sends the dedicated book-gate notice for addon spellbooks too.
  - Populated optional `data/runicskills/tags/items/auto_gate/spell_focus.json` entries for `darkermagic:sculk_rod` and Botania/Iron's Botany magic foci (`livingwood_staff`, `dreamwood_scepter`, `gaia_spirit_wand`).
- **Tiered `deeperdarker` and `epic_knights_ice_and_fire` locks.**
  - Replaced flat level-12 `deeperdarker` gating with `DeeperDarkerLockProvider` (`DeeperDarkerLockRules`): Resonarium at Diamond tier (`16`), Warden post-Netherite (`26`), `sonorous_staff` (`20` Magic / `14` Intelligence), `soul_elytra` (`30` Dexterity matching vanilla `minecraft:elytra`), while keeping plates/carapace/smithing templates unlocked.
  - Routed `epic_knights_ice_and_fire` out of the flat level-12 `epic_knights` group and into `IceAndFireIntegration` so Dragonsteel (`28`), elemental Dragon/Dragonbone (`22`), and Myrmex (`14`/`16`) weapons/shields keep Ice & Fire's material progression.
- **Fixed Trophy Hunter boss namespaces & expanded culinary mod coverage.** Corrected the `bossesofmass` typo in `trophyHunterBossNamespaces` to `bosses_of_mass_destruction` alongside `block_factorys_bosses`, `legendary_monsters`, `callfromthedepth_`, and `deeperdarker`; expanded `CulinaryNamespaces.FARMERS_DELIGHT_FAMILY` to cover additional Farmer's Delight / culinary addons (`alexsmobsdelight`, `chefsdelight`, `culturaldelights`, `deeperdelight`, `farmersdragn`, `jadensnetherexpansiondelight`, `legendary_delicacies`, `lendersdelight`, `lycanitesdelight`, `miners_delight`, `tidesdelight`, `komikans_pantry`).
- **Instance audit hardening.** `tools/audit_instance.py` now handles non-strict third-party `META-INF/mods.toml` files without aborting the inventory pass.
- **Fixed unbounded per-tick ore scanning in `OreDetectorRenderer`.** The client-side Ore Detector handler now returns immediately when the local player does not have an active `ORE_DETECTOR` skill perk, and repairs the scan-interval throttle so previously marked ores no longer force a full 3D block scan every client tick.
- Network protocol 20 and saved data are unchanged from 2.4.3.

## [2.4.3] - 2026-12-01 — ParCool 4.x Skill Tree integration

- **Full ParCool 4.x (`1.20.1-4.0.2.0`) Skill Tree transfer to Runic Skills.** When ParCool 4.x is
  installed and `enableParCoolIntegration` is enabled:
  - **ParCool's native Skill Tree UI and XP-unlocking are disabled.** Pressing ParCool's
    Settings/Skilltree keybind opens ParCool's Settings screen directly, the "Skilltree" button
    inside ParCool Settings is hidden, and server-side `ActionCapabilities.unlock` is blocked.
  - **All 22 learnable ParCool Skill Tree actions become Runic Skills perks** (`parcool_crawl`,
    `parcool_hide_in_block`, `parcool_charge_jump`, `parcool_slide`, `parcool_hang_on`,
    `parcool_slide_down`, `parcool_hang_down`, `parcool_climb_up`, `parcool_pole_climb`,
    `parcool_fast_run`, `parcool_fast_swim`, `parcool_trick_jump`, `parcool_vault`,
    `parcool_dive`, `parcool_wall_jump`, `parcool_long_jump`, `parcool_breakfall`,
    `parcool_skydive`, `parcool_dodge`, `parcool_wall_run`, `parcool_horizontal_wall_run`,
    `parcool_castaway`), organized across Dexterity, Endurance, Strength, and Constitution.
  - **Tree prerequisites and cascading disable.** ParCool's `crawl`, `hang`, and `runs` parent →
    child dependencies are enforced on Runic Skills perks (`parcoolEnforceSkillTreePrerequisites`,
    on by default): prerequisite-blocked perks show a red prerequisite status in tooltips and on
    the Skills screen, attempts to activate without the parent are refused with an overlay notice,
    and disabling a parent cascades to disable active descendants.
  - **Budget exemption by default.** Active ParCool action perks do not consume
    `maxActivePerks` / `perksPerGlobalLevel` slots unless `parcoolPerksCountTowardBudget` is set
    to `true`.
  - **3 ParCool attribute passives.** `parcool_max_stamina` (Endurance → `parcool:parcool.max_stamina`),
    `parcool_stamina_recovery` (Constitution → `parcool:parcool.stamina_recovery`), and
    `parcool_fast_run_speed` (Dexterity → `parcool:parcool.fast_run.speed`) are new progression
    (ParCool's tree has no passives) and strip cleanly on `/skillsreload` when disabled.
  - **Switching gating off frees the actions.** With `enableParCoolActionGating = false` the
    integration keeps ParCool's Skill Tree disabled and every learnable action is available, and
    ParCool's own `enable_skill_tree = false` is honoured the same way.
  - **Reviewed equipment locks.** `ParCoolLockProvider` gates `parcool:traceur_gloves`,
    `parcool:traceur_boots`, and `parcool:grappling_hook` while claiming `parcool:` ownership so
    `AutoGateEngine` never mis-gates `parcool_guide` or zipline blocks.
  - **Live reload & safe fallback.** Every ParCool integration switch in `runicskills.common.json5`
    is live-synced (network protocol bumped from **19** to **20**). ParCool 3.x (without the v4
    SkillTree API) and absent-ParCool installs leave all ParCool hooks inert and preserve any
    saved `parcool_*` perk ranks dormantly.
- **Fixed: world generation could crash on item data that vanilla tolerates (since 2.2.0).** The
  Pack Mule count-recovery hook runs at the head of `ItemStack.of`, outside vanilla's
  catch-and-return-empty block, so anything it threw was an uncaught crash. Structure generation
  loads every chest, frame and entity item through that method on worker threads. Reported
  with a structure mod's ruins.
  - `ItemStack.of(null)`, which vanilla answers with an empty stack and which structure and
    block-entity code reaches through nullable NBT, threw a `NullPointerException`.
  - A failed recovery-file write (an unwritable directory, or a file locked by another process
    while concurrent generation threads wrote the same record) threw instead of continuing.
    The hook now never throws. When a write fails, the complete NBT goes to the log instead.
    Concurrent loads write each record once.
  - A zero or negative integer `Count`, which this mod never writes and vanilla reads as an empty
    stack, was quarantined as "unsupported" and rejected; it now loads empty, as in vanilla.
    Over-range positive counts are still preserved to `debug/runicskills-stack-recovery/`.
- **Verification.** Unit tests (`ParCoolActionCatalogTest`), icon catalogue checks (747 icons),
  baseline M0 `runGameTestServer` (including `DormantContentGameTest`), live
  `runGameTestServer -PparcoolProfile=true` (`ParCoolIntegrationGameTest`), and reobfuscated
  `build` (`verifyShippedRefmap`). See [`docs/PARCOOL_INTEGRATION.md`](docs/PARCOOL_INTEGRATION.md).

## [2.4.2] - 2026-11-18 — 2.4.1, correctly packaged

- **2.4.1 could not start: its published jar was never reobfuscated.** Every client and dedicated
  server that loaded it crashed during startup with `Mixin apply failed
  runicskills.mixins.json:MixPlayerAction -> net.minecraft.world.entity.player.Player` / `@Shadow method
  getCurrentItemAttackStrengthDelay in runicskills.mixins.json:MixPlayerAction was not located in the
  target class`. The jar still named every Minecraft member by its development (Mojang) name, which a
  real installation does not have. `MixPlayerAction` is only the first mixin to load; ten other vanilla
  `@Shadow` members would have failed to attach the same way, and every call the mod makes to a
  renamed Minecraft member would have thrown. 2.4.2 is 2.4.1's content, unchanged, built correctly: replace
  `runicskills-2.4.1.jar` with `runicskills-2.4.2.jar`. Configs, saves and network protocol 19 are as in
  2.4.1, so nothing else needs to change.
- **Cause.** ForgeGradle's `jarJar` task packages the main source set's Mojang-named classes, and only
  `reobfJarJar` renames them to production (SRG) names, which happened only as part of
  `assemble`/`build`. Running `jarJar` on its own, as the Tinkers' GameTest CI job does before uploading
  `build/libs/*.jar`, rewrote `runicskills-<version>.jar` without the rename, and `verifyShippedRefmap`
  passed that file because it checked the refmap and the jar's entries, never the class names. The jars
  that CI job uploaded were broken the same way. `jarJar` is now `finalizedBy 'reobfJarJar'`, so any run
  that writes the jar also renames it.
- **`verifyShippedRefmap` checks the bytecode.** It now runs after `reobfJarJar`, inverts
  `build/createSrgToMcp/output.srg`, and fails if any class still references a Minecraft member by a name
  production renames (each `@Shadow` checked against its `@Mixin` target and listed first), or if the jar
  carries no SRG names at all. Against the published 2.4.1 jar it reports 5,176 such references,
  `MixPlayerAction`'s shadow (`m_36333_`) among them.
- Verified on production Forge rather than in the development environment, where Minecraft is
  Mojang-named and this defect cannot appear: a Forge 47.4.23 dedicated server reproduces the 2.4.1
  crash with the published jar and starts with 2.4.2. With Iron's Spellbooks 3.16.3, the Apotheosis
  7.4.8 stack, Curios 5.14.1, FTB Quests 2001.4.22, MCA 7.7.1-beta.5 with MCA: Reputation 0.6.2, Saint's
  Dragons 0.9.88, the five Immersive mods at 1.1.1–1.3.1, YACL 3.6.6, Epic Fight 20.14.17, Forgified
  Fabric API 0.92.6 and AttributeFix 21.0.5 installed and every pending mixin target force-loaded, all 40
  common mixins that apply to that set apply; the other 53 belong to optional mods it does not include.
  A Forge 47.4.28 client joins a world with the client mixins applied.

## [2.4.1] - 2026-11-17 — Epic Knights material evidence

- **Epic Knights wood, stone and cloth gear is gated like its vanilla equivalent.** The discovered
  `epic_knights` provider fell back to its base level 12 for every item whose material was not a
  vanilla enum. Epic Knights' own `ModItemTier.WOOD`/`STONE`, its gambeson and the Addon's tunic were
  therefore gated like level-12 gear: a wooden short sword needed Strength 12 and Dexterity 8, and a
  gambeson needed Endurance 12 and Constitution 8. `NativeMaterialLocks` now accepts modded-material
  evidence from providers that opt in after their items were inspected, and only the Epic Knights
  family does. A tier equal field for field to a vanilla `Tiers` constant is that tier; any other tier
  takes the vanilla tier whose repair material its repair ingredient accepts (Japanese Armory's tonfa
  is repaired with planks, so it is wood tier). An armour piece
  takes the lightest vanilla material it does not exceed in its own slot's defence, toughness and
  knockback resistance. A shield without a tier takes the vanilla tier whose repair material repairs
  it. Magistuarmory's untiered bows (the longbow: wooden rods, hilt and string) are wood tier. Evidence
  never gates an item more leniently than its vanilla equivalent. Steel, the Addon's chained gambeson
  (it has toughness) and Japanese Armory's shinobi set keep their previous gates.
  `MaterialEquivalenceTest` pins the comparisons with the inspected numbers. Other discovered
  providers are unchanged.
- Version 2.4.1 also carries the changes listed below that were recorded while it was unreleased.

- Fix Scorched Guns 2 and MrCrayfish's Gun Mod firing for Survival players on dedicated servers. Both
  mods post `GunFireEvent.Pre` twice, on the client before the cooldown and the shoot packet and on
  the server before the cooldown, the projectile and the ammunition, and the handler asked the
  client-only capability bridge (`ClientCapabilityAccess`) on both sides. A dedicated server cannot
  link that bridge, because it needs the client's `LocalPlayer` class, so every Survival shot threw
  out of the server handler and was dropped: the shooter's client started its cooldown, the server
  fired nothing and spent nothing, and the log showed `Attempted to load class
  net/minecraft/client/player/LocalPlayer for invalid dist DEDICATED_SERVER`. This happened whether
  or not the gun had a requirement; with the default configuration Scorched Guns weapons have none.
  Creative shooters skip the check and single-player has the client classes, which is why only
  Survival on a dedicated server broke; an integrated server judged every shooter, LAN guests
  included, by the host's skills. The server now decides from the firing player's own capability and
  the actual weapon stack through `SkillCapability.canUseItem` (the same `USE` rule as every other
  interaction, stack providers first) and sends the lock overlay to a refused shooter; the client
  check stays on the client post, where it still cancels before any cooldown or packet. Creative,
  `enableItemLocks = false`, unrestricted entries and typed gates behave as before.
- GameTests: `GunFireScenarios` drives each mod's real server shot path (`ServerPlayHandler.handleShoot`)
  for Survival shooters below and at the requirement, an unrestricted gun, Creative, locks disabled
  and `USE`-only action scoping, asserting the native cooldown, the projectile, the ammunition, exactly
  one lock overlay to the refused shooter and none to the allowed one, and damage to the aimed-at
  target. `ScorchedGunFireGameTest` and `CrayfishGunFireGameTest` load only under the new runtime
  profiles `-PscgunsProfile=true` and `-PcgmProfile=true`; `-PscgunsFile=<CurseForge file id>` and
  `-PcgmFile=<id>` compile and run them against another build (the compile pins are the defaults),
  so the default run keeps proving startup without either mod. The Scorched Guns profile selects
  GeckoLib 4.8.4, because four of 0.5.5's gun models use a geometry format 4.4.7 refuses.
- Validation harness (test-only, never shipped): `ScorchedGunsLiveChecks` drives a real client
  against a dedicated server through Scorched Guns' own input path (`-PgunLiveValidation=true`).
- **Tinkers' Construct: Precision Tools and Tinker's Touch now reach native tools on the 3.12
  line, and Tinker's Touch is worth its full percentage on every tool.** Two findings behind the
  report "Tinkering durability perks appear ineffective on Tinkers' Construct tools, including tools
  with durability-boosting components":
  - *3.12 injected nothing.* Tinkers' 3.12 (3.12.0.220 and 3.12.1.231 read, 3.12.0.220 and
    3.12.1.237 run) moved the `TOOL_DAMAGE` hook chain and the `directDamage` call out of
    `ToolDamageUtil.damage(IToolStackView, int, LivingEntity, ItemStack)` into a five-parameter
    overload that carries a `ModifierId` cause, leaving the four-parameter method a delegate. The
    3.11 wear redirect therefore matched nothing on that line, and the deliberate version gate
    switched every Tinkers' mixin off rather than inject into unread bytecode (`hooks=0/10`,
    `WEAR_AVOIDANCE=UPSTREAM_INCOMPATIBLE`): Precision Tools spent every point natively and Tinker's
    Touch stamped nothing at the Tinker Station. The gate is now per seam
    (`TConstructProfile.allowsMixin`). 3.12 gets the 3.12-shaped wear redirect
    `MixToolDamageUtil312` — same `directDamage` call site, same policy through the new
    `TConstructWearBridge` that both wear mixins forward to — plus `MixTinkerStationBlockEntity`
    and `MixLazyResultContainer`, whose targets are bytecode-identical between 3.11.2.166 and
    3.12.0.220, and nothing else. The sixteen Tinkers'-specific perks, twelve Artifice Powers, the
    keystone service and the add-on perks stay dormant on 3.12 under the new
    `Capability.NATIVE_CONTENT` (verified against 3.11 only), which `/skills tinkers compat` and the
    startup `TCONSTRUCT_COMPAT` line report with the reason; `hooks=` now counts against what the
    line claims (10/10 on 3.11, 3/3 on 3.12). An unrecognised version still injects nothing.
  - *The stamp was diluted by the handle.* On every line the Workmanship durability stamp was
    written to Tinkers' additive `percent` channel, where handle materials put their own durability
    modifier, so the two were summed: a 15% stamp on a +35% queen's slime handle was worth +11.1%,
    on a -35% electrum handle +23%, and the better the components the less the perk did. It now uses
    `FloatToolStat.multiply` — the channel Tinkers' own emerald and netherite "+X% durability" use —
    so a stamped tool has exactly `1 + X/100` times its unstamped twin's durability whatever its
    parts and native modifiers, and a part swap recomputes against the new parts. Existing stamped
    tools recompute on their next rebuild; the stored data is unchanged. The vanilla
    `getMaxDamage` hook still leaves native items alone, so the bonus is applied once.
  - Tinker's Touch now stamps only an operation that makes the item (crafting-table manufacture,
    Tinker Station assembly, Immersive stations), the rule Master Tinkerer already followed
    (`CraftOperationKind.makesItem`). Repairing, modifying or part-swapping an existing tool at a
    station adds no stamp; a stamp already on the tool survives those operations and travels with
    it to any holder. Until now a smith with the perk could stamp any existing tool by running it
    through a station.
  - Descriptions corrected to the tested behaviour. Precision Tools: "Tools you use last about X%
    longer: part of the durability each use would cost is spared instead. Shown maximum durability
    does not change." Tinker's Touch: "Tools and gear you make gain X% more maximum durability.
    The bonus is written onto the finished item as you take it from the crafting table or Tinker
    Station and stays with it; repairing or modifying an existing item does not add it." Default
    percentages are unchanged.
  - GameTests, run on both 3.11 and 3.12: `NativeWearGameTest` — Precision Tools with the player's
    roll fixed under and over its converted avoidance (every ordinary point spared / none; nothing
    outside an action, in a station craft, or without the perk), its 13.04% share applied exactly
    once over 4000 hits, sixty real stone blocks through `ServerPlayerGameMode.destroyBlock`, and
    no change to any maximum. `WorkmanshipGameTest` — the `1 + X/100` ratio on a queen's slime
    handle and with diamond and emerald fitted, through part swaps and rebuilds, after NBT
    save/reload and in another player's hands, and that toggling either perk rewrites nothing.
    `StationTransactionGameTest` — the delivered tool's native `ToolStats.DURABILITY` by click and
    shift-click, Precision Tools alone leaving an assembled tool native, both perks on one tool,
    and station repairs and part swaps neither adding nor removing a stamp.
    `CompatibilityStatusGameTest` asserts the per-line table and that the running line's own wear
    mixin, and only it, applied. `TConstructGameTests` registers the three durability classes on
    every profile that claims the seams. One upstream defect surfaced by running them on 3.12:
    Tinkers' 3.12 station menu overrides the shift-click path, commits the craft before trying the
    inventory, and returns without reaching its drop fallback when nothing can be moved, so a
    shift-click with a full inventory consumes the parts and loses the tool on 3.12.0.220 and
    3.12.1.237 (3.11's Mantle path refuses before the craft). This happens with or without Runic
    Skills; the E03 case now asserts each line's own order, that a take is committed at most once
    and never duplicated, and that the shared cache is never stamped — and documents the loss as
    upstream's. No rescue path was added.
  - Build: `checkMixinRemapping` resolves a selector the 3.11 compile pin lacks against the 3.12
    artifact (`tconstructBetaLint` configuration, lint only) and logs it as 3.12-only, so the
    3.12-shaped redirect is checked rather than failing to resolve.

## [2.4.0] - 2026-10-02 — Class-layer hooks (RunicClasses)

Protocol **19**, unchanged from 2.3.0. Progression IDs, saved configuration and existing worlds are
unaffected, and with no addon installed every hook below is a no-op: caps, budgets, prices and
availability are exactly what 2.3.0 computes.

- `common/progression/SkillCapHooks`: per-player extensions of the configured caps. `skillCapBonus`
  raises one skill's cap for one player, `globalCapBonus` extends the global budget, and
  `earnedLevelAdjust` removes free levels from the earned level that scales the optional perk budget
  and Power Points. Enforced by `ProgressionService` (new `clampForPlayer`), `SkillLevelUpSP` and the
  Skills screen (level text, rank band, locked icon, level-up button). Power tier gates and
  `ScaledRequirement` deliberately stay on the configured cap.
- `registry/ContentGateHooks`: `perkAvailable` and `powerAvailable` predicates. A restricted perk is
  missing from the Skills screen, refused by the toggle packet (disabling stays allowed) and never in
  effect (`Perk.isEnabled`, `getToggle`, `canPerk`); a restricted Power is missing from the Powers
  screen pools unless equipped and denied with the new `PowerEligibility.Reason.CLASS_RESTRICTED` at
  equip and at every proc.
- `ProgressionService.Cause.CLASS` (`event.cause === 'class'` in KubeJS): a class layer's grants.
  Bypasses the global budget like `COMMAND`; the grant is extended into the budget instead.
- `ProgressionHooks.levelUpDiscount`: an addon discount summed with the perk discounts and bounded by
  the same floor and 90% ceiling.
- `event/RespecEvent`, posted by `/respec` after the reset and before the sync.
- `SkillCapability.bindOwner`: the capability knows its player, so the earned-level budgets can ask
  the hooks about it. Never serialized.
- `RegistryPowers.byId` resolves Powers of any namespace by full key, so addon Powers proc with the
  normal presentation (unknown schools already fell back to the neutral style).
- GameTests: `SkillCapHooksGameTest`, `ContentGateHooksGameTest`, `RespecEventGameTest`.

## [2.3.0] - 2026-09-27 — Immersive series integration

Protocol **19** (the synced configuration gains the Immersive settings) requires matching client and
server builds. Progression IDs, saved configuration and existing worlds are unaffected; the new perks
are registered only when their mod is present, so a save carrying one stays dormant elsewhere.

- Integrate Immersive Smithing, Tanning, Jewelry, Enchanting and Apotheosis, each optional, detected by
  mod id, and switchable live (`enableImmersive<Mod>Integration`). Documented in
  [`docs/IMMERSIVE_INTEGRATION.md`](docs/IMMERSIVE_INTEGRATION.md).
- Reviewed gates: `INTERACT_BLOCK` rules on the stations, tier rules on smithing tongs and hammers and
  on the jeweler's precision tools, a stack-aware rule on finished jewelry (form, metal, stone; never the
  grade), CRAFT gates inside the forge, leatherworker's bench and jeweler's bench, Magic gates on
  Immersive Enchanting offers by power band, and namespace ownership so the automatic estimator abstains.
- Rewards re-homed onto the stations: Tinker's Touch, Weapon Smith and Tool Smith on quenched, stitched
  and set gear; quench experience; and the four Enchanting Lore perks on rituals, which Immersive
  Enchanting's adapter bypassed because it mirrors `clickMenuButton` instead of calling it (their bodies
  now live in `EnchantingLoreOutcome`, shared by the mixin and the ritual bridge).
- Nineteen new perks, four Artisan Powers (Tinkering school, window mechanics) and four titles
  (Master Smith, Master Tanner, Master Jeweler, Runebinder), with 23 pinned icons.
- Immersive 1.1.0 sibling releases carry the seams this needs (Tanning's first events, recipe and craft
  gates, assist sources, Enchanting's plan denial with locked previews, Apotheosis' assist source and a
  salvage fix that routes performed salvage through `SalvagingMenu#giveItem`). Every seam is probed by
  class name; a 1.0.0 sibling loses only the features built on it, reported by
  `/skills integrations status`.
- Build: sibling jars are synced into `libs/` by `tools/sync_immersive_libs.py`; a missing jar excludes
  only that mod's integration package (`-PrequireImmersive=true` fails instead); `-PimmersiveProfile=true`
  (`-PimmersiveMods=…` for subsets) runs the GameTests with the mods present; `checkSidedImports` confines
  each Immersive import to its own package.
- Recipe-derived indices are also invalidated after `ServerStartedEvent` and datapack sync, because
  Immersive Smithing and Tanning rewrite the recipe manager there.

## [2.2.2] - 2026-09-17 — Icon refresh

Protocol **18**, unchanged from 2.2.1, requires matching client and server builds. Progression IDs,
saved configuration and existing worlds are unaffected. This is the first published build to carry
the 2.1.2, 2.2.0 and 2.2.1 changes below, none of which shipped separately; read their notes before
upgrading a live world, in particular the 2.2.1 automatic gates, which are on by default and can be
reviewed first with `/skills locks preview`.

- Replace every icon: the 586 perk, passive and skill-rank icons under `textures/skill` and all 111
  Power icons are redrawn as shaded full-colour art at the same 16×16 size and file names, so no
  model, atlas, registration or datapack change is involved.
- Pin the icon catalogue (`tools/icongen/catalogue.json`) to the shipped art and update
  `RunicIconIntegrityTest` for the new style. Icons must still be 16×16 with binary alpha, unique
  and equal to their pinned pixel hash; the limited-palette rule (at most 12 colours) and the
  250-opaque-pixel cutoff are gone. The `tools/icongen` generator no longer reproduces the shipped
  skill and Power sets; `tools/icongen/repin_catalogue.py` records the hashes of the checked-in art.

## [2.2.1] - 2026-09-17 — Compatibility, typed gates and automatic gating (unpublished)

Protocol **18** requires matching client and server builds. Configuration sync now sends
scoped enforcement rules and independent legacy fallbacks in the same atomic revision as the
configuration and display table. Progression IDs, saved configuration and existing worlds remain
compatible.

**Existing saves:** automatic gates are on by default and can add requirements to content that was
previously ungated. Review the change before a live world with
`/skills locks preview` and `/skills locks coverage`, exclude what you do not want, or set
`enableAutoGates = false`.

- Fix gate precedence: manual requirements and explicit allows now win over scoped datapack and
  generated rules, including previously frozen automatic catalogs. Action-specific rules fall back
  only to independent legacy defaults, so an equip-only rule cannot also block using or crafting an
  otherwise unrestricted item.
- Synchronize action and registry-domain decisions to clients. Holding equipment with an unmet
  attack-only requirement no longer causes the client to reject unrelated mining or block use.
- Check the crafting action when filtering recipe output, matching result pickup. Automatic use
  gates no longer hide craftable bows or shields when `autoGateCrafting` is off.
- Rebuild live automatic gates after `/skillsreload` and when inference settings change, so
  exclusions, domain toggles and action settings take effect without restarting.
- Coexist with Bigger Stacks instead of corrupting counts. A stack-count representation provider
  selects one owner of the `Count`/`BigCount` serialization from the loading mod list; Runic Skills'
  two count hooks moved into a separate `MixItemStackCount` that is not applied when a supported
  external provider owns the representation. Durability, enchantment-display and recovery hooks are
  unaffected. Pack Mule capacity is deferred rather than layered on a foreign provider, and
  `/skills locks representation` reports which provider is active and why. Fixes the
  `@ModifyConstant` collision on the creative-slot stack limit that aborted class transformation and
  crashed the server during item registration when both mods were installed.
- Resolve item, block and spell gates through a typed seam. `GateTarget`, `GateSource` and
  `LockOwnership` replace string matching, a provider that owns a namespace is asked before generic
  defaults, and `/skills locks explain` reports the winning layer with its evidence.
- Raise the Iron's Spells 'n Spellbooks baseline to **3.16.3**. 3.15 is no longer supported. A
  runtime profile additionally needs irons_lib 2.1.0 and Curios 5.14.1, both of which 3.16.3
  declares mandatory.
- Gate spellbooks by capacity, not by name. The registry-path keyword tiers are gone; books resolve
  through a reviewed table checked against the 3.16.3 artifact, then a chassis metadata profile,
  then a conservative anchor, then abstention.
- Gate spells separately from the book that holds them. An explicit rule always wins before any
  formula; `ironsSpellGateModel` selects the metadata model or the legacy level formula, and
  `enableSpellLocks` waives every spell requirement without touching a book's equipment gate. A
  spell's base level is now snapshotted at the source, so an upgraded spell no longer reports the
  scaled level as its own.
- Add universal automatic gates for unconfigured content, **on by default**. Requirements are
  inferred only where no manual rule, curated profile, native adapter or existing integration has
  already decided the same target and action. Sixteen settings cover domains, actions, confidence,
  exclusions and the `LIVE`/`FROZEN` catalog mode; packs can author their own rules under
  `data/<namespace>/runicskills/gates/*.json`. New commands: `/skills locks explain`,
  `preview`, `coverage`, `apply-preview` and an extended `inspect` for blocks and spells.
- Add an Apprentice's Codex integration (`enableApprenticeCodexIntegration`). Codex books,
  spellguns, swingcast weapons and devices are gated on the same terms as the rest of the
  catalogue, and a refused spellgun cast spends no mana and no ammunition. A new mixin on Codex's
  spell dispenser covers the one casting path that posts no event; `codexAutomationGatePolicy`
  decides what it does — the default `DEVICE` gates the player's interaction with the machine and
  leaves its own casting untouched.
- Make Titan's Grip do what it says: a two-handed weapon can be wielded alongside a shield. The
  perk's description promised this since it was written and nothing implemented it, and with Better
  Combat installed even its damage bonus was dead — that mod's mixin on `Player.getItemBySlot`
  reports an empty off-hand for anyone holding a two-handed weapon, so the perk's own `off-hand is
  occupied` test could never be true. A single exemption seam (`TwoHandedExemption`) now answers
  "perk taken, two-handed weapon in hand, shield in the off-hand" for every hook: the off-hand is
  revealed to every consumer at once, so the shield renders, raises and blocks, and Spartan
  Weaponry's two-handed penalties (Mining Fatigue and its damage reduction) are suppressed for that
  player only — without them, revealing the shield would have made the perk a downgrade. Whether a
  weapon is two-handed now comes from Better Combat's weapon attributes or Spartan's item trait
  instead of a hand-written list of Spartan weapon families, which covered no Better Combat weapon
  and no Spartan add-on.
  - The damage bonus is melee-only; it no longer applies to arrows, thrown weapons or spells.
  - The perk registers when Better Combat **or** Spartan Weaponry is installed. It no longer
    registers on Spartan Shields / Fire / Cataclysm-only packs, none of which adds a two-handed
    weapon; an existing save keeps a harmless unknown perk entry.
  - Gladiator and One-Handed read the real off-hand too. Gladiator was silently off for two-handed
    builds and now also accepts any shield-blocking item rather than only `ShieldItem` subclasses;
    One-Handed was paying out to two-handed builds holding a shield, which inverted the perk.
  - On a pack with Spartan Weaponry but without Better Combat, the damage bonus no longer pays out
    for any non-empty off-hand: the off-hand item must be one that can block, as a shield does. A
    halberd held alongside a torch or a totem no longer receives the bonus.
  - One-Handed now requires a genuinely empty off-hand. A two-handed build carrying any off-hand
    item that Better Combat used to hide — including a Titan's Grip shield build — no longer
    receives its bonus.
  - The wielder's perk state is synced to the clients tracking them, so other players see the
    shield too. One boolean per change, sent on `PlayerEvent.StartTracking` and whenever the value
    moves; the weapon and shield halves of the rule need no packet because vanilla equipment sync
    already replicates them.
  - Spartan Weaponry 1.20.1-3.2.1 is a new compile-only dependency, with a `-PspartanProfile=true`
    runtime reproduction profile. No Spartan class is loaded on an installation without the mod. An
    older Spartan Weaponry is refused at load when present: the optional dependency declares
    `[3.2.1,)`.
- New documentation: the [2.2.1 compatibility ledger](docs/COMPATIBILITY_LEDGER_2.2.1.md),
  [automatic gates](docs/AUTOMATIC_GATES.md) and the
  [Apprentice's Codex integration](docs/APPRENTICE_CODEX.md).

## [2.2.0] - 2026-09-14 — Progression and Pack Mule (unpublished)

- Add Pack Mule, a three-rank Strength perk for ordinary inventory stacks of 128, 192 and 256. Containers and special items retain their own limits.
- Fix Temporal Wisdom, Blessing of Luck and Hearty Feast recursively reapplying effects. Their duration bonuses combine once; Hearty Feast extends beneficial food effects only.
- Preserve deliberate Spartan starter exemptions and server-resolved item requirements. Explicit `Allow` rules override automatic item gates.
- Save configuration through a checked transaction, preserve external edits and show failures in the editor. Add automatic global caps and progression presets.
- Preserve existing Tinkers opt-outs, retain known requirements when a tool includes unknown materials, and exempt crafting from automatic material use locks.
- Protocol **16** requires matching client/server builds. Normalize extended stacks before removing or downgrading Runic Skills.

Validation and migration details: [2.2.0 implementation](docs/IMPLEMENTATION_2.2.0.md).

## [2.1.2] - 2026-09-08 — Gameplay and customization audit (unpublished)

Protocol **15** adds authoritative skill artwork snapshots. Update both client and server;
saved skill/perk/passive/Power identifiers and paid Tinkers upgrades remain intact.
See [migration notes](docs/MIGRATING_TO_2.1.2.md), [the complete content trace](docs/CONTENT_TRACE.md)
and [validation/results](docs/AUDIT_RESULTS_2026_09.md).

- Enable equipment progression by default for Tinkers' Construct and its native addons,
  Simply Swords, Simply More, T.O. Magic and Tide, with individual config opt-outs.
  Known Tinkers material tiers above 4 now remain gated; actual stack requirements reach
  right-click, mining, melee, armor and Curios equipment checks. Saved opt-outs are preserved.
- Fix config-screen saves reverting when reopened. Save through the atomic config holder,
  retain unknown settings, and refresh/synchronize a local world after saving.
  See [progression settings and upgrade behavior](docs/PROGRESSION_GATING.md).

- Update the L2 Tabs API mirror and reflection probe to the actual 0.3.3 API embedded in
  L2Library 2.5.3. Add the verified Iron's Spellbooks 3.16.3 profile to the optional T.O. companion.
- Restore Angler's Luck treasure rolls for Starcatcher 3.1.4.1 using its native per-fish data API.
  Migrate two outdated cross-mod fish records and guard three obsolete Galosphere silver recipes
  that otherwise prevent world data loading. See the
  [complete instance audit](docs/INSTANCE_COMPATIBILITY_2026_09_08.md) for runtime tests and upstream gaps.

- Close crafting material-refund loops involving reversible compression recipes; preserve
  ordinary manufacture. Stonecutting bonuses are earned after input consumption, so cycling
  result previews cannot reroll a free reward. Curse Breaker now actually clears stored book curses.
- Restore workshop focus expiry, reject stale heartbeats and release dismantled casting
  associations. Tinkers rule reloads reject oversized sets atomically and resolve duplicate
  priorities deterministically. Many Hands respects its configured contributor limit.
- Bound passive bonuses by currently met skill requirements while preserving allocated ranks.
  Show dormant allocations in tooltips. Saturate XP arithmetic to prevent high-level overflow.
- Consume Volley Memory setup after each payoff; prevent projectile launch effects from
  replaying on reload. Folded Space refunds only spent pearls and delivers inventory overflow.
  Expire Blade Storm promptly and clear transient combat history across player lifecycle changes.
- Keep three spell-only Crowns unavailable without Iron's Spellbooks while retaining saved IDs.
- Resolve Arcanist's Barrage through one committed damage pipeline instead of duplicate callbacks
  and recursive hits swallowed by invulnerability frames. Crimson Tithe heals only from bounded
  post-mitigation health damage. Trueshot launch aim survives projectile save/reload.
- Correct Ars Schoolbridge to transfer only earned school power. Unified Arcana now refunds
  a fraction of mana actually paid, once per paid cast, respecting integration toggles.
- Harden title IDs, malformed conditions and optional hidden-requirement fields; support normal
  slash-bearing advancement paths while preserving legacy aliases. Perk group reloads retain
  working restrictions on invalid/oversized input and reject overflowing or fractional caps.
- Validate complete JSON reloads before applying perk groups, Tinkers rules or skill artwork;
  malformed, unreadable, empty/null and oversized files retain the last valid snapshot.
- Force configuration file contents to storage before replacement; strengthen failed-save
  regression coverage across Windows and privileged CI.
- Restore datapack skill artwork on multiplayer clients, with bounded snapshots, deterministic
  reload behavior and fallback for missing client resources.
- Refresh progression documentation, current registration/consumer inventories and regression tests.
- Derive the separate production-validation harness dependency from the build version, so version
  bumps no longer leave its exact core requirement stale.
- Include resource-pack metadata in the optional T.O. companion jar, fixing Forge's
  "failed to load a valid ResourcePackInfo" error when loading its client resources.

## [2.1.1] - 2026-09-08 — Four-mod integration development

Implemented all **32 perks and 24 Powers** for Simply Swords, Simply More, T.O. and Tide.
Protocol **14** synchronizes integration settings, capability evidence and journal requests.
Client and server must update together. This build has not been published.

- Simply Swords: charged primary hits, ordinary wear, read-only awakening/gem inspection,
  successful gem effects, paid/unlocked ability followups, owner-verified returns and paid repair.
- Simply More: mounted travel and lance hits, native shield breaks, legal reach, counterattacks,
  charged attacks, native Mimicry continuity and paid repair.
- T.O.: optional companion, native Aqua attribute and Endurance mapping, paid casts and rotations,
  owned summons, talent-slot validation, relic followups, counterspell interruption and paid armor output.
- Tide: cast preparation, catch/wear/bait conservation, journal knowledge and comparison,
  milestone/favor Powers, native success window, habitat/species sequences and lava/void charges.
- Added all associated requirements, configuration, localization and original icons. Powers use
  persistent cooldown debt, shared caps and transient sequence cleanup; missing capabilities leave
  selections dormant without spending points.
- Added bounded Guard, Speed, resistance and Slow effects with native damage ordering and ownership.
  Native costs, awakening state, form selection, fish/XP delivery and upstream eligibility stay native.
- Added exact artifact and transformed-hook verification, diagnostics and atomic rule reload.
  Automatic family gates and client rule synchronization remain separate specification work.
- Added representative native server evidence for every entry, with canceled/rejected actions,
  source ownership, conservation and lifecycle checks. The release jars exclude the separate test harness.

See [the implementation record](docs/FOUR_MOD_INTEGRATION_2.1.1.md) for the tested profiles,
artifact hashes, supported native paths and remaining client/provider acceptance work.

## [2.1.0] - 2026-09-06 — Tinkers integration, stabilization and runic art refresh

Protocol **13** adds a bounded server-to-client mining prediction snapshot. Clients and servers
must update together. Existing skill/perk/passive/title IDs, configuration keys, datapack folders,
and capability version remain compatible. An additive `powerCooldownDebt` NBT compound saves
ordinary Power cooldowns as remaining play time; the existing Artifice cooldown compound stays intact.
No new mixin targets are added (5 client, 47 common).

### Stabilization and refinement

- Fixed Counter Attack damage ordering, forced critical damage, mining passives on hoes/obsidian,
  survival cooldown relog bypasses, post-mitigation Last Stand immunity, Phoenix Rising rescue,
  and repeated scaling of piercing/spectral arrows.
- Ordinary Powers now preserve cooldowns across reconnect/restart and preserve cooldown refunds.
  Power prerequisite checks require a currently eligible predecessor. Config refresh rebuilds
  level gates instead of retaining startup values, and custom Power gates are honored. Client
  snapshots retain server cooldown deadlines; configurable position history supports up to one minute.
- Vanilla `/reload` synchronizes Power overrides and perk groups to connected clients. Power
  tuning rejects non-finite values and bounds durations, keys and scan radii before gameplay/sync.
- Shared Flame and friendly-fire exclusions recognize owned pets. Shield Break Counter reacts
  to depleted absorption, and Empowered Dispel cannot bank expired windows or overflow duration.
- Completed The Grove Remembers healing suppression with owner attribution and cleanse/unequip
  checks, and Rooted's timed knockback resistance. Unraveled waits for a full rewind history and
  checks destination collision/bounds; changing dimension clears the previous world's history.
- Public Power proc events now report every committed proc, independent of visual packet throttling.
- Channel and summon preparation follows the projectile or summon through saves. Siphon and
  damage banking use committed damage; Shatter ignores absorbed/recursive hits, and Scorched
  Earth cannot repeatedly extend a field after chunk reload. Harvest grants one HP per qualifying
  low-health blood-spell kill, and expired health bonuses cannot leave excess health behind.
- Mana Shield now states its XP cost and no longer rounds fractional protection up to a whole hit; Blood
  Fury heals from committed health damage. Apothic attribute delegation can reload on existing
  players without losing bonuses or applying both providers at once.
- Death rewards run after survival cancellation, so rescued targets do not grant kill benefits.
  Unraveled must acquire its saved cooldown before rescuing a player; Siphon Bond cannot heal from
  overkill damage.
- Tinkers attack readiness is captured before vanilla resets it, and action scopes close correctly
  after nested calls or exceptions. Repair Memory retains its last AoE charge; Adaptive Grip
  survives preview queries; native repair factors apply once; shared repair caps remain enforced.
- Tinkers mining bonuses synchronize to client prediction. Workshop focus/Many Hands attribution,
  tool-specific repair preparation, Curios jewelry detection, Undying Lustre cost routing, add-on
  lifecycle cleanup and save-safe modifier registration are corrected.
- Jewelry runtime profiles select Mantle 1.11.113 to avoid the older Mantle/Jewelry parallel
  class-initialization deadlock. Compilation retains the minimum stable Mantle API.
- Replaced the main GUI Powers control with a square icon button with tooltip, keyboard focus,
  narration and disabled styling. Native 16×16 art no longer stretches to uneven 20×20 pixels;
  tooltip drawing follows all grid icons. Reauthored the icon catalogue in a shared runic style.
- Added unit and Forge GameTest regressions and a complete registration-to-effect trace catalogue.
  See `docs/STABILIZATION_2.1.0.md` for verification evidence and remaining runtime matrix limits.

### Tinkers' Thinking (three perks, no companion mod)

Detected by mod id alone; no compile dependency and no class of the add-on is ever named. Both
triggers are reached from the add-on's own registry-visible mob effects rather than its internal
state, because `TinkerDataCapability.TinkerDataKey` declares neither `equals` nor `hashCode` and
`TinkerDataKey.of` allocates a fresh instance per call — no consumer, with or without a compile
dependency, can read a level the add-on stored under its own key. This is recorded as a known
constraint, not worked around by guessing: detection keys on the mob effects the add-on applies
instead (`tinkers_thinking:last_effort`, `tinkers_thinking:sculk_power`).

- **Last Thought** (`tc_thinking_last_thought`, Wisdom 16): triggers on a death Tinkers' Thinking's
  own `OnDeath.onLivingDying` refused (cancelled `LivingDeathEvent` plus the `last_effort` effect).
  Adds `tcThinkingLastThoughtPercent`% (default 12) durability-loss avoidance for
  `tcThinkingLastThoughtSeconds`s (default 15) afterward, through the new add-on wear-avoidance
  channel. **This is a reprieve after the save, not a discount on its cost, because the add-on's own
  death save spends no durability at all** — there is no cost to discount.
- **Studied Recall** (`tc_thinking_studied_recall`, Wisdom 20): triggers when the add-on's
  `OnExpPickUp.onPlayerPickupXp` cancels an experience pickup and converts it into
  `sculk_power` instead. Returns `tcThinkingStudiedRecallPercent`% (default 15) of the consumed
  orb's value as ordinary experience through the new add-on experience-recovery channel — bounded
  above by what the orb was worth, so it is a partial recovery and never a net gain.
- **Embellished Focus** (`tc_thinking_embellished_focus`, Tinkering 24): triggers while the main-hand
  weapon carries one of Tinkers' Thinking's own melee modifiers (`attack_advanced`, `bane_of_pigs`,
  `clay`, `hellish`, `overdose`, `lightly_attack`, `sharp_circumstance` — read off the shipped jar's
  modifier folder, mapped by `TraitFeatureRegistry.Feature.THINKING_EMBELLISHMENT`). Adds
  `tcThinkingEmbellishedFocusPercent`% (default 4) to the existing melee-damage sum.

### Tinkers' Jewelry (four perks, one reserved)

No compile dependency and no stub source set: everything is addressed by material id, modifier id,
or the `tconstruct:modifiable/durability` tag, the way Tinkers' itself addresses it. Worn jewelry is detected in vanilla equipment and, when Curios is installed, equipped Curios slots.
The optional Curios helper loads only after presence detection.

- **Jeweler's Setting** (`tc_jeweler_setting`, Tinkering 12): triggers on any Tinker Station take that
  delivers a jewelry-material piece (not only a repair — setting a stone is the moment a piece is
  finished). Adds `tcJewelerSettingPercent`% (default 10) durability-loss avoidance on that specific
  piece for `tcJewelerSettingSeconds`s (default 30) through the add-on wear-avoidance channel.
- **Gem Attunement** (`tc_gem_attunement`, Wisdom 16): triggers while the player wears a jewelry piece
  in a vanilla equipment or equipped Curios slot. Adds `tcGemAttunementPercent`% (default 3) to the melee-damage sum.
- **Undying Lustre** (`tc_undying_lustre`, Constitution 20): triggers only inside the death-resolution
  bracket, on the specific ring Tinkers' Jewelry's own `DamageItemEvents.undying` is charging (which
  spends durability through the same `ToolDamageUtil.damage` seam this mod already owns). Adds
  `tcUndyingLustrePercent`% (default 25) durability-loss avoidance to that save's cost, through the
  add-on wear-avoidance channel.
- **Polished Facet** (`tc_polished_facet`, Tinkering 20): triggers on a paid station repair of a
  jewelry-material piece. Adds `tcPolishedFacetPercent`% (default 8) to the existing paid-repair
  share, bounded by `tconstructRepairBonusCap` with Material Harmony and the repair Powers. **Keys on
  the piece being jewelry-material, not on the add-on's `polish` modifier** — `polish.json` is a
  single `tconstruct:modifier_slot` grant of one upgrade slot with no repair semantics of any kind, so
  a perk keyed on it would be named after a mechanic that does not exist.
- **`tc_subspace_reserve` is a reserved, unregistered id.** Tinkers' Jewelry's `subspace` modifier
  sizes a private inventory (`SubSpaceCapability`/`SubSpaceMenu`) behind the `tinkersjewelry:subspace`
  attribute and carries no durability, damage, repair or progression quantity for a Runic channel to
  join. Same treatment as `tc_medallion_concord`: the diagnostic reports `UPSTREAM_UNAVAILABLE` with
  the reason rather than shipping a selectable no-op.

Both wear-avoidance contributions (Last Thought, Jeweler's Setting, Undying Lustre) are summed and
clamped once by the new `tconstructNewWearAvoidanceCap` (default 0.25) before joining the one
avoidance sum every wear perk shares; the experience contribution is summed and clamped once by the
new `tconstructNewExperienceBonusCap` (default 0.20).

### Tinkers' Katanas needs no adapter

The jar ships zero Java classes. Its `tinkers_katanas:katana` and `:fuma_shuriken` are JsonThings
tool definitions that register into `tconstruct:modifiable/melee/primary`, `/one_handed`,
`/durability`, `/bonus_slots` and (the shuriken) `/ranged`, so classification, wear, repair, ranged
and keystone already reach them unchanged with no new code. Two optional entries were added to
`runicskills:lucky_break_eligible` (`tinkers_katanas:katana`, `tinkers_katanas:fuma_shuriken`) so
`DurabilityPerkRules` still recognises them as tools on an install where the Tinkers'-side tags are
overridden.

### Config

New flags: `enableTinkersThinkingIntegration`, `enableTinkersJewelryIntegration` (both default on).
New shared caps: `tconstructNewWearAvoidanceCap` (0.25), `tconstructNewExperienceBonusCap` (0.20).
Nine percent/duration tuning fields (`tcThinkingLastThoughtPercent`, `tcThinkingLastThoughtSeconds`,
`tcThinkingStudiedRecallPercent`, `tcThinkingEmbellishedFocusPercent`, `tcJewelerSettingPercent`,
`tcJewelerSettingSeconds`, `tcGemAttunementPercent`, `tcUndyingLustrePercent`,
`tcPolishedFacetPercent` — nine fields in total) and seven required-level fields
(`tcThinkingLastThoughtRequiredLevel`, `tcThinkingStudiedRecallRequiredLevel`,
`tcThinkingEmbellishedFocusRequiredLevel`, `tcJewelerSettingRequiredLevel`,
`tcGemAttunementRequiredLevel`, `tcUndyingLustreRequiredLevel`, `tcPolishedFacetRequiredLevel`).

### Testing

- New GameTests: `TinkersThinkingPerksGameTest` (`lastThoughtReducesDeathWear()`,
  `studiedRecallAddsXpShare()`, `embellishedFocusAddsMeleeShare()`) and
  `TinkersJewelryPerksGameTest` (`jewelerSettingAffectsStationTake()`,
  `gemAttunementClassifiesJewelryMaterial()`, `undyingLustreReducesSaveWear()`,
  `polishedFacetAffectsRepair()`). `TcAddonAbsenceGameTest` gains
  `subspaceIsReservedAndUnregistered()` and `katanasIsDataOnlyAndNeedsNoAdapter()`, and its two
  existing dormancy methods now cover the two new add-ons as well.
- New opt-in gametest profiles: `-PtinkersAddons=thinking` puts Tinkers' Thinking 0.1.6.6.3 — the
  exact build the reference pack runs — on the runtime classpath, giving `TinkersThinkingPerksGameTest`
  live coverage. `-PtinkersProfile=stable -PtinkersAddons=tcintegrations,botania,ars` puts Botania
  1.20.1-455-forge and Ars Nouveau 4.12.7 alongside TCIntegrations, so `ADDON_BOTANIA_REPAIR_CHARGE`
  and `ADDON_ARS_ARMOR_REPAIR` are exercised live instead of asserted `ABSENT` only; it registers no
  gametest class of its own. `-PtinkersProfile=stable -PtinkersAddons=jewelry` now selects the exact
  Forge 1.20.1 Jewelry 1.2.0 artifact (CurseForge file 6328912), Mantle 1.11.113 and the required
  Apothic/Placebo dependencies. Its tests include real Curios equipment, the native Undying save-cost
  seam and live Apothic attribute-provider refresh. Combined add-on profiles use the same Jewelry
  runtime pins; executed release results are recorded in `docs/STABILIZATION_2.1.0.md`.
- Historical pre-stabilization GameTest counts (whole-suite total, measured 2026-09-06): M0 (no profile) 116, unchanged.
  M1 (`-PtinkersProfile=stable`) 202, up from 200 — the two new `TcAddonAbsenceGameTest` methods.
  `-PtinkersAddons=thinking` 205 (M1 + the three Thinking methods).
  `-PtinkersProfile=stable -PtinkersAddons=tcintegrations,botania,ars` 202 (matches M1; no new class).
  See [`docs/TCONSTRUCT_TEST_MATRIX.md`](docs/TCONSTRUCT_TEST_MATRIX.md).

## [2.0.7] - 2026-09-05 — Salvage moved to grindstone, crafting rewards streamlined, Tinkers' Construct 3.11 preparation

Network protocol bumped to 12 (from 11). Config schema gains three fields: `autoRepairPointsPerSecondAt100`, `craftRewardMaxExtraOutputs`, `recyclingEnabled`, and six Tinkers' workshop fields: `tconstructWorkshopFocusSeconds`, `tconstructWorkshopFocusRadius`, `tconstructMaxFocusedWorkshops`, `tconstructMaxCastingAssociations`, `tconstructWorkshopBonusCap`, `tconstructAllowAutomationRewards`. Dev Forge is 47.4.23; `forge_version_range` remains `[47,)`. Build: optional compile-only Tinkers' Construct 3.11.2.166 and Mantle 1.11.97 dependencies, runtime selectable via `-PtinkersProfile=stable|beta`.

### Economy and core fixes

**Crafting rewards:**
- **Bonus-copy perks now route through one operation policy**, denying rewards for repairs, conversions, unstackable/damageable/NBT/capability items, and compression (all inputs equal). One `craftRewardMaxExtraOutputs` cap (default 1) covers all eligible perks together per craft, honoring per-perk roles (Assembly Line, Mass Production, Alloy Master, Master Woodworker, Medieval Architecture).
- **Master Tinkerer's restore now applies at result creation**, before Tinker's Touch stamping and before shift-click copies the result, so the restored durability is visible and does not regress on shift-click.

**Salvage redesigned:**
- **Block-break salvage (Resource Efficiency, Salvage Expert breaking crafting blocks) has been removed.** Both perks now operate at the grindstone via `GrindstoneEvent.OnPlaceItem`, consuming the target once and returning materials subject to the cost cap and a datapack allowlist (`data/<ns>/runicskills/recycling/*.json`). Recipes are no longer inferred from the recipe manager.
- **Disassembler and Salvage Master move to item-destroy triggers** (on-break or on-empty), reading the recycling allowlist to determine what materials return. An item breaking now has a stated chance to recover its materials, rather than trying to salvage "on demand" when a block is broken.
- **Recycling rules are datapack-driven:** each file under `data/<ns>/runicskills/recycling/*.json` (keyed by item id) names an input item count, output items+counts, a recovery cap, and an NBT-empty requirement. Unknown fields reject the rule (a misspelled field is caught, not silently skipped); rules naming absent items are skipped. On reload failure, last-good rules are retained. Shipped defaults cover crafting table, furnace, smoker, blast furnace, anvil (2 tiers), grindstone, and common vanilla tools.

**Lucky Charm:**
- Now applies once at effect application (via a `@ModifyVariable` on `LivingEntity.addEffect`), not at every observer update. Duration is reduced via NBT save/load to preserve hidden-effect chains and curative items. Infinite-duration effects are skipped.

**Auto Repair:**
- Durability credit now uses fractional accumulation: once per second, `repairRate / 100 * autoRepairPointsPerSecondAt100` raw points accrue to a budget. When a full point accrues, it repairs the next eligible slot via rotation, ensuring no slot is favoured and small percentages repair proportionally slower. Budget clears on logout, death, perk disable, or when no eligible item exists. Creative-mode breaks no longer pay Treasure Hunter.

**Treasure Hunter:**
- Payout only on confirmed block removal (posting a new `BlockBreakCommittedEvent` after `ServerPlayerGameMode.removeBlock` succeeds and `canHarvestBlock` passes). Cancellations from LOWEST-priority listeners yield zero payout.

**Equipment roles:**
- New `StackLockProvider` interface and `EquipmentProfileService` utility class for behaviour-neutral stack-aware classification and repair provision. Vanilla rules (TieredItem/ShearsItem + tags) are preserved in `VanillaEquipmentAdapter`. Tinkers' integration hooks in S2 without changing vanilla item behaviour.

### Build and Tinkers' foundation

- **Gradle:** optional compile-only dependencies for Tinkers' Construct and Mantle pinned to stable 3.11.2.166 and 1.11.97. Runtime classpath controlled by `-PtinkersProfile=stable|beta` property (default: profile disabled, M0 baseline). New `checkSidedImports` rule forbids `slimeknights.` imports outside `integration/tconstruct/**`, `mixin/tconstruct/**`, `client/integration/tconstruct/**`, and gametest directories.
- **Tinkers' hook manifest:** all thirteen hook seams from the spec are resolved in `docs/TCONSTRUCT_HOOKS.md` and `docs/tconstruct/compat-manifest.json` (machine-readable). Mixin targets, SHA-256 hashes, and version detection are confirmed from the real 3.11.2.166 jar. No Tinkers' mixins are implemented yet (S2+ work).

### Tinkers' Construct foundation

- **Version support:** Tinkers' Construct 1.20.1-3.11.2.166 and Mantle 1.11.97 are the minimum and compiled-against versions. Tinkers' 3.12 is recognised but runs in conservative mode (classification and repair work; wear avoidance and workmanship are not mixed in). `TConstructProfile.detect()` reads the version once at startup from Forge's mod container.
- **Conservative mode:** When Tinkers' is absent, on an unrecognised version, or when `enableTConstructIntegration` is off, classification and repair routing still work (ordinary API calls against stable signatures); native wear reduction and workmanship stamping are skipped (no mixin is applied). A player on 3.12 has functional durability perks without wear avoidance; a future 2.0.8 will compile against 3.12.
- **Profile detection:** The major and minor version decide the profile; patch versions do not differ. The profile gates mixin application during class transformation and cannot change without a restart.
- **Equipment classification:** Native tools (items in `tconstruct:modifiable`) are recognised and roles (TOOL, DIGGER, MELEE_WEAPON, RANGED_WEAPON, ARMOR, SHIELD) are read from Tinkers' own tags, so modpack tools are automatically classified.
- **Wear avoidance (S2):** A new mixin on `ToolDamageUtil.damage` redirects the `directDamage` call, applying the combined wear probability (perks: Lucky Break, Precision Tools, Unbreakable, Unbreaking Mastery, Gadgeteer, Lock Expert; capped at 90%) only when the player is performing an ordinary action (confirmed block break or melee swing). Unidentified origins get native behaviour.
- **Repair factor:** Native repairs evaluate the tool's own repair factor (composed from modifiers via `ModifierHooks.REPAIR_FACTOR`) before calling `ToolDamageUtil.repair`, respecting modifiers that forbid or reduce repair.
- **Workmanship modifier (`runicskills:workmanship`):** Stores Tool Smith / Weapon Smith / Tinker's Touch bonuses in namespaced persistent data, reads and applies only the durability bonus as a `TOOL_STATS.DURABILITY` percentage. Lazy migration of old root-tag stamps (first read/write moves the value, adds the modifier, rebuilds once). Idempotent by construction (a pure function of the stamped percentage); stamps keep the maximum of old and new values.
- **Keystone modifier (`runicskills:keystone`):** Registered with a VOLATILE_DATA hook adding one UPGRADE slot (KeystoneModifier.java:40-54); the modifier id is a save-visible identity, so registering it in 2.0.7 allows tools stamped now to load correctly in future releases.
- **Stack-aware requirements (material-tier locks, off by default):** `enableTConstructLockItems` (default false) gates automatic material-tier skill requirements derived from a tool's highest material tier. Precedence: explicit pack rule > existing item-id lock > automatic profile > allowed. Unknown materials do not crash and are reported as "undetermined" in inspection. Levels scale from stock cap of 32 to the server's `skillMaxLevel`.
- **Diagnostics:** `tconstructCompatibilityDiagnostics` (default on) logs the capability status at startup and reports it via `/skills tinkers compat` (stage S3). Each of ten capabilities (CLASSIFICATION, REPAIR, WEAR_AVOIDANCE, WORKMANSHIP, STACK_REQUIREMENTS, STATION_TRANSACTIONS, HARVEST_AOE, PROJECTILES, WORKSHOP, KEYSTONE) reports SUPPORTED, VERSION_UNVERIFIED, UPSTREAM_INCOMPATIBLE, HOOK_UNAVAILABLE, DISABLED_BY_CONFIG, or ABSENT with a reason.
- **GameTests:** `NativeWearGameTest`, `NativeRepairGameTest`, `WorkmanshipGameTest`, `StackRequirementGameTest`, `CompatibilityStatusGameTest`.

### Testing

- New GameTests: `CraftRewardPolicyGameTest`, `CraftResultTransformGameTest`, `RecyclingGameTest`, `LuckyCharmGameTest`, `AutoRepairBudgetGameTest`, `TreasureHunterCommitGameTest`. Extended `DurabilityPerksGameTest` with assertions that `EquipmentProfileService` classifies vanilla items identically to prior rules.

### Tinkers' Construct station, harvesting and projectiles (S3a)

**Station operations:**
- Native Tinker Station takes are classified by recipe type (assemble, repair, part swap, modify) and paid via the same reward policy as vanilla crafts, never twice.
- The delivered result is transformed once (Master Tinkerer restore + Tinker's Touch stamp) in `LazyResultContainer` at copy time, applying to both click and shift-click paths.
- Skill-lock checks apply at `Slot.mayPickup` before any take via `ForeignResultSlots` registration, the same seam that checks a crafting table.
- Per-player quotes (not shared) include fingerprints of inputs and base result, allowing the server to detect if the setup changed between quote and take via monotonically incrementing revision tokens.

**Harvesting:**
- Each block of a native area harvest (hammers, excavators) opens its own action frame (NATIVE_AOE_CHILD) sharing the swing's root action id with all siblings.
- Each child block that actually breaks posts `BlockBreakCommittedEvent`, published from `ToolHarvestLogic.breakBlock` after loot drops.
- Protection checks (claim mods, protection plugins) run natively and refuse before the seam, so Runic never attempts to reward a refused break.
- One root proc per swing — perks claiming "once per action" use the shared root id.

**Projectiles:**
- Native bow, crossbow, and launcher releases open a RANGED action frame for the duration of the release method. All projectiles spawned inside take the same root action id.
- As each projectile spawns via `EntityJoinLevelEvent`, its launch facts are recorded to persistent data: owner UUID, root action id, launcher item id, and hand. Bounded to 16 claims and 2 KiB per projectile; over-budget writes are refused entirely (no partial snapshots).
- Genuine returns (thrown tools flying back with physics disabled) are detected at `ThrownTool.tryPickup`, distinct from pickups of items lying on the ground or put there by commands (which never reach the seam).

**Mixins:** `MixTinkerStationBlockEntity`, `MixLazyResultContainer`, `MixToolHarvestLogic`, `MixModifiableBowItem`, `MixModifiableCrossbowItem`, `MixThrownTool`.

### Tinkers' workshop, station panel, commands and networking (S3b)

**Workshop focus:**
- A player standing at a smeltery, foundry, melter, or alloyer may focus it to accelerate both melting and casting. Focus is claimed via a button in the native station panel or via `/skills tinkers workshop focus` at the controller they are facing. Casting tables and basins within eight blocks of the controller may be associated with the focus.
- A focus lasts `tconstructWorkshopFocusSeconds` (default 60 seconds) before expiring, and is immediately dropped on logout, dimension change, or walking past `tconstructWorkshopFocusRadius` (default 16 blocks).
- The server holds at most `tconstructMaxFocusedWorkshops` (default 32) active focuses; revalidation (distance, dimension, controller) happens at most once per second.
- A focus issued a new revision token on each change, so replayed requests (L07's completed action token) are stale by definition and refused.

**Melting and casting bonus:**
- A focused workshop melts and casts faster. Smelter and Overclock perks feed the melting speed; Overclock feeds the casting speed. The combined bonus is capped at `tconstructWorkshopBonusCap` (default 0.25, or 25%).
- Bonuses below one unit are carried as fractional debt between ticks, so modest bonuses are not lost to truncation.
- The completing tick (the native one that finishes a melt or cast) is always native code, so recipes, fuel, and outputs are never mutated by bonus logic.

**Station panel:**
- A small panel beside native Tinker Station, Melter, Alloyer, and Crafting Station screens shows the player's would-get result (after Runic transforms), their focus status, and a keyboard-accessible Focus button.
- The panel recognises native screens by class name; upstream renames leave it inert rather than breaking.
- Placement avoids the native modifier, repair and information tabs, JEI controls, and add-on extensions.

**Commands:**
- `/skills tinkers inspect [<player>]` — lists how the held item is classified and what it requires.
- `/skills tinkers workshop focus` — claims the controller the player is facing.
- `/skills tinkers workshop release` — drops the caller's own focus.
- `/skills tinkers compat` — shows compatibility status for all Tinkers' capabilities (CLASSIFICATION, REPAIR, WEAR_AVOIDANCE, WORKMANSHIP, STACK_REQUIREMENTS, STATION_TRANSACTIONS, HARVEST_AOE, PROJECTILES, WORKSHOP).
- **Permission change (2.0.7):** The `/skills` root's operator gate moved to the `player` argument, allowing `/skills tinkers inspect` and `/skills tinkers workshop` to run without OP while `/skills <other player> <skill> <level>` still requires OP level 2. Nothing became more permissive.

**Networking:**
- Protocol 12 adds three packets: `WorkshopFocusSP` (server-bound, carries focus request), `WorkshopStatusCP` (client-bound, sent at most twice per second with focus status), and `StationQuoteCP` (client-bound, sent when station inputs or result change, with a per-player preview).
- Validation is strict: sender is a real player, rate limits apply, container id matches, revision token matches current, distance is checked before chunk-load checks, and chunk-loaded state is verified.

**Mixins:** `MixMeltingModule` (AT HEAD on speed argument; `serverTick` is private and injected by name), `MixCastingBlockEntity` (AT HEAD on cooling).

### Tinkers' Construct perks (S4a)

**Fifteen new perks, single-rank each, levels scaled by skill cap (§10.2), all dormant when Tinkers' is absent and gated on `enableTConstructPerks` and their required capability:**

- **Wear avoidance (§5.2, one shared cap `tconstructMaxAvoidance`):**
  - **Repair Memory** (Tinkering 8): After paying for station repair, durability ignored for X uses (up to Y, default 16 uses / 120 seconds). Contributed percentage: `tcRepairMemoryPercent` (default 10%). One charge per root action; charges clear on tool swap, logout, or expiry.
  - **Slime Steward** (Endurance 16): Tool with spent overslime shield wears slower. Contributed percentage: `tcSlimeStewardPercent` (default 5%). Reads native shield, never writes it; non-invasive.

- **Melee and mining (three shared caps: `tconstructNewDamageBonusCap`, `tconstructNewMiningBonusCap`, `tconstructNewActionSpeedBonusCap`):**
  - **Tempered Edge** (Strength 12): Fully wound-up melee strike bonus +`tcTemperedEdgePercent`% (default 6%), once per `tcTemperedEdgeCooldownTicks` (default 60 ticks). Bonus joins `tconstructNewDamageBonusCap`.
  - **Counterweight** (Dexterity 12): Holding broad native weapon, swing speed +`tcCounterweightPercent`% (default 5%). Bonus joins `tconstructNewActionSpeedBonusCap`.
  - **Precision Footing** (Endurance 12): Mining with correct tool, grounded and not sprinting, speed +`tcPrecisionFootingPercent`% (default 8%). Bonus joins `tconstructNewMiningBonusCap`.
  - **Adaptive Grip** (Tinkering 24): Switch between mining and melee with same hybrid tool, next action +`tcAdaptiveGripPercent`% (default 8%) for `tcAdaptiveGripWindowSeconds` seconds (default 4). Consumed once per committed action, not per role. Bonus joins either cap depending on the action committed. Requires `tcAdaptiveGripSwitchSeconds` (default 8) between mode changes.

- **Ranged (no shared cap; `PROJECTILES` capability):**
  - **Measured Draw** (Dexterity 16): Fully charged native bow or fired crossbow, inaccuracy reduced to `(1 - tcMeasuredDrawPercent/100)` of original (default 10% reduction = 0.90x multiplier). Applied at release before projectile velocity is set.
  - **Returning Hand** (Dexterity 20): After thrown tool returns natively, next throw within `tcReturningHandSeconds` seconds (default 8) draws `tcReturningHandPercent`% faster (default 10%), once per `tcReturningHandCooldownTicks` (default 100 ticks). Bonus joins `tconstructNewActionSpeedBonusCap`.

- **Armor and workshop (attribute and facility perks):**
  - **Plate Discipline** (Constitution 16): Wearing 3+ Tinkers' armor pieces, +`tcPlateDisciplineAmount` knockback resistance (default 0.05 per piece state). Applied as a transient attribute modifier, not permanent.
  - **Ember Guard** (Constitution 20): Fire damage while focused on a heated workshop (fuel present, temperature > 0), reduction -`tcEmberGuardPercent`% (default 5%). Bonus joins `tconstructNewDamageReductionCap`.
  - **Cast Keeper** (Tinkering 4): Completing a cast at focused workshop, `tcCastKeeperPercent`% chance (default 15%) to return the consumed disposable cast.
  - **Thermal Rhythm** (Tinkering 8): Melting at focused workshop, +`tcThermalRhythmPercent`% progress (default 10%), never produces extra metal or fuel. Bonus joins `tconstructWorkshopBonusCap`.
  - **Workshop Cadence** (Tinkering 24): Three casts (configurable `tcWorkshopCadenceCasts`, default 3) of the same recipe under focus within a window (`tcWorkshopCadenceWindowSeconds`, default 60), then +`tcWorkshopCadencePercent`% cooling speed (default 10%) for `tcWorkshopCadenceSeconds` seconds (default 30), once per `tcWorkshopCadenceCooldownTicks` (default 200 ticks). Bonus joins `tconstructWorkshopBonusCap`.

- **Repair bonuses (shared cap `tconstructRepairBonusCap`, default 0.50):**
  - **Material Harmony** (Tinkering 12): Paid repair on a tool built from 3+ distinct materials, +`tcMaterialHarmonyPercent`% extra durability restored (default 5%), capped by `tconstructRepairBonusCap`. Reads material variant ids, counts each distinct material once.
  - **Field Service** (Tinkering 20): Repair kit used at crafting table, +`tcFieldServicePercent`% extra durability restored (default 10%), capped by `tconstructRepairBonusCap`. Station repairs are Repair Expert's (game design, not technical limitation).

**Shared caps (all inclusive sums, applied once per effect):**
- `tconstructNewDamageBonusCap` (default 0.30) — melee damage bonus ceiling
- `tconstructNewMiningBonusCap` (default 0.25) — mining speed bonus ceiling
- `tconstructNewActionSpeedBonusCap` (default 0.20) — action speed bonus ceiling (attack speed, thrown-tool draw speed)
- `tconstructNewDamageReductionCap` (default 0.25) — incoming damage reduction ceiling
- `tconstructRepairBonusCap` (default 0.50) — repair bonus ceiling (Material Harmony + Field Service + vanilla Repair Expert)
- `tconstructMaxAvoidance` (default 0.90) — wear avoidance ceiling (Repair Memory + Slime Steward + six vanilla wear perks)
- `tconstructWorkshopBonusCap` (default 0.25) — melting and casting speed bonus ceiling (Thermal Rhythm + Workshop Cadence)

**Level scaling:**
All base levels are scaled from the stock cap 32 to `skillMaxLevel` using: `max(1, min(cap, ceil(baseLevel * cap / 32)))`. So a level-32 perk on cap-64 becomes level 64; on cap-16 it becomes level 16.

**Perk-budget fix:**
Unresolvable saved perk ids (from removed mods) no longer count against the budget, so a player with a dormant `tc_*` perk on their profile when Tinkers' is absent is not locked out of other perks. See `RegistryPerks.countEnabledPerks(SkillCapability)` and `PerkBudgetDormancyGameTest`.

**Mixin:**
- `MixThrowingModule` (S4a): calls `TConstructPerkHandler.returningHandCharge()` when a native thrown tool is launched, so returning-hand tracking can be updated; string target, `remap = false`, applied only when `enableTConstructPerks` and PROJECTILES capability supported (S4b adds the return detection).

**Keystone Tinker (tc_keystone_tinker) (S4 completion):**
Fits a permanent upgrade slot on a native tool at the Tinker Station for one netherite ingot and one amethyst shard. The slot is granted by the `runicskills:keystone` modifier's VOLATILE_DATA hook; one per tool, authoritative at `Slot.mayPickup` to ensure ineligible smiths and FakePlayer never consume materials. Permanence: no removal recipe ships, and the slot survives turning the service off with `enableTConstructPerks`. Turning the whole integration off with `enableTConstructIntegration` unregisters the modifier, so the slot it grants is not applied until the integration is enabled again. Eligible tools are those in `#tconstruct:modifiable/bonus_slots` (datapack-editable via `runicskills:keystone_eligible` tag delegation). Six GameTests assert eligible take with click and shift-click, ineligible refusal with both paths, FakePlayer rejection, double-keystone refusal, and permanence after disable.

**GameTests:**
- `TcCorePerksGameTest` — 16 test methods covering enablement, inactivity, dormancy, and boundary conditions (e.g., Repair Memory one charge per action, Tempered Edge melee-only, Adaptive Grip role-switch-only, Plate Discipline 3+ pieces); some perks have multiple tests (Repair Memory, Tempered Edge) and Material Harmony, Field Service share one.
- `PerkBudgetDormancyGameTest` (base suite, always runs) — ensures dormant perk ids do not count against the budget even in M0 where Tinkers' is absent.

### Tinkers' Construct Powers (Artifice) (S4b)

**Twelve new Powers, all FULL status, school `runicskills:tinkering` (Artifice), gated on `enableTConstructPowers` and their required capability seam:**

**Marks (4, tier cost 1 PP):**
- **First Heat** (tc_first_heat, 100t cooldown): Three primary hits with native weapon in sequence window prepare the fourth for melee damage. Triggers on the fourth hit, joins the melee damage cap.
- **Plumb Line** (tc_plumb_line, 120t): Three committed mining actions with native tool on ground in sequence window prepare mining speed. Joins the mining speed cap.
- **Quench** (tc_quench, 600t): Substantial paid repair grants fire damage reduction for a duration, minimum restoration threshold. Joins the incoming reduction cap.
- **Working Memory** (tc_working_memory, 600t): Paid part change prepares repair restoration on the next paid repair of that tool within a window. Joins station rewards.

**Seals (4, tier cost 2 PP):**
- **Hammer and Tongs** (tc_hammer_and_tongs, 200t): Shield block stopping sufficient damage prepares the next melee hit for damage bonus within window. Joins the melee cap.
- **Temper Reserve** (tc_temper_reserve, 1200t): Substantial paid repair grants that tool wear avoidance for duration. Joins the wear avoidance cap.
- **Resonant Return** (tc_resonant_return, 300t): After thrown tool returns, next throw within window carries first-hit damage bonus. Joins the projectile damage cap.
- **Workshop Aegis** (tc_workshop_aegis, 400t): Completing an attributed cast grants damage reduction while in workshop. Joins the incoming reduction cap.

**Crowns (4, tier cost 3 PP):**
- **The Great Work** (tc_great_work, 3600t): One assembly, one paid repair and one manual cast within sequence window trigger Inspired: mining speed and wear avoidance for duration. Joins both caps.
- **Last Temper** (tc_last_temper, 3600t): Lethal ordinary wear on usable native Tinkers' tool leaves it on exactly 1 durability. Does not compose into a cap; per-player, one per cooldown. Tested separately as a wear clamp (D08 spec).
- **Heart of the Foundry** (tc_foundry_heart, 6000t): N melting operations from personal insertions prepare melting/cooling progress bonus for duration. Joins workshop acceleration cap.
- **Many Hands, One Forge** (tc_many_hands, 3600t): You and ally both working same focused workshop within window grant every contributor repair restoration for duration. Joins the repair bonus cap.

**Eligibility:** Reachable at configured governing skill threshold. Unequippable with `MISSING_CAPABILITY` reason when Tinkers' absent, the required capability unsupported, or `enableTConstructPowers` off. Eligibility rechecked on every proc; saves retain ids so reinstalling Tinkers' later restores them.

**Cooldown persistence:** Cooldown debt survives logout (§15.1). Serialized as remaining ticks into `runicskills:tc_state` (schema 1, 12-entry map bound, per `PowerCooldownDebt`), written at the moment a cooldown starts (not save time), read back into runtime map at login never shortened by session-local cooldown that started first. Only the twelve Artifice ids persisted; addon keys cannot grow player NBT.

**Presentation:** School `runicskills:tinkering`, primary colour 0xB86E2E (tan-brown) + glow 0xF0DFA8 (sand), motion RISING. Icons are checked-in assets regenerated by manually running `python tools/icongen/powers.py`; collision probe walks `sorted(power_ids)` parsed from RegistryPowers.java across all schools, so three Powers share regenerated icons at positions where rune slots differ (still distinct per Power). The build only verifies coverage via `PowerIconCoverageTest`.

**GameTests:**
- `TcArtificePowersGameTest` — one method per Power (C09 spec: correct behaviour when equipped, nothing when not equipped, cooldown gates second firing, effect magnitude stays within the seam cap). Each drives the real seam except Last Temper.
- `LastTemperGameTest` — covers D08 spec separately (lethal loss leaves 1 durability, cooldown spent, second loss inside cooldown not saved, survivable loss untouched and free).
- `CooldownPersistenceGameTest` — suite in base package (L01 spec: cooldown round-trip survives save/load, only Artifice ids persisted).

### Tinkers' Construct add-on integrations (S5)

**Seven new perks from optional add-on layers, each gated on the add-on's `enable…Integration` flag and its required capability seam. Four unavailable companions (Botania, Ars Nouveau, Create, Malum) preclude live behavior test execution but dormancy is verified in every profile.**

**Four from TCIntegrations (requires Tinkers' Construct + TCIntegrations, plus companion mods for each effect):**
- **Mana Polisher** (tc_mana_polisher, Tinkering 12): Botania-backed tool repair, mana cost −`tcManaPolisherPercent`% (default 10%), min 1. Capability: `ADDON_BOTANIA_REPAIR_CHARGE`. Mixin gate: `MixManaModifier` (`require = 0`, optional seam).
- **Source Tempering** (tc_source_tempering, Magic 12): Ars Nouveau armour repair, next spell +`tcSourceTemperingPercent`% damage (default 5%) within `tcSourceTemperingWindowSeconds`s (default 8). Capability: `ADDON_ARS_ARMOR_REPAIR`. Mixin gate: `MixArsNouveauBaseModifier` (`require = 0`, optional seam).
- **Clockwork Alternation** (tc_clockwork_alternation, Tinkering 12): Create Mechanical Arm offhand attack, next tool use avoids `tcClockworkAlternationPercent`% durability (default 10%) within window (default 5s). Capability: `ADDON_OFFHAND_MELEE`. Mixin gate: `MixToolAttackUtil` (required; no companion mod check in mixin, only in registry).
- **Soulsteel Resolve** (tc_soulsteel_resolve, Constitution 16): Malum soul-stained equipment, primary hit grants knockback resistance +`tcSoulsteelResolveAmount` (default 0.06) for `tcSoulsteelResolveSeconds`s (default 4). Capability: `ADDON_SOUL_STAINED`. Mixin gate: `MixToolAttackUtil`.

**One from Tinkers' Levelling Addon (requires add-on only):**
- **Seasoned Hands** (tc_seasoned_hands, Tinkering 12): Tool experience award ×(1 + `tcSeasonedHandsPercent`/100, default 10%). Fractional remainder carries per player per tool item; no scaling past the add-on's cap. Capability: `ADDON_TOOL_LEVELLING`. Mixin gate: `MixToolLevellingUtil` (required).

**One from Tinkers' Delight (requires add-on + Farmer's Delight):**
- **Banquet of Cinders** (tc_banquet_of_cinders, Wisdom 12): Primary melee damage +`tcBanquetOfCindersPercent`% (default 3%) only while Nourishment effect active; summed under `tconstructNewDamageBonusCap`. Capability: `ADDON_CULINARY_EFFECT`. No mixin gate (reads `ModEffects.NOURISHMENT`).

**One from Tinkers' Advanced (requires add-on + EtSTLib library):**
- **Charged Craft** (tc_charged_craft, Tinkering 12): FE cost −`tcChargedCraftPercent`% (default 10%), min 1 FE, for identified tool operations only (machines and cables pay full price). Capability: `ADDON_TOOL_ENERGY`. Mixin gate: `MixToolEnergyUtil` (required). Note: Tinkers' Advanced beta.13 (main project) cannot boot dedicated server (upstream unqualified EventBusSubscriber); test environment uses split Core beta.5.

**Reserved (unregistered, no artifact available):**
- **Medallion Concord** (tc_medallion_concord, Wisdom 16, Tinkers' Ingenuity): No public 1.20.1 artifact could be resolved from any maven; perk id retained but unregistered. Capability: `ADDON_MEDALLION` reports `UPSTREAM_UNAVAILABLE` so the absence is explained rather than mysterious.

**Adapter class architecture:** Each add-on has its own adapter class in `integration/tconstruct/addons/`, loaded reflectively by `TcAddonRegistry` only after presence check. If the adapter load fails, the perk stays dormant with a logged reason. Adapter `install()` methods register mixin hooks (e.g., `MeleeDamageContributor`), read upstream APIs, and verify seam shapes reflectively before committing to injection points.

**Mixin plugin gate:** `RunicSkillsMixinPlugin.applyAddon(simpleName, addonModId)` checks three conditions in order: Tinkers' present, version supported, integration enabled; then the add-on's own mod id. Result recorded so `TConstructCompatibilityStatus.describe()` reports why a mixin did or did not apply.

**Capability diagnostic:** Seven capabilities added to `TConstructCompatibilityStatus.Capability` enum. Each is set by `TcAddonRegistry.describe()` based on: adapter installed and running, companion mods present (if required), seam shape verified (optional mixins), and mixin applied. Possible statuses: `SUPPORTED`, `ABSENT`, `UPSTREAM_INCOMPATIBLE`, `HOOK_UNAVAILABLE`, `DISABLED_BY_CONFIG`, `UPSTREAM_UNAVAILABLE`.

**Temporary state:** Four perks (Clockwork Alternation, Seasoned Hands carry, Source Tempering, Soulsteel Resolve) hold per-player server memory in `TcAddonState` (sibling to `TConstructPerkState`). Clears on logout, death, respec, dimension change, server stop, and perk disable. State never travels with items; no benefit survives a relog without continuous session.

**Config expansion:** Four `enable…Integration` flags (enableTcIntegrationsIntegration, enableTinkersLevellingIntegration, enableTinkersDelightIntegration, enableTinkersAdvancedIntegration) plus 13 tuning fields per add-on (cooldown ticks, window seconds, percent/amount values). Levels scale per-perk by skill cap (formula in S4a section).

**GameTests (§18.3 C08 spec: active, inactive, dormant, boundary):**
- `TcAddonAbsenceGameTest.addonPerksExistOnlyWithTheirAddon()` — runs every profile, asserts registry presence exactly matches add-on presence.
- `TcAddonAbsenceGameTest.addonCapabilitiesNameWhatIsMissing()` — capabilities report `ABSENT` when missing companion, no false `SUPPORTED`.
- `TcAddonAbsenceGameTest.medallionConcordIsReservedAndUnregistered()` — id never registered, capability always `UPSTREAM_UNAVAILABLE`.
- `TcAddonPerksGameTest.seasonedHandsScalesOneAward()`, `seasonedHandsIgnoresCommandAndNegativeAwards()`, `banquetPaysOnlyWhileNourished()` — live behavior on M4/M6 profiles.
- `LevellingCoexistenceGameTest` — four methods asserting player XP and tool XP never mix, carry never travels, cap respected, perk off/on produces only intended difference.
- `TcChargedCraftGameTest.chargedCraftDiscountsWithAPositiveMinimum()` — live behavior on M5/M6 profiles (if Advanced can boot).

**Profiles:**
- **M0 (absent):** No add-on perks registered.
- **M1 (stable 3.11.2.166):** No add-ons; all seven perks dormant, capabilities `ABSENT`.
- **M3 (TCIntegrations only):** Four perks registered, companions absent so capabilities `ABSENT`.
- **M4 (Levelling + Delight):** Seasoned Hands and Banquet tests live; Levelling coexistence tests live.
- **M5 (Advanced):** Charged Craft test live (if server boots).
- **M6 (all add-ons):** All live tests combined (minus companion-dependent seams).

See [`docs/TCONSTRUCT_TEST_MATRIX.md`](docs/TCONSTRUCT_TEST_MATRIX.md) for exact artifact versions, SHA-256 hashes, gametest counts, and run commands per profile.

### Pack rules, scripting and migration (S6)

**Pack rules (datapack-authored, off by default in the sense that no default rule ships):**
- New `runicskills/tconstruct_rules` datapack folder (`data/<ns>/runicskills/tconstruct_rules/*.json`), parsed by `TConstructRulesLoader` into an immutable, revisioned `PackRuleIndex`. A pack may state a `use_requirement` (skill levels a native tool's definition/materials/role/tier/action must meet) or a `craft_reward_policy` (whether a station result may be paid a bonus copy). Precedence is pack rule > existing item-id lock > the automatic material-tier profile (still gated by `enableTConstructLockItems`); a `craft_reward_policy` allow can never lift the mandatory bonus-copy exclusions, only a refusal is honoured. Unknown fields refuse the file by name; a duplicate id or an equal-priority disagreement at lookup time produces no verdict rather than picking by filesystem order; any unreadable file in a reload refuses the whole reload and keeps the last-good ruleset — except when there is no last-good ruleset yet, in which case the files that did parse are installed and the failure is only reported. See [`docs/TCONSTRUCT_PACK_RULES.md`](docs/TCONSTRUCT_PACK_RULES.md).

**KubeJS tinkering events:**
- Three new server-only events observing native Tinker Station operations: `tinkerOperationCheck` (cancellable pre-commit gate; a throwing script denies), `tinkerOperationCompleted` (read-only, post-commit), and `tinkerToolLevelChanged` (read-only, posted on a real Tinkers' Levelling Addon transition). A denial from `tinkerOperationCheck` stops only the Runic payout, repair top-up, or Keystone service; the native Tinkers' operation is never cancelled from it. See [`docs/KUBEJS.md`](docs/KUBEJS.md#tinkers-construct-tinkering-events).

**Advancement triggers:**
- Three new criteria for quest packs, registered whether or not Tinkers' Construct is installed: `runicskills:tinker_assembly`, `runicskills:tinker_paid_repair`, and `runicskills:great_work`. Fired only from the committed, once-per-take points inside the station bridge and the Great Work Power completion, never from a preview or quote. Documented in [`docs/API_EVENTS.md`](docs/API_EVENTS.md#advancement-criteria-quest-pack-integration).

**GameTests:** `RulesReloadGameTest` (five methods covering a valid reload, an unknown field, a broken reload leaving the last-good ruleset, an equal-priority conflict, and a duplicate id), `DormantContentGameTest` (three methods covering saved `tc_` selections surviving a load/save, a dormant perk id costing no budget, and an unavailable Power being neither active nor re-equippable), and `KubeJsTinkerEventsGameTest` (three methods covering the hook contract, a throwing script, and — where a live KubeJS server-scripts environment is available — a real script denying a Keystone service without affecting other operations).

### Fixed

**Capability registration.** `RegisterCapabilitiesEvent` is an `IModBusEvent`, posted only to the MOD bus, but the listener that called `event.register(SkillCapability.class)` lived on `PlayerLifecycleHandler`, a FORGE-bus `@Mod.EventBusSubscriber`. It never fired, so `RegistryCapabilities.SKILL` was an unregistered `Capability` in every shipped build — a latent defect predating 2.0.7, not introduced by it. It went unnoticed because `LazySkillCapability` hands the capability out itself and nothing on the hot path calls `Capability#isRegistered()`. The listener now lives on `RegistryCapabilities`, a MOD-bus `@Mod.EventBusSubscriber` where the capability is declared; `PlayerLifecycleHandler`'s other FORGE-bus listeners are unchanged.

**Salvage perk descriptions.** `resource_efficiency.description` and `salvage_expert.description` still described breaking a crafting or crafted block, though both perks now add a recovery chance at a grindstone (`WorkshopPerkHandler.onGrindstoneChange`). `salvage_master.description` said salvaging yielded more materials, though it adds to the recovery chance rolled when an item breaks in the inventory (`WorkshopPerkHandler.onItemDestroyed`) — the yield wording belongs to Salvage Luck, not Salvage Master. All three lang strings are corrected; see [`docs/RECYCLING_RULES.md`](docs/RECYCLING_RULES.md) for the mechanism.

**Tinkers' mixins crashed the released 2.0.7 jar in a Tinkers' pack.** `@Mixin(targets = ..., remap = false)` makes every member reference in a Tinkers'-targeting mixin literal. `MixModifiableBowItem`, `MixThrownTool`, and `MixLazyResultContainer` hook `releaseUsing`, `tryPickup`, `getItem`, `removeItem`, and `removeItemNoUpdate` — vanilla-declared methods that ship SRG-obfuscated (`m_5551_`, `m_142470_`, `m_8020_`, `m_7407_`, `m_8016_`) inside the Tinkers' jar. Dev and GameTests run Mojang-mapped, so the literal names resolved there and the 200-test Tinkers' suite never caught it; a real pack does not, and Mixin treats a failed injector as fatal for the whole mixin config, so the released jar crashed on load. The three affected mixins now declare `remap = true` with descriptor-qualified selectors on the individual injectors; the class-level `remap = false` is unchanged, since class names are not obfuscated. (The nested `@At` in `MixModifiableBowItem` targeting `ModifierUtil.getInaccuracy` stays `remap = false`, because that member is Tinkers'-declared, not vanilla.)

**Arcane Reforging has been silently inactive for every player, in every shipped build.** The same class of defect was already present in `MixReforgingResultSlot`, which hooks Apotheosis's `ReforgingMenu.ReforgingResultSlot#onTake` — itself an override of vanilla `Slot#onTake`, and therefore SRG-renamed in production exactly like the Tinkers' hooks above. With `remap = false` and `require = 0`, the mixin matched in dev and matched nothing at all in production, with no crash and no log line to notice. Fixed the same way: the injector is now `remap = true` with the descriptor spelled out.

**Tinkers' mixins no longer take down the mixin config on a failed hook, and say so.** Every injector under `mixin/tconstruct/**` now declares `require = 0, expect = 1`: none of these hooks is load-bearing — each one only adds an effect, so its absence costs a perk, never correctness — and a hard crash in a large pack over one missing Tinkers' hook is the wrong failure mode. `TConstructHookLedger` records, from Mixin's own `postApply` callback, which hooks actually applied (as opposed to which ones were merely offered), so the silence a lenient `require = 0` would otherwise cause is made visible instead: a `TCONSTRUCT_COMPAT` line in the startup log, and `/skills tinkers compat`, now distinguish a hook that was offered and did not match (`HOOK_UNAVAILABLE`) from one that was never offered because Tinkers' is absent (`ABSENT`) or the integration is off (`DISABLED_BY_CONFIG`).

**New build checks catch this class of bug before a build ships.** `checkMixinRemapping` (wired into `check`) resolves every hooked member through the real class hierarchy of the target jars with ASM, classifies it by its declaring package, and fails the build if a `remap = false` mixin references a `net.minecraft.**`-declared member — or, by the mirror rule, if a `remap = true` mixin references a member that isn't vanilla-declared. It is what found the Arcane Reforging defect above. `verifyShippedRefmap` asserts the *shipped* jar carries the expected SRG refmap entries and the bundled MixinExtras, and that README names the jar it just inspected. New `tools/verify_against_pack.py` proves, without launching the game, that every member each Tinkers' mixin will look for at runtime exists in a real pack's obfuscated jars — see [`docs/PACK_VERIFICATION.md`](docs/PACK_VERIFICATION.md).

**Distribution defect: the plain jar never bundled MixinExtras, and Forge does not supply it.** Forge 1.20.1 47.x does not provide MixinExtras — confirmed absent from the launcher libraries and from the forge/fmlcore/fmlearlydisplay jars of the 47.4.22 runtime in a live pack — and seven mixins depend on MixinExtras annotations, three of them core (`MixItemStack`, `MixGrindstoneMenu`, `MixExperienceOrb`). The unclassified `runicskills-<version>.jar` was the un-bundled `jar` task output, so it worked only on packs where some unrelated mod happened to bundle MixinExtras itself. The `jar`/`jarJar` classifiers are swapped: the distributable `runicskills-<version>.jar` is now the `jarJar` bundle, carrying MixinExtras under `META-INF/jarjar/`; the un-bundled build is `runicskills-<version>-slim.jar` and is not for distribution.

### Release verification

- 468 unique perk ids registered in `RegistryPerks`, of which 23 are `tc_` (16 core + 7 add-on). The spec proposed 24; the 24th, `tc_medallion_concord`, is reserved and unregistered because Tinkers' Ingenuity has no 1.20.1 artifact.
- 87 `RegistryObject<Power>` declarations in `RegistryPowers` (75 pre-existing + 12 Artifice).
- 52 mixins: 5 client, 47 common, of which 15 target Tinkers' Construct (10 core + 5 add-on).
- GameTests: 116 pass with no profile, 200 with `-PtinkersProfile=stable`.
- `check_mod.py`: 0 errors, 1 warning — a false positive at `CustomNpcsIntegration.java:17`, where the only `net.minecraft.client.` text is a String constant fed to `Class.forName` in a reflective drift probe; no client type enters the constant pool.
- The packaged jar ships no third-party classes and no API stub classes (MixinExtras remains a declared jar-in-jar dependency under `META-INF/jarjar/`), with the version expanded into `META-INF/mods.toml`.

## [2.0.6] - 2026-09-04 — Inventory tabs: the built-in strip is the guaranteed fallback

No protocol, config schema, or save-data change; network protocol stays at 11. Dev Forge is 47.4.23; `forge_version_range` remains `[47,)`.

### Inventory tabs

**Fixed:**
- **Suppression is now evidence-based**, not presence-based. Before 2.0.6, Runic Skills disabled its own tab strip whenever Legendary Tabs, L2Tabs or CustomNPCs were merely installed, even if their registration failed or they had no tab strip on the current screen. Any API break, version mismatch or configuration that prevented the external tab from loading left the player with no Skills tab at all. Now:
  - **Legendary Tabs**: `LegendaryTabsIntegration.registerClientTab()` probes `sfiomn.legendarytabs.api.tabs_menu.TabBase` and only sets the active flag after `TabsMenu.register` succeeds. A Legendary Tabs 1.x/2.0 mismatch or API break is caught, logged once as WARN, and downgraded to the built-in strip instead of escaping `enqueueWork` and failing mod load.
  - **L2Tabs**: already probes before claiming registration (unchanged in 2.0.6).
  - **CustomNPCs**: split into `isNativeTabsPreferred()` (probe passed and `customNpcsNativeTabs` is on) and `isNativeTabsActive()` (that, and the tab is on the screen currently being drawn, reported per frame by the client integration). Screens where CustomNPCs has no strip to join now fall back to Runic Skills' own strip instead of nothing. — `integration/InventoryTabOwnership.java`.
- **CustomNPCs tab insertion no longer renumbers upstream's tabs before checking the insert will fit.** Pre-2.0.6 the renumber ran first and the insert second, so whenever the insert failed — the `addRenderableWidget` reflection not resolving, which latches and fails for the rest of the session — the renumber still ran on every frame of this per-frame pass, walking CustomNPCs' own tabs one slot right per frame until they left the screen. The order is now insert-first, renumber-second — `client/integration/CustomNpcsTabsClientIntegration.java:280–300`.
- **CustomNPCs: the full strip on the Skills screen waits for evidence of an upstream strip on another screen.** A CustomNPCs build or configuration that doesn't add a strip can no longer put the player with a CustomNPCs arrangement on the Skills screen and a separate Runic Skills arrangement on the inventory. The strip is only built once `upstreamStripSeen` is true — `client/integration/CustomNpcsTabsClientIntegration.java:94–104`.
- **AUTO anchor selection now picks the least-covered candidate when all collide.** When the inventory has many other mods' widgets, every anchor position overlaps. The old unconditional fallback to TOP_LEFT could hide the entire strip behind another mod's widgets; the new search picks the position with the smallest overlay instead — `client/gui/InventoryTabLayout.java:147–164`.
- **Shift-right-click on the inventory tab strip now resets the drag offset to (0, 0).** A strip nudged into a corner and no longer visible could only be recovered by editing the TOML; it is now one click away — `client/event/InventoryTabsScreenHandler.java:132–145`.
- **RunicSkillsScreen.onClose unconditionally clears the DrawTabs click latch.** Ownership can change between frames now (CustomNPCs reports per-screen); leaving the latch armed because an external strip owned the last frame is how a click that closed the Skills screen becomes a tab switch on the next one — `client/screen/RunicSkillsScreen.java:925–939`.

**Config comments:**
- `inventoryTabsEnabled` rewrites "the built-in strip is drawn so the tab is never missing entirely" (it always is now).
- `inventoryTabsOffsetY` and `inventoryTabsDragToMove` explain the Shift-drag and the new Shift-right-click reset.
- `customNpcsNativeTabs` explains the per-screen fallback.

**Testing:**
- New JUnit test: `InventoryTabLayoutTest.everythingBlockedPicksLeastCovered()` covers the least-covered anchor selection.

## [2.0.5] - 2026-09-03 — Stability, perk semantics, crafting authority & inventory tabs

No protocol, config schema, or save-data change; network protocol stays at 11. Client TOML gains `tabs` configuration group with safe defaults. Dev Forge is 47.4.23; `forge_version_range` remains `[47,)`.

### Confirmed fixes

- **Lucky Break** now prevents durability loss on tool-like items (TieredItem, shears, and items in the `runicskills:lucky_break_eligible` tag; `runicskills:lucky_break_ineligible` excludes) via `MixItemStack`, instead of passively repairing the held item — `common/durability/DurabilityPerkRules.java`, `mixin/MixItemStack.java`.
- **Mending Boost** now amplifies real Mending repair in `ExperienceOrb.repairPlayerItems` via the new `MixExperienceOrb` mixin without spending extra XP; it no longer repairs passively — `mixin/MixExperienceOrb.java`.
- Passive repair accumulator moved to `common/durability/PassiveRepairAccumulator.java`; Lucky Break and Mending Boost removed from it.
- **Crafting rewards are server-authoritative**: every craft handler starts from `ServerPlayer` and rejects `FakePlayer` explicitly (note `FakePlayer` extends `ServerPlayer`) — `PerkEffectsHandler.onCraft`, `CraftingEventHandler`, `FortunePerkHandler`, `LocksIntegration`, `OvergearedIntegration`, `MixStonecutterMenu`.
- **Bonus-output crafting perks** (Assembly Line, Mass Production, Alloy Master, Master Woodworker, Medieval Architecture) roll independently instead of summing into one saturating chance; new `common/crafting/CraftingExecutionGuard.java` re-entry guard.
- **Efficient Crafting** now really preserves consumed materials: `mixin/MixResultSlot.java` + `common/crafting/CraftingRefund.java`; remainders (buckets, bottles, damaged tools) never duplicated; modded `ResultSlot` subclasses skipped.
- **Master Researcher** uses `common/crafting/MasterResearcherRecipeIndex.java` (rebuilt on datapack reload, cleared on server stop) with a candidate budget instead of scanning up to 4096 recipes per craft; Inventor draws from the same index; per-recipe/ingredient `RuntimeException` isolation with `common/util/LogOnce.java`; no partial unlock state. **Master Artificer** isolates each `canEnchant` call and caches candidates per item. Phrase: "improved compatibility with modded recipe/ingredient implementations, including configurations using ModernFix".
- **Inventory tabs**: new layout engine `client/gui/InventoryTabLayout.java` with AUTO anchor selection avoiding the recipe book, the potion-effect panel and any region contributed via `client/gui/InventoryTabReservedRegions.java` or the new `api/client/InventoryTabLayoutEvent`; Shift-drag moves the strip and the offset persists in the client TOML (`inventoryTabsEnabled`, `inventoryTabsAnchor`, `inventoryTabsOffsetX/Y`, `inventoryTabsAvoidRecipeBook`, `inventoryTabsAvoidEffects`, `inventoryTabsDragToMove` in `handler/HandlerConfigClient.java`); tooltip/click/drag/close moved to Forge `ScreenEvent`s in `client/event/InventoryTabsScreenHandler.java` (which absorbed `InventoryTabsCloseHandler`); render/hover/tooltip/click share one set of rectangles; the strip routes around every visible widget another mod adds to the inventory screen outside the inventory panel (other mods' tab strips and side buttons; CustomNPCs is the known case), so no per-mod adapter is needed; Legendary Tabs / L2Tabs suppression unchanged; the 2.0.2 close/reset fix preserved. With CustomNPCs installed the Skills tab now lives inside CustomNPCs' own tab strip (Inventory, Skills, Factions, Quests) on the inventory, Faction and Quest screens and on the Skills screen, and Runic Skills draws no second strip and no second inventory icon; `customNpcsNativeTabs` (client TOML, default true) restores the separate strip when false; the integration compiles against a hand-written stub and probes the real classes at runtime, falling back to the separate strip if they differ.

### Perk semantics

- **Precision Tools** — durability-loss avoidance on tool-like items (`DurabilityPerkRules.isTool`, the `lucky_break_*` tags) with chance X/(100+X) so expected lifetime is exactly +X% (`common/durability/DurabilityMath.bonusDurabilityToAvoidance`, `mixin/MixItemStack`).
- **Tinker's Touch** — crafted damageable items are stamped (`common/util/ItemBonusTags`, `mixin/MixCraftingMenu` at `slotChangedCraftingGrid`) and `MixItemStack`'s `getMaxDamage` hook scales max durability; implemented at slot-change rather than `ItemCraftedEvent` because shift-click copies the result before the event fires.
- **Tool Smith / Weapon Smith** — anvil-repaired tools/weapons are stamped in `AnvilPerkHandler.onAnvilResult`; consumers are `PerkEffectsHandler.onBreakSpeed` (mining speed) and the new `registry/events/SmithingPerkHandler` (`ItemAttributeModifierEvent`, attack-damage modifier with UUID declared in `registry/RunicAttributeModifiers.Scope.ITEM`).
- **Runic Engineering** — X% chance (deterministic per input pair) that repairing a runic item (registry id contains "runic"/"rune") raises its lowest non-max enchantment by one level.
- **Heritage Builder** — optional MineColonies integration (`integration/MineColoniesIntegration`, `common/util/HeritageBuilderHook`, `mixin/MixPathingStuckHandler`) — colony buildings whose owner is online with the perk: raider block breaks cancelled X% of the time; X% of explosion-affected blocks spared (note: redundant under MineColonies' default `turnoffexplosionsincolonies` setting; matters when servers allow explosion damage). Compile-only dependency; nothing loads without MineColonies.
- **MixAnvilMenu** (`createResult` RETURN) hands the real computed anvil result to `AnvilPerkHandler`; state plainly that Enchantment Amplifier and Enchantment Stacking previously never fired on a vanilla anvil because Forge's `AnvilUpdateEvent` runs before vanilla computes the output (empty unless another mod fills it) and now do.
- Config percentages are baked into the item at craft/repair time (stamps use the max rule, never additive).
- Auto Repair is now the only passive-repair perk (`PassiveRepairAccumulator`).

### Hardening

Unified `common/combat/DamageContext.java` — every Runic-emitted secondary damage call carries an origin (Limit Breaker, Cleave, Bulwark reflect, Weapon Caster reflect, power echo, summon burst, channel splash, spell effects), standard outgoing modifiers apply only to primary hits, secondaries cannot spawn secondaries, hard depth ceiling of 4; the local `CLEAVING` set and `IN_REFLECT`/`IN_ECHO`/`IN_BURST`/`IN_SPLASH` guards were removed in its favour; every damage `event.setAmount` in the mod's event handlers and integrations — 72 sites across 23 files — now passes through `common/combat/DamageMath.safeAmount`, which keeps the original amount when a multiplier would produce NaN, infinite or negative damage; opt-in diagnostics `common/combat/CombatDiagnostics.java` enabled with `-Drunicskills.debug.combat=true` or DEBUG logging. Hardened recursive cross-perk secondary-damage interactions and added safeguards for large multi-skill builds.

### KubeJS

**Fixed:**

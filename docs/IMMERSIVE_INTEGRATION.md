# Immersive series integration (2.3.0)

Runic Skills integrates with the five Immersive mods — **Immersive Smithing, Tanning, Jewelry,
Enchanting and Apotheosis** — automatically when they are installed, one at a time, and optionally:
every mod has a live master switch, and nothing here is a hard dependency. This document is the guide
for players, server operators and pack authors, and the hook manifest for whoever maintains either
side. The compatibility work in the sibling repositories shipped as Immersive **1.1.0**; the seams
each feature needs are listed in §8, and a 1.0.0 sibling degrades to "seam unavailable", never to a
crash.

## 1. What changes when an Immersive mod is present

| Mod | Rewards | Gates | Perks | Power |
| --- | --- | --- | --- | --- |
| Smithing | quench experience (Runic-awarded, Immersive Smithing awards none); Tinker's Touch, Weapon Smith and Tool Smith on quenched gear | forge, anvil and grindstone (operating only); tongs and hammers by tier; recipes the smith could not use are not offered | True Temper, Keen Edge, Second Heat, Frugal Smith, Patient Grinder, Steady Hammer | Quenching Breath |
| Tanning | Tinker's Touch on stitched pieces; the bench's own experience follows the improved score | rack and leatherworker's bench; recipes the tanner could not use are not offered | Clean Flesh, Tight Stitch, Thrifty Cutter, Sure Hand | Tanner's Rhythm |
| Jewelry | Tinker's Touch on set pieces | lapidary wheel and jeweler's bench; jeweler's and fine pliers, diamond lap; finished jewelry by form, metal and stone; setting a piece the jeweler could not wear | Steady Setting, Flawless Prong, Gem Saver, Lapidary's Eye, Careful Facets | Lapidary Trance |
| Enchanting | Lapis Conservation, Elder Knowledge, Enchantment Insight and Tome of Knowledge on rituals (they were silently bypassed before) | offers by power band against Magic, shown locked in the preview | Attuned Hands (3 ranks), Steadfast Binding, Thrifty Ritual | Runebinder's Focus |
| Apotheosis | Runic Salvager on performed salvage (Immersive Apotheosis 1.1.0 routes it through the same method) | none new; Runic's Apotheosis gates already apply | Practiced Hands | — |

Two principles decided every row:

- **Gate the making, never the grade.** A Masterwork is the reward for skill. The stations refuse to
  make what the player could not use (Runic's ordinary `CRAFT` rule, with the requirement as the
  reason, before any material is spent), and a finished piece asks exactly what its base item asks.
  Immersive Jewelry is the one exception by necessity: its pieces share one id per form, so a ring is
  judged from its form, metal and principal stone — still never from its workmanship.
- **Presence registers, the switch decides.** `enableImmersive<Mod>Integration` is read live at every
  entry point, so `/skillsreload` takes effect both ways. Perks of an absent mod are unregistered
  (their ids stay dormant in a save); the Artisan Powers are registered everywhere and report
  "missing capability" without their mod.

## 2. Configuration (`runicskills.common.json5`, group `integrations`)

| Setting | Default | Meaning |
| --- | --- | --- |
| `enableImmersiveSmithingIntegration` … `enableImmersiveApotheosisIntegration` | true | per-mod master switch, live |
| `enableImmersivePerks`, `enableImmersivePowers` | true | inert the perks / hide the Powers without touching gates |
| `enableImmersiveLockItems` | true | the reviewed station, tool and jewelry gates |
| `immersiveLevelMultiplier` | 1.0 | scales those generated requirements (floor 2) before skill-cap scaling |
| `immersiveCraftGates` | true | the stations refuse recipes the player could not use (needs Immersive 1.1.0) |
| `immersiveRitualTierGates`, `immersiveRitualBand0MagicLevel` … `Band5` | true, `0 0 6 12 18 24` | Magic per offer power band (needs Immersive Enchanting 1.1.0) |
| `immersiveSmithingExperience` | 6 | quench experience at overall score 50; 0 disables |
| `immersiveCompatibilityDiagnostics` | true | startup log line per mod and `/skills integrations status` rows |
| `<perk>RequiredLevel`, `<perk>Points/Percent/Levels/Dust/Hundredths/CooldownSeconds` | see §4 | each perk's reference level (at cap 32) and magnitude |

Everything is synced to clients with the rest of the configuration (protocol **19**).

## 3. Gates

Station rules are typed `INTERACT_BLOCK` rules from `ImmersiveStationGateProvider` (provider id
`immersive_stations`, source `curated_profile`, scaling `reference_32`), so an underlevelled player
may still break or place the block. Tool rules are ordinary id rules from `ImmersiveToolLockProvider`
(`immersive_tools`). Both honour `enableImmersiveLockItems`, `immersiveLevelMultiplier`, the owning
mod's master switch and the usual opt-outs, and a pack overrides any row through
`data/<ns>/runicskills/gates`. The three item namespaces are claimed by ownership whenever the mod is
loaded (regardless of the switches), so the automatic estimator never guesses at them.

| Target | Requirement (cap 32) | Why |
| --- | --- | --- |
| `smiths_forge`, `smiths_anvil` | Tinkering 4 | the smithing loop's two minigames |
| `smiths_grindstone` | Tinkering 12 | refines finished work for experience levels |
| `smiths_trough`, `tanners_vat` | none | finish work already started; automation-fed |
| `tanners_rack` | Tinkering 2 | fleshing and finishing |
| `leatherworkers_bench` | Tinkering 6 | the stitching minigame |
| `lapidary_wheel` | Fortune 6 | the cutting minigame |
| `jewelers_bench` | Fortune 8, Tinkering 4 | setting and reworking |
| iron / diamond / netherite tongs and hammers | Tinkering 6 / 14 / 22 | tier decides minigame time; stone is the entry tool |
| `jewelers_pliers`, `fine_pliers`, `diamond_lap` | Fortune 4 / 12 / 12 | precision tools; knife, awl, bark, emery lap, guides never |

Finished jewelry (`ImmersiveJewelryRequirementResolver`, a stack-aware provider registered only when
the mod is present): Fortune = form base (ring 4, bracelet 6, amulet 8, circlet 10) + metal offset
(copper 0, iron 2, gold 4, silver 4, platinum 6, netherite 8, other 2) + principal stone rarity
(common 0, uncommon 2, rare 4, epic 6), times the multiplier, floor 2; Magic at six tenths of that when
it reaches 2. Actions `EQUIP` and `USE` only: a finished piece can always be taken from the bench. An
explicit id rule on the form outranks the profile. The wear gate makes a piece the wearer cannot
cover **inert while worn** (like a broken one) and keeps it out of the built-in slots; Curios placement
is refused by Runic's own Curios handler.

Ritual tier gates: an offer's displayed cost against the table's full power (30 vanilla, 50
Apotheosis) in six bands; each band has a Magic level. A locked offer is dimmed in the preview with
the reason in its tooltip and refused before anything is charged (`DENIED_BY_MOD`); the denial also
outranks Immersive Enchanting's per-enchantment ritual bypass.

## 4. Perks

Reference levels are at a skill cap of 32 and scale with the configured cap; magnitudes are config.

| Perk | Skill | Effect | Seam |
| --- | --- | --- | --- |
| True Temper `ims_true_temper` | Tinkering 12 | +5 forge score on a sound quench | `ItemSmithedEvent` |
| Keen Edge `ims_keen_edge` | Tinkering 12 | +5 anvil score on a sound quench | `ItemSmithedEvent` |
| Second Heat `ims_second_heat` | Tinkering 20 | 25% chance a Faulty quench holds as Crude | `ItemSmithedEvent` |
| Frugal Smith `ims_frugal_smith` | Tinkering 10 | −10% metal units, floor 1 | `ISmithingCostModifier` (1.1.0) |
| Patient Grinder `ims_patient_grinder` | Intelligence 10 | −1 level per refinement, floor 0 | `ISmithingCostModifier` (1.1.0) |
| Steady Hammer `ims_steady_hammer` | Dexterity 8 | +20% forge and anvil time | `ISmithingAssistSource` (1.1.0) |
| Clean Flesh `imt_clean_flesh` | Tinkering 6 | +5 fleshing score | `HideFleshedEvent` (1.1.0) |
| Tight Stitch `imt_tight_stitch` | Tinkering 12 | +5 Workmanship | `LeatherworkStitchedEvent` (1.1.0) |
| Thrifty Cutter `imt_thrifty_cutter` | Fortune 8 | 20% chance to refund one scrap per leather | `LeatherworkStitchedEvent` (1.1.0) |
| Sure Hand `imt_sure_hand` | Dexterity 6 | +20% fleshing time | `ITanningAssistSource` (1.1.0) |
| Attuned Hands `ime_attuned_hands` | Magic 6 / 14 / 22 | −6% complexity per rank | `RitualPlanEvent` |
| Steadfast Binding `ime_steadfast_binding` | Magic 18 | once per 300 s, a Frayed result binds the full plan | `RitualResultEvent.Pre` |
| Thrifty Ritual `ime_thrifty_ritual` | Intelligence 12 | 50% of a failure's levels and lapis back | `RitualResultEvent.Post` |
| Steady Setting `imj_steady_setting` | Tinkering 8 | +0.05 setting quality, Workmanship recomputed | `JewelryCraftedEvent` |
| Flawless Prong `imj_flawless_prong` | Tinkering 16 | 35% chance to remove one setting defect | `JewelryCraftedEvent` |
| Gem Saver `imj_gem_saver` | Fortune 10 | +2 dust from a shattered stone | `GemCutEvent.addExtraDust` (1.1.0) |
| Lapidary's Eye `imj_lapidarys_eye` | Fortune 14 | +0.05 cut quality | `GemCutEvent.setCutQuality` (1.1.0) |
| Careful Facets `imj_careful_facets` | Dexterity 8 | −15% cutting and setting difficulty | `IJewelryAssistSource` (1.1.0) |
| Practiced Hands `ima_practiced_hands` | Dexterity 10 | +15% performance window | `IPerformanceAssistSource` (1.1.0) |

The four Enchanting Lore perks (Lapis Conservation, Elder Knowledge, Enchantment Insight, Tome of
Knowledge) are not new, but they now work under a ritual: their bodies moved to
`common/actions/EnchantingLoreOutcome`, called by the vanilla-table mixin and by the ritual bridge on
`RitualResultEvent.Post`, because Immersive Enchanting's adapter mirrors `clickMenuButton` instead of
calling it.

## 5. Artisan Powers (school Tinkering)

| Power | Tier | Trigger → window | Effect while open | Cooldown |
| --- | --- | --- | --- | --- |
| Quenching Breath `ims_quenching_breath` | Mark | quench Fine or better on both aspects → 60 s | the next Faulty quench holds together | 180 s |
| Tanner's Rhythm `imt_tanners_rhythm` | Mark | Masterwork stitch → 120 s | fleshing time ×1.25 and the next hide +10 score | 240 s |
| Lapidary Trance `imj_lapidary_trance` | Mark | Flawless cut → 90 s | the next setting +0.10 quality | 180 s |
| Runebinder's Focus `ime_runebinders_focus` | Seal | Perfect ritual → 90 s | the next ritual −20% complexity | 300 s |

All four are registered on every install (`ImmersivePowers`); `PowerAvailability` reports
`MISSING_CAPABILITY` without the mod and `DISABLED_BY_CONFIG` when `enableImmersivePowers` or the
mod's switch is off.

## 6. Titles

Added to the default title list only when the mod is installed (an advancement condition for an
unknown id would log on every scan): Master Smith, Master Tanner, Master Jeweler (each the mod's
mastery advancement plus Tinkering or Fortune 16) and Runebinder (`immersive_enchanting:perfect_binding`,
new in Immersive Enchanting 1.1.0, plus Magic 16).

## 7. Diagnostics

Startup logs one line per mod when `immersiveCompatibilityDiagnostics` is on;
`/skills integrations status` prints the same rows. Each says absent / active / disabled by config /
failed, the installed version, and every seam this build wanted that the installed version lacks
(with the feature that seam carries). `/skills locks audit` labels the station and tool rules by
provider id.

## 8. Seam manifest and version contract

Runic Skills 2.3.0 is built against Immersive 1.1.0 (`gradle.properties`: `immersive_*_version`).
Each seam is probed by class (and method) name at load; a missing one costs only what is listed.

| Seam | Mod | Since | Carries |
| --- | --- | --- | --- |
| `ItemSmithedEvent` | Smithing | 1.0.0 | quench rewards, quality perks, Quenching Breath |
| `ISmithingRecipeGate` | Smithing | 1.1.0 | forge CRAFT gate |
| `ISmithingCostModifier` | Smithing | 1.1.0 | Frugal Smith, Patient Grinder |
| `ISmithingAssistSource` | Smithing | 1.1.0 | Steady Hammer |
| `HideFleshedEvent`, `LeatherworkStitchedEvent` | Tanning | 1.1.0 | every tanning reward and perk |
| `ILeatherworkRecipeGate` | Tanning | 1.1.0 | bench CRAFT gate |
| `ITanningAssistSource` | Tanning | 1.1.0 | Sure Hand, Tanner's Rhythm time |
| `JewelryCraftedEvent` | Jewelry | 1.0.0 | setting perks, Lapidary Trance effect |
| `GemCutEvent.setCutQuality/addExtraDust` | Jewelry | 1.1.0 | Lapidary's Eye, Gem Saver (the Trance trigger works on 1.0.0) |
| `IJewelryCraftGate`, `IJewelryWearGate`, `IJewelryAssistSource` | Jewelry | 1.1.0 | craft gate, worn-piece gate, Careful Facets |
| `RitualPlanEvent`, `RitualResultEvent` | Enchanting | 1.0.0 | Attuned Hands, Steadfast Binding, Thrifty Ritual, the re-homed Lore perks |
| `RitualPlanEvent.deny` | Enchanting | 1.1.0 | ritual tier gates |
| `IPerformanceAssistSource` | Apotheosis | 1.1.0 | Practiced Hands |

Immersive Enchanting 1.1.0 bumps its own network protocol (locked previews and abort reasons);
Immersive Smithing, Tanning, Jewelry and Apotheosis 1.1.0 do not.

## 9. Building and testing

```
# in each sibling repository
.mcmod-tools/gradlew-quiet.sh <dir> build
# here
python3 tools/sync_immersive_libs.py          # jars into libs/ (gitignored); --check to verify
.mcmod-tools/gradlew-quiet.sh . check         # lints incl. the per-mod import confinement, unit tests
.mcmod-tools/gradlew-quiet.sh . runGameTestServer                          # M0: nothing Immersive
.mcmod-tools/gradlew-quiet.sh . runGameTestServer -PimmersiveProfile=true  # all five + the Apotheosis stack
.mcmod-tools/gradlew-quiet.sh . runGameTestServer -PimmersiveProfile=true -PimmersiveMods=smithing,tanning
.mcmod-tools/gradlew-quiet.sh . build -PrequireImmersive=true              # release gate: every jar present
```

A missing jar excludes only `integration/immersive/<mod>/` and `gametest/immersive/<mod>/` from the
build (a fresh clone still builds; the shipped jar lacks that one integration and says so at
runtime). `checkSidedImports` confines each `com.otectus.immersive<mod>` import to those two packages.

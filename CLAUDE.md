# Runic Skills — NeoForge 1.21.1 edition

## Orientation
This branch is the NeoForge 1.21.1 edition, originally branched from the Forge 1.20.1 snapshot
`2acc1a6` and brought to full parity with Forge `2.5.4`. `docs/NEOFORGE_1_21_1_PARITY.md` records what
was kept, replaced and omitted; `compat/neoforge-1.21.1.json` lists every integration's status and
exact artifacts. Registration inventory and package layout live in `MODMAP.md`; read it rather than
crawling `src/` (its generated part predates the port in places).

## Quick Reference
- **Mod ID**: `runicskills`
- **Package**: `com.otectus.runicskills`
- **Version**: 2.5.4
- **MC**: 1.21.1 | **NeoForge**: 21.1.265 | **Java**: 21
- **Build**: ModDevGradle 2.0.148, Gradle 9.2.1, Parchment 2024.11.17 (versions in `gradle.properties`)
- **Network protocol**: `23` (`ServerNetworking.PROTOCOL_VERSION`)

## Build
Use `/home/otectus/Projects/.mcmod-tools/gradlew-quiet.sh <dir> <task>`.
- `build` — `build/libs/runicskills-<version>-neoforge-1.21.1.jar` (one jar; nothing bundled)
- `compileJava` — compile only
- `test` — JUnit inside a bootstrapped game (mixins apply; source-scanning tests read the repository
  through the `runicskills.projectRoot` system property)
- `runGameTestServer` — all GameTests headless; fails unless the server logs its verdict. Runtime
  profiles: `-P<name>Profile=true` (see `runtimeProfiles` in `gradle/dependencies.gradle`); each profile
  gets its own world in `run-gametest/<profiles>`.
- `check` — includes `checkMixinTargets`, `checkCompatManifest`, `checkSidedImports`,
  `checkLockProviders`, `checkVersionConsistency`, `checkLangParity`, `checkMixinInventory`,
  `checkYaclAutogen` and `checkShippedMixins`
- `updateCompatManifest` — regenerate `compat/neoforge-1.21.1.json` after a pin change

## Project Structure
```
src/main/java/com/otectus/runicskills/
  ├── mixin/           — Mixins (87 total: 5 client, 82 common)
  ├── registry/availability/ — whether a perk, passive, Power or title works here (see Conventions)
  ├── integration/common/ — HookProfiles (verified builds per mixin), MixinAudit, IntegrationStatusReport
  ├── integration/OmittedIntegrations.java — the families this edition omits, and why
  ├── common/migration/ — LegacyForgeImport (Forge 1.20.1 saves), LegacyItemData (1.20.1 item data)
  └── ...              — Skills, perks, config, commands, GUI, events
src/gametest/java/     — NeoForge GameTests; integration tests register only when their mod is present
src/test/java/         — JUnit (source-scanning invariants, codecs, chunking)
src/validation/java/   — test-only production validation mod (never shipped)
gradle/dependencies.gradle — exact pins (integrationPins), compile set, runtime profiles, optional ranges
gradle/compat.gradle   — authored integration table; generates the compatibility manifest
gradle/verification.gradle — every check task
compat/neoforge-1.21.1.json — generated compatibility manifest (checked in; checkCompatManifest)
```

## Key Dependencies
- Optional APIs are `compileOnly` against exact pinned artifacts (Modrinth / CurseForge Maven), never
  bundled. A class that names an optional API loads only after its mod's presence check
  (`RunicSkills.tryLoadIntegration` or a client probe); `checkSidedImports` keeps a per-package file
  allowlist of where each optional API may be referenced.
- Optional-mod mixins apply only to the exact build `HookProfiles` (or `IntegrationModule`'s
  version and SHA-256 for Simply Swords, Simply More and Tide) names; another build gets
  `unsupported-version` and only the public-API half. `checkMixinTargets` reads every mixin against the
  pinned jars at build time; `MixinAudit` checks at runtime that each approved mixin merged.
- `neoforge.mods.toml` declares every mod this jar links as optional, with a floor at its verified build
  (`optionalDependencies` in `gradle/dependencies.gradle`).
- YACL is optional and client-only; server-safe config is `ConfigHolder` + JSON5.
- Omitted families (`OmittedIntegrations`): Tinkers' Construct and add-ons, Immersive series, T.O. Magic
  'n Extras, Jewelcraft, MoreVanillaArmor, Saints Dragons, Stalwart Dungeons, Jet and Elia's Armors,
  Epic Knights Japanese Armory / Ice and Fire, Spartan add-ons. Their ids stay registered and dormant.

## Terminology
- **Aptitudes** = the skill categories (what players see as "Skills")
- **Skills** = individual abilities within aptitudes (what players see as "Perks")
This naming is internal — the player-facing UI uses "Skills" and "Perks"

## Conventions
- Feature availability: `registry/availability/Availability` is the only answer to "does this perk, passive,
  Power or title work here". A feature that depends on another mod gets a rule in `FeatureManifest` (and a
  probe in `FeatureProbes` when presence is not enough); register it unconditionally and never test
  `ModList` in its effect. `docs/FEATURE_AVAILABILITY.md` is generated from the manifest:
  `test -PupdateFeatureMatrix=true` rewrites it, and a unit test fails when it is stale. A fallback needs
  both its own effect and its own description text. Players are reconciled by `FeatureReconciler`
  (suspend and restore, never refund). `/skills integrations features [id]` shows the result in game.
- Registration: DeferredRegister on the mod bus; gameplay listeners on `NeoForge.EVENT_BUS`
- Player data: the `runicskills:skills` attachment (`RegistryCapabilities`)
- Networking: typed payloads registered in `ServerNetworking` (protocol 23)
- Config: server-safe `ConfigHolder<T>` POJO + JSON5 storage; YACL UI is a client-only adapter (`client/config/YaclConfigUiBuilder`) reached via reflection from `ConfigHolder.generateGui()`
- Mixins: declared in `runicskills.mixins.json`; MixinExtras comes from NeoForge. Selectors carry full
  Mojang descriptors and `require = 1`.
- Access Transformers: none
- Optional-mod integrations: load via `RunicSkills.tryLoadIntegration("modid", "FQCN")` so the integration class never enters the main constant pool. Client-side optional integrations (Legendary Tabs, L2Tabs, YACL UI) use a method-reference indirection from `ClientProxy` to avoid JVM-verifier eager-resolution.

## Mixin Targets

Derived from `runicskills.mixins.json`; `checkMixinInventory` fails the build if this list and that
file disagree. The Forge line's removals and additions, with reasons, are in
`docs/NEOFORGE_1_21_1_PARITY.md` §7.

Client (5): GunItem, InventoryScreen, ParCoolGuiHelper, ParCoolSettingScreen, PlayerRenderer

Common (82): AbstractArrowAccess, AbstractContainerMenu, AbstractFurnaceBlockEntity, AbstractMagicProjectile, AbstractMinecart, AnvilMenu, ApothEnchantmentMenu, ArsSpellPayment, BrewingStandBlockEntity, CraftingMenu, CreativeSlotCodec, CreeperHeadProjectile, DamageStages, DispenserBlock, EnchantmentMenu, EntityLegacyImport, ExperienceOrb, GemMomentum, GemWearContext, GrindstoneMenu, HopperBlockEntity, Inventory, InvWrapper, ItemEnchantments, ItemStack, ItemStackMaxDamage, LivingEntity, LivingEntityAccess, ManualGemEffect, ManualWeaponInput, MimicryTimeline, MimicryTransition, NativeGemEffect, NativeGemHealing, NativeGemSummon, NativeShieldDisable, PackMuleDrops, PackMuleMenu, PackMulePacketListener, ParCoolActionCapabilities, ParCoolParkourability, ParCoolV3ActionInfo, ParCoolV3ActionStatePayload, ParCoolV3Parkourability, ParCoolV3PlayerDamageHandler, PassiveGemEffect, PathingStuckHandler, Player, PlayerAction, PlayerDamageStages, PlayerOffhandSlot, PlayerWeaponWear, PotionItem, PowderSnowBlock, PrimaryWeaponHit, ReforgingResultSlot, ReleasedWeapon, ResultSlot, ReturnedWeaponPickup, SalvagingMenu, ServerPlayerGameMode, ShulkerBullet, Slot, SpellDispenserCastHelper, SuspiciousStewItem, SwordMiningWear, SwordOrdinaryWear, ThrownPotion, TideBaitContents, TideBaitLifecycle, TideCastLifecycle, TideFishingHook, TideFishingRodItem, TideNormalWindow, TideSpeciesRoll, TideSpeciesWeight, TrueInvisibilityEffect, Villager, WallOfFireEntityAccess, WeaponActivation, WeaponKeyInput, WeaponManaPayment

## Documentation
[`docs/README.md`](docs/README.md) is the index: which documents are current, which are historical
snapshots that must not be acted on without checking the code, and which asset paths are authored
versus generated.

## Release History
See `CHANGELOG.md` for per-release notes (security fixes, bug fixes, new integrations).

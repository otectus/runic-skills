# Runic Skills — NeoForge 1.21.1 parity ledger

What the NeoForge 1.21.1 edition keeps, replaces and omits relative to the Forge 1.20.1 line, item by
item. Originally branched from the Forge working tree at 2.4.0 (`2acc1a6`) and brought to parity with
Forge 1.20.1 `2.5.3`. The edition's own version and toolchain pins live in `gradle.properties`; the exact
third-party artifacts are in [`compat/neoforge-1.21.1.json`](../compat/neoforge-1.21.1.json), which
`checkCompatManifest` regenerates and compares on every `check`. Test results are in
[`VALIDATION_NEOFORGE_1_21_1.md`](VALIDATION_NEOFORGE_1_21_1.md).

## 1. Toolchain

| | Forge 1.20.1 line | NeoForge 1.21.1 edition |
| --- | --- | --- |
| Loader / game | Forge 47.4.x, Minecraft 1.20.1 | NeoForge 21.1.265, Minecraft 1.21.1 |
| Java | 17 | 21 |
| Build | ForgeGradle 6 | ModDevGradle 2.0.148, Gradle 9.2.1 |
| Production names | SRG, with a refmap | Mojang names; no refmap is produced or read |
| MixinExtras | 0.4.0, shipped jar-in-jar | provided by NeoForge; nothing is bundled |
| Artifacts | `runicskills-<v>.jar` (jar-in-jar) and `-slim` | one jar, `runicskills-<v>-neoforge-1.21.1.jar` |
| Network protocol | `22` (SimpleChannel + `runicskills:stack_wire`) | `23` (typed payloads, required channel + `runicskills:stack_wire`) |

## 2. Content

Compared by identifier, not by count, between `src/main/java/com/otectus/runicskills/registry` in both
trees (aligned at Forge `2.5.3`):

| Content | Forge | NeoForge | Difference |
| --- | --- | --- | --- |
| Skills (aptitudes) | 10 | 10 | none |
| Perk ids registered through `registerPerk` | 549 | 549 | none; all always registered, and offered where they work ([Feature Availability](FEATURE_AVAILABILITY.md)) |
| Power constants | 115 | 115 | none (identical set) |
| Passives | 41 | 41 | none; all always registered |
| Titles | 84 (79 unconditional + 5 Immersive) | 79 active unconditional | Immersive titles omitted on 1.21.1 (Forge `2.5.1+` adds `master_brewer` for `immersive_brewing`) |
| `en_us` language keys | 2,821 | 2,820 | Forge adds `title.runicskills.master_brewer` and its description; NeoForge adds `power.runicskills.denied.omitted_integration` |

Since `2.5.3` both lines register every perk, passive and Power, and decide at run time which of them
work (`registry/availability`). The rules are the same on both except where an integration does not exist
here: 59 perks and 22 Powers report `NOT_ON_THIS_PLATFORM`. Content owned by an omitted integration (§9)
keeps its ids — Tinkers' `tc_`, the Immersive series' `ims_`/`imt_`/`imj_`/`ime_`/`ima_` and T.O.'s
`tom_` Powers stay registered so saves and loadouts resolve, cost no budget, cannot be bought or
equipped, and report `OMITTED_INTEGRATION`. Their saved ranks survive a load and save
(`DormantContentGameTest`).

## 3. Platform mapping

| Concern | Forge 1.20.1 | NeoForge 1.21.1 |
| --- | --- | --- |
| Player progression | capability `runicskills:skills` (`LazySkillCapability`, `ForgeCaps`) | attachment type `runicskills:skills` (`RegistryCapabilities`), serialized by the same `SkillCapability` reader and writer |
| Death clone | `PlayerEvent.Clone` after `reviveCaps()` | the attachment does not opt into `copyOnDeath`; `PlayerLifecycleHandler.onPlayerClone` copies on death only, NeoForge copies on the End return (`SkillAttachmentClonePolicyTest`, `PlayerLifecycleGameTest`) |
| Forge saves | — | `LegacyForgeImport` (via `MixEntityLegacyImport`) imports `ForgeCaps["runicskills:skills"]` and Runic-owned `ForgeData` keys once, never over a NeoForge record (§4) |
| Networking | `SimpleChannel`, protocol 22 + `runicskills:stack_wire` | `RegisterPayloadHandlersEvent`, registrar version `23` + `runicskills:stack_wire`; a client without the channel, with another version, or with a mismatched stack provider is refused during configuration |
| Item data | NBT under `tag` | data components; another mod's components are read and written through their own codecs (`ForeignComponents`) |
| Attribute modifiers | UUID identity | `ResourceLocation` identity (`runicskills:<feature>`). Attribute migration v3 removes the UUID modifiers Minecraft's fixer turned into `minecraft:<uuid>` ids |
| Enchantments | registry objects | data-driven `Holder<Enchantment>` |
| Damage stages | `LivingHurtEvent`, `LivingDamageEvent` | `LivingIncomingDamageEvent` and NeoForge's damage container, plus `RunicHurtEvent` / `RunicDamageEvent` posted from `actuallyHurt` by `MixDamageStages` / `MixPlayerDamageStages` for the two stages NeoForge has no event for |
| HUD | `MixForgeGui` and Forge overlays | `RegisterGuiLayersEvent` layers |
| Loot modifiers | `Codec` | `MapCodec`, `LootContextParams.ATTACKING_ENTITY` |
| Inventory tabs | L2Tabs 0.3 stub, Legendary Tabs API mirror, CustomNPCs mirror | L2Tabs 3 registry entries and data maps; Legendary Tabs and CustomNPCs Unofficial compiled against their pinned jars |
| Optional APIs | stub source sets and local jars | pinned Modrinth / CurseForge artifacts, `compileOnly`, non-transitive |

## 4. Player state and migration

* **Attachment.** Same id, same serialized compound, same schema version (`dataVersion` 2) and the same
  retention of unknown keys (`runicskills:retained`).
* **Import from Forge saves.** Minecraft's data fixer converts a 1.20.1 world's vanilla data and leaves
  unknown keys in place, so a player record reaches `Entity.load` with the Forge compounds intact.
  `LegacyForgeImport` then imports, at most once per record:
  * `ForgeCaps["runicskills:skills"]`, through `SkillCapability`'s own reader (schema migration and
    sanitising), only when `neoforge:attachments` has no `runicskills:skills`;
  * every `ForgeData` key the Forge line wrote (prefix `runicskills`, plus nine exact `rs_` keys),
    including those under `PlayerPersisted`, only where `NeoForgeData` lacks the key. Other mods' keys
    are left alone. `rs_veinmining` is excluded: it is a re-entrancy guard, and a stale value would
    switch Vein Miner off.
  The first NeoForge save writes the attachment and `NeoForgeData` and drops the Forge compounds;
  `runicskills:forge_import` in the player's persistent data records what was imported.
  `LegacyForgeImportGameTest` covers the import, the never-overwrite rule and a plain NeoForge save.
* **Item records** a Forge save kept in Runic's own lists (Pack Mule recovery) are converted through
  Minecraft's item fixer when they are replayed (`RunicStackCodec`, `LegacyItemData`).
* **Attribute modifiers.** Every player modifier is transient and re-derived, as on Forge; the
  migration marker moves to version 3 so a converted save is swept once more for the fixer's
  `minecraft:<uuid>` ids.

## 5. Network

| Forge packet | NeoForge payload | Note |
| --- | --- | --- |
| `runicskills:stack_wire` (`SimpleChannel`) | `StackWireSyncPayload` (`runicskills:stack_wire`) | early handshake verifying identical stack-count wire signature before play packets exchange |
| `ConfigSyncCP` | `ConfigSyncCP` | chunked; one complete revision installs configuration and locks together |
| `GameplayConfigCP` | merged into `ConfigSyncCP` | the configuration bytes travel in chunk 0, so locks and configuration cannot disagree |
| `StackRequirementsCP`, `SyncSkillCapabilityCP`, `PlayerMessagesCP`, `SkillOverlayCP`, `NoticeOverlayCP`, `TitleOverlayCP`, `PerkGroupsSyncCP`, `PowerOverridesSyncCP`, `PowerProcCP`, `IntegrationStatusCP`, `GuardStateCP`, `TideJournalCP`, `SkillVisualsSyncCP`, `TitansGripSyncCP` | same names | clientbound |
| `InspectStackSP`, `SkillLevelUpSP`, `AdjustPassiveSP`, `TogglePerkSP`, `SetPlayerTitleSP`, `OpenEnderChestSP`, `PowerEquipSP`, `TideJournalSP` | same names | serverbound intents; the server validates and decides |
| `TConstructMiningCP`, `WorkshopFocusSP`, `WorkshopStatusCP` | — | Tinkers' Construct, omitted |
| `StationQuoteCP` | — | Immersive series, omitted |

## 6. Pack Mule

Capacity (128 / 192 / 256 for ranks I–III) and conservation behave as on Forge; the representation
underneath is new, because 1.21.1 serializes stacks differently:

* **Wire.** Item packets carry the count as a VarInt (`ItemStack.OPTIONAL_STREAM_CODEC`), which is
  lossless, so the Forge `MixFriendlyByteBuf` has no job. The creative-slot packet's codec validates
  1..99; `MixCreativeSlotCodec` relaxes that to the Pack Mule bound (`StackCapacityMath.MAX_SERIALIZED_COUNT`)
  only when Runic owns both creative decoding and placement, with an additional runtime defensive guard.
  An early configuration payload (`runicskills:stack_wire`) verifies matching client/server wire
  signatures before play-phase packets exchange.
* **Disk.** `ItemStack.CODEC` is not widened. The player inventory record keeps vanilla's fields with
  the count at most 99 and the real count under the slot-entry `runicskills:count` sidecar
  (`MixInventory` save and load); Runic's own recovery records use the same rule (`RunicStackCodec`).
  Legacy `runicskills:count` sidecars remain readable even after switching to a foreign stack provider
  (`readsLegacyRunicSaves()`), ambiguous records are preserved atomically via `StackDataRecovery`,
  foreign native records are never clamped to Runic's internal ceiling, and unresolved recovery entries
  persist across death clones (`runicskills:pack_mule_unresolved`) with bounded export and `/skills packmule retry`.
* **Ownership.** `StackRepresentationProvider` decides lazily once from `LoadingModList` before stack
  mixins apply (failing closed to `UNSUPPORTED_OVERLAP` if `LoadingModList` is unavailable):
  - `RUNIC`: standalone, Numismatic Overhaul Reforged Again `2.0.0`/`2.0.1`, Numismatic Overhaul
    Neoforged `4.0.0` (exact 4 currency IDs excluded; `MixInvWrapper` passes coins/purses/unboosted
    slots natively), and Upstack `1.0.1` (baseline `Item#getDefaultMaxStackSize()` snapshot prevents
    multiplying Upstack-raised natural-1/16 items).
  - `EXTERNAL_DELEGATED`: Bigger Stacks unofficial `1.21.1-1.0.2`, AllStacksInfinite `14.1.0.11`,
    Bigstacks `2.0.0` (internal `1.0.0`), Stackcraft `1.21.1-0.6.0` (max `1,073,741,823`), and
    Stack Size Tweaks `0.3.4+1.21` (max `1,000,000,000`); Pack Mule defers capacity while preserving
    learned rank and exempting it from perk budgets.
  - `UNSUPPORTED_OVERLAP`: Mega Stacks (no verified 1.21.1 build), multiple simultaneous stack
    providers, or unverified builds/mixin overlaps; Pack Mule stands down safely.

## 7. Mixins

Every mixin the Forge line declared, and every mixin this edition added. Optional-mod mixins apply
only to the exact build their selectors were read against (`integration.common.HookProfiles`, or the
four-mod artifact hashes in `IntegrationModule`); anything else stands down and is reported. At
runtime the plugin records a decision for every mixin and `MixinAudit` confirms that each approved
mixin merged into every target it was approved for; the result is in
`debug/runicskills-integration-status.json` and is asserted by `IntegrationStatusGameTest`. At build
time `checkMixinTargets` resolves every target class, selector, call site, shadow and handler signature
against the pinned jars.

| Mixin | Side | Forge target | NeoForge 1.21.1 | Applies when |
| --- | --- | --- | --- | --- |
| `MixArsSpellPayment` | common | SpellResolver | kept: SpellResolver | ars_nouveau 5.13.5 |
| `tom.MixPaidSpellActions` | common | AbstractSpell | **removed** — Omitted: T.O. Magic 'n Extras' 1.21.1 file is a deprecated alpha (OmittedIntegrations.TOM). | — |
| `simplyswords.MixPrimaryWeaponHit` | common | Player | kept: Player | simplyswords 1.70.2-1.21.1 artifact (SHA-256) |
| `simplyswords.MixPlayerWeaponWear` | common | Player | kept: Player | simplyswords 1.70.2-1.21.1 artifact (SHA-256) |
| `simplyswords.MixSwordOrdinaryWear` | common | SwordItem | kept: SwordItem | simplyswords 1.70.2-1.21.1 artifact (SHA-256) |
| `simplyswords.MixGemWearContext` | common | GemPowerComponent | kept: GemPowerComponent | simplyswords 1.70.2-1.21.1 artifact (SHA-256) |
| `tide.MixTideFishingRodItem` | common | TideFishingRodItem | kept: TideFishingRodItem | tide 2.1.1 artifact (SHA-256) |
| `tide.MixTideCastLifecycle` | common | TideFishingRodItem | kept: TideFishingRodItem | tide 2.1.1 artifact (SHA-256) |
| `tide.MixTideFishingHook` | common | TideFishingHook | kept: TideFishingHook | tide 2.1.1 artifact (SHA-256) |
| `tide.MixTideBaitLifecycle` | common | TideFishingHook | kept: TideFishingHook | tide 2.1.1 artifact (SHA-256) |
| `tide.MixTideBaitContents` | common | BaitContents$Mutable | kept: BaitContents$Mutable | tide 2.1.1 artifact (SHA-256) |
| `MixItemStack` | common | ItemStack | kept: ItemStack | always (vanilla/NeoForge target) |
| `MixItemStackCount` | common | ItemStack | **removed** — Replaced: disk counts above 99 go through MixInventory save/load (runicskills:count) and RunicStackCodec; ItemStack.CODEC is not widened. | — |
| `MixGuardDamage` | common | LivingEntity, Player | **removed** — Replaced by MixDamageStages + MixPlayerDamageStages, which also carry the hurt/damage stages NeoForge has no event for. | — |
| `MixLivingEntity` | common | LivingEntity | kept: LivingEntity | always (vanilla/NeoForge target) |
| `MixPlayer` | common | Entity | kept: Entity | always (vanilla/NeoForge target) |
| `MixPlayerOffhandSlot` | common | Player | kept: Player | bettercombat 2.4.0+1.21.1 |
| `MixPowderSnowBlock` | common | PowderSnowBlock | kept: PowderSnowBlock | always (vanilla/NeoForge target) |
| `MixShulkerBullet` | common | ShulkerBullet | kept: ShulkerBullet | always (vanilla/NeoForge target) |
| `MixVillager` | common | Villager | kept: Villager | always (vanilla/NeoForge target) |
| `MixCraftingMenu` | common | CraftingMenu | kept: CraftingMenu | always (vanilla/NeoForge target) |
| `MixEnchantmentMenu` | common | EnchantmentMenu | kept: EnchantmentMenu | always (vanilla/NeoForge target) |
| `MixExperienceOrb` | common | ExperienceOrb | kept: ExperienceOrb | always (vanilla/NeoForge target) |
| `MixTrueInvisibilityEffect` | common | TrueInvisibilityEffect | kept: TrueInvisibilityEffect | irons_spellbooks 1.21.1-3.16.3 |
| `MixAbstractMagicProjectile` | common | AbstractMagicProjectile | kept: AbstractMagicProjectile | irons_spellbooks 1.21.1-3.16.3 |
| `MixCreeperHeadProjectile` | common | CreeperHeadProjectile | kept: CreeperHeadProjectile | irons_spellbooks 1.21.1-3.16.3 |
| `MixThrownPotion` | common | ThrownPotion | kept: ThrownPotion | always (vanilla/NeoForge target) |
| `MixBrewingStandBlockEntity` | common | BrewingStandBlockEntity | kept: BrewingStandBlockEntity | always (vanilla/NeoForge target) |
| `MixGrindstoneMenu` | common | GrindstoneMenu | kept: GrindstoneMenu | always (vanilla/NeoForge target) |
| `MixAnvilMenu` | common | AnvilMenu | kept: AnvilMenu | always (vanilla/NeoForge target) |
| `MixAbstractContainerMenu` | common | AbstractContainerMenu | kept: AbstractContainerMenu | always (vanilla/NeoForge target) |
| `MixAbstractFurnaceBlockEntity` | common | AbstractFurnaceBlockEntity | kept: AbstractFurnaceBlockEntity | always (vanilla/NeoForge target) |
| `MixPlayerAction` | common | Player | kept: Player | always (vanilla/NeoForge target) |
| `MixLivingEntityAccess` | common | LivingEntity | kept: LivingEntity | always (vanilla/NeoForge target) |
| `MixHopperBlockEntity` | common | HopperBlockEntity | kept: HopperBlockEntity | always (vanilla/NeoForge target) |
| `MixDispenserBlock` | common | DispenserBlock | kept: DispenserBlock | always (vanilla/NeoForge target) |
| `MixAbstractMinecart` | common | AbstractMinecart | kept: AbstractMinecart | always (vanilla/NeoForge target) |
| `MixSalvagingMenu` | common | SalvagingMenu | kept: SalvagingMenu | apotheosis 8.9.0 |
| `MixApothEnchantmentMenu` | common | ApothEnchantmentMenu | kept: ApothEnchantmentMenu | apothic_enchanting 1.6.4 |
| `MixReforgingResultSlot` | common | ReforgingResultSlot | kept: ReforgingResultSlot | apotheosis 8.9.0 |
| `MixResultSlot` | common | ResultSlot | kept: ResultSlot | always (vanilla/NeoForge target) |
| `MixSlot` | common | Slot | kept: Slot | always (vanilla/NeoForge target) |
| `MixServerPlayerGameMode` | common | ServerPlayerGameMode | kept: ServerPlayerGameMode | always (vanilla/NeoForge target) |
| `MixPathingStuckHandler` | common | PathingStuckHandler | kept: PathingStuckHandler | minecolonies 1.1.1403-1.21.1 |
| `WallOfFireEntityAccess` | common | WallOfFireEntity | kept: WallOfFireEntity | irons_spellbooks 1.21.1-3.16.3 |
| `tconstruct.MixToolDamageUtil` | common | ToolDamageUtil | **removed** — Omitted: Tinkers' Construct has no NeoForge 1.21.1 release (OmittedIntegrations.TINKERS). | — |
| `tconstruct.MixToolDamageUtil312` | common | ToolDamageUtil | **removed** — Omitted: Tinkers' Construct has no NeoForge 1.21.1 release (OmittedIntegrations.TINKERS). | — |
| `tconstruct.MixTinkerStationBlockEntity` | common | TinkerStationBlockEntity | **removed** — Omitted: Tinkers' Construct has no NeoForge 1.21.1 release (OmittedIntegrations.TINKERS). | — |
| `tconstruct.MixLazyResultContainer` | common | LazyResultContainer | **removed** — Omitted: Tinkers' Construct has no NeoForge 1.21.1 release (OmittedIntegrations.TINKERS). | — |
| `tconstruct.MixToolHarvestLogic` | common | ToolHarvestLogic | **removed** — Omitted: Tinkers' Construct has no NeoForge 1.21.1 release (OmittedIntegrations.TINKERS). | — |
| `tconstruct.MixModifiableBowItem` | common | ModifiableBowItem | **removed** — Omitted: Tinkers' Construct has no NeoForge 1.21.1 release (OmittedIntegrations.TINKERS). | — |
| `tconstruct.MixModifiableCrossbowItem` | common | ModifiableCrossbowItem | **removed** — Omitted: Tinkers' Construct has no NeoForge 1.21.1 release (OmittedIntegrations.TINKERS). | — |
| `tconstruct.MixThrownTool` | common | ThrownTool | **removed** — Omitted: Tinkers' Construct has no NeoForge 1.21.1 release (OmittedIntegrations.TINKERS). | — |
| `tconstruct.MixThrowingModule` | common | ThrowingModule | **removed** — Omitted: Tinkers' Construct has no NeoForge 1.21.1 release (OmittedIntegrations.TINKERS). | — |
| `tconstruct.MixMeltingModule` | common | MeltingModule | **removed** — Omitted: Tinkers' Construct has no NeoForge 1.21.1 release (OmittedIntegrations.TINKERS). | — |
| `tconstruct.MixCastingBlockEntity` | common | CastingBlockEntity | **removed** — Omitted: Tinkers' Construct has no NeoForge 1.21.1 release (OmittedIntegrations.TINKERS). | — |
| `tconstruct.addons.MixManaModifier` | common | ManaModifier | **removed** — Omitted: Tinkers' Construct has no NeoForge 1.21.1 release (OmittedIntegrations.TINKERS). | — |
| `tconstruct.addons.MixArsNouveauBaseModifier` | common | ArsNouveauBaseModifier | **removed** — Omitted: Tinkers' Construct has no NeoForge 1.21.1 release (OmittedIntegrations.TINKERS). | — |
| `tconstruct.addons.MixToolAttackUtil` | common | ToolAttackUtil | **removed** — Omitted: Tinkers' Construct has no NeoForge 1.21.1 release (OmittedIntegrations.TINKERS). | — |
| `tconstruct.addons.MixToolLevellingUtil` | common | ToolLevellingUtil | **removed** — Omitted: Tinkers' Construct has no NeoForge 1.21.1 release (OmittedIntegrations.TINKERS). | — |
| `tconstruct.addons.MixToolEnergyUtil` | common | ToolEnergyUtil | **removed** — Omitted: Tinkers' Construct has no NeoForge 1.21.1 release (OmittedIntegrations.TINKERS). | — |
| `tide.MixTideNormalWindow` | common | FishCatchMinigame | kept: FishCatchMinigame | tide 2.1.1 artifact (SHA-256) |
| `tide.MixTideSpeciesRoll` | common | TideFishingManager | kept: TideFishingManager | tide 2.1.1 artifact (SHA-256) |
| `tide.MixTideSpeciesWeight` | common | FishData | kept: FishData | tide 2.1.1 artifact (SHA-256) |
| `simplyswords.MixManualWeaponInput` | common | ServerPlayerGameMode | kept: ServerPlayerGameMode | simplyswords 1.70.2-1.21.1 artifact (SHA-256) |
| `simplyswords.MixWeaponKeyInput` | common | PlayerWeaponAbilityManager | kept: PlayerWeaponAbilityManager | simplyswords 1.70.2-1.21.1 artifact (SHA-256) |
| `simplyswords.MixWeaponActivation` | common | SimplySwordsAPI | kept: SimplySwordsAPI | simplyswords 1.70.2-1.21.1 artifact (SHA-256) |
| `simplyswords.MixWeaponManaPayment` | common | WeaponManaCost | kept: WeaponManaCost | simplyswords 1.70.2-1.21.1 artifact (SHA-256) |
| `simplyswords.MixNativeGemEffect` | common | EchoPower, FloatPower, FreezePower, NullificationPower, OnslaughtPower, RadiancePower, ShieldingPower, SlowPower, StoneskinPower, SwiftnessPower, TrailblazePower, WeakenPower, WildfirePower, ZephyrPower | kept: EchoPower, FloatPower, FreezePower, NullificationPower, OnslaughtPower, RadiancePower, ShieldingPower, SlowPower, StoneskinPower, SwiftnessPower, TrailblazePower, WeakenPower, WildfirePower, ZephyrPower | simplyswords 1.70.2-1.21.1 artifact (SHA-256) |
| `tom.MixPaidProjectileTick` | common | ServerLevel | **removed** — Omitted: T.O. Magic 'n Extras' 1.21.1 file is a deprecated alpha (OmittedIntegrations.TOM). | — |
| `simplyswords.MixReleasedWeapon` | common | ItemStack | kept: ItemStack | simplyswords 1.70.2-1.21.1 artifact (SHA-256) |
| `simplyswords.MixReturnedWeaponPickup` | common | ThrownSwordEntity, ThrownSpearEntity | kept: ThrownSwordEntity, ThrownSpearEntity | simplyswords 1.70.2-1.21.1 artifact (SHA-256) |
| `simplyswords.MixMimicryTransition` | common | MimicryItem | kept: MimicryItem | simplymore 1.2.3 artifact (SHA-256) |
| `simplyswords.MixMimicryTimeline` | common | MimicryEffect | kept: MimicryEffect | simplymore 1.2.3 artifact (SHA-256) |
| `simplyswords.MixNativeShieldDisable` | common | Player | kept: Player | simplymore 1.2.3 artifact (SHA-256) |
| `spartanweaponry.MixTwoHandedWeaponTrait` | common | TwoHandedWeaponTrait | **removed** — Retired: the unofficial NeoForge Spartan port has no two-handed trait; Titan's Grip is served by Better Combat. | — |
| `tom.MixCounterspellCommit` | common | CounterspellSpell | **removed** — Omitted: T.O. Magic 'n Extras' 1.21.1 file is a deprecated alpha (OmittedIntegrations.TOM). | — |
| `tom.MixArmorKeyInput` | common | ArmorKeyPacket | **removed** — Omitted: T.O. Magic 'n Extras' 1.21.1 file is a deprecated alpha (OmittedIntegrations.TOM). | — |
| `tom.MixPaidArmorCommit` | common | MechanizedExoskeletonArmorItem | **removed** — Omitted: T.O. Magic 'n Extras' 1.21.1 file is a deprecated alpha (OmittedIntegrations.TOM). | — |
| `simplyswords.MixNativeGemSummon` | common | DancingBladeManager, GoatStampedeManager, NecromanticArsenalManager, SnifferSlamManager, WingBuffetManager, WolfPackManager | kept: DancingBladeManager, GoatStampedeManager, NecromanticArsenalManager, SnifferSlamManager, WingBuffetManager, WolfPackManager | simplyswords 1.70.2-1.21.1 artifact (SHA-256) |
| `simplyswords.MixNativeGemHealing` | common | BerserkPower | kept: BerserkPower | simplyswords 1.70.2-1.21.1 artifact (SHA-256) |
| `simplyswords.MixPassiveGemEffect` | common | FrostWardPower, UnstablePower | kept: FrostWardPower, UnstablePower | simplyswords 1.70.2-1.21.1 artifact (SHA-256) |
| `simplyswords.MixManualGemEffect` | common | ImmolationPower, WardPower | kept: ImmolationPower, WardPower | simplyswords 1.70.2-1.21.1 artifact (SHA-256) |
| `simplyswords.MixGemMomentum` | common | MomentumPower | kept: MomentumPower | simplyswords 1.70.2-1.21.1 artifact (SHA-256) |
| `MixPotionItem` | common | PotionItem | kept: PotionItem | always (vanilla/NeoForge target) |
| `MixFriendlyByteBuf` | common | FriendlyByteBuf | **removed** — Replaced: 1.21 item packets carry the count as a lossless VarInt (ItemStack.OPTIONAL_STREAM_CODEC); only the creative-slot codec validates 1..99, handled by MixCreativeSlotCodec. | — |
| `MixInventory` | common | Inventory | kept: Inventory | always (vanilla/NeoForge target) |
| `MixPackMuleMenu` | common | AbstractContainerMenu | kept: AbstractContainerMenu | Pack Mule capacity (RUNIC) |
| `MixInvWrapper` | common | InvWrapper | kept: InvWrapper | Pack Mule capacity (RUNIC) |
| `MixPackMuleDrops` | common | Player | kept: Player | always (vanilla/NeoForge target) |
| `MixPackMulePacketListener` | common | ServerGamePacketListenerImpl | kept: ServerGamePacketListenerImpl | Pack Mule capacity (RUNIC) |
| `MixSuspiciousStewItem` | common | SuspiciousStewItem | kept: SuspiciousStewItem | always (vanilla/NeoForge target) |
| `apprenticecodex.MixSpellDispenserCastHelper` | common | SpellDispenserCastHelper | kept: SpellDispenserCastHelper | apprenticecodex 1.0.1 + enableApprenticeCodexIntegration |
| `MixForgeGui` | client | ForgeGui | **removed** — Replaced: HUD overlays are RegisterGuiLayersEvent layers (OverlaySkillGui, OverlayTitleGui); NeoForge has no ForgeGui. | — |
| `MixPlayerRenderer` | client | PlayerRenderer | kept: PlayerRenderer | always (vanilla/NeoForge target) |
| `MixInventoryScreen` | client | InventoryScreen | kept: InventoryScreen | always (vanilla/NeoForge target) |
| `MixGunItem` | client | GunItem | kept: GunItem | pointblank 2.2.0 |
| `MixTargetFinder` | client | TargetFinder | **removed** — Retired: Better Combat 2.4.0 reads the entity-interaction-range attribute itself, so the reach hook has nothing to correct. | — |
| `MixAbstractArrowAccess` | common | — | **added**: AbstractArrow — Invoker for AbstractArrow.setPierceLevel (now private), used by the Piercing Power. | always (vanilla/NeoForge target) |
| `MixCreativeSlotCodec` | common | — | **added**: ItemStack$3 — Relaxes the creative-slot codec's 1..99 count validation to the Pack Mule bound (RUNIC representation only). | stack representation RUNIC |
| `MixDamageStages` | common | — | **added**: LivingEntity — Forge hurt/damage stages and Guard ordering inside LivingEntity.actuallyHurt. | always (vanilla/NeoForge target) |
| `MixEntityLegacyImport` | common | — | **added**: Entity — Imports Forge 1.20.1 ForgeCaps/ForgeData Runic records at the end of Entity.load (LegacyForgeImport). | always (vanilla/NeoForge target) |
| `MixItemEnchantments` | common | — | **added**: ItemEnchantments — Scholar enchantment-name hiding, moved from ItemStack.appendEnchantmentNames to ItemEnchantments.addToTooltip. | always (vanilla/NeoForge target) |
| `MixPlayerDamageStages` | common | — | **added**: Player — The same stages in Player.actuallyHurt. | always (vanilla/NeoForge target) |
| `simplyswords.MixSwordMiningWear` | common | — | **added**: Item — Simply Swords mining wear: 1.21.1 routes it through Item.mineBlock rather than the sword override. | simplyswords 1.70.2-1.21.1 artifact (SHA-256) |
| `parcool.MixParCoolParkourability` | common | Parkourability | kept: Parkourability | parcool 4.0.2.0 |
| `parcool.MixParCoolActionCapabilities` | common | ActionCapabilities | kept: ActionCapabilities | parcool 4.0.2.0 |
| `parcool.MixParCoolClientProxy` / `MixParCoolGuiHelper` | client | ClientProxy | **replaced**: GuiHelper — ParCool 1.21.1 replaced `ClientProxy` with static methods on `GuiHelper`. | parcool 4.0.2.0 |
| `parcool.MixParCoolSettingScreen` | client | ParCoolSettingScreen | kept: ParCoolSettingScreen (targets `ModConfigSpec$BooleanValue`) | parcool 4.0.2.0 |
| `parcool.MixParCoolV3ActionInfo` | common | ActionInfo | kept: ActionInfo (`ParCoolV3ActionInfoOwner`) | parcool 3.4.3.3-NF (`DEFERRED` on 4.0.2.0) |
| `parcool.MixParCoolV3ActionStatePayload` | common | ActionStatePayload (`SyncActionStateMessage` on Forge) | adapted: `ActionStatePayload` (`Entry.Type.Start` vs `Finish`) | parcool 3.4.3.3-NF (`DEFERRED` on 4.0.2.0) |
| `parcool.MixParCoolV3Parkourability` | common | Parkourability | kept: Parkourability (owner binding + `HideInBlock`/`FastRun`) | parcool 3.4.3.3-NF (`DEFERRED` on 4.0.2.0) |
| `parcool.MixParCoolV3PlayerDamageHandler` | common | PlayerDamageHandler | kept: PlayerDamageHandler (`Dodge` i-frame + `Breakfall`/`Tap`) | parcool 3.4.3.3-NF (`DEFERRED` on 4.0.2.0) |

## 8. Integrations

[`compat/neoforge-1.21.1.json`](../compat/neoforge-1.21.1.json) is the authoritative list: for each
integration its status (`supported`, `omitted` or `distinguished`), the exact artifacts (coordinate,
file, SHA-256 and SHA-512, the mod ids and versions read from the jar, declared dependencies), its
configuration toggle and the runtime profile that loads it. In-game, `/skills integrations report`
writes the same rows computed against the running install, with the states `supported`, `absent`,
`disabled`, `unavailable`, `unsupported-version`, `failed-verification`, `omitted` and
`distinguished`.

Omitted, because no applicable NeoForge 1.21.1 artifact of the identified original target was
established: Tinkers' Construct and its add-ons, the Immersive series, T.O. Magic 'n Extras (its only
1.21.1 file is a deprecated alpha), Jewelcraft (Jusey1), MoreVanillaArmor, Saints Dragons, Stalwart
Dungeons, Jet and Elia's Armors, Epic Knights: Japanese Armory (Fabric only) and Ice and Fire, and the
Spartan Weaponry add-ons. Their adapters, mixins, payloads and dependency resolution are absent; their
saved data is kept dormant; an unrelated mod reusing one of their ids activates nothing.

Distinguished, because a related artifact exists but is a different project: Modern Foundry (a renamed
Tinkers-derived mod, not a `tconstruct` artifact) and the Mantle 1.21.1 alpha (which alone does not
make Tinkers available). The Tinkering aptitude and its perks are core content and are kept.

Changed identities: Apothic Attributes is `apothic_attributes` (was `attributeslib`); Spartan Weaponry is
the community port `spartan_weaponry_unofficial`, which has no two-handed trait, so Titan's Grip is
served by Better Combat (`2.4.0`) and Epic Fight (`21.18.0`); Better Combat 2.4.0 reads the
entity-interaction-range attribute itself, so the reach mixin is retired. Epic Fight (`21.18.0`) uses
its native NeoForge event bus (`yesman.epicfight.api.neoevent.playerpatch.*`) with Official Epic
ParCool (`21.1.0`) coexistence, and ParCool supports both `3.4.3.3-NF` and `4.0.2.0` via ASM-verified
profile selection.

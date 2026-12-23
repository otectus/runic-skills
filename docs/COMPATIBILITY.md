# Compatibility, Dependencies & 1.21.1 NeoForge Port Notes

This guide covers version compatibility, companion mod pins, stack-count coexistence, provider-transition recovery, client-server network synchronization, and differences between **Runic Skills 1.20.1 Forge (`2.4.9`)** and **Runic Skills 1.21.1 NeoForge (`2.4.9`)**.

---

## Platform & Version Matrix

| Property | 1.20.1 Forge (Primary) | 1.21.1 NeoForge (Companion Port) |
| :--- | :--- | :--- |
| **Mod Version** | `2.4.9` | `2.4.9` |
| **Minecraft / Loader** | `1.20.1` / Forge `[47,)` (`47.4.23`) | `1.21.1` / NeoForge `21.1.265` |
| **Java Runtime** | Java `17` | Java `21` |
| **Network Protocol** | `PROTOCOL_VERSION = 20` + `runicskills:stack_wire` | `PROTOCOL_VERSION = 21` + `runicskills:stack_wire` |
| **Registered Perks** | `549` (`314` unconditional + `235` conditional) | `549` (`41` passives, `115` Powers) |
| **Client Config UI** | YACL `3.5.0+1.20.1-forge` (optional) | `YACL 3.8.2+1.21.1-neoforge` (optional) |

### Client-Server Registry & Packet Authority

- Custom registries (`runicskills:perks`, `runicskills:passives`, `runicskills:powers`, `runicskills:titles`, `runicskills:skills`) intentionally use **`disableSync()`** at login handshake so differing client/server `.json5` tuning never breaks multiplayer logins or shifts numerical IDs in save data.
- Since `2.0.0`, perks register unconditionally and negative `<perk>RequiredLevel` values act as runtime state (`Perk.isEnabled`), keeping save IDs valid across pack updates.
- Authoritative gameplay settings, perks, passives, item locks, skill visuals, perk groups, and power overrides synchronize after login and on `/skillsreload` via Runic Skills' own packets (`GameplayConfigCP`, `ConfigSyncCP`, `SyncSkillCapabilityCP`, `PerkGroupsSyncCP`, `SkillVisualsSyncCP`, `PowerOverridesSyncCP`).
- **Early Stack-Wire Handshake (`runicskills:stack_wire`):** Both loaders negotiate an early stack-wire signature (`StackRepresentationProvider.wireProtocolSignature()`) during login/configuration before play-phase inventory packets exchange. Clients and servers using incompatible stack-count providers fail cleanly at connect instead of corrupting packet streams.

---

## Stack Representation & Pack Mule Compatibility (`2.4.9`)

When Runic Skills owns stack counts (`RUNIC`), **Pack Mule** raises ordinary 64-stackable, non-damageable, non-container items in the player's own inventory/offhand to **128 / 192 / 256** across Ranks I–III. Non-64 items (including items whose baseline stack size was altered by another mod before `commonSetup`), damageable gear, container/capability items, items matched by `packMuleExclusions`, and the **four exact Numismatic Overhaul currency IDs** (`numismaticoverhaul:bronze_coin`, `numismaticoverhaul:silver_coin`, `numismaticoverhaul:gold_coin`, `numismaticoverhaul:money_bag`) are never inflated by Pack Mule.

`StackRepresentationProvider` inspects `LoadingModList` (including mod mixin configs) lazily before stack mixins apply, selects one verified owner per operation (`save`, `packet`, `creative`, `capacity`, `menus`, `wrappers`), and fails closed to `UNSUPPORTED_OVERLAP` if `LoadingModList` is unavailable, an unverified stack-count mod build is detected, or multiple conflicting stack providers are installed simultaneously.

When Pack Mule is deferred (`EXTERNAL_DELEGATED` or `UNSUPPORTED_OVERLAP`):
- **Learned Pack Mule ranks are retained** in save data (never deleted) and are **exempt from `maxActivePerks` / `perksPerGlobalLevel` perk budgets**.
- The Skills screen and perk tooltip explicitly display the deferral reason and active provider, suppress misleading `128 / 192 / 256` next-rank promises, and still allow toggling a retained learned rank back to `0`.
- Inspect live ownership, participants, selected vs verified merged hooks, representable bounds, and wire signature via **`/skills locks representation`** (and on 1.21.1 NeoForge via `stack_representation_detail` in `/skills integrations report`).

### Forge 1.20.1 Stack & Currency Matrix

| Mod / Build | Resolution Mode | Pack Mule Capacity | Notes & Caveats |
| :--- | :--- | :--- | :--- |
| **Standalone Runic Skills** | `RUNIC` | Active (`128 / 192 / 256`) | Writes 32-bit integer `Count` NBT (`MixItemStackCount`) and VarInt wire counts (`MixFriendlyByteBuf`). |
| **Numismatic Overhaul (`2.0.0`, `2.0.1`, `2.0.2`)** | `EXTERNAL_DELEGATED` | Deferred | Fixes the pre-2.4.9 `@Redirect` startup crash (`ninetynine.ItemStackMixin#readBigStack`). Numismatic owns NBT/wire counts up to `99` (coins stack to `99`); Runic defers Pack Mule cleanly and applies proportional `Haggler` coin discounts via `VillagerTradePricing` without leaking discounts to subsequent customers. |
| **Bigger Stacks (`1.20.1-2026.06.17`)** | `EXTERNAL_DELEGATED` | Deferred | Bigger Stacks owns NBT `Count`, wire counts, creative slots, menus, and wrappers (`Integer.MAX_VALUE`). |
| **Mega Stacks (`1.0.0` via Sinytra Connector)** | `EXTERNAL_DELEGATED` | Deferred | Delegates NBT `Count`, `megastacks:count` packets, creative slots, and capacity while keeping Runic durability, locks, and drop recovery active. On dedicated Forge `1.20.1` servers under Connector `1.0.0-beta.48`, Connector suppresses `BuiltInRegistries.freeze()`, so admins may need `/megastacks reload` if `/megastacks selftest` reports `Limits applied` failed. |
| **AllStacksInfinite (`14.3.0.11`)** | `EXTERNAL_DELEGATED` | Deferred | Delegates NBT `Count`, packet count, creative slots, and capacity. Upstream redirects `ClientboundContainerSetContentPacket` / `ClientboundContainerSetSlotPacket` / `FriendlyByteBuf` (`Integer.MAX_VALUE`). |
| **Numismatic Overhaul `2.0.1`/`2.0.2` + Bigger Stacks `2026.06.17`** | `UNSUPPORTED_OVERLAP` | Deferred | Runic Skills stands down safely, but upstream Numismatic Overhaul `2.0.1`/`2.0.2`'s own `ConfigPlugin` checks stale `com.nyfaria` keys and fails to disable its `ninetynine` mixins under Bigger Stacks (`ItemEntityMixin#moreCoins` crashes even without Runic Skills installed); combining those two foreign providers is an upstream conflict. |
| **Unverified build / unknown stack mixin overlap** | `UNSUPPORTED_OVERLAP` | Deferred | Fail-closed: Runic skips stack serialization/capacity mixins so startup cannot crash with mixin injection collisions. |

### NeoForge 1.21.1 Stack & Currency Matrix

| Mod / Build | Resolution Mode | Pack Mule Capacity | Notes & Caveats |
| :--- | :--- | :--- | :--- |
| **Standalone Runic Skills** | `RUNIC` | Active (`128 / 192 / 256`) | Vanilla `1.21.1` carries wire counts as VarInt; disk counts `>99` travel in slot-entry `runicskills:count` sidecars (`MixInventory`, `RunicStackCodec`); `MixCreativeSlotCodec` widens creative-slot validation strictly to the Pack Mule bound. |
| **Numismatic Overhaul Reforged Again (`2.0.0`, `2.0.1`)** | `RUNIC` | Active (`128 / 192 / 256`) | No count-representation collision on `1.21.1`. Ordinary items stack to `256` with Pack Mule; the 4 currency IDs keep Numismatic's `99` limit; `MixVillager` applies proportional `Haggler` discounts cleanly. |
| **Numismatic Overhaul Neoforged (`4.0.0`)** *(requires `villagerapi` + `cloth_config`)* | `RUNIC` | Active (`128 / 192 / 256`) | Coexists under `RUNIC`. Exact 4 currency IDs excluded; `MixInvWrapper` passes coins, money bags, and unboosted slots natively so Numismatic `4.0.0`'s `InvWrapperMixin` runs unimpeded. *(Never install two Numismatic Overhaul forks together.)* |
| **Upstack (`1.0.1`)** | `RUNIC` | Active (`128 / 192 / 256`) | Coexists under `RUNIC`. Setup snapshots baseline `Item#getDefaultMaxStackSize()` and respects component `DataComponents.MAX_STACK_SIZE` patches so Pack Mule boosts natural-64 ordinary items without multiplying Upstack-raised natural-1/16 items. |
| **Bigger Stacks Unofficial (`1.21.1-1.0.2`)** | `EXTERNAL_DELEGATED` | Deferred | Verified by version & SHA-256; owns widened `ItemStack.CODEC` / `ExtraCodecs` counts (`Integer.MAX_VALUE`). Legacy `runicskills:count` sidecars are still read cleanly on load so no items truncate from `256` to `99`. |
| **AllStacksInfinite (`14.1.0.11`)** | `EXTERNAL_DELEGATED` | Deferred | Delegates widened counts (`Integer.MAX_VALUE`); requires NeoForge `21.1.255+`. |
| **Bigstacks (`2.0.0`, internal mod version `1.0.0`)** | `EXTERNAL_DELEGATED` | Deferred | Matched by verified SHA-256 or `com.bigstacks.mixin` package inspection (`Integer.MAX_VALUE`). |
| **Stackcraft (`1.21.1-0.6.0`)** | `EXTERNAL_DELEGATED` | Deferred | Delegates widened counts up to `1,073,741,823`. |
| **Stack Size Tweaks (`0.3.4+1.21`)** *(requires YACL `3.6.1+`)* | `EXTERNAL_DELEGATED` | Deferred | Delegates widened counts up to `1,000,000,000`. |
| **Mega Stacks / unverified builds / multi-provider overlaps** | `UNSUPPORTED_OVERLAP` | Deferred | Fail-closed: no verified NeoForge `1.21.1` Mega Stacks build; Runic stands down safely. |

### Save Format Differences & Provider-Transition / Recovery Procedures

- **Forge `1.20.1` vs NeoForge `1.21.1` disk format:**
  - **Forge `1.20.1`** writes extended stack counts as a 32-bit integer `Count` tag inside `ItemStack` NBT (`MixItemStackCount`) when `RUNIC` owns save writes.
  - **NeoForge `1.21.1`** never widens `ItemStack.CODEC`; vanilla keeps `count` capped at `<= 99` and Runic stores the real count (`>99`) in a sibling **`runicskills:count`** slot-entry sidecar (`MixInventory`, `RunicStackCodec`). That sidecar reader remains active even after transitioning to a foreign stack provider (`readsLegacyRunicSaves()`), closing the `256 -> 99` migration loss gap without ever summing conflicting counts.
- **Switching providers or removing Runic Skills / Pack Mule:**
  1. **Back up the world** (`world/playerdata/` and `level.dat`) before adding, swapping, or removing stack-size mods.
  2. While online players still have Pack Mule active (or before downgrading/removing), check status with **`/skills packmule status [player]`** and split oversized stacks safely with **`/skills packmule normalize [player]`**.
  3. **Offline players** who rejoin after Pack Mule is disabled or deferred do not lose items: over-limit stacks enter `InventoryReconciliation` recovery (or `runicskills:pack_mule_unresolved` if unreadable/over-limit under a reduced cap), survive death clones (`PlayerEvent.Clone` copies both `RECOVERY` and `RECOVERY_UNRESOLVED`), drain in bounded round-robin batches (`LIVE_BATCH_LIMIT = 128`), and export durably to `debug/runicskills-stack-recovery/` with atomic temp-file writes before hitting the `4096` NBT entry cap.
  4. Once space or an eligible stack cap is restored, run **`/skills packmule retry [player]`** (idempotent) to re-attempt unresolved recovery entries cleanly.

---

## Companion Mod Compatibility & Known Pins (1.20.1 Forge)

| Companion Mod | Tested / Supported Version | Important Compatibility Notes |
| :--- | :--- | :--- |
| **Tinkers' Construct + Tinkers' Jewelry** | Tinkers `3.11.2.166` (or `3.12.0.220` beta) + Jewelry `1.2.0` | **Use Mantle `1.11.113`!** Mantle `1.11.97` can hang during Forge parallel initialization alongside Tinkers' Jewelry `1.2.0`. Since `2.4.9`, `TinkerStationPanel` uses module/widget-aware multi-side layout (`TinkerStationPanelLayout`) and JEI exclusion (`IGuiContainerHandler`) so it never overlaps side modules or JEI overlays. |
| **Immersive Crafting Suite** | `1.1.0` across Smithing, Tanning, Jewelry, Enchanting, Apotheosis | `Frugal Smith`, `Patient Grinder`, `Steady Hammer`, `Clean Flesh`, `Tight Stitch`, `Thrifty Cutter`, `Sure Hand`, `Lapidary's Eye`, `Careful Facets`, `Practiced Hands`, and `Tanner's Rhythm` explicitly depend on the **`1.1.0`** API surface. Since `2.4.9`, `Convergence` also triggers on non-faulty Immersive Smithing and Jewelry crafts. |
| **Iron's Spells 'n Spellbooks** | `3.16.3`+ | `IronsSpellbooksSchoolPowerDispatcher` handles the `19` event-dispatched school Powers out of the `45` total ISS school Powers (dedicated dispatchers handle the other `26`); `10` total ISS Powers carry `APPROXIMATE` tooltips due to `3.16.3` API limits. |
| **Apprentice's Codex** | `0.9.7.1` (`1.0.1` on 1.21.1) | Container gates read real spell capacity; dispenser automation defaults to `DEVICE` policy. |
| **Apotheosis / Apothic Enchanting** | `7.x` (`1.20.1`) / `8.9.0` + `1.6.4` (`1.21.1`) | Since `2.4.9` on **both loaders**, Enchanting Lore perks (`Enchanter's Insight`, `Experienced Enchanter`, `Lapis Conservation`, exact-point `Elder Knowledge`, `Enchantment Insight`, `Tome of Knowledge`) apply cleanly on Apotheosis Enchantment Tables. |
| **Ars Nouveau** | `4.12.x` (`1.20.1`) / `5.13.5` (`1.21.1`) | Since `2.4.9` on **both loaders**, spell gating enforces Tier 1/2/3 minimum Magic floors (`1 / 12 / 22`) while keeping novice spells accessible. |
| **FTB Quests** | `2001.4+` (`1.20.1`) / `2101.1.38` (`1.21.1`) | Since `2.4.9` on **both loaders**, `AbstractRunicTask` skips locked quests, self-heals pre-unlock progress entries, and refreshes on `ObjectCompletedEvent.QUEST`. |
| **Inventory Tabs / Legendary Tabs / L2Tabs** | Current 1.20.1 builds (`l2tabs` 3 on 1.21.1) | Supports Shift-drag / Shift-right-click tab-strip repositioning and avoids overlapping recipe book / potion HUDs. |
| **ParCool** | `4.0.2.0` (`1.20.1` Forge & `1.21.1` NeoForge) | Transfers ParCool Skill Tree XP/UI into Runic Skills cleanly (`22` action perks, `3` passives, gear locks); turning `enableParCoolIntegration = false` and running `/skillsreload` restores native ParCool unlocks live, and `parcool:hunger` / `parcool:none` modes automatically hide stamina passives. |

---

## 1.21.1 NeoForge Port Notes (`2.4.9`)

The companion **1.21.1 NeoForge (`2.4.9`)** release reaches **full feature, stack-coexistence, currency, recovery, and progression parity** with **Forge 1.20.1 `2.4.9`**—including **549 perks**, **41 passives**, **115 Powers**, the redesigned Runic Powers UI, ParCool `4.0.2.0`, FTB Quests linear unlock/refresh, Ars Nouveau Tier `1/12/22` floors, Apotheosis Enchanting Lore table perks, `ConvergencePerk#tryAward`, Numismatic Overhaul coexistence + proportional `Haggler` pricing + second-customer reputation fix, unified stack-representation negotiation, independent `runicskills:count` sidecar migration, durable recovery & `/skills packmule retry`, and `runicskills:stack_wire` early negotiation (`PROTOCOL_VERSION = 21`).

### Automatic Forge 1.20.1 World Migration (`LegacyForgeImport`)

Loading an older **1.20.1 Forge** world in **1.21.1 NeoForge** runs automatic one-way migration cleanly on login:

- Reads legacy `ForgeCaps["runicskills:skills"]` and Runic-owned `ForgeData` into NeoForge data attachments.
- Preserves **Pack Mule** oversized stacks (`>99`) written alongside vanilla's 1.21 `99`-clamped stack count via the `runicskills:count` slot-entry sidecar (readable even if a foreign stack mod is installed on 1.21.1).
- Sweeps legacy UUID attribute modifiers via **attribute migration v3** to NeoForge `ResourceLocation`-keyed attribute modifiers so duplicate modifiers never stack.

### Mod ID Changes & Loader Adjustments on 1.21.1

| System | 1.20.1 Forge | 1.21.1 NeoForge |
| :--- | :--- | :--- |
| **Apothic Attributes** | `attributeslib` | **`apothic_attributes`** |
| **Spartan Weaponry** | `spartanweaponry` + Two-Handed trait | **`spartan_weaponry_unofficial`** (no Two-Handed trait; **Titan's Grip** integrates via **Better Combat `2.4.0`**) |
| **Inventory Tabs** | Inventory Tabs / Legendary Tabs | **`l2tabs` `3`** (`l2library` `3.0.6+`) |
| **CustomNPCs** | Classic Forge build | **`customnpcs` Unofficial** |
| **KubeJS** | `2001.6.5+` (`/kubejs reload server_scripts`) | **`2101.7.2`** (reloads via `/kubejs reload server-scripts` with hyphen) |
| **Integration Diagnostics** | `/skills integrations status\|validate\|dump` | Adds **`/skills integrations report`** (`debug/runicskills-integration-status.json`, including `stack_representation_detail`) |
| **Tinkers Command & Panel** | Full focus/inspect/compat handlers + `TinkerStationPanel` layout/JEI exclusion | `/skills tinkers ...` remains parseable but reports Tinkers as **`EXCLUDED`** (Tinkers' Construct has no 1.21.1 NeoForge release) |
| **Release Parity (`2.4.9`)** | `2.4.9` (`PROTOCOL_VERSION = 20` + `runicskills:stack_wire`) | `2.4.9` (`PROTOCOL_VERSION = 21` + `runicskills:stack_wire`; full parity except deliberately omitted 1.20.1-only mods) |

### Omitted Mod Families on 1.21.1 (`OMITTED_INTEGRATION`)

Mod families without native 1.21.1 NeoForge ports stay registered safely as **`OMITTED_INTEGRATION`** in `2.4.9`:

- **Tinkers' Construct** & its 6 add-ons (`TCIntegrations`, `Levelling`, `Delight`, `Advanced`, `Thinking`, `Jewelry`)
- **Immersive Series** (`Immersive Smithing`, `Tanning`, `Enchanting`, `Jewelry`, `Apotheosis`)
- **T.O. Magic 'n Extras** (`traveloptics`)
- **Jewelcraft**, **MoreVanillaArmor**, **Saints' Dragons**, **Stalwart Dungeons**, **Jet and Elia's Armors**, **Epic Knights** add-ons (`Japanese Armory`, `Ice and Fire`), and **Spartan Weaponry add-ons**

> [!NOTE]
> Previously earned skill points, levels, or dormant perk/Power entries referencing omitted 1.20.1 integrations are preserved in save data (`OMITTED_INTEGRATION`) rather than purged, keeping worlds safe across cross-version port updates.

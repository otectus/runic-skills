# Compatibility, Dependencies & 1.21.1 NeoForge Port Notes

This guide covers version compatibility, companion mod pins, client-server network synchronization, and differences between **Runic Skills 1.20.1 Forge (`2.4.9`)** and **Runic Skills 1.21.1 NeoForge (`2.4.8`)**.

---

## Platform & Version Matrix

| Property | 1.20.1 Forge (Primary) | 1.21.1 NeoForge (Companion Port) |
| :--- | :--- | :--- |
| **Mod Version** | `2.4.9` | `2.4.8` |
| **Minecraft / Loader** | `1.20.1` / Forge `[47,)` (`47.4.23`) | `1.21.1` / NeoForge `21.1.265` |
| **Java Runtime** | Java `17` | Java `21` |
| **Network Protocol** | `PROTOCOL_VERSION = 20` | `PROTOCOL_VERSION = 21` |
| **Registered Perks** | `549` (`314` unconditional + `235` conditional) | `549` (`41` passives, `115` Powers) |
| **Client Config UI** | YACL `3.5.0+1.20.1-forge` (optional) | `YACL 3.8.2+1.21.1-neoforge` (optional) |

### Client-Server Registry & Packet Authority

- Custom registries (`runicskills:perks`, `runicskills:passives`, `runicskills:powers`, `runicskills:titles`, `runicskills:skills`) intentionally use **`disableSync()`** at login handshake so differing client/server `.json5` tuning never breaks multiplayer logins or shifts numerical IDs in save data.
- Since `2.0.0`, perks register unconditionally and negative `<perk>RequiredLevel` values act as runtime state (`Perk.isEnabled`), keeping save IDs valid across pack updates.
- Authoritative gameplay settings, perks, passives, item locks, skill visuals, perk groups, and power overrides synchronize after login and on `/skillsreload` via Runic Skills' own packets (`GameplayConfigCP`, `ConfigSyncCP`, `SyncSkillCapabilityCP`, `PerkGroupsSyncCP`, `SkillVisualsSyncCP`, `PowerOverridesSyncCP`).

---

## Companion Mod Compatibility & Known Pins (1.20.1 Forge)

| Companion Mod | Tested / Supported Version | Important Compatibility Notes |
| :--- | :--- | :--- |
| **Tinkers' Construct + Tinkers' Jewelry** | Tinkers `3.11.2.166` (or `3.12.0.220` beta) + Jewelry `1.2.0` | **Use Mantle `1.11.113`!** Mantle `1.11.97` can hang during Forge parallel initialization alongside Tinkers' Jewelry `1.2.0`. Packs stuck on `1.11.97` should disable Forge parallel mod construction/loading if initialization stalls. |
| **Immersive Crafting Suite** | `1.1.0` across Smithing, Tanning, Jewelry, Enchanting, Apotheosis | `Frugal Smith`, `Patient Grinder`, `Steady Hammer`, `Clean Flesh`, `Tight Stitch`, `Thrifty Cutter`, `Sure Hand`, `Lapidary's Eye`, `Careful Facets`, `Practiced Hands`, and `Tanner's Rhythm` explicitly depend on the **`1.1.0`** API surface. |
| **Iron's Spells 'n Spellbooks** | `3.16.3`+ | `IronsSpellbooksSchoolPowerDispatcher` handles the `19` event-dispatched school Powers out of the `45` total ISS school Powers (dedicated dispatchers handle the other `26`); `10` total ISS Powers carry `APPROXIMATE` tooltips due to `3.16.3` API limits. |
| **Apprentice's Codex** | `0.9.7.1` | Container gates read real spell capacity; dispenser automation defaults to `DEVICE` policy. |
| **Bigger Stacks** | `2026.06.17`+ | Full stack-count provider negotiation (`runicskills:count` alongside standard `count`). Inspect live status via `/skills locks representation`. |
| **Mega Stacks** | `1.0.0` (via Sinytra Connector) | On `1.20.1` Forge, early `LoadingModList` provider negotiation delegates NBT `Count`, packet `megastacks:count`, creative-slot limit, and Pack Mule capacity while keeping durability, locks, and drop recovery active. Inspect live status via `/skills locks representation`. On dedicated Forge `1.20.1` servers under Sinytra Connector `1.0.0-beta.48`, Connector suppresses `BuiltInRegistries.freeze()`, preventing Mega Stacks `1.0.0`'s `SimpleRegistryMixin` from applying server-side stack limits automatically at boot; admins should run `/megastacks reload` after server startup if `/megastacks selftest` reports `Limits applied` failed. *(On `1.21.1` NeoForge, Mega Stacks `1.0.0` falls back under the `UNSUPPORTED_OVERLAP` safeguard rather than delegating.)* |
| **Inventory Tabs / Legendary Tabs / L2Tabs** | Current 1.20.1 builds (`l2tabs` 3 on 1.21.1) | Supports Shift-drag / Shift-right-click tab-strip repositioning and avoids overlapping recipe book / potion HUDs. |
| **ParCool** | `4.0.2.0` (`1.20.1` Forge & `1.21.1` NeoForge `2.4.8`) | Transfers ParCool Skill Tree XP/UI into Runic Skills cleanly (`22` action perks, `3` passives, gear locks); turning `enableParCoolIntegration = false` and running `/skillsreload` restores native ParCool unlocks live, and `parcool:hunger` / `parcool:none` modes automatically hide stamina passives. |

---

## 1.21.1 NeoForge Port Notes (`2.4.8`)

The companion **1.21.1 NeoForge (`2.4.8`)** release reaches full parity through the **2.4.8** feature line—including **549 perks**, **41 passives**, **115 Powers**, the **redesigned Runic Powers UI** (`PowersIconButton` / `PowersScreen` atlas), **ParCool `4.0.2.0`** Skill Tree integration, `OreDetectorRenderer` throttle fix, expanded Iron's Spells addon affinities/`spell_focus` entries, and `DeeperDarkerLockRules` / `IceAndFireIntegration` parity—while translating Forge capabilities and events to NeoForge `21.1` data attachments and typed `CustomPacketPayload` networking (`PROTOCOL_VERSION = 21`). Only `2.4.9` refinements remain Forge-only so far.

### Automatic Forge 1.20.1 World Migration (`LegacyForgeImport`)

Loading an older **1.20.1 Forge** world in **1.21.1 NeoForge** runs automatic one-way migration cleanly on login:

- Reads legacy `ForgeCaps["runicskills:skills"]` and Runic-owned `ForgeData` into NeoForge data attachments.
- Preserves **Pack Mule** oversized stacks (`>99`) written alongside vanilla's 1.21 `99`-clamped stack count via the `runicskills:count` custom component tag.
- Sweeps legacy UUID attribute modifiers across via **attribute migration v3** to NeoForge `ResourceLocation`-keyed attribute modifiers so duplicate modifiers never stack.

### Mod ID Changes & Loader Adjustments on 1.21.1

| System | 1.20.1 Forge | 1.21.1 NeoForge |
| :--- | :--- | :--- |
| **Apothic Attributes** | `attributeslib` | **`apothic_attributes`** |
| **Spartan Weaponry** | `spartanweaponry` + Two-Handed trait | **`spartan_weaponry_unofficial`** (no Two-Handed trait; **Titan's Grip** integrates via **Better Combat `2.4.0`**) |
| **Inventory Tabs** | Inventory Tabs / Legendary Tabs | **`l2tabs` `3`** (`l2library` `3.0.6+`) |
| **CustomNPCs** | Classic Forge build | **`customnpcs` Unofficial** |
| **KubeJS** | `2001.6.5+` (`/kubejs reload server_scripts`) | **`2101.7.2`** (reloads via `/kubejs reload server-scripts` with hyphen) |
| **Integration Diagnostics** | `/skills integrations status\|validate\|dump` | Adds **`/skills integrations report`** (`debug/runicskills-integration-status.json`) |
| **Tinkers Command** | Full focus/inspect/compat handlers | `/skills tinkers ...` remains parseable but reports Tinkers as **`EXCLUDED`** |
| **Recent Features Note** | `2.4.9` (ParCool `4.0.2.0` Skill Tree, `OreDetectorRenderer` fix, expanded ISS addon affinities + `legendary_spellbooks:annihilation`, Mega Stacks `1.0.0`, `2.4.7` redesigned Powers UI, casting-implement keybind locks, `"godforged"` Trophy Hunter, Ars Tier `1/12/22` floors, Apotheosis Enchanting Lore perks, Immersive Convergence & Numismatic Haggler parity) | `2.4.8` (full `2.4.1`–`2.4.8` parity including `PowersScreen` atlas UI, ParCool `4.0.2.0`, ISS addon affinities, `"godforged"`, `UNSUPPORTED_OVERLAP` stack-count safeguard, and `PROTOCOL_VERSION = 21`; `2.4.9` refinements remain Forge-only so far) |

### Omitted Mod Families on 1.21.1 (`OMITTED_INTEGRATION`)

Mod families without native 1.21.1 NeoForge ports stay registered safely as **`OMITTED_INTEGRATION`** in `2.4.8`:

- **Tinkers' Construct** & its 6 add-ons (`TCIntegrations`, `Levelling`, `Delight`, `Advanced`, `Thinking`, `Jewelry`)
- **Immersive Series** (`Immersive Smithing`, `Tanning`, `Enchanting`, `Jewelry`, `Apotheosis`)
- **T.O. Magic 'n Extras** (`traveloptics`)
- **Jewelcraft**, **MoreVanillaArmor**, **Saints' Dragons**, **Stalwart Dungeons**, **Jet and Elia's Armors**, **Epic Knights** add-ons (`Japanese Armory`, `Ice and Fire`), and **Spartan Weaponry add-ons**

> [!NOTE]
> Previously earned skill points, levels, or dormant perk/Power entries referencing omitted 1.20.1 integrations are preserved in save data (`OMITTED_INTEGRATION`) rather than purged, keeping worlds safe across cross-version port updates.

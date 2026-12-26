# Runic Skills — Public Event API

Eight events live on the gameplay event bus — **`MinecraftForge.EVENT_BUS`** on **1.20.1 Forge** and **`NeoForge.EVENT_BUS`** on **1.21.1 NeoForge**: seven `PlayerEvent` subclasses plus `BlockBreakCommittedEvent`, which extends `Event` directly (`net.minecraftforge.eventbus.api.Event` on Forge / `net.neoforged.bus.api.Event` on NeoForge). Cancellable events use `@Cancelable` on Forge and implement `net.neoforged.bus.api.ICancellableEvent` on NeoForge. Subscribers can observe and (where applicable) cancel skill-level-ups, passive-level changes, perk toggles, title unlocks, Power procs, and committed block breaks, and observe respecs.

| Event | Cancelable | Fires from | Fields |
|---|---|---|---|
| [`SkillLevelUpEvent`](../src/main/java/com/otectus/runicskills/event/SkillLevelUpEvent.java) | ✅ | `ProgressionService.setSkillLevel`, after clamping and before mutation — so it covers the screen, the level-up packet **and** the admin commands, which used to write straight into the capability. The KubeJS server post follows this event and is also cancelable. | `Skill skill`, `int oldLevel`, `int newLevel` |
| [`PassiveLevelUpEvent`](../src/main/java/com/otectus/runicskills/event/PassiveLevelUpEvent.java) | ✅ | `AdjustPassiveSP.handle` after validation, before mutation | `Passive passive`, `int oldLevel`, `int newLevel` |
| [`PerkToggleEvent.Pre`](../src/main/java/com/otectus/runicskills/event/PerkToggleEvent.java) | ✅ | `TogglePerkSP.handle` after built-in validation, before rank/cooldown write | `Perk perk`, `int oldRank`, `int newRank`, `boolean wasEnabled`, `boolean isEnabled` |
| [`PerkToggleEvent.Post`](../src/main/java/com/otectus/runicskills/event/PerkToggleEvent.java) | ❌ | after rank/cooldown write, before client sync | (same as Pre) |
| [`TitleEarnedEvent`](../src/main/java/com/otectus/runicskills/event/TitleEarnedEvent.java) | ❌ | `Title.setRequirement` when `unlockTitle` flips false→true | `Title title` |
| [`PowerProcEvent`](../src/main/java/com/otectus/runicskills/event/PowerProcEvent.java) | ❌ | `PowerDispatch.fireProc`, **after** the Power's behaviour has committed | `Power power`, `Entity target` (nullable), `Vec3 origin`, `int variant`, `int intensity`, `boolean critical`, `boolean ownerOnly` |
| [`RespecEvent`](../src/main/java/com/otectus/runicskills/event/RespecEvent.java) | ❌ | `RespecCommand.respec`, **after** every skill is reset to 1, perk ranks and passives to 0 and Power slots and cooldowns cleared, and **before** the attribute pass and the client sync — so a subscriber that restores a grant (a class layer's starting levels and perks) is carried by the same sync. Since 2.4.0. | (none beyond the player) |
| [`BlockBreakCommittedEvent`](../src/main/java/com/otectus/runicskills/common/actions/BlockBreakCommittedEvent.java) | ❌ | `ServerPlayerGameMode.destroyBlock` after the block is removed and `Block.playerDestroy` has run (loot is dropped); also from native area-harvest children in `ToolHarvestLogic.breakBlock` via the Tinkers' Construct integration | `ServerLevel level`, `BlockPos pos` (immutable), `BlockState state` (pre-removal), `ServerPlayer player`, `ItemStack tool` (copy, pre-damage) |

## Cancellation semantics

When a `Pre` or level-up event is cancelled:
- **`SkillLevelUpEvent`** — increment is aborted. XP is not consumed (the bypass happens before the XP deduction). No `SyncSkillCapabilityCP` is sent. Client UI continues showing the pre-attempt state.
- **`PassiveLevelUpEvent`** — both up and down directions; subscribers should filter on `newLevel > oldLevel` if they only want one direction. Attribute reconciliation is skipped on cancel.

  **Changed in 2.0.0.** It used to fire once per level crossed, because the screen sent one packet
  per level and the server applied them one at a time — which the rate limiter then silently
  discarded all but the first of. `AdjustPassiveSP` carries a signed amount and the server applies
  it atomically, so the event now fires **once per accepted request**, with `oldLevel` and
  `newLevel` spanning the whole move. A subscriber counting events to count levels needs
  `newLevel - oldLevel` instead.
- **`PerkToggleEvent.Pre`** — rank change and cooldown application are both skipped. A `SyncSkillCapabilityCP` resynchronizes the client to undo any optimistic UI state. Repeated no-op requests (`0 -> 0` or `1 -> 1`), negative/out-of-range rank requests, and reentrant toggles during an in-flight `Pre`/`Post` callback are rejected before firing `Pre`, guaranteeing exact once-only state transitions.

Subscribers should treat cancellation as authoritative: don't queue follow-up packets from a cancelled handler.

## Example — Java mod subscriber

On **1.20.1 Forge**:

```java
@Mod.EventBusSubscriber(modid = "myaddon", bus = Mod.EventBusSubscriber.Bus.FORGE)
public class MyAddon {
    @SubscribeEvent
    public static void onSkillUp(SkillLevelUpEvent event) {
        Player player = event.getEntity();
        if (event.getSkill() == RegistrySkills.STRENGTH.get() && event.getNewLevel() >= 32) {
            player.sendSystemMessage(Component.literal("Strength capped!"));
        }
    }

    @SubscribeEvent
    public static void onPerkToggle(PerkToggleEvent.Pre event) {
        // Reject Wisdom-tree perks on weekends (silly example)
        if (event.getPerk().getSkill() == RegistrySkills.WISDOM.get()
                && LocalDate.now().getDayOfWeek().getValue() >= 6) {
            event.setCanceled(true);
        }
    }
}
```

On **1.21.1 NeoForge**, replace the class annotation with `@EventBusSubscriber(modid = "myaddon", bus = EventBusSubscriber.Bus.GAME)` (using `net.neoforged.fml.common.EventBusSubscriber` and `net.neoforged.bus.api.SubscribeEvent`); event names, getters, and `event.setCanceled(true)` are identical.

## Addon Hooks (`2.4.0+`)

Addon mods (such as a class layer) can also install O(1) static hooks during mod construction without Runic Skills depending on the addon. Every hook fails open to stock configuration if it throws:

- **`SkillCapHooks`** (`com.otectus.runicskills.common.progression.SkillCapHooks`): `skillCapBonus` (`ToIntBiFunction<Player, Skill>`), `globalCapBonus` (`ToIntFunction<Player>`), and `earnedLevelAdjust` (`ToIntFunction<Player>`) for per-player skill/global cap extensions and free-level budget exclusions.
- **`ContentGateHooks`** (`com.otectus.runicskills.registry.ContentGateHooks`): `perkAvailable` (`BiPredicate<Player, Perk>`) and `powerAvailable` (`BiPredicate<Player, Power>`) for per-player perk/Power visibility and eligibility gating.
- **`ProgressionHooks`** (`com.otectus.runicskills.common.progression.ProgressionHooks`): `serverLevelUpVeto`, `clientLevelUpVeto`, and `levelUpDiscount` (`ToDoubleBiFunction<Player, Skill>`, summed with perk discounts up to the 90% ceiling).
- **`Availability.declare`** (`com.otectus.runicskills.registry.availability.Availability`, `2.5.3+`): `declare(FeatureKind kind, ResourceLocation id, Supplier<FeatureAvailability> check)` adds a server-wide condition to a perk, passive, Power or title. Return `null` while it is met, or for example `FeatureAvailability.unavailable(Reason.MISSING_MOD, "My Mod")` when it is not. A declaration can only take a feature away. The feature is then hidden, cannot be selected, has no effect, and is suspended for players who own it. Use `ContentGateHooks` instead for conditions that differ between players.
- **`Availability.of(perk | passive | power | title)`** (`2.5.3+`): the single answer to whether a feature works here, with `usable()`, `isNative()`, `isFallback()` and a localized `describe()`. See [Feature Availability](FEATURE_AVAILABILITY.md).
- **`ProgressionService.Cause.CLASS`**: skill grants originating from a class layer (bypasses the global budget like `COMMAND` and surfaces as `event.cause === 'class'` in KubeJS).

## Example — KubeJS script (server_scripts/)

Since 2.0.5, Runic Skills posts its own custom event to KubeJS server_scripts, where a cancellation is authoritative and charges no XP. See [`docs/KUBEJS.md`](KUBEJS.md) for the full reference:

```js
RunicSkillsEvents.skillLevelUp(event => {
    if (event.cause !== 'purchase') return;  // Let ops use /skills
    if (event.skill.name === 'magic' && event.newLevel > 30) {
        event.deny('Magic is capped at 30');
    }
})
```

This is the supported KubeJS route. The old `ForgeEvents` bridge is not available in server_scripts.

## Advancement criteria (quest-pack integration)

Three vanilla-style advancement criteria, registered on every install whether or not Tinker's
Construct is present (`common/advancements/RunicCriteriaTriggers.java`, registered from
`FMLCommonSetupEvent` via `enqueueWork` — `RunicSkills.java:220-222`). They are fired from the
committed, once-per-take points inside the Tinkers' station bridge, never from a preview, a quote,
or a hopper transfer, so a server without Tinkers' Construct registers all three and simply never
fires them.

| Criterion id | Fires when |
|---|---|
| `runicskills:tinker_assembly` | A native Tinkers' tool is assembled at a station (`TConstructStationBridge.onStationCraft`, on `CraftOperationKind.ASSEMBLY`) |
| `runicskills:tinker_paid_repair` | A native station repair actually restores durability, paid for with materials (same call site, on `CraftOperationKind.REPAIR` with `nativeRestored > 0`) |
| `runicskills:great_work` | The Great Work Power's three distinct station operations (assembly, repair, cast) all complete inside its window (`TConstructPowerDispatcher.greatWorkStep`, on the Power proccing) |

Each takes the same optional `item` condition as any vanilla `ItemPredicate` criterion:

```json
"criteria": {
  "first_tool": {
    "trigger": "runicskills:tinker_assembly",
    "conditions": { "item": { "items": ["tconstruct:pickaxe"] } }
  }
}
```

This mod ships no advancement of its own against these criteria — they exist for a quest pack to
build on. See [`KUBEJS.md`](KUBEJS.md#tinkers-construct-tinkering-events) for the KubeJS-side
`tinkerOperationCheck` / `tinkerOperationCompleted` / `tinkerToolLevelChanged` events, which observe
the same station operations from scripts rather than from advancement files.

## Stability commitment

The first four events are public API since 1.2.0; `PowerProcEvent` since 2.0.1; `RespecEvent` since 2.4.0. The class signatures
(fields, getters, `@Cancelable` status) won't change across minor versions. Field semantics (when the
event fires, what mutation has happened) won't change without a `CHANGELOG` migration note. Removal
would require a major version bump.

**`PassiveLevelUpEvent`'s firing semantics did change in 2.0.0** — see the note above. It carried a
`CHANGELOG` entry, which is what that commitment requires, but it is the kind of change to read for
before upgrading a subscriber.

If you need a new event surface that doesn't exist yet, open an issue at [github.com/otectus/runic-skills/issues](https://github.com/otectus/runic-skills/issues).

---

## Network protocol and packets

The mod syncs gameplay state to clients via a versioned custom network channel (`PROTOCOL_VERSION`). Clients on a mismatched protocol version are refused at join with a named error. The current protocol version is **`22`** on **1.20.1 Forge** (`2.5.3`) and **`23`** on **1.21.1 NeoForge** (`2.5.3`), paired with the early **`runicskills:stack_wire`** handshake channel (`2.5.1+`) on both loaders; the version matrix in [`../README.md`](../README.md#version-matrix) lists release mappings.

### Protocol 22 / 23 (`2.5.3` Forge / `2.5.3` NeoForge)

- Adds `FeatureAvailabilityCP`. The server sends the perks, passives, Powers and titles that are not running natively, each with its reason, at login and after `/skillsreload` and `/reload`. The client only displays this; every request is checked again on the server. The `runicskills:stack_wire` handshake is unchanged.

### Protocol 21 / 22 (`2.5.2` Forge / `2.5.2` NeoForge)

- **Protocol `21` (`2.5.2` Forge) & Protocol `22` (`2.5.2` NeoForge):** Expands the `GameplayConfigSnapshot` schema (`GameplayConfigCP`) with `enableEpicFightIntegration` and `epicFightCompatibilityDiagnostics`, while retaining existing `SyncSkillCapabilityCP` `perkCooldowns` transport for `perkSwapCooldownTicks` countdowns and the early `runicskills:stack_wire` stack-representation handshake introduced in `2.5.1`.

### Protocol 20 / 21 (`2.4.3`–`2.5.1` Forge / `2.4.6`–`2.5.1` NeoForge)

- **Protocol `20` (`2.4.3`–`2.5.1` Forge):** Expands `GameplayConfigCP` with live-synced ParCool 4.x Skill Tree integration flags and passives (`enableParCoolIntegration`, `enableParCoolActionGating`, `parcoolEnforceSkillTreePrerequisites`, `parcoolPerksCountTowardBudget`, `enableParCoolLockItems`, stamina/speed passives). `2.5.1` adds the early `runicskills:stack_wire` handshake channel alongside protocol `20`.
- **Protocol `21` (`2.4.6`–`2.5.1` NeoForge):** Updates NeoForge's typed `CustomPacketPayload` sync payloads to include ParCool 4.x Skill Tree integration configuration fields; `2.5.1` (and the `2.4.9` CurseForge build) adds the early `runicskills:stack_wire` configuration handshake.

### Protocol 13 (2.1.0): Mining prediction

`TConstructMiningCP` sends the server's temporary mining-speed bonus and its selected hotbar slot
to that player. The client uses the bounded snapshot for block-breaking prediction; it cannot
request or authorize a bonus. Protocol 12 peers are refused during channel negotiation.

### Protocol 12 (2.0.7+): Workshop networking

Three packets for Tinkers' Construct workshop focus, added in 2.0.7:

| Packet | Direction | Purpose |
|---|---|---|
| `WorkshopFocusSP` | Client → Server | Player requests to focus a controller, associate a casting block, or release their focus |
| `WorkshopStatusCP` | Server → Client | Server sends the player's current focus status (controller position, remaining time, bonus %, etc.), at most twice per second |
| `StationQuoteCP` | Server → Client | Server sends a preview of what the player would receive from the station they are looking at, only when inputs or result change |

**Validation rules for `WorkshopFocusSP` (server-side):**
- Sender must be a real player and rate-limited (one per ~250ms).
- The container ID must match the player's currently open menu.
- The revision token must match the player's current focus token.
- Only after token validation does the server check world state: distance (before chunk loads), chunk-loaded state (before Tinkers' type checks).
- A packet that names a coordinate outside chunk-loaded space is refused without the server ever asking whether that chunk should exist.

The two client-bound packets carry presentation data only — quotes and focus status — never authorization. Taking a crafted item or modifying a focus goes through the native menus and the server-authoritative control flow.

### Protocol evolution

| Version | Release | Added / Changed |
|---|---|---|
| `23` | `2.5.3` (NeoForge) | `FeatureAvailabilityCP` syncs feature availability from the server |
| `22` | `2.5.3` (Forge) / `2.5.2` (NeoForge) | Forge `2.5.3` adds `FeatureAvailabilityCP`; NeoForge `2.5.2`: typed NeoForge `CustomPacketPayload` config sync adds Epic Fight interoperability fields (`enableEpicFightIntegration`, `epicFightCompatibilityDiagnostics`) |
| `21` | `2.5.2` (Forge) / `2.4.6`–`2.5.1` (NeoForge) | Forge `2.5.2` adds Epic Fight config sync fields; NeoForge `2.4.6`–`2.5.1` added ParCool 4.x fields (`2.5.1` added `runicskills:stack_wire` handshake) |
| `20` | `2.4.3`–`2.5.1` (Forge) | `GameplayConfigCP` gains live-synced ParCool Skill Tree integration settings (`2.5.1` added `runicskills:stack_wire` handshake) |
| `19` | `2.3.0`–`2.4.2` | Synced configuration gains Immersive Crafting Suite toggles and tunables |
| `18` | `2.2.1`–`2.2.2` | `ConfigSyncCP` atomically carries action-scoped gate rules and independent legacy fallbacks |
| `17` | `2.2.1` (internal) | `LockAction` gains `CAST` and block actions (`StackRequirementsCP` ordinal bump); adds `TitansGripSyncCP` |
| `16` | `2.2.0` | Integer stack counts (`MixFriendlyByteBuf`), `ConfigSyncCP`, `InspectStackSP`, `StackRequirementsCP` |
| `15` | `2.1.2` | `SkillVisualsSyncCP` (authoritative skill artwork snapshots) |
| `14` | `2.1.1` | Four-mod config fields, `IntegrationStatusCP`, `GuardStateCP`, `TideJournalSP` / `TideJournalCP` |
| `13` | `2.1.0` | `TConstructMiningCP` for client block-breaking prediction with Tinkers' bonuses |
| `12` | `2.0.7` | `WorkshopFocusSP`, `WorkshopStatusCP`, `StationQuoteCP` |
| `11` | `2.0.1`–`2.0.6` | `PowerOverridesSyncCP`, `PowerProcCP`, `PowerEquipSP`; `GameplayConfigCP` generated payload; `AdjustPassiveSP` |
| `10` | `2.0.0` | Replaced `CommonConfigSyncCP` / `DynamicConfigSyncCP`; `SyncSkillCapabilityCP` uses length-bounded `ResourceLocation`s |
| `9` | `1.7.0`–`1.9.x` | Passive-level arrays moved from packed strings to length-prefixed varints |

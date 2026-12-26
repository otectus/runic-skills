# Runic Skills — Public Event API (NeoForge 1.21.1)

Eight events live on the **NeoForge game event bus** (`NeoForge.EVENT_BUS`): seven `PlayerEvent` subclasses plus `BlockBreakCommittedEvent`, which extends `net.neoforged.bus.api.Event` directly rather than `PlayerEvent`. Cancellable events implement `net.neoforged.bus.api.ICancellableEvent`. Subscribers can observe and (where applicable) cancel skill-level-ups, passive-level changes, perk toggles, title unlocks, Power procs, and committed block breaks, and observe respecs.

| Event | Cancelable | Fires from | Fields |
|---|---|---|---|
| [`SkillLevelUpEvent`](../src/main/java/com/otectus/runicskills/event/SkillLevelUpEvent.java) | ✅ | `ProgressionService.setSkillLevel`, after clamping and before mutation — so it covers the screen, the level-up packet **and** the admin commands, which used to write straight into the capability. The KubeJS server post follows this event and is also cancelable. | `Skill skill`, `int oldLevel`, `int newLevel` |
| [`PassiveLevelUpEvent`](../src/main/java/com/otectus/runicskills/event/PassiveLevelUpEvent.java) | ✅ | `AdjustPassiveSP.handle` after validation, before mutation | `Passive passive`, `int oldLevel`, `int newLevel` |
| [`PerkToggleEvent.Pre`](../src/main/java/com/otectus/runicskills/event/PerkToggleEvent.java) | ✅ | `TogglePerkSP.handle` after built-in validation, before rank/cooldown write | `Perk perk`, `int oldRank`, `int newRank`, `boolean wasEnabled`, `boolean isEnabled` |
| [`PerkToggleEvent.Post`](../src/main/java/com/otectus/runicskills/event/PerkToggleEvent.java) | ❌ | after rank/cooldown write, before client sync | (same as Pre) |
| [`TitleEarnedEvent`](../src/main/java/com/otectus/runicskills/event/TitleEarnedEvent.java) | ❌ | `Title.setRequirement` when `unlockTitle` flips false→true | `Title title` |
| [`PowerProcEvent`](../src/main/java/com/otectus/runicskills/event/PowerProcEvent.java) | ❌ | `PowerDispatch.fireProc`, **after** the Power's behaviour has committed | `Power power`, `Entity target` (nullable), `Vec3 origin`, `int variant`, `int intensity`, `boolean critical`, `boolean ownerOnly` |
| [`RespecEvent`](../src/main/java/com/otectus/runicskills/event/RespecEvent.java) | ❌ | `RespecCommand.respec`, **after** every skill is reset to 1, perk ranks and passives to 0 and Power slots and cooldowns cleared, and **before** the attribute pass and the client sync — so a subscriber that restores a grant (a class layer's starting levels and perks) is carried by the same sync. Since 2.4.0. | (none beyond the player) |
| [`BlockBreakCommittedEvent`](../src/main/java/com/otectus/runicskills/common/actions/BlockBreakCommittedEvent.java) | ❌ | `ServerPlayerGameMode.destroyBlock` after the block is removed and `Block.playerDestroy` has run (loot is dropped) | `ServerLevel level`, `BlockPos pos` (immutable), `BlockState state` (pre-removal), `ServerPlayer player`, `ItemStack tool` (copy, pre-damage) |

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

```java
@EventBusSubscriber(modid = "myaddon", bus = EventBusSubscriber.Bus.GAME)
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

## Addon Hooks (`2.4.0+`)

Addon mods can also install O(1) static hooks during mod construction without Runic Skills depending on the addon (every hook fails open to stock configuration if it throws):

- **`SkillCapHooks`** (`com.otectus.runicskills.common.progression.SkillCapHooks`): `skillCapBonus`, `globalCapBonus`, and `earnedLevelAdjust`.
- **`ContentGateHooks`** (`com.otectus.runicskills.registry.ContentGateHooks`): `perkAvailable` and `powerAvailable`.
- **`ProgressionHooks`** (`com.otectus.runicskills.common.progression.ProgressionHooks`): `serverLevelUpVeto`, `clientLevelUpVeto`, and `levelUpDiscount`.
- **`Availability.declare`** (`com.otectus.runicskills.registry.availability.Availability`, `2.5.3+`): `declare(FeatureKind kind, ResourceLocation id, Supplier<FeatureAvailability> check)` adds a server-wide condition to a perk, passive, Power or title. Return `null` while it is met, or for example `FeatureAvailability.unavailable(Reason.MISSING_MOD, "My Mod")` when it is not. A declaration can only take a feature away. The feature is then hidden, cannot be selected, has no effect, and is suspended for players who own it. Use `ContentGateHooks` instead for conditions that differ between players.
- **`Availability.of(perk | passive | power | title)`** (`2.5.3+`): the single answer to whether a feature works here, with `usable()`, `isNative()`, `isFallback()` and a localized `describe()`. See [Feature Availability](FEATURE_AVAILABILITY.md).
- **`ProgressionService.Cause.CLASS`**: class-layer grants bypassing the global cap (`event.cause === 'class'` in KubeJS).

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

This is the supported KubeJS route.

## Advancement criteria (quest-pack integration)

Three vanilla-style advancement criteria remain registered on NeoForge 1.21.1 (`common/advancements/RunicCriteriaTriggers.java`) for datapack and world-upgrade compatibility, though they do not fire on this edition because Tinkers' Construct is omitted (`OmittedIntegrations.TINKERS`):

| Criterion id | Purpose on Forge 1.20.1 (dormant on 1.21.1 NeoForge) |
|---|---|
| `runicskills:tinker_assembly` | Native Tinkers' tool assembly at a station |
| `runicskills:tinker_paid_repair` | Native paid station repair restoring durability |
| `runicskills:great_work` | The Great Work Power completing its three distinct station operations |

## Stability commitment

The first four events are public API since 1.20.1 `1.2.0`; `PowerProcEvent` since `2.0.1`; `RespecEvent` since `2.4.0`. The class signatures (fields, getters, cancellability) won't change across minor versions. Field semantics (when the event fires, what mutation has happened) won't change without a `CHANGELOG` migration note. Removal would require a major version bump.

**`PassiveLevelUpEvent`'s firing semantics did change in 2.0.0** — see the note above.

If you need a new event surface that doesn't exist yet, open an issue at [github.com/otectus/runic-skills/issues](https://github.com/otectus/runic-skills/issues).

---

## Network protocol and packets

The NeoForge 1.21.1 edition syncs gameplay state to clients via typed NeoForge `CustomPacketPayload` channels (`RegisterPayloadHandlersEvent`, required). Clients without Runic Skills, on a mismatched protocol version, or using a mismatched stack-count provider are refused during configuration before play packets exchange. The current protocol version on **1.21.1 NeoForge** is **`23`** (since `2.5.3`, paired with the early `runicskills:stack_wire` configuration handshake); the version matrix in [`../README.md`](../README.md#version-matrix) lists which releases use which protocol.

### Protocol evolution (NeoForge 1.21.1 edition)

| Version | Release | Added / Changed |
|---|---|---|
| `23` | `2.5.3` | `FeatureAvailabilityCP` sends the perks, passives, Powers and titles that do not run natively, with the reason, at login and after `/skillsreload` and `/reload` |
| `22` | `2.5.2` | `ConfigSyncCP` adds Epic Fight interoperability config fields (`enableEpicFightIntegration`, `epicFightCompatibilityDiagnostics`); retains `runicskills:stack_wire` configuration handshake |
| `21` | `2.4.6`–`2.5.1` | Adds live-synced ParCool integration fields (`2.4.6+`) and early `runicskills:stack_wire` configuration handshake (`2.4.9`/`2.5.1`) |
| `20` | `2.4.1` | Initial NeoForge 1.21.1 typed-payload protocol (merges `GameplayConfigCP` into chunked `ConfigSyncCP`; omits Tinkers'/Immersive-only packets) |

# KubeJS integration

Runic Skills posts progression events to KubeJS server and client scripts, so you can observe or gate skill level-ups — including advancement-based progression rules.

## Supported versions

- **Minecraft 1.20.1 (Forge):** KubeJS `2001.6.5-build.14` and later (compiled against `build.14`; tested through `build.26`).
- **Minecraft 1.21.1 (NeoForge):** KubeJS `2101.7.2-build.381` and later (with Rhino `2101.2.7-build.85+`). Event group names, bindings (`ValueType`, `Skill`), and fields are identical across both loaders; note the hyphenated reload command below.

> [!NOTE]
> The KubeJS plugin registers the `ValueType` and `Skill` bindings and the `RunicSkillsEvents` event group (`skillLevelUp`, `tinkerOperationCheck`, `tinkerOperationCompleted`, `tinkerToolLevelChanged`). It does **not** register custom skills/perks/passives or item locks — manage equipment locks in `config/RunicSkills/runicskills.lockItems.json5`, via `/registeritem`, or with datapack rules under `data/<ns>/runicskills/gates/*.json` (see [Pack Authors & Datapacks](PACK_AUTHORS.md)).

## server_scripts vs client_scripts

**Progression rules belong in server_scripts.** The server post to `RunicSkillsEvents.skillLevelUp` is authoritative: a cancellation prevents the skill from rising, the player is charged no XP, and a denial message is sent once to chat. Client-side cancellation only stops the GUI from sending its packet and is not authority — another client, a command, or a hand-sent packet bypasses it. Observing progression for logging or UI purposes can live in client_scripts, but enforcement goes on the server.

> **⚠️ Security reminder:** gates you write in scripts can be worked around by hand-sent packets unless they run on the server. Only server_scripts are authoritative.

## Skill level-up event

Listen for a player levelling a skill:

```js
RunicSkillsEvents.skillLevelUp(event => {
    if (event.serverSide) {
        console.info(`${event.player.name.string} leveled ${event.skill.name} to ${event.newLevel}`)
    }
})
```

## Event fields

The event carries these fields and methods:

| Field | Type | Notes |
| --- | --- | --- |
| `event.player` | Player | the player who is leveling |
| `event.skill` | Skill | the skill being leveled |
| `event.skill.name` | string | registry name of the skill (`strength`, `dexterity`, etc.) |
| `event.oldLevel` | int | the player's current level before this attempt |
| `event.newLevel` | int | the level they would reach if allowed |
| `event.cause` | string | why it is changing: `purchase` (player clicked), `command`, `class` (a class layer such as RunicClasses granting or removing its starting levels; since 2.4.0), or `respec` (reserved for future use) |
| `event.serverSide` | boolean | true on the server post, false on the client convenience post |
| `event.clientSide` | boolean | true on the client convenience post, false on the server post |
| `event.setCanceled(true)` | void | cancel the level-up (American spelling) |
| `event.setCancelled(true)` | void | cancel the level-up (British spelling) |
| `event.cancel()` | void | cancel the level-up (KubeJS spelling) |
| `event.cancel('reason')` | void | cancel and set the denial message shown to the player |
| `event.deny('reason')` | void | cancel and set the denial message (preferred spelling) |
| `event.hasAdvancement(id)` | boolean | whether the player has completed the advancement (server-side only) |
| `event.getAdvancementProgress(id)` | double | completion fraction 0.0–1.0 (server-side only) |
| `event.getCompletedAdvancementCriteria(id)` | int | how many criteria the player has met (server-side only) |
| `event.getTotalAdvancementCriteria(id)` | int | how many criteria the advancement has (server-side only) |
| `event.completedAdvancementCount` | int | how many advancements with a display the player has completed, recipes excluded (server-side only) |

**Zero-argument getters are exposed as properties:** scripts read `event.cause`, `event.serverSide`, `event.completedAdvancementCount` without parentheses.

## Cancellation

Three different ways to cancel all do the same thing:

```js
RunicSkillsEvents.skillLevelUp(event => {
    // All three are equivalent:
    event.setCanceled(true);           // American spelling
    event.setCancelled(true);          // British spelling
    event.cancel();                    // KubeJS native
    event.cancel('reason here');       // with a message
    event.deny('reason here');         // preferred spelling with a message
})
```

When cancelled:
- The skill level does not rise.
- The player is charged **zero XP**.
- If a message was supplied (via `deny()` or `event.cancel('...')`), it is sent once to the player's chat on the server post only.

## Advancement helpers

The `hasAdvancement`, `getAdvancementProgress`, and criteria helpers query the server's loaded advancement registry and return their safe defaults on the client post (false / 0 / 0.0), since the client's advancement registry is a partial copy. A malformed or unknown advancement id returns the safe value and logs once at DEBUG without crashing — type a typo in a script and the level-up proceeds while the typo goes to `logs/kubejs/server.log`.

Example:

```js
RunicSkillsEvents.skillLevelUp(event => {
    if (!event.serverSide || event.cause !== 'purchase') return;
    
    if (!event.hasAdvancement('minecraft:adventure/kill_a_mob')) {
        event.deny('You must kill a mob first');
    }
})
```

## Example: specific advancement gate

```js
// kubejs/server_scripts/runicskills_gates.js
RunicSkillsEvents.skillLevelUp(event => {
    // Only gate purchases, not admin commands
    if (event.cause !== 'purchase') return;
    
    const skill = event.skill.name;
    const level = event.newLevel;
    
    if (skill === 'strength') {
        if (level >= 5 && !event.hasAdvancement('minecraft:adventure/kill_a_mob')) {
            event.deny('Strength 5 requires: Kill a Mob');
        }
        if (level >= 10 && !event.hasAdvancement('minecraft:adventure/kill_all_mobs')) {
            event.deny('Strength 10 requires: Monsters Hunted');
        }
    }
    
    if (skill === 'fortune') {
        if (level >= 5 && !event.hasAdvancement('minecraft:story/iron_tools')) {
            event.deny('Fortune 5 requires: Getting an Upgrade');
        }
        if (level >= 10 && !event.hasAdvancement('minecraft:story/mine_diamond')) {
            event.deny('Fortune 10 requires: Mine Diamond');
        }
    }
})
```

## Example: advancement-count gate

```js
// Require a certain number of advancements to level up
RunicSkillsEvents.skillLevelUp(event => {
    if (event.cause !== 'purchase') return;
    
    const required = (event.newLevel - 1) * 2;  // level 5 needs 8 advancements
    const completed = event.completedAdvancementCount;
    
    if (completed < required) {
        event.deny(`You need ${required} advancements, you have ${completed}`);
    }
})
```

## Example: partial advancement progress

```js
// Gate on partial progress through an advancement
RunicSkillsEvents.skillLevelUp(event => {
    if (event.cause !== 'purchase') return;
    
    if (event.skill.name === 'endurance' && event.newLevel >= 10) {
        const progress = event.getAdvancementProgress('minecraft:adventure/adventuring_time');
        if (progress < 0.5) {
            event.deny(`Endurance 10 requires 50% of Adventuring Time (you have ${Math.round(progress * 100)}%)`);
        }
    }
})
```

## Admin-command behavior

A filter on `event.cause === 'purchase'` lets operators use `/skills` without triggering progression gates:

```js
RunicSkillsEvents.skillLevelUp(event => {
    if (event.cause !== 'purchase') return;  // Ops bypass via /skills
    
    // Your gate here
    event.deny('gate reason');
})
```

Omitting the filter makes admin commands obey the gate too:

```js
RunicSkillsEvents.skillLevelUp(event => {
    // This gate applies to /skills commands as well
    event.deny('gate reason');
})
```

Be careful not to lock yourself out — make sure you can still run `/skills <yourself> <skill> set 1` to reset.

The `respec` cause is reserved in the enum (nothing constructs it yet), so scripts written to switch on the cause will not break when a respec hook appears. The `class` cause (2.4.0) is posted when a class layer raises a class stat to its starting level on class selection or after a respec; it bypasses the global level budget like `command`, and a script that gates only `purchase` leaves it alone.

## Reloading scripts

- **1.20.1 Forge (KubeJS 6 / `2001`):** `/kubejs reload server_scripts`
- **1.21.1 NeoForge (KubeJS 7 / `2101`):** `/kubejs reload server-scripts` *(hyphenated)*

Expect the output to report 0 errors; if there are errors, check `logs/kubejs/server.log` for the syntax error or runtime failure.

## ProbeJS

Run `/probejs dump` to generate type stubs for your IDE. The `RunicSkillsEvents.skillLevelUp` event appears in both SERVER and CLIENT context. ProbeJS is not a dependency; it is an optional dev tool.

## Tinkers' Construct tinkering events

Three more events, posted only on the server, observing native Tinker Station operations (assembly,
repair, part swap, modify, and the Keystone service). They register whether or not Tinkers'
Construct is installed (including on **1.21.1 NeoForge**, where Tinkers' Construct is omitted) — a
server without Tinkers' Construct simply never posts them, so shared pack scripts load cleanly.

**`tinkerOperationCheck`** fires after a valid native operation is known and **before** this mod
consumes, pays, or services anything for it. `event.deny('reason')` refuses the Runic half only — a
bonus copy, a repair top-up, the Keystone fitting — and refuses it before anything is spent. It does
not and cannot cancel the native Tinkers' craft: the station has already accepted the take.

```js
RunicSkillsEvents.tinkerOperationCheck(event => {
  if (event.kind !== 'keystone_service') return
  if (!event.hasAdvancement('minecraft:story/enter_the_nether')) {
    event.deny('Visit the Nether before performing Keystone work.')
  }
})
```

| Field | Type | Notes |
| --- | --- | --- |
| `event.player` | Player | who is performing the operation |
| `event.kind` | string | `'assembly'`, `'repair'`, `'part_swap'`, `'modify'`, `'keystone_service'`, or `'unknown'` |
| `event.recipeId` | string | the native recipe id, or `''` when the operation has none |
| `event.item` | string | the item id the operation produces |
| `event.count` | int | how many of `item` |
| `event.inputs` | map | item id → total count consumed, e.g. `event.inputs['tconstruct:pickaxe']` |
| `event.operationId` | long | the root action this belongs to; the completion event carries the same number |
| `event.serverSide` | boolean | always `true` — these events exist only on the authoritative server |
| `event.hasAdvancement(id)` | boolean | same server-side advancement helper `skillLevelUp` documents |
| `event.getAdvancementProgress(id)` | double | completion fraction 0.0–1.0 |
| `event.setCancelled(true)` / `event.setCanceled(true)` | void | cancel (either spelling) |
| `event.cancel()` / `event.cancel('reason')` | void | KubeJS-native cancellation, optionally with a reason |
| `event.deny('reason')` | void | cancel and set the denial message shown to the player (preferred spelling) |

**A script that throws while checking an operation denies it.** `TinkerScriptHooks` treats an
exception from the gate as "the script did not decide", and the safe reading of that is "no": the
Runic service is refused, nothing is consumed, and the native Tinkers' operation is unaffected
either way.

**`tinkerOperationCompleted`** is read-only, posted once per committed root operation, after the
take has committed. There is no cancellation on this event — nothing a listener does can un-commit
an operation, and a script that throws here is logged and dropped rather than retried, so the
completed take always stands.

```js
RunicSkillsEvents.tinkerOperationCompleted(event => {
  console.info(`${event.player.username} ${event.kind} ${event.item}, `
    + `${event.nativeRestored} restored, ${event.bonusCopies} bonus`)
})
```

| Field | Type | Notes |
| --- | --- | --- |
| `event.player`, `event.kind`, `event.recipeId`, `event.item`, `event.count`, `event.inputs`, `event.operationId` | — | same meanings as the check event |
| `event.nativeRestored` | int | durability the **native** operation itself restored, before anything Runic added |
| `event.bonusCopies` | int | extra outputs this mod paid for the operation, across every perk together |

**`tinkerToolLevelChanged`** is read-only, posted after a real levelling add-on transition (Tinkers'
Levelling Addon). It fires only on an actual level crossing, not on every experience award.

```js
RunicSkillsEvents.tinkerToolLevelChanged(event => {
  if (event.newLevel >= 10) event.player.tell(`${event.item} reached level ${event.newLevel}`)
})
```

| Field | Type | Notes |
| --- | --- | --- |
| `event.player` | Player | who earned the transition |
| `event.item` | string | the tool that levelled, as an item id |
| `event.oldLevel` / `event.newLevel` | int | the transition |
| `event.source` | string | what earned it; `'experience'` for an ordinary add-on award |
| `event.award` | int | the experience the add-on applied for this award, including anything a Runic perk (Seasoned Hands) added to it |

Observing this event grants nothing on its own — it is downstream of the add-on's own award, never
a second source of experience.

## Troubleshooting

**"ForgeEvents is not defined"**
The old example used `ForgeEvents.onEvent` through `ForgeEvents` (a KubeJS class for subscribing to Forge events). The Runic Skills progression event is custom, not a Forge event — subscribe with `RunicSkillsEvents.skillLevelUp` in `kubejs/server_scripts/` instead. (The old example referenced a nonexistent inner class of Forge's PlayerEvent and relied on ForgeEvents from server_scripts, which is not the supported API.)

**"ServerEvents.forge is not the Runic API"**
`ServerEvents.forge` is the Forge event bridge (for vanilla Forge events). Runic Skills events go through `RunicSkillsEvents` instead.

**"Works in client_scripts but not server_scripts"**
Your KubeJS version is older than `2001.6.5-build.14` (1.20.1 Forge) or `2101.7.2-build.381` (1.21.1 NeoForge), the KubeJS plugin failed to load (check startup log for plugin errors or README.md startup output), or there is a syntax error in your script. Verify the version in `mods list`, check `logs/kubejs/server.log` for messages, and run `/probejs dump` to confirm the event is visible.

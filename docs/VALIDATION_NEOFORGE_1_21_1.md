# Runic Skills NeoForge 1.21.1 edition — validation report

What was run against the NeoForge 1.21.1 edition (2.4.1; §9 covers 2.5.3), with which artifacts, what passed, what the
runs found, and what remains unverified. The evidence quoted here (log excerpts, the machine-readable
integration reports, client results and screenshots) is kept in
[`validation/neoforge-1.21.1/`](validation/neoforge-1.21.1/). What the edition keeps, replaces and omits
is in the [parity ledger](NEOFORGE_1_21_1_PARITY.md).

## 1. Subject

| | |
| --- | --- |
| Source | branch `neoforge/1.21.1`: the working tree on top of port baseline `2acc1a6` (the Forge 1.20.1 working tree at 2.4.0 plus unreleased work), validated before it was committed. The release jar hash below identifies the built artifact, and a clean rebuild of this tree reproduced it |
| Release jar | `runicskills-2.4.1-neoforge-1.21.1.jar`, SHA-256 `db51e36a89ba1adcce2cfbf4fb71fa91b05983eff827797d3c9fbdc61402b170`. The 13 November 2026 build and a `./gradlew clean build` on 16 November, which compiled and packaged it afresh, have this same hash. The jar's entry timestamps and order are fixed (`preserveFileTimestamps = false`, `reproducibleFileOrder = true`), and its `Implementation-Timestamp` is the epoch while `SOURCE_DATE_EPOCH` is unset |
| Validation mod | `runicskills-production-validation-2.4.1-neoforge-1.21.1.jar`, test-only, never released (`productionValidationJar`). It was built three times. `beb096839c348651f91d22b64d35ce75485ecb50b626e4ae92863fdebb24894c` ran the two-client, migration and release-jar server runs. `d801846dd49ce4dada86cbb9d902c8ef6ea7c4e7b134a75634f9dd356f532d30`, built after the Relic Care test correction in §7, ran the integration server run. `414e47908e410e50c3d6467820520dd6df0902f1871c33c85ac4d083871013a8` is the final tree and ran no server; its only further change is the GUI-scale phase correction, which is client-only |
| Toolchain | Temurin JDK 21.0.12.1 (Gradle toolchain), Gradle 9.2.1, ModDevGradle 2.0.148, NeoForge 21.1.265, Minecraft 1.21.1, Parchment 2024.11.17 |
| Production server | NeoForge installer 21.1.265, SHA-256 `a547ccc30a80a675d1c61d04b55d10c45c39a86971e09731482c50a24399d1a2` (equal to the `.sha256` published beside it on maven.neoforged.net), installed with `--installServer` |
| Host | Linux 7.3 (CachyOS). Clients ran inside `gamescope --backend headless` (3.17.0), so each had a real OpenGL window with no desktop output |

## 2. Build, unit tests and static checks

`./gradlew build` passes. It runs:

* **Unit tests**: 452 tests in 81 classes, 0 failures, 0 errors, 0 skipped. They run inside a bootstrapped
  game, so the mixins apply.
* **`check`**, which includes:

| Task | Fails when |
| --- | --- |
| `checkMixinTargets` | a mixin's target class, selector, call site, `@Local` or `@WrapMethod` handler signature does not resolve against the pinned bytecode of its target |
| `checkCompatManifest` | `compat/neoforge-1.21.1.json` differs from what the pins and the authored table generate. Generating it also intersects each runtime profile's declared dependencies, so a profile that lacks a required library fails here |
| `checkSidedImports` | client classes, YACL UI classes or an optional mod's API are referenced outside the code allowed to load them |
| `checkLockProviders` | an integration exposes lock generation without being registered, or a namespace provider names an omitted mod |
| `checkVersionConsistency` | the version, protocol, YACL pin, hook profiles or recorded artifact hashes disagree with their declarations |
| `checkLangParity` | a locale has a stale key, a placeholder mismatch against `en_us`, or more fallbacks than its baseline |
| `checkMixinInventory` | `CLAUDE.md`'s mixin counts or target lists disagree with `runicskills.mixins.json` |
| `checkYaclAutogen` | a `@ListGroup` field also declares `@AutoGen(group=…)` |
| `checkShippedMixins` | the built jar lacks a configured mixin class or the packaged integration table, carries a refmap, jar-in-jar content or test classes, or its `neoforge.mods.toml` does not declare an optional dependency on each mod it links |

`./gradlew runData` starts and writes nothing: neither line has data providers, and the assets and data
JSON are hand-authored.

## 3. GameTests by runtime profile

Command: `./gradlew runGameTestServer`, adding `-P<name>Profile=true` for each profile. A profile loads the
integration and the libraries it requires (`runtimeProfiles` in `gradle/dependencies.gradle`). Each
combination ran on 16 November 2026 in its own freshly created world under `run-gametest/<profiles>/`.
The task fails unless the server logs `All N required tests passed`. `IntegrationStatusGameTest` fails a
run in which a requested profile's mods did not load or their hooks did not merge, so a profile cannot
pass by quietly omitting its target.

| Profile (`-P<name>Profile=true`) | Tests | Result | Integrations reported `supported` (besides YACL) |
| --- | ---: | --- | --- |
| none (core) | 280 | PASS | — |
| `irons` | 294 | PASS | curios, irons_spellbooks |
| `ars` | 280 | PASS | ars_nouveau, curios |
| `codex` | 304 | PASS | apprenticecodex, curios, irons_spellbooks |
| `apotheosis` | 281 | PASS | apotheosis, apothic_attributes, apothic_enchanting |
| `curios` | 280 | PASS | curios |
| `combat` | 280 | PASS | bettercombat |
| `spartan` | 280 | PASS | spartan_weaponry_unofficial |
| `swords` | 280 | PASS; optional `nativemimicrycontinuityandshieldresults` failed | simplymore, simplyswords |
| `tide` | 280 | PASS | tide |
| `starcatcher` | 280 | PASS | starcatcher |
| `overgeared` | 280 | PASS | overgeared |
| `kubejs` | 280 | PASS | kubejs |
| `quests` | 280 | PASS | ftbquests |
| `jei` | 280 | PASS | jei |
| `tabs` | 280 | PASS | l2tabs, legendarytabs |
| `colonies` | 280 | PASS | minecolonies |
| `reputation` | 280 | PASS | mcareputation |
| `cgm` | 284 | PASS | cgm |
| `scguns` | 284 | PASS | curios, scguns |
| `tacz` | 280 | PASS | tacz |
| `pointblank` | 280 | PASS | pointblank |
| `iceandfire` | 280 | PASS | iceandfire |
| `biggerStacks` | 280 | PASS | biggerstacks |
| `locks` | 280 | PASS | locks |
| `content` | 280 | PASS | aquaculture, cataclysm, curios, deeperdarker, epic_knights, fantasy_armor, farmersdelight, galosphere, morevanillatools, mowziesmobs, naturesaura, nichirin_dynasty, samurai_dynasty, siegemachines, undergarden |
| `npcs` | — | no verdict: CustomNPCs crashes when the GameTest server starts (upstream; see §8) | — |
| `apotheosis` + `curios` | 281 | PASS | apotheosis, apothic_attributes, apothic_enchanting, curios |
| `apotheosis` + `swords` | 281 | PASS; optional `nativemimicrycontinuityandshieldresults` failed | apotheosis, apothic_attributes, apothic_enchanting, simplymore, simplyswords |
| `tide` + `starcatcher` + `overgeared` | 280 | PASS | overgeared, starcatcher, tide |
| `cgm` + `scguns` + `tacz` + `pointblank` | 288 | PASS | cgm, curios, pointblank, scguns, tacz |
| `colonies` + `reputation` | 280 | PASS | mcareputation, minecolonies |
| `kubejs` + `quests` | 280 | PASS | ftbquests, kubejs |
| `combat` + `biggerStacks` | 280 | PASS | bettercombat, biggerstacks |
| `irons` + `ars` + `codex` + `curios` | 305 | PASS | apprenticecodex, ars_nouveau, curios, irons_spellbooks |
| `combat` + `spartan` + `swords` | 280 | PASS; optional `nativemimicrycontinuityandshieldresults` failed | bettercombat, simplymore, simplyswords, spartan_weaponry_unofficial |

Every run's status line reported 76 common mixins audited and 0 unverified.

## 4. Production dedicated server (packaged jar)

The release jar and the validation mod were placed in `mods/` of a server installed from the NeoForge
installer, on a flat world at difficulty `easy`, the server default. The validation mod
(`-Drunicskills.productionValidation=true`) registers a fixed set of GameTests from the gametest source
set. NeoForge disables GameTests in production, so the mod ticks vanilla's GameTest runner itself. The
release-jar run used validation mod `beb09683…`, the integration run `d801846d…`, and the CustomNPCs
run had no validation mod. Excerpts are in `validation/neoforge-1.21.1/logs/production-*.server.log`, and the full integration
reports in `validation/neoforge-1.21.1/status/`.

**Release jar alone** (`-Drunicskills.progressionValidation=true`): the server logged the jar's own
SHA-256 (`db51e36a…`, as above). The integration report shows 49 integrations absent, 10 omitted and 2
distinguished. Of the 76 common mixins, 37 were applied and every one of them merged; the 39 others
target optional mods that are not installed. 0 were unverified. **23 of 23 tests passed**:

* Pack Mule: counts round trip, native chest and crafting clicks, randomized menu transactions, death
  capture, refused death spawns and graves, creative and forgery refusal, two owners;
* incoming effects;
* resolved locks and chunked snapshots;
* progression caps and purchases.

The lock audit wrote `debug/runicskills-locks.json`. One `ERROR` line, `Unsupported saved item count
2147483647 … original NBT preserved`, is the malformed-count test working as intended.

**Release jar plus 24 integration jars**: Iron's Spells 'n Spellbooks 1.21.1-3.16.3 with Iron's Lib
2.3.0, GeckoLib 4.9.3, playerAnimator 2.0.4, Curios 9.5.1, Ars Nouveau 5.13.5, Apprentice's Codex
1.0.1, Apotheosis 8.9.0, Apothic Attributes 2.11.0, Apothic Enchanting 1.6.4, Placebo 9.9.4, Better
Combat 2.4.0, Cloth Config 15.0.140, Spartan Weaponry (unofficial) 1.2.3, Simply Swords 1.70.2,
Simply More 1.2.3, Architectury 13.0.11, fzzy_config 0.7.7, Kotlin for Forge 5.12.0, Simply Tooltips
0.1.5, Tide 2.1.1, KubeJS 2101.7.2, Rhino 2101.2.7 and JEI 19.64.0.455.

* 14 integrations reported `supported`.
* 75 of the 76 mixins were applied and all 75 merged. The only absent one, `MixPathingStuckHandler`,
  targets MineColonies, which was not installed. 0 were unverified.
* **32 of 32 tests passed**: the four-mod integration set, recent-equipment locks, Tide catches, the
  guard, sword inspection and wear, and weapon combat, including Mimicry continuity.

Getting there took three attempts:

1. The first ran on a world set to peaceful, where vanilla zeroes player damage that scales with
   difficulty. Four tests that need the player to take damage failed, and so did the Relic Care test.
2. The second ran at `easy` and passed 31 of 32. The one failure was the Relic Care test's assumption
   about the anvil's XP charge, corrected as described in §7.
3. The third passed 32 of 32.

**CustomNPCs Unofficial** (`NeoForge-1.21.1.20241226`) **with the release jar**: the dedicated server
started, logged no attempt to load a client-only class, and reported `customnpcs` as `supported` on its
verified build (log and report: `production-customnpcs.*`).

## 5. Real clients

Clients ran from the development classpath, built from this tree. The validation mod was loaded with
`-PprogressionClientValidation=true` or `-PtabValidation=<label>`, which are switches in the `client` run
of `build.gradle`. Each client ran in a headless gamescope. Only the servers used the packaged jar.

### Two clients on the packaged-jar server

* Server: the release jar plus validation mod `beb09683…`, `-Drunicskills.multiplayerValidation=true`,
  offline mode, level cap 40.
* Client local configurations: R220Rank1 kept cap 32 and R220Rank3 used cap 48, so the two local
  configurations differed from each other and from the server's.
* Client command: `./gradlew runClient -PprogressionClientValidation=true
  -PprogressionMultiplayerValidation=true -PclientName=R220Rank1 -PclientDir=build/two-client/rank1
  -PjoinServer=127.0.0.1:25599`.
* The second client was started from the first client's exact JVM command line, with its own name and
  game directory.

1. **Session 1:** both clients joined (16:04:41 and 16:06:54). The server gave them Pack Mule ranks 1 and
   3 and stacks of 128 and 256. Each client then passed its checks:
   * `distinct_local_config_read_only_server_values`: the YACL editor showed the server's cap, could not
     edit common options, and "Done" did not write the local file;
   * `rank_capacity_and_native_split_merge_128` and `_256`: native inventory right-click split and merge
     through the server;
   * `two_simultaneous_real_clients_server_verified`.

   The server checked each player's counts independently and logged `RUNIC_220_MULTIPLAYER PASS`.
2. **Restart:** the server was stopped and restarted with `-Drunicskills.multiplayerPhase=rejoin`, which
   checks saved state instead of seeding it. The server logged `restored R220Rank3 rank 3 level 40 count
   256 from disk` and the same for R220Rank1 (128). Both clients passed again, and the server logged
   `PASS … state restored from disk after a restart`.

Evidence: `logs/two-client-session1.server.log`, `logs/two-client-session2-restart.server.log`,
`client/two-client-session1-*.json`.

### A Forge 1.20.1 world on the NeoForge edition

The Forge line's own two-client server world (`build/update-220-remote/validation-remote-220` in the
Forge tree, saved by Forge 1.20.1 at data version 3465) was copied, along with that server's
`config/RunicSkills/`, into a fresh packaged-jar server. The server was started in the rejoin phase and
the same two clients joined.

* Before: each player record held `ForgeCaps["runicskills:skills"]`, with Pack Mule rank 1 or 3,
  Strength 32 and `ForgeData.rs_attr_migration_version` 2. Slot 0 held stone with an integer `Count` of
  128 or 256.
* On login the server logged `Imported Forge 1.20.1 Runic Skills data for R220Rank3:
  progression=true, keys=[rs_attr_migration_version]` (and the same for R220Rank1). The rejoin check
  confirmed rank, level 32 and counts 128 and 256, and both clients passed the split and merge and the
  read-only remote editor.
* After the save, each record was at data version 3955 with no `ForgeCaps` or `ForgeData`. It held:
  * the `runicskills:skills` attachment;
  * stone saved as `count` 99 plus `runicskills:count` 128 or 256;
  * `NeoForgeData.runicskills:forge_import = {progression: 1, from: "forge-1.20.1", version: 1, keys:
    [rs_attr_migration_version]}`;
  * attribute-migration marker 3.

Startup also logged `Missing data pack mod:<id>` for each Forge-era pack name in `level.dat` and
`version differences that were not resolved` for mods the Forge world had and this server did not.
Both are expected. Evidence: `logs/forge-1.20.1-migration.server.log`,
`client/forge-migration-*.json`, `screenshots/forge-migration-*.png`.

### Singleplayer client phases

Each phase played the disposable save `saves/validation-220` with `-PprogressionClientPhase=<phase>`:

* **edit**: open, resize, save and cancel the real YACL editor; refuse a conflicting save without losing
  the draft, then retry; integrated-server authority; 128, 192 and 256 stacks; native split and merge.
  PASS.
* **restart**: the saved cap of 64 and the 256 stack survive a client restart. PASS.
* **io**: a save that fails on I/O keeps the draft, and the retry succeeds. PASS.
* **scales**: the inventory at GUI scales 1 to 4 on a 1920×1080 window. It passed on its second run,
  after a fixture correction (§7).

### Inventory tabs

`InventoryTabsClientChecks` clicks every tab through the screen's own hit test and checks the screen
that opens. It also opens and closes the recipe book, switches between GUI scales 3 and 4, and
reinitializes the screen, capturing each step.

* `-PtabValidation=tabs -PtabsProfile=true -PcuriosProfile=true` covers L2Tabs (L2Library), Legendary
  Tabs and Curios. It passed with 16 of 16 captures.
* `-PtabValidation=npcs -PnpcsProfile=true` covers CustomNPCs' Faction and Quest tabs alongside the Runic
  Skills tab. It passed with 16 of 16 captures.

Evidence: `client/tabs-*.json`, `screenshots/tabs-*.png`, and the verdict lines in `logs/clients.log`.

## 6. What this establishes for each handoff requirement

* **Attachments and migration**: the Forge save import in §5 and `LegacyForgeImportGameTest`.
* **Death, clone and dimension change**: `PlayerLifecycleGameTest`, `SkillAttachmentClonePolicyTest`,
  and Pack Mule death capture in production (§4).
* **Server authority and config sync**:
  * the remote read-only editor with differing local configurations (§5);
  * `ConfigSyncChunkingTest`: 3,000 resolved entries plus a 200 KB configuration fit the clientbound
    budget, and a revision that cannot fit is refused whole;
  * `PayloadBoundsGameTest`;
  * in production (§4), incomplete and malformed chunks keep the installed revision.
* **Pack Mule**: §4 and §5, with real clients at two ranks, a restart and a Forge `Count` import.
* **Every mixin merging in production**: the integration reports in §4. `MixinAudit` force-loads each
  approved target, and the reports carry merge evidence for every applied mixin.
* **Dedicated-server class isolation**:
  * the release jar alone, with 24 integrations, and with CustomNPCs (§4);
  * `checkSidedImports` at build time.
* **Integrations against exact artifacts**: §3 and §4, with artifacts and hashes in
  `compat/neoforge-1.21.1.json`.

## 7. Defects found by validation, and fixed

In the mod:

* **Arcane Barrier.** Since 1.20.2 absorption is capped by `generic.max_absorption`, which is 0 by
  default, so the Forge-era absorption grant did nothing. `PerkEffectsHandler.reconcileArcaneBarrier`
  now adds a transient `MAX_ABSORPTION` modifier for the perk's capacity (`ArcaneBarrierGameTest`).
* **Pack Mule recovery** read only Forge's `Count`. `StackDataRecovery.savedCount` now reads
  `runicskills:count`, `count` and `Count`. `RunicStackCodec` keeps over-bound records instead of
  dropping them.
* **Resolved-configuration sync** bounded entries per chunk but not encoded bytes. `ConfigSyncCP.chunk`
  now measures each chunk against the clientbound budget and refuses a revision that cannot fit.
* **`TideJournalSP`** accepted malformed species ids. It now refuses them while decoding.
* **`LockAudit`** crashed in production on typed gate keys. It now parses them with `GateTarget`
  (`LockAuditGameTest`).
* **Upstream API changes** in the verified builds:
  * Tide 2.1.1 `FishData` is a record keyed by its fish holder;
  * Simply Swords 1.70.2 exposes `ThrownSwordEntity.stack` as a field;
  * CGM-Unofficial keeps ammunition in the `cgm:ammo_count` component.
* **Simply Swords shield disable.** The `@WrapMethod` handler had the wrong signature. `checkMixinTargets`
  now checks `@WrapMethod` and `@Local` handler parameters.
* **Overgeared** cancels `ItemStack.getMaxDamage` at RETURN, which suppressed Runic's durability
  scaling. Scaling moved to its own priority-500 mixin, `MixItemStackMaxDamage`.
* **Missing runtime dependencies.** fzzy_config needs Kotlin for Forge, and Epic Samurais needs AzureLib
  2.x. Both are pinned now, and generating the compatibility manifest checks each profile's required
  dependencies.
* **Stale text and defaults:**
  * the YACL compiled-version string, the CustomNPCs message and the Codex's required Iron's version
    (now caught by `checkVersionConsistency`);
  * Trophy Hunter's Bosses of Mass Destruction namespace;
  * Stalwart Dungeons default locks;
  * lock providers for omitted mods;
  * the KubeJS reload command in the documentation.

In the tests and harness (no product change):

* **Unit tests and GameTest templates.** Unit tests read the repository through `runicskills.projectRoot`.
  GameTest templates moved to 1.21's `structure/` folder.
* **Mock players** negotiate the payload channel, and their profile names fit vanilla's 16-character
  limit.
* **Reflection** uses Mojang names.
* **GameTest fixtures** now account for `max_absorption`, Codex spell preconditions, Trueshot setup
  ticks and Ars 5.13.5's `getExpendedCost`.
* **`runGameTestServer`** fails unless the server logs its verdict. Earlier it passed after a server that
  never started.
* **Production GameTests.** NeoForge never enables GameTests in production, so the validation mod drives
  the GameTest ticker itself.
* **FTB Quests profile world.** Its two failures came from a stale world. FTB Teams had saved a
  17-character name from a run before the name cap and re-sent it at every login. On a fresh world the
  profile passes.
* **Relic Care.** The test assumed vanilla's level-based anvil charge. Apothic Enchanting charges the
  points those levels are worth, counted from level 0. The test now gives the player exactly the price
  and expects nothing left over. It passes with and without Apothic Enchanting, in development and in
  production.
* **GUI-scale phase.** The phase inherited its 256 stack from the earlier phases. The io phase publishes
  a cap of 100 for a moment, and requirements scale with the cap, so the integrated server's
  once-a-second reconciliation could lower Pack Mule to rank 2 and move 64 items into another slot. No
  items were lost; that behaviour is correct. The phase now seeds its own stack.

## 8. Limitations and unverified items

* **Mimicry continuity in development.** The optional GameTest
  `nativemimicrycontinuityandshieldresults` fails in every development profile that loads Simply More:
  the grandsword timeline does not put the shield on cooldown. The same test passes on the production
  server (§4). The cause of the difference has not been established.
* **CustomNPCs under the GameTest server.** CustomNPCs Unofficial cannot start there:
  `PlayerDataController` gets a null directory during `ServerAboutToStart`. It was validated instead on a
  production dedicated server (§4) and with the client tab walk (§5).
* **FTB Quests.** The integration loads, is reported `supported`, and every GameTest passes with it
  installed. No test completes one of the Runic quest tasks or rewards inside FTB Quests.
* **Namespaces no profile loads.** Dragonsteel, Bosses of Mass Destruction, Call of Yucatan, Brewin' and
  Chewin' and the Let's Do series each require a library that is not pinned. Their namespace rules were
  only inspected.
* **Better Combat with Simply More.** With Better Combat installed, Runic reports Simply More's
  legal-reach capability unavailable: "The installed combat system does not have a verified server reach
  adapter." Effects that depend on that reach check are inactive in this combination, and the GameTest
  asserts that state.
* **Development clients.** Clients ran from the development classpath, not the packaged jar, and the
  servers used the packaged jar. The clients were not run in a separate production launcher.
* **Screenshots.** The screenshots are in-game captures of this edition only. No side-by-side comparison
  with the Forge line's screens was made.
* **Performance** was not measured.
* **Update checker.** The version check URL in `neoforge.mods.toml` (`…/neoforge/1.21.1/update.json`)
  returns 404 until this branch is published. Every server log shows the checker's parse error.

## 9. Feature availability (2.5.3)

Sections 1 to 8 describe 2.4.1. This section covers only the 2.5.3 work that withdraws perks, passives,
Powers and titles whose mod is missing ([feature availability](FEATURE_AVAILABILITY.md)). The runs were
made on 26 December 2026. The release jar is `runicskills-2.5.3-neoforge-1.21.1.jar`, SHA-256
`91fe9d1287765228b264be7fa4bfcec1d59652b19a6cc1a54f96f4c283d88069`. The production server ran the build
before it, `7edf85dd96c8cc12689beeab2a3c800dbbcd5c8c4ffa006bd2f2a6bd692ed9e8`; the two differ only in
the 16 translated language files, compared entry by entry.

* **Build.** `build` passes, with the unit tests and every `check` task.
* **GameTests**, all required tests passing in every profile that can start. No optional mods, content
  mods, Ice and Fire, Ars Nouveau, the combat mods, Tide, the sword mods, Spartan Weaponry, Starcatcher,
  Overgeared, Bigger Stacks, Locks, Curios, KubeJS, FTB Quests, MineColonies, TACZ, Point Blank, JEI and
  the tab mods ran 309 tests each; Apotheosis and reputation 310; Epic Fight, ParCool 3, MrCrayfish's Gun
  Mod and Scorched Guns 313; ParCool 4 and Epic Fight with ParCool 3 317; Epic ParCool 321; Iron's
  Spellbooks 323; Apprentice's Codex 333. The CustomNPCs profile still cannot start (§8). Some profiles
  ran before the last edits, which changed only config descriptions, comments and translations.
* **Production dedicated server with one real client.** The server ran the packaged jar and the client the
  development classpath. One character was kept while Iron's Spellbooks was added and removed:

| Step | Result |
| --- | --- |
| Iron's added back | The client is told that Arcane Shield, Mana Efficiency, Wellspring and Ember Trail are available again, at the ranks they had |
| Iron's removed | The same four are suspended and the client is told they are kept. Without Iron's, 336 perks, passives and Powers are native, 9 use a fallback and 360 are unavailable |
| Second login without Iron's | Same state, and no second notice |
| Forged client requests for withdrawn features | Ranks and equipped Powers unchanged |
| `/titles … runicskills:lich_bane set true` | Refused, because nothing installed adds that boss |
| `/titles … runicskills:warden_slayer set true`, then `false` | Granted, then revoked |

Not covered: adding and removing a mod other than Iron's Spellbooks on a production server, more than one
client at a time, and a client started from a production launcher.

# Runic Skills documentation

## NeoForge 1.21.1 edition

This branch is the NeoForge 1.21.1 edition (2.5.3), a native port brought to parity with the Forge 1.20.1 `2.5.3` release. Read these first:

| Document | Answers |
| --- | --- |
| [`NEOFORGE_1_21_1_PARITY.md`](NEOFORGE_1_21_1_PARITY.md) | What the edition keeps, replaces and omits relative to the Forge line, item by item: toolchain, content, platform mapping, player-state migration, network, Pack Mule, the mixin ledger and every integration |
| [`MIGRATING_TO_NEOFORGE_1_21_1.md`](MIGRATING_TO_NEOFORGE_1_21_1.md) | Moving a Forge 1.20.1 world, its configuration, datapacks and scripts to this edition |
| [`FEATURE_AVAILABILITY.md`](FEATURE_AVAILABILITY.md) | What every perk, passive, Power and title needs, what it does without that mod, what happens to existing worlds, and the datapack format for extra requirements (tables generated from the source) |
| [`VALIDATION_NEOFORGE_1_21_1.md`](VALIDATION_NEOFORGE_1_21_1.md) | What was run against which artifacts, the results, the defects validation found, and what remains unverified |
| [`../compat/neoforge-1.21.1.json`](../compat/neoforge-1.21.1.json) | Every integration's status and exact artifacts (generated; `checkCompatManifest` keeps it current) |
| [`POWERS_UI_SPRITES.md`](POWERS_UI_SPRITES.md) | Texture-atlas coordinates and nine-slice reference for `PowersIconButton` and `PowersScreen` |

Every other document in this folder was written for the Forge 1.20.1 line. Read it as a description
of the behaviour this edition ports, and check the parity ledger wherever it names a Forge mechanism
(capabilities, `SimpleChannel`, SRG names, refmaps, jar-in-jar). The documents about Tinkers'
Construct (`TCONSTRUCT_*.md`, `PACK_VERIFICATION.md`, `tconstruct/`) and the Immersive series
(`IMMERSIVE_INTEGRATION.md`) describe integrations this edition omits; their content is dormant here.

## Forge 1.20.1 line

Current development (2.3.0): [the Immersive series integration](IMMERSIVE_INTEGRATION.md),
[the compatibility ledger](COMPATIBILITY_LEDGER_2.2.1.md),
[automatic gates](AUTOMATIC_GATES.md) and the [Apprentice's Codex integration](APPRENTICE_CODEX.md).
The 2.2.0 documents remain current for what they describe: [implementation and validation](IMPLEMENTATION_2.2.0.md),
[upgrade and removal instructions](MIGRATING_TO_2.2.0.md), and [progression audit](PROGRESSION_AUDIT_2.2.0.md).
The [2.1.2 working-tree audit](AUDIT_RESULTS_2026_09.md) remains a historical baseline.

Which document is current, which is a historical record, and where each kind of question is
answered. This index exists because thirteen markdown files used to sit at the repository root with
no reading order — two of them byte-identical, one an AI prompt, four describing a version three
releases behind — and a reader had no way to tell which described the mod as it ships.

## Current

| Document | Answers |
| --- | --- |
| [`../README.md`](../README.md) | Install it, build it, configure it, what it integrates with |
| [`../CHANGELOG.md`](../CHANGELOG.md) | What changed, per release |
| [`IMMERSIVE_INTEGRATION.md`](IMMERSIVE_INTEGRATION.md) | The Immersive Smithing / Tanning / Jewelry / Enchanting / Apotheosis integration (2.3.0): what each mod adds, the reviewed gate tables, the nineteen perks, four Artisan Powers and four titles, configuration, diagnostics, the seam manifest and version contract, and the build and test commands |
| [`COMPATIBILITY_LEDGER_2.2.1.md`](COMPATIBILITY_LEDGER_2.2.1.md) | The 2.2.1 compatibility ledger: exact Bigger Stacks / Apprentice's Codex / Iron's Spellbooks artifacts and checksums, what the Bigger Stacks bytecode inspection found, which stack-count representation is selected and why, and which reproductions are still outstanding |
| [`INSTANCE_COMPATIBILITY_2026_09_08.md`](INSTANCE_COMPATIBILITY_2026_09_08.md) | Runic Skills Tests loading fixes, latest-version review of all 127 original jars, installed profile and remaining upstream compatibility work |
| [`STABILIZATION_2.1.0.md`](STABILIZATION_2.1.0.md) | Stabilization changes, save/protocol compatibility, executed validation and limits |
| [`../CLAUDE.md`](../CLAUDE.md) | Orientation for someone (or something) editing the code |
| [`CONTENT_STATUS.md`](CONTENT_STATUS.md) | **What the mod admits it is not doing** — inert and approximate content, and how that is enforced |
| [`PERK_AUDIT.md`](PERK_AUDIT.md) | Perk effect coverage: the closed backlog, and why seventeen perks were removed |
| [`CONTENT_TRACE.md`](CONTENT_TRACE.md) | Current inventory of all 10 Skills, 508 Perks, 38 Passives, 111 Powers and owned attributes: definitions, descriptions, defaults and line-linked consumers. `CONTENT_TRACE_2.1.0.md` is the historical pre-four-mod snapshot |
| [`API_EVENTS.md`](API_EVENTS.md) | The public Forge event surface for addons and KubeJS |
| [`KUBEJS.md`](KUBEJS.md) | KubeJS server-side progression events — gate skill level-ups, including advancement-based rules (current) |
| [`INTEGRATION_MATRIX.md`](INTEGRATION_MATRIX.md) | Which mods get item-lock generation, and how it is wired |
| [`PROGRESSION_GATING.md`](PROGRESSION_GATING.md) | Default-on equipment progression, Tinkers/addon tiers, per-mod opt-outs and persistent config saves |
| [`RECYCLING_RULES.md`](RECYCLING_RULES.md) | Datapack format for grindstone salvage rules: JSON schema, shipped defaults, reload behaviour |
| [`APPRENTICE_CODEX.md`](APPRENTICE_CODEX.md) | Apprentice's Codex 0.9.7.1: the complete content and action ledger (186 entries, every one with an outcome), how a Codex requirement is decided, what a refused spellgun cast does with borrowed mana, and the spell-dispenser automation policy |
| [`AUTOMATIC_GATES.md`](AUTOMATIC_GATES.md) | The universal automatic gate engine: configuration reference, the `runicskills/gates` datapack schema, the `/skills locks` command reference, how role classification, nearest-neighbour inference and abstention actually work, and how to freeze an accepted catalog |
| [`TCONSTRUCT_PACK_RULES.md`](TCONSTRUCT_PACK_RULES.md) | Datapack format for `tconstruct_rules`: pack-authored use requirements and craft reward policies on Tinkers' Construct tools, precedence, limits, reload behaviour |
| [`MIGRATING_TO_2.0.7.md`](MIGRATING_TO_2.0.7.md) | What changes for a server admin or pack author upgrading from 2.0.6: salvage, crafting rewards, protocol, config, and save compatibility |
| [`TCONSTRUCT_HOOKS.md`](TCONSTRUCT_HOOKS.md) | Tinkers' Construct 1.20.1-3.11.2.166 hook manifest: verified mixin seams H1–H12 (H1 also in its 3.12 shape), tag table, repair-kit detail |
| [`TCONSTRUCT_INTEGRATION.md`](TCONSTRUCT_INTEGRATION.md) | Player and admin guide: supported versions, profile detection, conservative mode, configuration, equipment classification, wear avoidance, repair routing, workmanship, 16 perks (15 S4a + 1 S4 completion), Keystone Tinker station service, stack-aware requirements, diagnostics, and two add-on layers (S5: 7 perks from 4 add-ons; 2.1.0: 7 more from Tinkers' Thinking and Tinkers' Jewelry, plus Tinkers' Katanas' data-only coverage) |
| [`TCONSTRUCT_TEST_MATRIX.md`](TCONSTRUCT_TEST_MATRIX.md) | Runtime compatibility matrix: M0 baseline through M10, including Tinkers' Thinking, Jewelry and TCIntegrations+Botania+Ars; exact artifact versions and SHA-256 hashes, coverage per profile, run commands, and unsupported upstream versions |
| [`SMOKE_TESTS.md`](SMOKE_TESTS.md) | The runtime checklist that has to be walked before a release |
| [`BUILD_REPRODUCIBILITY.md`](BUILD_REPRODUCIBILITY.md) | Build inputs, reproducible jars, the Gradle 9 baseline |
| [`PACK_VERIFICATION.md`](PACK_VERIFICATION.md) | Proving a build's Tinkers' mixins will apply in a real pack: the static `tools/verify_against_pack.py` check and the `TCONSTRUCT_COMPAT` log line as a live check |
| [`RUNIC_SKILLS_POWERS.md`](RUNIC_SKILLS_POWERS.md) | The Powers design. **A design document, not a description of what shipped** — read it against `CONTENT_STATUS.md` |

## Working documents

| Document | Answers |
| --- | --- |
| [`RUNIC_SKILLS_1_10_AUDIT_AND_UPDATE_PLAN.md`](RUNIC_SKILLS_1_10_AUDIT_AND_UPDATE_PLAN.md) | The `RS10-xxx` findings cited throughout the code, the remediation plan, and the Definition of Done |
| [`RUNIC_SKILLS_AUDIT.md`](RUNIC_SKILLS_AUDIT.md) | The 195-finding `RS-xxx` audit of 1.6.1. **No finding carries a resolution marker**, so check each against the code before acting on it |
| [`PERK_ICON_AUDIT.md`](PERK_ICON_AUDIT.md) | How the perk icon set was generated in 1.5.x |

## Historical

Everything in [`history/`](history/) is a point-in-time record kept for provenance. Each carries a
dated banner saying which version it describes and what has since changed. **Do not act on one
without checking the code**: they describe versions between 1.3.7 and 1.6.1.

## Asset source of truth

Which paths are authored, which are generated, and which are archived — so nobody has to guess
again whether a directory of PNGs is source art or a stale export.

| Path | Status |
| --- | --- |
| `src/main/resources/assets/runicskills/textures/skill/**` | **Shipped, checked-in art** since the 2.2.2 refresh. Skill rank, Perk and Passive icons, pinned by [`../tools/icongen/catalogue.json`](../tools/icongen/catalogue.json) via [`../tools/icongen/repin_catalogue.py`](../tools/icongen/repin_catalogue.py). `RunicIconIntegrityTest` checks decoded pixels, native size, binary alpha, the pinned hash, registration coverage and uniqueness. [`../tools/icongen/build.py`](../tools/icongen/build.py) produced the 2.1.0 to 2.2.1 sets and no longer reproduces the shipped art, so it must not be run over it; see the [art guide](../tools/icongen/README.md). Existing GUI frame textures remain hand-authored |
| `src/main/resources/assets/runicskills/textures/power/**` | **Shipped, checked-in art** since the 2.2.2 refresh. Every Power's own icon, pinned by [`../tools/icongen/catalogue.json`](../tools/icongen/catalogue.json) via [`../tools/icongen/repin_catalogue.py`](../tools/icongen/repin_catalogue.py). `RunicIconIntegrityTest` and `PowerIconCoverageTest` check decoded pixels, native size, binary alpha, the pinned hash, registration coverage and uniqueness. [`../tools/icongen/powers.py`](../tools/icongen/powers.py) produced the 2.1.0 to 2.2.1 set and no longer reproduces the shipped art, so it must not be run over it |
| `src/main/resources/assets/runicskills/textures/particle/**` | **Shipped, generated.** The runic glyph sheet used by proc VFX |
| `src/main/resources/assets/runicskills/textures/gui/**`, `item/**` | **Shipped, hand-authored**, except the generated `gui/powers.png` menu emblem |
| `tools/icongen/**` | **Source.** The generator of the previous (2.1.0 to 2.2.1) icon sets with its glyph libraries and `specs.tsv` inputs, the pinned catalogue `catalogue.json`, and the re-pin script `repin_catalogue.py`. Not shipped in the jar |
| `icons/` (repository root) | **Unresolved.** 399 PNGs that share no content hash with the shipped textures. Provenance is not established, so they are neither deleted nor treated as source; see below |
| `tab_menu_buttons.png` (repository root) | **Unresolved.** A third-party asset with an unclear licence, referenced by nothing |

The two unresolved entries are deliberately left in place. Deleting art whose provenance nobody has
established is not reversible in the way that leaving it is, and the licensing question on
`tab_menu_buttons.png` wants an answer rather than a `git rm`. Neither ships in the jar — the jar
takes only `src/main/resources` — so their cost is repository size and confusion, not distribution.

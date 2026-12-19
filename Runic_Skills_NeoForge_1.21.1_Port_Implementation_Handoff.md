# Runic Skills — complete NeoForge 1.21.1 port

Implementation handoff for a coding agent · Research checked 12 November 2026

## 1. Assignment and completion standard

Port Runic Skills to **Minecraft 1.21.1 on NeoForge, using Java 21**. Preserve the behavior, progression, content, presentation, configuration, commands, scripting interfaces, and multiplayer guarantees of the current Forge release. Port existing integrations when the corresponding project has a usable NeoForge 1.21.1 artifact. Omit integrations whose dependencies do not have an applicable artifact; preserve their saved identifiers and data without activating their effects.

This is a production port, including native menus, dedicated servers, persistence, resource reloads, and compatibility testing. A compiling project or a successful main-menu launch is an intermediate milestone. Do not satisfy the assignment by disabling difficult core features, replacing native integrations with generic bonuses, or weakening checks until the build passes.

Work in a separate `neoforge/1.21.1` branch or isolated worktree. Preserve the Forge line. Do not introduce a multiloader framework unless a concrete requirement makes it necessary; a focused NeoForge branch is the default. Keep `runicskills` and existing stable Runic resource IDs. Use a clearly labeled NeoForge artifact filename and release metadata.

### Use the correct starting point

The repository's default branch was **not the newest implementation** when researched:

| Reference | Observed commit | Meaning |
| --- | --- | --- |
| Default `master` | `ee17728ea6eacb56d2651d825c9c656fb6d729cb` | Older 2.1.1 line; protocol 14 |
| `main` | `7203163f0a14873a7be84f6356145b9ad0e6b6e5` | Two commits ahead of `master`; contains 2.2.2 and the intervening progression/gating work |
| Release tag `v2.2.2` | Resolves to `7203163f0a14873a7be84f6356145b9ad0e6b6e5` | Baseline for this handoff; protocol 18 |

Start from [this exact baseline](https://github.com/otectus/runic-skills/tree/7203163f0a14873a7be84f6356145b9ad0e6b6e5) and review the [2.2.2 release](https://github.com/otectus/runic-skills/releases/tag/v2.2.2). Recheck branch/tag relationships when implementation begins and incorporate any later relevant fixes intentionally. Do not silently revert to default-branch 2.1.1 behavior.

The inspected baseline uses Minecraft 1.20.1, Forge 47.4.23, Java 17, ForgeGradle 6.0.24, and Gradle 8.10. Its main source contains 612 Java files; the separate unit-test and GameTest trees contain 86 and 94 Java files. The mixin configuration lists 97 mixins, including five client entries. These are inventory counts, **not successful test results for this port**.

### What this research establishes

This handoff is based on source inspection at the commit above, official NeoForge documentation and 1.21.1 source, release listings filtered for Minecraft 1.21.1 and NeoForge, and inspection of selected published jars. Inspected jars include Apotheosis, Apothic Attributes, Apothic Enchanting, Placebo, Curios, YACL, KubeJS, Better Combat, L2Library, Tide, and Modern Foundry.

No port was implemented, compiled, or playtested while preparing this document. A published matching file establishes **availability**, not that the existing Runic adapter works with it. The implementation agent must produce the actual build, hook verification, multiplayer, and migration evidence. Version candidates below are research pins, not a claim that the entire list has been tested together.

## 2. Preserve the actual product

Build a parity checklist from code, resources, configuration schemas, and the baseline documentation before editing. In particular, retain:

- All ten skills, in their existing arrangement: Strength, Constitution, Dexterity, Endurance, Intelligence, Building, Wisdom, Magic, Fortune, and Tinkering.
- Spending vanilla experience to purchase progression; purchases, refunds, bulk passive adjustments, costs, caps, and administrative exceptions. Do not reinterpret introductory README wording as permission to replace this with action-based automatic leveling.
- Perks, passives, titles, Powers, marks/seals/crown progression, unlock requirements, toggles, budgets, loadouts, cooldowns, and intended dormant states. Generate a baseline catalog keyed by stable IDs; do not use a headline count as a substitute for checking every entry.
- The 2.2.x cap presets and custom settings, including supported values through 1000, literal custom budgets, and scaling of generated requirements. No reset to old fixed cap assumptions on load, join, or configuration apply.
- Pack Mule's complete inventory behavior and recovery paths; Titan's Grip and its remote-player presentation; the incoming-effect recursion fixes; atomic configuration and requirement snapshots.
- Manual, discovered, stack-aware, typed, and automatic gates, with the same precedence and explicit opt-outs. Equipment, spells, blocks, crafting, and native container paths must remain distinct where the baseline distinguishes them.
- The skill screen, inventory access, HUD, tooltips, titles, key bindings, config screen, sounds, animations, textures, and the 2.2.2 artwork. Preserve the shipped full-color icon assets; do not regenerate them using an older palette-based script.
- Commands and their aliases, permissions, diagnostics, reload behavior, data-driven rules, public scripting/quest interfaces, and integrations that qualify under section 3.

Read `docs/CONTENT_STATUS.md` as well as registrations. Existing deliberately approximate, reserved, or dependency-dormant content is not permission to invent new behavior during a platform port. Conversely, a previously functional core feature cannot become a placeholder and still count as parity.

Create `docs/NEOFORGE_1_21_1_PARITY.md` with one row per subsystem and one row per integration: baseline behavior, target behavior, implementation location, tests, and result. Generate finer-grained perk/Power coverage from their registries and dispatchers. Every baseline ID must resolve to a ported implementation, a documented existing limitation, or an explicit unavailable-dependency state.

## 3. Compatibility eligibility and researched release matrix

### 3.1 Eligibility rules

1. Check an actual file's Minecraft version, loader, release status, `neoforge.mods.toml`, required dependencies, mod IDs, and APIs. A project having separate “NeoForge” and “1.21.1” badges does not prove that one file supports both.
2. Use stable releases where available. A beta-only matching build is not the same as no build: retain that integration as an explicitly tested beta compatibility profile. Do not silently install an upstream file explicitly labeled unusable/deprecated merely to tick a box.
3. Check CurseForge and the project's official source/releases when Modrinth lacks a match. This matters here: Legendary Tabs, MineColonies, MCA Reputation, Locks Reforged, and FTB Quests cannot be classified reliably from a single Modrinth query.
4. Treat community ports as distinct artifacts. If a port preserves the existing target's identity and native functionality, retarget and test the adapter against that exact port. Never assume all forks sharing a display name or mod ID are interchangeable.
5. A differently identified successor is not automatically a drop-in integration. Modern Foundry is a concrete example discussed below.
6. Do not port dependencies themselves. Do not require Connector, a Fabric bridge, or a Forge compatibility shim to claim native NeoForge support.
7. Optional integrations must remain optional. Their absence must not prevent client startup, server startup, world load, data reload, or core progression.

Create a machine-readable compatibility manifest with project URL, project/file/version ID, loader, Minecraft version, declared mod ID, exact filename, SHA-256 or SHA-512, release channel, transitive dependencies, adapter entry point, hook profile, and evidence. Resolve mutually compatible versions as a set. Record the reason for each omission and the date checked.

### 3.2 Core libraries, UI, scripting, and quest integrations

| Target | Matching candidate / primary evidence | Porting direction |
| --- | --- | --- |
| Curios | [9.5.1+1.21.1](https://modrinth.com/mod/curios/version/yohfFbgD) | Port equipment-slot queries, modifiers, equip restrictions, and change detection to the 9.x API. Keep Curios optional according to Runic's own metadata; other installed mods may require it. |
| YACL | [3.8.2+1.21.1 NeoForge](https://modrinth.com/mod/yacl/version/7TVdVtxF) | Update the existing config frontend and serialization bindings. Follow the actual dependency packaging decision; do not load its client classes on a dedicated server. |
| KubeJS / Rhino | [KubeJS 2101.7.2-build.381](https://modrinth.com/mod/kubejs/version/GDXCpKlp), [Rhino 2101.2.7-build.85](https://modrinth.com/mod/rhino/version/cQ4POTah) | Preserve Runic event names and data contracts where feasible; update registration and wrappers to current KubeJS. Inspected KubeJS metadata requires NeoForge at least 21.1.199 and Rhino build 81 or newer. |
| FTB Quests | [2101.1.36 release listing](https://www.curseforge.com/minecraft/mc-mods/ftb-quests-forge) | Port the six existing task types, registration, progress, completion, serialization, and team behavior. Resolve matching FTB Library and FTB Teams from the selected file. |
| JEI | [19.64.0.455 stable candidate](https://modrinth.com/mod/jei/version/iv3KiVkE) | Preserve GUI exclusions and applicable integration behavior using the real 19.x API. A newer beta exists; it is not required merely because it is newer. |
| Legendary Tabs | [1.21.1-2.0 listing](https://www.curseforge.com/minecraft/mc-mods/legendary-tabs) | Port the native Runic tab. The Modrinth project's older file list is not evidence this target is unavailable. |
| L2Tabs | [L2Library 3.0.10 beta](https://modrinth.com/mod/l2library/version/tmLrL542) | The inspected jar embeds **l2tabs 3.0.6+7**. Obtain the embedded/current API; do not compile against the old 0.3.x stub. Test exactly one inventory-tab owner. |
| CustomNPCs | [CustomNPCs-Unofficial NeoForge-1.21.1.20241226](https://modrinth.com/mod/customnpcs-unofficial/version/5gdSEvLv) | Preserve the existing integration against this identified fork, including dedicated-server class isolation. A different similarly named project is not interchangeable. |
| MineColonies | [1.1.1403 stable, file 9058295](https://www.curseforge.com/minecraft/mc-mods/minecolonies/files/9058295) | Port the real adapter and its permission/ownership behavior. Resolve matching Structurize, BlockUI, Domum Ornamentum, and Multi-Piston; do not select development snapshots by default. |
| MCA Reputation | [0.6.1 NeoForge, file 9023880](https://www.curseforge.com/minecraft/mc-mods/mca-reputation/files/9023880) | Replace the sibling-checkout compile dependency with a reproducible published artifact/API. Preserve existing reputation semantics without assuming source paths or packages remain unchanged. |
| Better Combat | [2.4.0 NeoForge](https://modrinth.com/mod/better-combat/version/VhIOvcXP) | Retarget Titan's Grip/two-handed hooks and actual attack callbacks. Inspected metadata requires playerAnimator and Cloth Config; use matching files such as [playerAnimator 2.0.4 beta](https://modrinth.com/mod/playeranimator/version/HJZB6bmA) and [Cloth Config 15.0.140](https://modrinth.com/mod/cloth-config/version/izKINKFg). |

Architectury has a [13.0.11 NeoForge build](https://modrinth.com/mod/architectury-api/version/1IiqEQGl). Include it where the selected mods actually require it; do not retain obsolete dependency assumptions from 1.20.1. Audit every optional dependency transitively, including GeckoLib and other libraries required by selected content mods.

### 3.3 Magic, equipment, fishing, workshops, and guns

| Existing integration | Matching candidate / primary evidence | Required disposition |
| --- | --- | --- |
| Iron's Spells 'n Spellbooks | [1.21.1-3.16.3](https://modrinth.com/mod/irons-spells-n-spellbooks/version/slKLosTb) | Port native spell gates, school bonuses, summons, equipment, and Powers. Equal-looking version numbers across Minecraft lines do not guarantee equal APIs. |
| Ars Nouveau | [5.13.5](https://modrinth.com/mod/ars-nouveau/version/ALmdjtiq) | Port glyph/spell events, mana and equipment access, and real perk behavior. |
| Apotheosis | [8.9.0](https://modrinth.com/mod/apotheosis/version/veL1ccTb) | Port adventure/affix/gem/socket behavior against the split ecosystem. |
| Apothic Attributes | [2.11.0](https://modrinth.com/mod/apothic-attributes/version/64fZbLnj) | The actual mod ID is **`apothic_attributes`**, with `dev.shadowsoffire.apothic_attributes` classes. Replace old `attributeslib` detection and imports. |
| Apothic Enchanting | [1.6.4](https://modrinth.com/mod/apothic-enchanting/version/JAQJkLJ1) | Enchanting is a separate module. Its menu is under `dev.shadowsoffire.apothic_enchanting.table`; retarget the menu integration independently. |
| Placebo | [9.9.4](https://modrinth.com/mod/placebo/version/B5zbSVlT) | Resolve required dependency ranges. The old Placebo `GetEnchantmentLevelEvent` is absent from this inspected jar; use the appropriate NeoForge event only after checking its semantics. |
| Apprentice's Codex | [1.0.1](https://modrinth.com/mod/apprentices-codex/version/4Wz2Dikf) | Port typed workstation/equipment gates, spell containers, automation, and native ledger behavior. Keep the API-free provider separate from native API handlers. |
| Simply Swords | [1.70.2](https://modrinth.com/mod/simply-swords/version/nS0Yahr5) | Port native gem/weapon effects, committed-hit rewards, equipment gates, and hook verification. |
| Simply More | [1.2.3](https://modrinth.com/mod/simplymore/version/bVBS14OK) | Correct project is `simplymore`, not the unrelated `simply-more` project. The candidate filename says “forge” but its release metadata identifies NeoForge; inspect its actual metadata before pinning. |
| Tide | [2.1.1](https://modrinth.com/mod/tide/version/1ki6UyqV) | Port rod gates, native fishing callbacks, journal access, and perk/Powers behavior. Inspect `neoforge.mods.toml`; the jar also contains legacy metadata. |
| Starcatcher | [3.3.10 NeoForge](https://modrinth.com/mod/starcatcher/version/D3OA7xyh) | Port rods/tackle and real catch behavior. Ordinary bait, catches, and ingredients must not become equipment locks. |
| Overgeared | [1.6.20 NeoForge](https://modrinth.com/mod/overgeared/version/U1jaXO19) | Port real workstation transactions, tools, blueprints, and forged gear. Revalidate consumption/reward timing. |
| Locks / Locks Reforged | [Locks Reforged 1.8.2 NeoForge listing](https://www.curseforge.com/minecraft/mc-mods/locks-reforged) | Verify the actual `locks` namespace and native keys/locks. Preserve applicable curated requirements and perk callbacks. |
| Samurai Dynasty | [0.1.4-1.21.1](https://modrinth.com/mod/epic-samurais/version/k25W4oJ1) | Retain curated gear and native behavior against the matching `samurai_dynasty` target. |
| MoreVanillaTools | [21.1.3](https://modrinth.com/mod/morevanillatools/version/p88CQ9cg) | Retain the tools half of `MoreVanillaIntegration`; target MelanX's `morevanillatools`. The armor half is separately unavailable below. |
| Nichirin Dynasty | [1.5](https://modrinth.com/mod/nichirin-dynasty/version/acm9uk4h) | Port the existing hooks and gates, with native damage attribution checks. |
| MrCrayfish's Gun Mod Unofficial | [1.4.21 NeoForge, file 8978515](https://www.curseforge.com/minecraft/mc-mods/mrcrayfishs-gun-mod-unofficial/files/8978515) | Port the existing `cgm` integration to this exact project, not an unrelated new gun framework. |
| TaCZ | [1.2.0 beta](https://modrinth.com/mod/timeless-and-classics-zero/version/O2Pfsh6w) | Matching beta exists. Port and test as a beta profile; do not classify it as unavailable. |
| Vic's Point Blank | [2.2.0](https://modrinth.com/mod/vics-point-blank/version/7jPye7PA) | Retain the baseline's actual level of support; verify classification and any existing runtime hooks without inventing new API coverage. |
| Scorched Guns 2 | [Scorched Guns Neoforged 1.5](https://modrinth.com/mod/scorched-guns-neoforged/version/8pMPZhvI); [another independent port](https://www.curseforge.com/minecraft/mc-mods/scorched-guns-2-0-5-5-unofficial-port) | Original target needs a fork-specific audit. Select and test an exact compatible port; separate profiles if supporting both. Shared `scguns` identity is insufficient proof of equivalent events. |
| Ice and Fire | [Community Edition 2.0 candidate](https://modrinth.com/mod/iceandfire-ce/version/soR168tk); [newer CE files](https://www.curseforge.com/minecraft/mc-mods/iceandfire-ce/files/all) | Retarget to a verified CE release. The original project's missing build does not justify omitting CE. Recheck entity/item IDs and event semantics. |
| Spartan Weaponry / Shields | [Weaponry Unofficial 1.2.3](https://modrinth.com/mod/spartan-weaponry-unofficial/version/ygaWB8ji), [Vladeezy Weaponry port](https://www.curseforge.com/minecraft/mc-mods/spartan-weaponry-unofficial-port), [Shields port](https://www.curseforge.com/minecraft/mc-mods/spartan-shields-unofficial-port) | Select exact NeoForge 1.21.1 files and identify the fork. Re-audit weapon-vs-shield classification and two-handed hooks. Do not infer addon availability from the base ports. |

Apotheosis 8.9.0 and Apothic Attributes 2.11.0 inspected metadata require NeoForge **21.1.235 or newer**. Apotheosis also declares dependencies across the split family, including Apothic Spawners, Enchanting, Attributes, Placebo, and Curios. Resolve actual required/optional flags and ranges from the selected files; the table is not an exhaustive transitive dependency lockfile.

### 3.4 Namespace and culinary coverage

These targets are often handled by namespace-based equipment discovery or the common culinary system. Port their existing behavior without adding hard API dependencies unnecessarily. Rebuild item/food catalogs from the target jars and test that ingredients, ordinary blocks, and consumables are not misclassified as weapons or equipment.

| Existing provider target | NeoForge 1.21.1 candidate / evidence | Notes |
| --- | --- | --- |
| Epic Knights | [10.17](https://modrinth.com/mod/epic-knights-shields-armor-and-weapons/version/Pzhaw0LB) | `magistuarmory`; verify target item classes and equipment attributes. |
| Epic Knights: Addon | [2.5](https://modrinth.com/mod/epic-knights-addon/version/ZLkRGFj6) | Independently eligible addon. |
| Epic Knights: Antique Legacy | [1.14](https://modrinth.com/mod/epic-knights-antique-legacy/version/OQOu8iBP) | Independently eligible addon. |
| Epic Knights: Dark Ages | [1.5 NeoForge listing](https://www.curseforge.com/minecraft/mc-mods/epic-knights-dark-ages-addon/files/all) | Retain `darkagesarmory` only after confirming actual jar identity. |
| Aquaculture | [2.7.22](https://modrinth.com/mod/aquaculture/version/EVDXfAI9) | Preserve rod/gear classification and culinary behavior where applicable. |
| Call of Yucatán | [Unofficial port 1.0.13 listing](https://www.curseforge.com/minecraft/mc-mods/call-of-yucatan-unofficial-port) | Existing namespace is spelled `call_of_yucutan`; inspect the port rather than correcting IDs by display-name spelling. |
| Galosphere | [1.5.5](https://modrinth.com/mod/galosphere/version/IgULrnXA) | Do not carry old silver-recipe patches without reproducing the target-version defect. |
| The Undergarden | [0.9.6 beta](https://modrinth.com/mod/the-undergarden/version/sY4KZ9q3) | Eligible beta profile. |
| Deeper and Darker | [1.4.1](https://modrinth.com/mod/deeperdarker/version/TuD0Zvi3) | Preserve namespace gear gates. |
| Dragonsteel | [0.0.3-1.21.1](https://modrinth.com/mod/dragonsteel-more-magic-series/version/b4lGaPAk) | Verify this is the intended `dragonsteel` target by IDs and content, not name alone. |
| L_Ender's Cataclysm | [3.33](https://modrinth.com/mod/l_enders-cataclysm/version/PsPYpoCC) | Includes native combat perks as well as discovered gear. |
| Mowzie's Mobs | [1.8.2](https://modrinth.com/mod/mowzies-mobs/version/xgAXTl17) | Includes native combat perks; preserve owner/source attribution. |
| Medieval Siege Machines | [1.33](https://modrinth.com/mod/medieval-siege-machines/version/OVtxchAg) | Includes native interactions; gate only intended actions. |
| Fantasy Armor | [1.3.1-1.21.1](https://modrinth.com/mod/fantasy_armor/version/zp0jA17O) | Preserve `fantasy_armor` equipment coverage. |
| Nature's Aura | [41.10](https://modrinth.com/mod/natures-aura/version/kJ1hHmK0) | Keep existing namespace locks. Previously removed Aura perks must not be resurrected as part of the port. |
| Bosses of Mass Destruction | [NeoForge 1.3.3, file 8448640](https://www.curseforge.com/minecraft/mc-mods/bosses-of-mass-destruction-forge/files/8448640) | Use the Forge/NeoForge project, not the separate Fabric project's availability. |
| Farmer's Delight | [1.3.4](https://modrinth.com/mod/farmers-delight/version/XTVZDOol) | Knives/equipment and culinary effects are different responsibilities. |
| Dungeon's Delight | [matching release record](https://modrinth.com/mod/dungeons_delight/version/ObzSBT2S) | API version field says 1.5.0 while the downloaded filename says 1.5.2. Resolve metadata and hash before choosing a final pin. |
| Fruits Delight | [1.2.14](https://modrinth.com/mod/fruits-delight/version/TWbuEFZt) | Native food/component semantics. |
| Rustic Delight | [1.7.1](https://modrinth.com/mod/rustic-delight/version/sAaG4pSA) | Native food/component semantics. |
| Vintage Delight | [KOTS fork 0.3.3](https://modrinth.com/mod/vintage-delight-kots/version/w8hjwAkG) | Original target lacks a matching file in the checked catalog; audit this fork's namespace and food behavior separately. |
| Brewin' and Chewin' | [4.5.0](https://modrinth.com/mod/brewin-and-chewin/version/MbcR48Ou) | Meals/drinks, effect duration, and nested consumption. |
| Let's Do: Vinery | [1.5.6](https://modrinth.com/mod/lets-do-vinery/version/NmoLFrhq) | `vinery`. |
| Let's Do: Bakery | [Farm & Charm line 2.1.11](https://modrinth.com/mod/lets-do-bakery-farmcharm-compat/version/4pEnkp1M) | Current successor listing; do not omit because the legacy listing stops at 1.20.1. |
| Let's Do: Brewery | [Farm & Charm line 2.1.13](https://modrinth.com/mod/lets-do-brewery-farmcharm-compat/version/ZhOX0GeI) | Same identity check for current `brewery` behavior. |
| Let's Do: Candlelight | [Farm & Charm line 2.1.15](https://modrinth.com/mod/lets-do-candlelight-farmcharm-compat/version/4QhmIK8c) | Recheck current food and equipment IDs. |
| Let's Do: Meadow | [1.4.10](https://modrinth.com/mod/lets-do-meadow/version/7lmxOKYR) | `meadow`. |
| Let's Do: Farm & Charm | [1.1.29](https://modrinth.com/mod/lets-do-farm-charm/version/2eW1JdC8) | `farm_and_charm`; resolve dependency requirements of related mods. |
| Let's Do: Beachparty | [2.1.5](https://modrinth.com/mod/lets-do-beachparty/version/HN4rzKRl) | `beachparty`. |
| Let's Do: HerbalBrews | [1.1.4](https://modrinth.com/mod/lets-do-herbalbrews/version/kGYbyn9P) | `herbalbrews`. |

### 3.5 Omit, or distinguish explicitly

Availability is time-sensitive. Recheck these before finalizing the implementation manifest; absence here means no applicable release was established for the **identified original target**, not that no similarly named project could ever exist.

| Target | Research finding and scope decision |
| --- | --- |
| Official Tinkers' Construct and its existing addon suite | No official Tinkers' Construct NeoForge 1.21.1 artifact was established from the [official project](https://www.curseforge.com/minecraft/mc-mods/tinkers-construct) and matching Modrinth catalog. Exclude the old `tconstruct`/`slimeknights` adapter and addon bindings from the default port. A [Mantle 1.21.1 alpha](https://modrinth.com/mod/mantle/version/KmCa1VWK) alone does not make the dependent integration available. |
| Modern Foundry | A real [4.1.6 NeoForge release](https://modrinth.com/mod/modern-foundry/version/AQNC3CFB) exists. Inspected metadata uses **`modernfoundry`**, packages **`modernmods.modernfoundry`**, and required library **`hilt` ≥1.13**. It is an independently renamed [Tinkers-derived project](https://github.com/Modern-Mods/ModernFoundry), not a drop-in `tconstruct` artifact. Record this distinction; a new Modern Foundry integration is a separate expansion, not silently bundled into this port. Do not claim “no Tinkers-derived 1.21.1 mod exists.” |
| Tinkers addons | Exclude existing bindings for TCIntegrations, Tinkers Levelling Addon, Tinkers Delight, Tinkers Advanced/EtSTLib, Tinkers Thinking, Tinkers Jewelry, Katanas, and other TConstruct-only rule packs unless a matching usable base **and** addon combination is independently established. An unrelated addon dependency existing on 1.21.1 is insufficient. Preserve their Runic saved IDs dormant. |
| Jewelcraft by Jusey1 | No matching file established for the [actual project](https://modrinth.com/mod/jewelcraft). Exclude its curated/native adapter. Do not substitute a similarly named Jewel-Craft mod or Iron's jewelry mod. |
| MoreVanillaArmor by MelanX | No matching 1.21.1 artifact established for [MoreVanillaArmor](https://www.curseforge.com/minecraft/mc-mods/morevanillaarmor). Omit this half while keeping MoreVanillaTools. The Runic provider name `more_vanilla` does not mean an unrelated mod with that name. |
| Saints Dragons | No matching artifact established for [Saints Dragons](https://modrinth.com/mod/saints-dragons). Exclude its native adapter and target-specific data fixes unless a matching release appears. |
| Stalwart Dungeons | No matching artifact established for [the original project](https://www.curseforge.com/minecraft/mc-mods/stalwart-dungeons). Exclude target-specific support. |
| Jet and Elia's Armors | No matching artifact established for [the original project](https://www.curseforge.com/minecraft/mc-mods/jet-and-elias-armors). Exclude that namespace profile unless a target release is verified. |
| Spartan Fire / Spartan–Cataclysm addons | Base Spartan ports do not establish addon availability. No matching files established for [Spartan Weaponry: Ice and Fire](https://modrinth.com/mod/spartan-weaponry-ice-and-fire) or [SpartanCataclysm](https://modrinth.com/mod/spartancataclysm). Omit their dedicated tables/hooks when unsupported. |
| Epic Knights: Japanese Armory | The located [1.21.1 port](https://www.curseforge.com/minecraft/mc-mods/epic-knights-japanese-armory-1-21-1) is **Fabric**, so it does not qualify. Keep eligible Epic Knights siblings separately. |
| Epic Knights: Ice and Fire | No matching NeoForge 1.21.1 release established for [the addon](https://www.curseforge.com/minecraft/mc-mods/epic-knights-ice-and-fire). Ice and Fire CE and Epic Knights individually being available is insufficient. |
| T.O Magic 'n Extras / `traveloptics` | A [1.21.1 alpha exists](https://www.curseforge.com/minecraft/mc-mods/to-tweaks-irons-spells/files/6342780), but it is explicitly labeled **“DEPRECATED DONT USE”** and documents substantial missing content. Exclude the old 6.3.0 adapter and `tomCompatJar` from the supported default target; record this as **deprecated/incomplete upstream target**, not “no file exists.” Do not pretend the 1.20.1 hook profile supports this old partial alpha. |
| Bigger Stacks | New [unofficial 1.21.1 builds](https://modrinth.com/mod/bigger-stacks-unofficial/version/pBAyyns5) exist, so the old 1.20.1 representation profile cannot simply be reused. Implement a separately verified overlap/delegation profile where feasible; unsupported forks must trigger the safe Pack Mule behavior in section 8, not corrupt inventory. |
| Tetra, direct Botania/Blood Magic/Enigmatic Legacy integrations, removed Nature's Aura perks | These were already removed or not independently implemented in the inspected baseline. Do not recreate them as a supposed parity requirement. Botania/Create/Malum references belonging to TCIntegrations are not standalone Runic integrations. |

For excluded targets, remove active imports, dependency resolution, mixin entries, source-set compile requirements, runtime fixture requirements, obsolete pack patches, and promises in target-version documentation. Keep shared code that serves supported features. Keep stable data tombstones/orphan retention and useful loader-independent script contracts. **Do not remove Tinkering itself because Tinkers' Construct is unavailable.**

## 4. Source map and initial audit

Unless otherwise stated, Java paths below are relative to `src/main/java/com/otectus/runicskills/` at the pinned baseline.

| Area | Start here | Main porting concern |
| --- | --- | --- |
| Bootstrap/build | `RunicSkills.java`, `RunicSkillsClient.java`, root Gradle files, `META-INF/mods.toml` | FML initialization, event buses, dependency metadata, physical-side safety |
| Registries | `registry/RegistrySkills.java`, `RegistryPerks.java`, `RegistryCapabilities.java`, other `Registry*.java` | Stable IDs, custom registries, holder APIs, configuration-derived catalogs |
| Player state | `common/capability/SkillCapability.java`, `LazySkillCapability.java`, `registry/events/PlayerLifecycleHandler.java` | Attachment persistence, migration, clone/respawn, initial sync |
| Progression | progression services, `handler/HandlerSkill.java`, `LevelCaps`/`LevelCapMath`, perk/Power registries | XP transactions, budgets, immutable published snapshots |
| Networking | `network/ServerNetworking.java`, `network/packet/**`, `PacketRateLimiter.java` | Payload codecs, bounds, thread dispatch, protocol negotiation |
| Config | `config/snapshot/**`, config handlers and client editors | Schema parity, atomic publication, no server/client leakage |
| Gates | `integration/lock/**`, especially `LockProviderRegistry`, `LockOwnership`, `LockAction`, `auto/**` | Precedence, action domains, classification, reload/cache invalidation |
| Pack Mule | `common/inventory/**`, `StackRepresentationProvider`, `mixin/MixPackMule*`, item/byte-buffer mixins | Native stack codecs, per-owner capacity, conservation and recovery |
| Combat/effects | `common/combat/DamageContext.java`, `common/effects/**`, `registry/events/**`, `MixLivingEntity` | Damage stage semantics, duplicate procs, nested effects |
| Integrations | `integration/**`, `integration/common/**`, `mixin/<integration>/**` | Exact upstream APIs, safe lazy loading, verified hooks |
| Client | `client/**`, client mixins, GUI/HUD/tab code, resource handlers | New GUI layers, rendering APIs, original artwork and interaction parity |
| Verification | `src/test`, `src/gametest`, validation source set, Gradle checks | Carry behavioral tests; replace platform-specific harness assumptions |

Read these baseline documents end to end where applicable: [integration matrix](https://github.com/otectus/runic-skills/blob/7203163f0a14873a7be84f6356145b9ad0e6b6e5/docs/INTEGRATION_MATRIX.md), [2.2.0 implementation notes](https://github.com/otectus/runic-skills/blob/7203163f0a14873a7be84f6356145b9ad0e6b6e5/docs/IMPLEMENTATION_2.2.0.md), [2.2.1 compatibility ledger](https://github.com/otectus/runic-skills/blob/7203163f0a14873a7be84f6356145b9ad0e6b6e5/docs/COMPATIBILITY_LEDGER_2.2.1.md), [automatic gates](https://github.com/otectus/runic-skills/blob/7203163f0a14873a7be84f6356145b9ad0e6b6e5/docs/AUTOMATIC_GATES.md), and [content status](https://github.com/otectus/runic-skills/blob/7203163f0a14873a7be84f6356145b9ad0e6b6e5/docs/CONTENT_STATUS.md). Historical validation statements are useful baselines, not evidence the NeoForge build passes.

Inventory all Forge imports, reflection strings, fully qualified mixin targets, access transformers, resource codecs, dependencies, source sets, and test profiles. Search beyond imports: old package names occur inside strings, metadata, bytecode verification rules, embedded scripts, and documentation. Build a migration ledger with one disposition per mixin and optional module before deleting anything.

## 5. Build system, registration, and loading

### 5.1 Establish a reproducible NeoForge toolchain

Use the official [1.21.1 ModDevGradle MDK](https://github.com/NeoForgeMDKs/MDK-1.21.1-ModDevGradle) as the platform scaffold while preserving this repository's source and checks. At research time its files specified ModDevGradle **2.0.148**, Gradle **9.2.1**, Java **21**, Minecraft **1.21.1**, NeoForge **21.1.265**, and optional Parchment **2024.11.17 for 1.21.1**. These form a concrete starting set; NeoForge's Maven catalog also contains 21.1.266. Pin a resolved set rather than using `+` versions, and record any changes needed by upstream dependencies.

1. Replace ForgeGradle's plugin, `minecraft` extension, dependency transformation, run configuration, and reobfuscation assumptions with the chosen MDK's supported equivalents.
2. Update the wrapper, Java toolchain, CI JDK, IDE/run settings, and compilation target together. Preserve repository-specific validation tasks, adapting incompatible Gradle APIs instead of deleting them.
3. Configure normal client, headless dedicated server, GameTest server, data generation, and optional compatibility profiles. Keep their working directories isolated so profile state cannot contaminate other tests.
4. Replace `META-INF/mods.toml` with `META-INF/neoforge.mods.toml`; declare the correct loader, Minecraft range, dependencies, mixin configuration, logo/license, and display URLs. Do not mechanically reuse Forge dependency syntax or mark every compile-only integration mandatory.
5. Do not declare a NeoForge minimum earlier than APIs actually used. The selected Apotheosis family already needs 21.1.235. Test the minimum you advertise, or set a narrower honest range around the validated build.
6. Use current official mappings and optionally matching Parchment. Fix access transformers and reflection against the actual target names. Remove stale SRG-only assumptions from production validation.
7. Produce a normal user jar, sources where appropriate, and separate test/validation artifacts. Do not ship GameTests, test worlds, fake API classes, development tooling, or excluded-mod binaries in the release jar.

The old build has source sets for `legendarytabsApi`, `customnpcsApi`, `tideApi`, `jeiApi`, `l2tabsApi`, `gametest`, `validation`, and `tomCompat`. Review each. Use real supported API artifacts when available. If compile stubs remain necessary, require an isolated non-shipping source set plus binary/signature verification against the real runtime jar. A successful compile against a handwritten stub is not integration validation.

Remove the non-reproducible assumption that `../MCAReputation/build/classes/java/main` exists. Resolve a published NeoForge API/artifact or a versioned dependency build with a pinned source reference. A fresh checkout must build without neighboring projects, private caches, or untracked jars. Respect upstream licenses; resolve optional jars rather than bundling them into Runic.

### 5.2 Bootstrap and registries

Do not perform a global `net.minecraftforge` → `net.neoforged.neoforge` replacement. FML and event-bus packages have different homes, including `net.neoforged.fml` and `net.neoforged.bus`. Use the target MDK's injected mod event bus/container and current registration lifecycle. Register a handler on the correct bus exactly once.

Replace `MinecraftForge.EVENT_BUS`, legacy event subscriptions, DistExecutor patterns, registry wrappers, config-screen extension registration, and menu/network APIs deliberately. Account for subscriber API changes within recent 21.1 builds. Runtime mod detection alone does not protect a common class whose field, superclass, method signature, or static initializer resolves an absent mod or client class.

Port custom skill/perk registries with stable names and deterministic registration. The baseline explicitly disables registry saving/synchronization for configuration-derived catalogs. Preserve the intention: different local configuration must not create a failed registry handshake or erase server content. Use appropriately configured NeoForge custom registries or a deliberately equivalent internal catalog; document the choice. Register stable definitions independently of runtime enable/disable settings, and express availability separately.

Keep platform types at system boundaries where this reduces repeated work—player-state access, network dispatch, attributes, item inspection, and integration discovery are useful seams. Do not turn the port into an unnecessary generic platform framework.

### 5.3 Item APIs, components, enchantments, and resources

Audit every use of `ItemStack` NBT, share tags, food properties, potions, enchantments, attribute modifiers, damage, custom names, and equality. Minecraft 1.20.5 introduced data components; 1.21 also changes enchantments and resource formats. Read the [1.20.5 primer](https://docs.neoforged.net/primer/docs/1.20.5/) and [1.21 primer](https://docs.neoforged.net/primer/docs/1.21/) with the target sources open.

- Prefer native components for native state. Use custom data components only for Runic-owned per-stack state. Keep immutable values, persistent codecs, and network codecs consistent. Component mutation must replace the value or use supported update methods; do not mutate shared defaults in place.
- `CUSTOM_DATA` is a suitable bridge for genuinely arbitrary legacy custom NBT, not a substitute for understanding native enchantment, potion, durability, or attribute components.
- Resolve enchantments and effects through the correct holders/registry lookup. Store persistent namespaced keys, not transient numeric IDs. Rebuild caches after reload and avoid holding stale registry access across worlds.
- Review every copy/fingerprint/comparison used by gates, workshop quotes, inventory merging, and packets. A recipe preview must not mutate the live player's stack. Components that affect native behavior must participate in equality where the existing transaction requires them.
- Replace removed `ResourceLocation` constructors with appropriate factory/parsing methods, validating user/datapack strings instead of throwing during gameplay.
- Audit item/block/entity capability access under NeoForge separately from player progression attachments. Cache capabilities only with the target API's proper invalidation behavior.

Rename vanilla data folders where required: `recipes` → `recipe`, `loot_tables` → `loot_table`, `advancements` → `advancement`, `structures` → `structure`, and relevant tag directories such as `tags/items` → `tags/item`. Do not rename custom loader folders such as `runicskills/...` without also updating their schema and migration. Audit recipe result codecs, loot conditions, global loot modifier registration, damage types, and registry-aware serialization.

Review `forge:` common tags against the target's `c:` conventions case by case; they are not always one-to-one replacements. Generate/validate resources with the actual 1.21.1 codecs. Minecraft 1.21.1 uses data-pack format **48** and resource-pack format **34**; use the MDK's appropriate mod-pack metadata and the correct format for separately exported packs, rather than assuming one number means both. See the [official 1.21 release notes](https://www.minecraft.net/it-it/article/minecraft-java-edition-1-21).

## 6. Player state, lifecycle, and migration

### 6.1 Replace the player capability without losing its model

The current progression capability is attached under **`runicskills:skills`**. `SkillCapability` has data schema version **2**, the `dataVersion` key, retained/orphan storage under **`runicskills:retained`**, and TConstruct state under **`runicskills:tc_state`**. The existing retained-entry bound is 4096. Preserve compatibility with these encodings or provide explicit, fixture-tested converters.

Use a registered NeoForge `AttachmentType` for persistent player progression, with serialization supported by **1.21.1**, and a small access facade so systems do not each implement lifecycle logic. The [1.21.1 attachment documentation](https://docs.neoforged.net/docs/1.21.1/datastorage/attachments/) distinguishes persistence, clone behavior, and networking: automatic attachment synchronization from newer versions must not be assumed here.

Preserve, as applicable, skills, passive ranks, purchased/enabled perks, titles, equipped Powers, resource/progression state, cooldown persistence policy, retained unavailable IDs, inventory recovery, and any other serialized baseline fields. Classify each field explicitly as persistent, copied on death, reset on death, or transient. Keep effect windows, request rate limits, cached item inspection, and temporary combat contexts transient unless the baseline deliberately persists them.

Choose one authoritative clone strategy. Use `copyOnDeath` where suitable, or an explicit clone handler for policy-dependent copying, but do not perform both for the same state. NeoForge's return-from-End clone case requires particular care: existing data must not be copied into itself or merged twice. Preserve the baseline's deliberate handling of fake players; never allocate ordinary progression for automation merely because an event exposes a `Player` subtype.

Required lifecycle sequence:

1. Deserialize or create owned state with bounds and version handling.
2. Perform any one-time legacy import before presenting defaults as authoritative.
3. Reconcile installed integrations and current configuration without deleting retained data.
4. Derive attributes, capacity, and effective availability idempotently.
5. Publish the relevant player/config/catalog snapshots.
6. Clear only transient per-connection state on disconnect; persist owned recovery and progression.

Repeatable login, clone, dimension transfer, and reload must not multiply passive modifiers, reset caps, refill resources unintentionally, or grant rewards again.

### 6.2 Define migration honestly and implement a safe path

Support preservation of Runic progression from the baseline wherever the source data is available. Do **not** promise that an arbitrary Forge 1.20.1 modpack world can safely become a NeoForge 1.21.1 world; that also depends on every other mod and Minecraft's conversion path.

Build genuine legacy fixtures using the baseline. Check whether the target loader actually exposes the old `ForgeCaps["runicskills:skills"]` data during load. Merely using the same namespaced attachment ID does not prove that NeoForge will import it.

If direct import is supported by an observed path, implement it as an idempotent migration with a version marker and validation. If the old data is discarded or inaccessible before attachment loading, supply a separate offline converter or explicit export/import workflow rather than claiming migration works. Scope that workflow to Runic data keyed by player UUID and preserve the original inputs. Do not manufacture empty “successful” imports.

Migration requirements:

- Dry-run/report mode identifies converted, retained, rejected, and unknown fields/IDs. Never overwrite the only input copy.
- Validate lengths, counts, numeric ranges, duplicate IDs, missing registries, and source/destination schema versions. Recognizable data from a newer unsupported schema must not silently become defaults.
- Preserve unavailable integration allocations and namespaced IDs as dormant data. Exclude them from active budgets/effects according to the port's documented policy without automatically issuing exploitable repeated refunds.
- Do not remap `tconstruct` content to `modernfoundry` based on names alone. Their identities and item data are different.
- Preserve Runic-owned inventory recovery entries using registry-aware item decoding. Report unresolved item stacks and retain their recoverable source representation where feasible; never replace missing items with arbitrary items or drop them silently.
- Configuration migration must preserve custom costs, cap/budget settings, lock overrides, and explicit false/disabled values. Do not write default 1.21.1 config over a user's legacy config while determining compatibility.
- Record old modifier UUID cleanup and new namespaced modifier IDs so legacy Runic modifiers cannot survive alongside replacements. Remove only known Runic-owned modifiers.

Test a populated player, an empty player, a player with unknown IDs, one with omitted integrations, one with Pack Mule recovery, a malformed fixture, and a repeated import. A second import must not duplicate purchases, items, or rewards.

## 7. Networking and atomic configuration

### 7.1 Replace SimpleChannel with typed payloads

Port `ServerNetworking` and every registered packet to `CustomPacketPayload`, an explicit namespaced payload `Type`, a bounded `StreamCodec`, and `RegisterPayloadHandlersEvent`/`PayloadRegistrar`. Use direction-specific registrations and NeoForge's `PacketDistributor`. The [official 1.21.1 payload guide](https://docs.neoforged.net/docs/1.21.1/networking/payload/) is the API reference.

Use a new incompatible protocol revision—**19** is a reasonable initial successor to baseline 18—and update version consistency checks/documentation together. Do not advertise wire compatibility with Forge 1.20.1 or leave an acceptance predicate that admits absent/old clients. All players require the appropriate Runic build; optional content mods do not make Runic's protocol optional.

Create a packet inventory including at least: progression requests, passive signed adjustments, perk toggles, title selection, Power equip/procs/overrides, skill/catalog/visual state, config and requirement snapshots, stack inspection, integration status, guard state, Titan's Grip presentation, ender-chest requests, Tide journal messages, and any retained workshop messages. Mark obsolete or excluded-integration-only messages explicitly. Preserve needed API-free contracts without shipping dead native dependencies.

Keep common payload types/codecs independent of client-only handler classes. Register client handlers through the appropriate physical-side boundary. NeoForge handlers run on the main thread by default; if using network-thread decoding/work, enqueue all world/entity mutation and handle asynchronous failures. Do not accidentally run work twice by retaining old enqueue wrappers around a second dispatch path.

### 7.2 Validate every client request server-side

Client messages carry intent, never authoritative ranks, prices, budgets, damage, eligibility, cooldowns, item counts, or rewards. Validate the sender, current state, requested ID/action, server configuration, permission, menu/container ID, actual slot contents, expected transaction context, and relevant range before committing an action. Resolve stack fingerprints from the real server stack; a client-supplied stack is not proof of ownership.

Preserve packet rate limiting and clean it up on logout. Keep signed bulk passive adjustment as one bounded request so rate limiting does not discard all but one step. Clamp only according to the defined transaction semantics; reject malformed counts and overflow before mutation. Reject NaN/infinity where floating-point fields occur. Return authoritative state after denied/stale operations so the UI cannot remain optimistic indefinitely.

Snapshot all costs and prerequisites for a purchase, perform validation, and commit XP/progression exactly once. Preserve guards against callbacks/scripts causing nested purchases or duplicate refunds. Admin bypasses must be explicit and permission-checked.

### 7.3 Preserve snapshot consistency and real transport bounds

`ConfigSyncCP` already publishes chunked, revisioned configuration/requirement state. It uses bounds including 128 item entries, 256 typed gates per chunk, at most 512 chunks, and 262144 config bytes. Preserve the atomic model: assemble a complete candidate, validate it, then replace the previous immutable snapshot. Do not expose partially received rules or regenerate them on the client.

There is also a legacy `GameplayConfigCP` class with a **4 MiB** accepted payload bound, while its normal helper now delegates to the newer snapshot sender. Audit registration and remaining call sites rather than carrying both paths blindly. NeoForge 1.21.1's documented custom-payload limits are at most **1 MiB clientbound** and **less than 32 KiB serverbound**. Logical totals or old constants do not authorize a single oversized packet. Account for encoding overhead and actual encoded bytes, not entry counts alone.

Required behavior:

- One revision coherently identifies gameplay config, resolved gates, related availability, and schema information. Install correlated changes in a controlled order; avoid frames/ticks combining new budgets with old requirements.
- Bound chunk count, per-chunk bytes, total assembly memory, strings, arrays, identifiers, and decoded collections before allocation. Reject duplicate/conflicting chunks and impossible indices.
- Time out incomplete assemblies and clear them on disconnect, world change, or superseding revision. Do not mix chunks from different servers or revisions.
- A failed reload or malformed candidate leaves the last valid server snapshot in force and reports an actionable error.
- Server gameplay settings override local client defaults for that session. Disconnect restores the proper local context without overwriting the user's saved preferences.
- `/skillsreload`, successful config apply, and completed datapack reload rebuild the authoritative snapshot once, then synchronize it. Avoid rebuilding the entire catalog on every tick or tooltip.
- Send private progression to its owner. Send only necessary public visual state to tracking players, including newly tracking clients and the acting player when needed. Scope Power effects by dimension/range; do not broadcast all private state to everyone.

Provide deterministic encode/decode tests, truncated/oversized input tests, out-of-order assembly tests, schema mismatch handling, and an actual two-client dedicated-server test with different local configs.

## 8. Pack Mule and all inventory paths

### 8.1 Preserve the feature, redesign obsolete serialization

Pack Mule is a core feature and one of the highest-risk parts of this port. The baseline grants eligible natural-64 stacks capacities of **128 / 192 / 256** for its three ranks, in the explicit owner's inventory, offhand, and cursor. Natural-1/16 stacks, damageable items, and unsafe capability-bearing/stateful stacks are excluded. It does not globally increase every item's maximum.

The Forge implementation includes `MixItemStack`, `MixItemStackCount`, `MixFriendlyByteBuf`, `MixPackMuleMenu`, `MixPackMulePacketListener`, `MixPackMuleDrops`, and `StackRepresentationProvider`. Its old byte-count/sentinel/VarInt and NBT handling were written for the 1.20.1 item model. **Do not transplant those injections or the sentinel format into 1.21.1.**

Before choosing a target representation, inspect and test the target's native ItemStack persistence codecs, optional/non-optional stream codecs, component patch serialization, menu synchronization, entity-item packets, creative-slot handling, and item-handler transfer limits. Native count serialization may already eliminate some old patches. Verify this with real values above 127 and 255 instead of assuming either that everything works or that all old mixins remain necessary.

Keep three concerns separate:

| Concern | Required rule |
| --- | --- |
| Item identity / natural limit | Comes from the native item/components and applicable upstream API; remains compatible with ordinary inventories. |
| Owner-specific permitted capacity | Comes from the actual player's effective Pack Mule rank and destination context. Never infer the owner from a global client player or thread-global default. |
| Serialized representation | Must preserve legitimate counts losslessly and reject malformed input across disk and native packets. It must not turn serialization into permission to create oversized stacks anywhere. |

The native maximum-stack-size **component** has validation constraints, including a maximum of 99 in this version's component rules. Setting it to 256 is not a valid substitute for implementing Pack Mule. Do not raise every container's native capacity or hide an overflow count in arbitrary custom data without accounting for all native operations.

Define an explicit eligibility policy for the component era. Preserve the baseline's conservative exclusions while identifying which components are ordinary immutable stack metadata and which represent per-instance mutable inventory/fluid/energy or other state. Do not exclude every component-bearing item, since ordinary 1.21.1 items use components; do not merge unsafe stateful items just because their item ID matches.

### 8.2 Capacity, transactions, recovery, and conservation

Audit inventory pickup, direct insertion, manual clicks, right-click splits, drag crafting, quick-move/shift-click, hotbar swaps, offhand swaps, double-click collection, cursor carry, creative cloning/placement, recipe-book transfers, crafting outputs, merchant transactions, anvils, grindstones, smithing, hoppers/item handlers, drops, death, and container closure. Add other native menu paths reached by the retained adapters.

Preserve destination-specific capacity. A player with rank III may own a 256 stack, but moving it into an ordinary chest slot or modded machine must respect that destination's limit and leave the remainder owned. Moving between two players with different ranks must not borrow the higher rank. A client may display a stack count; only server rules authorize movement.

For every transaction, assert conservation of item identity/components and total quantity, with only the native operation's legitimate consumption, creation, or transfer changing ownership. For a pure move:

`before(source + destination + cursor + owned recovery) = after(source + destination + cursor + owned recovery)`

Use wide intermediate arithmetic and explicit bounds. Test 0, 1, 16, 63, 64, 65, 99, 100, 127, 128, 129, 191, 192, 255, 256, over-cap values, and malformed negative/overflow encodings at the appropriate layer. Empty/zero states must follow native conventions; malformed negative counts must not turn into free items.

When a rank or configuration is reduced, normalize into available legal slots. Preserve unplaced excess in the bounded persistent recovery mechanism and expose how to recover it. Do not truncate, delete, overwrite occupied slots, or make the excess grow through repeated normalization. Recovery writes and removals must follow the same ownership/commit discipline as ordinary inventory operations.

Drops must respect natural stack limits. Reproduce the baseline's cancellation and grave-mod ownership rules: a canceled toss or failed spawn must restore the items exactly once; a grave handler that has taken ownership must not also leave a Runic recovery copy. Test whole-stack toss, one-item toss, death drops, canceled drops, disconnect with a nonempty cursor, and server restart while recovery exists.

### 8.3 Coexistence with Bigger Stacks and other transformers

`StackRepresentationProvider` chooses one representation owner early, before relevant mixins are applied. Preserve this architectural decision. Re-audit every NeoForge fork because the old verified `biggerstacks` 1.20.1 build and old `BigCount`/sentinel assumptions do not certify a new implementation.

Use explicit states equivalent to Runic-owned representation, verified external delegation, and unsupported overlap. Decide from mod identity, version, and proven structural compatibility; log one useful diagnostic. Do not enable two incompatible stack-codec rewrites simultaneously, and do not switch a representation owner during a config reload after classes have transformed.

For an unsupported overlap, disable the conflicting Runic capacity enhancement or reject that specific unsupported combination before play if there is no safe coexistence path. Explain the affected feature. Preserve existing inventory and recovery data; never clamp external stacks just to satisfy Runic's preferred cap. This fallback is for an unverified external combination, not an excuse to disable Pack Mule in the normal supported build.

The release gate is an actual packaged-jar dedicated-server session with two clients at different ranks, native menu operations, death/rejoin/restart, and disk plus packet round trips. Unit tests of a standalone count codec are necessary but insufficient.

## 9. Combat, attributes, effects, and Powers

### 9.1 Map damage stages by behavior

Audit every existing combat subscriber and mixin: what must be decided before a hit, what modifies incoming damage, what depends on armor/shields, and what rewards a committed result. Do not map every old `LivingHurtEvent` or `LivingDamageEvent` handler onto a single new event.

The actual NeoForge **1.21.1** sources establish the following distinctions:

| Target event | Stage / capability | Runic implementation consequence |
| --- | --- | --- |
| [`LivingIncomingDamageEvent`](https://github.com/neoforged/NeoForge/blob/1.21.1/src/main/java/net/neoforged/neoforge/event/entity/living/LivingIncomingDamageEvent.java) | Incoming attempt after invulnerability checks and before mitigation; supports cancellation and damage-container/reduction changes | Suitable for pre-mitigation decisions only when that matches the original effect. |
| [`LivingDamageEvent.Pre`](https://github.com/neoforged/NeoForge/blob/1.21.1/src/main/java/net/neoforged/neoforge/event/entity/living/LivingDamageEvent.java) | Damage after armor/potion reductions, **before absorption** in this branch; mutable damage but not a cancellable event | Preserve intended arithmetic and avoid treating this amount as final health lost. |
| `LivingDamageEvent.Post` | Notification after the damage process with committed result information | Read-only rewards/telemetry where appropriate; do not try to retroactively cancel or edit damage. |
| `LivingShieldBlockEvent` | Shield-specific path | Re-evaluate blocking, guard, counterattack, stamina/resource costs, and successful-block rewards on the actual outcome. |

Read the checked-out target source rather than copying behavior from 1.21.4 or newer documentation. Event names can remain similar while ordering changes.

Preserve `DamageContext` and related recursion/ownership guards. One physical hit, native spell impact, projectile, summoned attack, or chained proc must not award the same Runic bonus through several paths. Handle direct attacker, projectile owner, summon owner, damage source, and current target deliberately. Damage initiated by a Runic proc must carry enough context to avoid self-triggering feedback loops while still allowing explicitly intended interactions.

Recheck zero/negative damage, invulnerability, cancellation, shields, armor, resistance, absorption, critical hits, lethal damage, knockback, reflected damage, damage-over-time, sweeping/AOE attacks, offhand attacks, ranged attacks, and PvP permissions. Rewards tied to successful damage must not fire on a canceled or zero-result preview. Do not give mana, health, XP, or cooldown refunds merely because a pre-event happened.

### 9.2 Attribute identity and delegation

Port UUID-based attribute modifiers to stable namespaced modifier IDs and the target operation names, including `ADD_VALUE`, `ADD_MULTIPLIED_BASE`, and `ADD_MULTIPLIED_TOTAL`. Audit each conversion numerically; similarly named multiplication operations are not interchangeable. Native attributes are accessed through current holders. Replace old Forge reach attributes with the appropriate vanilla block/entity interaction-range attributes where applicable.

Maintain one owner for each Runic contribution. Apply changes when effective ranks/equipment/config change or through a deliberately bounded reconciliation path. Repeated ticks, login, death, dimension changes, and reload must be idempotent. Remove only known Runic modifiers, never all modifiers of a target attribute.

Preserve delegation to Apothic Attributes where it owns an overlapping mechanic. Its mod ID changed; leaving `isLoaded("attributeslib")` would incorrectly activate fallback behavior and can double-apply bonuses. Distinguish “Attributes installed” from “full Apotheosis installed” and from the user's per-integration toggle. Define and test which existing effects require each module.

### 9.3 Incoming effects and consumables

The baseline's `IncomingEffectPolicy`, `EffectApplicationContext`, and `MixLivingEntity` address recursive effect application. Port that design as a single, bounded transformation at the actual incoming effect boundary. Do not reintroduce an “effect added → call addEffect again” loop.

Preserve duration, amplifier, ambient/visibility flags, infinite durations, hidden-effect chains, and special native data. Apply each eligible Runic transformation once. Scope consumption context to the correct player/item and unwind it reliably through exceptions; nested food/potion/custom-mod effects must neither leak context nor bypass legitimate processing through an overly broad global guard.

Read nutrition, saturation, and potion/effect data using the 1.21.1 component APIs. Ensure one consumption is credited once even when several mods observe it. Cover ordinary foods, drinks, bottles, bowls/containers, custom finish-use implementations, canceled consumption, and food-driven secondary effects. Preserve any intended refunds or container returns without duplicating native remainders.

### 9.4 Powers and progression dispatch

Port every active Power dispatcher, cooldown/resource transaction, trigger condition, target selector, and visual packet. Preserve unlock tiers, equipped state, selection limits, cooldown persistence policy, and source ownership. Maintain the baseline distinction between passive effects and player-triggered or event-triggered Powers.

Generate coverage from registered Power IDs to actual handlers and tests. Retain deliberate no-op/dormant states only where the baseline or unavailable dependency warrants them, with accurate UI feedback. Do not turn optional-mod Powers into unrelated vanilla effects to hide missing integrations.

Check scheduled effects and cached entity references across logout, death, unload, and dimension changes. Resolve live entities by safe identifiers when needed, and cancel or expire orphaned work. Particle/sound/client animation failures must not commit gameplay twice. Test multiplayer observers separately from the triggering client.

## 10. Equipment gates, automatic inference, and native transactions

### 10.1 Preserve typed actions and precedence

The baseline `LockAction` contains:

| Target domain | Existing actions |
| --- | --- |
| Item / stack | `USE`, `ATTACK`, `EQUIP`, `CRAFT`, `TAKE`, `MINE` |
| Spell definition | `CAST` |
| Block | `INTERACT_BLOCK`, `PLACE_BLOCK`, `MINE_BLOCK` |

Keep the distinction between the mining tool and the block being mined. A workstation interaction gate must not automatically prohibit breaking that workstation. A spell's gate must not replace the equipment gate of its book.

Preserve all existing manual/config/datapack overrides and explicit allows ahead of inferred rules. Port the current source-priority resolver as a tested policy rather than rebuilding precedence from informal assumptions. Review the current ordinal-based packet encoding: either preserve existing order in the new protocol or deliberately use stable named IDs with bounds; never reorder persisted string meanings.

Retain `LockOwnership` semantics. For example, the installed Apprentice's Codex namespace remains claimed even when its Runic integration is disabled, so universal inference does not silently reintroduce the very gates the user turned off. Apply this principle consistently to dedicated providers with explicit ownership.

For every denied action, verify that the check runs **before** native consumption, output removal, durability loss, cooldown, mana deduction, recipe advancement, or reward. Use native cancellation/validation hooks where available. If only a mixin can intercept the transaction early enough, prove the exact injection point against the selected runtime artifact.

### 10.2 Port automatic gate generation as a deterministic server operation

Preserve LIVE/FROZEN modes, configured namespaces, item/mod opt-outs, level multipliers, confidence thresholds, provenance, diagnostics, and reload behavior. Build from authoritative registries, component-aware item properties, tags, recipes, and supported adapter metadata. Publish immutable results to clients.

Do not perform expensive recipe traversal per tooltip, per click, or every tick. Build/cache an index per relevant server/config/resource revision. Bound recursion in recipe graphs and handle cycles, missing recipes, alternate ingredients, and ambiguous item roles. When evidence is insufficient, abstain or use the baseline's documented conservative fallback; do not generate extreme requirements from a guess.

Revalidate keyword false positives and exclusions: `bowl` is not a bow, `waxed_*` is not an axe, mushrooms with “cap” are not helmets, and fishing/lightning rods are not magic staves. Components, native classes, and curated metadata should outrank ambiguous names where the existing design intends that.

Cover new vanilla 1.21.1 content sensibly, including the mace and its enchantments, without inventing an unrelated balance redesign. Native item roles and action-specific checks must prevent a new equipment type from bypassing progression or acquiring a nonsensical gate. Include hybrid weapons/tools, offhand items, armor, Curios slots, dynamically modified gear, and renamed/tagged stacks.

Keep the server's configured skill cap as the source for requirement scaling. Validate boundary behavior at representative caps such as 32, 64, 100, and 1000 and preserve custom literal budgets. A cap change must update requirements, UI, and availability in the same accepted revision.

### 10.3 Native menus and interaction ordering

Trace crafting result slots, anvils, enchantment tables, smithing, grindstones, trading, native mod workstations, equip paths, and held-item use. Client disabling/tooltips are presentation; server checks enforce the rule.

Test denied shift-click, number-key swap, drag/collect actions, automation-origin operations, and output transfer as well as ordinary left-click. Prevent “preview allowed, commit denied after ingredients consumed” and “blocked output repeatedly grants recipe rewards.” Preserve vanilla/mod transaction rollback and recipe remainders. Runic should not own a transaction that the native mod already canceled.

Preserve action origin and actor identity. A dispenser, summoned entity, fake player, or machine should follow the baseline's intentional automation policy, not accidentally inherit the last real player whose screen was open. Where an action has no meaningful player owner, abstain or apply the documented non-player behavior explicitly.

## 11. Implement integrations against native target behavior

### 11.1 Common adapter contract

For every retained adapter, document detection, required API, registration, native event/mixin hook, observed outcome, consumed/refunded resources, stacking policy, persistence, client presentation, and tests. Preserve the baseline `integration/common` separation between availability, rules, equipment, effects, and reward dispatch where useful.

Use lazy entry points or physically isolated classes for optional APIs. Do not place third-party types in common registry fields, unconditional method references, common payload records, or static initializers. Apply the same rule to annotations, class literals, inheritance, and reflected initialization. A `try/catch` around instantiation does not prove the JVM will never link the absent type earlier.

For a supported artifact, required hooks must verify and execute. Do not mark every mixin `require = 0`, swallow all reflection failures, or label a loaded mod “supported” while its hooks are skipped. For an unknown version, produce a precise unsupported-version status and a safe, narrowly scoped fallback. Decide separately whether generic equipment classification is safe and whether the native behavior integration must be disabled.

### 11.2 Iron's Spells, Ars, and Apprentice's Codex

For Iron's, preserve the 2.2.1 separation between book chassis requirements and per-spell cast requirements. Re-audit `data/runicskills/irons/book_profiles.json` against 1.21.1 items/recipes/attributes; do not assume the old ten reviewed rows remain correct because the mod's release number looks the same.

Preserve reviewed-profile → detached chassis metadata → documented conservative fallback/abstention behavior. Inspect a detached stack, never temporarily edit the player's book. Inscribing or removing a spell must not arbitrarily reprice the entire book unless the native chassis actually changes.

Evaluate the **selected native spell level**, not the effective level after gear/perk buffs. Otherwise a perk increasing spell level can make a previously permitted spell uncastable. Preserve explicit spell-rule precedence, the master spell-lock switch, school-gating settings, and the choice between metadata-based and legacy-level models; do not sum two alternative formulas.

A denied cast must leave mana, cooldown, scrolls, charges, and spell contents unchanged. A successful cast must pay and reward exactly once through its native lifecycle. Verify channeling, instant casts, scroll casts, canceled casts, addon spells, summons, projectiles, and multi-hit spells. Resolve actual source ownership rather than awarding every nearby player.

For Ars Nouveau, port real 5.x spell/glyph/equipment and mana hooks. Preserve the existing Runic effect and requirement semantics. Do not route an Ars event through an Iron's adapter merely because both are magic. Review overlap where more than one supported integration observes the same native cast or projectile.

For Apprentice's Codex, re-audit the typed catalog and actual target mod entries rather than freezing the old “116 rules / 186 entries” count as a correctness target. Preserve separate equipment, spell-container, block-operation, ledger, dispenser/automation, and native output behavior. Port the API-free lock provider independently from classes importing `jp.aquafactory` APIs. One disabled adapter must not make the universal estimator reclaim its namespace.

### 11.3 Apotheosis's split modules

Port `ApotheosisIntegration`, `ApothicAttributesIntegration`, `ApothicAttributesPerksIntegration`, `ApothicPassiveHelper`, and `MixApothEnchantmentMenu` by responsibility, not by replacing one package prefix.

- **Adventure/affixes/gems/sockets:** inspect the 8.x item/component APIs and current native event points. Preserve rarity gates, socket calculations, and benefits without mutating cached shared definitions.
- **Attributes:** use actual `apothic_attributes` holders and avoid fallback double application. Test the module alone where upstream dependencies permit, and together with Apotheosis.
- **Enchanting:** use `apothic_enchanting` presence and its real menu implementation for table-specific behavior. Handle appropriate vanilla-table fallback separately.
- **Runtime enchantment levels:** NeoForge provides [`GetEnchantmentLevelEvent`](https://github.com/neoforged/NeoForge/blob/1.21.1/src/main/java/net/neoforged/neoforge/event/enchanting/GetEnchantmentLevelEvent.java). Its runtime-level query semantics are not automatically equivalent to changing stored enchantments or the table's allowable cap. Audit the old Apotheosis Wisdom behavior and implement the correct layer or layers. Avoid calling the same effective-level accessor recursively inside its event.

Do not keep the old Placebo event import, or claim parity after redirecting it to an event that cannot change the actual intended outcome. Test gameplay enchantment effectiveness, stored levels, tooltip display, native table preview, and final enchanting result independently.

### 11.4 Native weapon, fishing, workshop, and food integrations

For Simply Swords/Simply More, inspect native gem effect phases and ability use. Distinguish passive updates, successful hits, manual activation, and cooldown/resource payment. Revalidate shared weapon classifiers and event deduplication across Better Combat and Runic's generic combat layer. Native effect success is the trigger, not merely holding a named weapon.

For Tide/Starcatcher, test casting, failed attempts, successful catch, retrieval, native loot, durability/bait/tackle consumption, journal access, and attribution to the correct fishing player. Do not grant the same reward at both pre-catch and result delivery. Preserve the independent rod/equipment requirements.

For Overgeared and other retained workstations, inspect their actual recipe/operation commit point, not only block interaction. Quotes must be derived from server state and invalidated by input/config changes. A preview is not a completed craft. Repeated packet requests, canceled actions, and transfer failures must not consume resources or issue bonuses twice.

For guns, handle the actual projectile/hitscan/shooter APIs of each selected target. Do not award melee-only effects for a gun's incidental item swing or apply both a generic projectile reward and the native gun reward to one shot. Cover reloads, empty magazines, canceled shots, burst/automatic fire, multi-projectile shots, and non-player shooters where applicable to baseline behavior.

For Ice and Fire CE, Spartan forks, and other community ports, compare real registries, material tiers, class hierarchy, and event signatures. Revalidate shields versus weapons and two-handed restrictions. Only claim the exact tested fork(s), with separate profiles where they differ.

For culinary mods, prefer the existing shared component-aware food pipeline over hard dependencies for each namespace. Port native special hooks only when needed to preserve an existing behavior. Excluding one unavailable culinary addon must not disable vanilla or other mods' food effects.

### 11.5 Quests, scripts, reputation, and colonies

Keep Runic's internal progression events authoritative and post-commit. FTB Quests tasks should observe a successful state transition exactly once, survive quest/player reload, and follow native team semantics. Test thresholds, already-satisfied tasks on login, respec/admin changes, and invalid or retired IDs. Do not emit fake completion merely because an unavailable integration's task was loaded.

For KubeJS, retain documented names and payload fields where possible and publish migration notes for unavoidable changes. Keep callbacks on the intended server lifecycle. Validate script-supplied values, preserve nested-mutation guards, and ensure a thrown script error cannot leave half-spent XP or half-applied config. Existing Tinkers-specific events may remain documented inert/deprecated contracts if harmless, but cannot import an unavailable native API or pretend to fire.

Port MCA Reputation and MineColonies against actual NeoForge APIs and preserve actor/owner/colony permissions. Do not convert all reputation changes or worker interactions into unrestricted player bonuses. Test the integrations absent, present, disabled, and together with other progression listeners.

### 11.6 Remove obsolete cross-mod repair patches unless still justified

`PackDataCompatibility` contains targeted repairs for old Starcatcher/Saints/Tide data and old Galosphere recipes. `BielggClientCompatibility` contains a version-specific client workaround. Reproduce the original problem on the exact new target before carrying either repair forward. Wrong-version resource replacement or callback removal can damage a correctly ported upstream mod.

Retain a patch only with a bounded affected-version condition, evidence, a regression test, and a clear removal condition. Never use a broad catch-all compatibility patch as a substitute for fixing Runic's own data or hook assumptions.

## 12. Client presentation, input, and accessibility

Port the existing interface faithfully before making incidental layout changes. Preserve the 2×5 skill arrangement, current icons/artwork, visual hierarchy, navigation, bulk controls, perk information, titles, Powers, and lock explanations. Use before/after screenshots from the baseline and target at the same resolution/GUI scale.

Replace the old Forge overlay registration with the target's [`RegisterGuiLayersEvent`](https://github.com/neoforged/NeoForge/blob/1.21.1/src/main/java/net/neoforged/neoforge/client/event/RegisterGuiLayersEvent.java), `VanillaGuiLayers`, and current layer rendering signature. Audit `MixForgeGui` as an obsolete target rather than attempting to redirect its old owner string. Place layers deliberately relative to vanilla HUD elements and other retained overlays.

Audit GuiGraphics, font/component rendering, scissor regions, pose transforms, blits, vertex/buffer APIs, partial-tick/DeltaTracker use, tooltip wrapping, screen lifecycle, and input callbacks. Do not use rendering to mutate gameplay state. Restore render state so a Runic widget cannot tint or clip another mod's UI.

Required interaction checks:

- Exactly one appropriate inventory entry/tab: vanilla fallback, Legendary Tabs, or L2Tabs according to the existing priority policy. Test multiple tab systems installed, disabled systems, creative inventory, recipe-book expansion, and JEI exclusions.
- GUI scales 1–4 and Auto, small windows, resize while open, fullscreen changes, long translated text, large caps/numbers, and nondefault key bindings.
- Mouse and keyboard focus, scroll boundaries, visible selection, Escape/back behavior, and tooltips for locked, unavailable, and dependency-dormant content.
- Config editors support correct permissions and session ownership. A remote player cannot edit authoritative server gameplay settings through a local screen. Cancel and resize do not save or mutate effective settings; successful apply is atomic and acknowledged.
- No duplicate sound/particle/Power animation from both client prediction and server confirmation. Remote observers receive needed Titan's Grip/guard state when they begin tracking, after respawn, and after equipment changes.
- Existing reduced-effects/accessibility preferences, legible text, sufficient indication beyond color alone, and animations that do not obscure actionable information. Preserve baseline options and avoid new mandatory camera effects.

Ensure the dedicated server never loads `Minecraft`, GUI/render classes, YACL screen implementations, JEI client classes, or client-only tab APIs through a common initializer. Test this with a real headless launch, not only an import scanner.

## 13. Mixin and production-artifact verification

Maintain a row for every baseline mixin: old target, purpose, target-version replacement, supported dependency profile, new descriptor/injection point, and validation. Prefer public events or APIs when they provide the same ordering and semantics; keep a narrow mixin where needed to preserve correctness.

Port `RunicSkillsMixinPlugin` to the new dependency identities and version profiles. Make applicability decisions before optional targets are loaded. Keep client mixins physically client-only. Use the actual transformed/production target when checking descriptor compatibility; development mappings and compile stubs are not proof.

The baseline's `checkMixinRemapping` and `verifyShippedRefmap` enforce Forge/SRG-era expectations. NeoForge's production mapping/toolchain behavior differs. Replace these checks with equivalent target-aware checks rather than demanding old `m_...` / `f_...` names or deleting verification. Follow the selected toolchain's handling of mixins and refmaps. Inspect what the **built jar** actually contains and loads.

Review MixinExtras packaging against what the selected NeoForge runtime already provides. Do not blindly retain a Forge-specific jar-in-jar artifact, duplicate libraries, or relocate classes that upstream APIs expect by their real names.

Retain/adapt these existing checks and their intentions:

| Existing check | Required preserved invariant |
| --- | --- |
| `checkSidedImports` | Optional/client APIs do not leak into always-loaded code. Extend beyond old `slimeknights` and Codex patterns to all retained target modules. |
| `checkLockProviders` | Every applicable lock generator is registered once; removed targets do not leave dangling provider assumptions. |
| `checkVersionConsistency` | Artifact, metadata, documentation, protocol, and fixture expectations agree. |
| `checkLangParity` | Supported locales have appropriate keys; skipped integrations do not leave broken references in visible core screens. |
| `checkMixinInventory` | Listed and implemented mixins agree; removals/replacements have explicit reasons. |
| `checkYaclAutogen` | Generated config UI/schema remains complete and consistent with authoritative config. |
| Mixin/refmap/production verification | Required hooks apply correctly in the actual packaged NeoForge environment. |

Do not count a test as passing when its profile quietly omitted the relevant mod, its fixtures could not load, or its required hooks were skipped. Emit a machine-readable integration status report with supported, absent, disabled, unavailable, unsupported-version, and failed-verification states kept distinct.

## 14. Validation plan

### 14.1 Keep and adapt existing tests

Port the baseline tests rather than replacing them with a handful of boot checks. Useful starting points include `PackMuleGameTest`, `PacketBoundsGameTest`, `IncomingEffects220GameTest`, `DamageContextGameTest`, `AutoGatesGameTest`, `ApothicGameTests`, `ApothicDelegationGameTest`, Codex GameTests, `LockProviderRegistryTest`, `LockGenTest`, `DamageContextTest`, and the perk/Power coverage tests. Rename or replace obsolete harness pieces while preserving what each test proves.

Move excluded-target tests out of the default NeoForge execution set with an explicit manifest reason. Do not mark a TConstruct test successful when TConstruct was absent. Keep loader-independent arithmetic/schema tests that remain valuable even if their old native adapter is excluded.

Use real native objects and transactions for integration tests. A fake class matching an old API signature cannot verify an upstream event, menu, registry, or mixin. Where test environments cannot reproduce a visual or multiplayer behavior, list it as unverified and complete the corresponding manual session before release.

### 14.2 Required scenario matrix

| Area | Minimum scenarios | Pass criterion |
| --- | --- | --- |
| Core installation | Required dependencies only; fresh world; client and headless server | Starts, joins, opens screens, and plays without optional classes or unresolved resources. |
| Progression | Purchase, insufficient XP, cap boundary, bulk adjustment, toggle, respec, admin change, nested callback | Exact cost/state changes once; no bypass, negative balance, reset, or duplication. |
| Lifecycle | Logout/login, death, respawn, End return, dimension transfer, server restart | Correct persistent/transient state and no duplicate modifiers or recovery items. |
| Migration | Genuine schema-2 fixture, unknown IDs, omitted integrations, malformed/newer data, repeated import | Successful data retained; unsupported input reported; repeated conversion is idempotent. |
| Configuration | Caps 32/64/100/1000, custom budgets, invalid config, failed reload, different client defaults | Consistent server authority; atomic accepted revision; previous valid state survives failure. |
| Network | Missing/old Runic client, schema mismatch, malformed requests, truncation, huge counts, replay/stale menu, incomplete chunks | Clear rejection/denial, bounded allocation, no state mutation or stale mixed snapshot. |
| Pack Mule | Rank 0/I/II/III, boundary counts, all relevant click modes, containers, automation, toss/death/recovery, restart | Correct capacity and conservation; no count wrap, packet desync, loss, or duplication. |
| Combat | Melee, offhand, ranged, spell, summon, AOE, shield, canceled/zero hit, absorption, proc chains | Correct stage, ownership, stacking, and at-most-once reward behavior. |
| Effects/food | Nested applications, hidden/infinite effects, potion/food/custom consumption, canceled use | Transform once, preserve native data and remainders, no recursion/stack overflow. |
| Gates | Manual allow/deny, inferred rules, disabled provider, hybrid item, spell/book split, block actions, native result slots | Correct precedence and action domain; denied operations consume nothing. |
| Optional loading | Every retained integration absent, enabled, and disabled; unknown-version profile | No unsafe linking; supported hooks active; unsupported status accurate. |
| UI | GUI scales, resize, large values, localization, inventory-tab combinations, JEI, remote settings | Readable, actionable, no duplicate tabs, no hidden controls or unauthorized writes. |
| Multiplayer | Dedicated server, two simultaneous clients with different ranks/local configs | Same authoritative rules, private state isolation, correct remote visuals and inventory transfers. |
| Production artifact | Clean install using built jars and resolved dependencies, not the IDE classpath | Same core and integration behavior; all required mixins/resources load. |

Use randomized/property-style sequences where they add value, especially item conservation and config/chunk assembly. Favor assertions about behavior over tests that simply mirror a setter or prove a class exists.

### 14.3 Compatibility profiles

First test each API-heavy integration alone with its necessary dependencies. Then test meaningful interactions:

1. Iron's + Ars + Apprentice's Codex + Curios.
2. Apotheosis + Apothic Attributes + Apothic Enchanting + their required family libraries + Curios, including native enchantment-table behavior.
3. Better Combat + Simply Swords + Simply More + the chosen Spartan ports, including Titan's Grip and remote animation.
4. Tide + Starcatcher + applicable food/fishing content; Overgeared with its native menus.
5. KubeJS + FTB Quests + progression changes, reloads, and administrative actions.
6. MineColonies + MCA Reputation where their selected dependencies coexist.
7. Each gun profile independently, followed by coexistence tests for duplicate native/generic damage processing.
8. The chosen Bigger Stacks fork profile, plus deliberate unsupported-overlap detection.
9. A representative content-heavy pack covering namespace discovery, culinary effects, recipe graphs, configuration size, and all claimed optional adapters that can legally coexist.

Do not force mutually incompatible upstream versions into one artificial “everything” profile. Record those constraints, test valid combinations, and avoid claiming broader support than the evidence.

### 14.4 Commands, artifacts, and evidence

Configure the port so these ordinary tasks exist or document their exact replacement names:

```bash
./gradlew --version
./gradlew clean build
./gradlew test
./gradlew runGameTestServer
```

Run data generation/validation and production validation through the actual tasks configured for the new project. Use `./gradlew tasks --all` to verify task names rather than copying obsolete flags. Do not use `--offline` for the initial clean dependency-resolution test; a warm local cache can hide broken coordinates. Run subsequent offline checks only for the distinct reproducibility property they test.

Preserve a test report with exact commit, artifact hash, Java/Gradle/NeoForge versions, dependency manifest, commands, profile names, assertions, failures fixed, and remaining limitations. Include screenshots for UI comparisons and logs/results for dedicated-server and production-mixin checks. Baseline docs' historical pass counts must not be copied into the new report as current results.

Profile server tick cost, per-player tick handlers, automatic-rule reload time, snapshot sizes, allocations during item inspection, and GUI frame behavior with multiple players and a large catalog. Cache immutable derivations by revision, avoid full registry/recipe scans in hot paths, and send state on changes rather than every frame. Keep the optimization evidence separate from correctness claims.

## 15. Recommended implementation sequence and exit gates

| Milestone | Work | Required exit evidence |
| --- | --- | --- |
| 0. Freeze and inventory | Pin 2.2.2 baseline; enumerate content/mixins/packets; resolve availability and exact dependency set; capture legacy data and UI fixtures | Committed parity ledger and compatibility manifest; no unresolved project-identity assumptions in chosen profiles |
| 1. Native platform | Java 21/MDK build, metadata, registries, resource formats, client/server isolation; isolate excluded APIs | Clean build and core client/headless boot using only declared required dependencies |
| 2. State and protocol | Attachments, lifecycle, schema migration, typed payloads, atomic config, progression transactions | Legacy fixture tests, lifecycle tests, real join/reload, server authority confirmed |
| 3. Core gameplay | Attributes, damage/effects, Powers, menus, item components, gates, Pack Mule | Core behavioral tests plus native inventory conservation; no sacrificed core functionality |
| 4. Supported integrations | Port exact API-heavy targets, curated/namespace providers, scripting/quests, UI tabs; verify hooks per profile | Each claimed target passes native-operation tests and absent/disabled tests |
| 5. Presentation | Complete UI/render/input port; preserve assets; local/remote visuals and config permissions | Screenshot comparison, GUI-scale tests, headless safety, two-client visual checks |
| 6. Production validation | Packaged jars, dependency intersection, cross-mod profiles, migration workflow, multiplayer/restart, performance | Reproducible release candidate with actual reports and no unverified “supported” claims |
| 7. Delivery | Update target README, install/migration docs, generated matrices, changelog, source/artifact metadata | User-ready jar and source changes with exact compatibility/exclusion list |

Work through compile failures by subsystem; use temporary branch-local isolation to establish milestones, but remove temporary feature disables before declaring parity. Commit coherent changes with explanations of behavior and validation. Do not silently bypass a milestone because the next feature appears easier to demonstrate.

## 16. Final acceptance checklist

- [ ] Based on the current relevant 2.2.2-or-newer implementation, not accidentally on older default `master`.
- [ ] Native NeoForge 1.21.1 / Java 21 build; clean checkout resolves declared dependencies and produces the expected jar.
- [ ] Ten core skills and all applicable baseline progression, perks, passives, titles, Powers, settings, commands, and assets accounted for.
- [ ] Unsupported dependencies omitted cleanly, with preserved dormant data and precise reasons; community ports and renamed successors correctly distinguished.
- [ ] Required optional hooks verified against exact runtime artifacts; no blanket suppression of injection/linkage failures.
- [ ] Player state survives lifecycle transitions; migration is demonstrated or a concrete safe export/import/conversion workflow is supplied with its limits.
- [ ] Protocol rejects incompatible clients; requests are bounded and server-authoritative; configuration/rule revisions publish atomically.
- [ ] Pack Mule works at 128/192/256 through native menu, network, disk, death, and recovery paths without loss or duplication.
- [ ] Damage, effects, attributes, food, and Powers do not double-apply, recurse indefinitely, or reward canceled actions.
- [ ] Manual/typed/automatic gates retain precedence, correct domains, explicit opt-outs, and pre-consumption denial.
- [ ] Apotheosis's split modules, current mod IDs, native enchanting semantics, and attribute delegation are handled correctly.
- [ ] Optional integrations absent or disabled do not crash a server or create broken visible features.
- [ ] UI, artwork, tabs, HUD, tooltips, key bindings, localization, and configuration interactions retain parity at representative scales.
- [ ] Real two-client dedicated-server and clean packaged-jar tests pass; results identify exact dependency profiles.
- [ ] Documentation distinguishes verified support, upstream limitations, intentionally omitted targets, and unverified combinations.

Deliver the implementation, the user jar, the compatibility manifest, the parity ledger, the migration instructions/tool where needed, and the validation report. If an upstream constraint blocks a claimed integration, identify its exact artifact/API failure and leave that claim explicitly incomplete; do not hide it behind a generic “port complete” statement.

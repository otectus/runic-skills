# Powers & Titles

Runic Skills gives high-investment builds two prestige progression layers on top of standard Perks and Passives: **115 equippable Powers** organized into Marks, Seals, and Crowns, and **up to 84 earnable Titles** (`79` unconditional + `5` conditional Immersive titles on 1.20.1 Forge; `79` active unconditional titles on 1.21.1 NeoForge) displayed in chat and player nametags.

---

## Powers System (`115` Total)

Equip Powers through the **Runic Powers** overview button (`PowersIconButton`, top-right of the Skills screen `Y`) or by binding `key.runicskills.open_powers` (*Open Powers Panel*) in Minecraft's Controls menu (operators can also inspect/equip Powers via [`/powers`](COMMANDS.md#powers)). Powers do **not** cost XP to swap once unlocked, though servers may disable individual Powers via `disabledPowers`.

![Redesigned three-column Runic Powers loadout screen organizing Marks, Seals, and Crowns](/screenshots/docs/runic-skills/runic-powers-three-tier-loadout.webp "Spend Power Points in the redesigned three-tier Mark, Seal, and Crown loadout matrix.")

On `1.20.1` Forge (`2.4.7+`, current `2.5.3`) and `1.21.1` NeoForge (`2.4.8+`, current `2.5.3`), the Runic Powers menu (`PowersScreen`) uses a vanilla-styled pixel-art interface:
- Centered nine-sliced light-gray container (`powers_menu.png`) with three recessed tier wells (**Runic Mark**, **Runic Seal**, **Runic Crown**) showing live `used/max` slot counters and clickable/draggable scrollbars.
- `18×18` recessed emblem slots, dark-socketed school color inlays, textured `ProcPulse` activation frames, and non-color state markers (`✓` equipped, padlock unavailable, `⊘` disabled, `!` content status).
- Responsive layout that automatically switches to three vanilla top tabs above one wider list on narrow viewports while preserving independent per-tier scroll offsets and keyboard focus across server syncs, resize, and arrow-key scrolling.
- Resource pack authors can reskin `powers_button.png` and `powers_menu.png` live (`F3+T`) using the exact coordinates in [Powers UI Sprites](POWERS_UI_SPRITES.md).

### Tiers, Slots & Power Point Budget

A player has **9 total Power slots** across 3 tiers. By default (`powerEnforcePointBudget = true`), every equipped Power also draws from a **Power Point (PP) budget** that scales smoothly with your total earned skill levels up to **`powerPointBudgetMax = 14`**:

![Active Power tooltip explaining Blink Strike cooldown, range, and activation hotkey](/screenshots/docs/runic-skills/active-power-details-tooltip.webp "Read exact cooldown timers, keybinds, and class compatibility notes on any active Power.")

| Tier | Max Slots | PP Cost | Governing Skill Req (Default Cap 32) | Secondary Requirement |
| :--- | :---: | :---: | :--- | :--- |
| **Mark** (Tier 1) | `5` | `1` PP | **40%** of cap (`Lvl 13`) | None |
| **Seal** (Tier 2) | `3` | `2` PP | **65%** of cap (`Lvl 21`) | **Intelligence 30%** of cap (`Lvl 10`) + **same-school/category Mark** equipped (`powerRequirePrerequisiteChain`) |
| **Crown** (Tier 3) | `1` | `3` PP | **90%** of cap (`Lvl 29`) | **Total skill 70%** of global cap (`180` at cap `256`) + **same-school/category Seal** equipped |

> [!NOTE]
> `5 Marks (5 PP) + 3 Seals (6 PP) + 1 Crown (3 PP) = 14 PP`, so a fully leveled character can fill every single slot simultaneously! Setting `powerRequirePrerequisiteChain = false` removes the same-school Mark->Seal->Crown chain requirement, and setting `powerEnforcePointBudget = false` removes Power Point limits while keeping slot and level gates.

---

### Power Domains & Distribution (`49 Marks / 43 Seals / 23 Crowns`)

| Domain / Mod Requirement | Marks | Seals | Crowns | Total | Governing Theme |
| :--- | :---: | :---: | :---: | :---: | :--- |
| **Iron's Spells: 9 Magic Schools** (`irons_spellbooks`) | `18` | `18` | `9` | `45` | Fire, Ice, Lightning, Holy, Ender, Blood, Evocation, Nature, Eldritch (5 Powers per school: 2 Marks, 2 Seals, 1 Crown) |
| **Cross-Cutting Combat & Utility** (`27` standalone; `3` spell-only Crowns need `irons_spellbooks`) | `12` | `12` | `6` | `30` | 6 categories × 5 Powers: Projectile, Channeling, Summon, Mobility, Weapon Caster, Utility (`the_long_note`, `warmages_covenant`, and `the_still_mind` require Iron's Spells; the other `27` work in any pack) |
| **Tinkering Artifice** (`tconstruct`) | `4` | `4` | `4` | `12` | Smeltery focus, heat/molten workflows, composite tools, Tinkers combat & repair |
| **Immersive Artisan** (`immersive_*`) | `3` | `1` | `0` | `4` | `ims_quenching_breath` (Mark, Tinkering), `imt_tanners_rhythm` (Mark, Tinkering), `imj_lapidary_trance` (Mark, Fortune), `ime_runebinders_focus` (Seal, Magic) |
| **Weapon Mastery** (`simplyswords` / `simplymore`) | `6` | `4` | `2` | `12` | *Returning Steel*, *Awakened Arsenal*, *Seal of the Interval*, *Seal of Gemguard*, *Resonant Breath*, *Mark of the Draw*, *Measured Reach*, *Broken Guard*, *Hold the Breach*, *The Changing Arsenal*, *Reversal*, *First Pass* |
| **Aquamancy** (`traveloptics`) | `3` | `2` | `1` | `6` | *Sheltering Current*, *Stillwater*, *Companion's Wake*, *Undertow*, *Confluence*, *Artificer's Accord* |
| **Angling** (`tide`) | `3` | `2` | `1` | `6` | *Between Ember and Star*, *The Angler's Almanac*, *A Favor from the Deep*, *Stillwater Oath*, *Unbroken Thread*, *Keeper of the Banks* |
| **Total** | **`49`** | **`43`** | **`23`** | **`115`** | |

*(Note: Individual Immersive Artisan Powers map to their respective Immersive mod presence—if only one Immersive crafting mod is installed, only its matching Artisan Power activates.)*

---

### Implementation Status (`ContentStatusIndex`)

Runic Skills refuses to let players unknowingly burn a scarce slot on an empty stub:

- **`0` Powers are `INERT`** (`power_no_effect_allowlist.txt` is empty, enforced by automated build tests). If a modpack or datapack overrides a Power to `INERT`, it stays hidden/unequippable unless `powerEnableExperimentalContent = true`.
- **`105` Powers are `FULL`** (delivering their complete described mechanic whenever their dependency is installed). A Power whose mod is missing is hidden and cannot be equipped; one you already had is [suspended until the mod returns](FEATURE_AVAILABILITY.md#existing-worlds). `25` Powers work without any other mod.
- **`10` Iron's Spells Powers are `APPROXIMATE`**: fully functional and equippable, with tooltips updated to document the exact substitution made for API constraints in Iron's Spells `3.16.3`:

| Power ID | Substitution in Gameplay |
| :--- | :--- |
| `reforge_the_shadow` | Attaches to Iron's Spells' existing ice summon (*Summon Polar Bear*), since no separate Ice Shadow summon exists in `3.16.3` |
| `sacrifice_cascade` | Grants a flat mana refund (Iron's Spells does not expose remaining summon counts per entity) |
| `counterspell_riposte` | Opens a short global buff window rather than per-target counter detection |
| `thunder_lord` | Delivers the lightning-strike damage trigger; cooldown reduction half is omitted |
| `warmages_covenant` | Grants a flat spell-damage bonus equivalent to the intended 25% spell-resist ignore |
| `step_between` | Grants a damage bonus on the follow-up spell rather than halving cast time |
| `folded_space` | Applies the mana-cost discount without the cooldown waiver. Without Iron's Spells, returns the next ender pearl you throw after a teleport instead |
| `herald_of_dawn` | Triggers as a self-preservation save below low HP (no built-in party/ally registry in vanilla/ISS) |
| `forbidden_knowledge` | Applies broadly to eligible drops rather than a private *Ancient Knowledge Fragments* pool |
| `glacial_sovereign` | Extends *Chilled* duration without extra accumulation doubling or *Ice Tomb* |

---

## Titles System (`84` Total on 1.20.1 Forge / `79` Active on 1.21.1 NeoForge)

Earnable **Titles** display as a name prefix (`displayTitlesAsPrefix = true` by default — composed in `NameFormat` without overwriting your vanilla custom name) and support searchable browsing in the Titles menu (`Open Skills [Y] -> Titles`). Unlocking a new Title plays the `runicskills:gain_title` sound effect. You can grant or revoke titles with [`/titles`](COMMANDS.md#titles-player-title-set-truefalse), or customize entries (including per-title `HideRequirements`) in `config/RunicSkills/runicskills.titles.json5`.

![Titles showcase modal displaying earned skill mastery titles and passive nameplate effects](/screenshots/docs/runic-skills/unlockable-skill-titles-menu.webp "Earn prestigious Titles by hitting cumulative global levels and specialist milestones.")

### Defaults & Special Titles (`3`)

| ID | Display Name | Unlock Condition |
| :--- | :--- | :--- |
| `titleless` | **Titleless** | Always available — hides your title prefix from other players |
| `rookie` | **Rookie** | Always unlocked on joining the world (`Default: true`) |
| `administrator` | **Administrator** | Server OP / Admin status (revocable via `/titles` or losing admin permissions) |

### Single-Skill Mastery Titles (`18`)

Every original/core stat progression awards a **Level 16** and **Level 32** title, alongside **Tinkering** titles:

| Skill Requirement | Level `16` Title | Level `32` Title |
| :--- | :--- | :--- |
| **Strength** | **Fighter** (`fighter`) | **Great Fighter** (`fighter_great`) |
| **Constitution** | **Warrior** (`warrior`) | **Great Warrior** (`warrior_great`) |
| **Dexterity** | **Ranger** (`ranger`) | **Great Ranger** (`ranger_great`) |
| **Endurance** (*Defense*) | **Tank** (`tank`) | **Great Tank** (`tank_great`) |
| **Intelligence** | **Alchemist** (`alchemist`) | **Great Alchemist** (`alchemist_great`) |
| **Building** | **Miner** (`miner`) | **Great Miner** (`miner_great`) |
| **Magic** | **Magician** (`magician`) | **Great Magician** (`magician_great`) |
| **Fortune** (*Luck*) | **Lucky One** (`lucky_one`) | **Great Lucky One** (`lucky_one_great`) |
| **Tinkering** | **Artificer** (`artificer`) | **Master Artificer** (`master_artificer`) |

### Hybrid, Wisdom, Magic & Global-Cap Milestones (`20`)

| Title ID | Display Name | Requirement |
| :--- | :--- | :--- |
| `battlemage` | **Battlemage** | Strength `20` and Magic `20` |
| `spellblade` | **Spellblade** | Dexterity `20` and Magic `20` |
| `paladin` | **Paladin** | Constitution `20` and Wisdom `20` |
| `engineer` | **Engineer** | Tinkering `20` and Building `20` |
| `blood_mage` | **Blood Mage** | Magic `24` and Constitution `20` |
| `summoner` | **Summoner** | Magic `20` and Wisdom `16` |
| `spellweaver` | **Spellweaver** | Magic `24` |
| `elementalist` | **Elementalist** | Magic `28` |
| `archmage` | **Archmage** | Magic `32` |
| `sage` | **Sage** | Wisdom `32` |
| `gladiator` | **Gladiator** | Strength `24` and Dexterity `24` |
| `berserker` | **Berserker** | Strength `28` and Endurance `20` |
| `monk` | **Monk** | Wisdom `24` and Endurance `20` |
| `runesmith` | **Runesmith** | Building `32` and Wisdom `32` |
| `warlord` | **Warlord** | Strength `32` and Endurance `32` |
| `juggernaut` | **Juggernaut** | Endurance `32` and Constitution `32` |
| `shadow` | **Shadow** | Dexterity `32` and Fortune `32` |
| `polymath` | **Polymath** | All **10** skills at level `16` |
| `grandmaster` | **Grandmaster** | Combined skill level `224` |
| `transcendent` | **Transcendent** | Combined skill level `256` |

*(Count check: 20 rows above — `spellweaver`/`elementalist`/`archmage`/`sage` plus hybrids and global totals.)*

### Combat, Boss, Exploration & Gathering Titles (`38`)

| Category | Title ID (`Display Name`) — Requirement |
| :--- | :--- |
| **Vanilla & Bosses** | `mob_killer` (**Mob Killer**) — `100` mobs; `mob_killer_great` (**Great Mob Killer**) — `1,000` mobs; `mob_killer_master` (**Master Mob Killer**) — `10,000` mobs; `player_killer` (**PlayerKiller**) — `100` players; `villain` (**Villain**) — `100` Villagers; `hero` (**Hero**) — Win `100` Raids; `warden_slayer` (**Warden Slayer**) — Slay a Warden; `wither_lord` (**Wither Lord**) — Slay `5` Withers; `dragon_slayer` (**DragonSlayer**) — Kill `10` Ender Dragons |
| **Modded Bosses & Dragons** | `fire_dragon_slayer` (**Fire Dragon Slayer**), `ice_dragon_slayer` (**Ice Dragon Slayer**), `lightning_dragon_slayer` (**Lightning Dragon Slayer**), `gorgon_slayer` (**Gorgon Slayer**), `hydra_slayer` (**Hydra Slayer**), `serpent_slayer` (**Serpent Slayer**); `abyssal_champion` (**Abyssal Champion** — The Leviathan), `ancient_slayer` (**Ancient Slayer** — Netherite Monstrosity), `infernal_lord` (**Infernal Lord** — Ignis), `void_warden` (**Void Warden** — Ender Guardian), `lich_bane` (**Lich Bane** — Night Lich), `obelisk_breaker` (**Obelisk Breaker** — Obsidilith), `ironbane` (**Ironbane** — Ferrous Wroughtnaut) |
| **Gathering & Crafting** | `fisherman` / `fisherman_great` / `fisherman_master` — Fish `100` / `1,000` / `10,000` times; `enchanter` / `enchanter_great` / `enchanter_master` — Enchant `10` / `100` / `1,000` items; `spelunker` (**Spelunker**) — Mine `16` Ancient Debris |
| **Travel & Survival** | `traveler_nether` (**Infernal Traveler**) — Visit the Nether *(requirements hidden by default)*; `traveler_end` (**End Traveler**) — Visit the End *(requirements hidden by default)*; `survivor` (**Survivor**) — Survive `100` Minecraft days without dying (`2,400,000` ticks `time_since_death`); `businessman` (**Dealer Maker**) — Trade `100` times with Villagers; `driver_boat` (**Boat Driver**), `driver_cart` (**Cart Driver**), `rider_horse` (**Horse Rider**), `rider_pig` (**Pig Rider**), `rider_strider` (**Strider Rider**) — Travel `10k` blocks on each mount/vehicle |

### Titles That Need Another Mod

A title is only offered when everything its conditions name exists. The `13` built-in titles for bosses of Ice and Fire, Cataclysm, Bosses of Mass Destruction and Mowzie's Mobs are therefore hidden without those mods. A title you already earned stays yours. The same goes for titles you add in `runicskills.titles.json5`.

### Conditional Immersive Titles (`5` on 1.20.1 Forge)

Registered automatically on **1.20.1 Forge** when the matching Immersive mod is installed *(the Immersive series is omitted on 1.21.1 NeoForge)*:

| ID | Display Name | Required Mod | Unlock Condition |
| :--- | :--- | :--- | :--- |
| `master_smith` | **Master Smith** | Immersive Smithing (`immersive_smithing`) | `immersive_smithing:master_smith` advancement + **Tinkering `16`** |
| `master_tanner` | **Master Tanner** | Immersive Tanning (`immersive_tanning`) | `immersive_tanning:master_tanner` advancement + **Tinkering `16`** |
| `master_jeweler` | **Master Jeweler** | Immersive Jewelry (`immersive_jewelry`) | `immersive_jewelry:masterwork` advancement + **Fortune `16`** |
| `runebinder` | **Runebinder** | Immersive Enchanting (`immersive_enchanting`) | `immersive_enchanting:perfect_binding` advancement + **Magic `16`** |
| `master_brewer` | **Master Brewer** | Immersive Brewing (`immersive_brewing`) | `immersive_brewing:masterwork_batch` advancement + **Wisdom `16`** *(added in `2.5.1`/`2.5.2`)* |

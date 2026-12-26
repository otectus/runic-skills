# Skills, Perks & Passives

Runic Skills organizes character growth into **10 core skills**, **41 permanent Passive attributes**, and **549 toggleable Perks**. A perk or passive is only shown where it works: without other mods that is **299** perks and **21** passives, and the rest appear when their mod is installed. [Feature Availability](FEATURE_AVAILABILITY.md) lists what each one needs.

---

## The 10 Skills

![Magic skill tree unlocking mana efficiency, spell power, and convergence nodes](/screenshots/docs/runic-skills/magic-and-spellbook-perks.webp "Invest in Magic, Wisdom, and Intelligence to master spell schools and hybrid convergence.")

| Skill ID | Display Name | Abbrev | Registered Perks | Primary Focus |
| :--- | :--- | :---: | :---: | :--- |
| `strength` | **Strength** | `STR` | 49 (24 core, 25 mod) | Melee damage, knockback, cleave, shield breaking, Pack Mule cargo stacking, armor pierce |
| `constitution` | **Constitution** | `CON` | 46 (28 core, 18 mod) | Max health, regeneration, swim speed, culinary buffs, healing received, negative-effect duration reduction |
| `dexterity` | **Dexterity** | `DEX` | 69 (35 core, 34 mod) | Movement speed, bows/crossbows/guns, stealth, Parkour (ParCool `3.4.3.3` & `4.0.2.0`), dodge reflexes, throwing & polearms |
| `endurance` | **Endurance** | `END` | 59 (27 core, 32 mod) | Armor, toughness, dodge chance, elemental & spell warding, shield & guard synergies |
| `intelligence` | **Intelligence** | `INT` | 42 (28 core, 14 mod) | Attack speed, entity reach, XP economy, brewing, mana pools/regen, Scholar enchantment lore |
| `building` | **Building** | `BLD` | 35 (32 core, 3 mod) | Block reach, mining speed, Ore Detector outlines, farming/lumber/excavation utility |
| `wisdom` | **Wisdom** | `WIS` | 48 (29 core, 19 mod) | Enchanting power, anvil/grindstone XP savings, disenchantment, XP discounts, hybrid combat reading |
| `magic` | **Magic** | `MAG` | 84 (13 core, 71 mod) | Spell power, cooldowns, mana cost/recovery, elemental catalysts, Iron's Spells & Ars Nouveau mastery |
| `fortune` | **Fortune** | `FOR` | 48 (33 core, 15 mod) | Luck, critical chance/damage, bonus drops, Apotheosis affixes & sockets, treasure/fishing/loot chests |
| `tinkering` | **Tinkering** | `TKG` | 69 (33 core, 36 mod) | Crafting luck, repair efficiency, grindstone salvage, auto-repair, Tinkers' Construct workshops, Immersive crafting |

> [!TIP]
> On **1.21.1 NeoForge (`2.5.3`)**, the mod also registers all **549** perks, **41** passives, and **115** Powers (including **ParCool `3.4.3.3-NF` & `4.0.2.0`**, **Epic Fight `21.18.0`**, the redesigned Powers UI, and full `2.5.3` parity), while omitted 1.20.1 mod families such as Tinkers' Construct, the Immersive Crafting Suite, and T.O. Magic 'n Extras stay safely dormant under `OMITTED_INTEGRATION`. See [Compatibility & Ports](COMPATIBILITY.md) for the exact loader differences.

---

## Rank Progression & Caps

Each skill starts at **Level `1`** and defaults to a per-skill maximum (`skillMaxLevel`) of **`32`** and a global level budget (`playersMaxGlobalLevel`) of **`256`**.

Because all 10 skills together would take `320` levels (`10 × 32`) to max simultaneously, the default **`256` global cap** in `"custom"` mode lets you master roughly 8 full skills or build specialized hybrids—unless a server switches `globalLevelCapMode` to `"sum_of_skill_caps"`, which automatically grants enough global budget to max every registered skill (`10 × skillMaxLevel`).

Skill display titles advance through **9 ranks** (`skill.runicskills.rank.0` through `rank.8`), scaled smoothly against the player's effective cap (`SkillLevelUpMath.rankIndex`):

| Rank Index | Rank Title | Default Cap (`32`) Threshold |
| :---: | :--- | :--- |
| `0` | **Neophyte** | Level `1–3` |
| `1` | **Novice** | Level `4–7` |
| `2` | **Apprentice** | Level `8–11` |
| `3` | **Journeyman** | Level `12–15` |
| `4` | **Expert** | Level `16–19` |
| `5` | **Adept** | Level `20–23` |
| `6` | **Master** | Level `24–27` |
| `7` | **Grandmaster** | Level `28–31` |
| `8` | **Legendary** | Level `32` (at cap) |

---

## XP & Progression Economy

### Level-Up Cost Formula

Leveling up a skill spends **vanilla experience points** (not whole XP levels):

1. Base cost uses vanilla's XP point cost at effective level `currentSkillLevel + skillFirstCostLevel - 1` (with `skillFirstCostLevel` defaulting to `5`).
2. That base cost is multiplied by `skillLevelUpCostMultiplier` (default `1.0`).
3. Up to three Wisdom/XP perks reduce the final level-up cost (**capped at a maximum 90% discount total**):
   - **`Enlightenment`** (Wisdom)
   - **`Quick Learner`** (Wisdom)
   - **`Grand Sage`** (Wisdom — applies to leveling Wisdom itself)
4. Non-creative level-ups can never cost fewer than `skillLevelUpMinCost` XP points (default `1`). Creative-mode players bypass the XP cost, though **never** the skill level cap or global cap.

### XP Gain, Sub-Point Banking & Special Sources

- **`XP Bonus` Passive & Sub-Point Carry**: Every incoming XP award passes through `PlayerXpEvent.XpChange`. Because normal orb drops are often `1` point (where a +25% bonus would otherwise round down to `0`), Runic Skills tracks fractional XP in a per-player carry bank and releases whole bonus points automatically as soon as the remainder crosses `1.0`.
- **`Soul Sustenance`** (Wisdom / Magic sustain): Picking up XP orbs restores health.
- **`Mana Shield`** (Wisdom / defensive XP): Absorbs incoming damage by draining vanilla XP (`manaShieldXpPerHalfHeart = 4` by default) when no magic-mod mana pool supplies the shield.
- **Activity XP Perks & Integration Awards**:
  - `Locksmith` + `Safe Cracker`: Bonus XP on opening distinct world block containers (`20 min` per-container cooldown and `5s` minimum interval between rewards by default to prevent menu-spam farming).
  - `Lore Mastery` & `Disenchant Mastery`: Extra grindstone XP return (strictly scoped to freshly spawned grindstone orbs within `2` ticks so XP farms cannot spoof it).
  - `Bookworm`, `Dimensional Scholar`, `Progressive Mastery`, `Coin Flip`, `Apothic Scholar`, `Elder Knowledge`, `Enchanter's Insight`, `Experienced Enchanter`, `Wisdom of Ages`, `Spell Inscription`: Situational XP multipliers and enchantment/tome XP refunds.
  - `Angler's Insight` (`Starcatcher`): Flat bonus XP per catch (`+3` default).
  - `Studied Recall` (`Tinkers' Thinking`): Returns part of an XP orb consumed by Tinkers' Thinking.
  - `Immersive Smithing` trough quench: Base `6 XP` at quality 50 (scales `0.5×` to `1.5×` from quality `0–100`), plus `Patient Grinder` XP-level cost reduction on the Smith's Grindstone.
  - `MCA: Reputation`: Optional config-driven level grants (`mcaReputationTierSkillLevels`, `mcaReputationTierSkillIds`) awarded once when first reaching higher town standing tiers.

---

## Passives Reference (All 41 Passives)

Passives are bought one tier at a time inside each skill's Passive list once your skill reaches the required level for that tier. Holding **Shift**, **Ctrl**, or **Alt** while clicking buys `+5`, `+10`, or all affordable unlocked tiers at once.

### Core Passives (21 Always Registered)

| Skill | Passive ID | Display Name | Default Unlock Tiers | Max Bonus (Default Config) | Notes |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Strength** | `attack_damage` | Attack Damage | `5, 8, 11, 14, 17, 20, 23, 26, 29, 32` | `+1.5` | Direct damage modifier |
| **Strength** | `attack_knockback` | Attack Knockback | `8, 14, 20, 26, 32` | `+0.4` | Knockback strength |
| **Constitution** | `max_health` | Max Health | `5, 8, 11, 14, 17, 20, 23, 26, 29, 32` | `+20.0` (`+10` hearts) | Permanent max HP |
| **Constitution** | `knockback_resistance` | Knockback Resistance | `8, 14, 20, 26, 32` | `+0.5` | Knockback reduction |
| **Constitution** | `swim_speed` | Swim Speed | `5, 8, 11, 14, 17, 20, 23, 26, 29, 32` | `+0.5` (`+50%`) | Uses `ForgeMod.SWIM_SPEED` (`1.20.1`) / `NeoForgeMod.SWIM_SPEED` (`1.21.1`) |
| **Dexterity** | `movement_speed` | Movement Speed | `8, 14, 20, 26, 32` | `+0.05` | Sprint/walk speed |
| **Dexterity** | `projectile_damage` | Projectile Damage | `8, 14, 20, 26, 32` | `+5.0` | Delegates to Apothic `arrow_damage` when `apothicDelegateArrowDamage = true` |
| **Endurance** | `armor` | Armor | `8, 14, 20, 26, 32` | `+4.0` | Base armor |
| **Endurance** | `armor_toughness` | Armor Toughness | `8, 14, 20, 26, 32` | `+1.0` | Base toughness |
| **Intelligence** | `attack_speed` | Attack Speed | `8, 14, 20, 26, 32` | `+0.4` | Melee swing recovery |
| **Intelligence** | `entity_reach` | Entity Reach | `8, 14, 20, 26, 32` | `+1.0` block | `ForgeMod.ENTITY_REACH` (`1.20.1`) / vanilla `entity_interaction_range` (`1.21.1`) |
| **Building** | `block_reach` | Block Reach | `8, 14, 20, 26, 32` | `+1.5` blocks | `ForgeMod.BLOCK_REACH` (`1.20.1`) / vanilla `block_interaction_range` (`1.21.1`) |
| **Building** | `break_speed` | Break Speed | `8, 14, 20, 26, 32` | `+0.5` (`+50%`) | Delegates to Apothic `mining_speed` when `apothicDelegateMiningSpeed = true` |
| **Wisdom** | `enchanting_power` | Enchanting Power | `5, 8, 11, 14, 17, 20, 23, 26, 29, 32` | `+5.0` | Bonus enchanting levels |
| **Wisdom** | `xp_bonus` | XP Bonus | `5, 8, 11, 14, 17, 20, 23, 26, 29, 32` | `+0.25` (`+25%`) | Uses fractional carry bank |
| **Magic** | `beneficial_effect` | Beneficial Effect | `5, 8, 11, 14, 17, 20, 23, 26, 29, 32` | `+60.0` | Longer positive potion duration |
| **Magic** | `magic_resist` | Magic Resistance | `8, 14, 20, 26, 32` | `+0.5` (`50%`, clamped `<= 0.95`) | Applies to `#runicskills:affected_by_magic_resistance` |
| **Fortune** | `critical_damage` | Critical Damage | `5, 8, 11, 14, 17, 20, 23, 26, 29, 32` | `+0.25` (`+25%`) | Delegates to Apothic `crit_damage` when `apothicDelegateCritDamage = true` |
| **Fortune** | `fortune` | Luck | `5, 8, 11, 14, 17, 20, 23, 26, 29, 32` | `+2.0` | Vanilla `generic.luck` attribute |
| **Tinkering** | `repair_efficiency` | Repair Efficiency | `5, 8, 11, 14, 17, 20, 23, 26, 29, 32` | `+3.0` | Reduces anvil repair XP cost and anvil break chance |
| **Tinkering** | `crafting_luck` | Crafting Luck | `5, 8, 11, 14, 17, 20, 23, 26, 29, 32` | `+0.15` (`15%`) | Bonus output chance when crafting |

### Mod-Conditional Passives (20 Additional Passives)

- **Iron's Spells 'n Spellbooks (3)**:
  - `spell_power` (**Magic**, `8..32` step `6`, `+0.25` default)
  - `max_mana` (**Intelligence**, `5..32` step `3`, `+100.0` default)
  - `cast_time_reduction` (**Wisdom**, `8..32` step `6`, `+0.25` default)
- **Ars Nouveau (3)**:
  - `ars_spell_damage` (**Magic**, `8..32` step `6`, `+0.2` default)
  - `ars_flat_mana` (**Intelligence**, `5..32` step `3`, `+75.0` default)
  - `ars_warding` (**Endurance**, `8..32` step `6`, `+3.0` default)
- **Apothic Attributes (11)**:
  - `life_steal` (**Strength**, `8..32` step `6`, `+0.05`)
  - `armor_pierce` (**Strength**, `5..32` step `3`, `+4.0`)
  - `healing_received` (**Constitution**, `8..32` step `6`, `+0.25`)
  - `draw_speed` (**Dexterity**, `8..32` step `6`, `+0.25`)
  - `arrow_velocity` (**Dexterity**, `5..32` step `3`, `+1.0`)
  - `dodge_chance` (**Endurance**, `8..32` step `6`, `+0.05`)
  - `experience_gained` (**Intelligence**, `5..32` step `3`, `+0.25`)
  - `mining_speed` (**Building**, `8..32` step `6`, `+0.25`)
  - `cold_damage` (**Magic**, `8..32` step `6`, `+2.0`)
  - `fire_damage` (**Magic**, `5..32` step `3`, `+2.0`)
  - `crit_chance` (**Fortune**, `5..32` step `3`, `+0.10`)
- **ParCool `3.4.3.3` & `4.0.2.0` (2–3)**:
  - `parcool_max_stamina` (**Endurance**, `2..32` step `2`, `+1600.0`) — active on both `3.4.3.3` and `4.0.2.0`
  - `parcool_stamina_recovery` (**Constitution**, `4..32` step `4`, `+8.0`) — active on both `3.4.3.3` and `4.0.2.0`
  - `parcool_fast_run_speed` (**Dexterity**, `4..32` step `4`, `+0.016`) — `4.0.2.0` only (dormant with retained levels on `3.4.3.3`, which has no per-player fast-run speed attribute)
  - *(Whenever ParCool uses Hunger, None/Infinite, or Epic Fight stamina instead of its own stamina pool, `parcool_max_stamina` and `parcool_stamina_recovery` have no effect, keep their levels and say so in their tooltip, while `parcool_fast_run_speed` stays active on `4.0.2.0`.)*

---

## Perks System & Highlights

### How Perks Work

![Hover tooltip detailing exact stat bonuses and prerequisite requirements on a Runic Perk node](/screenshots/docs/runic-skills/perk-unlock-details-tooltip.webp "Clear tooltips show exact rank multipliers and level prerequisites for every perk.")

- **Free to toggle once unlocked**: As soon as a skill reaches a perk's `RequiredLevel`, clicking it activates or deactivates the effect without spending XP.
- **No dead picks**: Every perk in the catalogue has an implemented runtime handler (`0` inert perks). If a prerequisite config toggle is turned off (for example, `Scholar` when `enableScholarEnchantmentHiding = false`, or `Aqua Attunement` without its T.O. companion), Runic Skills marks the perk disabled rather than letting you waste a slot on a no-op.
- **Server budgets & swap cooldowns**: If a pack configures `maxActivePerks > 0` or `perksPerGlobalLevel > 0`, active perks share that budget (ParCool perks are excluded by default unless `parcoolPerksCountTowardBudget = true`). If a config reload puts you over budget, existing active perks remain functional, but new toggles lock until you run `/respec` (or an admin runs `/respec <player>`) or disable extras. Servers may also enforce `perkSwapCooldownTicks` on unspent `0 -> 1+` activations: unspent perks dim while blocked by swap cooldown or mutually exclusive `perk_groups`, tooltips and the Skills detail footer show the live countdown (plus rate-limited denial notices on click), rank-ups (`1 -> 2+`) and disables (`>= 1 -> 0`) always bypass the cooldown, budget-exempt ParCool perks still obey swap cooldowns and perk groups, and `/skillsreload` clamps active timers immediately.

### Multi-Rank Perks

Two perks scale across **3 sequential ranks** (`I`, `II`, `III`) instead of a single on/off switch:

1. **`Pack Mule`** (`pack_mule`, **Strength**):
   - Unlocks extended inventory stacking (`128` -> `192` -> `256`) for ordinary 64-stackable items in the player's own inventory (`damageable`, stateful containers like Shulker Boxes, non-64 stacks, and `packMuleExclusions` are never inflated).
   - Built-in container safety & stack-mod coexistence: on Forge `1.20.1` Runic uses 32-bit integer `Count` NBT under `RUNIC` and delegates transparently to **Numismatic Overhaul `2.0.0`–`2.0.2`**, **Bigger Stacks `2026.06.17`**, **Mega Stacks `1.0.0`**, and **AllStacksInfinite `14.3.0.11`**; on NeoForge `1.21.1` Runic uses slot-entry `runicskills:count` sidecars, coexists under `RUNIC` with **Numismatic Overhaul `2.0.0`/`2.0.1`/`4.0.0`** and **Upstack `1.0.1`**, and delegates cleanly to **Bigger Stacks `1.21.1-1.0.2`**, **AllStacksInfinite `14.1.0.11`**, **Bigstacks `2.0.0`**, **Stackcraft `0.6.0`**, and **Stack Size Tweaks `0.3.4+1.21`** (failing closed to `UNSUPPORTED_OVERLAP` for unverified overlaps). Learned Pack Mule rank is preserved and exempt from perk budgets while deferred. Moving oversized stacks into restricted containers splits cleanly, and `/skills packmule status`, `/skills packmule normalize`, and `/skills packmule retry` manage retained cargo and unresolved recovery entries.
2. **`Attuned Hands`** (`ime_attuned_hands`, **Magic**, requires Immersive Enchanting):
   - Ranks `I / II / III` (default reference levels `6 / 14 / 22`) cut Immersive Enchanting ritual complexity by `6% / 12% / 18%`.

### Signature Perks by Skill

![Strength skill perk tree displaying Brutal Blow, Knockback Guard, and unlocked perk ranks](/screenshots/docs/runic-skills/strength-aptitude-perks-tree.webp "Unlock specialized combat and utility Perks as each Aptitude climbs through milestone ranks.")

- **Strength**: `Pack Mule`, `Berserker` (bonus attack below 30% HP), `One Handed`, `Fighting Spirit`, `Cleave` (splashes up to 6 targets within 3 blocks), `Vengeance` (`600` ticks after being hit), `Blade Storm` (`2+` targets in `80` ticks), `Armor Piercing` (`15%` bypass), `Trophy Hunter` (bonus damage vs elites `100+` HP or entities in `trophyHunterBossNamespaces`: `apotheosis`, `cataclysm`, `iceandfire`, `mowziesmobs`, `saintsdragons` *(1.20.1 Forge only)*, `bosses_of_mass_destruction`, `block_factorys_bosses`, `legendary_monsters`, `callfromthedepth_`, `deeperdarker`, `godforged`), `Looter` (extra boss drops).
- **Constitution**: `Athletics` (underwater breath), `Turtle Shield` (blocks Shulker levitation), `Lion Heart` (`-50%` negative effect duration), `Second Wind` (emergency regeneration below 25% HP), `Iron Stomach`, `Master Chef` & `Comfort Food` (culinary duration/cleansing), `Heart of the Healer` (healing received + overheal), `Ghostbound` (`+4` ghost HP with Apotheosis/corrupt health mechanics).
- **Dexterity**: `Stealth Mastery` (lower mob detection range + bonus stealth arrow damage), `Quick Reposition` (Speed burst), `Eagle Eye` (ranged damage ramp from `10` to `40` blocks), `Arrow Recovery`, `Beast Tamer` (`1-in-4` instant tame), `Beastmaster` / gun perks (`TaCZ`, `CGM`, `Scorched Guns 2`), `Simply Swords/More` finesse (`Returning Grip`, `Long Measure`, `Countergrip`), plus the **ParCool** parkour action unlocks (`22/22` on `4.0.2.0`; `21/22` on `3.4.3.3` with `parcool_castaway` kept dormant).
- **Endurance**: `Counter Attack` (`50%` retaliatory bonus within `3s`), `Diamond Skin` (permanent Resistance + sneak armor), `Snow Walker`, `Arcane Shield` & `Fire`/`Ice`/`Lightning Warded`, `Mana Bulwark` (redirects damage to Iron's Spells mana at `2:1` ratio), plus natural Fire resistance scaling (`0.8%` per END level up to `25%`).
- **Intelligence**: `Wormhole Storage` (access Ender Chest from inventory), `Bookworm` & `Dimensional Scholar`, `Haggler` (`-20%` Villager trade costs), `Scholar` (if `enableScholarEnchantmentHiding = true`), `Locksmith` & `Safe Cracker` (chest/lockpick rewards & lock complexity bypass), `Reservoir` & `Wellspring` (Iron's Spells max mana/regen), `Patient Grinder` (Immersive Smithing).
- **Building**: `Ore Detector` (client-rendered block outline), `Lucky Break` (supports `#runicskills:lucky_break_eligible` tools), terraforming perks using `#runicskills:dirt`, `#runicskills:obsidian`, and `#runicskills:paths`, `Precision Footing` (Tinkers' Construct mining speed).
- **Wisdom**: `Enlightenment`, `Quick Learner`, `Grand Sage` (level-up XP discounts), `Mana Shield` (XP-to-absorption shield), `Soul Sustenance`, `Lore Mastery` & `Disenchant Mastery` (grindstone XP bonuses), `Temporal Wisdom` (`200`-tick combat window), `Mystic Sight` (`12`-block enchanted drop outline), `Glowstone Sight` (`200`-tick underground night vision), `Imbued Focus` (`+1` spell level).
- **Magic**: `Safe Port` (nullifies Ender Pearl damage), `Life Eater`, `Tempo`, `Quickening`, `Mana Efficiency`, `Spell Echo` (`1-in-8` cooldown skip), `Spellweaver` (free 5th combo cast within `10s`), `Resonant Casting` (`95%+` mana bonus), `Arcane Reprieve` (instant mana burst at empty), 9 **Elemental Catalysts** (each with 1-in-7 / 1-in-10 signature buff or debuff procs), plus **Ars Nouveau** (`Glyph Mastery`) and **Apotheosis** (`Spellsocket`, `Affix Focus`).
- **Fortune**: `Double Down`, `Critical Fortune`, `Enchanted Fortune`, `Greed` / `Golden Touch` / `Midas Touch`, `Coin Flip`, `Treasure Hunter` (rich custom item/disc/mineral/tool table), `Jackpot` / `Dragon Hoard` / `Cataclysm Spoils` / `Fisherman's Luck` / `Ethereal Luck` / `Apotheosis Gems` (via `runicskills:runic_loot` chest/boss/fishing Global Loot Modifier), `Starcatcher` perks (`Angler's Luck`, `Catch of the Day`, `Angler's Insight`).
- **Tinkering**: `Auto Repair` (up to `4.0 * pct%` durability/sec), `Craft Reward` perks capped cleanly at `craftRewardMaxExtraOutputs = 1` per craft, `Resource Efficiency` & `Salvage Expert` (grindstone material recovery from `runicskills/recycling/*.json`), `Master Artificer`, `Keystone Tinker` (unlocks the Netherite+Amethyst `runicskills:keystone` Tinkers' Station slot upgrade), plus `Cast Keeper`, `Thermal Rhythm`, `Repair Memory`, `Material Harmony`, `Workshop Cadence`, and all `Immersive Smithing / Tanning / Jewelry / Apotheosis` workshop perks.

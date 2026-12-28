# Feature Availability

Many perks, passives, Powers and titles work through another mod. This page lists what each one needs, and what happens when that is missing. A feature that cannot do anything on your server is not offered to you. The mod itself needs nothing but Minecraft and NeoForge.

Every feature is in one of three states:

| State | Meaning |
| :--- | :--- |
| Native | Everything it needs is there, or it never needed anything |
| Fallback | The mod it was made for is missing, and it does something of its own instead. The tooltip describes what it does right now. The two never run together |
| Unavailable | It cannot do anything here, so it cannot be unlocked, equipped or earned, and it has no effect |

The server decides, and sends its answers to every client. Installing a mod only on the client changes nothing. The tables below are generated from the same rules the game uses, and the build fails if they differ. An `X` in an effect stands for a value from the server config.

## What players see

- An unavailable perk, passive or Power is left out of the skill tree, the Powers screen and the slots. No command or packet can unlock or equip it, and it does not use perk budget, Power slots or Power Points.
- Two exceptions stay visible with the reason in their tooltip. One is a feature you already own. The other is a feature that another installed mod already controls, such as Pack Mule when another mod sets stack sizes, or the stamina passives when ParCool uses another stamina system.
- Features that the server switched off itself follow `hideDisabledPerks`, `hideDisabledPassives` and `hideDisabledPowers`.
- An unavailable title is hidden and cannot be earned or granted.

## Existing worlds

When a mod is removed, disabled or fails to start, the features that need it are **suspended**. Nothing is refunded, and nothing is lost:

| What you had | While it is unavailable | When it works again |
| :--- | :--- | :--- |
| Perk | Its rank is remembered. It leaves the perk budget | The rank returns, if the perk budget and perk groups have room |
| Passive | The level is kept and has no effect | It works at the same level |
| Power | Its place in the loadout is remembered. The slot and its Power Points are free | It is equipped again, if there is a slot and enough Power Points |
| Title | A title you earned stays yours | Others can earn it again |

A perk or Power without room stays suspended. Select it yourself once there is room, or it returns at a later login or reload. A chat message names what was suspended and what came back. Skill levels, XP and everything else are untouched. Because nothing is ever paid out, removing and reinstalling a mod gains nothing.

This check runs when a player joins, after `/skillsreload` and after `/reload`.

## Checking a server

| Command | Shows |
| :--- | :--- |
| `/skills integrations features` | How many features are native, fallback and unavailable, and one line for each cause |
| `/skills integrations features <id>` | The state of one perk, passive, Power or title, and the reason. The `runicskills:` prefix is optional |
| `/skills integrations dump` (permission 2) | Writes the full list to the diagnostics file |

## Adding requirements in a datapack

A datapack can add requirements to any feature, or switch it off, in `data/<namespace>/feature_requirements/<name>.json`:

```json
{
  "_comment": "Names that start with an underscore are ignored.",
  "perks": {
    "berserker": { "all_of": ["farmersdelight", { "mod": "curios", "version": "[5,)" }] },
    "cleave": { "items": ["#minecraft:axes"], "reason": "Needs an axe from the smithing chapter." }
  },
  "passives": {
    "max_health": { "enabled": false }
  },
  "powers": {
    "trueshot": { "any_of": ["apotheosis", "irons_spellbooks"] }
  },
  "titles": {
    "warden_slayer": { "enabled": false, "reason": "Not in this season." }
  }
}
```

| Field | Meaning |
| :--- | :--- |
| `all_of` | Mods that must all be installed. Each entry is a mod id, or an object with `mod` and a `version` range such as `[5,)` |
| `any_of` | Mods of which one is enough |
| `items` | Item ids, or tags with a leading `#`. Each item must exist, and each tag must hold at least one item |
| `enabled` | `false` switches the feature off |
| `reason` | A text or translation key that players see instead of the generated reason |

- Several files may name the same feature. All of their requirements apply.
- A datapack can only take a feature away. It cannot lift the requirements on this page, because the feature would then have nothing to run.
- Bare ids mean `runicskills:`. At most 4096 features can have datapack requirements.
- A mistake is logged with the file and the entry. That entry is skipped, and the rest of the file still applies.

These tags decide what some standalone behaviours act on, and packs can extend them:

| Tag | Holds |
| :--- | :--- |
| `runicskills:spell_damage` (damage type) | Damage that counts as a spell: vanilla `magic` and `indirect_magic`, `#neoforge:is_magic`, and the spell damage of Ars Nouveau and Iron's Spells |
| `runicskills:elemental_damage` (damage type) | Fire, lightning and freezing damage, and the fire, ice and lightning damage of Iron's Spells |
| `runicskills:eldritch_damage` (damage type) | The eldritch damage of Iron's Spells |
| `runicskills:standalone_meals` (item) | Meals that Nourishing Meal and Comfort Food work on without a cooking mod: mushroom, rabbit and suspicious stew, beetroot soup and pumpkin pie |

Other mods can add conditions in code with `Availability.declare`; see [the API documentation](API_EVENTS.md).

<!-- FEATURE-MATRIX:BEGIN (generated from FeatureManifest; run the unit tests with -PupdateFeatureMatrix=true) -->

## Integrations

| Integration | Mod id | Supported versions | Server switch | Features that need it |
| :--- | :--- | :--- | :--- | ---: |
| Iron's Spells 'n Spellbooks | `irons_spellbooks` | `[1.21.1-3.16.3,)`, enforced by the loader | `enableIronsSpellbooksIntegration` | 121 |
| Ars Nouveau | `ars_nouveau` | `[5.13.5,)`, enforced by the loader | `enableArsNouveauIntegration` | 36 |
| Apotheosis | `apotheosis` | `[8.9.0,)`, enforced by the loader | `enableApotheosisIntegration` | 24 |
| Apothic Attributes | `apothic_attributes` | `[2.11.0,)`, enforced by the loader | `enableApotheosisIntegration` | 21 |
| Ice and Fire | `iceandfire` | any | `enableIceAndFireIntegration` | 11 |
| L_Ender's Cataclysm | `cataclysm` | any | none | 2 |
| Mowzie's Mobs | `mowziesmobs` | any | none | 2 |
| Farmer's Delight or another culinary mod | `culinaryNamespaces` config list | any | `enableCulinaryIntegration` | 4 |
| Starcatcher | `starcatcher` | any | `enableStarcatcherIntegration` | 3 |
| Overgeared | `overgeared` | any | `enableOvergearedIntegration` | 4 |
| Epic Samurais | `samurai_dynasty` | any | none | 2 |
| Nichirin Dynasty | `nichirin_dynasty` | any | none | 1 |
| Saint's Dragons | `saintsdragons` | not part of the NeoForge 1.21.1 edition | none | 6 |
| Fantasy Armor | `fantasy_armor` | any | none | 1 |
| Locks Reforged | `locks` | any | none | 3 |
| Medieval Siege Machines | `siegemachines` | any | none | 1 |
| MineColonies | `minecolonies` | `[1.1.1403-1.21.1,)`, enforced by the loader | none | 1 |
| Spartan Weaponry | `spartan_weaponry_unofficial` | any | `enableSpartanIntegration` | 4 |
| Better Combat | `bettercombat` | `[2.4.0+1.21.1,)`, enforced by the loader | none | 2 |
| Epic Fight | `epicfight` | 21.14.0 or later, checked by class signature | `enableEpicFightIntegration` | 2 |
| ParCool! | `parcool` | 3.4.3.3 or 4.0.2.0, checked by class signature | `enableParCoolIntegration` | 25 |
| Tinkers' Construct | `tconstruct` | not part of the NeoForge 1.21.1 edition | `enableTConstructIntegration` | 42 |
| Tinkers' Construct Integrations | `tcintegrations` | not part of the NeoForge 1.21.1 edition | `enableTcIntegrationsIntegration` | 4 |
| Tinkers' Levelling Addon | `tinkerslevellingaddon` | not part of the NeoForge 1.21.1 edition | `enableTinkersLevellingIntegration` | 1 |
| Tinkers' Delight | `tinkers_delight` | not part of the NeoForge 1.21.1 edition | `enableTinkersDelightIntegration` | 1 |
| Tinkers' Advanced | `tinkers_advanced` | not part of the NeoForge 1.21.1 edition | `enableTinkersAdvancedIntegration` | 1 |
| Tinkers' Thinking | `tinkers_thinking` | not part of the NeoForge 1.21.1 edition | `enableTinkersThinkingIntegration` | 3 |
| Tinkers' Jewelry | `tinkersjewelry` | not part of the NeoForge 1.21.1 edition | `enableTinkersJewelryIntegration` | 4 |
| Immersive Smithing | `immersive_smithing` | not part of the NeoForge 1.21.1 edition | `enableImmersiveSmithingIntegration` | 7 |
| Immersive Tanning | `immersive_tanning` | not part of the NeoForge 1.21.1 edition | `enableImmersiveTanningIntegration` | 5 |
| Immersive Enchanting | `immersive_enchanting` | not part of the NeoForge 1.21.1 edition | `enableImmersiveEnchantingIntegration` | 4 |
| Immersive Jewelry | `immersive_jewelry` | not part of the NeoForge 1.21.1 edition | `enableImmersiveJewelryIntegration` | 6 |
| Immersive Apotheosis | `immersive_apotheosis` | not part of the NeoForge 1.21.1 edition | `enableImmersiveApotheosisIntegration` | 1 |
| Simply Swords | `simplyswords` | 1.70.2-1.21.1 only, checked by file hash | none | 14 |
| Simply More | `simplymore` | 1.2.3 only, checked by file hash | none | 14 |
| T.O Magic 'n Extras | `traveloptics` | not part of the NeoForge 1.21.1 edition | none | 14 |
| Tide | `tide` | 2.1.1 only, checked by file hash | none | 14 |

## Perks

### Iron's Spells 'n Spellbooks

- **Requires:** Iron's Spells 'n Spellbooks
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Acts on Iron's mana, casts, spell schools or summons. Vanilla has no such system to act on.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Mana Efficiency | `mana_efficiency` | Your mastery of mana allows more efficient spellcasting. Spells cost X less mana. |
| Spell Echo | `spell_echo` | You have a X chance to refund half of a spell's mana cost when casting. |
| Arcane Shield | `arcane_shield` | Your endurance protects you from arcane forces, reducing incoming spell damage by X. |
| Wellspring | `wellspring` | Your arcane reserves deepen. Gain X maximum mana. |
| Quickening | `quickening` | Your spells leap from your fingers. Cast times reduced by X. |
| Reservoir | `reservoir` | Mana flows more freely. Regeneration rate increased by X. |
| Tempo | `tempo` | The arcane rhythm answers you. Spell cooldowns reduced by X. |
| Arcane Recovery | `arcane_recovery` | Draw mana from the dying. Killing a foe restores mana equal to X of their maximum health, up to X. |
| Focus | `focus` | Your concentration is iron. Taking damage during a long or charged cast has a X chance to not interrupt you. |
| Mana Bulwark | `mana_bulwark` | Weave a shield of pure mana. Redirect X of incoming damage to your mana pool at a rate of X mana per HP. |
| Arcane Reprieve | `arcane_reprieve` | When your mana runs dry, the arcane surges back. Hitting zero mana instantly restores X of your max mana. X cooldown. |
| Mana Surge | `mana_surge` | Desperation fuels the arcane. Below X HP, your spell power and mana regeneration rise by X and X respectively. |
| Spellweaver | `spellweaver` | Chain your casts into a rhythm. Every X consecutive cast within X costs zero mana. |
| Resonant Casting | `resonant_casting` | Overflowing mana sharpens your spells. While above X mana, gain X bonus spell damage. |
| Imbued Focus | `imbued_focus` | Channel deeper arcane pathways. All your spells cast at +X effective level. |
| Quickcast | `quickcast` | Your instant spells flow in rapid succession. Instant-type spells have their cooldowns reduced by X. |
| Long Channel | `long_channel` | Pour your focus into extended rituals. Long-cast spells deal X more damage. |
| Continuous Flow | `continuous_flow` | Sustain the arcane stream with less strain. Continuous-cast spells drain X less mana per tick. |
| Charge Mastery | `charge_mastery` | Master the charge. Iron's Spells held-cast (Long) spells deal X more damage, modelling a fully-released charge regardless of how briefly held. |
| Pyromancer | `fire_mancer` | You hurl flame with practiced ease. Fire spell damage increased by X. |
| Fire Warded | `fire_warded` | Embers fail to find your skin. Incoming fire magic damage reduced by X. |
| Fire Catalyst | `fire_catalyst` | Your fire spells carry lingering fury. X chance to set victims alight (Immolate) for X. |
| Cryomancer | `ice_mancer` | The chill bends to your will. Ice spell damage increased by X. |
| Ice Warded | `ice_warded` | Frost cannot bite you. Incoming ice magic damage reduced by X. |
| Ice Catalyst | `ice_catalyst` | Your ice spells shudder through muscle. X chance to Chill victims for X. |
| Stormwrought | `lightning_mancer` | Thunder answers your call. Lightning spell damage increased by X. |
| Lightning Warded | `lightning_warded` | The storm passes around you. Incoming lightning magic damage reduced by X. |
| Lightning Catalyst | `lightning_catalyst` | Your casts crackle with latent voltage. X chance to gain Charged for X when you cast. |
| Holy Specialist | `holy_mancer` | Divine light flows through you. Holy spell damage and healing increased by X. |
| Holy Warded | `holy_warded` | Sacred light shields you. Incoming holy magic damage reduced by X. |
| Holy Catalyst | `holy_catalyst` | Each incantation steels your soul. X chance to gain Fortify for X when you cast. |
| Ender Specialist | `ender_mancer` | The Void listens when you speak. Ender spell damage increased by X. |
| Ender Warded | `ender_warded` | The Void turns aside its own. Incoming ender magic damage reduced by X. |
| Ender Catalyst | `ender_catalyst` | Casting opens a tear in perception. X chance to gain Planar Sight for X when you cast. |
| Hemomancer | `blood_mancer` | Blood is your ink. Blood spell damage increased by X. |
| Blood Warded | `blood_warded` | The crimson ward holds. Incoming blood magic damage reduced by X. |
| Blood Catalyst | `blood_catalyst` | Your blood spells tear open wounds. X chance to apply Rend to victims for X. |
| Evoker Specialist | `evocation_mancer` | You command arcane threads with precision. Evocation spell damage increased by X. |
| Evocation Warded | `evocation_warded` | Evoked forces slide off your guard. Incoming evocation magic damage reduced by X. |
| Evocation Catalyst | `evocation_catalyst` | Your evoker's touch echoes through your blows. X chance to gain Echoing Strikes for X when you cast. |
| Druid | `nature_mancer` | Roots and thorns answer you. Nature spell damage increased by X. |
| Nature Warded | `nature_warded` | The wild spares its kin. Incoming nature magic damage reduced by X. |
| Nature Catalyst | `nature_catalyst` | Casting grows a protective bark across your skin. X chance to gain Oakskin for X when you cast. |
| Eldritch Scholar | `eldritch_mancer` | Unknowable glyphs bend at your reading. Eldritch spell damage increased by X. |
| Eldritch Warded | `eldritch_warded` | You have seen what should not be, and remain. Incoming eldritch magic damage reduced by X. |
| Eldritch Catalyst | `eldritch_catalyst` | Each incantation veils you in unreality. X chance to gain Abyssal Shroud for X ticks when you cast. |
| Lord of the Dead | `lord_of_the_dead` | Your summons hit harder and hold longer. Summon damage +X and summon max health +X. |
| Life Leech Bound | `life_leech_bound` | Your minions pay tribute in mana. X of damage your summons deal returns to you as mana. |
| Spellcraft Knowledge | `spellcraft_knowledge` | Spell casting speed increased by X. |
| Arcane Linguist | `arcane_linguist` | Your spells are X more powerful. |
| Mana Regeneration | `mana_regeneration` | Mana regeneration rate increased by X. |
| Spell Quickening | `spell_quickening` | Spell cast time reduced by X. |
| Eldritch Power | `eldritch_power` | Eldritch spells deal X more damage. |

### Apotheosis

- **Requires:** Apotheosis
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Reads affixes, sockets, gems or salvaging, which exist only in Apotheosis.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Socket Virtuoso | `socket_virtuoso` | Your eye finds every flaw. Equipped items gain +X effective socket. |
| Affix Affinity | `affix_affinity` | Enchanted gear answers to your bloodline. Each Rare-or-better affix item equipped grants X damage and X damage reduction. |
| Apothic Apprentice | `apothic_apprentice` | Mastery of the lapidary's art. Equipped items gain +X effective socket on top of Socket Virtuoso. |
| Gem-Threaded Armor | `gem_threaded_armor` | Your gems shore up your guard. +X armor per equipped socket across all affixed gear. |
| Runic Salvager | `runic_salvager` | Chance for bonus materials when salvaging items at the Apotheosis Salvaging Table. |
| Gem Attunement | `gem_attunement` | Chance that a gem is not consumed when socketing into equipment. |
| Arcane Reforging | `arcane_reforging` | Chance for the reforging result rarity to be upgraded by one tier. |
| Apotheosis Wisdom | `apotheosis_wisdom` | Apotheosis enchantment cap increased by X. |
| Apotheosis Gems | `apotheosis_gems` | Gems you find have a X chance to be one rarity tier better. |
| Modular Equipment | `modular_equipment` | Apotheosis gear gains X socket. |

### Apotheosis + Apothic Attributes

- **Requires:** Apotheosis and Apothic Attributes
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Raises an attribute that Apothic Attributes registers and implements.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Critical Mastery | `apothic_critical_mastery` | You see the opening before it's shown. +X critical strike chance and +X critical damage. |
| Vampiric Fangs | `vampiric_fangs` | Every wound feeds you back. X of physical damage dealt is restored as health. |
| Reaper's Edge | `reapers_edge` | Even giants bleed. Fully-charged strikes also deal X of the target's current HP as armor-piercing damage. |
| Evasive | `evasive` | Blades pass by empty air. +X dodge chance against melee and projectile attacks. |
| Arrow Mastery | `arrow_mastery` | Your shafts fly true and fast. +X arrow damage and +X arrow velocity. |
| Earthbreaker | `earthbreaker` | Stone parts before you. +X mining speed. |
| Apothic Scholar | `apothic_scholar` | Knowledge compounds with every triumph. +X experience gained from all sources. |
| Spectral Ward | `spectral_ward` | Your blows ignore the trappings of defense. +X protection pierce and +X protection shred. |
| Ghostbound | `ghostbound` | A spirit-layer clings to your frame. +X ghost health. |
| Heart of the Healer | `heart_of_the_healer` | Mend yourself faster than the world can cut you. +X healing received and +X overheal. |

### Iron's Spells 'n Spellbooks + Apotheosis

- **Requires:** Iron's Spells 'n Spellbooks and Apotheosis
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Joins Iron's casting to Apotheosis affixes or sockets; it needs both sides.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Spellsocket | `spellsocket` | Channel resonates through every facet. Every X equipped sockets grants +1 effective spell level (capped at +X). |
| Resonant Affixes | `resonant_affixes` | Mythic threads amplify the weave. Each Rare-or-better affix item equipped grants +X spell damage. |
| Affix Focus | `affix_focus` | Rare gear attunes to your casting. Equipping X or more Rare-or-better Apotheosis items grants +X effective spell level to all Iron's casts. |

### Ars Nouveau

- **Requires:** Ars Nouveau
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Acts on Ars glyphs, Source, mana or familiars, which vanilla does not have.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Form Focus: Projectile | `ars_form_projectile` | The arrow of will costs you less. Projectile-form glyph spells cost X less mana. |
| Form Focus: Touch | `ars_form_touch` | At arm's reach you strike truest. Touch-form glyph spells deal X more damage. |
| Form Focus: Self | `ars_form_self` | Inward-cast spells flow easily. Self-form glyph spells cost X less mana. |
| Wild Manipulation | `ars_wild_manipulation` | Manipulation glyphs answer your pull. Manipulation-school glyph spells cost X less mana. |
| Hedgewitch: Water | `ars_hedgewitch` | Tides run through your casting. Water-school glyphs cost X less and deal X more damage. |
| Emberforged: Fire | `ars_emberforged` | Flame shapes to your will. Fire-school glyphs deal X more damage. |
| Stormcaller: Air | `ars_stormcaller` | The wind speaks your name. Air-school glyphs deal X more damage. |
| Geomancer: Earth | `ars_geomancer` | The ground moves for you. Earth-school glyphs deal X more damage. |
| Conjurer | `ars_conjurer` | Your summons come at reduced toll. Conjuration-school glyphs cost X less mana. |
| Abjurer | `ars_abjurer` | Protection and healing both answer louder. Abjuration-school glyphs are X stronger. |
| Arcane Weaver | `ars_arcane_weaver` | Manipulation bends further under your weave. Manipulation-school glyphs deal X more damage. |
| Arcane Efficiency | `arcane_efficiency` | Your mastery of source manipulation allows more efficient spellcasting. Ars Nouveau spells cost X less mana. |
| Glyph Mastery | `glyph_mastery` | Your deep understanding of glyphs adds X amplification to all spell effects. |
| Arcane Ward | `arcane_ward` | Your knowledge of arcane constructs provides protection, reducing incoming Ars Nouveau spell damage by X. |
| Spell Shield | `spell_shield` | Ars Nouveau spell damage reduced by X. |
| Arcane Scholar | `arcane_scholar` | Each extra glyph in an Ars Nouveau spell costs X less. |
| Familiar Bond | `familiar_bond` | Your Ars Nouveau familiars deal X more damage. |
| Golem Commander | `golem_commander` | Golem familiars deal X more damage. |
| Ward Master | `ward_master` | Ars Nouveau abjuration spells last X longer. |
| Ars Savant | `ars_savant` | Your Ars Nouveau familiars take X less damage. |
| Source Well | `source_well` | Ars Nouveau source generation increased by X. |
| Source Attunement | `source_attunement` | Ars Nouveau source pool increased by X. |

### Iron's Spells 'n Spellbooks + Ars Nouveau

- **Requires:** Iron's Spells 'n Spellbooks and Ars Nouveau
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Carries a school bonus from one spell system to the other; it needs both.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Schoolbridge: Fire | `schoolbridge_fire` | Your two flames are one. Ars Fire glyphs gain X of your Iron's fire spell power bonus above its base value. |
| Schoolbridge: Ice → Water | `schoolbridge_water` | Frost answers the tide. Ars Water glyphs gain X of your Iron's ice spell power bonus above its base value. |
| Schoolbridge: Air → Lightning | `schoolbridge_air` | Every storm is yours to conduct. Ars Air glyphs gain X of your Iron's lightning spell power bonus above its base value. |
| Schoolbridge: Earth → Nature | `schoolbridge_earth` | Stone and root grow from the same seed. Ars Earth glyphs gain X of your Iron's nature spell power bonus above its base value. |
| Schoolbridge: Abjuration → Holy | `schoolbridge_abjuration` | Sacred words protect both worlds. Ars Abjuration glyphs gain X of your Iron's holy spell power bonus above its base value. |
| Schoolbridge: Manipulation → Ender | `schoolbridge_manipulation` | The Void obeys a shared grammar. Ars Manipulation glyphs gain X of your Iron's ender spell power bonus above its base value. |
| Unified Arcana | `unified_arcana` | Cross-caster backflow. Restore Iron's mana equal to X of the mana actually paid for an Ars cast, once per payment. Free casts and repeated hits grant no extra mana. |

### Iron's Spells 'n Spellbooks + Ars Nouveau + Apotheosis

- **Requires:** Iron's Spells 'n Spellbooks and Ars Nouveau and Apotheosis
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Rewards combining all three systems.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Triple Threat | `triple_threat` | You wield three traditions in concert. While Iron's, Ars, and Apotheosis are all loaded, gain X to max mana, mana regen, and spell power. |

### Ice and Fire or Saint's Dragons

- **Requires:** any one of Ice and Fire, Saint's Dragons
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Harmonized across Ice and Fire and Saint's Dragons (dragons, elemental attacks, dragon weapons, hearts and hatchlings).

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Dragon Slayer | `dragon_slayer` | Your strength allows you to deal X bonus damage to dragons and mythical creatures. |
| Mythic Fortitude | `mythic_fortitude` | Your endurance shields you from dragon elemental attacks, reducing fire, ice, and lightning breath damage by X. |
| Draconic Fury | `draconic_fury` | Dragon-type weapon attacks gain X bonus fire damage. |
| Dragon Heart | `dragon_heart` | Dragon hearts restore X additional HP when consumed. |
| Dragon Lore | `dragon_lore` | Feeding a dragon hatchling has a X chance to tame it outright. |
| Beast Tamer | `beast_tamer` | Your intelligence aids in taming mythical creatures, granting a 1 in X chance for easier taming. |

### Ice and Fire

- **Requires:** Ice and Fire
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Acts on Ice and Fire dragon bone, scale, dragonsteel or magical dragon items.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Dragon Bone Mastery | `dragon_bone_mastery` | Your knowledge of dragon bone weapons grants X bonus damage when wielding them. |
| Dragon Scale Armor | `dragon_scale_armor` | Your armor is increased by X while you wear dragon scale armor. |
| Dragonhide | `dragonhide` | Fire and freezing damage you take is reduced by X while you wear dragonsteel armor. |
| Dragon Magic | `dragon_magic` | Dragon-based magical items are X stronger. |

- **Requires:** Ice and Fire; at least one registered `iceandfire:myrmex_*` item
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Needs myrmex armor to wear. Ice and Fire: Community Edition uses the same mod id and has none.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Myrmex Carapace | `myrmex_carapace` | Your armor is increased by X while you wear myrmex armor. |

### L_Ender's Cataclysm

- **Requires:** L_Ender's Cataclysm
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Acts on Cataclysm's damage or weapons.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Cataclysm Resistance | `cataclysm_resistance` | Your endurance hardens you against cataclysmic forces, reducing boss damage by X. |
| Cataclysm's Wrath | `cataclysms_wrath` | Cataclysm weapons deal X bonus damage in your hands. |

### Mowzie's Mobs

- **Requires:** Mowzie's Mobs
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Acts on Mowzie's bosses or weapon abilities. Siege Breaker covers vanilla bosses.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Boss Hunter | `boss_hunter` | Your strength gives you an edge against powerful bosses, dealing X bonus damage. |
| Mowzie's Might | `mowzies_might` | Mowzie's Mobs weapon abilities deal X more damage. |

### Farmer's Delight or another culinary mod

- **Requires:** Farmer's Delight or another culinary mod
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Would repeat another perk without a culinary mod: Hearty Feast already lengthens vanilla food effects and Nourishing Meal already adds saturation.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Master Chef | `master_chef` | Your constitution allows you to extract more from food, increasing effect durations by X. |
| Culinary Expert | `culinary_expert` | Meals from Farmer's Delight and other supported culinary mods provide X bonus saturation. |

### Overgeared

- **Requires:** Overgeared
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Changes an Overgeared forging result.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Steady Hammer | `steady_hammer` | Poorly Forged results from Overgeared smithing anvils have a X chance to be salvaged to Well Forged. |
| Blueprint Savant | `blueprint_savant` | Forging with an Overgeared blueprint has a X chance to grant one bonus point of blueprint progress. |
| Metallurgist | `metallurgist` | Taking Overgeared alloy or cast smelting results has a X chance to yield one bonus item. |
| Master Smith | `master_smith` | Forged results have a X chance to come out one quality tier higher, up to Perfectly Forged. |

### Epic Samurais

- **Requires:** Epic Samurais
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Needs Samurai Dynasty's katanas or ninja armor.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Samurai's Edge | `samurais_edge` | Your training with the katana grants X bonus damage with katana weapons. |
| Ninja Training | `ninja_training` | A full set of ninja armour cuts the range at which mobs notice you by X. |

### Spartan Weaponry

- **Requires:** Spartan Weaponry
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Needs Spartan's polearms or other weapons.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Polearm Mastery | `polearm_mastery` | Your mastery of polearms grants X bonus damage with halberds and lances. |
| Spartan's Discipline | `spartans_discipline` | Your mastery of Spartan weapons grants X bonus damage with all Spartan weaponry. |
| Spartan Marksmanship | `spartan_marksmanship` | Spartan throwing weapons deal X more damage. |

### Nichirin Dynasty

- **Requires:** Nichirin Dynasty
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Needs a nichirin katana.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Nichirin Blade | `nichirin_blade` | Nichirin katanas deal X bonus damage in your skilled hands. |

### Fantasy Armor

- **Requires:** Fantasy Armor
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Needs a Fantasy Armor piece to wear.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Fantasy Fortitude | `fantasy_fortitude` | Your armor is increased by X while you wear a Fantasy Armor piece. |

### Locks Reforged

- **Requires:** Locks Reforged
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Acts on keys, locks or lock picks.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Key Forge | `key_forge` | Crafted keys have a X chance to be master keys. |
| Lock Expert | `lock_expert` | Lock picks lose X less durability, so a lock costs you fewer of them. |
| Safe Builder | `safe_builder` | Locks you craft have a X chance to come out one material tier stronger. |

### Medieval Siege Machines

- **Requires:** Medieval Siege Machines
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Raises the damage of siege machines.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Siege Engineer | `siege_engineer` | Siege machine damage increased by X. |

### MineColonies

- **Requires:** MineColonies
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Protects colony buildings.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Heritage Builder | `heritage_builder` | Colony structures gain X bonus durability. |

### Better Combat or Epic Fight

- **Requires:** any one of Better Combat, Epic Fight
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Vanilla has no two-handed weapons, so there is no grip rule to lift. The Spartan Weaponry port declares its two-handed weapons through Better Combat.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Titan's Grip | `titans_grip` | Your immense strength allows you to wield two-handed weapons alongside a shield. |

### Tinkers' Construct

- **Requires:** Tinkers' Construct; `enableTConstructPerks`, and the verified Tinkers' hooks `CLASSIFICATION`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on a Tinkers' tool, station or melter through a hook that is verified per Tinkers' version.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Adaptive Grip | `tc_adaptive_grip` | Switching between mining and fighting with the same Tinkers' tool makes your next action X stronger, for X. |
| Counterweight | `tc_counterweight` | A broad Tinkers' weapon in your main hand swings X faster. |
| Plate Discipline | `tc_plate_discipline` | Wearing at least three pieces of Tinkers' armour grants X knockback resistance. |
| Precision Footing | `tc_precision_footing` | Mining with the right Tinkers' tool is X faster while you are on the ground and not sprinting. |
| Tempered Edge | `tc_tempered_edge` | A fully wound-up strike with a Tinkers' melee tool deals X more damage, at most once every X ticks. |

- **Requires:** Tinkers' Construct; `enableTConstructPerks`, and the verified Tinkers' hooks `WORKSHOP`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on a Tinkers' tool, station or melter through a hook that is verified per Tinkers' version.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Cast Keeper | `tc_cast_keeper` | Completing a cast at your focused workshop has a X chance to return the sand cast it used up. |
| Ember Guard | `tc_ember_guard` | Fire damage is reduced by X while you hold focus on a workshop that is actually burning. |
| Thermal Rhythm | `tc_thermal_rhythm` | Melting at your focused workshop progresses X faster. It never produces extra metal, fuel or byproducts. |
| Workshop Cadence | `tc_workshop_cadence` | Completing X casts of the same recipe under focus speeds up cooling by X for X. |

- **Requires:** Tinkers' Construct; `enableTConstructPerks`, and the verified Tinkers' hooks `REPAIR`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on a Tinkers' tool, station or melter through a hook that is verified per Tinkers' version.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Field Service | `tc_field_service` | A repair kit used at a crafting table restores X more durability. Repairs at a tinker station are Repair Expert's. |

- **Requires:** Tinkers' Construct; `enableTConstructPerks`, and the verified Tinkers' hooks `KEYSTONE`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on a Tinkers' tool, station or melter through a hook that is verified per Tinkers' version.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Keystone Tinker | `tc_keystone_tinker` | At a Tinker Station, fit a keystone to an eligible Tinkers' tool for one netherite ingot and one amethyst shard. The tool permanently gains one extra upgrade slot. One keystone per tool. |

- **Requires:** Tinkers' Construct; `enableTConstructPerks`, and the verified Tinkers' hooks `STATION_TRANSACTIONS`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on a Tinkers' tool, station or melter through a hook that is verified per Tinkers' version.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Material Harmony | `tc_material_harmony` | A paid repair restores X more durability on a tool built from at least three different materials. |

- **Requires:** Tinkers' Construct; `enableTConstructPerks`, and the verified Tinkers' hooks `PROJECTILES`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on a Tinkers' tool, station or melter through a hook that is verified per Tinkers' version.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Measured Draw | `tc_measured_draw` | A fully drawn Tinkers' bow or a fired crossbow loses X of its inaccuracy. |
| Returning Hand | `tc_returning_hand` | After a thrown tool returns to you on its own, your next throw within X draws X faster. |

- **Requires:** Tinkers' Construct; `enableTConstructPerks`, and the verified Tinkers' hooks `STATION_TRANSACTIONS`, `WEAR_AVOIDANCE`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on a Tinkers' tool, station or melter through a hook that is verified per Tinkers' version.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Repair Memory | `tc_repair_memory` | After you pay to repair a tool, its durability loss has an extra X chance to be ignored for the next X uses, for up to X. |

- **Requires:** Tinkers' Construct; `enableTConstructPerks`, and the verified Tinkers' hooks `WEAR_AVOIDANCE`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on a Tinkers' tool, station or melter through a hook that is verified per Tinkers' version.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Slime Steward | `tc_slime_steward` | A tool that has run out of overslime has an extra X chance to ignore durability loss. It never refills the overslime. |

### Tinkers' Construct + Tinkers' Construct Integrations

- **Requires:** Tinkers' Construct and Tinkers' Construct Integrations; `enableTConstructPerks`, and the verified Tinkers' hooks `ADDON_BOTANIA_REPAIR_CHARGE`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on content of a Tinkers' add-on, so it needs Tinkers', the add-on and the hook between them.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Mana Polisher | `tc_mana_polisher` | A tool that repairs itself with Botania mana asks for X less of it, never less than one mana. |

- **Requires:** Tinkers' Construct and Tinkers' Construct Integrations; `enableTConstructPerks`, and the verified Tinkers' hooks `ADDON_ARS_ARMOR_REPAIR`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on content of a Tinkers' add-on, so it needs Tinkers', the add-on and the hook between them.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Source Tempering | `tc_source_tempering` | After your armour actually spends source to repair itself, your next spell deals X more damage, if you cast it within X. |

- **Requires:** Tinkers' Construct and Tinkers' Construct Integrations; `enableTConstructPerks`, and the verified Tinkers' hooks `ADDON_OFFHAND_MELEE`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on content of a Tinkers' add-on, so it needs Tinkers', the add-on and the hook between them.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Clockwork Alternation | `tc_clockwork_alternation` | Landing hits with both hands in turn gives your next tool use a X better chance to ignore durability loss, for X. |

- **Requires:** Tinkers' Construct and Tinkers' Construct Integrations; `enableTConstructPerks`, and the verified Tinkers' hooks `ADDON_SOUL_STAINED`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on content of a Tinkers' add-on, so it needs Tinkers', the add-on and the hook between them.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Soulsteel Resolve | `tc_soulsteel_resolve` | A hit from soul-stained gear steadies you: X knockback resistance for X. |

### Tinkers' Construct + Tinkers' Levelling Addon

- **Requires:** Tinkers' Construct and Tinkers' Levelling Addon; `enableTConstructPerks`, and the verified Tinkers' hooks `ADDON_TOOL_LEVELLING`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on content of a Tinkers' add-on, so it needs Tinkers', the add-on and the hook between them.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Seasoned Hands | `tc_seasoned_hands` | Your tools earn X more of their own experience. Nothing is granted past the addon's level cap. |

### Tinkers' Construct + Tinkers' Delight

- **Requires:** Tinkers' Construct and Tinkers' Delight; `enableTConstructPerks`, and the verified Tinkers' hooks `ADDON_CULINARY_EFFECT`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on content of a Tinkers' add-on, so it needs Tinkers', the add-on and the hook between them.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Banquet of Cinders | `tc_banquet_of_cinders` | While a smith's meal is still nourishing you, your melee hits deal X more damage. |

### Tinkers' Construct + Tinkers' Advanced

- **Requires:** Tinkers' Construct and Tinkers' Advanced; `enableTConstructPerks`, and the verified Tinkers' hooks `ADDON_TOOL_ENERGY`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on content of a Tinkers' add-on, so it needs Tinkers', the add-on and the hook between them.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Charged Craft | `tc_charged_craft` | A powered tool operation you perform yourself costs X less energy, never less than one FE. |

### Tinkers' Construct + Tinkers' Thinking

- **Requires:** Tinkers' Construct and Tinkers' Thinking; `enableTConstructPerks`, and the verified Tinkers' hooks `ADDON_THINKING_DEATH_TRIGGER`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on content of a Tinkers' add-on, so it needs Tinkers', the add-on and the hook between them.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Last Thought | `tc_thinking_last_thought` | For X after Tinkers' Thinking drags you back from a death, your gear has a X better chance to ignore durability loss. |

- **Requires:** Tinkers' Construct and Tinkers' Thinking; `enableTConstructPerks`, and the verified Tinkers' hooks `ADDON_THINKING_XP_TRIGGER`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on content of a Tinkers' add-on, so it needs Tinkers', the add-on and the hook between them.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Studied Recall | `tc_thinking_studied_recall` | When sculk power consumes an experience orb, X of what it was worth still reaches you. |

- **Requires:** Tinkers' Construct and Tinkers' Thinking; `enableTConstructPerks`, and the verified Tinkers' hooks `ADDON_THINKING_EMBELLISHMENT`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on content of a Tinkers' add-on, so it needs Tinkers', the add-on and the hook between them.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Embellished Focus | `tc_thinking_embellished_focus` | A weapon carrying a Tinkers' Thinking melee modifier deals X more damage in your hands. |

### Tinkers' Construct + Tinkers' Jewelry

- **Requires:** Tinkers' Construct and Tinkers' Jewelry; `enableTConstructPerks`, and the verified Tinkers' hooks `ADDON_JEWELRY_MATERIAL`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on content of a Tinkers' add-on, so it needs Tinkers', the add-on and the hook between them.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Jeweler's Setting | `tc_jeweler_setting` | A jewelry piece you just took from the station has a X better chance to ignore durability loss, for X. |

- **Requires:** Tinkers' Construct and Tinkers' Jewelry; `enableTConstructPerks`, and the verified Tinkers' hooks `ADDON_JEWELRY_GEM_ATTRIBUTES`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on content of a Tinkers' add-on, so it needs Tinkers', the add-on and the hook between them.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Gem Attunement | `tc_gem_attunement` | While you are wearing a piece of Tinkers' Jewelry, your melee hits deal X more damage. |

- **Requires:** Tinkers' Construct and Tinkers' Jewelry; `enableTConstructPerks`, and the verified Tinkers' hooks `ADDON_JEWELRY_UNDYING`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on content of a Tinkers' add-on, so it needs Tinkers', the add-on and the hook between them.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Undying Lustre | `tc_undying_lustre` | The ring that refuses your death has a X better chance to survive the durability that refusal costs. |

- **Requires:** Tinkers' Construct and Tinkers' Jewelry; `enableTConstructPerks`, and the verified Tinkers' hooks `ADDON_JEWELRY_POLISH`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on content of a Tinkers' add-on, so it needs Tinkers', the add-on and the hook between them.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Polished Facet | `tc_polished_facet` | A paid station repair of a jewelry piece restores X more durability. |

### Immersive Smithing

- **Requires:** Immersive Smithing; `enableImmersivePerks`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Changes a crafting performance at an Immersive station. Vanilla crafting has no performance to change.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| True Temper | `ims_true_temper` | Every sound piece you quench at the Smith's Trough gains X durability score. Faulty work is not helped. |
| Keen Edge | `ims_keen_edge` | Every sound piece you quench at the Smith's Trough gains X efficacy score. Faulty work is not helped. |
| Second Heat | `ims_second_heat` | A Faulty quench has a X chance to hold together as Crude, keeping its scores. |
| Frugal Smith | `ims_frugal_smith` | The Smith's Forge charges you X less metal for every recipe, never below one unit; the minigame keeps the recipe's full shape. Requires Immersive Smithing 1.1.0. |
| Patient Grinder | `ims_patient_grinder` | Every Smith's Grindstone refinement costs you X fewer experience levels, never below zero. Requires Immersive Smithing 1.1.0. |
| Steady Hammer | `ims_steady_hammer` | You get X more time at the Smith's Forge and Smith's Anvil. The server's assistance ceiling applies. Requires Immersive Smithing 1.1.0. |

### Immersive Tanning

- **Requires:** Immersive Tanning; `enableImmersivePerks`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Changes a crafting performance at an Immersive station. Vanilla crafting has no performance to change.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Clean Flesh | `imt_clean_flesh` | Every hide you flesh on a Tanner's Rack scores X higher before its Integrity is set. Requires Immersive Tanning 1.1.0. |
| Tight Stitch | `imt_tight_stitch` | Every piece you stitch at the Leatherworker's Bench gains X Workmanship. Requires Immersive Tanning 1.1.0. |
| Thrifty Cutter | `imt_thrifty_cutter` | A stitched piece has a X chance to return Leather Scraps, one per leather used. Requires Immersive Tanning 1.1.0. |
| Sure Hand | `imt_sure_hand` | You get X more time to flesh a hide. The server's assistance ceiling applies. Requires Immersive Tanning 1.1.0. |

### Immersive Enchanting

- **Requires:** Immersive Enchanting; `enableImmersivePerks`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Changes a crafting performance at an Immersive station. Vanilla crafting has no performance to change.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Attuned Hands | `ime_attuned_hands` | Immersive Enchanting rituals are X less complex for you. Offer previews show the eased tier. |
| Steadfast Binding | `ime_steadfast_binding` | Once every X seconds, a Frayed ritual binds its full plan anyway. |
| Thrifty Ritual | `ime_thrifty_ritual` | A Failed or Shattered ritual returns X of the levels and lapis it charged. |

### Immersive Jewelry

- **Requires:** Immersive Jewelry; `enableImmersivePerks`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Changes a crafting performance at an Immersive station. Vanilla crafting has no performance to change.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Steady Setting | `imj_steady_setting` | Every piece you set at the Jeweler's Bench gains X hundredths of setting quality; its Workmanship is recomputed. |
| Flawless Prong | `imj_flawless_prong` | A freshly set piece has a X chance to lose one setting defect. |
| Gem Saver | `imj_gem_saver` | A stone that shatters on your Lapidary Wheel leaves X extra Gem Dust. Requires Immersive Jewelry 1.1.0. |
| Lapidary's Eye | `imj_lapidarys_eye` | Every stone you cut gains X hundredths of cut quality. Requires Immersive Jewelry 1.1.0. |
| Careful Facets | `imj_careful_facets` | Cutting and setting are X easier for you. The server's assistance floor applies. Requires Immersive Jewelry 1.1.0. |

### Immersive Apotheosis

- **Requires:** Immersive Apotheosis; `enableImmersivePerks`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Changes a crafting performance at an Immersive station. Vanilla crafting has no performance to change.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Practiced Hands | `ima_practiced_hands` | Performed Apotheosis stations give you a X wider window. Immersive Apotheosis clamps it. Requires Immersive Apotheosis 1.1.0. |

### Simply Swords

- **Requires:** Simply Swords; the exact supported build, the hook each feature uses, and a value above 0 in the config
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Uses native hooks that are verified against one exact build of the mod.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Awake and Ready | `ss_awake_and_ready` | Completing a native awakening-dependent Simply Swords ability while unlocked grants 10% movement speed for 3 seconds. Cooldown: 12 seconds. |
| Gemguard | `ss_gemguard` | A successful native gem effect grants Guard 1 for 3 seconds. Cooldown: 8 seconds. Requires an active native gem and a confirmed proc. |
| Measured Steel | `ss_measured_steel` | Charged direct hits with a Simply Swords heavy weapon deal X more primary damage. Requires at least 90% charge; excludes abilities and sweeps. |
| Patient Temper | `ss_patient_temper` | Ordinary Simply Swords melee or mining wear has a X chance to spare one durability point per action. Shares the Runic wear roll and caps. Excludes native abilities, gems and delegated hits. |
| Relic Care (Simply Swords) | `ss_relic_care` | Native anvil repairs of Simply Swords unique weapons restore X additional durability, rounded down. Requires a paid repair; inputs and XP cost stay unchanged. |
| Resonant Reading | `ss_resonant_reading` | Hold Shift on Simply Swords weapons to inspect native awakening, sockets, active gem powers and existing implicits. Runic requirements remain visible. Does not initialize or reroll weapon data. |
| Returning Grip | `ss_returning_grip` | A genuinely returned Simply Swords thrown weapon that hit an eligible target grants 15% knockback resistance for 2 seconds. Cooldown: 8 seconds. Ground pickups do not qualify. |
| Spellsteel Discipline | `ss_spellsteel_discipline` | After a completed paid native Simply Swords ability, your next direct hit within 5 seconds grants 10% movement speed for 2 seconds. Cooldown: 10 seconds. |

### Simply More

- **Requires:** Simply More; the exact supported build, the hook each feature uses, and a value above 0 in the config
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Uses native hooks that are verified against one exact build of the mod.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Breach Reader | `sm_breach_reader` | After a confirmed native grandsword shield disable, your next direct hit within 5 seconds grants Guard 2 for 3 seconds. Cooldown: 12 seconds. |
| Couched Discipline | `sm_couched_discipline` | A landed mounted lance charge after 6 blocks of forward travel grants X knockback resistance for 3 seconds. Cooldown: 8 seconds. |
| Countergrip | `sm_countergrip` | After surviving hostile melee damage, counter the same attacker with a Simply More backhand blade or deer horns within 3 seconds to gain Guard 2 for 3 seconds. Cooldown: 12 seconds. |
| Long Measure | `sm_long_measure` | A direct greatspear or greatkatana hit in the outer quarter of legal attack reach grants 10% movement speed for 2 seconds. Cooldown: 6 seconds. |
| Many Forms, One Hand | `sm_many_forms_one_hand` | The first direct hit after an automatic combat-driven Mimicry transition grants 12% movement speed for 3 seconds. Cooldown: 10 seconds across the family. Manual inventory transformations grant no progress. |
| Measured Blows | `sm_measured_blows` | Charged direct hits with a Simply More pernach or quarterstaff have a X chance to spare one ordinary wear point. Requires at least 90% charge; excludes ability costs. |
| Relic Care (Simply More) | `sm_relic_care` | Native anvil repairs of Simply More unique weapons restore X additional durability, rounded down. Requires a paid repair; inputs and XP cost stay unchanged. |
| Saddleward | `sm_saddleward` | A landed Simply More lance hit while riding your authorized living mount grants that mount Guard 2 for 4 seconds. Cooldown: 12 seconds. |

### T.O Magic 'n Extras

- **Requires:** T.O Magic 'n Extras; the exact supported build, the hook each feature uses, and a value above 0 in the config
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Uses native hooks that are verified against one exact build of the mod.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Aqua Attunement | `tom_aqua_attunement` | Increases your Aqua spell-power attribute by X. Requires the T.O. companion. |
| Artificer’s Poise | `tom_artificers_poise` | A completed manual native armor activation that spends Plasma Fuel and produces thrust or an owned projectile prepares your next normal paid Aqua cast within 6 seconds to grant 15% knockback resistance for 3 seconds. Cooldown: 20 seconds. |
| Bound Companion | `tom_bound_companion` | Completing a paid manual T.O. summon cast grants one newly summoned, verified owned ally Guard 2 for 8 seconds. Existing or unowned creatures do not qualify. |
| Changing Tides | `tom_changing_tides` | Complete a paid Aqua cast and a paid cast of a different school within 8 seconds to make the next paid Aqua cast cost X less mana. Charge lasts 8 seconds; cooldown 15 seconds; final mana cost is at least 1. |
| Measured Current | `tom_measured_current` | A completed paid manual Aqua cast grants X movement speed for 3 seconds. Cooldown: 8 seconds. Free recasts and channel pulses do not trigger it. |
| Pressure Reader | `tom_pressure_reader` | A successful manual Counterspell that actually interrupts a native T.O. spellcaster grants Guard 3 for 4 seconds. Cooldown: 25 seconds. Canceled and ineffective counterspells grant nothing. |
| Relic Discipline | `tom_relic_discipline` | Direct hits with a natively advanced T.O. weapon grant 15% knockback resistance for 3 seconds. Cooldown: 10 seconds. |
| Talent Composure | `tom_talent_composure` | Complete a paid manual T.O. cast with a legal talent in a native functional talent slot to gain Guard 1 for 3 seconds. Cooldown: 10 seconds. Cosmetic and inventory items do not qualify. |

### Tide

- **Requires:** Tide; the exact supported build, the hook each feature uses, and a value above 0 in the config
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Uses native hooks that are verified against one exact build of the mod.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Baitkeeper | `tide_baitkeeper` | A X chance to preserve one bait unit during a successful Tide fish cast. One roll and at most one unit per cast, even with multiple bait slots or outputs; maximum 25% chance. |
| Careful Landing | `tide_careful_landing` | A further X chance to spare one durability point after a legal Tide lava or void fish retrieval. Shares the catch-wear cap; does not grant access to either medium. |
| Field Naturalist | `tide_field_naturalist` | At 10, 25 and 50 known canonical fish species, Runic field notes unlock eligible-here filtering, shared requirements and comparisons, then sorting by unmet conditions. Never discovers fish or changes habitats. |
| Many Waters | `tide_many_waters` | The first successful fish catch in a new habitat family prepares your next cast X faster. Up to four habitats per 10-minute session; revisits do not rearm it. One pending charge, expiring with the session. Shares the 25% preparation cap. |
| Measured Cast | `tide_measured_cast` | Reduce Tide cast preparation by X, with a minimum of 6 ticks. Does not change bite time or the catch result. |
| Patient Hands | `tide_patient_hands` | A X chance to spare one durability point after a successful Tide fish retrieval. Shares a 35% chance cap with other Runic catch-wear benefits. |
| Read the Water | `tide_read_the_water` | Runic field notes in Tide’s journal explain failed native habitat conditions for known fish at your current line. Requires a fishing journal or Fish Finder in your inventory. |
| Sure Line | `tide_sure_line` | Add X of track width to Tide’s normal success window. The perfect window is unchanged. Requires Tide’s native minigame. |

### ParCool!

- **Requires:** ParCool!; `enableParCoolActionGating`, and a ParCool version that has the action
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Unlocks one ParCool action; the action itself is ParCool's.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| ParCool: Crawl | `parcool_crawl` | Unlocks ParCool's Crawl action so you can drop flat to slip through one-block gaps. |
| ParCool: Hide In Block | `parcool_hide_in_block` | Unlocks ParCool's Hide In Block action. Requires ParCool: Crawl. |
| ParCool: Charge Jump | `parcool_charge_jump` | Unlocks ParCool's Charge Jump action to coil up and leap higher. Requires ParCool: Crawl. |
| ParCool: Slide | `parcool_slide` | Unlocks ParCool's Slide action to dash low across the ground. Requires ParCool: Crawl. |
| ParCool: Hang On | `parcool_hang_on` | Unlocks ParCool's Hang On action so you can grab onto block ledges. |
| ParCool: Slide Down | `parcool_slide_down` | Unlocks ParCool's Slide Down action to control your descent along walls. Requires ParCool: Hang On. |
| ParCool: Hang Down | `parcool_hang_down` | Unlocks ParCool's Hang Down action to swing beneath bars and slabs. Requires ParCool: Hang On. |
| ParCool: Climb Up | `parcool_climb_up` | Unlocks ParCool's Climb Up action to pull yourself onto ledges. Requires ParCool: Hang On. |
| ParCool: Pole Climb | `parcool_pole_climb` | Unlocks ParCool's Pole Climb action to ascend vertical poles and fences. Requires ParCool: Climb Up. |
| ParCool: Fast Run | `parcool_fast_run` | Unlocks ParCool's Fast Run action for high-speed parkour sprinting. |
| ParCool: Fast Swim | `parcool_fast_swim` | Unlocks ParCool's Fast Swim action to surge rapidly through water. Requires ParCool: Fast Run. |
| ParCool: Trick Jump | `parcool_trick_jump` | Unlocks ParCool's Trick Jump action for midair flips. Requires ParCool: Fast Run. |
| ParCool: Vault | `parcool_vault` | Unlocks ParCool's Vault action to clear low obstacles smoothly. Requires ParCool: Fast Run. |
| ParCool: Dive | `parcool_dive` | Unlocks ParCool's Dive action to launch forward into a dive. Requires ParCool: Fast Run. |
| ParCool: Wall Jump | `parcool_wall_jump` | Unlocks ParCool's Wall Jump action to kick off vertical walls. Requires ParCool: Fast Run. |
| ParCool: Long Jump | `parcool_long_jump` | Unlocks ParCool's Long Jump action to cross wide gaps. Requires ParCool: Trick Jump. |
| ParCool: Breakfall | `parcool_breakfall` | Unlocks ParCool's Breakfall action to roll and absorb fall damage. Requires ParCool: Vault. |
| ParCool: Skydive | `parcool_skydive` | Unlocks ParCool's Skydive action for controlled aerial descent. Requires ParCool: Dive. |
| ParCool: Dodge | `parcool_dodge` | Unlocks ParCool's Dodge action for quick evasive sidesteps. Requires ParCool: Trick Jump. |
| ParCool: Wall Run | `parcool_wall_run` | Unlocks ParCool's Wall Run action to scramble up vertical surfaces. Requires ParCool: Wall Jump. |
| ParCool: H Wall Run | `parcool_horizontal_wall_run` | Unlocks ParCool's Horizontal Wall Run action to run sideways across walls. Requires ParCool: Fast Run. |
| ParCool: Castaway | `parcool_castaway` | Unlocks ParCool's Castaway action to kick backward off a wall. Requires ParCool: Wall Run. |

### Iron's Spells 'n Spellbooks or Ars Nouveau

- **Requires:** any one of Iron's Spells 'n Spellbooks, Ars Nouveau
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Vanilla gives a player almost no elemental damage of their own to raise.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Elemental Master | `elemental_master` | Deal X more fire, freezing and lightning damage, including with elemental spells. |

### Iron's Spells 'n Spellbooks or Ars Nouveau, with a standalone behaviour

- **Requires:** any one of Iron's Spells 'n Spellbooks, Ars Nouveau
- **Otherwise:** switches to the standalone behaviour in the last column. The two never run together.
- **Why:** Vanilla's own offensive magic is the thrown potion of Harming, so the perk raises that.

| Feature | Id | With the integration | Without it |
| :--- | :--- | :--- | :--- |
| Spell Amplifier | `spell_amplifier` | Spell damage you deal increased by X. | Harming potions and other magic damage you deal increased by X. |

- **Requires:** any one of Iron's Spells 'n Spellbooks, Ars Nouveau
- **Otherwise:** switches to the standalone behaviour in the last column. The two never run together.
- **Why:** Witches, evokers and guardians attack with magic in vanilla, so there is still something to dodge.

| Feature | Id | With the integration | Without it |
| :--- | :--- | :--- | :--- |
| Spell Dodge | `spell_dodge` | You have a X chance to dodge incoming spells. | You have a X chance to dodge magic attacks, such as those of witches, evokers and guardians. |

### Spartan Weaponry or Better Combat or Epic Fight, with a standalone behaviour

- **Requires:** any one of Spartan Weaponry, Better Combat, Epic Fight
- **Otherwise:** switches to the standalone behaviour in the last column. The two never run together.
- **Why:** The axe is vanilla's heavy weapon. With a weapon mod the perk covers every two-handed weapon as well.

| Feature | Id | With the integration | Without it |
| :--- | :--- | :--- | :--- |
| Brutal Swing | `brutal_swing` | Axes and two-handed weapons deal X bonus damage in your powerful hands. | Axes deal X bonus damage in your powerful hands. |

### Farmer's Delight or another culinary mod, with a standalone behaviour

- **Requires:** Farmer's Delight or another culinary mod
- **Otherwise:** switches to the standalone behaviour in the last column. The two never run together.
- **Why:** Vanilla has cooked meals too: the stews, soups and pie in runicskills:standalone_meals.

| Feature | Id | With the integration | Without it |
| :--- | :--- | :--- | :--- |
| Nourishing Meal | `nourishing_meal` | Meals from supported culinary mods grant X of their saturation again as a bonus. | Stews, soups and pumpkin pie grant X of their saturation again as a bonus. |
| Comfort Food | `comfort_food` | Eating a meal from supported culinary mods has a X chance to clear one harmful effect. | Eating a stew, a soup or pumpkin pie has a X chance to clear one harmful effect. |

### Starcatcher, with a standalone behaviour

- **Requires:** Starcatcher
- **Otherwise:** switches to the standalone behaviour in the last column. The two never run together.
- **Why:** Vanilla fishing has the same moments: a catch, the first one of a day, and a treasure table.

| Feature | Id | With the integration | Without it |
| :--- | :--- | :--- | :--- |
| Catch of the Day | `catch_of_the_day` | Your first Starcatcher catch each day grants Luck for X. | Your first catch with a fishing rod each day grants Luck for X. |
| Angler's Insight | `anglers_insight` | Successful Starcatcher catches grant X bonus experience. | Catches with a fishing rod grant X bonus experience. |
| Angler's Luck | `angler_luck` | Successful Starcatcher catches have a X chance to grant one bonus roll of the treasure table. | Catches with a fishing rod have a X chance to grant one bonus roll of the treasure table. |

### Always available, formerly tied to a mod

- **Requires:** nothing
- **Otherwise:** not applicable.
- **Why:** Was tied to L_Ender's Cataclysm. It works on every boss, the vanilla ones included.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Siege Breaker | `siege_breaker` | Your strength lets you deal X bonus damage to boss entities. |
| Cataclysm Spoils | `cataclysm_spoils` | Boss drops have a X chance to yield double loot. |

- **Requires:** nothing
- **Otherwise:** not applicable.
- **Why:** Was tied to Ice and Fire. It uses vanilla damage, mounts and End treasure only.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Mythical Berserker | `mythical_berserker` | Survive a killing blow at 1 HP and gain X bonus damage for a short time. |
| Draconic Constitution | `draconic_constitution` | Dragon blood flowing through you grants X resistance to elemental damage. |
| Dragon Rider | `dragon_rider` | Mount speed increased by X. |
| Dragon Hoard | `dragon_hoard` | End treasure has a X chance to yield double loot. |

- **Requires:** nothing
- **Otherwise:** not applicable.
- **Why:** Was tied to Saint's Dragons. The Ender Dragon breathes too.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Dragon Breath Shield | `dragon_breath_shield` | Dragon breath attacks deal X less damage. |

- **Requires:** nothing
- **Otherwise:** not applicable.
- **Why:** Was tied to Samurai Dynasty. It reacts to any hit taken.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Samurai Resolve | `samurai_resolve` | After taking damage, gain X damage reduction briefly. |

- **Requires:** nothing
- **Otherwise:** not applicable.
- **Why:** Was tied to a culinary mod. It works on vanilla crops and food.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Farmer's Hand | `farmers_hand` | Crop growth speed increased by X. |
| Hearty Feast | `hearty_feast` | Food effects last X longer. |
| Fortune Cookie | `fortune_cookie` | Food has a X chance to give a random buff. |

- **Requires:** nothing
- **Otherwise:** not applicable.
- **Why:** Was tied to Iron's Spells. It costs experience points, or strikes with vanilla lightning.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Mana Shield | `mana_shield` | Spends experience points to absorb up to X of incoming damage. |
| Chain Lightning Strike | `chain_lightning_strike` | Your melee attacks have a X chance to chain lightning to nearby enemies. |

- **Requires:** nothing
- **Otherwise:** not applicable.
- **Why:** Was tied to Ars Nouveau. It covers wolves, golems and every other owned creature.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Summoner | `summoner` | Creatures you own deal X more damage. |

- **Requires:** nothing
- **Otherwise:** not applicable.
- **Why:** Was tied to Stalwart Dungeons. It checks the runicskills:dungeons structure tag, which lists vanilla dungeons.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Stalwart Striker | `stalwart_striker` | Killing dungeon mobs restores X health. |
| Explorer's Vigor | `explorers_vigor` | Take X less damage while inside dungeons. |
| Dungeon Resilience | `dungeon_resilience` | Dungeon trap damage reduced by X. |
| Adventurer's Luck | `adventurers_luck` | Dungeon loot quality increased by X. |

### Depends on content or settings

- **Requires:** at least one installed item that counts as runic
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Acts on runic gear. Runic Skills adds none, so another mod or datapack has to.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Runic Might | `runic_might` | Runic ore weapons deal X bonus damage. |
| Runecrafter | `runecrafter` | Runic weapons deal X more damage. |
| Runic Enchantment | `runic_enchantment` | A runic weapon's enchantments add up to X more damage. |
| Rune Mastery | `rune_mastery` | Runic armour absorbs X more of every hit. |
| Runic Engineering | `runic_engineering` | Runic items gain X bonus effects when repaired. |

- **Requires:** `enablePackMule`, and no other mod that owns stack sizes
- **Otherwise:** unavailable. If another mod owns the mechanic it stays visible with that reason; otherwise it is hidden.
- **Why:** Raises backpack stack sizes, unless a stack-size mod already owns them.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Pack Mule | `pack_mule` | Carry ordinary stackable items in stacks of 128, 192, or 256 at ranks I, II, or III. Applies to your inventory, offhand, and cursor. Storage containers keep their normal limits. |

- **Requires:** `enableScholarEnchantmentHiding`
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Reveals enchantment names, so there must be something hiding them.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Scholar | `scholar` | You can now read the enchantments of the ancient inhabitants of this world. You wonder how these enchantments were created... |

### No dependency

These 272 perks use vanilla and Runic Skills mechanics only and are never affected by the mod list:

One Handed, Fighting Spirit, Berserker, Athletics, Turtle Shield, Lion Heart, Quick Reposition, Stealth Mastery, Cat Eyes, Snow Walker, Counter Attack, Diamond Skin, Haggler, Alchemy Manipulation, Obsidian Smasher, Treasure Hunter, Convergence, Locksmith, Safe Cracker, Master Tinkerer, Enchanter's Insight, Lore Mastery, Safe Port, Life Eater, Wormhole Storage, Critical Roll Dice, Lucky Drop, Limit Breaker, Green Thumb, Armor Piercing, Heavy Strikes, Cleave, Warmonger, Execute, Bloodlust, Power Attack, Unstoppable Force, Primal Fury, Vengeance, Last Stand, Warlord's Presence, Blade Storm, Devastating Blow, Sacred Fire, Blood Fury, Gladiator, Trophy Hunter, Weapon Master, Iron Stomach, Second Wind, Vitality, Natural Recovery, Thick Skin, Poison Immunity, Fire Resistance, Angler's Bounty, Searing Resistance, Wither Resistance, Undying Will, Swimmer's Endurance, Battle Recovery, Armor of Faith, Soul Sustenance, Colonial Nourishment, Obsidian Heart, Potion Mastery, Phoenix Rising, Nature's Blessing, Runic Fortification, Gourmet, Frost Walker Constitution, Enderium Resilience, Survival Instinct, Eagle Eye, Rapid Fire, Multishot Mastery, Arrow Recovery, Acrobat, Dodge Roll, Sprint Master, Silent Step, Precision Shot, Archery Expansion, Crossbow Expert, Poison Arrow, Wind Runner, Parkour Master, Sharpshooter, Evasion, Fleet Footed, Ambush, Quick Draw, Ricochet, Phantom Strike, Ice Arrows, Zipline Expert, Sniper, Smoke Bomb, Mounted Combat, Tracking, Wind Walker, Trick Shot, Blade Dancer, Silent Kill, Agile Climber, Shield Wall, Heavy Armor Mastery, Steadfast, Toughened Hide, Fire Proof, Blast Resistance, Warding Rune, Bulwark, Stoneflesh, Poison Resistance, Thorns Mastery, Sentinel, Colony Guardian, Frost Endurance, Obsidian Skin, Lightning Rod, Prismarine Shield, Pain Suppression, Unbreakable, Siege Defense, Ancient Guardian, Runic Ward, Adaptation, Immovable Object, Bookworm, Quick Learner, Linguist, Cartographer, Potion Brewing Expert, Lore Keeper, Apothecary, Monster Compendium, Tactical Genius, Enchantment Insight, Efficient Crafting, Aquatic Knowledge, Progressive Mastery, Scroll Mastery, Strategic Mind, Brewing Innovation, Ancient Languages, Master Researcher, Dimensional Scholar, War Tactician, Alchemic Transmutation, Mystic Analysis, Sage's Focus, Efficient Miner, Vein Miner, Silk Touch Mastery, Fortune Miner, Architect, Lumberjack, Smelter, Quarry Master, Resource Efficiency, Reinforced Construction, Terraformer, Ore Detector, Blast Mining, Stone Cutter Efficiency, Master Woodworker, Deep Core Mining, Bridge Builder, Runic Mining, Medieval Architecture, Explosive Expert, Foundation Layer, Irrigation Expert, Master Breaker, Glowstone Sight, Salvage Expert, Prospector, Underground Explorer, Mass Production, Enchantment Preservation, Disenchant Mastery, Mending Boost, Unbreaking Mastery, Enchantment Stacking, Wisdom of Ages, Tome of Knowledge, Scroll Scribe, Mystic Attunement, Soul Binding, Experienced Enchanter, Dimensional Wisdom, Ancient Inscriptions, Spell Inscription, Elder Knowledge, Bookcraft, Mystic Sight, Lapis Conservation, Enlightenment, Curse Breaker, Enchantment Amplifier, Druidic Knowledge, Temporal Wisdom, Grand Sage, Potion Splash, Telekinesis, Arcane Barrier, Mystic Shield, Astral Projection, Philosopher's Stone, Soul Magic, Dual Casting, Enchanted Missiles, Void Magic, Treasure Sense, Double Down, Golden Touch, Fortune's Favor, Lucky Fishing, Prospector's Luck, Scavenger, Critical Mastery, Looter, Jackpot, Enchanted Fortune, Runic Fortune, Lucky Charm, Coin Flip, Salvage Luck, Midas Touch, Lucky Break, Jeweler's Eye, Ethereal Luck, Rare Find, Lucky Star, Serendipity, Greed, Rainbow Loot, Fisherman's Luck, Lucky Explorer, Chaos Roll, Critical Fortune, Master Looter, Blessing of Luck, Repair Expert, Disassembler, Auto-Repair, Gadgeteer, Trap Maker, Mechanical Knowledge, Siege Mechanic, Weapon Smith, Armor Smith, Tool Smith, Salvage Master, Enchantment Transfer, Overclock, Brewing Apparatus, Mechanical Arm, Precision Tools, Assembly Line, Explosive Ordinance, Forge Master, Inventor, Spring Loaded, Ballistic Expert, Tinker's Touch, Alloy Master, Mechanism Mastery, Power Tools, Waystone Tinker, Master Artificer.

## Passives

### Iron's Spells 'n Spellbooks

- **Requires:** Iron's Spells 'n Spellbooks
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Raises an attribute that Iron's Spells registers and reads.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Spell Power | `spell_power` | Raises the attribute of the same name. |
| Max Mana | `max_mana` | Raises the attribute of the same name. |
| Cast Time Reduction | `cast_time_reduction` | Raises the attribute of the same name. |

### Ars Nouveau

- **Requires:** Ars Nouveau
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Raises an attribute that Ars Nouveau registers and reads.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Spell Damage Bonus | `ars_spell_damage` | Raises the attribute of the same name. |
| Mana Reserve | `ars_flat_mana` | Raises the attribute of the same name. |
| Arcane Warding | `ars_warding` | Raises the attribute of the same name. |

### Apothic Attributes

- **Requires:** Apothic Attributes
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Raises an attribute that Apothic Attributes registers and implements.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Life Steal | `life_steal` | Raises the attribute of the same name. |
| Healing Received | `healing_received` | Raises the attribute of the same name. |
| Draw Speed | `draw_speed` | Raises the attribute of the same name. |
| Dodge Chance | `dodge_chance` | Raises the attribute of the same name. |
| Experience Gained | `experience_gained` | Raises the attribute of the same name. |
| Mining Speed | `mining_speed` | Raises the attribute of the same name. |
| Cold Damage | `cold_damage` | Raises the attribute of the same name. |
| Critical Chance | `crit_chance` | Raises the attribute of the same name. |
| Fire Damage | `fire_damage` | Raises the attribute of the same name. |
| Arrow Velocity | `arrow_velocity` | Raises the attribute of the same name. |
| Armor Pierce | `armor_pierce` | Raises the attribute of the same name. |

### ParCool!

- **Requires:** ParCool!; ParCool's own stamina in use
- **Otherwise:** unavailable. If another mod owns the mechanic it stays visible with that reason; otherwise it is hidden.
- **Why:** Raises ParCool's stamina, unless Epic Fight or another mod owns stamina.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Parkour Stamina | `parcool_max_stamina` | Raises the attribute of the same name. |
| Parkour Recovery | `parcool_stamina_recovery` | Raises the attribute of the same name. |

- **Requires:** ParCool!; ParCool 4
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Raises an attribute that only ParCool 4 registers.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Parkour Stride | `parcool_fast_run_speed` | Raises the attribute of the same name. |

### No dependency

These 21 passives use vanilla and Runic Skills mechanics only and are never affected by the mod list:

Attack Damage, Attack Knockback, Max Health, Knockback Resistance, Movement Speed, Projectile Damage, Armor, Armor Toughness, Attack Speed, Entity Reach, Block Reach, Break Speed, Enchanting Power, XP Bonus, Beneficial Effect, Magic Resist, Critical Damage, Fortune, Swim Speed, Repair Efficiency, Crafting Luck.

## Powers

### Iron's Spells 'n Spellbooks

- **Requires:** Iron's Spells 'n Spellbooks
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Changes a spell, school or summon of Iron's Spells.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Ember Trail | `ember_trail` | After landing a Fire spell, your footfalls ignite anything that treads in your wake for 3s. |
| Kindle | `kindle` | The first fire-school hit after you apply Immolate deals +20% damage. |
| Heat Haze | `heat_haze` | A melee hit with a burning enemy nearby detonates a 2-block fire pulse (8s ICD). |
| Scorched Earth | `scorched_earth` | Your fire-field spells last 40% longer and shred 15% armor on entities inside them. |
| Pyroclasm | `pyroclasm` | Immolated foes dying within 16 blocks detonate a chain fire burst (6/2s cap). |
| Brittle | `brittle` | +15% damage to Chilled (pre-Freeze) targets. |
| Frost Echo | `frost_echo` | Ice projectiles hitting terrain leave a 3-second chill patch. |
| Shatter | `shatter` | Damaging a fully-Frozen enemy shatters it for 30% of its missing HP as cold damage. |
| Reforge the Shadow | `reforge_the_shadow` | Your summoned Polar Bear gains +40% HP and emits a Chill burst on death. |
| Glacial Sovereign | `glacial_sovereign` | After 3 ice casts in 15s, Chilled on nearby foes keeps being extended. |
| Static Cling | `static_cling` | Chain Lightning's second-or-later target becomes Shocked for 4s. |
| Crackle Arc | `crackle_arc` | While Charged, melee attacks arc a 4-block bolt to the nearest other enemy. |
| Skybreaker | `skybreaker` | Airborne lightning spells deal +25% damage; on kill, Ascension cooldown resets. |
| Conduit Mark | `conduit_mark` | Chain Lightning tags the first target as a Conduit; detonated by Bolt/Lance/Ball. |
| Thunder Lord | `thunder_lord` | For 4s after you deal lightning damage, lightning periodically strikes the nearest enemy. |
| Sanctified Strike | `sanctified_strike` | +25% damage on holy spells against Undead. |
| Fortifying Bond | `fortifying_bond` | Casting Heal/Greater Heal/Blessing/Healing Circle on an ally grants you 3s of Fortify. |
| Guided Fate | `guided_fate` | Projectiles against Guided targets deal +20% damage and refund 20% of that spell's cooldown. |
| Wings of Judgment | `wings_of_judgment` | While Angel Wings are active, Sunbeam/Guiding Bolt deal +15% and apply brief Slow IV. |
| Herald of Dawn | `herald_of_dawn` | When you fall below 30% HP, emit a holy pulse: heal and Fortify yourself and nearby allies, smite foes already in combat (30s ICD). |
| Step Between | `step_between` | A spell teleport gives your next spell, within 1.5s, +20% damage. |
| Arcane Echo | `arcane_echo` | Magic Missile / Magic Arrow hits have a 25% chance to spawn a 40% damage phantom copy. |
| Counterspell Riposte | `counterspell_riposte` | Counterspelling grants +20% damage on your next spell within 4s, whatever it hits. |
| Black Hole Resonance | `black_hole_resonance` | While Black Hole is active, your spells +10% damage vs pulled; kill-within extends it. |
| Unraveled | `unraveled` | Lethal damage teleports you to where you were 3s ago with partial HP+mana (10-min ICD). |
| Fang Follow-Through | `fang_follow_through` | After Fang Strike/Ward, your next melee deals +30% and roots for 1s. |
| Vex Taunt | `vex_taunt` | Your summoned Vex hits have a 30% chance to redirect aggro for 3s. |
| Creeper Cascade Mastery | `creeper_cascade_mastery` | Chain Creeper gets +1 hop and a 25% chance per detonation to spawn an extra homing head. |
| Shield Wall | `shield_wall` | Shield spawns a second orthogonal panel (or between ally and threat). 20s ICD. |
| Trickster's Aria | `tricksters_aria` | Projectile casts don't break Invisibility; the first hit after entering invis deals +50%. |
| Poisoner's Thumb | `poisoners_thumb` | +15% damage to poisoned targets. |
| Rooted | `rooted` | While Oakskin is up and you haven't moved far for 3s, +20% HP regen and knockback immunity. |
| Blight Spread | `blight_spread` | A Blighted enemy dying transfers Blight to up to 3 nearby foes at 70% duration. |
| Venomous Harvest | `venomous_harvest` | Poisoned-enemy kills restore 10 mana and grant +15% poison damage for 2s. |
| The Grove Remembers | `the_grove_remembers` | Targets you hit with 3+ debuffs take +30% damage and receive 50% less healing for 5s while those debuffs remain. |
| Crimson Tithe | `crimson_tithe` | Heal for 10% of blood-school damage you deal. |
| Marrow Sense | `marrow_sense` | Below 50% HP, your blood spells cast 15% faster. |
| Sacrifice Cascade | `sacrifice_cascade` | Sacrifice also bleeds nearby foes for 6s and refunds 15 mana. |
| Harvest the Weak | `harvest_the_weak` | Killing a <30% HP enemy with blood damage grants +1 max HP for 60s, stacking to +10. |
| The Heart's Toll | `the_hearts_toll` | Blood spells deal +30% but cost 5% current HP; below 10%, no HP cost but −50% damage. |
| Forbidden Knowledge | `forbidden_knowledge` | For 10s after an Eldritch cast, foes you kill drop twice as much. |
| Blind Witness | `blind_witness` | +20% damage to Blind targets. |
| Kinetic Affinity | `kinetic_affinity` | A Telekinesis-held target takes +50% fall and physical damage; dropping triggers a pulse. |
| Piercing Insight | `piercing_insight` | Sonic Boom / Eldritch Blast reveal enemies (glowing) and let your next spell ignore 50% resist. |
| The Apocrypha Awakens | `the_apocrypha_awakens` | Below 20% mana: Eldritch spells −50% cost, +40% damage. Above 80% mana: −20% damage. |

- **Requires:** Iron's Spells 'n Spellbooks
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Acts on an Iron's cooldown, mana bar or channelled cast; vanilla has none of them.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| The Long Note | `the_long_note` | Sustain a channel 4+ seconds to split 70% damage onto a second target. |
| Warmage's Covenant | `warmages_covenant` | A critical melee hit gives your next spell, within 0.5s, +25% damage. |
| The Still Mind | `the_still_mind` | At full HP and full mana, your next spell deals +30% and applies a school-appropriate debuff. |
| Lingering Grace | `lingering_grace` | When a beneficial effect on you expires, the next spell you cast within 3s has a 25% shorter cooldown. |
| Arcane Riposte | `arcane_riposte` | Within 3s of a melee hit, a spell cast from your weapon has a 30% shorter cooldown. |

### Tinkers' Construct

- **Requires:** Tinkers' Construct; `enableTConstructPowers`, and the verified Tinkers' hooks `CLASSIFICATION`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on a Tinkers' tool, station or melter through a hook that is verified per Tinkers' version.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| First Heat | `tc_first_heat` | X primary hits with a Tinkers' weapon in X prepare your next hit for +X damage. Prepared for X. Cooldown X. |
| Plumb Line | `tc_plumb_line` | X committed mining actions with a Tinkers' tool in X, feet on the ground, prepare +X mining speed for X. Cooldown X. |
| Hammer and Tongs | `tc_hammer_and_tongs` | A shield block that stops at least X health prepares your next Tinkers' melee hit for +X damage within X. Cooldown X. |

- **Requires:** Tinkers' Construct; `enableTConstructPowers`, and the verified Tinkers' hooks `STATION_TRANSACTIONS`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on a Tinkers' tool, station or melter through a hook that is verified per Tinkers' version.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Quench | `tc_quench` | A worthwhile paid repair grants X reduction to fire damage for X. Cooldown X. |
| Working Memory | `tc_working_memory` | A paid part change prepares +X restoration on the next paid repair of that same tool within X. Cooldown X. |
| The Great Work | `tc_great_work` | One assembly, one paid repair and one manual cast within X make you Inspired for X: +X mining speed and +X wear avoidance. Cooldown X. |

- **Requires:** Tinkers' Construct; `enableTConstructPowers`, and the verified Tinkers' hooks `WEAR_AVOIDANCE`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on a Tinkers' tool, station or melter through a hook that is verified per Tinkers' version.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Temper Reserve | `tc_temper_reserve` | A substantial paid repair grants that tool +X ordinary wear avoidance for X. Cooldown X. |
| Last Temper | `tc_last_temper` | Ordinary wear that would break a usable Tinkers' tool instead leaves it on its last durability. Cooldown X. |

- **Requires:** Tinkers' Construct; `enableTConstructPowers`, and the verified Tinkers' hooks `PROJECTILES`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on a Tinkers' tool, station or melter through a hook that is verified per Tinkers' version.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Resonant Return | `tc_resonant_return` | After a thrown tool returns to you, your next throw within X carries +X damage on its first hit. Cooldown X. |

- **Requires:** Tinkers' Construct; `enableTConstructPowers`, and the verified Tinkers' hooks `WORKSHOP`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Acts on a Tinkers' tool, station or melter through a hook that is verified per Tinkers' version.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Workshop Aegis | `tc_workshop_aegis` | Completing an attributed cast grants X damage reduction for X while you stay in the workshop. Cooldown X. |
| Heart of the Foundry | `tc_foundry_heart` | X melting operations from your own insertions prepare +X melting and cooling progress for X. Cooldown X. |
| Many Hands, One Forge | `tc_many_hands` | You and an ally both working the same focused workshop within X grant every contributor +X paid repair restoration for X. Cooldown X. |

### Immersive Smithing

- **Requires:** Immersive Smithing; `enableImmersivePowers`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Changes a crafting performance at an Immersive station. Vanilla crafting has no performance to change.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Quenching Breath | `ims_quenching_breath` | Quench a piece Fine or better on both aspects to open a 60 second window in which your next Faulty quench holds together. Cooldown 180 seconds. Requires Immersive Smithing. |

### Immersive Tanning

- **Requires:** Immersive Tanning; `enableImmersivePowers`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Changes a crafting performance at an Immersive station. Vanilla crafting has no performance to change.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Tanner's Rhythm | `imt_tanners_rhythm` | Stitch a Masterwork to open a 120 second window: fleshing gets 25% more time and the next hide you flesh scores 10 higher. Cooldown 240 seconds. Requires Immersive Tanning 1.1.0. |

### Immersive Enchanting

- **Requires:** Immersive Enchanting; `enableImmersivePowers`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Changes a crafting performance at an Immersive station. Vanilla crafting has no performance to change.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Runebinder's Focus | `ime_runebinders_focus` | Bind a Perfect ritual to open a 90 second window in which your next ritual is 20% less complex. Cooldown 300 seconds. Requires Immersive Enchanting. |

### Immersive Jewelry

- **Requires:** Immersive Jewelry; `enableImmersivePowers`
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Changes a crafting performance at an Immersive station. Vanilla crafting has no performance to change.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Lapidary Trance | `imj_lapidary_trance` | Cut a Flawless stone to open a 90 second window in which your next setting gains 10 hundredths of quality. Cooldown 180 seconds. Requires Immersive Jewelry. |

### Simply Swords

- **Requires:** Simply Swords; the exact supported build, the hook each feature uses, and a value above 0 in the config
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Uses native hooks that are verified against one exact build of the mod.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Awakened Arsenal | `ss_awakened_arsenal` | Land a direct hit, complete an unlocked awakening-dependent ability, then land another direct hit with the same Simply Swords weapon within 12 seconds to gain Guard 4 and 15% knockback resistance for 6 seconds. Cooldown: 60 seconds. |
| Mark of the Draw | `ss_mark_of_the_draw` | The first charged direct Simply Swords hit after 8 seconds without outgoing combat damage grants Guard 2 for 3 seconds. Cooldown: 12 seconds. |
| Resonant Breath | `ss_resonant_breath` | A successful native gem effect arms one subsequent manual Simply Swords ability within 8 seconds to grant Guard 2 for 3 seconds on completion. Cooldown: 15 seconds. |
| Returning Steel | `ss_returning_steel` | A successful native owner return arms the next direct hit within 5 seconds to apply 10% Slowness for 2 seconds, respecting immunity. Cooldown: 12 seconds. |
| Seal of Gemguard | `ss_seal_of_gemguard` | A successful native gem effect after actual hostile damage within 4 seconds grants Guard 3 for 4 seconds. Cooldown: 25 seconds. |
| Seal of the Interval | `ss_seal_of_the_interval` | After a completed paid native Simply Swords ability, a charged direct hit within 6 seconds grants 15% movement speed for 3 seconds. Cooldown: 20 seconds. |

### Simply More

- **Requires:** Simply More; the exact supported build, the hook each feature uses, and a value above 0 in the config
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Uses native hooks that are verified against one exact build of the mod.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Broken Guard | `sm_broken_guard` | A confirmed native grandsword shield disable grants Guard 2 for 4 seconds. Cooldown: 15 seconds. |
| The Changing Arsenal | `sm_changing_arsenal` | Land direct hits in three distinct available Mimicry forms within 20 seconds to gain Guard 4 and 15% movement speed for 6 seconds. Only verified native replacements preserve the sequence. Cooldown: 60 seconds across the family. |
| First Pass | `sm_first_pass` | A landed mounted lance charge after 6 blocks of forward travel grants your authorized living mount 15% movement speed for 3 seconds. Cooldown: 15 seconds. Clears on dismount. |
| Hold the Breach | `sm_hold_the_breach` | A confirmed native grandsword shield disable grants Guard 2 for 4 seconds to you and up to two living allied players within 4 blocks. Cooldown: 30 seconds. |
| Measured Reach | `sm_measured_reach` | Two separate direct greatspear or quarterstaff hits in the outer quarter of legal attack reach within 6 seconds grant 15% knockback resistance for 3 seconds. Cooldown: 12 seconds. |
| The Reversal | `sm_reversal` | Survive hostile melee damage, then counter that attacker with a Simply More backhand blade or deer horns within 3 seconds to gain Guard 3 for 4 seconds. Cooldown: 25 seconds. |

### T.O Magic 'n Extras

- **Requires:** T.O Magic 'n Extras; the exact supported build, the hook each feature uses, and a value above 0 in the config
- **Otherwise:** not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or slot carried over from Forge is kept and suspended.
- **Why:** Uses native hooks that are verified against one exact build of the mod.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| Artificer’s Accord | `tom_artificers_accord` | Complete a manual native armor activation that spends Plasma Fuel and produces thrust or an owned projectile, then a normal paid Aqua cast within 6 seconds, to gain Guard 3 for 5 seconds. Cooldown: 30 seconds. |
| Companion’s Wake | `tom_companions_wake` | One newly summoned, verified owned ally from a paid manual T.O. cast gains 15% knockback resistance for 6 seconds. Cooldown: 15 seconds. |
| Confluence | `tom_confluence` | Complete Aqua, another school, then a third distinct paid spell within 15 seconds. The next eligible offensive Aqua cast within 8 seconds gains 10% primary damage, capped at 4 added health points across all targets and pulses. Cooldown: 60 seconds. |
| Sheltering Current | `tom_sheltering_current` | Complete a paid manual Aqua cast within 4 seconds after hostile damage lands to gain Guard 2 for 4 seconds. Cooldown: 15 seconds. |
| Stillwater | `tom_stillwater` | Complete paid manual casts of two distinct Aqua spell IDs within 10 seconds to gain Guard 3 and 10% movement speed for 4 seconds. Cooldown: 25 seconds. |
| Undertow | `tom_undertow` | The first eligible Aqua hit marks one target for 5 seconds. A subsequent direct melee hit applies 10% Slowness for 2 seconds, respecting immunity. Cooldown: 12 seconds. |

### Tide

- **Requires:** Tide; the exact supported build, the hook each feature uses, and a value above 0 in the config
- **Otherwise:** unavailable and hidden; a rank or slot a player already had is kept and suspended.
- **Why:** Uses native hooks that are verified against one exact build of the mod.

| Feature | Id | Effect |
| :--- | :--- | :--- |
| The Angler’s Almanac | `tide_anglers_almanac` | Catch three distinct species within 5 minutes to enable expanded known-fish comparisons in Runic field notes for 60 seconds. Cooldown: X seconds. Requires a native fishing journal or Fish Finder. |
| Between Ember and Star | `tide_between_ember_and_star` | Catch fish in two distinct native mediums within 10 minutes to prepare two legal casts with 20% faster preparation and +0.02 normal success-window width. Charges last 120 seconds. Cooldown: X seconds. Requires Tide’s native minigame. |
| A Favor from the Deep | `tide_favor_from_the_deep` | Catch five distinct species within 10 minutes to prepare one cast with ×1.10 species weight for a known fish selected in Runic field notes, if natively eligible. Fish-versus-treasure odds are unchanged. Charge lasts 120 seconds; cooldown: X seconds. |
| Keeper of the Banks | `tide_keeper_of_the_banks` | Catch three distinct Tide fish species across two habitat families within 5 minutes to prepare one X% bait-preservation roll and one X% faster cast. Charges last X seconds; X-second cooldown. Shares the 25% bait and preparation caps. Sequences and charges clear on unequip, death, travel or logout; cooldowns remain. |
| The Stillwater Oath | `tide_stillwater_oath` | A successful Tide fish catch prepares your next cast X% faster. One charge lasts X seconds, with a X-second cooldown. Shares the 25% preparation cap and 6-tick minimum. Charges clear on unequip, death, travel or logout; cooldowns remain. |
| Unbroken Thread | `tide_unbroken_thread` | Two successful Tide fish catches prepare your next successful fish retrieval with a X% chance to spare one wear point. One charge lasts X seconds; X-second cooldown. Shares the 35% wear cap. Sequences and charges clear on unequip, death, travel or logout; cooldowns remain. |

### Iron's Spells 'n Spellbooks, with a standalone behaviour

- **Requires:** Iron's Spells 'n Spellbooks
- **Otherwise:** switches to the standalone behaviour in the last column. The two never run together.
- **Why:** Iron's teleports cost half the mana; without Iron's, a second ender pearl thrown in quick succession is returned.

| Feature | Id | With the integration | Without it |
| :--- | :--- | :--- | :--- |
| Folded Space | `folded_space` | For 3s after a teleport, your next teleport spell costs half mana. | For 3s after a teleport, the next ender pearl you throw is returned to you. |

### No dependency

These 24 powers use vanilla and Runic Skills mechanics only and are never affected by the mod list:

Trueshot, Ricochet Primer, Volley Memory, Gravity Well, Arcanist's Barrage, Unbroken Focus, Tidal Draw, Harmonic Resonance, Siphon Bond, Pack Tactics, Fallen Echo, Soul Tether, Lingering Binding, The Conductor, Phase Recoil, Vanishing Trail, Clean Exit, Blink Strike, Staff Strike, Spell Parry, Imbued Rhythm, Shared Flame, Shield Break Counter, Empowered Dispel.

## Titles

A title needs the entities, items, blocks, statistics, advancements and dimensions its conditions name. While one of them does not exist, the title is hidden and cannot be earned. A title that was already earned is kept. These 17 built-in titles name content from other mods; all others need nothing:

| Title | Id | Needs |
| :--- | :--- | :--- |
| Fire Dragon Slayer | `fire_dragon_slayer` | `iceandfire:fire_dragon` |
| Ice Dragon Slayer | `ice_dragon_slayer` | `iceandfire:ice_dragon` |
| Lightning Dragon Slayer | `lightning_dragon_slayer` | `iceandfire:lightning_dragon` |
| Abyssal Champion | `abyssal_champion` | `cataclysm:the_leviathan` |
| Ancient Slayer | `ancient_slayer` | `cataclysm:netherite_monstrosity` |
| Gorgon Slayer | `gorgon_slayer` | `iceandfire:gorgon` |
| Hydra Slayer | `hydra_slayer` | `iceandfire:hydra` |
| Serpent Slayer | `serpent_slayer` | `iceandfire:sea_serpent` |
| Infernal Lord | `infernal_lord` | `cataclysm:ignis` |
| Void Warden | `void_warden` | `cataclysm:ender_guardian` |
| Lich Bane | `lich_bane` | `bosses_of_mass_destruction:lich` |
| Obelisk Breaker | `obelisk_breaker` | `bosses_of_mass_destruction:obsidilith` |
| Ironbane | `ironbane` | `mowziesmobs:ferrous_wroughtnaut` |
| Master Smith | `master_smith` | `immersive_smithing:master_smith` |
| Master Tanner | `master_tanner` | `immersive_tanning:master_tanner` |
| Master Jeweler | `master_jeweler` | `immersive_jewelry:masterwork` |
| Runebinder | `runebinder` | `immersive_enchanting:perfect_binding` |

<!-- FEATURE-MATRIX:END -->

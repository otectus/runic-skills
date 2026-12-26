# Moving a Forge 1.20.1 Runic Skills world to NeoForge 1.21.1

For server operators and pack authors taking a world played with Runic Skills on Forge 1.20.1 (2.5.3
or earlier) to the NeoForge 1.21.1 edition. The edition reads Forge-era saves; nothing has to be
exported or converted by hand. What it cannot carry is listed in §3.

## 1. Before you start

1. **Back up the whole world folder** and `config/RunicSkills/`. The conversion below is one-way: the
   first NeoForge save rewrites each player record in the 1.21.1 layout.
2. Move the rest of the pack to Minecraft 1.21.1 and NeoForge first. Runic Skills declares
   NeoForge `[21.1.265,21.2)`. Each optional integration has its own verified build; see
   [`compat/neoforge-1.21.1.json`](../compat/neoforge-1.21.1.json) or the table in the README.
3. Install `runicskills-2.5.3-neoforge-1.21.1.jar` on the server and on every client. The network
   protocol is `23`, paired with the early `runicskills:stack_wire` configuration handshake; a client
   with another version, a mismatched stack-count provider, or without Runic Skills is refused while
   it connects, with NeoForge's channel-mismatch screen.

## 2. What happens on the first start

* Minecraft converts the world's vanilla data as for any 1.20.1 → 1.21.1 upgrade (`--forceUpgrade`
  is optional; chunks and player records are converted as they load either way).
* **Player progression is imported the first time each player record loads.** On Forge it lived in
  `ForgeCaps["runicskills:skills"]`; NeoForge reads neither `ForgeCaps` nor `ForgeData`, and
  Minecraft's fixer leaves both in place, so Runic Skills reads them itself (`LegacyForgeImport`):
  skills, perk ranks, passives, Powers and loadouts, titles, cooldown debt and any retained unknown
  keys, through the same reader and sanitiser a NeoForge save uses. Runic's own flags and records in
  `ForgeData` (Pack Mule recovery, attribute-migration marker, Catch of the Day, Many Waters session)
  move to `NeoForgeData`. Other mods' `ForgeData` keys are left for those mods.
  The server log records each import:
  `Imported Forge 1.20.1 Runic Skills data for <player>: progression=true, keys=[…]`, and the player's
  persistent data carries a `runicskills:forge_import` marker saying what was imported.
* A NeoForge record always wins. A player who already has NeoForge-era data is never overwritten by a
  leftover Forge compound, and a repeated load imports nothing.
* **Attribute bonuses** are re-derived. The Forge line identified modifiers by UUID; 1.21.1 converts
  those to `minecraft:<uuid>` ids, which the attribute migration (marker version 3) removes once.
  Every current bonus is re-applied within a second.
* **Pack Mule stacks above 99** in player inventories keep their counts: the Forge save wrote them as
  an integer `Count`, and Runic's inventory loader restores them after vanilla's parser (which stops
  at 99). Recovery records a Forge save held are converted through Minecraft's item fixer when they
  are replayed. A record claiming a count no representation can carry is copied to
  `debug/runicskills-stack-recovery/` before anything is discarded.

The first start also logs `Missing data pack mod:<id>` for each Forge-era data pack name saved in
`level.dat`, and `version differences that were not resolved` for mods the world was saved with that
are not installed. Both are expected: NeoForge enables the installed mods' data under its own pack
names.

After the first start, `/skills integrations report` (operator) writes
`debug/runicskills-integration-status.json`: every integration's state on this install and every
mixin's decision, so you can confirm the pack's integrations are `supported` before players join.

## 3. What does not carry over

* **Integrations this edition omits** — Tinkers' Construct and its add-ons, the Immersive series,
  T.O. Magic 'n Extras, Jewelcraft, MoreVanillaArmor, Saints Dragons, Stalwart Dungeons, Jet and Elia's
  Armors, the Epic Knights Japanese Armory and Ice and Fire add-ons, and the Spartan Weaponry add-ons.
  Their perk ranks, Powers and saved state are **kept, dormant**: they cost no budget, cannot be used
  and are written back unchanged, so nothing is lost if a future edition supports the mod again. The
  skill screen labels them as omitted from this edition.
* **Renamed mods.** Lock entries and configuration that name another mod's items by id only match
  that mod's 1.21.1 ids. Notably Spartan Weaponry's community port uses the namespace
  `spartan_weaponry_unofficial`, and Apothic Attributes' id is `apothic_attributes` (it was
  `attributeslib`). An entry naming an id that no longer exists does nothing and is left in place;
  automatic gates rebuild themselves from the installed registries.
* **Titan's Grip with Spartan's two-handed weapons.** The Spartan port has no two-handed trait;
  Titan's Grip works through Better Combat (`2.4.0`) and Epic Fight (`21.18.0`).

## 4. Configuration

The files stay in `config/RunicSkills/` with the same JSON5 format and field names, so an existing
configuration is read as it is. Fields that belong to omitted integrations are kept and ignored. Two
defaults differ, which only matters for a configuration written fresh:

* `trophyHunterBossNamespaces` names Bosses of Mass Destruction by its real namespace
  (`bosses_of_mass_destruction`; the Forge default's `bossesofmass` never matched) and no longer lists
  the omitted Saints Dragons.
* The default lock list no longer carries Stalwart Dungeons items.

Treasure Hunter entries written with a 1.20.1 NBT suffix (`item{…}`) are converted with Minecraft's
item fixer when the configuration loads, exactly as the same item would be in a saved chest.

## 5. Datapacks and scripts

* Runic Skills' own datapack folders (`data/<namespace>/runicskills/…`: gate rules, recycling rules,
  craft-reward and `tconstruct_rules` policies, perk groups, feature requirements, skill visuals, Power overrides) keep their
  paths and schemas. Vanilla's 1.21 folder renames apply to anything vanilla-shaped in the same pack:
  `tags/items` → `tags/item`, `tags/blocks` → `tags/block`, `structures` → `structure`,
  `recipes` → `recipe`, `loot_tables` → `loot_table`.
* KubeJS 2101 (1.21.1): the `RunicSkillsEvents` group and its events keep their names. Reload server
  scripts with `/kubejs reload server-scripts` (KubeJS 6's `server_scripts` spelling is gone). The
  Tinkers operation events stay registered so existing scripts load, but nothing posts them on this
  edition.

## 6. Rolling back

Restore the backup from §1. A world saved by the NeoForge edition cannot be opened by the Forge line:
Minecraft does not downgrade worlds, and the player records are in the 1.21.1 layout.

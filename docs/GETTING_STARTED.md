# Getting Started with Runic Skills

Runic Skills adds a server-authoritative RPG progression layer to Minecraft with **10 skills**, **41 permanent passive attributes**, **up to 549 toggleable perks** (scaled to your installed mods), **115 equippable Powers** across three tiers, **83 earnable titles**, and **automatic progression gates** for gear, workstations, and spells.

> [!NOTE]
> Every level, passive point, perk toggle, Power slot, and item lock is validated and stored on the server. When you join a multiplayer server or open a LAN world, the server automatically syncs its skill caps, perk costs, lock rules, and Power limits to your client.

---

## Requirements & Supported Platforms

| Platform / Target | Mod Version | Minecraft | Loader Version | Java | Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **1.20.1 Forge** (Primary) | `2.4.9` | `1.20.1` | Forge `[47,)` (built on `47.4.23`) | Java 17 | Full feature set (549 perks, 41 passives, 115 Powers, redesigned Powers UI, unified stack coexistence & Numismatic/Bigger Stacks/Mega Stacks/ASI delegation, Tinker Station layout/JEI exclusion, `2.4.9` spell/enchant/convergence & quest fixes) |
| **1.21.1 NeoForge** (Companion Port) | `2.4.9` | `1.21.1` | NeoForge `21.1.265`+ | Java 21 | Core + ported integrations (`549` perks, `41` passives, `115` Powers, ParCool `4.0.2.0`, redesigned Powers UI, full `2.4.9` parity including unified stack coexistence, Numismatic/Upstack/Bigger Stacks/Bigstacks/Stackcraft/ASI/SST support, FTB/Ars/Apotheosis/Convergence parity; see [Compatibility & Ports](COMPATIBILITY.md)) |

### Optional & Supporting Mods

Runic Skills requires only Forge/NeoForge and vanilla Minecraft to run (`314` unconditional perk registrations — `282` core + `32` four-mod Simply Swords / Simply More / T.O. / Tide unconditional entries — plus `235` conditional perks = `549` total, alongside `21` core passives out of `41` total). Installing any supported companion mod expands the perk, passive, Power, and gate catalogue automatically:

| Mod | Side | Role |
| :--- | :--- | :--- |
| **YetAnotherConfigLib (YACL)** (`3.5.0+`) | Client (optional) | Powers the in-game transactional config editor; server configs still work cleanly from `.json5` files without it |
| **Just Enough Items (JEI)** | Client (optional) | Displays item lock status and supports inventory tab integration |
| **Curios API** | Both (optional) | Enforces locks on Curios slots (rings, amulets, spellbooks, jewelry) and supports curio perks |
| **KubeJS** (`2001.6.5+` / `2101.7.2`) | Both (optional) | Custom JS events, item lock registration, and progression scripting (see [KubeJS Integration](KUBEJS.md)) |
| **FTB Quests** | Both (optional) | Adds 6 Runic Skills quest task types (skill level, global level, perk rank, passive level, title unlocked/selected; linear unlock gating & completion refresh in `2.4.9+`) |
| **Content & Magic Mods** | Both (optional) | Iron's Spells 'n Spellbooks, Ars Nouveau, Apotheosis & Apothic Attributes, ParCool 4.x, Tinkers' Construct + 6 add-ons, Immersive Smithing/Tanning/Jewelry/Enchanting/Apotheosis, Simply Swords/More, Tide, T.O. Magic 'n Extras, and more (see [Mod Integrations](INTEGRATIONS.md)) |

---

## Controls & Interface

Runic Skills adds a tab to your vanilla Inventory screen (shown with the `Leveling Book` icon, `runicskills:leveling_book` — a menu-only tab icon with no crafting recipe or world placement) alongside dedicated keybinds and modifier shortcuts:

| Control | Default Binding | What It Does |
| :--- | :--- | :--- |
| **Open Skills** (`key.runicskills.open_skills`) | `Y` | Opens the Skills, Passives, Perks, and Titles screen |
| **Open Powers Panel** (`key.runicskills.open_powers`) | *Unbound* (also open via the **Runic Powers** icon button in the top-right of the Skills screen `Y`) | Opens the equippable Powers panel (`PowersScreen` — redesigned in `2.4.7` with a texture-backed `PowersIconButton` and vanilla-styled atlas UI) |
| **Inventory Tab Strip** | Click `Leveling Book` tab; **Shift-drag** or **Shift-right-click** | Switch to Skills; Shift-drag or Shift-right-click repositions the tab strip along the inventory edge |
| **Bulk Level Passives** | **Shift-click** / **Ctrl-click** / **Alt-click** | Buys **+5** / **+10** / **maximum affordable** tiers on a Passive (if your skill level meets those tiers) |
| **Inspect Item Gates** | **Hold `Shift`** over any item tooltip | Expands per-action requirements (`Use`, `Attack`, `Equip`, `Craft`, `Take`, `Mine`) and shows which config or datapack rule applied them |

---

## Your First 10 Minutes

![Runic Skills main panel listing all ten core Aptitudes with spendable level and XP bar](/screenshots/docs/runic-skills/aptitudes-overview-panel.webp "Track and upgrade all ten core Aptitudes using vanilla XP right inside your inventory tab.")

1. **Gather early vanilla XP.**
   Skill levels are purchased directly using your vanilla experience bar—smelt ore, mine coal/quartz, breed animals, or defeat basic mobs. Every skill begins at level `1`, and your first 4 levels (`1 -> 2 -> 3 -> 4 -> 5`) start at the cheapest vanilla point cost.

2. **Open the Skills screen (`Y`) and level your first skill.**
   Choose a skill matching how you want to start (for example, `Building` for faster mining and stronger tools, `Strength` or `Endurance` for combat/armor, or `Magic` if you play with spell mods). Clicking the level-up button spends vanilla XP points and increments your skill rank.

3. **Invest in Passives as you pass tier thresholds.**
   Passives unlock permanent attribute tiers at set skill levels (typically starting at level `2`, `4`, `5`, or `8`, depending on the passive). Watch for Passive level buttons lighting up around level `5` and `8`, and use **Shift-click** later on to buy multiple unlocked tiers at once.

4. **Check equipment tooltips before crafting higher-tier gear.**
   Hold **`Shift`** while hovering over iron, diamond, modded weapons, spellbooks, or workstations to see exact `Use`, `Attack`, `Equip`, `Craft`, `Take`, or `Mine` requirements. Remember that by default, **you can still craft, store, and pick up higher-tier items**—gates stop you from swinging, equipping, or operating gated gear and workstations until you qualify.

5. **Toggle your first Perks (`~lvl 4–12`).**
   Unlike Passives, **Perks cost no extra XP** once you reach their required skill level: click any unlocked Perk to toggle it on or off. Watch out if your modpack enables a server perk budget (`maxActivePerks` or `perksPerGlobalLevel`), in which case only a limited number of Perks can stay active simultaneously.

6. **Pick a Title and unlock your first Power (`lvl 13+`).**
   Open the Titles view inside the Skills screen (`Y`) to swap away from `Rookie` once you hit level 16 milestones or defeat bosses. Once your primary skill reaches **level `13`** (40% of the default cap `32`) and you play with an eligible Power domain (such as Iron's Spells, Tinkers' Construct, Immersive crafting, Simply Swords, Tide, or cross-cutting combat/utility Powers), click the **Runic Powers icon button** (`PowersIconButton`, top-right of the Skills overview screen `Y`) — or bind `key.runicskills.open_powers` — to open Runic Powers and equip your first **Tier 1 Mark** (operators can also inspect/equip Powers via `/powers view|list|equip|unequip`).

---

## Next Steps

- [Skills, Perks & Passives](SKILLS_AND_PROGRESSION.md) — Complete breakdown of all 10 skills, XP cost formula, global caps, all 41 passives, and notable perks.
- [Powers & Titles](POWERS_AND_TITLES.md) — Power Point budgets, Marks/Seals/Crowns across every domain, implementation status, and all 83 titles.
- [Equipment & Progression Gates](EQUIPMENT_GATES.md) — How action-scoped locks, tooltips, and Universal Automatic Gates decide what you can use.
- [Mod Integrations](INTEGRATIONS.md) — Deep guide to Tinkers' Construct, Immersive craft stations, Iron's Spells, Ars Nouveau, Apotheosis, ParCool 4.x, and more.
- [FAQ & Troubleshooting](FAQ.md) — Answers to common leveling, Pack Mule, lock, and modpack questions.

# Runic Skills Documentation

Welcome to the official documentation for **Runic Skills** (`1.20.1 Forge 2.5.3` and companion `1.21.1 NeoForge 2.5.3`).

## For players

| Guide | Description |
| :--- | :--- |
| [Getting Started](GETTING_STARTED.md) | Plain-English overview, requirements, keybinds, inventory tab controls, and a first-10-minutes walkthrough. |
| [Skills, Perks & Passives](SKILLS_AND_PROGRESSION.md) | All 10 skills, rank titles, vanilla XP cost scaling, all 41 passives, Pack Mule stacking, and signature perks. |
| [Powers & Titles](POWERS_AND_TITLES.md) | The 115 tiered Powers (Marks, Seals, Crowns), Power Point budgets, implementation status, and up to 84 titles (`79` unconditional + `5` conditional Immersive on 1.20.1). |
| [Equipment & Progression Gates](EQUIPMENT_GATES.md) | How action-scoped locks, tooltips, layer precedence, and Universal Automatic Gates control items, blocks, and spells. |
| [Mod Integrations](INTEGRATIONS.md) | Gameplay synergies across Tinkers' Construct, Immersive suite, Iron's Spells, Ars Nouveau, Apotheosis, ParCool `3.4.3.3` & `4.0.2.0`, Epic Fight, and more. |
| [FAQ & Troubleshooting](FAQ.md) | Common leveling, Pack Mule, lock, Mantle/Tinkers compatibility, and 1.21.1 migration answers with bug-report steps. |

## For server owners and pack makers

| Guide | Description |
| :--- | :--- |
| [Commands](COMMANDS.md) | Complete reference for all 9 root commands, `/runicskills` aliases, nested subcommands, arguments, and permissions. |
| [Configuration](CONFIGURATION.md) | File paths in `config/RunicSkills/`, server sync, reload timing, and every progression, gate, client, and integration key. |
| [Compatibility & Ports](COMPATIBILITY.md) | Loader/version matrix, companion version pins (Mantle, Immersive 1.1.0), and 1.21.1 NeoForge port & world migration notes. |
| [Feature Availability](FEATURE_AVAILABILITY.md) | What every perk, passive, Power and title needs, what it does without that mod, what happens to existing worlds, and how a datapack adds requirements. |
| [Pack Authors & Datapacks](PACK_AUTHORS.md) | Copy-pasteable JSON schemas for typed gates, Tinkers rules, recycling, visuals, tags, FTB Quests tasks, and lock freezing. |
| [Powers UI Sprites](POWERS_UI_SPRITES.md) | Texture atlas coordinates, nine-slice borders, and state regions for `powers_button.png` and `powers_menu.png`. |
| [Java API & Forge Events](API_EVENTS.md) | Event bus reference (`SkillLevelUpEvent`, `PerkToggleEvent`, `TitleEarnedEvent`) and safe progression hooks for addon authors. |
| [KubeJS Integration](KUBEJS.md) | KubeJS `RunicSkillsEvents` progression & Tinkers' station scripting examples, advancement helpers, and safe reload commands. |

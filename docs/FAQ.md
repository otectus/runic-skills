# FAQ & Troubleshooting

Common player, server-admin, and modpack questions—along with exact commands to diagnose issues quickly.

---

## Progression, XP & Perks

### How do I actually level up a skill?
Open the **Skills** menu (`Y` by default, or click the Leveling Book tab in your Inventory) and click the level-up button on a skill. Leveling consumes **vanilla experience points** directly from your XP bar.

### Why can't I keep leveling all 10 skills to 32?
By default, individual skills cap at **`32`** (`skillMaxLevel`), while your **total combined level** across all 10 skills defaults to **`256`** (`playersMaxGlobalLevel` in `"custom"` mode). Maxing every skill to `32` requires `320`, so `256` intentionally encourages choosing a build. If your server wants every skill maxable, set `globalLevelCapMode = "sum_of_skill_caps"` in [`runicskills.common.json5`](CONFIGURATION.md) or run `/globallimit 320`.

### Why do some skills show fewer perks or passives than the full list?
A feature is only offered where it works. Of the **549 perks**, **41 passives** and **115 Powers**, a server without any other mod offers `299` perks, `21` passives and `25` Powers. The rest appear when their mod is installed (such as Iron's Spells, Ars Nouveau, Apotheosis, Tinkers' Construct, the Immersive mods or ParCool). Nine features change with the mod: they work with it when it is there and do something of their own when it is not. The tooltip describes the one you have. [Feature Availability](FEATURE_AVAILABILITY.md) lists what each one needs, and `/skills integrations features <id>` tells you the reason on your server. Additionally:
- Perks that are disabled by a required sub-toggle (for example, `Scholar` when `enableScholarEnchantmentHiding = false`, or `Pack Mule` when `enablePackMule = false`) stay disabled rather than letting you waste a slot on a no-op.
- On ParCool `3.4.3.3`, `parcool_castaway` and `parcool_fast_run_speed` stay dormant (preserving saved ranks for `4 <-> 3` migrations), and whenever ParCool uses Hunger, None/Infinite, or Epic Fight stamina, `parcool_max_stamina` and `parcool_stamina_recovery` have no effect and say so in their tooltip.
- If a pack sets `hideDisabledPerks = true` or `hideDisabledPowers = true`, disabled entries are hidden from menus entirely.

### I removed a mod. What happened to the perks and Powers that used it?
They are suspended, and a chat message named them. Your ranks, passive levels and Power choices are kept, and they return when the mod is back. A suspended perk uses no perk budget and a suspended Power uses no slot or Power Points, so you can pick something else meanwhile. Nothing is refunded, because perks and Powers cost nothing while they are suspended. See [Existing worlds](FEATURE_AVAILABILITY.md#existing-worlds).

### Why can't I enable another Perk? (Over perk budget or swap cooldown)
- **Perk budget:** If your server sets `maxActivePerks > 0` or `perksPerGlobalLevel > 0`, and a config reload or skill-level adjustment leaves you with more active perks than your current cap allows, Runic Skills freezes **new** perk activations without wiping your saved progress. Disable extra perks or run `/respec` (available to all players at permission `0`, or `/respec <player>` for operators) until you are back within budget. *(Note: ParCool perks do not count toward this cap by default unless `parcoolPerksCountTowardBudget = true`.)*
- **Perk swap cooldown (`perkSwapCooldownTicks`):** When a server configures a swap cooldown, unspent (rank `0`) perks dim during the timer and tooltips + the Skills detail footer display the live remaining countdown. Already active perks remain undimmed so you can still upgrade (`1 -> 2+`) or disable (`>= 1 -> 0`) them immediately. Budget-exempt ParCool perks still obey swap cooldowns and datapack `perk_groups`.

---

## Powers & Titles

### How do I open the Powers Panel?
Click the **Runic Powers** icon button (`PowersIconButton`, top-right of the **Skills** overview screen `Y`, redesigned in `2.4.7+` on 1.20.1 Forge and `2.4.8` on 1.21.1 NeoForge) or bind `Open Powers Panel` (`key.runicskills.open_powers`) in **Options -> Controls -> Key Binds -> Runic Skills** (unbound by default). You can also inspect or manage Powers with admin permissions using `/powers list`, `/powers view`, `/powers equip`, and `/powers unequip`.

### Why is a Seal or Crown still locked when I have the governing skill level?
By default:
1. **Seals** (Tier 2) require **`65%` of skill cap** (`Lvl 21` at cap `32`), **`30%` Intelligence** (`Lvl 10` at cap `32`), and **a Mark of the same school or category already equipped**.
2. **Crowns** (Tier 3) require **`90%` of skill cap** (`Lvl 29`), **`70%` of the global cap** (`180` combined levels at `256`), and **a Seal of the same school or category already equipped**.
3. If `powerEnforcePointBudget = true`, you also need unspent **Power Points** (`1` per Mark, `2` per Seal, `3` per Crown, scaling up to `14` PP total at max global level).

### Are any Powers unimplemented or broken stubs?
No. **0 Powers are `INERT`.** `105` Powers execute their full design (`FULL`), and `10` Iron's Spells Powers are documented as `APPROXIMATE` (using clean substitute triggers where Iron's Spells `3.16.3` has no public API for that specific hook—see [Powers & Titles](POWERS_AND_TITLES.md#implementation-status-contentstatusindex)).

### Why isn't my Title showing in chat?
Check two things:
1. Make sure you didn't select `Titleless`, which intentionally suppresses the prefix.
2. Confirm `displayTitlesAsPrefix = true` in `runicskills.common.json5`.

---

## Pack Mule & Inventory Safety

### Do extended Pack Mule stacks break chests, Numismatic Overhaul, Bigger Stacks, or other stack mods?
No. Pack Mule only expands stacks (`128 / 192 / 256` across ranks I/II/III) for ordinary natural-64 non-damageable, non-container items in the player's own inventory (`packMuleExclusions` lets servers exclude additional IDs or tags, and the four exact Numismatic Overhaul currency IDs are always excluded). Moving an oversized stack into a vanilla chest or restricted container splits/preserves items cleanly.
- On **Forge `1.20.1`**, Runic writes 32-bit integer `Count` NBT when `RUNIC` owns stack counts, and cleanly delegates (`EXTERNAL_DELEGATED`) to **Numismatic Overhaul `2.0.0`–`2.0.2`**, **Bigger Stacks `2026.06.17`**, **Mega Stacks `1.0.0`**, and **AllStacksInfinite `14.3.0.11`** so startup mixins never collide.
- On **NeoForge `1.21.1`**, Runic writes counts `>99` via slot-entry `runicskills:count` sidecars, coexists under `RUNIC` with **Numismatic Overhaul `2.0.0`/`2.0.1`/`4.0.0`** and **Upstack `1.0.1`**, and cleanly delegates (`EXTERNAL_DELEGATED`) to **Bigger Stacks `1.21.1-1.0.2`**, **AllStacksInfinite `14.1.0.11`**, **Bigstacks `2.0.0`**, **Stackcraft `0.6.0`**, and **Stack Size Tweaks `0.3.4+1.21`** while keeping legacy `runicskills:count` sidecars readable across transitions.
- When Pack Mule is deferred, your learned rank is preserved and exempt from perk budgets. Inspect the active provider with `/skills locks representation` and see [Compatibility & Ports](COMPATIBILITY.md#stack-representation-pack-mule-compatibility-251).

### My inventory shows "Retained cargo" or unresolved recovery items after a config or mod change. What should I do?
Run `/skills packmule status` to see your learned vs effective rank, active provider, and any pending recovery or unresolved entries. Make empty inventory space and run **`/skills packmule normalize`** to split oversized stacks back within your legal cap, or **`/skills packmule retry`** to re-deliver unresolved recovery records without losing items. Overflow beyond the `4096`-entry unresolved NBT cap is exported atomically to `debug/runicskills-stack-recovery/`.

---

## Equipment Locks, Enchantments & Mod Conflicts

### Why can I craft or mine a block, even though an item or workstation is locked?
- By default, **automatic gates unlock `CRAFT`, `PLACE_BLOCK`, and `MINE_BLOCK`**, restricting **operation** (`USE`, `ATTACK`, `EQUIP`, `CAST`, `INTERACT_BLOCK`). You can always move/break a workstation you placed, or pre-craft an upgrade while saving XP.
- If a modded item seems unexpectedly locked (or unlocked), crouch/hold **`Shift`** on the tooltip or run `/skills locks explain <modid:item>` (or `/skills locks inspect block` while looking at a workstation) to inspect the exact winning rule and source layer.

### Why do enchantment names show *"requires Scholar"* on tooltips?
The pack enabled `enableScholarEnchantmentHiding = true`. Level **Intelligence** and toggle on the **Scholar** perk to reveal enchantment names cleanly on tooltips.

### The game freezes/hangs on startup with Tinkers' Construct 3.11.2.166 and Tinkers' Jewelry 1.2.0!
Use **Mantle `1.11.113`** instead of `1.11.97`. Older Mantle builds can deadlock during Forge's parallel mod initialization when paired with Tinkers' Jewelry `1.2.0`. See [Compatibility & Ports](COMPATIBILITY.md#companion-mod-compatibility-known-pins-1201-forge-1211-neoforge).

### I can't find `config/runicskills-client.toml` in my `config/` folder!
All five Runic Skills config files live inside the **`config/RunicSkills/`** subfolder (`config/RunicSkills/runicskills-client.toml`, `config/RunicSkills/runicskills.common.json5`, etc.), not directly at `config/`.

### Moving a 1.20.1 Forge world to 1.21.1 NeoForge: will player skills and Pack Mule stacks break?
No—Runic Skills `2.5.3` on 1.21.1 NeoForge runs an automatic one-way **`LegacyForgeImport`** on login/load that translates old `ForgeCaps` skill/perk data, `runicskills:count` Pack Mule stacks above 99 (readable even after switching to a foreign stack provider), and UUID attribute modifiers. Any 1.20.1 mod families omitted on 1.21.1 (such as Tinkers' Construct or the Immersive suite) keep their saved progression dormant (`OMITTED_INTEGRATION`) rather than deleting player data.

---

## Bug Report Checklist

Before opening an issue or asking a pack maker for help, gather:

1. **Minecraft, Loader & Mod versions** (e.g. `1.20.1 Forge 47.4.23, Runic Skills 2.5.3` or `1.21.1 NeoForge 21.1.265, Runic Skills 2.5.3`).
2. **`/skills integrations status`** output (or `/skills integrations validate` / `dump` on 1.20.1; `/skills integrations report` on 1.21.1 NeoForge, which writes `debug/runicskills-integration-status.json`).
3. **Lock/Gate audit output** if reporting an unexpected requirement:
   - `/skills locks explain <namespace:id>` (or `/skills locks inspect block` / `/skills locks inspect spell <id> [level]`)
   - `/skills locks audit` (writes `debug/runicskills-locks.json` without player data)
4. **`logs/latest.log`** (or `debug.log` with `logTaczGunNames` / `logSpellIds` enabled if debugging unknown gun/spell IDs).

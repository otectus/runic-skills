package com.otectus.runicskills.common.capability;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.util.CapabilityBounds;
import com.otectus.runicskills.common.model.Skills;
import com.otectus.runicskills.common.equipment.RequirementDecision;
import com.otectus.runicskills.common.util.LockCheck;
import com.otectus.runicskills.integration.lock.GateTarget;
import com.otectus.runicskills.integration.lock.LockAction;
import com.otectus.runicskills.integration.lock.LockProviderRegistry;
import com.otectus.runicskills.handler.HandlerSkill;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.network.packet.client.SkillOverlayCP;
import com.otectus.runicskills.registry.*;
import com.otectus.runicskills.registry.powers.Power;
import com.otectus.runicskills.registry.powers.PowerTier;
import com.otectus.runicskills.registry.skill.Skill;
import com.otectus.runicskills.registry.passive.Passive;
import com.otectus.runicskills.registry.perks.Perk;
import com.otectus.runicskills.registry.title.Title;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.util.INBTSerializable;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

public class SkillCapability implements INBTSerializable<CompoundTag> {
    public static final String COOLDOWN_COUNTER_ATTACK = "counter_attack";
    public static final String COOLDOWN_COUNTER_ATTACK_TIMER = "counter_attack_timer";
    public static final String COOLDOWN_LIMIT_BREAKER = "limit_breaker";
    public static final String COOLDOWN_PERK_SWAP = "perk_swap";

    /**
     * Schema version of the player data this class writes.
     *
     * <p>Version 0 is any save written before this field existed. Migration used to be tag-type
     * sniffing plus three hardcoded legacy key names, with no way to tell an old shape from a new
     * one — so any future change to what a stored number *means* (rank index becoming points
     * spent, say) would have been silently reinterpreted on every existing save, with no hook to
     * correct it (RS-005). Bump this and add a branch in {@link #migrate} whenever the meaning or
     * layout of stored data changes.
     *
     * <p>1 — first versioned schema. Identical in layout to the unversioned form; the bump exists
     * so later migrations have a floor to work from.
     *
     * <p>2 — same layout, but every stored value is now range- and count-checked on the way in by
     * {@link CapabilitySanitizer}. The bump is what makes the repair observable: a save at version
     * 2 has been through the sanitizer at least once, so support can tell "this data was never
     * validated" apart from "this data was validated and is still odd" (RS10-017).
     */
    public static final int DATA_VERSION = 2;

    /** More than every slot of every tier, so a full loadout can be suspended more than once over. */
    private static final int MAX_SUSPENDED_POWERS = 64;

    private static final String KEY_DATA_VERSION = "dataVersion";
    private static final String KEY_ORPHANS = "runicskills:retained";

    /**
     * The Runic-owned compound for integration state (§15.1), schema 1.
     *
     * <p>Additive: absent means empty, so a save written by any earlier version loads unchanged and
     * one written here loads on an earlier version as a retained unknown key rather than as a
     * corrupt field. It holds one thing so far — the Artifice Power cooldown debt — and it holds it
     * as <em>remaining</em> ticks, because the runtime clock restarts at zero with the server and a
     * saved absolute deadline would read as already elapsed after every restart (RS18).
     */
    private static final String KEY_TC_STATE = "runicskills:tc_state";

    /** Schema version of {@link #KEY_TC_STATE}. A future shape change bumps this, not DATA_VERSION. */
    private static final int TC_STATE_VERSION = 1;

    private static final String KEY_TC_VERSION = "version";
    private static final String KEY_TC_COOLDOWNS = "cooldowns";

    /** §11.5: twelve cooldown records per player, and no more, whatever the file says. */
    private static final int MAX_TC_COOLDOWNS = 12;

    /** §15.1: one day of game ticks is the longest debt any of them may carry. */
    private static final int MAX_TC_COOLDOWN_TICKS = 24000;

    /** Upper bound on retained unknown keys, so a pathological save cannot grow player NBT without limit. */
    private static final int MAX_ORPHAN_KEYS = 4096;

    /**
     * Keys that were present on load but that no current registry entry or field claims.
     *
     * <p>Both serialization directions iterate the registry rather than the NBT, so a key whose
     * registry entry is absent was never read and never re-written — the first autosave erased it.
     * Titles are registered from an editable config file, so an operator removing one title
     * destroyed every player's record of having earned it, permanently and silently; the same
     * applied to any addon that was temporarily uninstalled (RS-006). These are replayed verbatim
     * on save so the data survives until whatever owns it comes back.
     */
    private CompoundTag orphanTags = new CompoundTag();

    /**
     * Set by the client during FMLClientSetupEvent to supply the local player's capability.
     * On dedicated servers this stays null and {@link #getLocal()} returns null.
     */
    @Nullable
    public static Supplier<SkillCapability> LOCAL_SUPPLIER = null;

    /**
     * Returns the local (client-side) player's capability, or null on a dedicated server
     * or before the supplier has been registered.
     */
    @Nullable
    public static SkillCapability getLocal() {
        return LOCAL_SUPPLIER != null ? LOCAL_SUPPLIER.get() : null;
    }

    public Map<String, Integer> skillLevel = mapSkills();
    public Map<String, Integer> passiveLevel = mapPassive();
    public Map<String, Integer> perkRank = mapPerks();
    public Map<String, Boolean> unlockTitle = mapTitles();
    public String playerTitle = RegistryTitles.getTitle("titleless").getName();
    public double betterCombatEntityRange = 0.0D;

    public Map<String, Integer> perkCooldowns = new HashMap<>();

    // Powers system (RUNIC_SKILLS_POWERS.md). Marks/Seals/Crown are equipped slots; cooldowns
    // and windows are runtime state keyed by Power id (path only, mod-id implicit). Caps mirror
    // PowerTier.maxEquipped — the SP packet enforces server-side, the lists here are trusted.
    public List<String> equippedMarks = new ArrayList<>();
    public List<String> equippedSeals = new ArrayList<>();
    public String equippedCrown = "";
    /** powerId → absolute server game-time at which the Power becomes available again (ICDs). */
    /**
     * Perks the player selected that cannot run on this server at the moment: their integration is
     * missing, broken or switched off. The rank stays in {@link #perkRank}, so nothing is lost and
     * nothing needs refunding; a suspended perk is simply not active and costs no budget.
     *
     * <p>Stored, rather than derived from availability alone, for the way back. When the
     * integration returns, a perk becomes active again only if the budget and its groups have room.
     * Deriving it would let a player fill the freed slots and then have both sets active.
     * Maintained by {@code FeatureReconciler}.
     */
    public java.util.Set<String> suspendedPerks = new java.util.TreeSet<>();
    /**
     * Powers taken out of their slot for the same reason, in the order they were equipped. The slot
     * is free for another Power meanwhile; a suspended one returns when it works and a slot is free.
     */
    public List<String> suspendedPowers = new ArrayList<>();
    public Map<String, Long> powerCooldowns = new HashMap<>();
    /** powerId → absolute server game-time at which a buffered window/proc expires. */
    public Map<String, Long> powerWindows = new HashMap<>();
    /**
     * Artifice Power cooldowns, as absolute server game-time, mirroring {@code PowerRuntime}.
     *
     * <p>Kept here as well as in the runtime map because the runtime map is cleared on logout and
     * §15.1 requires the debt to outlive that: "serialize the debt, clear runtime references, and
     * restore cleanly". Written at the moment a cooldown starts, converted to remaining ticks on
     * save and back to absolute on load, and restored into the runtime map at login by
     * {@link com.otectus.runicskills.common.powers.PowerCooldownDebt}.
     */
    public Map<String, Long> tcPowerCooldowns = new HashMap<>();

    /**
     * Client-only: whether the player this capability belongs to holds Titan's Grip, as told by the
     * server.
     *
     * <p>The rest of this class is the owner's own data, synced to the owner alone. This one flag is
     * about somebody else's player: a client has to decide whether to show a two-handed wielder's
     * shield ({@code TwoHandedExemption}, {@code MixPlayerOffhandSlot}) and the capability it has
     * for that wielder is the default one attached at entity construction, not the wielder's real
     * data. {@code TitansGripSyncCP} sets this on the entity it addresses.
     *
     * <p>{@code transient} in the literal sense as well as the marker: no serialization path writes
     * or reads it, nothing sends it back to the server, and on the server it is never set at all —
     * there the real perk state answers, so server behaviour is identical with this field present or
     * absent. It dies with the entity that owns the capability, which is exactly the lifetime a
     * remote player's presentation state should have.
     */
    private transient boolean remoteTitansGrip = false;

    /**
     * Server-only: the last Titan's Grip value broadcast to this player's trackers.
     *
     * <p>Titan's Grip state is recomputed at every capability sync, and those happen for reasons
     * that have nothing to do with this perk — a cooldown starting, a Power window closing, a title
     * being set. Comparing against the last value sent turns "sync happened" into "the answer
     * changed", so the broadcast costs one packet per actual change rather than one per sync.
     *
     * <p>{@code false} is also the client-side default, so the initial state needs no packet at all;
     * a fresh capability (login, respawn clone) agrees with every client that has not been told
     * otherwise.
     */
    private transient boolean titansGripSent = false;

    /**
     * The player this capability is attached to, bound once at attachment (2.4.0).
     *
     * <p>The capability is otherwise owner-agnostic data, and most of it stays that way. The one
     * exception is the earned global level that scales the perk and Power Point budgets: an addon
     * can grant free levels through {@code SkillCapHooks}, and only the owner identifies whose grant
     * to subtract. Never serialized, never copied by {@link #copyFrom}: the clone a respawn creates
     * is attached to, and bound to, the new entity. Null for a capability built outside an entity
     * (tests, tools), which then counts every level as earned, exactly as before.
     */
    @Nullable
    private transient Player owner;

    /** Binds the owning player. Called once, from the attach handler. */
    public void bindOwner(@Nullable Player player) {
        this.owner = player;
    }

    @Nullable
    public Player owner() {
        return this.owner;
    }

    /** Client-side: whether the server says this player holds Titan's Grip. Always false server-side. */
    public boolean remoteTitansGrip() {
        return this.remoteTitansGrip;
    }

    /** Set by {@code TitansGripSyncCP} on the client. */
    public void setRemoteTitansGrip(boolean value) {
        this.remoteTitansGrip = value;
    }

    /**
     * Records {@code held} as broadcast and reports whether that was a change.
     *
     * @return {@code true} when the value differs from the last one recorded, i.e. when a packet is
     *         actually worth sending
     */
    public boolean markTitansGripSent(boolean held) {
        if (this.titansGripSent == held) return false;
        this.titansGripSent = held;
        return true;
    }

    /** The last value {@link #markTitansGripSent} accepted. Diagnostics and tests. */
    public boolean titansGripSent() {
        return this.titansGripSent;
    }

    private Map<String, Integer> mapSkills() {
        Map<String, Integer> map = new HashMap<>();
        List<Skill> skillList = RegistrySkills.getCachedValues();
        for (Skill skill : skillList) {
            map.put(skill.getName(), 1);
        }
        return map;
    }

    private Map<String, Integer> mapPassive() {
        Map<String, Integer> map = new HashMap<>();
        List<Passive> passiveList = RegistryPassives.getCachedValues();
        for (Passive passive : passiveList) {
            map.put(passive.getName(), 0);
        }
        return map;
    }

    private Map<String, Integer> mapPerks() {
        Map<String, Integer> map = new HashMap<>();
        List<Perk> perkList = RegistryPerks.getCachedValues();
        for (Perk perk : perkList) {
            map.put(perk.getName(), 0);
        }
        return map;
    }

    private Map<String, Boolean> mapTitles() {
        Map<String, Boolean> map = new HashMap<>();
        List<Title> titleList = RegistryTitles.getCachedValues();
        for (Title title : titleList) {
            map.put(title.getName(), title.Requirement);
        }
        return map;
    }

    public int getCooldown(String perkName) {
        return this.perkCooldowns.getOrDefault(perkName, 0);
    }

    public void setCooldown(String perkName, int ticks) {
        if (ticks <= 0) {
            this.perkCooldowns.remove(perkName);
        } else {
            this.perkCooldowns.put(perkName, ticks);
        }
    }

    // S6 fix: perk-keyed cooldown accessors that derive the key from the Perk itself,
    // avoiding new hardcoded constants whenever a perk wants a cooldown.
    public int getCooldown(Perk perk) {
        return perk == null ? 0 : getCooldown("perk." + perk.getName());
    }

    public void setCooldown(Perk perk, int ticks) {
        if (perk != null) setCooldown("perk." + perk.getName(), ticks);
    }

    public void tickCooldowns() {
        perkCooldowns.entrySet().removeIf(entry -> {
            entry.setValue(entry.getValue() - 1);
            return entry.getValue() <= 0;
        });
    }

    /**
     * Whether the Counter Attack retaliation window is currently open.
     *
     * <p>The window is the cooldown itself: {@link #tickCooldowns()} decrements it once per tick,
     * so it expires on its own and no separate timer is needed. Previously the state was split
     * across two entries and neither worked — {@code setCounterAttack(true)} was a no-op, so this
     * method could never return true, so the two call sites that clear the retaliation bonus never
     * ran and the ATTACK_DAMAGE modifier it granted was permanent and NBT-persisted. The
     * accompanying timer was stored in the same map {@code tickCooldowns()} decrements, so even
     * had the flag worked, the timer was pinned and could never reach its expiry threshold
     * (RS-011).
     */
    public boolean getCounterAttack() {
        return getCooldown(COOLDOWN_COUNTER_ATTACK) > 0;
    }

    /** Opens the retaliation window for {@code windowTicks}; {@code 0} closes it immediately. */
    public void setCounterAttack(int windowTicks) {
        setCooldown(COOLDOWN_COUNTER_ATTACK, Math.max(0, windowTicks));
    }

    /** Closes the retaliation window. */
    public void clearCounterAttack() {
        setCooldown(COOLDOWN_COUNTER_ATTACK, 0);
        // Drop the pre-1.7.0 companion entry so it stops round-tripping through NBT.
        setCooldown(COOLDOWN_COUNTER_ATTACK_TIMER, 0);
    }

    /**
     * Per-thread single-entry memo for {@link #get(Player)}. A single melee hit runs hundreds of
     * perk checks across eight LivingHurtEvent handlers, each re-resolving the capability through
     * the Forge dispatcher; within one (player, tick) the result cannot change, so consecutive
     * lookups hit this memo instead. Null results are deliberately NOT memoized — the capability
     * attaches during entity construction at tickCount 0, so caching an early null would poison
     * every read until the first tick (including login-time capability sync).
     * ThreadLocal keeps client and server threads of an integrated server independent.
     */
    private static final ThreadLocal<Object[]> GET_MEMO = ThreadLocal.withInitial(() -> new Object[3]);

    @Nullable
    public static SkillCapability get(Player player) {
        if (player == null) return null;
        Object[] memo = GET_MEMO.get();
        if (memo[0] == player && memo[1] instanceof Integer tick && tick == player.tickCount) {
            return (SkillCapability) memo[2];
        }
        LazyOptional<SkillCapability> capability = player.getCapability(RegistryCapabilities.SKILL);
        if (capability.isPresent() && capability.resolve().isPresent()) {
            SkillCapability resolved = capability.resolve().get();
            memo[0] = player;
            memo[1] = player.tickCount;
            memo[2] = resolved;
            return resolved;
        }

        return null;
    }

    public int getSkillLevel(Skill skill) {
        return safeLevel(skill.getName());
    }

    public int getSkillLevel(String skillName) {
        return safeLevel(skillName);
    }

    // Null-safe level read: a skill name not present in the map (e.g. an item locked against a
    // skill from a no-longer-loaded addon, or a skill registered after this capability was
    // built) resolves to the default level 1 instead of unboxing null into an NPE mid-attack/use.
    // Mirrors the skill-1 default used throughout (de)serializeNBT. Both getSkillLevel overloads
    // delegate here — mapSkills() seeds every registered skill, so present keys behave
    // identically; only the previously-NPE absent-key case changes.
    private int safeLevel(String skillName) {
        Integer level = this.skillLevel.get(skillName);
        return level == null ? 1 : level;
    }

    public void setSkillLevel(Skill skill, int lvl) {
        this.skillLevel.put(skill.getName(), lvl);
    }

    /**
     * Sum of every skill level. Saturating rather than wrapping: this used to be a plain
     * {@code int} sum over values loaded straight from NBT, so a corrupt save could overflow it
     * into a negative number — which then reads as "below every requirement" at every site that
     * compares against it, silently locking a player out of their own content (RS10-013).
     * {@link CapabilitySanitizer} makes the inputs sane; this makes the sum safe regardless.
     */
    public int getGlobalLevel(){
        int total = 0;
        for (Integer level : this.skillLevel.values()) {
            if (level == null) continue;
            total = com.otectus.runicskills.common.util.CapabilityBounds.addSaturating(total, level);
        }
        return total;
    }

    /**
     * The starting global level of a fresh player: the sum of every skill's starting level.
     * Each skill seeds at level 1 (see {@link #mapSkills()}), so this equals the number of
     * registered skills today. Derived (not hardcoded) so it tracks the skill registry, and used
     * only to normalise the perk-budget scaling — {@link #getGlobalLevel()} itself is unchanged.
     */
    public static int baselineGlobalLevel() {
        return RegistrySkills.getCachedValues().size();
    }

    /**
     * Global level a player has <em>earned</em> above the starting baseline, i.e.
     * {@code max(0, getGlobalLevel() - baselineGlobalLevel())}. A brand-new player is 0. This is the
     * value the {@code perksPerGlobalLevel} budget scales from, so {@code 0.5} grants the first perk
     * slot after 2 earned levels and 3 slots after 6, instead of granting slots for the baseline a
     * fresh player already has.
     */
    public int getEarnedGlobalLevelForPerkBudget() {
        // Levels an addon granted for free (a class's starting levels) are not progress the player
        // made, so they must not open perk slots or Power Points either (2.4.0).
        int adjust = com.otectus.runicskills.common.progression.SkillCapHooks.earnedLevelAdjustment(this.owner);
        return Math.max(0, getGlobalLevel() - baselineGlobalLevel() - adjust);
    }

    public void addSkillLevel(Skill skill, int addLvl) {
        addSkillLevel(this.owner, skill, addLvl);
    }

    /** {@link #addSkillLevel(Skill, int)} clamped to this player's own cap rather than the configured one. */
    public void addSkillLevel(Player player, Skill skill, int addLvl) {
        int current = safeLevel(skill.getName());
        int cap = com.otectus.runicskills.common.progression.SkillCapHooks.skillCap(player, skill);
        this.skillLevel.put(skill.getName(), Math.min(CapabilityBounds.addSaturating(current, addLvl), cap));
    }

    public int getPassiveLevel(Passive passive) {
        return this.passiveLevel.get(passive.getName());
    }

    public void addPassiveLevel(Passive passive, int addLvl) {
        this.passiveLevel.put(passive.getName(), Math.min(this.passiveLevel.get(passive.getName()) + addLvl, passive.levelsRequired.length));
    }

    public void subPassiveLevel(Passive passive, int subLvl) {
        this.passiveLevel.put(passive.getName(), Math.max(this.passiveLevel.get(passive.getName()) - subLvl, 0));
    }

    /** The rank the player selected, whether or not the perk is suspended. See {@link #isPerkActive}. */
    public int getPerkRank(Perk perk) {
        return this.perkRank.getOrDefault(perk.getName(), 0);
    }

    /** Selects a rank. A deliberate choice, so it also ends a suspension. */
    public void setPerkRank(Perk perk, int rank) {
        this.perkRank.put(perk.getName(), rank);
        this.suspendedPerks.remove(perk.getName());
    }

    /** Whether the perk is selected and not suspended. */
    public boolean isPerkActive(Perk perk) {
        return getPerkRank(perk) >= 1 && !isPerkSuspended(perk);
    }

    public boolean isPerkSuspended(Perk perk) {
        return !this.suspendedPerks.isEmpty() && this.suspendedPerks.contains(perk.getName());
    }

    /** Takes a selected perk out of play without forgetting its rank. */
    public boolean suspendPerk(Perk perk) {
        return getPerkRank(perk) >= 1 && this.suspendedPerks.add(perk.getName());
    }

    /** Puts a suspended perk back in play. The caller checks availability, budget and groups. */
    public boolean resumePerk(Perk perk) {
        return this.suspendedPerks.remove(perk.getName());
    }

    // ── Powers ─────────────────────────────────────────────────────────────────

    /** Equipped power-ids in the given tier (path only, mod-id implicit; never null, may be empty). */
    public List<String> getEquippedPowers(PowerTier tier) {
        return switch (tier) {
            case MARK -> this.equippedMarks;
            case SEAL -> this.equippedSeals;
            case CROWN -> this.equippedCrown.isEmpty() ? Collections.emptyList() : List.of(this.equippedCrown);
        };
    }

    public boolean isPowerEquipped(Power power) {
        if (power == null) return false;
        return isPowerEquipped(power.getName(), power.getTier());
    }

    public boolean isPowerEquipped(String powerName, PowerTier tier) {
        return switch (tier) {
            case MARK -> this.equippedMarks.contains(powerName);
            case SEAL -> this.equippedSeals.contains(powerName);
            case CROWN -> this.equippedCrown.equals(powerName);
        };
    }

    public boolean isPowerSuspended(Power power) {
        return power != null && this.suspendedPowers.contains(power.getName());
    }

    /**
     * Takes an equipped Power out of its slot and remembers it. Its open window and stored charge
     * end, because they are effects of a Power that no longer runs; its cooldown stays, so leaving
     * and returning cannot reset one.
     */
    public boolean suspendPower(Power power) {
        if (!unequipPower(power)) return false;
        this.powerWindows.remove(power.getName());
        if (!this.suspendedPowers.contains(power.getName())) this.suspendedPowers.add(power.getName());
        return true;
    }

    /** The same for an id nothing registers any more: the slot is freed and the id waits. */
    public void suspendUnknownPower(String powerName) {
        if (unequipUnknownPower(powerName) && !this.suspendedPowers.contains(powerName)) this.suspendedPowers.add(powerName);
    }

    /** Returns a suspended Power to a free slot of its tier; false when there is none. */
    public boolean resumePower(Power power) {
        return isPowerSuspended(power) && equipPower(power);
    }

    /** Returns true if the slot was free and the power was added; false on duplicate or full. */
    public boolean equipPower(Power power) {
        boolean equipped = placePower(power);
        if (equipped) this.suspendedPowers.remove(power.getName());
        return equipped;
    }

    private boolean placePower(Power power) {
        if (power == null) return false;
        String name = power.getName();
        switch (power.getTier()) {
            case MARK -> {
                if (this.equippedMarks.contains(name) || this.equippedMarks.size() >= PowerTier.MARK.maxEquipped) return false;
                this.equippedMarks.add(name);
                return true;
            }
            case SEAL -> {
                if (this.equippedSeals.contains(name) || this.equippedSeals.size() >= PowerTier.SEAL.maxEquipped) return false;
                this.equippedSeals.add(name);
                return true;
            }
            case CROWN -> {
                if (!this.equippedCrown.isEmpty()) return false;
                this.equippedCrown = name;
                return true;
            }
        }
        return false;
    }

    /**
     * Removes a Power id from whichever slot holds it, without needing the id to resolve.
     *
     * <p>Unknown ids are deliberately retained on load — uninstalling an addon for one session must
     * not silently clear a player's loadout. But retention left them unclearable: the equip packet
     * looked the id up in the registry to decide which tier's list to touch, so an id that no
     * longer resolved occupied a slot with no way to reclaim it short of a full respec, which
     * resets every skill to 1 (RS10-006). Searching all three lists costs nothing and closes that
     * trap.
     *
     * @return true if a slot was freed
     */
    public boolean unequipUnknownPower(String powerName) {
        if (powerName == null || powerName.isEmpty()) return false;
        clearAnglingCharge(powerName);
        if (this.suspendedPowers.remove(powerName)) return true;
        if (this.equippedMarks.remove(powerName)) return true;
        if (this.equippedSeals.remove(powerName)) return true;
        if (this.equippedCrown.equals(powerName)) {
            this.equippedCrown = "";
            return true;
        }
        return false;
    }

    public boolean unequipPower(Power power) {
        if (power == null) return false;
        String name = power.getName();
        clearAnglingCharge(name);
        if (this.suspendedPowers.remove(name)) return true;
        return switch (power.getTier()) {
            case MARK -> this.equippedMarks.remove(name);
            case SEAL -> this.equippedSeals.remove(name);
            case CROWN -> {
                if (this.equippedCrown.equals(name)) {
                    this.equippedCrown = "";
                    yield true;
                }
                yield false;
            }
        };
    }

    /** Power cooldowns are absolute game-times. Returns true while the cooldown is still active. */
    public boolean isPowerOnCooldown(String powerName, long now) {
        Long until = this.powerCooldowns.get(powerName);
        return until != null && until > now;
    }

    public void setPowerCooldown(String powerName, long availableAt) {
        if (availableAt <= 0) {
            this.powerCooldowns.remove(powerName);
        } else {
            this.powerCooldowns.put(powerName, availableAt);
        }
    }

    public boolean isPowerWindowActive(String powerName, long now) {
        Long until = this.powerWindows.get(powerName);
        return until != null && until > now;
    }

    public void setPowerWindow(String powerName, long expiresAt) {
        if (expiresAt <= 0) {
            this.powerWindows.remove(powerName);
        } else {
            this.powerWindows.put(powerName, expiresAt);
        }
    }

    public long getPowerWindowExpiry(String powerName) {
        Long until = this.powerWindows.get(powerName);
        return until == null ? 0L : until;
    }

    // Backward-compatible accessors used by existing code
    public boolean getTogglePerk(Perk perk) {
        return isPerkActive(perk);
    }

    public void setTogglePerk(Perk perk, boolean toggle) {
        setPerkRank(perk, toggle ? Math.max(1, getPerkRank(perk)) : 0);
    }

    public boolean getLockTitle(Title title) {
        return this.unlockTitle.get(title.getName());
    }

    public void setUnlockTitle(Title title, boolean requirement) {
        this.unlockTitle.put(title.getName(), requirement);
    }

    public String getPlayerTitle() {
        return this.playerTitle;
    }

    public void setPlayerTitle(Title title) {
        this.playerTitle = title.getName();
    }

    // Null-safe registry lookups: ForgeRegistries.*.getKey(...) returns null for an
    // unregistered/modded entry (e.g. an item from a mod being removed). A null id cannot match
    // any lock entry, so use is allowed. The previous Objects.requireNonNull(...) threw an NPE here
    // — on the server during a use/attack/equip, mid-gameplay — instead of gracefully allowing it.
    // This mirrors the null check already present in ClientCapabilityAccess.canUseItemClient.
    public boolean canUseItem(Player player, ItemStack item) {
        return canUseItem(player, item, LockAction.USE);
    }

    public boolean canUseItem(Player player, ItemStack item, LockAction action) {
        Boolean stackVerdict = stackLockVerdict(player, item, action, true);
        if (stackVerdict != null) return stackVerdict;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(item.getItem());
        if (id == null) return true;
        Boolean typed = typedVerdict(player, GateTarget.item(id), action, true);
        return typed != null ? typed : canUse(player, id);
    }

    /**
     * Resolves an action against the server-built snapshot, including independent legacy defaults.
     * Clients use the same synced rules; neither side enforces the flattened tooltip projection.
     * Spell gates obey their own master switch, with legacy spell entries still tied to item locks.
     */
    public Boolean typedVerdict(Player player, GateTarget target, LockAction action, boolean notify) {
        if (target == null) return null;
        boolean serverSide = !player.level().isClientSide();
        var cfg = HandlerCommonConfig.HANDLER.instance();
        boolean master = target.kind() == GateTarget.Kind.SPELL ? cfg.enableSpellLocks : cfg.enableItemLocks;
        if (!master) return Boolean.TRUE;
        var snapshot = serverSide ? HandlerSkill.snapshot() : HandlerSkill.clientSnapshot();
        if (snapshot == null) return null;
        var verdict = snapshot.typedVerdict(target, action, cfg.enableItemLocks);
        if (!verdict.decided()) {
            // The snapshot includes independent legacy fallbacks. Its flattened display table
            // must never invent a requirement for an action (or registry domain) absent here.
            return target.kind() == GateTarget.Kind.SPELL && !verdict.terminal() ? null : Boolean.TRUE;
        }
        var rule = verdict.rule();
        if (rule.allow()) return Boolean.TRUE;
        if (LockCheck.meetsRequirements(rule.requirements(), this::safeLevel)) return Boolean.TRUE;
        if (notify && player instanceof net.minecraft.server.level.ServerPlayer) {
            SkillOverlayCP.send(player, HandlerSkill.displayKey(target, action));
        }
        return Boolean.FALSE;
    }

    /**
     * The stack-aware lock verdict for {@code item}, or {@code null} when no provider claims it and
     * the unchanged item-id path should decide.
     *
     * <p>Stack providers are asked first, not last. A provider that reads the stack knows something
     * the id cannot express — which material an item is made of, whether it is a hybrid tool being
     * swung rather than dug with — so an id rule that also matched would be the coarser of two
     * answers about the same item, and letting the coarse one win would make the fine one
     * unreachable.
     */
    private Boolean stackLockVerdict(Player player, ItemStack item, LockAction action, boolean notify) {
        if (item == null || item.isEmpty()) return null;
        if (!(player instanceof net.minecraft.server.level.ServerPlayer serverPlayer)) return null;
        if (!HandlerCommonConfig.HANDLER.instance().enableItemLocks) return null;

        java.util.Optional<RequirementDecision> resolved =
                LockProviderRegistry.resolveStack(serverPlayer, item, action);
        if (resolved.isEmpty()) return null;
        RequirementDecision decision = resolved.get();
        if (decision.allowed()) return Boolean.TRUE;

        if (notify) {
            if (decision.reason() != null) {
                serverPlayer.sendSystemMessage(decision.reason());
            } else {
                ResourceLocation id = ForgeRegistries.ITEMS.getKey(item.getItem());
                if (id != null) SkillOverlayCP.send(player, id.toString());
            }
        }
        return Boolean.FALSE;
    }

    /**
     * Same lock decision as {@link #canUseItem(Player, ItemStack)} but never sends the
     * SkillOverlayCP "requirement not met" packet. Used by per-tick / per-hit / per-break
     * backstops (melee damage, block breaking) so enforcement that fires many times a second
     * does not spam the client overlay — the one-shot warning still comes from the discrete
     * action events (attack swing, left/right-click).
     */
    public boolean canUseItemSilent(Player player, ItemStack item) {
        return canUseItemSilent(player, item, LockAction.USE);
    }

    public boolean canUseItemSilent(Player player, ItemStack item, LockAction action) {
        Boolean stackVerdict = stackLockVerdict(player, item, action, false);
        if (stackVerdict != null) return stackVerdict;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(item.getItem());
        if (id == null) return true;
        Boolean typed = typedVerdict(player, GateTarget.item(id), action, false);
        return typed != null ? typed : canUse(player, id.toString(), false);
    }

    /**
     * The lock decision for an item known only by its registry id.
     *
     * <p><b>Caveat.</b> This overload cannot enforce a requirement that depends on what an
     * individual stack is made of: every stack sharing a registry id is one item to it. Prefer
     * {@link #canUseItem(Player, ItemStack)} wherever a stack is in hand — it consults the
     * stack-aware providers first and falls through to exactly this rule when none claims the item.
     */
    public boolean canUseItem(Player player, ResourceLocation resourceLocation) {
        Boolean verdict = typedVerdict(player, GateTarget.item(resourceLocation), LockAction.USE, true);
        return verdict == null || verdict;
    }

    public boolean canUseSpecificID(Player player, String specificID){
        return canUse(player, specificID);
    }

    public boolean canUseBlock(Player player, Block block) {
        return canUseBlock(player, block, null);
    }

    /**
     * The block's own verdict for one action: operating it, placing it, or harvesting it.
     *
     * <p>The untyped table cannot express any of those separately — one entry there refuses every
     * interaction with the id — so a typed block rule is consulted first and, when one exists, is
     * the whole answer. A {@code null} action asks the historical question and gets the historical
     * answer, which is what every existing caller of the single-argument form wants.
     */
    public boolean canUseBlock(Player player, Block block, LockAction action) {
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(block);
        if (id == null) return true;
        if (action != null) {
            Boolean typed = typedVerdict(player, GateTarget.block(id), action, true);
            if (typed != null) return typed;
        }
        return canUse(player, id);
    }

    public boolean canUseEntity(Player player, Entity entity) {
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        if (id == null) return true;
        Boolean typed = typedVerdict(player, GateTarget.entity(id), LockAction.USE, true);
        return typed != null ? typed : canUse(player, id);
    }

    private boolean canUse(Player player, ResourceLocation resource) {
        return canUse(player, resource.toString(), true);
    }

    private boolean canUse(Player player, String restrictionID) {
        return canUse(player, restrictionID, true);
    }

    /** Historical id-only calls consult independent legacy rules, never scoped display entries. */
    private boolean canUse(Player player, String restrictionID, boolean notify) {
        GateTarget target = GateTarget.legacy(restrictionID);
        if (target == null) return true;
        Boolean verdict = typedVerdict(player, target, LockAction.USE, notify);
        return verdict == null || verdict;
    }

    public CompoundTag serializeNBT() {
        CompoundTag nbt = new CompoundTag();
        // Replay retained keys FIRST, so anything the registry currently owns is written over the
        // top of a stale copy rather than the other way round (RS-006).
        for (String key : this.orphanTags.getAllKeys()) {
            Tag value = this.orphanTags.get(key);
            if (value != null) nbt.put(key, value.copy());
        }
        nbt.putInt(KEY_DATA_VERSION, DATA_VERSION);
        // getOrDefault (not get): a registry entry added after this cap was constructed — or a key
        // dropped during copyFrom — would otherwise unbox null and NPE during save. Defaults mirror
        // deserializeNBT (skill 1, passive 0, title.Requirement), matching the perk path below.
        for (Skill skill : RegistrySkills.getCachedValues()){
            nbt.putInt("skill." + skill.getName(), this.skillLevel.getOrDefault(skill.getName(), 1));
        }
        for (Passive passive : RegistryPassives.getCachedValues()){
            nbt.putInt("passive." + passive.getName(), this.passiveLevel.getOrDefault(passive.getName(), 0));
        }
        for (Perk perk : RegistryPerks.getCachedValues()){
            nbt.putInt("perk." + perk.getName(), this.perkRank.getOrDefault(perk.getName(), 0));
        }
        for (Title title : RegistryTitles.getCachedValues()){
            nbt.putBoolean("title." + title.getName(), this.unlockTitle.getOrDefault(title.getName(), title.Requirement));
        }
        CompoundTag cooldownsTag = new CompoundTag();
        for (Map.Entry<String, Integer> entry : this.perkCooldowns.entrySet()) {
            cooldownsTag.putInt(entry.getKey(), entry.getValue());
        }
        nbt.put("perkCooldowns", cooldownsTag);

        // Powers
        ListTag marksTag = new ListTag();
        for (String n : this.equippedMarks) marksTag.add(StringTag.valueOf(n));
        nbt.put("power.equippedMarks", marksTag);
        ListTag sealsTag = new ListTag();
        for (String n : this.equippedSeals) sealsTag.add(StringTag.valueOf(n));
        nbt.put("power.equippedSeals", sealsTag);
        nbt.putString("power.equippedCrown", this.equippedCrown);
        nbt.put("suspendedPerks", writeNames(this.suspendedPerks));
        nbt.put("power.suspended", writeNames(this.suspendedPowers));
        CompoundTag powerCdTag = new CompoundTag();
        for (Map.Entry<String, Long> e : this.powerCooldowns.entrySet()) {
            powerCdTag.putLong(e.getKey(), e.getValue());
        }
        nbt.put("powerCooldowns", powerCdTag);
        // Additive save field: keep the historical absolute-deadline API and record remaining
        // play time alongside it, so disconnecting or restarting cannot reset a spent Power.
        CompoundTag debtTag = new CompoundTag();
        long gameTime = worldGameTime();
        for (Map.Entry<String, Long> e : this.powerCooldowns.entrySet()) {
            if (debtTag.size() >= CapabilityBounds.MAX_TIMER_ENTRIES) break;
            if (!CapabilityBounds.isStorableKey(e.getKey())) continue;
            long remaining = e.getValue() - gameTime;
            if (remaining > 0) debtTag.putLong(e.getKey(),
                    Math.min(remaining, CapabilityBounds.MAX_COOLDOWN_TICKS));
        }
        nbt.put("powerCooldownDebt", debtTag);
        CompoundTag powerWinTag = new CompoundTag();
        for (Map.Entry<String, Long> e : this.powerWindows.entrySet()) {
            powerWinTag.putLong(e.getKey(), e.getValue());
        }
        nbt.put("powerWindows", powerWinTag);

        nbt.put(KEY_TC_STATE, writeIntegrationState());

        nbt.putString("playerTitle", this.playerTitle);
        nbt.putDouble("betterCombatEntityRange", this.betterCombatEntityRange);
        return nbt;
    }

    /**
     * The integration compound: schema version, and the cooldown debt as remaining ticks.
     *
     * <p>An elapsed cooldown is not written at all, so a player who has not used a Power for a
     * month carries nothing for it. Time that passed while the server was down or the player was
     * offline does not count against the debt, which is exactly what storing what is <em>left</em>
     * rather than when it ends means.
     */
    private CompoundTag writeIntegrationState() {
        CompoundTag state = new CompoundTag();
        state.putInt(KEY_TC_VERSION, TC_STATE_VERSION);
        CompoundTag cooldowns = new CompoundTag();
        long now = serverTick();
        for (Map.Entry<String, Long> entry : this.tcPowerCooldowns.entrySet()) {
            if (cooldowns.size() >= MAX_TC_COOLDOWNS) break;
            long remaining = entry.getValue() - now;
            if (remaining <= 0L) continue;
            cooldowns.putInt(entry.getKey(), (int) Math.min(remaining, MAX_TC_COOLDOWN_TICKS));
        }
        state.put(KEY_TC_COOLDOWNS, cooldowns);
        return state;
    }

    /**
     * The integration compound, read back as absolute ticks against the clock running now.
     *
     * <p>Every value is bounded on the way in for the same reason the timer maps are: the file is
     * not a trusted input, and a debt of two billion ticks is a Power the player never gets back.
     */
    private void readIntegrationState(CompoundTag nbt) {
        this.tcPowerCooldowns.clear();
        if (!nbt.contains(KEY_TC_STATE, Tag.TAG_COMPOUND)) return;
        CompoundTag state = nbt.getCompound(KEY_TC_STATE);
        if (state.getInt(KEY_TC_VERSION) != TC_STATE_VERSION) return;
        CompoundTag cooldowns = state.getCompound(KEY_TC_COOLDOWNS);
        long now = serverTick();
        for (String key : cooldowns.getAllKeys()) {
            if (this.tcPowerCooldowns.size() >= MAX_TC_COOLDOWNS) break;
            if (!CapabilityBounds.isStorableKey(key)) continue;
            int remaining = cooldowns.getInt(key);
            if (remaining <= 0) continue;
            this.tcPowerCooldowns.put(key, now + Math.min(remaining, MAX_TC_COOLDOWN_TICKS));
        }
    }

    /** The running server's tick count, or {@code 0} when there is no server (unit tests). */
    private static long serverTick() {
        return RunicSkills.server == null ? 0L : RunicSkills.server.getTickCount();
    }

    private void clearAnglingCharge(String name) {
        com.otectus.runicskills.integration.tom.TomNativeRewards.clear(this,name);
        if ("sm_changing_arsenal".equals(name)) com.otectus.runicskills.integration.simplyswords.MoreMimicry.clear(this);
        if ("sm_measured_reach".equals(name)) com.otectus.runicskills.integration.simplyswords.MoreReach.clear(this);
        if ("ss_returning_steel".equals(name)) com.otectus.runicskills.integration.simplyswords.SwordsReturns.clear(this);
        com.otectus.runicskills.integration.tom.TomCombatRewards.clear(this,name);
        com.otectus.runicskills.integration.common.IntegrationSlow.clear(this,name);
        if ("ss_resonant_breath".equals(name)) setPowerWindow(name,0);
        if (com.otectus.runicskills.integration.simplyswords.SwordsActivations.owns(name))
            com.otectus.runicskills.integration.simplyswords.SwordsActivations.clear(this);
        com.otectus.runicskills.integration.tide.TideJournal.clear(this, name);
        if (com.otectus.runicskills.integration.tide.TideEmberAndStar.ID.equals(name))
            com.otectus.runicskills.integration.tide.TideEmberAndStar.clear(this);
        com.otectus.runicskills.integration.tom.TomCastRewards.clear(this, name);
        com.otectus.runicskills.integration.common.IntegrationBuffs.clear(this, name);
        if (com.otectus.runicskills.integration.tide.TideUnbrokenThread.ID.equals(name))
            com.otectus.runicskills.integration.tide.TideUnbrokenThread.clear(this);
        if (com.otectus.runicskills.integration.tide.TideKeeperOfTheBanks.ID.equals(name))
            com.otectus.runicskills.integration.tide.TideKeeperOfTheBanks.clear(this);
        if (com.otectus.runicskills.integration.tide.TidePowers.STILLWATER_OATH.equals(name))
            setPowerWindow(name, 0);
    }

    private static long worldGameTime() {
        return RunicSkills.server == null ? 0L : RunicSkills.server.overworld().getGameTime();
    }

    /**
     * Applies ordered fixups to raw NBT before it is read, based on the schema version it was
     * written with. Version 0 is any pre-1.7.0 save.
     *
     * <p>Nothing structural changed in version 1, so this is currently only a hook — but it is the
     * hook every later data change needs, and it has to exist in a shipped version before the
     * first change that depends on it, or that change has no way to recognise old data (RS-005).
     */
    private void migrate(CompoundTag nbt, int fromVersion) {
        if (fromVersion >= DATA_VERSION) return;
        // 0 -> 1: the legacy perk-rank byte/int sniffing and the three hardcoded cooldown key
        // names are still handled inline below, because saves at version 0 are the common case
        // and the inline handling is already correct for them.
        //
        // 1 -> 2: no NBT rewriting is needed here. The change is a validation pass over the loaded
        // values, which has to run after they are read rather than before — see the
        // CapabilitySanitizer call at the end of deserializeNBT. It runs on every load, not only
        // on the version transition, so a save corrupted after migrating is still repaired; the
        // version bump exists to record that validation happened at all.
    }

    /**
     * Copies every key the load path did not claim into {@link #orphanTags} for write-back.
     *
     * <p>This is what stops a temporarily absent registry entry — a title deleted from
     * {@code titles.json5}, an uninstalled addon's perk — from being erased on the next autosave
     * (RS-006).
     */
    private void retainOrphans(CompoundTag nbt, java.util.Set<String> consumed) {
        this.orphanTags = new CompoundTag();
        int retained = 0;
        for (String key : nbt.getAllKeys()) {
            if (consumed.contains(key)) continue;
            if (retained >= MAX_ORPHAN_KEYS) {
                RunicSkills.getLOGGER().warn(
                        "Player data carries more than {} unrecognised keys; the remainder will not be "
                        + "preserved. This usually means a large mod was removed.", MAX_ORPHAN_KEYS);
                break;
            }
            Tag value = nbt.get(key);
            if (value == null) continue;
            this.orphanTags.put(key, value.copy());
            retained++;
        }
    }

    /**
     * Reads an equipped-Power slot list, dropping blanks and duplicates and stopping at the
     * tier's slot count. Powers that no longer exist in the registry are kept here rather than
     * discarded — removing an addon should not silently unequip a player's loadout — and are
     * filtered at use time instead.
     */
    /**
     * Reads a timer compound without letting the save decide how much memory and per-tick work to
     * commit to. Entry count and key length are bounded here rather than only afterwards, because
     * the cost this guards against is incurred while building the map: a hostile or corrupt
     * compound with a million keys used to become a million live map entries walked every tick for
     * as long as that player stayed online (RS10-017).
     *
     * @param toValue reads one entry's value; values are range-clamped later by the sanitizer
     */
    private static <V> int readBoundedTimers(CompoundTag source, Map<String, V> target,
                                             java.util.function.Function<String, V> toValue) {
        int skipped = 0;
        for (String key : source.getAllKeys()) {
            if (target.size() >= CapabilityBounds.MAX_TIMER_ENTRIES
                    || !CapabilityBounds.isStorableKey(key)) {
                skipped++;
                continue;
            }
            target.put(key, toValue.apply(key));
        }
        return skipped;
    }

    private static ListTag writeNames(java.util.Collection<String> names) {
        ListTag tag = new ListTag();
        for (String name : names) tag.add(StringTag.valueOf(name));
        return tag;
    }

    private static void readPowerSlots(ListTag source, List<String> target, int maxSlots) {
        for (int i = 0; i < source.size() && target.size() < maxSlots; i++) {
            String name = source.getString(i);
            if (!com.otectus.runicskills.common.util.PacketBounds.isContentIdValid(name) || target.contains(name)) continue;
            target.add(name);
        }
    }

    public void deserializeNBT(CompoundTag nbt) {
        deserialize(nbt, true);
    }

    /**
     * Applies a server snapshot without rebasing its world-time cooldown deadlines. A remote
     * client has no running server clock; remaining debt is a save-load concern only.
     */
    public void deserializeSyncNBT(CompoundTag nbt) {
        deserialize(nbt, false);
    }

    private void deserialize(CompoundTag nbt, boolean rebaseCooldownDebt) {
        int fromVersion = nbt.contains(KEY_DATA_VERSION, Tag.TAG_INT) ? nbt.getInt(KEY_DATA_VERSION) : 0;
        migrate(nbt, fromVersion);
        // Every key this method reads is recorded, so whatever is left over can be retained.
        java.util.Set<String> consumed = new java.util.HashSet<>();
        consumed.add(KEY_DATA_VERSION);
        consumed.add(KEY_ORPHANS);

        for (Skill skill : RegistrySkills.getCachedValues()) {
            String key = "skill." + skill.getName();
            consumed.add(key);
            this.skillLevel.put(skill.getName(), nbt.contains(key, Tag.TAG_INT) ? nbt.getInt(key) : 1);
        }
        for (Passive passive : RegistryPassives.getCachedValues()) {
            String key = "passive." + passive.getName();
            consumed.add(key);
            this.passiveLevel.put(passive.getName(), nbt.contains(key, Tag.TAG_INT) ? nbt.getInt(key) : 0);
        }
        for (Perk perk : RegistryPerks.getCachedValues()) {
            String key = "perk." + perk.getName();
            consumed.add(key);
            if (nbt.contains(key)) {
                byte tagType = nbt.getTagType(key);
                if (tagType == net.minecraft.nbt.Tag.TAG_BYTE) {
                    // Legacy boolean format: true -> rank 1, false -> rank 0
                    this.perkRank.put(perk.getName(), nbt.getBoolean(key) ? 1 : 0);
                } else if (tagType == net.minecraft.nbt.Tag.TAG_INT) {
                    this.perkRank.put(perk.getName(), nbt.getInt(key));
                } else {
                    this.perkRank.put(perk.getName(), 0);
                }
            } else {
                this.perkRank.put(perk.getName(), 0);
            }
        }
        for (Title title : RegistryTitles.getCachedValues()) {
            String key = "title." + title.getName();
            consumed.add(key);
            this.unlockTitle.put(title.getName(), nbt.contains(key) ? nbt.getBoolean(key) : title.Requirement);
        }

        java.util.Collections.addAll(consumed,
                "perkCooldowns", "power.equippedMarks", "power.equippedSeals", "power.equippedCrown",
                "suspendedPerks", "power.suspended",
                "powerCooldowns", "powerCooldownDebt", "powerWindows", "playerTitle", "betterCombatEntityRange",
                // Known, not orphaned: the retention pass writes back anything it does not
                // recognise, and a compound this class both reads and rewrites must not also be
                // replayed from a stale copy.
                KEY_TC_STATE,
                // Consumed by migrate(): read once and deliberately not carried forward.
                "counterAttackTimer", "counterAttack", "limitBreakerCooldown");
        retainOrphans(nbt, consumed);

        // Load generic perk cooldowns
        int skippedTimers = 0;
        this.perkCooldowns.clear();
        if (nbt.contains("perkCooldowns", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            CompoundTag cooldownsTag = nbt.getCompound("perkCooldowns");
            skippedTimers += readBoundedTimers(cooldownsTag, this.perkCooldowns, cooldownsTag::getInt);
        }
        // Migrate legacy hardcoded cooldowns
        if (nbt.contains("counterAttackTimer")) {
            int timer = nbt.getInt("counterAttackTimer");
            if (timer > 0) this.perkCooldowns.put(COOLDOWN_COUNTER_ATTACK_TIMER, timer);
        }
        if (nbt.contains("counterAttack") && nbt.getBoolean("counterAttack")) {
            this.perkCooldowns.put(COOLDOWN_COUNTER_ATTACK, 1);
        }
        if (nbt.contains("limitBreakerCooldown")) {
            int cd = nbt.getInt("limitBreakerCooldown");
            if (cd > 0) this.perkCooldowns.put(COOLDOWN_LIMIT_BREAKER, cd);
        }

        // Powers
        // Equipped Power lists are bounded and de-duplicated on load. They were previously read
        // straight out of NBT with no cap, no dedup and no existence check, so hand-edited or
        // stale player data could carry more Powers than there are slots, or the same one many
        // times over (RS-051).
        this.equippedMarks.clear();
        if (nbt.contains("power.equippedMarks", Tag.TAG_LIST)) {
            readPowerSlots(nbt.getList("power.equippedMarks", Tag.TAG_STRING), this.equippedMarks,
                    PowerTier.MARK.maxEquipped);
        }
        this.equippedSeals.clear();
        if (nbt.contains("power.equippedSeals", Tag.TAG_LIST)) {
            readPowerSlots(nbt.getList("power.equippedSeals", Tag.TAG_STRING), this.equippedSeals,
                    PowerTier.SEAL.maxEquipped);
        }
        this.equippedCrown = nbt.contains("power.equippedCrown") ? nbt.getString("power.equippedCrown") : "";
        if (!this.equippedCrown.isEmpty() && !com.otectus.runicskills.common.util.PacketBounds.isContentIdValid(this.equippedCrown)) this.equippedCrown = "";
        this.suspendedPerks.clear();
        ListTag suspended = nbt.getList("suspendedPerks", Tag.TAG_STRING);
        for (int i = 0; i < suspended.size(); i++) {
            // Only a selected perk can be suspended; anything else in the list is stale.
            if (this.perkRank.getOrDefault(suspended.getString(i), 0) >= 1) this.suspendedPerks.add(suspended.getString(i));
        }
        this.suspendedPowers.clear();
        readPowerSlots(nbt.getList("power.suspended", Tag.TAG_STRING), this.suspendedPowers, MAX_SUSPENDED_POWERS);
        this.suspendedPowers.removeIf(name -> this.equippedMarks.contains(name)
                || this.equippedSeals.contains(name) || this.equippedCrown.equals(name));
        this.powerCooldowns.clear();
        if (nbt.contains("powerCooldowns", Tag.TAG_COMPOUND)) {
            CompoundTag cdTag = nbt.getCompound("powerCooldowns");
            skippedTimers += readBoundedTimers(cdTag, this.powerCooldowns, cdTag::getLong);
        }
        if (rebaseCooldownDebt && nbt.contains("powerCooldownDebt", Tag.TAG_COMPOUND)) {
            CompoundTag debt = nbt.getCompound("powerCooldownDebt");
            long now = worldGameTime();
            int read = 0;
            for (String name : debt.getAllKeys()) {
                if (read++ >= CapabilityBounds.MAX_TIMER_ENTRIES) break;
                if (!CapabilityBounds.isStorableKey(name)) continue;
                long remaining = debt.getLong(name);
                if (remaining > 0) this.powerCooldowns.put(name,
                        now + Math.min(remaining, CapabilityBounds.MAX_COOLDOWN_TICKS));
            }
        }
        this.powerWindows.clear();
        if (nbt.contains("powerWindows", Tag.TAG_COMPOUND)) {
            CompoundTag winTag = nbt.getCompound("powerWindows");
            skippedTimers += readBoundedTimers(winTag, this.powerWindows, winTag::getLong);
        }

        readIntegrationState(nbt);

        this.playerTitle = nbt.contains("playerTitle") ? nbt.getString("playerTitle") : RegistryTitles.getTitle("titleless").getName();
        this.betterCombatEntityRange = nbt.getDouble("betterCombatEntityRange");

        // Defensive on every load, not only on the version transition: data can be corrupted or
        // hand-edited after it has already been migrated, and the rest of the mod assumes these
        // ranges everywhere (RS10-017). One summarised line per player, never one per bad key.
        CapabilitySanitizer.Report report = CapabilitySanitizer.sanitize(this);
        if (report.changedAnything() || skippedTimers > 0) {
            RunicSkills.getLOGGER().warn(
                    "Repaired out-of-range Runic Skills player data (save version {}): {}{}.",
                    fromVersion, report.summary(),
                    skippedTimers > 0 ? "; " + skippedTimers + " timer entr(y/ies) refused at read" : "");
        }
    }

    public void copyFrom(SkillCapability source) {
        // getOrDefault: tolerate a source map missing a key (e.g. registry grew across the clone)
        // instead of storing null, which would then NPE on the next serializeNBT.
        for (Skill skill : RegistrySkills.getCachedValues()){
            this.skillLevel.put(skill.getName(), source.skillLevel.getOrDefault(skill.getName(), 1));
        }
        for (Passive passive : RegistryPassives.getCachedValues()){
            this.passiveLevel.put(passive.getName(), source.passiveLevel.getOrDefault(passive.getName(), 0));
        }
        for (Perk perk : RegistryPerks.getCachedValues()){
            this.perkRank.put(perk.getName(), source.perkRank.getOrDefault(perk.getName(), 0));
        }
        for (Title title : RegistryTitles.getCachedValues()){
            this.unlockTitle.put(title.getName(), source.unlockTitle.getOrDefault(title.getName(), title.Requirement));
        }

        this.perkCooldowns = new HashMap<>(source.perkCooldowns);

        this.equippedMarks = new ArrayList<>(source.equippedMarks);
        this.equippedSeals = new ArrayList<>(source.equippedSeals);
        this.equippedCrown = source.equippedCrown;
        this.suspendedPerks = new java.util.TreeSet<>(source.suspendedPerks);
        this.suspendedPowers = new ArrayList<>(source.suspendedPowers);
        this.powerCooldowns = new HashMap<>(source.powerCooldowns);
        this.powerWindows = new HashMap<>(source.powerWindows);
        // §15.1: death, respec and a dimension change remove a Power's benefit and keep its debt.
        this.tcPowerCooldowns = new HashMap<>(source.tcPowerCooldowns);

        this.playerTitle = source.playerTitle;
        this.betterCombatEntityRange = source.betterCombatEntityRange;
        // Retained keys have to survive the clone too, or death and dimension change would erase
        // exactly the data retention was added to protect (RS-006).
        this.orphanTags = source.orphanTags.copy();
    }
}



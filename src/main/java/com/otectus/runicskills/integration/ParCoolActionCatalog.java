package com.otectus.runicskills.integration;

import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.perks.Perk;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.registries.DeferredHolder;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Runtime binding between {@link ParCoolSkillTreeModel} and {@link RegistryPerks}.
 *
 * <p>Lives in common code without naming any {@code com.alrex} class. Every {@code PARCOOL_*}
 * constant in {@link RegistryPerks} is referenced directly here so both runtime dispatch and
 * {@code PerkEffectCoverageTest} see every perk as live.
 */
public final class ParCoolActionCatalog {

    public record Entry(
            ParCoolSkillTreeModel.Node node,
            Supplier<DeferredHolder<Perk, Perk>> perkSupplier
    ) {
        public String actionPath() {
            return node.actionPath();
        }

        public String perkId() {
            return node.perkId();
        }

        @Nullable
        public String parentPerkId() {
            return node.parentPerkId();
        }

        @Nullable
        public Perk perk() {
            DeferredHolder<Perk, Perk> reg = perkSupplier.get();
            return reg != null ? reg.get() : null;
        }
    }

    private static final List<Entry> ENTRIES = List.of(
            // Crawl tree
            new Entry(ParCoolSkillTreeModel.byPerkId("parcool_crawl"), () -> RegistryPerks.PARCOOL_CRAWL),
            new Entry(ParCoolSkillTreeModel.byPerkId("parcool_hide_in_block"), () -> RegistryPerks.PARCOOL_HIDE_IN_BLOCK),
            new Entry(ParCoolSkillTreeModel.byPerkId("parcool_charge_jump"), () -> RegistryPerks.PARCOOL_CHARGE_JUMP),
            new Entry(ParCoolSkillTreeModel.byPerkId("parcool_slide"), () -> RegistryPerks.PARCOOL_SLIDE),

            // Hang tree
            new Entry(ParCoolSkillTreeModel.byPerkId("parcool_hang_on"), () -> RegistryPerks.PARCOOL_HANG_ON),
            new Entry(ParCoolSkillTreeModel.byPerkId("parcool_slide_down"), () -> RegistryPerks.PARCOOL_SLIDE_DOWN),
            new Entry(ParCoolSkillTreeModel.byPerkId("parcool_hang_down"), () -> RegistryPerks.PARCOOL_HANG_DOWN),
            new Entry(ParCoolSkillTreeModel.byPerkId("parcool_climb_up"), () -> RegistryPerks.PARCOOL_CLIMB_UP),
            new Entry(ParCoolSkillTreeModel.byPerkId("parcool_pole_climb"), () -> RegistryPerks.PARCOOL_POLE_CLIMB),

            // Runs tree
            new Entry(ParCoolSkillTreeModel.byPerkId("parcool_fast_run"), () -> RegistryPerks.PARCOOL_FAST_RUN),
            new Entry(ParCoolSkillTreeModel.byPerkId("parcool_fast_swim"), () -> RegistryPerks.PARCOOL_FAST_SWIM),
            new Entry(ParCoolSkillTreeModel.byPerkId("parcool_trick_jump"), () -> RegistryPerks.PARCOOL_TRICK_JUMP),
            new Entry(ParCoolSkillTreeModel.byPerkId("parcool_vault"), () -> RegistryPerks.PARCOOL_VAULT),
            new Entry(ParCoolSkillTreeModel.byPerkId("parcool_dive"), () -> RegistryPerks.PARCOOL_DIVE),
            new Entry(ParCoolSkillTreeModel.byPerkId("parcool_wall_jump"), () -> RegistryPerks.PARCOOL_WALL_JUMP),
            new Entry(ParCoolSkillTreeModel.byPerkId("parcool_long_jump"), () -> RegistryPerks.PARCOOL_LONG_JUMP),
            new Entry(ParCoolSkillTreeModel.byPerkId("parcool_breakfall"), () -> RegistryPerks.PARCOOL_BREAKFALL),
            new Entry(ParCoolSkillTreeModel.byPerkId("parcool_skydive"), () -> RegistryPerks.PARCOOL_SKYDIVE),
            new Entry(ParCoolSkillTreeModel.byPerkId("parcool_dodge"), () -> RegistryPerks.PARCOOL_DODGE),
            new Entry(ParCoolSkillTreeModel.byPerkId("parcool_wall_run"), () -> RegistryPerks.PARCOOL_WALL_RUN),
            new Entry(ParCoolSkillTreeModel.byPerkId("parcool_horizontal_wall_run"), () -> RegistryPerks.PARCOOL_HORIZONTAL_WALL_RUN),
            new Entry(ParCoolSkillTreeModel.byPerkId("parcool_castaway"), () -> RegistryPerks.PARCOOL_CASTAWAY)
    );

    private static final Map<String, Entry> BY_ACTION_PATH;
    private static final Map<String, Entry> BY_PERK_ID;

    static {
        Map<String, Entry> byAction = new LinkedHashMap<>();
        Map<String, Entry> byPerk = new LinkedHashMap<>();
        for (Entry e : ENTRIES) {
            byAction.put(e.actionPath(), e);
            byPerk.put(e.perkId(), e);
        }
        BY_ACTION_PATH = Collections.unmodifiableMap(byAction);
        BY_PERK_ID = Collections.unmodifiableMap(byPerk);
    }

    private ParCoolActionCatalog() {
    }

    public static List<Entry> all() {
        return ENTRIES;
    }

    @Nullable
    public static Entry byActionPath(@Nullable String actionPath) {
        return actionPath == null ? null : BY_ACTION_PATH.get(actionPath);
    }

    @Nullable
    public static Entry byPerkId(@Nullable String perkId) {
        return perkId == null ? null : BY_PERK_ID.get(perkId);
    }

    public static boolean isParCoolPerk(@Nullable String perkId) {
        return ParCoolSkillTreeModel.isParCoolPerk(perkId);
    }

    public static boolean isParCoolPassive(@Nullable String passiveId) {
        return ParCoolSkillTreeModel.isParCoolPassive(passiveId);
    }

    @Nullable
    public static String parentPerkId(@Nullable String perkId) {
        return ParCoolSkillTreeModel.parentPerkId(perkId);
    }

    public static List<String> descendantPerkIds(@Nullable String perkId) {
        return ParCoolSkillTreeModel.descendantPerkIds(perkId);
    }

    @Nullable
    public static Perk missingPrerequisitePerk(@Nullable Player player, @Nullable Perk perk) {
        if (player == null || perk == null) return null;
        String missingId = ParCoolSkillTreeModel.missingPrerequisitePerkId(
                id -> isUnavailable(id) || isPerkEnabledForPlayer(player, id), perk.getName());
        if (missingId == null) return null;
        Entry entry = BY_PERK_ID.get(missingId);
        return entry != null ? entry.perk() : RegistryPerks.getPerk(missingId);
    }

    public static boolean isActionUnlocked(@Nullable Player player, @Nullable Entry entry, boolean enforcePrerequisites) {
        if (player == null || entry == null || !isPerkEnabledForPlayer(player, entry.perkId())) return false;
        return ParCoolSkillTreeModel.isNodeChainActive(
                id -> isUnavailable(id) || isPerkEnabledForPlayer(player, id), entry.perkId(), enforcePrerequisites);
    }

    /**
     * A node nobody can activate here is stepped over, so it does not lock the branch behind it. The
     * walk goes on to its own parent, so the nodes that do work are still required.
     */
    private static boolean isUnavailable(String perkId) {
        Entry entry = BY_PERK_ID.get(perkId);
        Perk perk = entry != null ? entry.perk() : RegistryPerks.getPerk(perkId);
        return perk == null || RegistryPerks.isDisabled(perk);
    }

    /**
     * Whether tree prerequisites are enforced right now: the same three switches
     * {@code ParCoolBootstrap} checks before vetoing an activation, so the Skills GUI and tooltips
     * never report a block the server would not apply.
     */
    public static boolean prerequisitesEnforced() {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        return cfg.enableParCoolIntegration && cfg.enableParCoolActionGating
                && cfg.parcoolEnforceSkillTreePrerequisites;
    }

    /**
     * True when {@code perk} is a ParCool perk whose parent prerequisite is enforced and not
     * satisfied in {@code capability} (used by the Skills GUI / tooltips).
     */
    public static boolean isBlockedByPrerequisite(@Nullable SkillCapability capability, @Nullable Perk perk) {
        return missingPrerequisiteInCapability(capability, perk) != null;
    }

    /**
     * The nearest inactive ancestor of {@code perk} in {@code capability} while prerequisites are
     * enforced, or {@code null}. This is the perk the player actually has to activate next, which
     * is not always the direct parent.
     */
    @Nullable
    public static Perk missingPrerequisiteInCapability(@Nullable SkillCapability capability, @Nullable Perk perk) {
        if (capability == null || perk == null || !prerequisitesEnforced()) return null;
        String missingId = ParCoolSkillTreeModel.missingPrerequisitePerkId(
                id -> isUnavailable(id) || isPerkEnabledInCapability(capability, id), perk.getName());
        if (missingId == null) return null;
        Entry entry = BY_PERK_ID.get(missingId);
        return entry != null ? entry.perk() : RegistryPerks.getPerk(missingId);
    }

    private static boolean isPerkEnabledForPlayer(Player player, String perkId) {
        Entry entry = BY_PERK_ID.get(perkId);
        Perk perk = entry != null ? entry.perk() : RegistryPerks.getPerk(perkId);
        return perk != null && perk.isEnabled(player);
    }

    private static boolean isPerkEnabledInCapability(SkillCapability capability, String perkId) {
        Entry entry = BY_PERK_ID.get(perkId);
        Perk perk = entry != null ? entry.perk() : RegistryPerks.getPerk(perkId);
        if (perk == null || RegistryPerks.isDisabled(perk)) return false;
        Player owner = capability.owner();
        if (owner != null && !com.otectus.runicskills.registry.ContentGateHooks.perkAvailable(owner, perk)) return false;
        return capability.getSkillLevel(perk.getSkill()) >= perk.requiredLevel && capability.isPerkActive(perk);
    }
}

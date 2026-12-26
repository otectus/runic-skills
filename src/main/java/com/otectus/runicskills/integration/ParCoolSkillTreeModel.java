package com.otectus.runicskills.integration;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Pure, loader-free model of ParCool's 22 Runic-managed parkour action perks, the 3 attribute
 * passives Runic Skills adds alongside them, and the verified ParCool 3.4.3.3 action mapping.
 *
 * <p>The 22 action nodes mirror {@code data/parcool/parcool/skilltree/{crawl,hang,runs}.json}
 * from ParCool 4.x 1-to-1 so tree dependencies, cascading disables, prerequisite checks, and
 * 3.4.3.3 action-class mappings can be unit-tested without Minecraft. ParCool 3.4.3.3 has no
 * native Skill Tree; Runic Skills provides optional action gating using the same stable perk IDs,
 * leaving {@code parcool_castaway} and {@code parcool_fast_run_speed} dormant on 3.4.3.3 because
 * those capabilities were introduced in ParCool 4.0.
 */
public final class ParCoolSkillTreeModel {

    public record Node(
            String actionPath,
            String perkId,
            @Nullable String parentPerkId,
            String skillName,
            int defaultRequiredLevel
    ) {}

    public static final Set<String> PASSIVE_IDS = Set.of(
            "parcool_max_stamina",
            "parcool_stamina_recovery",
            "parcool_fast_run_speed"
    );

    public static final Set<String> STAMINA_PASSIVE_IDS = Set.of(
            "parcool_max_stamina",
            "parcool_stamina_recovery"
    );

    /** Perk IDs that have no corresponding native action in ParCool 3.4.3.3 and stay dormant there. */
    public static final Set<String> V3_UNAVAILABLE_PERK_IDS = Set.of(
            "parcool_castaway"
    );

    /** Passive IDs that have no safe per-player attribute in ParCool 3.4.3.3 and stay dormant there. */
    public static final Set<String> V3_UNAVAILABLE_PASSIVE_IDS = Set.of(
            "parcool_fast_run_speed"
    );

    /** Non-tree actions in ParCool 3.4.3.3 that remain natively ungated (matching v4 needLearning=false). */
    public static final Set<String> V3_UNGATED_ACTION_CLASSES = Set.of(
            "RideZipline",
            "QuickTurn"
    );

    /**
     * Verified mapping from ParCool 3.4.3.3 {@code com.alrex.parcool.common.action.impl.*} simple
     * class names to canonical Runic Skills {@code parcool_*} perk IDs.
     *
     * <ul>
     *   <li>14 direct class-name equivalents ({@code Crawl} .. {@code HorizontalWallRun}).</li>
     *   <li>6 verified 3.x-to-4.x renames ({@code ClingToCliff} -> {@code parcool_hang_on},
     *       {@code WallSlide} -> {@code parcool_slide_down}, {@code ClimbPoles} -> {@code parcool_pole_climb},
     *       {@code Flipping} -> {@code parcool_trick_jump}, {@code CatLeap} -> {@code parcool_long_jump},
     *       {@code VerticalWallRun} -> {@code parcool_wall_run}).</li>
     *   <li>{@code JumpFromBar} -> {@code parcool_hang_down} (horizontal-bar leap during {@code HangDown},
     *       folded into {@code HangDown} in ParCool 4.0; distinct from 4.0's cliff-edge {@code Castaway}).</li>
     *   <li>{@code BreakfallReady}, {@code Roll}, {@code Tap} -> {@code parcool_breakfall} (composite 3.x
     *       landing and fall-damage mitigation pipeline).</li>
     * </ul>
     */
    public static final Map<String, String> V3_ACTION_CLASS_TO_PERK_ID;

    private static final List<Node> NODES = List.of(
            // Crawl tree (4)
            new Node("crawl", "parcool_crawl", null, "dexterity", 2),
            new Node("hide_in_block", "parcool_hide_in_block", "parcool_crawl", "dexterity", 6),
            new Node("charge_jump", "parcool_charge_jump", "parcool_crawl", "strength", 6),
            new Node("slide", "parcool_slide", "parcool_crawl", "dexterity", 8),

            // Hang tree (5)
            new Node("hang_on", "parcool_hang_on", null, "endurance", 2),
            new Node("slide_down", "parcool_slide_down", "parcool_hang_on", "endurance", 6),
            new Node("hang_down", "parcool_hang_down", "parcool_hang_on", "endurance", 8),
            new Node("climb_up", "parcool_climb_up", "parcool_hang_on", "endurance", 10),
            new Node("pole_climb", "parcool_pole_climb", "parcool_climb_up", "endurance", 14),

            // Runs tree (13)
            new Node("fast_run", "parcool_fast_run", null, "dexterity", 2),
            new Node("fast_swim", "parcool_fast_swim", "parcool_fast_run", "constitution", 5),
            new Node("trick_jump", "parcool_trick_jump", "parcool_fast_run", "dexterity", 5),
            new Node("vault", "parcool_vault", "parcool_fast_run", "dexterity", 6),
            new Node("dive", "parcool_dive", "parcool_fast_run", "dexterity", 6),
            new Node("wall_jump", "parcool_wall_jump", "parcool_fast_run", "dexterity", 8),
            new Node("long_jump", "parcool_long_jump", "parcool_trick_jump", "strength", 10),
            new Node("breakfall", "parcool_breakfall", "parcool_vault", "dexterity", 12),
            new Node("skydive", "parcool_skydive", "parcool_dive", "dexterity", 12),
            new Node("dodge", "parcool_dodge", "parcool_trick_jump", "dexterity", 14),
            new Node("wall_run", "parcool_wall_run", "parcool_wall_jump", "dexterity", 14),
            new Node("horizontal_wall_run", "parcool_horizontal_wall_run", "parcool_fast_run", "dexterity", 16),
            new Node("castaway", "parcool_castaway", "parcool_wall_run", "dexterity", 18)
    );

    private static final Map<String, Node> BY_ACTION_PATH;
    private static final Map<String, Node> BY_PERK_ID;
    private static final Map<String, List<String>> CHILDREN_BY_PERK_ID;

    static {
        Map<String, Node> byAction = new LinkedHashMap<>();
        Map<String, Node> byPerk = new LinkedHashMap<>();
        Map<String, List<String>> children = new HashMap<>();
        for (Node node : NODES) {
            if (byAction.put(node.actionPath(), node) != null) {
                throw new IllegalStateException("Duplicate ParCool actionPath: " + node.actionPath());
            }
            if (byPerk.put(node.perkId(), node) != null) {
                throw new IllegalStateException("Duplicate ParCool perkId: " + node.perkId());
            }
            if (node.parentPerkId() != null) {
                children.computeIfAbsent(node.parentPerkId(), k -> new ArrayList<>()).add(node.perkId());
            }
        }
        BY_ACTION_PATH = Collections.unmodifiableMap(byAction);
        BY_PERK_ID = Collections.unmodifiableMap(byPerk);
        Map<String, List<String>> immutableChildren = new HashMap<>();
        for (Map.Entry<String, List<String>> e : children.entrySet()) {
            immutableChildren.put(e.getKey(), List.copyOf(e.getValue()));
        }
        CHILDREN_BY_PERK_ID = Collections.unmodifiableMap(immutableChildren);

        Map<String, String> v3 = new LinkedHashMap<>();
        v3.put("Crawl", "parcool_crawl");
        v3.put("HideInBlock", "parcool_hide_in_block");
        v3.put("ChargeJump", "parcool_charge_jump");
        v3.put("Slide", "parcool_slide");
        v3.put("ClingToCliff", "parcool_hang_on");
        v3.put("WallSlide", "parcool_slide_down");
        v3.put("HangDown", "parcool_hang_down");
        v3.put("JumpFromBar", "parcool_hang_down");
        v3.put("ClimbUp", "parcool_climb_up");
        v3.put("ClimbPoles", "parcool_pole_climb");
        v3.put("FastRun", "parcool_fast_run");
        v3.put("FastSwim", "parcool_fast_swim");
        v3.put("Flipping", "parcool_trick_jump");
        v3.put("Vault", "parcool_vault");
        v3.put("Dive", "parcool_dive");
        v3.put("WallJump", "parcool_wall_jump");
        v3.put("CatLeap", "parcool_long_jump");
        v3.put("BreakfallReady", "parcool_breakfall");
        v3.put("Roll", "parcool_breakfall");
        v3.put("Tap", "parcool_breakfall");
        v3.put("SkyDive", "parcool_skydive");
        v3.put("Dodge", "parcool_dodge");
        v3.put("VerticalWallRun", "parcool_wall_run");
        v3.put("HorizontalWallRun", "parcool_horizontal_wall_run");
        for (String perkId : v3.values()) {
            if (!BY_PERK_ID.containsKey(perkId)) {
                throw new IllegalStateException("Unknown v3 mapped perkId: " + perkId);
            }
        }
        V3_ACTION_CLASS_TO_PERK_ID = Collections.unmodifiableMap(v3);
    }

    private ParCoolSkillTreeModel() {
    }

    public static List<Node> all() {
        return NODES;
    }

    @Nullable
    public static Node byActionPath(@Nullable String actionPath) {
        return actionPath == null ? null : BY_ACTION_PATH.get(actionPath);
    }

    @Nullable
    public static Node byPerkId(@Nullable String perkId) {
        return perkId == null ? null : BY_PERK_ID.get(perkId);
    }

    public static boolean isParCoolPerk(@Nullable String perkId) {
        return perkId != null && BY_PERK_ID.containsKey(perkId);
    }

    public static boolean isParCoolPassive(@Nullable String passiveId) {
        return passiveId != null && PASSIVE_IDS.contains(passiveId);
    }

    public static boolean isParCoolStaminaPassive(@Nullable String passiveId) {
        return passiveId != null && STAMINA_PASSIVE_IDS.contains(passiveId);
    }

    public static boolean isV3PerkSupported(@Nullable String perkId) {
        return isParCoolPerk(perkId) && !V3_UNAVAILABLE_PERK_IDS.contains(perkId);
    }

    public static boolean isV3PassiveSupported(@Nullable String passiveId) {
        return isParCoolPassive(passiveId) && !V3_UNAVAILABLE_PASSIVE_IDS.contains(passiveId);
    }

    public static boolean isV3UngatedActionClass(@Nullable String simpleClassName) {
        return simpleClassName != null && V3_UNGATED_ACTION_CLASSES.contains(simpleClassName);
    }

    @Nullable
    public static String v3PerkIdForActionClassSimpleName(@Nullable String simpleClassName) {
        return simpleClassName == null ? null : V3_ACTION_CLASS_TO_PERK_ID.get(simpleClassName);
    }

    @Nullable
    public static String parentPerkId(@Nullable String perkId) {
        Node node = byPerkId(perkId);
        return node != null ? node.parentPerkId() : null;
    }

    /**
     * Direct and transitive child perk IDs of {@code perkId}, in breadth-first order.
     */
    public static List<String> descendantPerkIds(@Nullable String perkId) {
        if (perkId == null || !BY_PERK_ID.containsKey(perkId)) return List.of();
        List<String> result = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        visited.add(perkId);
        Deque<String> queue = new ArrayDeque<>(CHILDREN_BY_PERK_ID.getOrDefault(perkId, List.of()));
        while (!queue.isEmpty()) {
            String next = queue.poll();
            if (!visited.add(next)) continue;
            result.add(next);
            queue.addAll(CHILDREN_BY_PERK_ID.getOrDefault(next, List.of()));
        }
        return List.copyOf(result);
    }

    /**
     * Returns the nearest missing ancestor perk ID when walking from {@code perkId}'s parent toward
     * the tree root, or {@code null} when every prerequisite is satisfied (or {@code perkId} is a root).
     */
    @Nullable
    public static String missingPrerequisitePerkId(Predicate<String> isActive, @Nullable String perkId) {
        if (isActive == null || perkId == null) return null;
        Set<String> seen = new HashSet<>();
        String current = parentPerkId(perkId);
        while (current != null && seen.add(current)) {
            if (!isActive.test(current)) {
                return current;
            }
            current = parentPerkId(current);
        }
        return null;
    }

    /**
     * True if {@code perkId} is active and (when {@code enforcePrerequisites} is true) every
     * ancestor up to the tree root is also active.
     */
    public static boolean isNodeChainActive(Predicate<String> isActive, @Nullable String perkId, boolean enforcePrerequisites) {
        if (isActive == null || perkId == null) return false;
        if (!isActive.test(perkId)) return false;
        if (!enforcePrerequisites) return true;
        return missingPrerequisitePerkId(isActive, perkId) == null;
    }
}

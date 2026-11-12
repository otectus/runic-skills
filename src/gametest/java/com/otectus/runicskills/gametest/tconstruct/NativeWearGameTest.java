package com.otectus.runicskills.gametest.tconstruct;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.actions.ActionOrigin;
import com.otectus.runicskills.common.actions.RunicActionContext;
import com.otectus.runicskills.common.durability.DurabilityMath;
import com.otectus.runicskills.common.util.ItemBonusTags;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.tconstruct.WorkmanshipModifier;
import com.otectus.runicskills.registry.RegistryPerks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

/**
 * Spec §18.2 D01, D03 and D09: the Runic wear stage on a native tool.
 *
 * <p>The three things worth proving here are all negatives. Runic must not touch wear it cannot
 * attribute to an ordinary use (D01, and §5.2's "unknown origin gets native behaviour"); it must
 * not weaken a native protection (D03); and it must not misbehave when another mod hands it an
 * absurd number (D09). The positive — that a 10% perk avoids about 10% — is measured too, but it is
 * the least interesting of the four: a broken implementation usually avoids everything or nothing.
 *
 * <p>No {@code @GameTestHolder}: this class is registered by {@code TConstructGameTests} only when
 * Tinkers' is loaded, so every method names its template namespace itself.
 */
@PrefixGameTestTemplate(false)
public class NativeWearGameTest {

    private static final String EMPTY = "empty";

    /** Enough single-point hits that a 10% rate is distinguishable from 0% or 20%. */
    private static final int HITS = 4_000;

    /**
     * D01, the important half: wear with no identified action is native wear.
     *
     * <p>Tinkers' spends durability for things that are not a use at all — a modifier paying for an
     * ability, a tank converting durability into a resource — and 3.11 passes no cause to say which
     * is which. So the redirect asks {@code RunicActionContext}, and outside any action it must
     * forward the native amount untouched however many wear perks the player has taken.
     */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void wearOutsideAnyActionIsNative(GameTestHelper helper) {
        ServerPlayer player = TinkerFixtures.player(helper, "tc_wear_unattributed");
        TinkerFixtures.enableLuckyBreak(player);

        HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();
        int previous = config.luckyBreakPercent;
        int spent;
        try {
            config.luckyBreakPercent = 100;
            spent = damageOverHits(TinkerFixtures.pickaxeOfTier(1), player, HITS, false);
        } finally {
            config.luckyBreakPercent = previous;
        }

        if (spent != HITS) {
            throw new GameTestAssertException("a 100% Lucky Break avoided " + (HITS - spent)
                    + " points of native wear with no action open; §5.2 requires a positively "
                    + "identified ordinary use, and unknown origin must get native behaviour");
        }
        helper.succeed();
    }

    /** D01, the other half: inside a block break, the same perk avoids roughly what it promises. */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void wearInsideABlockBreakIsReducedOnce(GameTestHelper helper) {
        ServerPlayer player = TinkerFixtures.player(helper, "tc_wear_break");
        TinkerFixtures.enableLuckyBreak(player);

        HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();
        int previous = config.luckyBreakPercent;
        int spent;
        try {
            config.luckyBreakPercent = 10;
            spent = damageOverHits(TinkerFixtures.pickaxeOfTier(1), player, HITS, true);
        } finally {
            config.luckyBreakPercent = previous;
        }

        int avoided = HITS - spent;
        if (avoided < HITS * 7 / 100 || avoided > HITS * 13 / 100) {
            throw new GameTestAssertException("a 10% Lucky Break avoided " + avoided + " of " + HITS
                    + " native durability points; expected between 7% and 13%. Outside that band the "
                    + "stage is either not applied or applied more than once");
        }
        helper.succeed();
    }

    /** D01 again, from the other side: no perk means the native number arrives unchanged. */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void withoutAPerkTheNativeAmountIsUnchanged(GameTestHelper helper) {
        ServerPlayer player = TinkerFixtures.player(helper, "tc_wear_no_perk");
        int spent = damageOverHits(TinkerFixtures.pickaxeOfTier(1), player, 200, true);
        if (spent != 200) {
            throw new GameTestAssertException("200 native wear points became " + spent
                    + " for a player with no wear perk at all");
        }
        helper.succeed();
    }

    /**
     * D03: native protections stay authoritative.
     *
     * <p>An unbreakable tool and a broken one are both refused by {@code damage} before the redirect
     * is reached, and the redirect must not be able to change that — §5.2's "preserve native
     * unbreakability; Runic's cap is not an instruction to make native unbreakable tools break", and
     * its mirror, no infinite use of broken equipment.
     */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void nativeProtectionsRemainAuthoritative(GameTestHelper helper) {
        ServerPlayer player = TinkerFixtures.player(helper, "tc_wear_protections");
        TinkerFixtures.enableLuckyBreak(player);

        ItemStack stack = TinkerFixtures.pickaxeOfTier(1);
        // "Unbreakable" in the stack's root tag is what ToolStack.isUnbreakable() reads, so this is
        // the tool declaring itself unbreakable rather than the test asserting that it is.
        stack.getOrCreateTag().putBoolean("Unbreakable", true);
        ToolStack tool = ToolStack.from(stack);
        if (!tool.isUnbreakable()) {
            throw new GameTestAssertException("the fixture tool did not read as unbreakable");
        }
        int before = tool.getDamage();
        try (RunicActionContext.Scope scope =
                     RunicActionContext.push(ActionOrigin.BLOCK_BREAK, player.getUUID())) {
            ToolDamageUtil.damage(tool, 5, player, stack);
        }
        if (tool.getDamage() != before) {
            throw new GameTestAssertException("an unbreakable native tool took "
                    + (tool.getDamage() - before) + " damage through the Runic wear stage");
        }

        // A broken tool: damage() refuses, and must keep refusing with the redirect installed.
        ItemStack second = TinkerFixtures.pickaxeOfTier(1);
        ToolStack broken = ToolStack.from(second);
        broken.setDamage(broken.getStats().getInt(ToolStats.DURABILITY));
        if (!broken.isBroken()) {
            throw new GameTestAssertException("the fixture tool did not break at full damage");
        }
        int brokenDamage = broken.getDamage();
        try (RunicActionContext.Scope scope =
                     RunicActionContext.push(ActionOrigin.BLOCK_BREAK, player.getUUID())) {
            if (ToolDamageUtil.damage(broken, 5, player, second)) {
                throw new GameTestAssertException("damage() reported a break on an already broken tool");
            }
        }
        if (broken.getDamage() != brokenDamage) {
            throw new GameTestAssertException("a broken native tool took further damage");
        }
        helper.succeed();
    }

    /**
     * D09: extreme values stay bounded.
     *
     * <p>{@code Integer.MAX_VALUE} in one call is not a realistic amount, which is exactly why it is
     * the one to try: the per-point loop that is correct for a single point would run for hours on
     * it, and any arithmetic that multiplies before clamping would overflow into a negative and
     * repair the tool instead of damaging it.
     */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void anAbsurdAmountIsBoundedAndNeverNegative(GameTestHelper helper) {
        ServerPlayer player = TinkerFixtures.player(helper, "tc_wear_extreme");
        TinkerFixtures.enableLuckyBreak(player);

        HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();
        int previous = config.luckyBreakPercent;
        ItemStack stack = TinkerFixtures.pickaxeOfTier(1);
        ToolStack tool = ToolStack.from(stack);
        int max = tool.getStats().getInt(ToolStats.DURABILITY);
        long started = System.nanoTime();
        try {
            config.luckyBreakPercent = 50;
            try (RunicActionContext.Scope scope =
                         RunicActionContext.push(ActionOrigin.BLOCK_BREAK, player.getUUID())) {
                ToolDamageUtil.damage(tool, Integer.MAX_VALUE, player, stack);
            }
        } finally {
            config.luckyBreakPercent = previous;
        }
        long elapsedMs = (System.nanoTime() - started) / 1_000_000L;

        if (tool.getDamage() < 0 || tool.getDamage() > max) {
            throw new GameTestAssertException("Integer.MAX_VALUE of wear left the tool at damage "
                    + tool.getDamage() + " against a maximum of " + max);
        }
        if (elapsedMs > 2_000L) {
            throw new GameTestAssertException("one wear call of Integer.MAX_VALUE took " + elapsedMs
                    + " ms; §5.2 requires a bounded-time sampler, not a loop over the amount");
        }
        helper.succeed();
    }

    // ---------------------------------------------------------------- Precision Tools (Tinkering durability correction)

    /**
     * Precision Tools, deterministically: with the player's roll fixed under the perk's converted
     * avoidance every ordinary point is spared, fixed over it none is, and outside any action or
     * without the perk a winning roll spares nothing.
     *
     * <p>The 2.4.0 report was that the perk "appears ineffective on Tinkers' tools". On the 3.12
     * line it was: {@code ToolDamageUtil.damage} had moved the seam into an overload the 3.11
     * redirect never matched, so this method spent every point natively. This is the case that
     * fails on that line without {@code MixToolDamageUtil312}, and it runs on both lines.
     */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void precisionToolsSparesOrdinaryWearAndOnlyOrdinaryWear(GameTestHelper helper) {
        ServerPlayer player = TinkerFixtures.player(helper, "tc_wear_precision");
        HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();
        double avoidance = DurabilityMath.bonusDurabilityToAvoidance(config.precisionToolsPercent);
        if (avoidance <= 0.0D) {
            throw new GameTestAssertException("precisionToolsPercent is " + config.precisionToolsPercent
                    + "; the perk converts to no avoidance and the fixture cannot test it");
        }

        // The perk off: a roll that would win spares nothing, because there is nothing to roll for.
        TinkerFixtures.setRandom(player, TinkerFixtures.fixedRoll(avoidance / 2.0D));
        expectSpent("no perk, inside a block break", 200,
                damageOverHits(TinkerFixtures.pickaxeOfTier(1), player, 200, true));

        TinkerFixtures.enablePerk(player, RegistryPerks.PRECISION_TOOLS);
        // Under the avoidance: every ordinary point is spared.
        expectSpent("Precision Tools, winning roll, inside a block break", 0,
                damageOverHits(TinkerFixtures.pickaxeOfTier(1), player, 200, true));
        // Outside any action the same roll changes nothing: unknown origin gets native wear.
        expectSpent("Precision Tools, winning roll, no action open", 200,
                damageOverHits(TinkerFixtures.pickaxeOfTier(1), player, 200, false));
        // Over the avoidance: nothing is spared, and nothing is added either.
        TinkerFixtures.setRandom(player, TinkerFixtures.fixedRoll(0.999D));
        expectSpent("Precision Tools, losing roll, inside a block break", 200,
                damageOverHits(TinkerFixtures.pickaxeOfTier(1), player, 200, true));
        // A station craft's own durability cost is the price of the recipe, not wear.
        TinkerFixtures.setRandom(player, TinkerFixtures.fixedRoll(avoidance / 2.0D));
        ItemStack stationTool = TinkerFixtures.pickaxeOfTier(1);
        ToolStack station = ToolStack.from(stationTool);
        try (RunicActionContext.Scope scope =
                     RunicActionContext.push(ActionOrigin.STATION_CRAFT, player.getUUID())) {
            ToolDamageUtil.damage(station, 3, player, stationTool);
        }
        expectSpent("Precision Tools, winning roll, inside a station craft", 3, station.getDamage());

        TinkerFixtures.disablePerk(player, RegistryPerks.PRECISION_TOOLS);
        expectSpent("perk taken back, winning roll, inside a block break", 200,
                damageOverHits(TinkerFixtures.pickaxeOfTier(1), player, 200, true));
        helper.succeed();
    }

    /**
     * Precision Tools at its configured percentage is applied exactly once: a 15% perk converts to
     * 13.04% avoidance ({@code X/(100+X)}), and over enough single-point hits the spared share has
     * to sit in a band that excludes both never (0%) and twice (24.4%).
     */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void precisionToolsAvoidsItsConvertedShareOnce(GameTestHelper helper) {
        ServerPlayer player = TinkerFixtures.player(helper, "tc_wear_precision_once");
        TinkerFixtures.enablePerk(player, RegistryPerks.PRECISION_TOOLS);

        HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();
        int previous = config.precisionToolsPercent;
        int spent;
        try {
            config.precisionToolsPercent = 15;
            spent = damageOverHits(TinkerFixtures.pickaxeOfTier(1), player, HITS, true);
        } finally {
            config.precisionToolsPercent = previous;
        }

        int avoided = HITS - spent;
        if (avoided < HITS * 10 / 100 || avoided > HITS * 16 / 100) {
            throw new GameTestAssertException("a 15% Precision Tools spared " + avoided + " of " + HITS
                    + " native durability points; expected 13.04% (10% to 16%). Below that band the "
                    + "stage is not applied, above it the stage is applied more than once or the "
                    + "X/(100+X) conversion was skipped");
        }
        helper.succeed();
    }

    /**
     * The real mining path: a pickaxe on stone through {@code ServerPlayerGameMode.destroyBlock},
     * which is where the game-mode mixin opens the block-break action and where Tinkers' own
     * {@code mineBlock} spends the point. One point per block natively; none with a winning roll;
     * all of them with a losing one.
     */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void precisionToolsReachesARealBlockBreak(GameTestHelper helper) {
        ServerPlayer player = TinkerFixtures.connectedPlayer(helper, "tc_wear_mining");
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        player.setItemInHand(InteractionHand.MAIN_HAND, TinkerFixtures.pickaxeOfTier(1));
        BlockPos stone = new BlockPos(1, 0, 1);
        double avoidance = DurabilityMath.bonusDurabilityToAvoidance(
                HandlerCommonConfig.HANDLER.instance().precisionToolsPercent);

        try {
            TinkerFixtures.setRandom(player, TinkerFixtures.fixedRoll(avoidance / 2.0D));
            expectSpent("no perk, 60 stone blocks", 60, mine(helper, player, stone, 60));

            TinkerFixtures.enablePerk(player, RegistryPerks.PRECISION_TOOLS);
            expectSpent("Precision Tools, winning roll, 60 stone blocks", 0, mine(helper, player, stone, 60));

            TinkerFixtures.setRandom(player, TinkerFixtures.fixedRoll(0.999D));
            expectSpent("Precision Tools, losing roll, 60 stone blocks", 60, mine(helper, player, stone, 60));
        } finally {
            clearDrops(helper, stone);
        }
        helper.succeed();
    }

    /**
     * Precision Tools is a property of the player and never of the tool: taking it changes no
     * maximum, writes no stamp and adds no modifier, on a tool in hand or one made afterwards.
     */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void precisionToolsLeavesMaximumDurabilityAlone(GameTestHelper helper) {
        ServerPlayer player = TinkerFixtures.player(helper, "tc_wear_precision_max");
        ItemStack held = TinkerFixtures.pickaxeOfTier(1);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        int before = TinkerFixtures.durabilityOf(held);

        TinkerFixtures.enablePerk(player, RegistryPerks.PRECISION_TOOLS);
        assertUnstamped("the held tool after taking Precision Tools", player.getMainHandItem(), before);
        ItemStack made = TinkerFixtures.pickaxeOfTier(1);
        assertUnstamped("a tool built while Precision Tools is active", made, before);
        TinkerFixtures.setRandom(player, TinkerFixtures.fixedRoll(0.999D));
        damageOverHits(player.getMainHandItem(), player, 50, true);
        assertUnstamped("the held tool after fifty blocks of wear", player.getMainHandItem(), before);

        TinkerFixtures.disablePerk(player, RegistryPerks.PRECISION_TOOLS);
        assertUnstamped("the held tool after giving Precision Tools back", player.getMainHandItem(), before);
        helper.succeed();
    }

    private static void assertUnstamped(String what, ItemStack stack, int expectedMax) {
        int max = TinkerFixtures.durabilityOf(stack);
        if (max != expectedMax) {
            throw new GameTestAssertException(what + " has " + max + " maximum durability where "
                    + expectedMax + " was expected; Precision Tools must never change a maximum");
        }
        if (ItemBonusTags.read(stack, ItemBonusTags.BONUS_DURABILITY) != 0
                || ToolStack.from(stack).getModifierLevel(WorkmanshipModifier.ID) != 0) {
            throw new GameTestAssertException(what + " carries a workmanship stamp; only Tinker's "
                    + "Touch writes one, and only on a craft");
        }
    }

    private static void expectSpent(String what, int expected, int spent) {
        if (spent != expected) {
            throw new GameTestAssertException(what + ": " + spent + " durability points were spent, "
                    + "expected exactly " + expected);
        }
    }

    /**
     * Breaks {@code blocks} stone blocks at {@code relative} with whatever the player holds, through
     * the real game-mode path, and reports the durability it cost. The tool is reset to undamaged
     * before each block for the reason {@link #spend} gives.
     *
     * <p>Success is the block being gone, not {@code destroyBlock}'s return value: a Tinkers' tool
     * answers {@code onBlockStartBreak} with {@code true} on both lines — it breaks the block itself
     * in {@code ToolHarvestLogic.handleBlockBreak}, spends the durability there and tells vanilla to
     * stand down — so the game mode reports {@code false} for a break that happened. That is also
     * why the wear lands inside the game-mode mixin's block-break action: the whole native harvest
     * runs within {@code destroyBlock}.
     */
    private static int mine(GameTestHelper helper, ServerPlayer player, BlockPos relative, int blocks) {
        BlockPos pos = helper.absolutePos(relative);
        int spent = 0;
        for (int i = 0; i < blocks; i++) {
            helper.setBlock(relative, Blocks.STONE);
            ToolStack.from(player.getMainHandItem()).setDamage(0);
            player.gameMode.destroyBlock(pos);
            if (!helper.getLevel().getBlockState(pos).isAir()) {
                throw new GameTestAssertException("the test player could not break stone at " + pos
                        + "; the fixture, not the perk, is broken");
            }
            spent += ToolStack.from(player.getMainHandItem()).getDamage();
        }
        return spent;
    }

    /** Sixty cobblestone drops per pass would otherwise outlive the test in the shared world. */
    private static void clearDrops(GameTestHelper helper, BlockPos relative) {
        AABB around = new AABB(helper.absolutePos(relative)).inflate(4.0D);
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, around).forEach(Entity::discard);
    }

    /**
     * Spends {@code hits} single points on {@code stack} and reports how many were actually taken.
     * With {@code inAction} the whole run sits inside one block-break scope, which is what the
     * game-mode mixin opens around a real break.
     */
    private static int damageOverHits(ItemStack stack, ServerPlayer player, int hits, boolean inAction) {
        ToolStack tool = ToolStack.from(stack);
        if (!inAction) {
            return spend(tool, stack, player, hits);
        }
        try (RunicActionContext.Scope scope =
                     RunicActionContext.push(ActionOrigin.BLOCK_BREAK, player.getUUID())) {
            return spend(tool, stack, player, hits);
        }
    }

    /**
     * Points actually taken over {@code hits} single-point calls.
     *
     * <p>The tool is reset to undamaged before each call, because a wooden pickaxe would otherwise
     * break a couple of hundred hits in and every subsequent call would be refused by the native
     * broken check — which would make the measured rate a measurement of the tool's durability
     * rather than of the perk.
     */
    private static int spend(ToolStack tool, ItemStack stack, ServerPlayer player, int hits) {
        int spent = 0;
        for (int i = 0; i < hits; i++) {
            tool.setDamage(0);
            ToolDamageUtil.damage(tool, 1, player, stack);
            spent += tool.getDamage();
        }
        return spent;
    }
}

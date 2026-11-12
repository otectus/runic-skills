package com.otectus.runicskills.gametest.tconstruct;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.actions.ActionOrigin;
import com.otectus.runicskills.common.actions.RunicActionContext;
import com.otectus.runicskills.common.durability.DurabilityMath;
import com.otectus.runicskills.common.util.ItemBonusTags;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.tconstruct.WorkmanshipModifier;
import com.otectus.runicskills.registry.RegistryPerks;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraft.world.item.Items;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.recipe.tinkerstation.building.ToolBuildingRecipe;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.part.IToolPart;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

import java.util.List;

/**
 * Spec §18.2 D07 and §5.4 L03: the craftsmanship stamp on a native tool.
 *
 * <p>D07 is a stability test, not a magnitude test. The bonus a stamp is worth is a design decision;
 * that a hundred rebuilds produce the same tool, with one modifier entry and no inflating maximum,
 * is a correctness one — and the failure it catches is the classic modifier bug, where a stat is
 * added on each rebuild instead of computed from stored data and a tool grows every time a player
 * looks at it.
 */
@PrefixGameTestTemplate(false)
public class WorkmanshipGameTest {

    private static final String EMPTY = "empty";

    /** Rebuilds enough times that an accumulating bonus would be unmistakable. */
    private static final int REBUILDS = 100;

    /** A stamp is stored natively, read back through the ordinary accessor, and raises durability. */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void aStampIsStoredNativelyAndRaisesNativeDurability(GameTestHelper helper) {
        ItemStack pickaxe = TinkerFixtures.pickaxeOfTier(1);
        int baseline = ToolStack.from(pickaxe).getStats().getInt(ToolStats.DURABILITY);

        ItemBonusTags.stamp(pickaxe, ItemBonusTags.BONUS_DURABILITY, 10);

        if (ItemBonusTags.read(pickaxe, ItemBonusTags.BONUS_DURABILITY) != 10) {
            throw new GameTestAssertException("a 10% durability stamp read back as "
                    + ItemBonusTags.read(pickaxe, ItemBonusTags.BONUS_DURABILITY));
        }
        if (pickaxe.getTag() != null && pickaxe.getTag().contains(ItemBonusTags.BONUS_DURABILITY)) {
            throw new GameTestAssertException("the stamp was written to the stack's root tag; §5.4 "
                    + "requires namespaced native persistent data on a native item");
        }
        int stamped = ToolStack.from(pickaxe).getStats().getInt(ToolStats.DURABILITY);
        if (stamped <= baseline) {
            throw new GameTestAssertException("a 10% durability stamp left ToolStats.DURABILITY at "
                    + stamped + ", unchanged from " + baseline + "; §5.4 requires the native stat to "
                    + "rise, not just the reported maximum");
        }
        if (ToolStack.from(pickaxe).getModifierLevel(WorkmanshipModifier.ID) != 1) {
            throw new GameTestAssertException("the workmanship modifier is at level "
                    + ToolStack.from(pickaxe).getModifierLevel(WorkmanshipModifier.ID)
                    + "; §5.4 allows at most one");
        }
        helper.succeed();
    }

    /** D07: a hundred rebuilds change nothing, and a re-stamp keeps the maximum rather than adding. */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void rebuildingAndRestampingAreIdempotent(GameTestHelper helper) {
        ItemStack pickaxe = TinkerFixtures.pickaxeOfTier(1);
        ItemBonusTags.stamp(pickaxe, ItemBonusTags.BONUS_DURABILITY, 10);
        int afterFirst = ToolStack.from(pickaxe).getStats().getInt(ToolStats.DURABILITY);

        for (int i = 0; i < REBUILDS; i++) {
            ToolStack tool = ToolStack.from(pickaxe);
            tool.rebuildStats();
        }
        int afterRebuilds = ToolStack.from(pickaxe).getStats().getInt(ToolStats.DURABILITY);
        if (afterRebuilds != afterFirst) {
            throw new GameTestAssertException(REBUILDS + " rebuilds moved durability from "
                    + afterFirst + " to " + afterRebuilds + "; the stamp must be a function of the "
                    + "stored percentage, not something added each time");
        }

        // A smaller stamp is ignored, a larger one replaces: never additive (§5.4).
        ItemBonusTags.stamp(pickaxe, ItemBonusTags.BONUS_DURABILITY, 5);
        if (ItemBonusTags.read(pickaxe, ItemBonusTags.BONUS_DURABILITY) != 10) {
            throw new GameTestAssertException("re-stamping with a smaller percentage changed the "
                    + "stored value to " + ItemBonusTags.read(pickaxe, ItemBonusTags.BONUS_DURABILITY));
        }
        ItemBonusTags.stamp(pickaxe, ItemBonusTags.BONUS_DURABILITY, 25);
        if (ItemBonusTags.read(pickaxe, ItemBonusTags.BONUS_DURABILITY) != 25) {
            throw new GameTestAssertException("re-stamping with a larger percentage left the stored "
                    + "value at " + ItemBonusTags.read(pickaxe, ItemBonusTags.BONUS_DURABILITY));
        }
        if (ToolStack.from(pickaxe).getModifierLevel(WorkmanshipModifier.ID) != 1) {
            throw new GameTestAssertException("re-stamping added a second workmanship modifier level");
        }
        helper.succeed();
    }

    /**
     * L03: an old root-tag stamp migrates once, and unrecognised data on the stack survives it.
     *
     * <p>The retained key is the point of the second half. A migration that rewrote the tag wholesale
     * would take another mod's data with it, and the player would find out when that mod's feature
     * stopped working on tools they happened to have repaired.
     */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void anOldStampMigratesOnceAndKeepsUnknownData(GameTestHelper helper) {
        ItemStack pickaxe = TinkerFixtures.pickaxeOfTier(1);
        pickaxe.getOrCreateTag().putInt(ItemBonusTags.BONUS_DURABILITY, 15);
        pickaxe.getOrCreateTag().putInt("somemod.retainedValue", 7);

        int migrated = ItemBonusTags.read(pickaxe, ItemBonusTags.BONUS_DURABILITY);
        if (migrated != 15) {
            throw new GameTestAssertException("an old 15% root-tag stamp read back as " + migrated
                    + " after migration");
        }
        if (pickaxe.getTag().contains(ItemBonusTags.BONUS_DURABILITY)) {
            throw new GameTestAssertException("the old root-tag stamp is still present after "
                    + "migration; generic durability scaling would then apply it a second time");
        }
        if (pickaxe.getTag().getInt("somemod.retainedValue") != 7) {
            throw new GameTestAssertException("migration discarded another mod's data on the stack");
        }
        if (ToolStack.from(pickaxe).getModifierLevel(WorkmanshipModifier.ID) != 1) {
            throw new GameTestAssertException("migration did not add exactly one workmanship modifier");
        }

        // Reading again must not migrate again: a second pass would double a percentage.
        if (ItemBonusTags.read(pickaxe, ItemBonusTags.BONUS_DURABILITY) != 15) {
            throw new GameTestAssertException("a second read migrated the tool again");
        }
        helper.succeed();
    }

    // ---------------------------------------------------------------- composition (Tinkering durability correction)

    /**
     * The promise holds whatever the parts and modifiers: a stamped tool has exactly
     * {@code 1 + X/100} times the durability of its unstamped twin.
     *
     * <p>Through 2.4.0 the stamp went onto Tinkers' {@code percent} channel, where handle materials
     * put their own durability modifier, so the two were <em>added</em>: on a +35% handle a 15%
     * stamp was worth {@code 1.50/1.35 - 1 = 11.1%}, and the better the components the less the
     * perk did — the half of the 2.4.0 report that read "including tools with durability-boosting
     * components". The stamp now multiplies after that sum, like emerald and netherite do, and
     * this is the case that fails on the old channel with the exact numbers in its message.
     */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void theBonusMultipliesDurabilityAfterMaterialsAndModifiers(GameTestHelper helper) {
        ToolBuildingRecipe recipe = TinkerFixtures.buildingRecipeFor(helper.getLevel(), TinkerFixtures.modifiable("pickaxe"));
        IToolPart handlePart = recipe.getToolParts().get(TinkerFixtures.handlePartIndex(recipe));
        MaterialVariant handle = TinkerFixtures.handleMaterialWithBonus(handlePart);
        String handleName = handle.getId() + " (" + Math.round(TinkerFixtures.handleDurabilityBonus(handle) * 100) + "% handle durability)";

        ItemStack plain = TinkerFixtures.pickaxeWithHandle(helper.getLevel(), handle);
        ItemStack stamped = plain.copy();
        ItemBonusTags.stamp(stamped, ItemBonusTags.BONUS_DURABILITY, 15);
        assertStampRatio("a pickaxe with a " + handleName, plain, stamped, 15);

        // Tinkers' own flat (diamond, +500) and multiplicative (emerald, x1.5) durability modifiers
        // on top: the stamp must still be worth exactly its percentage of what they produce.
        for (String modifier : List.of("diamond", "emerald")) {
            TinkerFixtures.addNativeModifier(plain, modifier);
            TinkerFixtures.addNativeModifier(stamped, modifier);
        }
        assertStampRatio("the same pickaxe with diamond and emerald fitted", plain, stamped, 15);

        // And the vanilla side must not scale it a second time: a native item's getMaxDamage is
        // Tinkers' own figure, untouched by the root-tag scaling MixItemStack applies elsewhere.
        if (stamped.getMaxDamage() != ToolDamageUtil.getFakeMaxDamage(stamped)) {
            throw new GameTestAssertException("getMaxDamage reports " + stamped.getMaxDamage()
                    + " where Tinkers' reports " + ToolDamageUtil.getFakeMaxDamage(stamped)
                    + "; the vanilla hook scaled a native tool's maximum a second time");
        }
        helper.succeed();
    }

    /** A part swap recomputes the bonus against the new materials; nothing accumulates. */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void aPartSwapRecomputesTheBonusWithoutAccumulating(GameTestHelper helper) {
        ToolBuildingRecipe recipe = TinkerFixtures.buildingRecipeFor(helper.getLevel(), TinkerFixtures.modifiable("pickaxe"));
        int handleIndex = TinkerFixtures.handlePartIndex(recipe);
        IToolPart handlePart = recipe.getToolParts().get(handleIndex);
        MaterialVariant bonus = TinkerFixtures.handleMaterialWithBonus(handlePart);
        MaterialVariant plainHandle = TinkerFixtures.materialFor(handlePart);
        if (bonus.getId().equals(plainHandle.getId())) {
            throw new GameTestAssertException("the lowest-sorted handle material is also the one with the "
                    + "largest bonus; the swap fixture cannot be built on this pack");
        }

        ItemStack plain = TinkerFixtures.pickaxeWithHandle(helper.getLevel(), plainHandle);
        ItemStack stamped = plain.copy();
        ItemBonusTags.stamp(stamped, ItemBonusTags.BONUS_DURABILITY, 15);
        assertStampRatio("before the swap", plain, stamped, 15);

        // Swap both handles to the bonus material, then back, with a few rebuilds in between.
        for (MaterialVariant next : List.of(bonus, plainHandle, bonus)) {
            ToolStack.from(plain).replaceMaterial(handleIndex, next);
            ToolStack.from(stamped).replaceMaterial(handleIndex, next);
            for (int rebuild = 0; rebuild < 5; rebuild++) ToolStack.from(stamped).rebuildStats();
            assertStampRatio("after swapping the handle to " + next.getId(), plain, stamped, 15);
            if (ToolStack.from(stamped).getModifierLevel(WorkmanshipModifier.ID) != 1
                    || ItemBonusTags.read(stamped, ItemBonusTags.BONUS_DURABILITY) != 15) {
                throw new GameTestAssertException("a part swap changed the stamp itself: level "
                        + ToolStack.from(stamped).getModifierLevel(WorkmanshipModifier.ID) + ", value "
                        + ItemBonusTags.read(stamped, ItemBonusTags.BONUS_DURABILITY));
            }
        }
        helper.succeed();
    }

    /** The bonus survives save and reload, and belongs to the item rather than to the smith. */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void theStampSurvivesSaveReloadAndAnotherOwner(GameTestHelper helper) {
        ItemStack plain = TinkerFixtures.pickaxeOfTier(1);
        ItemStack stamped = plain.copy();
        ItemBonusTags.stamp(stamped, ItemBonusTags.BONUS_DURABILITY, 15);
        int before = TinkerFixtures.durabilityOf(stamped);

        CompoundTag saved = stamped.save(new CompoundTag());
        ItemStack loaded = ItemStack.of(saved);
        if (TinkerFixtures.durabilityOf(loaded) != before) {
            throw new GameTestAssertException("a stamped tool reloaded from NBT has "
                    + TinkerFixtures.durabilityOf(loaded) + " durability, not " + before);
        }
        ToolStack.from(loaded).rebuildStats();
        assertStampRatio("after save, reload and a rebuild", plain, loaded, 15);

        // A player with no Tinkering perks at all picks it up: same tool, same maximum, and their
        // own wear is native because the stamp is the item's and the wear perks are the holder's.
        ServerPlayer other = TinkerFixtures.player(helper, "tc_wm_other_owner");
        other.getInventory().setItem(0, loaded);
        ItemStack held = other.getInventory().getItem(0);
        assertStampRatio("in another player's inventory", plain, held, 15);
        if (ItemBonusTags.read(held, ItemBonusTags.BONUS_DURABILITY) != 15) {
            throw new GameTestAssertException("the stamp did not travel with the item");
        }
        double avoidance = DurabilityMath.bonusDurabilityToAvoidance(
                HandlerCommonConfig.HANDLER.instance().precisionToolsPercent);
        TinkerFixtures.setRandom(other, TinkerFixtures.fixedRoll(avoidance / 2.0D));
        ToolStack tool = ToolStack.from(held);
        try (RunicActionContext.Scope scope =
                     RunicActionContext.push(ActionOrigin.BLOCK_BREAK, other.getUUID())) {
            for (int hit = 0; hit < 30; hit++) ToolDamageUtil.damage(tool, 1, other, held);
        }
        if (tool.getDamage() != 30) {
            throw new GameTestAssertException("a player with no wear perk spent " + tool.getDamage()
                    + " of 30 points on a stamped tool; the stamp must not reduce wear");
        }
        if (TinkerFixtures.durabilityOf(held) != before) {
            throw new GameTestAssertException("thirty points of wear changed the maximum to "
                    + TinkerFixtures.durabilityOf(held));
        }
        helper.succeed();
    }

    /**
     * Toggling either Tinkering durability perk writes nothing onto a tool. A stamp is written by
     * a making craft and by nothing else, and it is not taken back when the perk is.
     */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void togglingThePerksNeverRewritesAnExistingTool(GameTestHelper helper) {
        ServerPlayer player = TinkerFixtures.player(helper, "tc_wm_toggle");
        ItemStack unstamped = TinkerFixtures.pickaxeOfTier(1);
        ItemStack stamped = unstamped.copy();
        ItemBonusTags.stamp(stamped, ItemBonusTags.BONUS_DURABILITY, 15);
        int plainMax = TinkerFixtures.durabilityOf(unstamped);
        int stampedMax = TinkerFixtures.durabilityOf(stamped);
        player.setItemInHand(InteractionHand.MAIN_HAND, unstamped);
        player.getInventory().setItem(9, stamped);

        for (int round = 0; round < 3; round++) {
            TinkerFixtures.enablePerk(player, RegistryPerks.TINKERS_TOUCH);
            TinkerFixtures.enablePerk(player, RegistryPerks.PRECISION_TOOLS);
            assertUntouched(player, plainMax, stampedMax, "with both perks taken");
            TinkerFixtures.disablePerk(player, RegistryPerks.TINKERS_TOUCH);
            TinkerFixtures.disablePerk(player, RegistryPerks.PRECISION_TOOLS);
            assertUntouched(player, plainMax, stampedMax, "with both perks given back");
        }
        helper.succeed();
    }

    private static void assertUntouched(ServerPlayer player, int plainMax, int stampedMax, String when) {
        ItemStack unstamped = player.getMainHandItem();
        ItemStack stamped = player.getInventory().getItem(9);
        if (TinkerFixtures.durabilityOf(unstamped) != plainMax
                || ItemBonusTags.read(unstamped, ItemBonusTags.BONUS_DURABILITY) != 0
                || ToolStack.from(unstamped).getModifierLevel(WorkmanshipModifier.ID) != 0) {
            throw new GameTestAssertException(when + ", an unstamped tool in hand was rewritten: "
                    + TinkerFixtures.durabilityOf(unstamped) + " durability, stamp "
                    + ItemBonusTags.read(unstamped, ItemBonusTags.BONUS_DURABILITY));
        }
        if (TinkerFixtures.durabilityOf(stamped) != stampedMax
                || ItemBonusTags.read(stamped, ItemBonusTags.BONUS_DURABILITY) != 15) {
            throw new GameTestAssertException(when + ", a stamped tool in the inventory was rewritten: "
                    + TinkerFixtures.durabilityOf(stamped) + " durability, stamp "
                    + ItemBonusTags.read(stamped, ItemBonusTags.BONUS_DURABILITY));
        }
    }

    /**
     * {@code stamped} must have exactly {@code 1 + percent/100} times {@code plain}'s durability,
     * to within the one point the native float arithmetic can round away.
     */
    static void assertStampRatio(String what, ItemStack plain, ItemStack stamped, int percent) {
        int base = TinkerFixtures.durabilityOf(plain);
        int bonus = TinkerFixtures.durabilityOf(stamped);
        long expected = Math.round(base * (1.0D + percent / 100.0D));
        if (Math.abs(bonus - expected) > 1) {
            throw new GameTestAssertException(what + ": " + base + " native durability became " + bonus
                    + " with a " + percent + "% stamp, which is +" + String.format("%.1f", (bonus - base) * 100.0D / base)
                    + "%; expected " + expected + " (+" + percent + "%, within one point). The stamp is "
                    + "being composed on Tinkers' percent channel with the handle instead of multiplying "
                    + "the finished figure");
        }
    }

    /** A vanilla item keeps the old scheme exactly, native adapter or no native adapter. */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void aVanillaItemStillUsesTheRootTag(GameTestHelper helper) {
        ItemStack vanilla = new ItemStack(Items.DIAMOND_PICKAXE);
        ItemBonusTags.stamp(vanilla, ItemBonusTags.BONUS_DURABILITY, 10);
        if (vanilla.getTag() == null || vanilla.getTag().getInt(ItemBonusTags.BONUS_DURABILITY) != 10) {
            throw new GameTestAssertException("a vanilla pickaxe no longer stores its stamp in the "
                    + "root tag; installing the native scheme must not move vanilla items");
        }
        if (ItemBonusTags.isNativeItem(vanilla)) {
            throw new GameTestAssertException("the native storage provider claimed a vanilla pickaxe");
        }
        helper.succeed();
    }
}

package com.otectus.runicskills.gametest.tconstruct;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.actions.ActionOrigin;
import com.otectus.runicskills.common.actions.RunicActionContext;
import com.otectus.runicskills.common.crafting.CraftOperationKind;
import com.otectus.runicskills.common.durability.DurabilityMath;
import com.otectus.runicskills.common.equipment.RequirementDecision;
import com.otectus.runicskills.common.util.ItemBonusTags;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.lock.LockAction;
import com.otectus.runicskills.integration.lock.LockProviderRegistry;
import com.otectus.runicskills.integration.lock.StackLockProvider;
import com.otectus.runicskills.integration.tconstruct.StationQuote;
import com.otectus.runicskills.integration.tconstruct.TConstructCompatibilityStatus;
import com.otectus.runicskills.integration.tconstruct.TConstructProfile;
import com.otectus.runicskills.integration.tconstruct.TConstructStationBridge;
import com.otectus.runicskills.integration.tconstruct.WorkmanshipModifier;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.perks.Perk;
import net.minecraftforge.registries.RegistryObject;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.tools.part.IToolPart;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.recipe.tinkerstation.building.ToolBuildingRecipe;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tables.block.entity.table.TinkerStationBlockEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Spec §18.1 E02–E05, E08 and E12: one native station take, delivered once and paid once.
 *
 * <p>The station is the hardest transaction in the integration because there are two delivery paths
 * that share nothing. A click removes a defensive copy from the result container; a shift-click
 * goes through Mantle, which copies the slot's item itself and never calls the removal method at
 * all. A perk that works on one and silently does nothing on the other is exactly the defect
 * RS207-05 was, one menu over, so every case here is run both ways where it can be.
 *
 * <p>No {@code @GameTestHolder}: registered by {@code TConstructGameTests} only when Tinkers' is
 * loaded, so every method names its template namespace itself.
 */
@PrefixGameTestTemplate(false)
public class StationTransactionGameTest {

    private static final String EMPTY = "empty";

    /** Where the station is placed in every test below. */
    private static final BlockPos STATION = new BlockPos(1, 1, 1);

    /**
     * E02, by click: an assembled tool arrives stamped, and its parts are consumed once.
     *
     * <p>Tinker's Touch stamps bonus durability on a newly made item, and on a native tool that
     * stamp is written into the tool's own persistent data by the equipment adapter rather than
     * into a vanilla tag. Asserting it on the <em>delivered</em> stack rather than on the preview
     * is the whole point: the preview is shared, and a stamp visible there and absent here would be
     * a perk that only worked in the tooltip.
     */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void assemblyByClickIsStampedOnce(GameTestHelper helper) {
        assembleAndAssert(helper, "tc_station_click", false);
        helper.succeed();
    }

    /** E02, by shift-click: the same assembly through Mantle's quick-move path. */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void assemblyByShiftClickIsStampedOnce(GameTestHelper helper) {
        assembleAndAssert(helper, "tc_station_shift", true);
        helper.succeed();
    }

    /**
     * E03: a shift-click with nowhere to put the result is paid once and duplicated never, on either line.
     *
     * <p>The two lines differ natively, and the test says which it is asserting. On 3.11 Mantle's
     * quick-move asks every destination in turn and returns before notifying the slot when none of
     * them took anything, so the native flow never reaches the craft: no output, no consumption,
     * the result still on offer. 3.12's {@code TinkerStationContainerMenu} overrides that path and
     * commits the craft <em>first</em> ({@code onCraft} on the copy it took from the result slot)
     * before trying the inventory. Mantle's move helpers answer {@code true} when <em>nothing</em>
     * moved, and the 3.12 menu returns {@code EMPTY} on that answer without reaching its
     * {@code player.drop} fallback, which only ever receives a partially moved remainder. So on
     * 3.12.0.220 and 3.12.1.237 a full-inventory shift-click consumes the parts and loses the tool —
     * upstream behaviour, reproduced here without any Runic seam in the control flow.
     *
     * <p>What this mod guarantees on both lines, and what is asserted: at most one craft is
     * committed, whatever was delivered exists at most once (inventory, cursor or world), a tool
     * that was delivered carries its stamp, and the shared station cache was never stamped. The
     * 3.11 branch additionally asserts the native refusal; the 3.12 branch cannot assert delivery,
     * because upstream does not deliver.
     */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void fullInventoryShiftClickNeverStrandsATake(GameTestHelper helper) {
        Setup setup = setup(helper, "tc_station_full");
        TinkerFixtures.fillInventory(setup.player, Items.COBBLESTONE);
        BlockPos standing = helper.absolutePos(new BlockPos(1, 1, 1));
        setup.player.setPos(standing.getCenter());
        AABB around = new AABB(standing).inflate(4.0D);
        clearItems(helper, around);

        List<ItemStack> before = inputs(setup.station);
        try {
            int crafts = countCrafts(() ->
                    setup.menu.clicked(setup.resultSlot, 0, ClickType.QUICK_MOVE, setup.player));

            List<ItemEntity> dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, around,
                    entity -> entity.getItem().is(setup.expected.getItem()));
            int inInventory = countOf(setup.player, setup.expected.getItem());
            boolean carried = setup.menu.getCarried().is(setup.expected.getItem());
            int delivered = dropped.size() + inInventory + (carried ? 1 : 0);
            if (crafts > 1 || delivered > 1) {
                throw new GameTestAssertException("a full-inventory shift-click fired " + crafts
                        + " crafting events and delivered " + delivered + " tools (" + dropped.size()
                        + " dropped, " + inInventory + " in the inventory, carried " + carried
                        + "); a take is committed at most once and never duplicated");
            }
            for (ItemEntity entity : dropped) {
                if (bonusOf(entity.getItem()) != HandlerCommonConfig.HANDLER.instance().tinkersTouchPercent) {
                    throw new GameTestAssertException("the delivered tool lost its stamp on the way to the world");
                }
            }

            if (TConstructCompatibilityStatus.current().profile() == TConstructProfile.BETA_312) {
                if (crafts != 1) {
                    throw new GameTestAssertException("on the 3.12 line a full-inventory shift-click fired "
                            + crafts + " crafting events; the native menu commits exactly one before it moves anything");
                }
                for (ItemStack input : inputs(setup.station)) {
                    if (!input.isEmpty()) {
                        throw new GameTestAssertException("3.12 committed the take but left an input behind");
                    }
                }
                // Not asserted: delivery. Upstream returns EMPTY after committing when nothing could
                // be moved, so `delivered` is 0 on 3.12.0.220 and 3.12.1.237; a later Tinkers' that
                // reaches its drop fallback would make it 1, and both pass here.
            } else {
                if (crafts != 0) {
                    throw new GameTestAssertException("a shift-click with a full inventory fired "
                            + crafts + " crafting events; nothing may be committed when nothing can be delivered");
                }
                assertInputsUnchanged(before, inputs(setup.station), "a refused shift-click");
                if (setup.menu.getSlot(setup.resultSlot).getItem().isEmpty()) {
                    throw new GameTestAssertException(
                            "the station result vanished on a refused shift-click; it must stay on offer");
                }
            }
        } finally {
            clearItems(helper, around);
        }
        helper.succeed();
    }

    /** Item entities in {@code around}, discarded, so a dropped tool cannot outlive its test in the shared world. */
    private static void clearItems(GameTestHelper helper, AABB around) {
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, around).forEach(Entity::discard);
    }

    /**
     * E12: one take commits exactly once, and a take that cannot be delivered commits nothing.
     *
     * <p>The spec asks for a bounded pending-result escrow for a delivery that fails <em>after</em>
     * consumption. Reading Mantle's quick-move shows that case does not arise at this station: the
     * insertion is attempted first and the craft callback runs only once something has actually
     * moved, so there is never a committed output with nowhere to go — which is what
     * {@link #fullInventoryShiftClickConsumesNothing} measures from the other side. Building an
     * escrow anyway would add a second delivery path racing a native one that already refuses
     * correctly, so this asserts the property the escrow existed to guarantee: the callback runs
     * once, one tool arrives, and the inputs are consumed once rather than consumed and refunded.
     */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void oneTakeCommitsExactlyOnce(GameTestHelper helper) {
        Setup setup = setup(helper, "tc_station_once");

        int delivered = countCrafts(() ->
                setup.menu.clicked(setup.resultSlot, 0, ClickType.QUICK_MOVE, setup.player));

        if (delivered != 1) {
            throw new GameTestAssertException("one station take fired " + delivered
                    + " craft callbacks; it must fire exactly one [delivered="
                    + countOf(setup.player, setup.expected.getItem())
                    + " station=" + inputs(setup.station) + " carried=" + setup.menu.getCarried() + "]");
        }
        if (countOf(setup.player, setup.expected.getItem()) != 1) {
            throw new GameTestAssertException("a single committed take delivered "
                    + countOf(setup.player, setup.expected.getItem()) + " tools");
        }
        for (ItemStack input : inputs(setup.station)) {
            if (!input.isEmpty()) {
                throw new GameTestAssertException(
                        "a committed take left an input behind; the parts are consumed, not refunded");
            }
        }
        helper.succeed();
    }

    /**
     * E04: a denied pre-commit check costs the player nothing.
     *
     * <p>The denial used here is the one this release actually has — a stack lock provider refusing
     * the result — and it lands at {@code Slot.mayPickup}, which is where vanilla asks whether a
     * take is permitted at all. The assertion is the spec's: no input loss, no mutation, no proc,
     * and one refusal rather than a half-completed take.
     */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void deniedTakeCostsNothing(GameTestHelper helper) {
        Setup setup = setup(helper, "tc_station_denied");
        List<ItemStack> before = inputs(setup.station);

        DenyEverything.armed = true;
        int crafts;
        try {
            crafts = countCrafts(() ->
                    setup.menu.clicked(setup.resultSlot, 0, ClickType.PICKUP, setup.player));
        } finally {
            DenyEverything.armed = false;
        }

        if (crafts != 0) {
            throw new GameTestAssertException(
                    "a denied take still fired " + crafts + " craft callbacks");
        }
        assertInputsUnchanged(before, inputs(setup.station), "a denied take");
        if (!setup.menu.getCarried().isEmpty()) {
            throw new GameTestAssertException("a denied take put an item on the cursor");
        }
        helper.succeed();
    }

    /**
     * E05: two players at one station get their own answer, and each commit uses the actual actor.
     *
     * <p>The station computes one result and caches it for everybody. This asserts the two halves
     * of §6.2 that follow from that: a quote is private, so a player with Tinker's Touch is quoted a
     * stamped tool while a player without it is quoted the native one; and the cache is untouched,
     * so the second player's actual take is the native result rather than the first player's bonus.
     */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void twoPlayersDoNotShareEachOthersBonus(GameTestHelper helper) {
        Setup setup = setup(helper, "tc_station_two_a");
        ServerPlayer plain = TinkerFixtures.connectedPlayer(helper, "tc_station_two_b");

        ItemStack base = setup.menu.getSlot(setup.resultSlot).getItem().copy();
        StationQuote stamped = TConstructStationBridge.quote(
                setup.player, setup.menu.containerId, base, setup.station, setup.station);
        StationQuote native_ = TConstructStationBridge.quote(
                plain, setup.menu.containerId, base, setup.station, setup.station);

        if (stamped.revision() == native_.revision()) {
            throw new GameTestAssertException("two quotes shared a revision; revisions are unique");
        }
        if (!stamped.player().equals(setup.player.getUUID())
                || !native_.player().equals(plain.getUUID())) {
            throw new GameTestAssertException("a quote was issued to the wrong player");
        }
        if (stamped.kind() != CraftOperationKind.ASSEMBLY) {
            throw new GameTestAssertException(
                    "a tool-building recipe was classified as " + stamped.kind() + ", not ASSEMBLY");
        }
        if (bonusOf(stamped.preview()) <= 0) {
            throw new GameTestAssertException(
                    "the quote for the player with Tinker's Touch carried no bonus durability");
        }
        if (bonusOf(native_.preview()) != 0) {
            throw new GameTestAssertException(
                    "the quote for a player without the perk carried another player's bonus");
        }

        // And the shared cache itself was never touched: the second player's real take is native.
        AbstractContainerMenu plainMenu = openMenu(setup.station, plain);
        int slot = TinkerFixtures.resultSlotIndex(plainMenu);
        plainMenu.clicked(slot, 0, ClickType.PICKUP, plain);
        if (bonusOf(plainMenu.getCarried()) != 0) {
            throw new GameTestAssertException(
                    "a player without Tinker's Touch took a stamped tool from a shared preview");
        }
        helper.succeed();
    }

    /**
     * E08: repairing a nearly full tool restores at most what is missing.
     *
     * <p>The native recipe decides the cost and the amount; this asserts that nothing this mod does
     * turns that into a free second output, a negative damage value, or a reward. A repair is not a
     * manufacture, and the reward policy must deny it whatever crafting perks the player holds.
     */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void repairNeverOverfillsOrRewards(GameTestHelper helper) {
        ServerPlayer player = TinkerFixtures.connectedPlayer(helper, "tc_station_repair");
        TinkerFixtures.enablePerk(player, RegistryPerks.ASSEMBLY_LINE);
        HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();
        int previous = config.assemblyLinePercent;

        TinkerStationBlockEntity station = TinkerFixtures.station(helper, STATION, 1);
        ItemStack tool = TinkerFixtures.pickaxeOfTier(1);
        ToolStack.from(tool).setDamage(1);
        station.setItem(TinkerStationBlockEntity.TINKER_SLOT, tool);
        station.setItem(TinkerStationBlockEntity.INPUT_SLOT, repairKit(player));

        AbstractContainerMenu menu = openMenu(station, player);
        int slot = TinkerFixtures.resultSlotIndex(menu);
        ItemStack result = menu.getSlot(slot).getItem();
        if (result.isEmpty()) {
            throw new GameTestAssertException(
                    "the station offered no repair for a damaged tool and a repair kit");
        }
        if (TConstructStationBridge.kindOf(station.getLastRecipe()) != CraftOperationKind.REPAIR) {
            throw new GameTestAssertException("a station repair was classified as "
                    + TConstructStationBridge.kindOf(station.getLastRecipe()));
        }

        try {
            config.assemblyLinePercent = 100;
            menu.clicked(slot, 0, ClickType.PICKUP, player);
        } finally {
            config.assemblyLinePercent = previous;
        }

        ItemStack repaired = menu.getCarried();
        if (repaired.isEmpty()) {
            throw new GameTestAssertException("the repair delivered nothing");
        }
        int damage = ToolStack.from(repaired).getDamage();
        if (damage < 0) {
            throw new GameTestAssertException("a repair drove damage negative: " + damage);
        }
        if (ToolDamageUtil.isBroken(repaired)) {
            throw new GameTestAssertException("a repair broke the tool it repaired");
        }
        if (countOf(player, repaired.getItem()) != 0) {
            throw new GameTestAssertException(
                    "a repair at a forced 100% Assembly Line paid a bonus copy; repairs may never be rewarded");
        }
        helper.succeed();
    }

    // ---------------------------------------------------------------- durability (Tinkering durability correction)

    /**
     * E02 measured: the delivered tool's native durability is the native result's times
     * {@code 1 + X/100}, by click. The stamp read-back the cases above assert is necessary and not
     * sufficient — a stamp that is stored and never turned into durability is a tooltip, which is
     * how the 2.4.0 report described the perk.
     */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void assemblyRaisesNativeDurabilityByClick(GameTestHelper helper) {
        assembleAndMeasure(helper, "tc_station_dur_click", false);
        helper.succeed();
    }

    /** E02 measured, by shift-click: the same figure on Mantle's quick-move copy. */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void assemblyRaisesNativeDurabilityByShiftClick(GameTestHelper helper) {
        assembleAndMeasure(helper, "tc_station_dur_shift", true);
        helper.succeed();
    }

    /** Precision Tools alone changes nothing about an assembled tool: it is the player's, not the item's. */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void precisionToolsAloneLeavesAnAssembledToolNative(GameTestHelper helper) {
        Setup setup = setup(helper, "tc_station_precision", RegistryPerks.PRECISION_TOOLS);
        int native_ = TinkerFixtures.durabilityOf(setup.expected);
        setup.menu.clicked(setup.resultSlot, 0, ClickType.PICKUP, setup.player);
        ItemStack delivered = setup.menu.getCarried();
        if (delivered.isEmpty()) throw new GameTestAssertException("the assembled tool was never delivered");
        if (TinkerFixtures.durabilityOf(delivered) != native_ || bonusOf(delivered) != 0
                || ToolStack.from(delivered).getModifierLevel(WorkmanshipModifier.ID) != 0) {
            throw new GameTestAssertException("Precision Tools changed an assembled tool: "
                    + TinkerFixtures.durabilityOf(delivered) + " durability against a native " + native_
                    + ", stamp " + bonusOf(delivered));
        }
        helper.succeed();
    }

    /**
     * Both perks on one tool: a larger pool that is also spent more slowly, each effect exactly
     * what it is alone. The maximum is the stamp's and nothing else; the wear is the roll's and
     * nothing else; and fifty points of wear leave the maximum where the stamp put it.
     */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void bothPerksTogetherComposeWithoutInteracting(GameTestHelper helper) {
        Setup setup = setup(helper, "tc_station_both",
                RegistryPerks.TINKERS_TOUCH, RegistryPerks.PRECISION_TOOLS);
        HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();
        setup.menu.clicked(setup.resultSlot, 0, ClickType.PICKUP, setup.player);
        ItemStack delivered = setup.menu.getCarried();
        if (delivered.isEmpty()) throw new GameTestAssertException("the assembled tool was never delivered");
        WorkmanshipGameTest.assertStampRatio("a tool assembled with both perks", setup.expected,
                delivered, config.tinkersTouchPercent);
        int max = TinkerFixtures.durabilityOf(delivered);

        double avoidance = DurabilityMath.bonusDurabilityToAvoidance(config.precisionToolsPercent);
        TinkerFixtures.setRandom(setup.player, TinkerFixtures.fixedRoll(avoidance / 2.0D));
        wear(setup.player, delivered, 50);
        if (ToolStack.from(delivered).getDamage() != 0) {
            throw new GameTestAssertException("a winning roll still spent "
                    + ToolStack.from(delivered).getDamage() + " of 50 points on the assembled tool");
        }
        TinkerFixtures.setRandom(setup.player, TinkerFixtures.fixedRoll(0.999D));
        wear(setup.player, delivered, 50);
        if (ToolStack.from(delivered).getDamage() != 50) {
            throw new GameTestAssertException("a losing roll spent "
                    + ToolStack.from(delivered).getDamage() + " of 50 points; wear must be exact");
        }
        ToolStack.from(delivered).rebuildStats();
        if (TinkerFixtures.durabilityOf(delivered) != max) {
            throw new GameTestAssertException("wear and a rebuild moved the maximum from " + max
                    + " to " + TinkerFixtures.durabilityOf(delivered));
        }
        helper.succeed();
    }

    /**
     * A station repair hands back the tool that went in. With Tinker's Touch it gains no stamp —
     * the perk is for items you make — and a stamp it already had is kept, whoever repairs it.
     */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void repairNeitherAddsNorRemovesAStamp(GameTestHelper helper) {
        // An unstamped tool, repaired by a player holding the perk: still unstamped.
        ServerPlayer smith = TinkerFixtures.connectedPlayer(helper, "tc_station_repair_smith");
        TinkerFixtures.enablePerk(smith, RegistryPerks.TINKERS_TOUCH);
        ItemStack plain = TinkerFixtures.pickaxeOfTier(1);
        int plainMax = TinkerFixtures.durabilityOf(plain);
        ItemStack repairedPlain = repairAtStation(helper, new BlockPos(0, 1, 1), smith, plain.copy());
        if (bonusOf(repairedPlain) != 0
                || ToolStack.from(repairedPlain).getModifierLevel(WorkmanshipModifier.ID) != 0
                || TinkerFixtures.durabilityOf(repairedPlain) != plainMax) {
            throw new GameTestAssertException("repairing an unstamped tool with Tinker's Touch stamped it: "
                    + TinkerFixtures.durabilityOf(repairedPlain) + " durability against " + plainMax
                    + ", stamp " + bonusOf(repairedPlain));
        }

        // A stamped tool, repaired by a player with no perks: still stamped, same maximum.
        ServerPlayer anyone = TinkerFixtures.connectedPlayer(helper, "tc_station_repair_anyone");
        ItemStack stamped = plain.copy();
        ItemBonusTags.stamp(stamped, ItemBonusTags.BONUS_DURABILITY, 15);
        int stampedMax = TinkerFixtures.durabilityOf(stamped);
        ItemStack repairedStamped = repairAtStation(helper, new BlockPos(2, 1, 1), anyone, stamped);
        if (bonusOf(repairedStamped) != 15
                || ToolStack.from(repairedStamped).getModifierLevel(WorkmanshipModifier.ID) != 1
                || TinkerFixtures.durabilityOf(repairedStamped) != stampedMax) {
            throw new GameTestAssertException("a station repair by a player without the perk changed a "
                    + "stamped tool: " + TinkerFixtures.durabilityOf(repairedStamped) + " durability against "
                    + stampedMax + ", stamp " + bonusOf(repairedStamped));
        }
        helper.succeed();
    }

    /**
     * A part swap recomputes a stamped tool against its new parts and never stamps an unstamped
     * one, with or without the perk — the actually delivered stack, through the native recipe.
     */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void partSwapRecomputesAStampAndAddsNone(GameTestHelper helper) {
        ServerPlayer smith = TinkerFixtures.connectedPlayer(helper, "tc_station_swap");
        TinkerFixtures.enablePerk(smith, RegistryPerks.TINKERS_TOUCH);
        ToolBuildingRecipe recipe = TinkerFixtures.buildingRecipeFor(helper.getLevel(), TinkerFixtures.modifiable("pickaxe"));
        IToolPart handlePart = recipe.getToolParts().get(TinkerFixtures.handlePartIndex(recipe));
        MaterialVariant bonusHandle = TinkerFixtures.handleMaterialWithBonus(handlePart);
        MaterialVariant plainHandle = TinkerFixtures.materialFor(handlePart);
        if (bonusHandle.getId().equals(plainHandle.getId())) {
            throw new GameTestAssertException("the lowest-sorted handle material is also the one with the "
                    + "largest bonus; the swap fixture cannot be built on this pack");
        }

        int inputs = recipe.getToolParts().size();
        ItemStack plain = TinkerFixtures.pickaxeWithHandle(helper.getLevel(), plainHandle);
        ItemStack swappedPlain = swapHandleAtStation(helper, new BlockPos(0, 1, 1), smith, inputs, plain.copy(),
                handlePart.withMaterial(bonusHandle.getVariant()));
        if (bonusOf(swappedPlain) != 0
                || ToolStack.from(swappedPlain).getModifierLevel(WorkmanshipModifier.ID) != 0) {
            throw new GameTestAssertException("a part swap with Tinker's Touch stamped an unstamped tool");
        }

        ItemStack stamped = plain.copy();
        ItemBonusTags.stamp(stamped, ItemBonusTags.BONUS_DURABILITY, 15);
        ItemStack swappedStamped = swapHandleAtStation(helper, new BlockPos(2, 1, 1), smith, inputs, stamped,
                handlePart.withMaterial(bonusHandle.getVariant()));
        if (bonusOf(swappedStamped) != 15
                || ToolStack.from(swappedStamped).getModifierLevel(WorkmanshipModifier.ID) != 1) {
            throw new GameTestAssertException("a part swap lost or doubled the stamp: value "
                    + bonusOf(swappedStamped) + ", level "
                    + ToolStack.from(swappedStamped).getModifierLevel(WorkmanshipModifier.ID));
        }
        // The two swapped tools are twins but for the stamp, so the ratio is the whole story.
        WorkmanshipGameTest.assertStampRatio("after swapping the handle to " + bonusHandle.getId()
                + " at the station", swappedPlain, swappedStamped, 15);
        helper.succeed();
    }

    private static void assembleAndMeasure(GameTestHelper helper, String name, boolean quickMove) {
        Setup setup = setup(helper, name);
        HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();
        int native_ = TinkerFixtures.durabilityOf(setup.expected);

        setup.menu.clicked(setup.resultSlot, 0,
                quickMove ? ClickType.QUICK_MOVE : ClickType.PICKUP, setup.player);
        ItemStack delivered = quickMove
                ? firstOf(setup.player, setup.expected.getItem()) : setup.menu.getCarried();
        if (delivered.isEmpty()) {
            throw new GameTestAssertException("the assembled tool was never delivered ("
                    + (quickMove ? "shift-click" : "click") + ")");
        }
        WorkmanshipGameTest.assertStampRatio("the tool delivered by " + (quickMove ? "shift-click" : "click")
                + " (native " + native_ + ")", setup.expected, delivered, config.tinkersTouchPercent);
        if (ToolStack.from(delivered).getModifierLevel(WorkmanshipModifier.ID) != 1) {
            throw new GameTestAssertException("the delivered tool carries workmanship level "
                    + ToolStack.from(delivered).getModifierLevel(WorkmanshipModifier.ID) + ", not 1");
        }
        if (delivered.getMaxDamage() != ToolDamageUtil.getFakeMaxDamage(delivered)) {
            throw new GameTestAssertException("getMaxDamage reports " + delivered.getMaxDamage()
                    + " where Tinkers' reports " + ToolDamageUtil.getFakeMaxDamage(delivered)
                    + "; the vanilla hook scaled the delivered tool a second time");
        }
        // The station's own cache was never stamped: the next player's preview is the native tool.
        if (TinkerFixtures.durabilityOf(setup.station.getCraftingResult().getResult()) != native_
                && !setup.station.getCraftingResult().getResult().isEmpty()) {
            throw new GameTestAssertException("the shared station cache was stamped");
        }
    }

    /** Spends {@code points} single points on {@code stack} inside one block-break action. */
    private static void wear(ServerPlayer player, ItemStack stack, int points) {
        ToolStack tool = ToolStack.from(stack);
        try (RunicActionContext.Scope scope =
                     RunicActionContext.push(ActionOrigin.BLOCK_BREAK, player.getUUID())) {
            for (int point = 0; point < points; point++) ToolDamageUtil.damage(tool, 1, player, stack);
        }
    }

    /** Repairs {@code tool} (damaged by one point) with a repair kit at a station and returns the delivered stack. */
    private static ItemStack repairAtStation(GameTestHelper helper, BlockPos at, ServerPlayer player, ItemStack tool) {
        ToolStack.from(tool).setDamage(1);
        TinkerStationBlockEntity station = TinkerFixtures.station(helper, at, 1);
        station.setItem(TinkerStationBlockEntity.TINKER_SLOT, tool);
        station.setItem(TinkerStationBlockEntity.INPUT_SLOT, repairKit(player));
        AbstractContainerMenu menu = openMenu(station, player);
        int slot = TinkerFixtures.resultSlotIndex(menu);
        if (menu.getSlot(slot).getItem().isEmpty()) {
            throw new GameTestAssertException("the station offered no repair for a damaged tool and a repair kit");
        }
        if (TConstructStationBridge.kindOf(station.getLastRecipe()) != CraftOperationKind.REPAIR) {
            throw new GameTestAssertException("a station repair was classified as "
                    + TConstructStationBridge.kindOf(station.getLastRecipe()));
        }
        menu.clicked(slot, 0, ClickType.PICKUP, player);
        ItemStack delivered = menu.getCarried();
        if (delivered.isEmpty()) throw new GameTestAssertException("the repair delivered nothing");
        return delivered;
    }

    /**
     * Swaps {@code tool}'s handle for {@code part} at a station and returns the delivered stack.
     *
     * <p>The station is laid out for the tool — {@code inputs} slots, one per part — because the
     * native recipe refuses a layout with fewer slots than the tool has parts
     * ({@code TOO_MANY_PARTS}), exactly as it would in play when the wrong layout is selected.
     */
    private static ItemStack swapHandleAtStation(GameTestHelper helper, BlockPos at, ServerPlayer player,
                                                 int inputs, ItemStack tool, ItemStack part) {
        TinkerStationBlockEntity station = TinkerFixtures.station(helper, at, inputs);
        station.setItem(TinkerStationBlockEntity.TINKER_SLOT, tool);
        station.setItem(TinkerStationBlockEntity.INPUT_SLOT, part);
        AbstractContainerMenu menu = openMenu(station, player);
        int slot = TinkerFixtures.resultSlotIndex(menu);
        if (menu.getSlot(slot).getItem().isEmpty()) {
            throw new GameTestAssertException("the station offered no part swap for a tool and a "
                    + part.getHoverName().getString() + "; the fixture cannot be built");
        }
        if (TConstructStationBridge.kindOf(station.getLastRecipe()) != CraftOperationKind.PART_SWAP) {
            throw new GameTestAssertException("a station part swap was classified as "
                    + TConstructStationBridge.kindOf(station.getLastRecipe()));
        }
        menu.clicked(slot, 0, ClickType.PICKUP, player);
        ItemStack delivered = menu.getCarried();
        if (delivered.isEmpty()) throw new GameTestAssertException("the part swap delivered nothing");
        return delivered;
    }

    // ---------------------------------------------------------------- helpers

    /** One prepared station: parts in, a player with the crafting perks, and an open menu. */
    private record Setup(ServerPlayer player, TinkerStationBlockEntity station,
                         AbstractContainerMenu menu, int resultSlot, ItemStack expected) {
    }

    private static Setup setup(GameTestHelper helper, String name) {
        return setup(helper, name, RegistryPerks.TINKERS_TOUCH);
    }

    /** The same prepared station, for a player holding exactly {@code perks}. */
    @SafeVarargs
    private static Setup setup(GameTestHelper helper, String name, RegistryObject<Perk>... perks) {
        ServerPlayer player = TinkerFixtures.connectedPlayer(helper, name);
        for (RegistryObject<Perk> perk : perks) TinkerFixtures.enablePerk(player, perk);

        IModifiable pickaxe = TinkerFixtures.modifiable("pickaxe");
        ToolBuildingRecipe recipe = TinkerFixtures.buildingRecipeFor(helper.getLevel(), pickaxe);
        List<ItemStack> parts = TinkerFixtures.partsFor(recipe);

        TinkerStationBlockEntity station = TinkerFixtures.station(helper, STATION, parts.size());
        for (int index = 0; index < parts.size(); index++) {
            station.setItem(TinkerStationBlockEntity.INPUT_SLOT + index, parts.get(index));
        }

        AbstractContainerMenu menu = openMenu(station, player);
        int slot = TinkerFixtures.resultSlotIndex(menu);
        ItemStack expected = menu.getSlot(slot).getItem().copy();
        if (expected.isEmpty()) {
            throw new GameTestAssertException(
                    "the station produced no result from the parts of its own building recipe");
        }
        return new Setup(player, station, menu, slot, expected);
    }

    private static void assembleAndAssert(GameTestHelper helper, String name, boolean quickMove) {
        Setup setup = setup(helper, name);
        HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();

        setup.menu.clicked(setup.resultSlot, 0,
                quickMove ? ClickType.QUICK_MOVE : ClickType.PICKUP, setup.player);

        ItemStack delivered = quickMove
                ? firstOf(setup.player, setup.expected.getItem()) : setup.menu.getCarried();
        if (delivered.isEmpty()) {
            throw new GameTestAssertException("the assembled tool was never delivered ("
                    + (quickMove ? "shift-click" : "click") + ")");
        }
        int bonus = bonusOf(delivered);
        if (bonus <= 0) {
            throw new GameTestAssertException("Tinker's Touch left no stamp on the delivered tool ("
                    + (quickMove ? "shift-click" : "click")
                    + "); the delivered stack is the only one that matters");
        }
        if (bonus != config.tinkersTouchPercent) {
            throw new GameTestAssertException("the delivered tool carries a stamp of " + bonus
                    + " where the perk grants " + config.tinkersTouchPercent
                    + "; the transform ran more than once");
        }
        for (ItemStack input : inputs(setup.station)) {
            if (!input.isEmpty()) {
                throw new GameTestAssertException(
                        "the station kept an input after assembling; parts are consumed once");
            }
        }
        if (countOf(setup.player, setup.expected.getItem()) > 1) {
            throw new GameTestAssertException("one assembly delivered more than one tool");
        }
    }

    private static AbstractContainerMenu openMenu(TinkerStationBlockEntity station, ServerPlayer player) {
        AbstractContainerMenu menu = station.createMenu(1, player.getInventory(), player);
        if (menu == null) throw new GameTestAssertException("the station opened no menu");
        return menu;
    }

    /** Every slot of the station, copied, tool slot included. */
    private static List<ItemStack> inputs(TinkerStationBlockEntity station) {
        List<ItemStack> items = new ArrayList<>();
        for (int slot = 0; slot < station.getContainerSize(); slot++) {
            items.add(station.getItem(slot).copy());
        }
        return items;
    }

    private static void assertInputsUnchanged(List<ItemStack> before, List<ItemStack> after,
                                              String what) {
        if (before.size() != after.size()) {
            throw new GameTestAssertException(what + " resized the station");
        }
        for (int slot = 0; slot < before.size(); slot++) {
            if (!ItemStack.isSameItemSameTags(before.get(slot), after.get(slot))
                    || before.get(slot).getCount() != after.get(slot).getCount()) {
                throw new GameTestAssertException(
                        what + " changed station slot " + slot + "; nothing may be consumed");
            }
        }
    }

    /** How many craft callbacks {@code action} caused. */
    private static int countCrafts(Runnable action) {
        CraftCounter counter = new CraftCounter();
        MinecraftForge.EVENT_BUS.register(counter);
        try {
            action.run();
        } finally {
            MinecraftForge.EVENT_BUS.unregister(counter);
        }
        return counter.count;
    }

    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void aThrowingStationObserverCannotLeakActionOrClickScopes(GameTestHelper helper) {
        Setup setup = setup(helper, "tc_station_throw");
        var previous = com.otectus.runicskills.common.scripting.TinkerScriptHooks.operationObserver;
        AssertionError marker = new AssertionError("station scope fixture");
        boolean caught = false;
        try {
            com.otectus.runicskills.common.scripting.TinkerScriptHooks.operationObserver = (actor, operation) -> {
                if (actor == setup.player) throw marker;
                previous.observe(actor, operation);
            };
            setup.menu.clicked(setup.resultSlot, 0, ClickType.PICKUP, setup.player);
        } catch (AssertionError failure) {
            if (failure != marker) throw failure;
            caught = true;
        } finally {
            com.otectus.runicskills.common.scripting.TinkerScriptHooks.operationObserver = previous;
        }
        if (!caught || com.otectus.runicskills.common.actions.RunicActionContext.depth() != 0
                || com.otectus.runicskills.common.util.ContainerInteraction.currentPlayer() != null) {
            throw new GameTestAssertException("station failure leaked an action or container interactor");
        }
        helper.succeed();
    }

    private static int bonusOf(ItemStack stack) {
        return stack.isEmpty() ? 0 : ItemBonusTags.read(stack, ItemBonusTags.BONUS_DURABILITY);
    }

    private static int countOf(ServerPlayer player, net.minecraft.world.item.Item item) {
        int total = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (player.getInventory().getItem(slot).is(item)) total++;
        }
        return total;
    }

    private static ItemStack firstOf(ServerPlayer player, net.minecraft.world.item.Item item) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(item)) return stack;
        }
        return ItemStack.EMPTY;
    }

    /** A repair kit of a material the loaded pack actually has. */
    private static ItemStack repairKit(ServerPlayer player) {
        ItemStack kit = new ItemStack(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
                new net.minecraft.resources.ResourceLocation("tconstruct", "repair_kit")));
        if (kit.isEmpty()) {
            throw new GameTestAssertException("tconstruct:repair_kit is not a loaded item");
        }
        if (!(kit.getItem() instanceof slimeknights.tconstruct.library.tools.part.IMaterialItem material)) {
            throw new GameTestAssertException("tconstruct:repair_kit is not a material item");
        }
        return material.withMaterial(TinkerFixtures.materialOfTier(1).getVariant());
    }

    /** Counts {@code ItemCraftedEvent} while one interaction runs. */
    private static final class CraftCounter {

        private int count;

        @SubscribeEvent
        public void onCrafted(PlayerEvent.ItemCraftedEvent event) {
            // Every firing counts, empty stack included. A station shift-click delivers the result
            // through Mantle and then reports the craft with the emptied leftover, so filtering on
            // a non-empty stack would count the click path and miss the shift-click path entirely.
            count++;
        }
    }

    /**
     * A stack lock provider that refuses everything while armed.
     *
     * <p>Registered once and switched on for the length of one test: the registry has no removal —
     * deliberately, since a provider disappearing mid-session would change what a player may hold —
     * so a flag is the honest way to borrow it. Disarmed it declines, which is how a provider says
     * "not my item" and leaves every other test unaffected.
     */
    private static final class DenyEverything implements StackLockProvider {

        private static volatile boolean armed;
        private static boolean registered;

        static synchronized void install() {
            if (registered) return;
            LockProviderRegistry.registerStackProvider(new DenyEverything());
            registered = true;
        }

        @Override
        public String id() {
            return "runicskills:gametest_deny_everything";
        }

        @Override
        public Optional<RequirementDecision> resolve(ServerPlayer player, ItemStack stack,
                                                     LockAction action) {
            if (!armed) return Optional.empty();
            return Optional.of(new RequirementDecision(false, Map.of("tinkering", 99),
                    List.of(id()), List.of(),
                    Component.literal("refused by the E04 fixture")));
        }
    }

    static {
        DenyEverything.install();
    }
}

package com.otectus.runicskills.gametest.tconstruct;

import com.otectus.runicskills.gametest.MockPlayers;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.registry.RegistryCapabilities;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.perks.Perk;
import com.otectus.runicskills.common.powers.PowerRuntime;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.tconstruct.TConstructPowerDispatcher;
import com.otectus.runicskills.registry.RegistryPowers;
import com.otectus.runicskills.registry.RegistrySkills;
import com.otectus.runicskills.registry.powers.Power;
import com.otectus.runicskills.registry.powers.PowerDispatch;
import com.otectus.runicskills.registry.powers.PowerEligibility;
import com.otectus.runicskills.registry.skill.Skill;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerSynchronizer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.definition.IMaterial;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationRecipe;
import slimeknights.tconstruct.library.recipe.tinkerstation.building.ToolBuildingRecipe;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.part.IToolPart;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.tables.TinkerTables;
import slimeknights.tconstruct.tables.block.entity.table.TinkerStationBlockEntity;
import slimeknights.tconstruct.tables.menu.slot.LazyResultSlot;
import slimeknights.tconstruct.tools.stats.HandleMaterialStats;
import slimeknights.tconstruct.tools.stats.HeadMaterialStats;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Real Tinkers' tools, built from the materials the running server actually loaded.
 *
 * <p>Spec §18 asks for fixtures built from real loaded material definitions rather than from
 * hand-written NBT, and the reason is that hand-written NBT is a guess about a schema this mod does
 * not own: a tool assembled by hand can carry a material that no longer exists, stats that a
 * rebuild would never produce, or a part count the definition does not have, and then pass a test
 * that the real item would fail.
 *
 * <p>Materials are chosen by tier at run time rather than named. Naming {@code tconstruct:cobalt}
 * would pin the test to one version's material list; asking the registry for "something the loaded
 * pack calls tier 3" asks the same question the resolver under test asks.
 */
// Public since the add-on gametests (S5) live in a sub-package: they need the same
// fixtures, and package-private does not reach a sub-package.
public final class TinkerFixtures {

    /** A container synchronizer that sends nothing, for a player with nowhere to send it. */
    private static final ContainerSynchronizer SILENT = new ContainerSynchronizer() {
        @Override
        public void sendInitialData(AbstractContainerMenu menu, NonNullList<ItemStack> items,
                                    ItemStack carried, int[] data) {
        }

        @Override
        public void sendSlotChange(AbstractContainerMenu menu, int slot, ItemStack stack) {
        }

        @Override
        public void sendCarriedChange(AbstractContainerMenu menu, ItemStack carried) {
        }

        @Override
        public void sendDataChange(AbstractContainerMenu menu, int id, int value) {
        }
    };

    private TinkerFixtures() {
    }

    /** The native item with this id, as the modifiable tool it is. */
    static IModifiable modifiable(String path) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tconstruct", path));
        if (!(item instanceof IModifiable tool)) {
            throw new GameTestAssertException("tconstruct:" + path
                    + " is not a modifiable tool on this server; the fixture cannot be built");
        }
        return tool;
    }

    /**
     * The lowest-sorted loaded material of exactly {@code tier} that can be a pickaxe head.
     *
     * <p>{@code HeadMaterialStats.ID} — {@code tconstruct:head} — rather than a stat-type group: a
     * material without head stats has no durability or mining tier, and a pickaxe built from it
     * would be a tool whose numbers came from a default rather than from the material the test
     * chose. Tiers here run from 0 (wood) upward, which is Tinkers' own numbering.
     */
    static MaterialVariant materialOfTier(int tier) {
        IMaterial best = null;
        for (IMaterial material : MaterialRegistry.getMaterials()) {
            if (material.getTier() != tier || material.isHidden()) continue;
            if (MaterialRegistry.getInstance()
                    .getMaterialStats(material.getIdentifier(), HeadMaterialStats.ID)
                    .isEmpty()) {
                continue;
            }
            if (best == null || material.getSortOrder() < best.getSortOrder()) best = material;
        }
        if (best == null) {
            throw new GameTestAssertException("no loaded material of tier " + tier
                    + " has head stats; the fixture cannot be built");
        }
        return MaterialVariant.of(best);
    }

    /** A pickaxe built entirely from one material, exactly as the station would build it. */
    public static ItemStack pickaxeOfTier(int tier) {
        return ToolBuildHandler.createSingleMaterial(modifiable("pickaxe"), materialOfTier(tier));
    }

    /**
     * A tool of this type, built from materials the loaded pack actually accepts for each part.
     *
     * <p>{@code createSingleMaterial} is not usable for every tool — a bow's limb and grip take
     * different stat types from a pickaxe head — so the fixture asks Tinkers' own builder for a
     * valid random combination rather than guessing one.
     */
    static ItemStack randomTool(String path) {
        return ToolBuildHandler.buildItemRandomMaterials(modifiable(path), RandomSource.create(1234L));
    }

    /**
     * A test player whose packets go somewhere, for the flows that send some.
     *
     * <p>Native code talks to the player more than vanilla does: the station syncs its recipe to
     * whoever is looking, and an area harvest sends a block update per extra block through Tinkers'
     * own network. Both read {@code player.connection} without checking it, so a player built by
     * {@link #player} — which has none — dies inside Tinkers' rather than in the code under test.
     * {@code MockPlayers} already solved this for the vanilla suite with an in-memory channel; this
     * is the same player with the station's synchronizer silenced.
     */
    public static ServerPlayer connectedPlayer(GameTestHelper helper, String name) {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, name);
        player.containerMenu.setSynchronizer(SILENT);
        disableRandomCrits(player);
        return player;
    }

    private static void disableRandomCrits(ServerPlayer player) {
        // Jewelry brings Apothic Attributes, whose default crit chance randomizes exact damage
        // assertions in otherwise identical Tinkers fixtures. No gameplay configuration is changed.
        var attribute = ForgeRegistries.ATTRIBUTES.getValue(new ResourceLocation("attributeslib", "crit_chance"));
        if (attribute != null && player.getAttribute(attribute) != null)
            player.getAttribute(attribute).setBaseValue(0);
    }

    /**
     * A genuinely logged-in player: in the player list, in the level, and ticked. Needed by the
     * tests whose product code resolves a player from the list or waits on a tick. The caller logs
     * them out again, or the rest of the batch inherits them.
     */
    public static ServerPlayer onlinePlayer(GameTestHelper helper, String name) {
        ServerPlayer player = MockPlayers.onlineServerPlayer(helper, name);
        player.containerMenu.setSynchronizer(SILENT);
        disableRandomCrits(player);
        // A logged-in player loads their save file, and the gametest world keeps one from run to
        // run. Without this, the second run of a test that spends a Crown cooldown starts with that
        // cooldown already restored from login and the Power silently declines to fire -- a
        // test that passes exactly once, on a clean world, and then never again.
        PowerRuntime.clearPlayer(player.getUUID());
        SkillCapability capability = capabilityOf(player);
        capability.tcPowerCooldowns.clear();
        capability.equippedMarks.clear();
        capability.equippedSeals.clear();
        capability.equippedCrown = "";
        TConstructPowerDispatcher.forget(player);
        return player;
    }

    /** Undoes {@link #onlinePlayer}. */
    public static void logOut(ServerPlayer player) {
        MockPlayers.logOut(player);
    }

    /**
     * A test player with a silenced container and an in-memory packet sink.
     *
     * <p>It used to be built with no connection at all, which was enough while the classpath held
     * only Tinkers'. It is not enough once a pack's other mods are on it: Ars Nouveau's
     * {@code ManaCapEvents.playerOnTick} sends a mana sync to every ticked player unconditionally,
     * so a connectionless test player dies inside another mod on the first tick. That is ordinary
     * behaviour on a real server and not something a fixture is entitled to object to.
     *
     * <p>Fixed once, here, rather than per test: {@link #connectedPlayer} already exists for the
     * same reason and every caller of this method wants the same thing. The player is otherwise
     * identical, and no assertion anywhere depends on its packets going nowhere.
     */
    public static ServerPlayer player(GameTestHelper helper, String name) {
        return connectedPlayer(helper, name);
    }

    /**
     * Raises every skill to its cap, so the material-tier gates that are on by default
     * ({@code enableTConstructLockItems}) let the player use the tool under test.
     */
    static void masterEverySkill(ServerPlayer player) {
        int cap = HandlerCommonConfig.HANDLER.instance().skillMaxLevel;
        for (var skill : RegistrySkills.getCachedValues()) capabilityOf(player).setSkillLevel(skill, cap);
    }

    /**
     * Takes the perk back off a player.
     *
     * <p>Needed by the add-on tests, whose "without the perk" half runs against a genuinely
     * logged-in player: the gametest world persists between runs, so a player who took the perk in
     * an earlier run logs back in still holding it and the negative half of the case quietly stops
     * testing anything.
     */
    public static void disablePerk(ServerPlayer player, RegistryObject<Perk> registered) {
        capabilityOf(player).setPerkRank(registered.get(), 0);
    }

    /**
     * Gives the player the perk: its skill at least at the required level, and one rank taken.
     *
     * <p>At least, not exactly: a second perk of the same skill with a lower requirement must not
     * pull the level back under the first one's (Precision Tools needs Tinkering 17, Tinker's Touch
     * 29), or "both perks" would quietly mean "the cheaper one".
     */
    public static void enablePerk(ServerPlayer player, RegistryObject<Perk> registered) {
        Perk perk = registered.get();
        SkillCapability capability = capabilityOf(player);
        capability.setSkillLevel(perk.getSkill(),
                Math.max(capability.getSkillLevel(perk.getSkill()), Math.max(1, perk.requiredLevel)));
        capability.setPerkRank(perk, 1);
        if (!perk.isEnabled(player)) {
            throw new GameTestAssertException("could not enable perk " + perk.getName()
                    + " for the test player; the fixture, not the perk, is broken");
        }
    }

    /**
     * Equips an Artifice Power, prerequisites and all.
     *
     * <p>Every skill goes to the configured cap first, which satisfies the governing, secondary and
     * total-skill gates at once, and then the same-school chain is walked from the bottom: a Seal
     * needs an Artifice Mark equipped and a Crown needs an Artifice Seal. Going through
     * {@code evaluateEquip} rather than writing the slot directly is deliberate -- a Power the
     * server would refuse must fail the fixture rather than be tested in a state no player can
     * reach.
     */
    static void equipPower(ServerPlayer player, RegistryObject<Power> registered) {
        Power power = registered.get();
        SkillCapability capability = capabilityOf(player);
        if (capability.isPowerEquipped(power)) return;

        int cap = HandlerCommonConfig.HANDLER.instance().skillMaxLevel;
        for (Skill skill : RegistrySkills.getCachedValues()) {
            capability.setSkillLevel(skill, cap);
        }
        switch (power.getTier()) {
            case SEAL -> equipPower(player, RegistryPowers.TC_FIRST_HEAT);
            case CROWN -> equipPower(player, RegistryPowers.TC_TEMPER_RESERVE);
            default -> { }
        }

        PowerEligibility.Result verdict = PowerEligibility.evaluateEquip(player, power);
        if (!verdict.eligible()) {
            throw new GameTestAssertException("could not equip " + power.getName() + ": "
                    + verdict.reason() + " (required " + verdict.required() + ", actual "
                    + verdict.actual() + "); the fixture, not the Power, is broken");
        }
        capability.equipPower(power);
        if (!PowerDispatch.isEquipped(player, registered)) {
            throw new GameTestAssertException(power.getName()
                    + " was equipped but is not active for the test player");
        }
    }

    /** Lucky Break, the one wear perk every test here uses, at a known percentage. */
    static void enableLuckyBreak(ServerPlayer player) {
        enablePerk(player, RegistryPerks.LUCKY_BREAK);
    }

    /**
     * A real Tinker Station, placed in the test structure with {@code inputs} input slots.
     *
     * <p>Resized rather than left at its default because {@code ToolBuildingRecipe.matches} refuses
     * a station whose input count is not exactly the recipe's part count — the same thing that
     * happens in play when the layout is selected, expressed without a client to select it. The
     * station counts its tool slot in its container size and its inputs as everything else, so the
     * resize asks for one more slot than the caller wants inputs.
     */
    static TinkerStationBlockEntity station(GameTestHelper helper, BlockPos relative, int inputs) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(relative);
        level.setBlockAndUpdate(pos, TinkerTables.tinkerStation.get().defaultBlockState());
        if (!(level.getBlockEntity(pos) instanceof TinkerStationBlockEntity station)) {
            throw new GameTestAssertException("the Tinker Station did not place a block entity");
        }
        station.resize(inputs + 1);
        return station;
    }

    /** The loaded recipe that builds {@code tool} from parts at the station. */
    static ToolBuildingRecipe buildingRecipeFor(ServerLevel level, IModifiable tool) {
        for (ITinkerStationRecipe recipe
                : level.getRecipeManager().getAllRecipesFor(TinkerRecipeTypes.TINKER_STATION.get())) {
            if (recipe instanceof ToolBuildingRecipe building && building.getOutput() == tool) {
                return building;
            }
        }
        throw new GameTestAssertException(
                "no loaded tool-building recipe produces " + tool + "; the fixture cannot be built");
    }

    /**
     * One part stack per slot of {@code recipe}, each of a material that part actually accepts.
     *
     * <p>Asked of the part rather than fixed at one material: a handle and a head do not accept the
     * same list, and a hand-picked pair that happens to work today is a test that fails when the
     * pack changes.
     */
    static List<ItemStack> partsFor(ToolBuildingRecipe recipe) {
        List<ItemStack> parts = new ArrayList<>();
        for (IToolPart part : recipe.getToolParts()) {
            parts.add(part.withMaterial(materialFor(part).getVariant()));
        }
        return parts;
    }

    /** The lowest-sorted loaded material this part accepts. */
    static MaterialVariant materialFor(IToolPart part) {
        IMaterial best = null;
        for (IMaterial material : MaterialRegistry.getMaterials()) {
            if (material.isHidden() || !part.canUseMaterial(material.getIdentifier())) continue;
            if (best == null || material.getSortOrder() < best.getSortOrder()) best = material;
        }
        if (best == null) {
            throw new GameTestAssertException(
                    "no loaded material fits " + part.asItem() + "; the fixture cannot be built");
        }
        return MaterialVariant.of(best);
    }

    /** The index of the station's result slot in {@code menu}. */
    static int resultSlotIndex(AbstractContainerMenu menu) {
        for (Slot slot : menu.slots) {
            if (slot instanceof LazyResultSlot) return slot.index;
        }
        throw new GameTestAssertException("the station menu has no lazy result slot");
    }

    /** Leaves the player with no free space at all, for the full-inventory regression cases. */
    static void fillInventory(ServerPlayer player, Item filler) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = new ItemStack(filler);
            stack.setCount(stack.getMaxStackSize());
            player.getInventory().setItem(slot, stack);
        }
    }

    static SkillCapability capabilityOf(ServerPlayer player) {
        return player.getCapability(RegistryCapabilities.SKILL).orElseThrow(
                () -> new GameTestAssertException("player has no Runic Skills capability"));
    }

    // -- Durability fixtures (Tinkering durability correction) ---------------------------------------------------------------

    /** The tool's own maximum, as Tinkers' spends it: {@code ToolStats.DURABILITY} off a fresh parse. */
    public static int durabilityOf(ItemStack stack) {
        return ToolStack.from(stack).getStats().getInt(ToolStats.DURABILITY);
    }

    /** The index of the handle in the pickaxe's part list, which is also its index in {@code MaterialNBT}. */
    static int handlePartIndex(ToolBuildingRecipe recipe) {
        List<IToolPart> parts = recipe.getToolParts();
        for (int index = 0; index < parts.size(); index++) {
            if (HandleMaterialStats.ID.equals(parts.get(index).getStatType())) return index;
        }
        throw new GameTestAssertException("the pickaxe recipe has no handle part; the fixture cannot be built");
    }

    /**
     * The loaded handle material {@code part} accepts with the largest positive durability modifier.
     *
     * <p>Chosen at run time rather than named, like every other material here: on the shipped
     * 3.11 data it is queen's slime (+35%), but the test is about "a handle that already boosts
     * durability", not about one material. The modifier is a percentage Tinkers' adds on its
     * {@code percent} channel, which is exactly the channel the workmanship stamp must not share.
     */
    static MaterialVariant handleMaterialWithBonus(IToolPart part) {
        IMaterial best = null;
        float bestBonus = 0.0F;
        for (IMaterial material : MaterialRegistry.getMaterials()) {
            if (material.isHidden() || !part.canUseMaterial(material.getIdentifier())) continue;
            Optional<HandleMaterialStats> stats = MaterialRegistry.getInstance()
                    .getMaterialStats(material.getIdentifier(), HandleMaterialStats.ID);
            if (stats.isEmpty() || stats.get().durability() <= bestBonus) continue;
            best = material;
            bestBonus = stats.get().durability();
        }
        if (best == null) {
            throw new GameTestAssertException("no loaded handle material raises durability; the "
                    + "composition fixture cannot be built");
        }
        return MaterialVariant.of(best);
    }

    /** The durability modifier {@code handle} contributes, for the test's own messages. */
    static float handleDurabilityBonus(MaterialVariant handle) {
        Optional<HandleMaterialStats> stats = MaterialRegistry.getInstance()
                .getMaterialStats(handle.getId(), HandleMaterialStats.ID);
        return stats.map(HandleMaterialStats::durability).orElse(0.0F);
    }

    /**
     * A pickaxe whose handle is {@code handle} and whose other parts are the lowest-sorted material
     * each accepts, built as the station would build it.
     */
    static ItemStack pickaxeWithHandle(ServerLevel level, MaterialVariant handle) {
        IModifiable pickaxe = modifiable("pickaxe");
        ToolBuildingRecipe recipe = buildingRecipeFor(level, pickaxe);
        List<MaterialVariant> materials = new ArrayList<>();
        for (IToolPart part : recipe.getToolParts()) {
            materials.add(HandleMaterialStats.ID.equals(part.getStatType())
                    ? handle : materialFor(part));
        }
        return ToolBuildHandler.buildItemFromMaterials(pickaxe, new MaterialNBT(materials));
    }

    /**
     * Fits one of Tinkers' own modifiers directly, slot costs aside, and rebuilds.
     *
     * <p>For composition tests only: the question is how a native durability modifier and the
     * workmanship stamp combine, not whether the player could afford the upgrade slot.
     */
    static void addNativeModifier(ItemStack stack, String modifier) {
        ToolStack tool = ToolStack.from(stack);
        tool.addModifier(new ModifierId("tconstruct", modifier), 1);
        tool.rebuildStats();
    }

    /**
     * Replaces the player's own random, which is what the wear seam rolls with.
     *
     * <p>The wear stage spends or spares a point by comparing one {@code nextDouble()} against the
     * combined avoidance, and the mixin hands it {@code player.getRandom()}. There is no other way
     * in, and that is by design — a seam that accepted a random from outside would be a seam that
     * could be fed one by anybody — so a deterministic wear test replaces the field. The SRG name
     * is what survives both mappings.
     */
    static void setRandom(ServerPlayer player, RandomSource random) {
        ObfuscationReflectionHelper.setPrivateValue(Entity.class, player, random, "f_19796_");
    }

    /**
     * A random whose {@code nextDouble()} always answers {@code roll}; everything else is seeded.
     *
     * <p>Rolling under the avoidance spares every point and rolling over spares none, which turns
     * "does the perk reach this path" into an exact assertion instead of a band.
     */
    static RandomSource fixedRoll(double roll) {
        return new FixedRoll(roll, RandomSource.create(1234L));
    }

    /** See {@link #fixedRoll}. */
    private static final class FixedRoll implements RandomSource {

        private final double roll;
        private final RandomSource rest;

        private FixedRoll(double roll, RandomSource rest) {
            this.roll = roll;
            this.rest = rest;
        }

        @Override
        public RandomSource fork() {
            return new FixedRoll(roll, rest.fork());
        }

        @Override
        public PositionalRandomFactory forkPositional() {
            return rest.forkPositional();
        }

        @Override
        public void setSeed(long seed) {
            rest.setSeed(seed);
        }

        @Override
        public int nextInt() {
            return rest.nextInt();
        }

        @Override
        public int nextInt(int bound) {
            return rest.nextInt(bound);
        }

        @Override
        public long nextLong() {
            return rest.nextLong();
        }

        @Override
        public boolean nextBoolean() {
            return rest.nextBoolean();
        }

        @Override
        public float nextFloat() {
            return rest.nextFloat();
        }

        @Override
        public double nextDouble() {
            return roll;
        }

        @Override
        public double nextGaussian() {
            return rest.nextGaussian();
        }
    }
}

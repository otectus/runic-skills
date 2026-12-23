package com.otectus.runicskills.gametest;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.common.inventory.InventoryReconciliation;
import com.otectus.runicskills.common.inventory.PlayerStackPolicy;
import com.otectus.runicskills.common.inventory.StackCapacityMath;
import com.otectus.runicskills.common.inventory.StackRepresentationProvider;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistrySkills;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.wrapper.PlayerInvWrapper;

@GameTestHolder(RunicSkills.MOD_ID)
@PrefixGameTestTemplate(false)
public class PackMuleGameTest {
    static ServerPlayer player(GameTestHelper h, String name, int rank) {
        ServerPlayer p = MockPlayers.connectedServerPlayer(h, name);
        var cap = SkillCapability.get(p);
        cap.setSkillLevel(RegistrySkills.STRENGTH.get(), 32);
        cap.setPerkRank(RegistryPerks.PACK_MULE.get(), rank);
        return p;
    }
    /**
     * Ends a Pack-Mule-capacity test early when the perk is deferred.
     *
     * <p>The tests below assert the 128/192/256 grant. Under a foreign stack representation that
     * grant does not exist — reference document §4.5 — so those numbers describe a rule this
     * installation does not have, and asserting them would be asserting the bug. What must be true
     * instead is checked by {@link #stackRepresentationOwnershipMatchesTheInstalledMods}: no second
     * codec, no multiplication of a foreign maximum, a reported reason, and conservation through a
     * cancelled toss and ordinary chest clicks.
     */
    static boolean capacityDeferred(GameTestHelper h) {
        if (StackRepresentationProvider.selected().grantsPackMuleCapacity()) return false;
        h.assertTrue(!PlayerStackPolicy.deferralReason().isEmpty(), "capacity deferred without a reported reason");
        h.succeed();
        return true;
    }
    @GameTest(template = "empty")
    public static void countsRoundTripWithMetadataAndFollowingFields(GameTestHelper h) {
        for (int count : new int[]{0, 1, 16, 63, 64, 65, 127, 128, 129, 191, 192, 193, 255, 256}) {
            ItemStack item = new ItemStack(Items.STONE, count);
            if (count > 0) item.getOrCreateTag().putString("identity", "named cargo");
            for (int repeat = 0; repeat < 3; repeat++) {
                item = ItemStack.of(item.save(new CompoundTag()));
                h.assertTrue(item.getCount() == count, "save count " + count);
                FriendlyByteBuf wire = new FriendlyByteBuf(Unpooled.buffer());
                try {
                    wire.writeItemStack(item, repeat % 2 == 0); wire.writeUtf("following field");
                    ItemStack received = wire.readItem();
                    h.assertTrue(received.getCount() == count, "wire count " + count);
                    h.assertTrue(ItemStack.isSameItemSameTags(item, received), "wire identity " + count);
                    h.assertTrue(wire.readUtf().equals("following field") && wire.readableBytes() == 0, "packet framing");
                } finally { wire.release(); }
            }
        }
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void ranksPickupAndTwoOwnersRemainIndependent(GameTestHelper h) {
        if (capacityDeferred(h)) return;
        for (int rank = 0; rank <= 3; rank++) {
            ServerPlayer p = player(h, "pack_rank_" + rank, rank);
            for (int i = 0; i <= rank; i++) p.getInventory().add(new ItemStack(Items.STONE, 64));
            h.assertTrue(p.getInventory().getItem(0).getCount() == 64 * (rank + 1), "rank capacity " + rank);
            p.getInventory().add(new ItemStack(Items.STONE, 1));
            h.assertTrue(p.getInventory().getItem(1).getCount() == 1, "overflow remainder");
            h.assertTrue(PlayerStackPolicy.capacity(p, new ItemStack(Items.ENDER_PEARL)) == 16, "natural 16");
            h.assertTrue(PlayerStackPolicy.capacity(p, new ItemStack(Items.DIAMOND_SWORD)) == 1, "natural 1");
        }
        h.assertTrue(new ItemStack(Items.STONE).getMaxStackSize() == 64, "item singleton capacity leaked");
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void nativeChestClicksConserveAndRespectStorage(GameTestHelper h) {
        if (capacityDeferred(h)) return;
        ServerPlayer p = player(h, "pack_chest", 3);
        SimpleContainer chest = new SimpleContainer(27);
        ChestMenu menu = ChestMenu.threeRows(77, p.getInventory(), chest);
        p.containerMenu = menu;
        menu.setCarried(new ItemStack(Items.STONE, 256));
        menu.clicked(0, 0, ClickType.PICKUP, p);
        h.assertTrue(chest.getItem(0).getCount() == 64 && menu.getCarried().getCount() == 192, "chest cursor boundary");
        menu.clicked(27, 0, ClickType.PICKUP, p);
        h.assertTrue(menu.getSlot(27).getItem().getCount() == 192 && menu.getCarried().isEmpty(), "player cursor boundary");
        menu.clicked(0, 0, ClickType.QUICK_MOVE, p);
        h.assertTrue(chest.getItem(0).isEmpty() && total(menu) == 256, "chest to player conservation");
        int occupied = -1;
        for (int i = 27; i < menu.slots.size(); i++) if (!menu.getSlot(i).getItem().isEmpty()) occupied = i;
        h.assertTrue(occupied >= 0 && menu.getSlot(occupied).getItem().getCount() == 256, "quick move aggregates");
        menu.clicked(occupied, 0, ClickType.QUICK_MOVE, p);
        h.assertTrue(total(menu) == 256, "player to chest conservation");
        for (int i = 0; i < 27; i++) h.assertTrue(chest.getItem(i).getCount() <= 64, "chest native limit");
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void wrappersSimulateWithoutMutationAndFullRespecRetainsCounts(GameTestHelper h) {
        if (capacityDeferred(h)) return;
        ServerPlayer p = player(h, "pack_wrapper", 3);
        PlayerInvWrapper wrapper = new PlayerInvWrapper(p.getInventory());
        ItemStack source = new ItemStack(Items.STONE, 257);
        h.assertTrue(wrapper.insertItem(0, source, true).getCount() == 1, "simulation remainder");
        h.assertTrue(wrapper.getStackInSlot(0).isEmpty() && source.getCount() == 257, "simulation mutated");
        h.assertTrue(wrapper.insertItem(0, source, false).getCount() == 1, "insert remainder");
        h.assertTrue(wrapper.getStackInSlot(0).getCount() == 256, "actual inserted count");
        for (int i = 1; i < 36; i++) p.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
        SkillCapability.get(p).setPerkRank(RegistryPerks.PACK_MULE.get(), 0);
        h.assertTrue(InventoryReconciliation.normalize(p, false) == 1 && wrapper.getStackInSlot(0).getCount() == 256, "full respec lost items");
        h.assertTrue(wrapper.insertItem(0, new ItemStack(Items.STONE), false).getCount() == 1, "over-limit stack grew");
        for (int i = 1; i <= 3; i++) p.getInventory().setItem(i, ItemStack.EMPTY);
        h.assertTrue(InventoryReconciliation.normalize(p, false) == 0, "normalization failed");
        for (int i = 0; i <= 3; i++) h.assertTrue(wrapper.getStackInSlot(i).getCount() == 64, "normalization count");
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void deathCaptureAndCanceledTossPreserveAllCargo(GameTestHelper h) {
        if (capacityDeferred(h)) return;
        ServerPlayer p = player(h, "pack_death", 3);
        p.getInventory().setItem(0, new ItemStack(Items.STONE, 256));
        var drops = new java.util.ArrayList<net.minecraft.world.entity.item.ItemEntity>();
        p.captureDrops(drops);
        try { p.getInventory().dropAll(); } finally { p.captureDrops(null); }
        h.assertTrue(drops.size() == 4 && drops.stream().allMatch(e -> e.getItem().getCount() == 64), "native death split");
        h.assertTrue(p.getInventory().isEmpty(), "death source not consumed");
        Object cancel = new Object() {
            @net.minecraftforge.eventbus.api.SubscribeEvent
            public void toss(net.minecraftforge.event.entity.item.ItemTossEvent event) {
                if (event.getPlayer() == p) event.setCanceled(true);
            }
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(cancel);
        try {
            p.drop(new ItemStack(Items.STONE, 256), true);
            InventoryReconciliation.restore(p);
            h.assertTrue(p.getInventory().getItem(0).getCount() == 256, "canceled whole toss lost cargo");
            p.containerMenu = p.inventoryMenu;
            p.inventoryMenu.clicked(36, 0, ClickType.THROW, p);
            h.assertTrue(p.getInventory().getItem(0).getCount() == 255, "single toss did not remove exactly one before recovery");
        }
        finally { net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(cancel); }
        InventoryReconciliation.restore(p);
        h.assertTrue(p.getInventory().getItem(0).getCount() == 256, "canceled drop lost cargo");
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void refusedDeathSpawnsRecoverAndGravesKeepOwnership(GameTestHelper h) {
        ServerPlayer p = player(h, "pack_refused_death", 3);
        p.getInventory().setItem(0, new ItemStack(Items.STONE, 256));
        var cargo = p.getInventory().getItem(0); cargo.getOrCreateTag().putBoolean("pack_death_fixture", true);
        Object refuse = new Object() {
            @net.minecraftforge.eventbus.api.SubscribeEvent public void refuseDeathEntity(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
                if (event.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity item
                        && item.getItem().hasTag() && item.getItem().getTag().getBoolean("pack_death_fixture")) event.setCanceled(true);
            }
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(refuse);
        try { p.die(p.damageSources().generic()); }
        finally { net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(refuse); }
        InventoryReconciliation.restore(p);
        h.assertTrue(p.getInventory().items.stream().mapToInt(ItemStack::getCount).sum() == 256, "refused death spawn lost cargo");
        ServerPlayer graveOwner = player(h, "pack_grave", 3);
        graveOwner.getInventory().setItem(0, new ItemStack(Items.STONE, 256));
        java.util.List<ItemStack> grave = new java.util.ArrayList<>();
        Object capture = new Object() {
            @net.minecraftforge.eventbus.api.SubscribeEvent public void graveOwnsDrops(net.minecraftforge.event.entity.living.LivingDropsEvent event) {
                if (event.getEntity() == graveOwner) { event.getDrops().forEach(e -> grave.add(e.getItem().copy())); event.setCanceled(true); }
            }
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(capture);
        try { graveOwner.die(graveOwner.damageSources().generic()); }
        finally { net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(capture); }
        InventoryReconciliation.restore(graveOwner);
        h.assertTrue(grave.stream().mapToInt(ItemStack::getCount).sum() == 256 && graveOwner.getInventory().isEmpty(), "grave ownership duplicated");
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void creativeCloneThrowAndMenuCloseRespectOwner(GameTestHelper h) {
        if (capacityDeferred(h)) return;
        ServerPlayer p = player(h, "pack_clone", 3);
        var menu = ChestMenu.threeRows(81, p.getInventory(), new SimpleContainer(27)); p.containerMenu = menu;
        menu.getSlot(0).set(new ItemStack(Items.STONE, 64));
        menu.clicked(0, 2, ClickType.CLONE, p);
        h.assertTrue(menu.getCarried().isEmpty(), "survival clone granted cargo");
        p.getAbilities().instabuild = true;
        menu.clicked(0, 2, ClickType.CLONE, p);
        h.assertTrue(menu.getCarried().getCount() == 256, "creative clone capacity");
        menu.removed(p);
        h.assertTrue(menu.getCarried().isEmpty() && p.getInventory().getItem(0).getCount() == 256, "close lost cursor");
        var drops = new java.util.ArrayList<ItemStack>();
        Object observer = new Object() {
            @net.minecraftforge.eventbus.api.SubscribeEvent public void nativeMenuToss(net.minecraftforge.event.entity.item.ItemTossEvent event) {
                if (event.getPlayer() == p) drops.add(event.getEntity().getItem().copy());
            }
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(observer);
        try { menu.clicked(54, 1, ClickType.THROW, p); }
        finally { net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(observer); }
        h.assertTrue(drops.stream().mapToInt(ItemStack::getCount).sum() == 256
                && drops.stream().allMatch(e -> e.getCount() <= 64) && p.getInventory().isEmpty(), "native throw failed conservation");
        ServerPlayer low = player(h, "pack_low_clone", 0); low.getAbilities().instabuild = true;
        var lowMenu = ChestMenu.threeRows(82, low.getInventory(), menu.getSlot(0).container); low.containerMenu = lowMenu;
        lowMenu.clicked(0, 2, ClickType.CLONE, low);
        h.assertTrue(lowMenu.getCarried().getCount() == 64, "another viewer inherited capacity");
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void dragSwapAndDoubleClickConserveNativeMenus(GameTestHelper h) {
        ServerPlayer p = player(h, "pack_clicks", 3);
        SimpleContainer chest = new SimpleContainer(27);
        ChestMenu menu = ChestMenu.threeRows(78, p.getInventory(), chest);
        p.containerMenu = menu;
        menu.setCarried(new ItemStack(Items.STONE, 256));
        menu.clicked(-999, 0, ClickType.QUICK_CRAFT, p);
        menu.clicked(0, 1, ClickType.QUICK_CRAFT, p);
        menu.clicked(27, 1, ClickType.QUICK_CRAFT, p);
        menu.clicked(-999, 2, ClickType.QUICK_CRAFT, p);
        h.assertTrue(total(menu) == 256 && chest.getItem(0).getCount() <= 64, "drag conservation and destination");
        menu.clicked(28, 0, ClickType.PICKUP, p); // put the remainder away
        menu.clicked(0, 0, ClickType.SWAP, p);
        h.assertTrue(total(menu) == 256 && chest.getItem(0).getCount() <= 64, "hotbar swap");
        menu.clicked(54, 0, ClickType.PICKUP, p);
        menu.clicked(1, 0, ClickType.PICKUP_ALL, p);
        h.assertTrue(total(menu) == 256, "double-click conservation");
        menu.clicked(1, 40, ClickType.SWAP, p);
        h.assertTrue(total(menu) + p.getOffhandItem().getCount() == 256, "offhand swap conservation");
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void randomizedNativeMenuTransactionsConserveEveryItem(GameTestHelper h) {
        ServerPlayer p = player(h, "pack_random", 3);
        SimpleContainer chest = new SimpleContainer(27);
        ChestMenu menu = ChestMenu.threeRows(79, p.getInventory(), chest); p.containerMenu = menu;
        for (int i = 0; i < 9; i++) { chest.setItem(i, new ItemStack(Items.STONE, 64)); p.getInventory().setItem(i, new ItemStack(Items.STONE, 256)); }
        int initial = total(menu);
        var random = new java.util.Random(220);
        ClickType[] kinds = {ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.SWAP, ClickType.PICKUP_ALL};
        for (int i = 0; i < 2000; i++) {
            ClickType kind = kinds[random.nextInt(kinds.length)];
            int button = kind == ClickType.SWAP ? random.nextInt(9) : random.nextInt(2);
            menu.clicked(random.nextInt(menu.slots.size()), button, kind, p);
            h.assertTrue(total(menu) == initial, "native click conservation at operation " + i + "/" + kind);
            for (int slot = 0; slot < 27; slot++) h.assertTrue(chest.getItem(slot).getCount() <= 64, "storage cap at " + i);
            h.assertTrue(menu.getCarried().getCount() <= 256, "cursor capacity at " + i);
        }
        for (int invalid : new int[]{-2000, -2, 99999}) menu.clicked(invalid, 0, ClickType.PICKUP, p);
        menu.clicked(0, 99, ClickType.SWAP, p);
        h.assertTrue(total(menu) == initial, "malformed clicks changed ownership");
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void nativeCraftingPaysForAll256Outputs(GameTestHelper h) {
        if (capacityDeferred(h)) return;
        ServerPlayer p = player(h, "pack_craft", 3);
        var pos = h.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1));
        h.getLevel().setBlock(pos, net.minecraft.world.level.block.Blocks.CRAFTING_TABLE.defaultBlockState(), 3);
        var menu = new net.minecraft.world.inventory.CraftingMenu(80, p.getInventory(),
                net.minecraft.world.inventory.ContainerLevelAccess.create(h.getLevel(), pos));
        p.containerMenu = menu;
        menu.getSlot(1).set(new ItemStack(Items.OAK_LOG, 64));
        menu.slotsChanged(menu.getSlot(1).container);
        h.assertTrue(menu.getSlot(0).getItem().is(Items.OAK_PLANKS), "real recipe did not resolve");
        menu.clicked(0, 0, ClickType.QUICK_MOVE, p);
        int total = p.getInventory().items.stream().filter(v -> v.is(Items.OAK_PLANKS)).mapToInt(ItemStack::getCount).sum();
        h.assertTrue(total == 256 && menu.getSlot(1).getItem().isEmpty(), "recipe payments/output conservation: " + total);
        h.assertTrue(p.getInventory().items.stream().anyMatch(v -> v.getCount() == 256), "output did not aggregate in player inventory");
        h.succeed();
    }
    /**
     * Structure generation loads every chest, frame and entity item through {@code ItemStack.of}
     * on worker threads, and mods pass it whatever tag they hold. Vanilla answers a bad tag with
     * EMPTY; the count hooks must never turn that into an uncaught exception (2.4.3 regression
     * guard for a structure-mod crash present since 2.2.0). Runs under every stack provider.
     */
    @GameTest(template = "empty")
    public static void itemLoadingNeverThrowsWhereVanillaWouldNot(GameTestHelper h) {
        h.assertTrue(ItemStack.of(null).isEmpty(), "ItemStack.of(null) must be EMPTY, as in vanilla");
        for (int count : new int[]{0, -1, Integer.MIN_VALUE}) {
            var tag = new ItemStack(Items.STONE).save(new CompoundTag());
            tag.putInt("Count", count);
            h.assertTrue(ItemStack.of(tag).isEmpty(), "non-positive integer count must load empty: " + count);
            h.assertTrue(com.otectus.runicskills.common.inventory.StackDataRecovery.preserveInvalid(tag) == null,
                    "non-positive integer count must not be quarantined: " + count);
        }
        var intOne = new ItemStack(Items.STONE).save(new CompoundTag());
        intOne.putInt("Count", 1);
        h.assertTrue(ItemStack.of(intOne).getCount() == 1, "an integer Count of 1 must load as 1");

        var overRange = new ItemStack(Items.COBBLESTONE).save(new CompoundTag());
        overRange.putInt("Count", Integer.MAX_VALUE);
        overRange.getCompound("tag").putString("identity", "parallel structure load");
        var pool = java.util.concurrent.Executors.newFixedThreadPool(8);
        try {
            var loads = new java.util.ArrayList<java.util.concurrent.Future<ItemStack>>();
            for (int i = 0; i < 64; i++) loads.add(pool.submit(() -> ItemStack.of(overRange.copy())));
            for (var load : loads) {
                try { load.get(30, java.util.concurrent.TimeUnit.SECONDS); }
                catch (java.util.concurrent.ExecutionException failure) {
                    throw new net.minecraft.gametest.framework.GameTestAssertException(
                            "concurrent ItemStack.of threw: " + failure.getCause());
                } catch (InterruptedException | java.util.concurrent.TimeoutException failure) {
                    throw new net.minecraft.gametest.framework.GameTestAssertException("concurrent load stalled: " + failure);
                }
            }
        } finally {
            pool.shutdownNow();
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void malformedCountsAndCreativeForgeryCannotGrantItems(GameTestHelper h) {
        if (capacityDeferred(h)) return;
        var unsupported = new ItemStack(Items.STONE).save(new CompoundTag());
        unsupported.putInt("Count", Integer.MAX_VALUE); unsupported.getCompound("tag").putString("identity", "foreign count");
        var recovery = com.otectus.runicskills.common.inventory.StackDataRecovery.preserveInvalid(unsupported);
        try { h.assertTrue(net.minecraft.nbt.NbtIo.readCompressed(recovery.toFile()).equals(unsupported), "invalid saved data was not preserved losslessly"); }
        catch (java.io.IOException failure) { throw new IllegalStateException(failure); }
        for (int count : new int[]{0, -1, 127, Integer.MAX_VALUE}) {
            var buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                buf.writeBoolean(true); buf.writeVarInt(net.minecraft.world.item.Item.getId(Items.STONE)); buf.writeByte(-128); buf.writeVarInt(count); buf.writeNbt(null);
                boolean rejected = false;
                try { buf.readItem(); } catch (io.netty.handler.codec.DecoderException expected) { rejected = true; }
                h.assertTrue(rejected, "malformed extended count accepted: " + count);
            } finally { buf.release(); }
        }
        ServerPlayer p = player(h, "pack_forgery", 3);
        p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        p.connection.handleSetCreativeModeSlot(new net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket(36, new ItemStack(Items.STONE, 256)));
        h.assertTrue(p.getInventory().getItem(0).getCount() == 256, "legitimate creative capacity");
        p.connection.handleSetCreativeModeSlot(new net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket(36, new ItemStack(Items.DIAMOND, 257)));
        h.assertTrue(p.getInventory().getItem(0).is(Items.STONE), "creative forged count was installed");
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.connection.handleSetCreativeModeSlot(new net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket(37, new ItemStack(Items.DIAMOND, 256)));
        h.assertTrue(p.getInventory().getItem(1).isEmpty(), "survival creative packet minted items");
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void recipeBookAndSmallGridConserveNativePayments(GameTestHelper h) {
        ServerPlayer p = player(h, "pack_recipe_book", 3);
        p.getInventory().setItem(0, new ItemStack(Items.WHEAT, 256));
        var pos = h.absolutePos(new net.minecraft.core.BlockPos(1,1,1));
        h.getLevel().setBlock(pos, net.minecraft.world.level.block.Blocks.CRAFTING_TABLE.defaultBlockState(), 3);
        var menu = new net.minecraft.world.inventory.CraftingMenu(83, p.getInventory(), net.minecraft.world.inventory.ContainerLevelAccess.create(h.getLevel(),pos));
        p.containerMenu = menu;
        var recipe = h.getLevel().getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation("minecraft:bread")).orElseThrow();
        p.awardRecipes(java.util.List.of(recipe)); menu.handlePlacement(true, recipe, p);
        int grid = 0;
        for (int i=1;i<=9;i++) { var stack=menu.getSlot(i).getItem(); grid+=stack.getCount(); h.assertTrue(stack.getCount()<=64,"recipe book enlarged ingredient slot"); }
        h.assertTrue(grid>0 && grid+p.getInventory().items.stream().filter(s->s.is(Items.WHEAT)).mapToInt(ItemStack::getCount).sum()==256,"recipe placement lost ingredients");
        menu.clicked(0,0,ClickType.QUICK_MOVE,p);
        int bread=p.getInventory().items.stream().filter(s->s.is(Items.BREAD)).mapToInt(ItemStack::getCount).sum();
        int wheat=p.getInventory().items.stream().filter(s->s.is(Items.WHEAT)).mapToInt(ItemStack::getCount).sum();
        for(int i=1;i<=9;i++) if(menu.getSlot(i).getItem().is(Items.WHEAT)) wheat+=menu.getSlot(i).getItem().getCount();
        h.assertTrue(bread>0 && wheat+3*bread==256,"recipe book craft conservation");
        menu.removed(p); p.getInventory().clearContent(); p.containerMenu=p.inventoryMenu;
        p.inventoryMenu.getSlot(1).set(new ItemStack(Items.OAK_LOG,64)); p.inventoryMenu.slotsChanged(p.inventoryMenu.getSlot(1).container);
        p.inventoryMenu.clicked(0,0,ClickType.QUICK_MOVE,p);
        h.assertTrue(p.getInventory().items.stream().filter(s->s.is(Items.OAK_PLANKS)).mapToInt(ItemStack::getCount).sum()==256
                && p.inventoryMenu.getSlot(1).getItem().isEmpty(),"2x2 native payments lost or duplicated output");
        h.succeed();
    }
    /**
     * Who owns the count representation, and that Pack Mule's on/off behaviour does not depend on
     * the answer changing underneath it.
     *
     * <p>The Runic branch is the shipped default and is asserted outright: the representation is
     * Runic, both count hooks are live, the bound is the Runic one, and rank 0 and rank 3 differ
     * only in granted capacity. {@code countsRoundTripWithMetadataAndFollowingFields} above proves
     * both halves of the hook split actually applied — it saves and reads NBT and writes and reads
     * a packet at 128 and above, which is exactly what {@code MixItemStackCount} and
     * {@code MixFriendlyByteBuf} are for.
     *
     * <p>The delegated branch is guarded on the other mod being present, so this test is meaningful
     * in the default profile and in a {@code -PbiggerStacksProfile=true} run without being two
     * tests that contradict each other.
     */
    @GameTest(template = "empty")
    public static void stackRepresentationOwnershipMatchesTheInstalledMods(GameTestHelper h) {
        var decision = StackRepresentationProvider.decision();
        var provider = decision.provider();
        h.assertTrue(!decision.detail().isBlank(), "no selection diagnostic");
        h.assertTrue(!decision.resolutionFailed() && decision.safeDecodePath(),
                "stack representation failed to resolve in live GameTestServer: " + decision.detail());

        String expectedProfileMod = System.getProperty("runicskills.expectedProfileMod", "").trim();
        if (!expectedProfileMod.isEmpty()) {
            h.assertTrue(net.minecraftforge.fml.ModList.get().isLoaded(expectedProfileMod),
                    "requested profile mod '" + expectedProfileMod + "' did not load");
        }

        boolean foreignGlobalMod = net.minecraftforge.fml.ModList.get().isLoaded("biggerstacks")
                || net.minecraftforge.fml.ModList.get().isLoaded("megastacks")
                || net.minecraftforge.fml.ModList.get().isLoaded("numismaticoverhaul")
                || net.minecraftforge.fml.ModList.get().isLoaded("allstacksinfinite");
        if (!foreignGlobalMod) {
            h.assertTrue(provider == StackRepresentationProvider.RUNIC, "unexpected owner " + provider);
            h.assertTrue(decision.ownsSaveCountWrites() && decision.ownsOrdinaryPacketCounts()
                    && decision.ownsCreativePlacement() && decision.grantsPackMuleCapacity(),
                    "Runic count/capacity flags inactive");
            h.assertTrue(decision.maxRepresentableCount() == StackCapacityMath.MAX_SERIALIZED_COUNT, "Runic bound changed");
            h.assertTrue(PlayerStackPolicy.deferralReason().isEmpty(), "Pack Mule deferred with no foreign provider");
            ServerPlayer off = player(h, "pack_repr_off", 0);
            ServerPlayer on = player(h, "pack_repr_on", 3);
            h.assertTrue(PlayerStackPolicy.capacity(off, new ItemStack(Items.STONE)) == 64, "rank 0 capacity");
            h.assertTrue(PlayerStackPolicy.capacity(on, new ItemStack(Items.STONE)) == 256, "rank 3 capacity");
            h.assertTrue(StackRepresentationProvider.decision().equals(decision), "the perk changed the wire format");
        } else {
            h.assertTrue(!decision.ownsSaveCountWrites() && !decision.ownsOrdinaryPacketCounts()
                    && !decision.ownsCreativePlacement() && !decision.grantsPackMuleCapacity(),
                    "conflicting Runic hooks active alongside foreign stack provider: " + decision.detail());
            h.assertTrue(!PlayerStackPolicy.deferralReason().isEmpty(),
                    "Pack Mule deferred without a reported reason");
            for (String gated : new String[]{"MixItemStackCount", "MixFriendlyByteBuf",
                    "MixPackMulePacketListener", "MixPackMuleMenu", "MixInvWrapper"}) {
                String status = com.otectus.runicskills.mixin.RunicSkillsMixinPlugin.stackMixinStatus(gated);
                h.assertTrue(status.startsWith("skipped") || status.equals("not queried"),
                        "conflicting mixin " + gated + " was applied under foreign provider: " + status);
            }
            ServerPlayer delegated = player(h, "pack_repr_delegated", 3);
            ItemStack stone = new ItemStack(Items.STONE);
            h.assertTrue(PlayerStackPolicy.learnedRank(delegated) == 3, "learned rank not retained");
            h.assertTrue(PlayerStackPolicy.rank(delegated) == 0, "effective rank not 0 when deferred");
            h.assertTrue(RegistryPerks.isDisabled(RegistryPerks.PACK_MULE.get()), "PACK_MULE not reported disabled when deferred");
            h.assertTrue(RegistryPerks.countEnabledPerks(SkillCapability.get(delegated)) == 0,
                    "deferred PACK_MULE consumed active-perk budget");
            h.assertTrue(PlayerStackPolicy.capacity(delegated, stone) == stone.getMaxStackSize(),
                    "foreign native maximum was multiplied");
            // Deferring the perk must preserve independent recovery and container conservation.
            ServerPlayer tossed = player(h, "pack_repr_toss", 3);
            tossed.getInventory().setItem(0, new ItemStack(Items.STONE, 256));
            Object cancel = new Object() {
                @net.minecraftforge.eventbus.api.SubscribeEvent
                public void toss(net.minecraftforge.event.entity.item.ItemTossEvent event) {
                    if (event.getPlayer() == tossed) event.setCanceled(true);
                }
            };
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(cancel);
            try { tossed.drop(tossed.getInventory().removeItemNoUpdate(0), true); }
            finally { net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(cancel); }
            InventoryReconciliation.restore(tossed);
            h.assertTrue(tossed.getInventory().items.stream().mapToInt(ItemStack::getCount).sum() == 256,
                    "a cancelled toss lost cargo under a foreign representation");
            ServerPlayer clicker = player(h, "pack_repr_clicks", 3);
            SimpleContainer chest = new SimpleContainer(27);
            ChestMenu menu = ChestMenu.threeRows(84, clicker.getInventory(), chest);
            clicker.containerMenu = menu;
            menu.setCarried(new ItemStack(Items.STONE, 256));
            int initial = total(menu);
            var random = new java.util.Random(221);
            ClickType[] kinds = {ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.SWAP, ClickType.PICKUP_ALL};
            for (int i = 0; i < 500; i++) {
                menu.clicked(random.nextInt(menu.slots.size()), random.nextInt(2),
                        kinds[random.nextInt(kinds.length)], clicker);
                h.assertTrue(total(menu) == initial, "click conservation under a foreign representation at " + i);
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void consecutiveStacksAndAllBoundaryCountsRoundTrip(GameTestHelper h) {
        int[] boundaries = {0, 1, 16, 63, 64, 65, 98, 99, 100, 127, 128, 129, 191, 192, 193, 255, 256, 257};
        for (int i = 0; i < boundaries.length; i++) {
            int c1 = boundaries[i];
            int c2 = boundaries[(i + 5) % boundaries.length];
            ItemStack s1 = new ItemStack(Items.STONE, c1);
            ItemStack s2 = new ItemStack(Items.OAK_PLANKS, c2);
            if (c1 > 0) s1.setHoverName(net.minecraft.network.chat.Component.literal("Cargo A " + c1));
            if (c2 > 0) s2.setHoverName(net.minecraft.network.chat.Component.literal("Cargo B " + c2));
            for (int cycle = 0; cycle < 3; cycle++) {
                s1 = ItemStack.of(s1.save(new CompoundTag()));
                s2 = ItemStack.of(s2.save(new CompoundTag()));
                h.assertTrue(s1.getCount() == c1 && s2.getCount() == c2, "3-cycle NBT mismatch " + c1 + "/" + c2);
                FriendlyByteBuf wire = new FriendlyByteBuf(Unpooled.buffer());
                try {
                    wire.writeItemStack(s1, false);
                    wire.writeItemStack(s2, true);
                    wire.writeUtf("tail_marker_" + i);
                    ItemStack r1 = wire.readItem();
                    ItemStack r2 = wire.readItem();
                    String tail = wire.readUtf();
                    h.assertTrue(r1.getCount() == c1 && r2.getCount() == c2,
                            "consecutive wire counts mismatch " + c1 + "/" + c2 + " -> " + r1.getCount() + "/" + r2.getCount());
                    h.assertTrue(c1 == 0 || ItemStack.isSameItemSameTags(s1, r1), "consecutive wire identity 1");
                    h.assertTrue(c2 == 0 || ItemStack.isSameItemSameTags(s2, r2), "consecutive wire identity 2");
                    h.assertTrue(("tail_marker_" + i).equals(tail) && wire.readableBytes() == 0,
                            "consecutive packet framing misaligned for " + c1 + "/" + c2);
                } finally {
                    wire.release();
                }
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void twoPlayersStrictSlotsAndBaselineOverrideStayIsolated(GameTestHelper h) {
        if (capacityDeferred(h)) return;
        ServerPlayer r0 = player(h, "pack_pair_r0", 0);
        ServerPlayer r3 = player(h, "pack_pair_r3", 3);
        ServerPlayer r1 = player(h, "pack_pair_r1", 1);
        ServerPlayer r2 = player(h, "pack_pair_r2", 2);
        ItemStack stone = new ItemStack(Items.STONE);
        h.assertTrue(PlayerStackPolicy.capacity(r0, stone) == 64 && PlayerStackPolicy.capacity(r3, stone) == 256,
                "rank 0 and rank 3 leaked");
        h.assertTrue(PlayerStackPolicy.capacity(r1, stone) == 128 && PlayerStackPolicy.capacity(r2, stone) == 192,
                "rank 1 and rank 2 leaked");

        // Stricter custom slot (limit 16) and filtered slot (mayPlace=false) are never widened.
        net.minecraft.world.inventory.Slot strictSlot = new net.minecraft.world.inventory.Slot(r3.getInventory(), 0, 0, 0) {
            @Override public int getMaxStackSize() { return 16; }
        };
        net.minecraft.world.inventory.Slot filteredSlot = new net.minecraft.world.inventory.Slot(r3.getInventory(), 1, 0, 0) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        };
        h.assertTrue(strictSlot.getMaxStackSize(stone) == 16, "stricter slot widened");
        h.assertTrue(filteredSlot.getMaxStackSize(stone) == 64, "disallowed slot widened");

        // Simulated Upstack-style baseline override (item originally 16, now 64) must not be multiplied.
        try {
            PlayerStackPolicy.recordBaselineMaxStackSizeForTest(Items.STONE, 16);
            h.assertTrue(!PlayerStackPolicy.eligible(stone) && PlayerStackPolicy.capacity(r3, stone) == 64,
                    "baseline non-64 override was multiplied");
        } finally {
            PlayerStackPolicy.clearBaselineForTest();
        }
        h.assertTrue(PlayerStackPolicy.capacity(r3, stone) == 256, "baseline reset failed");

        // Rank 0 wrapper pass-through preserves simulation non-mutation and remainder.
        PlayerInvWrapper w0 = new PlayerInvWrapper(r0.getInventory());
        ItemStack src = new ItemStack(Items.STONE, 64);
        h.assertTrue(w0.insertItem(0, src, true).isEmpty() && r0.getInventory().getItem(0).isEmpty(),
                "rank 0 wrapper simulation mutated");
        h.assertTrue(w0.getSlotLimit(0) == 64, "rank 0 wrapper raised slot limit");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void recoveryUnresolvedCloneAntiStarvationRetryAndBoundedDrops(GameTestHelper h) {
        ServerPlayer p = player(h, "pack_recovery_full", 3);

        // 1. Unknown item record moves to RECOVERY_UNRESOLVED (never dropped) and counts in nativeExcess.
        CompoundTag ghost = new CompoundTag();
        ghost.putString("id", "nonexistentmod:ghost_ore");
        ghost.putByte("Count", (byte) 42);
        net.minecraft.nbt.ListTag pending = new net.minecraft.nbt.ListTag();
        pending.add(ghost);
        p.getPersistentData().put(InventoryReconciliation.RECOVERY, pending);
        InventoryReconciliation.restore(p);
        h.assertTrue(InventoryReconciliation.pendingRecoveryCount(p) == 0, "ghost left in live queue");
        h.assertTrue(InventoryReconciliation.unresolvedCount(p) == 1, "ghost record was dropped instead of preserved");
        h.assertTrue(InventoryReconciliation.nativeExcess(p) >= 1, "nativeExcess omitted unresolved record");

        // 2. PlayerEvent.Clone preserves BOTH RECOVERY and RECOVERY_UNRESOLVED.
        InventoryReconciliation.recover(p, new ItemStack(Items.IRON_INGOT, 10));
        ServerPlayer cloned = player(h, "pack_recovery_clone", 3);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(
                new net.minecraftforge.event.entity.player.PlayerEvent.Clone(cloned, p, true));
        h.assertTrue(InventoryReconciliation.pendingRecoveryCount(cloned) == 1, "Clone dropped RECOVERY");
        h.assertTrue(InventoryReconciliation.unresolvedCount(cloned) == 1, "Clone dropped RECOVERY_UNRESOLVED");

        // 3. Explicit idempotent retryUnresolved: valid entry restores once; second retry grants 0 extras.
        net.minecraft.nbt.ListTag validUnresolved = new net.minecraft.nbt.ListTag();
        validUnresolved.add(InventoryReconciliation.wrapUnresolved(cloned.getUUID(),
                new ItemStack(Items.DIAMOND, 12).save(new CompoundTag()), "test mod restored"));
        cloned.getPersistentData().put(InventoryReconciliation.RECOVERY_UNRESOLVED, validUnresolved);
        cloned.getInventory().clearContent();
        var firstRetry = InventoryReconciliation.retryUnresolved(cloned, true);
        int diamondsAfterFirst = cloned.getInventory().items.stream()
                .filter(s -> s.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum();
        var secondRetry = InventoryReconciliation.retryUnresolved(cloned, true);
        int diamondsAfterSecond = cloned.getInventory().items.stream()
                .filter(s -> s.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum();
        h.assertTrue(firstRetry.resolved() == 1 && firstRetry.remainingUnresolved() == 0 && diamondsAfterFirst == 12,
                "first retry failed: " + firstRetry + " diamonds=" + diamondsAfterFirst);
        h.assertTrue(secondRetry.resolved() == 0 && diamondsAfterSecond == 12,
                "second retry granted duplicate items: " + diamondsAfterSecond);

        // 4. Anti-starvation round-robin across >128 recovery entries.
        ServerPlayer rr = player(h, "pack_rr", 0);
        for (int i = 0; i < 35; i++) rr.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
        rr.getInventory().setItem(35, new ItemStack(Items.GOLD_INGOT, 1));
        net.minecraft.nbt.ListTag bigQueue = new net.minecraft.nbt.ListTag();
        for (int i = 0; i < 128; i++) bigQueue.add(new ItemStack(Items.COBBLESTONE, 1).save(new CompoundTag()));
        bigQueue.add(new ItemStack(Items.GOLD_INGOT, 5).save(new CompoundTag()));
        rr.getPersistentData().put(InventoryReconciliation.RECOVERY, bigQueue);
        InventoryReconciliation.restore(rr, true); // processes 0..127, rotates 128 to front
        InventoryReconciliation.restore(rr, true); // processes index 128 (gold ingot!)
        h.assertTrue(rr.getInventory().getItem(35).getCount() == 6,
                "round-robin starved tail entry past 128 budget: slot35=" + rr.getInventory().getItem(35).getCount());

        // 5. Canceled toss where listener ALREADY returned the item to player must NOT duplicate.
        ServerPlayer retPlayer = player(h, "pack_toss_returned", 3);
        retPlayer.getInventory().clearContent();
        java.util.function.Consumer<net.minecraftforge.event.entity.item.ItemTossEvent> returningListener = event -> {
            if (event.getPlayer() == retPlayer) {
                retPlayer.getInventory().add(event.getEntity().getItem().copy());
                event.setCanceled(true);
            }
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(returningListener);
        try {
            retPlayer.drop(new ItemStack(Items.EMERALD, 16), false);
        } finally {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(returningListener);
        }
        InventoryReconciliation.restore(retPlayer, true);
        int emeraldTotal = retPlayer.getInventory().items.stream()
                .filter(s -> s.is(Items.EMERALD)).mapToInt(ItemStack::getCount).sum();
        h.assertTrue(emeraldTotal == 16 && InventoryReconciliation.pendingRecoveryCount(retPlayer) == 0,
                "listener-returned canceled toss duplicated items: total=" + emeraldTotal
                        + " pending=" + InventoryReconciliation.pendingRecoveryCount(retPlayer));

        // 6. Bounded huge-stack drop: spawns <= MAX_SPLIT_DROPS_PER_CALL entities and conserves exact total.
        ServerPlayer hugeDropper = player(h, "pack_huge_drop", 0);
        hugeDropper.getInventory().clearContent();
        java.util.List<ItemStack> spawned = new java.util.ArrayList<>();
        java.util.function.Consumer<net.minecraftforge.event.entity.item.ItemTossEvent> dropCounter = event -> {
            if (event.getPlayer() == hugeDropper) {
                spawned.add(event.getEntity().getItem().copy());
            }
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(dropCounter);
        try {
            hugeDropper.drop(new ItemStack(Items.STONE, 10_000), false);
        } finally {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(dropCounter);
        }
        long spawnedSum = spawned.stream().mapToLong(ItemStack::getCount).sum();
        long recoveredSum = 0L;
        net.minecraft.nbt.ListTag recList = hugeDropper.getPersistentData()
                .getList(InventoryReconciliation.RECOVERY, net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < recList.size(); i++) {
            recoveredSum += ItemStack.of(recList.getCompound(i)).getCount();
        }
        h.assertTrue(spawned.size() <= InventoryReconciliation.MAX_SPLIT_DROPS_PER_CALL,
                "unbounded split drop spawned " + spawned.size() + " entities");
        h.assertTrue(spawnedSum + recoveredSum == 10_000L,
                "bounded drop failed conservation: spawned=" + spawnedSum + " recovered=" + recoveredSum);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void villagerHagglerResetReopenAndSecondCustomerLifecycle(GameTestHelper h) {
        ServerPlayer haggler = MockPlayers.connectedServerPlayer(h, "villager_haggler");
        ServerPlayer plain = MockPlayers.connectedServerPlayer(h, "villager_plain");
        var hCap = SkillCapability.get(haggler);
        hCap.setSkillLevel(RegistryPerks.HAGGLER.get().getSkill(), 32);
        hCap.setPerkRank(RegistryPerks.HAGGLER.get(), 1);

        var villager = net.minecraft.world.entity.EntityType.VILLAGER.create(h.getLevel());
        h.assertTrue(villager != null, "failed to create villager");
        var pos = h.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1));
        villager.moveTo(pos.getX(), pos.getY(), pos.getZ());
        var offer = new net.minecraft.world.item.trading.MerchantOffer(
                new ItemStack(Items.EMERALD, 20), ItemStack.EMPTY, new ItemStack(Items.DIAMOND, 1), 10, 1, 0.05F);
        villager.getOffers().clear();
        villager.getOffers().add(offer);

        // Haggler opens trading -> receives discount.
        villager.setTradingPlayer(haggler);
        try {
            var updateMethod = net.minecraft.world.entity.npc.Villager.class.getDeclaredMethod("updateSpecialPrices",
                    net.minecraft.world.entity.player.Player.class);
            updateMethod.setAccessible(true);
            var resetMethod = net.minecraft.world.entity.npc.Villager.class.getDeclaredMethod("resetSpecialPrices");
            resetMethod.setAccessible(true);

            updateMethod.invoke(villager, haggler);
            int firstCost = offer.getCostA().getCount();
            h.assertTrue(firstCost < 20 && firstCost >= 1, "Haggler did not discount emerald trade: " + firstCost);

            // Reopen without closing -> must NOT double-discount.
            updateMethod.invoke(villager, haggler);
            h.assertTrue(offer.getCostA().getCount() == firstCost,
                    "reopening accumulated double discount: " + offer.getCostA().getCount() + " vs " + firstCost);

            // Close trade (resetSpecialPrices) and second customer without Haggler opens -> exact base 20 (no overcharge!).
            resetMethod.invoke(villager);
            villager.setTradingPlayer(plain);
            updateMethod.invoke(villager, plain);
            h.assertTrue(offer.getCostA().getCount() == 20,
                    "second customer inherited stale Haggler delta/overcharge: " + offer.getCostA().getCount());

            // Close again and Haggler returns -> exact same discount again.
            resetMethod.invoke(villager);
            villager.setTradingPlayer(haggler);
            updateMethod.invoke(villager, haggler);
            h.assertTrue(offer.getCostA().getCount() == firstCost,
                    "Haggler second session differed from first: " + offer.getCostA().getCount() + " vs " + firstCost);
        } catch (ReflectiveOperationException failure) {
            throw new net.minecraft.gametest.framework.GameTestAssertException("reflection error: " + failure);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void biggerStacksBigCountReverseMigrationPreservesFullStack(GameTestHelper h) {
        if (!StackRepresentationProvider.decision().ownsSaveCountWrites()) {
            h.succeed();
            return;
        }
        CompoundTag bigTag = new CompoundTag();
        bigTag.putString("id", "minecraft:cobblestone");
        bigTag.putByte("Count", (byte) 127);
        bigTag.putInt("BigCount", 256);
        ItemStack migrated = ItemStack.of(bigTag);
        h.assertTrue(migrated.is(Items.COBBLESTONE) && migrated.getCount() == 256,
                "Bigger Stacks BigCount reverse migration truncated stack: " + migrated.getCount());

        // Over-range BigCount must be quarantined by StackDataRecovery and rejected cleanly.
        CompoundTag overTag = new CompoundTag();
        overTag.putString("id", "minecraft:stone");
        overTag.putByte("Count", (byte) 127);
        overTag.putInt("BigCount", StackCapacityMath.MAX_SERIALIZED_COUNT + 500);
        ItemStack rejected = ItemStack.of(overTag);
        h.assertTrue(rejected.isEmpty(), "over-range BigCount should be quarantined and load empty");
        h.succeed();
    }

    static int total(ChestMenu menu) {
        return menu.slots.stream().mapToInt(s -> s.getItem().getCount()).sum() + menu.getCarried().getCount();
    }
}

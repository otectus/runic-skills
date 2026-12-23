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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.wrapper.PlayerInvWrapper;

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
    /**
     * Counts survive both of the 1.21.1 representations with their components and the bytes after
     * them: the owner's own inventory record on disk ({@code MixInventory}: vanilla fields at most 99
     * plus the granted count), and vanilla's VarInt item stream codec on the wire. The creative-slot
     * packet, which re-validates through {@code ItemStack.CODEC}, round-trips a Pack Mule count too.
     */
    @GameTest(template = "empty")
    public static void countsRoundTripWithMetadataAndFollowingFields(GameTestHelper h) {
        ServerPlayer owner = player(h, "pack_round_trip", 3);
        var registries = h.getLevel().registryAccess();
        for (int count : new int[]{0, 1, 16, 63, 64, 65, 99, 100, 127, 128, 129, 191, 192, 193, 255, 256}) {
            ItemStack item = new ItemStack(Items.STONE, count);
            if (count > 0) com.otectus.runicskills.common.util.StackData.editCustom(item, tag -> tag.putString("identity", "named cargo"));
            for (int repeat = 0; repeat < 3; repeat++) {
                owner.getInventory().clearContent();
                owner.getInventory().setItem(0, item.copy());
                var saved = owner.getInventory().save(new net.minecraft.nbt.ListTag());
                owner.getInventory().clearContent();
                owner.getInventory().load(saved);
                ItemStack loaded = owner.getInventory().getItem(0);
                h.assertTrue(loaded.getCount() == count && (count == 0 || ItemStack.isSameItemSameComponents(item, loaded)),
                        "save count " + count + " -> " + loaded.getCount());
                item = loaded.copy();
                var wire = new net.minecraft.network.RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
                try {
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(wire, item); wire.writeUtf("following field");
                    ItemStack received = ItemStack.OPTIONAL_STREAM_CODEC.decode(wire);
                    h.assertTrue(received.getCount() == count, "wire count " + count);
                    h.assertTrue(count == 0 || ItemStack.isSameItemSameComponents(item, received), "wire identity " + count);
                    h.assertTrue(wire.readUtf().equals("following field") && wire.readableBytes() == 0, "packet framing");
                } finally { wire.release(); }
                if (count > 0 && StackRepresentationProvider.selected().ownsNetworkCount()) {
                    var creative = new net.minecraft.network.RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
                    try {
                        var packet = new net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket(36, item);
                        net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket.STREAM_CODEC.encode(creative, packet);
                        var decoded = net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket.STREAM_CODEC.decode(creative);
                        h.assertTrue(decoded.itemStack().getCount() == count, "creative slot codec count " + count);
                    } finally { creative.release(); }
                }
            }
        }
        owner.getInventory().clearContent();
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
            @net.neoforged.bus.api.SubscribeEvent
            public void toss(net.neoforged.neoforge.event.entity.item.ItemTossEvent event) {
                if (event.getPlayer() == p) event.setCanceled(true);
            }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(cancel);
        try {
            p.drop(new ItemStack(Items.STONE, 256), true);
            InventoryReconciliation.restore(p);
            h.assertTrue(p.getInventory().getItem(0).getCount() == 256, "canceled whole toss lost cargo");
            p.containerMenu = p.inventoryMenu;
            p.inventoryMenu.clicked(36, 0, ClickType.THROW, p);
            h.assertTrue(p.getInventory().getItem(0).getCount() == 255, "single toss did not remove exactly one before recovery");
        }
        finally { net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(cancel); }
        InventoryReconciliation.restore(p);
        h.assertTrue(p.getInventory().getItem(0).getCount() == 256, "canceled drop lost cargo");
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void refusedDeathSpawnsRecoverAndGravesKeepOwnership(GameTestHelper h) {
        ServerPlayer p = player(h, "pack_refused_death", 3);
        p.getInventory().setItem(0, new ItemStack(Items.STONE, 256));
        var cargo = p.getInventory().getItem(0); com.otectus.runicskills.common.util.StackData.editCustom(cargo, tag -> tag.putBoolean("pack_death_fixture", true));
        Object refuse = new Object() {
            @net.neoforged.bus.api.SubscribeEvent public void refuseDeathEntity(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
                if (event.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity item
                        && com.otectus.runicskills.common.util.StackData.custom(item.getItem()).getBoolean("pack_death_fixture")) event.setCanceled(true);
            }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(refuse);
        try { p.die(p.damageSources().generic()); }
        finally { net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(refuse); }
        InventoryReconciliation.restore(p);
        h.assertTrue(p.getInventory().items.stream().mapToInt(ItemStack::getCount).sum() == 256, "refused death spawn lost cargo");
        ServerPlayer graveOwner = player(h, "pack_grave", 3);
        graveOwner.getInventory().setItem(0, new ItemStack(Items.STONE, 256));
        java.util.List<ItemStack> grave = new java.util.ArrayList<>();
        Object capture = new Object() {
            @net.neoforged.bus.api.SubscribeEvent public void graveOwnsDrops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
                if (event.getEntity() == graveOwner) { event.getDrops().forEach(e -> grave.add(e.getItem().copy())); event.setCanceled(true); }
            }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(capture);
        try { graveOwner.die(graveOwner.damageSources().generic()); }
        finally { net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(capture); }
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
            @net.neoforged.bus.api.SubscribeEvent public void nativeMenuToss(net.neoforged.neoforge.event.entity.item.ItemTossEvent event) {
                if (event.getPlayer() == p) drops.add(event.getEntity().getItem().copy());
            }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(observer);
        try { menu.clicked(54, 1, ClickType.THROW, p); }
        finally { net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(observer); }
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
    @GameTest(template = "empty")
    public static void malformedCountsAndCreativeForgeryCannotGrantItems(GameTestHelper h) {
        if (capacityDeferred(h)) return;
        // A saved record whose count no codec accepts is preserved losslessly, never turned into items.
        var unsupported = (CompoundTag) new ItemStack(Items.STONE).save(h.getLevel().registryAccess(), new CompoundTag());
        unsupported.putInt("count", Integer.MAX_VALUE);
        unsupported.putString("identity", "foreign count");
        var recovery = com.otectus.runicskills.common.inventory.StackDataRecovery.preserveInvalid(unsupported);
        try { h.assertTrue(net.minecraft.nbt.NbtIo.readCompressed(recovery, net.minecraft.nbt.NbtAccounter.unlimitedHeap()).equals(unsupported), "invalid saved data was not preserved losslessly"); }
        catch (java.io.IOException failure) { throw new IllegalStateException(failure); }
        // On the wire a non-positive count is the empty stack, never items; on the creative-slot codec
        // a count beyond the representation bound is refused at decode.
        for (int count : new int[]{0, -1, Integer.MIN_VALUE}) {
            var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), h.getLevel().registryAccess());
            try {
                buf.writeVarInt(count);
                h.assertTrue(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf).isEmpty(), "non-positive wire count produced items: " + count);
            } finally { buf.release(); }
        }
        if (StackRepresentationProvider.selected().ownsNetworkCount()) {
            for (int count : new int[]{StackCapacityMath.MAX_SERIALIZED_COUNT + 1, Integer.MAX_VALUE}) {
                var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), h.getLevel().registryAccess());
                try {
                    buf.writeShort(36);
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, new ItemStack(Items.STONE, count));
                    boolean rejected = false;
                    try { net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket.STREAM_CODEC.decode(buf); }
                    catch (io.netty.handler.codec.DecoderException expected) { rejected = true; }
                    h.assertTrue(rejected, "creative slot codec accepted an unbounded count: " + count);
                } finally { buf.release(); }
            }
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
        var recipe = h.getLevel().getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.parse("minecraft:bread")).orElseThrow();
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
            h.assertTrue(net.neoforged.fml.ModList.get().isLoaded(expectedProfileMod),
                    "requested profile mod '" + expectedProfileMod + "' did not load");
        }

        boolean foreignGlobalMod = net.neoforged.fml.ModList.get().isLoaded("biggerstacks")
                || net.neoforged.fml.ModList.get().isLoaded("megastacks")
                || net.neoforged.fml.ModList.get().isLoaded("allstacksinfinite")
                || net.neoforged.fml.ModList.get().isLoaded("bigstacks")
                || net.neoforged.fml.ModList.get().isLoaded("stackcraft")
                || net.neoforged.fml.ModList.get().isLoaded("stacksizetweaks");
        if (!foreignGlobalMod) {
            h.assertTrue(provider == StackRepresentationProvider.RUNIC, "unexpected owner " + provider);
            h.assertTrue(decision.ownsSaveCountWrites() && decision.ownsCreativeDecode()
                    && decision.ownsCreativePlacement() && decision.grantsPackMuleCapacity(),
                    "Runic count/capacity flags inactive");
            h.assertTrue(decision.maxRepresentableCount() == StackCapacityMath.MAX_SERIALIZED_COUNT, "Runic bound changed");
            h.assertTrue(PlayerStackPolicy.deferralReason().isEmpty(), "Pack Mule deferred with no foreign global provider");
            ServerPlayer off = player(h, "pack_repr_off", 0);
            ServerPlayer on = player(h, "pack_repr_on", 3);
            h.assertTrue(PlayerStackPolicy.capacity(off, new ItemStack(Items.STONE)) == 64, "rank 0 capacity");
            h.assertTrue(PlayerStackPolicy.capacity(on, new ItemStack(Items.STONE)) == 256, "rank 3 capacity");
            h.assertTrue(StackRepresentationProvider.decision().equals(decision), "the perk changed the wire format");
        } else {
            h.assertTrue(!decision.ownsSaveCountWrites() && !decision.ownsCreativeDecode()
                    && !decision.ownsCreativePlacement() && !decision.grantsPackMuleCapacity(),
                    "conflicting Runic hooks active alongside foreign global provider: " + decision.detail());
            h.assertTrue(decision.readsLegacyRunicSaves(), "legacy runicskills:count sidecar reads were disabled");
            h.assertTrue(!PlayerStackPolicy.deferralReason().isEmpty(),
                    "Pack Mule deferred without a reported reason");
            for (String gated : new String[]{"MixCreativeSlotCodec", "MixPackMulePacketListener",
                    "MixPackMuleMenu", "MixInvWrapper"}) {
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
            ServerPlayer tossed = player(h, "pack_repr_toss", 3);
            tossed.getInventory().setItem(0, new ItemStack(Items.STONE, 256));
            Object cancel = new Object() {
                @net.neoforged.bus.api.SubscribeEvent
                public void toss(net.neoforged.neoforge.event.entity.item.ItemTossEvent event) {
                    if (event.getPlayer() == tossed) event.setCanceled(true);
                }
            };
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(cancel);
            try { tossed.drop(tossed.getInventory().removeItemNoUpdate(0), true); }
            finally { net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(cancel); }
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
        ServerPlayer owner = player(h, "pack_consec", 3);
        var registries = h.getLevel().registryAccess();
        int[] boundaries = {0, 1, 16, 63, 64, 65, 98, 99, 100, 127, 128, 129, 191, 192, 193, 255, 256, 257};
        for (int i = 0; i < boundaries.length; i++) {
            int c1 = boundaries[i];
            int c2 = boundaries[(i + 5) % boundaries.length];
            ItemStack s1 = new ItemStack(Items.STONE, c1);
            ItemStack s2 = new ItemStack(Items.OAK_PLANKS, c2);
            if (c1 > 0) s1.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                    net.minecraft.network.chat.Component.literal("Cargo A " + c1));
            if (c2 > 0) s2.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                    net.minecraft.network.chat.Component.literal("Cargo B " + c2));
            for (int cycle = 0; cycle < 3; cycle++) {
                owner.getInventory().clearContent();
                owner.getInventory().setItem(0, s1.copy());
                owner.getInventory().setItem(1, s2.copy());
                var saved = owner.getInventory().save(new net.minecraft.nbt.ListTag());
                owner.getInventory().clearContent();
                owner.getInventory().load(saved);
                s1 = owner.getInventory().getItem(0).copy();
                s2 = owner.getInventory().getItem(1).copy();
                h.assertTrue(s1.getCount() == c1 && s2.getCount() == c2,
                        "3-cycle inventory save mismatch " + c1 + "/" + c2);
                var wire = new net.minecraft.network.RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
                try {
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(wire, s1);
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(wire, s2);
                    wire.writeUtf("tail_marker_" + i);
                    ItemStack r1 = ItemStack.OPTIONAL_STREAM_CODEC.decode(wire);
                    ItemStack r2 = ItemStack.OPTIONAL_STREAM_CODEC.decode(wire);
                    String tail = wire.readUtf();
                    h.assertTrue(r1.getCount() == c1 && r2.getCount() == c2,
                            "consecutive wire counts mismatch " + c1 + "/" + c2);
                    h.assertTrue(c1 == 0 || ItemStack.isSameItemSameComponents(s1, r1), "wire identity 1");
                    h.assertTrue(c2 == 0 || ItemStack.isSameItemSameComponents(s2, r2), "wire identity 2");
                    h.assertTrue(("tail_marker_" + i).equals(tail) && wire.readableBytes() == 0,
                            "consecutive packet framing misaligned for " + c1 + "/" + c2);
                } finally {
                    wire.release();
                }
            }
        }
        owner.getInventory().clearContent();
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void sidecarMigrationAndAmbiguityPreserveAllItems(GameTestHelper h) {
        var registries = h.getLevel().registryAccess();
        var runicDecision = StackRepresentationProvider.evaluateArtifacts(java.util.List.of());
        var foreignDecision = StackRepresentationProvider.evaluateArtifacts(java.util.List.of(
                new StackRepresentationProvider.ArtifactMetadata(
                        "stackcraft", "1.21.1-0.6.0",
                        "31504faa11a2538dbcb6ea2dcd6f2ae3f8e74efdd98bfa3c514d93d448923527",
                        "com.iactu.stackcraft.mixin",
                        java.util.List.of("stackcraft.mixins.json"),
                        java.util.Set.of("com.iactu.stackcraft.mixin.ItemStackMixin",
                                "com.iactu.stackcraft.mixin.DataComponentsMixin"),
                        true)));

        // 1. Runic -> Foreign transition: genuine runicskills:count=256 beside native count=99 restores 256!
        ItemStack named = new ItemStack(Items.STONE, 99);
        named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                net.minecraft.network.chat.Component.literal("Migrated Cargo"));
        CompoundTag runicSidecarSlot = (CompoundTag) named.save(registries, new CompoundTag());
        runicSidecarSlot.putInt(com.otectus.runicskills.common.inventory.RunicStackCodec.COUNT, 256);

        var migrated = com.otectus.runicskills.common.inventory.RunicStackCodec.loadInventorySlot(
                runicSidecarSlot, registries, tag -> ItemStack.parse(registries, tag), foreignDecision);
        h.assertTrue(migrated.isPresent() && migrated.get().getCount() == 256
                && "Migrated Cargo".equals(migrated.get().getHoverName().getString()),
                "Runic -> foreign migration lost count or name: " + migrated);

        // 2. Foreign native count > 1,048,576 (no sidecar) must pass through untouched under foreignDecision!
        CompoundTag hugeForeignSlot = (CompoundTag) new ItemStack(Items.STONE, 1).save(registries, new CompoundTag());
        hugeForeignSlot.putInt("count", 5_000_000);
        var loadedForeign = com.otectus.runicskills.common.inventory.RunicStackCodec.loadInventorySlot(
                hugeForeignSlot, registries,
                tag -> {
                    CompoundTag c = (CompoundTag) tag;
                    int cnt = c.getInt("count");
                    ItemStack parsed = new ItemStack(Items.STONE, cnt);
                    return java.util.Optional.of(parsed);
                },
                foreignDecision);
        h.assertTrue(loadedForeign.isPresent() && loadedForeign.get().getCount() == 5_000_000,
                "foreign native count > 1,048,576 was wrongly capped: " + loadedForeign);

        // 3. Reverse transition (Foreign -> Runic): native count=256 without sidecar restores 256!
        CompoundTag reverseSlot = (CompoundTag) new ItemStack(Items.STONE, 1).save(registries, new CompoundTag());
        reverseSlot.putInt("count", 256);
        var reversed = com.otectus.runicskills.common.inventory.RunicStackCodec.loadInventorySlot(
                reverseSlot, registries, tag -> ItemStack.parse(registries, tag), runicDecision);
        h.assertTrue(reversed.isPresent() && reversed.get().getCount() == 256,
                "Foreign -> Runic reverse migration lost count: " + reversed);

        // 4. Ambiguous records (native=40 + sidecar=256; native=300 + sidecar=256): never additive!
        CompoundTag ambigLow = (CompoundTag) new ItemStack(Items.STONE, 40).save(registries, new CompoundTag());
        ambigLow.putInt(com.otectus.runicskills.common.inventory.RunicStackCodec.COUNT, 256);
        var resLow = com.otectus.runicskills.common.inventory.RunicStackCodec.loadInventorySlot(
                ambigLow, registries, tag -> ItemStack.parse(registries, tag), foreignDecision);
        h.assertTrue(resLow.isPresent() && resLow.get().getCount() == 40,
                "ambiguous low native + sidecar invented items: " + resLow);

        CompoundTag ambigHigh = (CompoundTag) new ItemStack(Items.STONE, 1).save(registries, new CompoundTag());
        ambigHigh.putInt("count", 300);
        ambigHigh.putInt(com.otectus.runicskills.common.inventory.RunicStackCodec.COUNT, 256);
        var resHigh = com.otectus.runicskills.common.inventory.RunicStackCodec.loadInventorySlot(
                ambigHigh, registries,
                tag -> java.util.Optional.of(new ItemStack(Items.STONE, ((CompoundTag) tag).getInt("count"))),
                foreignDecision);
        h.assertTrue(resHigh.isPresent() && resHigh.get().getCount() == 300,
                "ambiguous foreign count + stale sidecar altered foreign count: " + resHigh);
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

        net.minecraft.world.inventory.Slot strictSlot = new net.minecraft.world.inventory.Slot(r3.getInventory(), 0, 0, 0) {
            @Override public int getMaxStackSize() { return 16; }
        };
        net.minecraft.world.inventory.Slot filteredSlot = new net.minecraft.world.inventory.Slot(r3.getInventory(), 1, 0, 0) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        };
        h.assertTrue(strictSlot.getMaxStackSize(stone) == 16, "stricter slot widened");
        h.assertTrue(filteredSlot.getMaxStackSize(stone) == 64, "disallowed slot widened");

        // Explicit DataComponents.MAX_STACK_SIZE patch raising a non-64 item to 64 must be respected (never multiplied).
        ItemStack patched = new ItemStack(Items.ENDER_PEARL);
        patched.set(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE, 64);
        h.assertTrue(patched.getMaxStackSize() == 64, "patch did not raise ender pearl max stack size to 64");
        h.assertTrue(!PlayerStackPolicy.eligible(patched) && PlayerStackPolicy.capacity(r3, patched) == 64,
                "patched max_stack_size stack was multiplied");

        // Simulated Upstack baseline override (formerly non-64 item raised to 64) must not be multiplied.
        try {
            PlayerStackPolicy.recordBaselineMaxStackSizeForTest(Items.STONE, 16);
            h.assertTrue(!PlayerStackPolicy.eligible(stone) && PlayerStackPolicy.capacity(r3, stone) == 64,
                    "baseline non-64 override was multiplied");
        } finally {
            PlayerStackPolicy.clearBaselineForTest();
        }
        h.assertTrue(PlayerStackPolicy.capacity(r3, stone) == 256, "baseline reset failed");

        PlayerInvWrapper w0 = new PlayerInvWrapper(r0.getInventory());
        ItemStack src = new ItemStack(Items.STONE, 64);
        h.assertTrue(w0.insertItem(0, src, true).isEmpty() && r0.getInventory().getItem(0).isEmpty(),
                "rank 0 wrapper simulation mutated");
        h.assertTrue(w0.getSlotLimit(0) == r0.getInventory().getMaxStackSize(),
                "rank 0 wrapper altered native slot limit: " + w0.getSlotLimit(0));
        h.assertTrue(new PlayerInvWrapper(r3.getInventory()).getSlotLimit(0) == 256,
                "rank 3 wrapper did not expose 256 limit");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void recoveryUnresolvedCloneAntiStarvationRetryAndBoundedDrops(GameTestHelper h) {
        ServerPlayer p = player(h, "pack_recovery_full", 3);

        CompoundTag ghost = new CompoundTag();
        ghost.putString("id", "nonexistentmod:ghost_ore");
        ghost.putInt("count", 1);
        ghost.putInt(com.otectus.runicskills.common.inventory.RunicStackCodec.COUNT, 42);
        net.minecraft.nbt.ListTag pending = new net.minecraft.nbt.ListTag();
        pending.add(ghost);
        p.getPersistentData().put(InventoryReconciliation.RECOVERY, pending);
        InventoryReconciliation.restore(p);
        h.assertTrue(InventoryReconciliation.pendingRecoveryCount(p) == 0, "ghost left in live queue");
        h.assertTrue(InventoryReconciliation.unresolvedCount(p) == 1, "ghost record was dropped");
        h.assertTrue(InventoryReconciliation.nativeExcess(p) >= 1, "nativeExcess omitted unresolved record");

        InventoryReconciliation.recover(p, new ItemStack(Items.IRON_INGOT, 10));
        ServerPlayer cloned = player(h, "pack_recovery_clone", 3);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
                new net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone(cloned, p, true));
        h.assertTrue(InventoryReconciliation.pendingRecoveryCount(cloned) == 1, "Clone dropped RECOVERY");
        h.assertTrue(InventoryReconciliation.unresolvedCount(cloned) == 1, "Clone dropped RECOVERY_UNRESOLVED");

        net.minecraft.nbt.ListTag validUnresolved = new net.minecraft.nbt.ListTag();
        validUnresolved.add(InventoryReconciliation.wrapUnresolved(cloned.getUUID(),
                com.otectus.runicskills.common.inventory.RunicStackCodec.save(
                        new ItemStack(Items.DIAMOND, 12), h.getLevel().registryAccess()),
                "test mod restored"));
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

        ServerPlayer rr = player(h, "pack_rr", 0);
        for (int i = 0; i < 35; i++) rr.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
        rr.getInventory().setItem(35, new ItemStack(Items.GOLD_INGOT, 1));
        net.minecraft.nbt.ListTag bigQueue = new net.minecraft.nbt.ListTag();
        for (int i = 0; i < 128; i++) {
            bigQueue.add(com.otectus.runicskills.common.inventory.RunicStackCodec.save(
                    new ItemStack(Items.COBBLESTONE, 1), h.getLevel().registryAccess()));
        }
        bigQueue.add(com.otectus.runicskills.common.inventory.RunicStackCodec.save(
                new ItemStack(Items.GOLD_INGOT, 5), h.getLevel().registryAccess()));
        rr.getPersistentData().put(InventoryReconciliation.RECOVERY, bigQueue);
        InventoryReconciliation.restore(rr, true);
        InventoryReconciliation.restore(rr, true);
        h.assertTrue(rr.getInventory().getItem(35).getCount() == 6,
                "round-robin starved tail entry past 128 budget: slot35=" + rr.getInventory().getItem(35).getCount());

        ServerPlayer retPlayer = player(h, "pack_toss_returned", 3);
        retPlayer.getInventory().clearContent();
        Object returningListener = new Object() {
            @net.neoforged.bus.api.SubscribeEvent
            public void toss(net.neoforged.neoforge.event.entity.item.ItemTossEvent event) {
                if (event.getPlayer() == retPlayer) {
                    retPlayer.getInventory().add(event.getEntity().getItem().copy());
                    event.setCanceled(true);
                }
            }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(returningListener);
        try {
            retPlayer.drop(new ItemStack(Items.EMERALD, 16), false);
        } finally {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(returningListener);
        }
        InventoryReconciliation.restore(retPlayer, true);
        int emeraldTotal = retPlayer.getInventory().items.stream()
                .filter(s -> s.is(Items.EMERALD)).mapToInt(ItemStack::getCount).sum();
        h.assertTrue(emeraldTotal == 16 && InventoryReconciliation.pendingRecoveryCount(retPlayer) == 0,
                "listener-returned canceled toss duplicated items: total=" + emeraldTotal);

        ServerPlayer hugeDropper = player(h, "pack_huge_drop", 0);
        hugeDropper.getInventory().clearContent();
        java.util.List<ItemStack> spawned = new java.util.ArrayList<>();
        Object dropCounter = new Object() {
            @net.neoforged.bus.api.SubscribeEvent
            public void toss(net.neoforged.neoforge.event.entity.item.ItemTossEvent event) {
                if (event.getPlayer() == hugeDropper) {
                    spawned.add(event.getEntity().getItem().copy());
                }
            }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(dropCounter);
        try {
            hugeDropper.drop(new ItemStack(Items.STONE, 10_000), false);
        } finally {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(dropCounter);
        }
        long spawnedSum = spawned.stream().mapToLong(ItemStack::getCount).sum();
        long recoveredSum = 0L;
        net.minecraft.nbt.ListTag recList = hugeDropper.getPersistentData()
                .getList(InventoryReconciliation.RECOVERY, net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < recList.size(); i++) {
            recoveredSum += com.otectus.runicskills.common.inventory.RunicStackCodec.load(
                    recList.getCompound(i), h.getLevel().registryAccess()).getCount();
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
                new net.minecraft.world.item.trading.ItemCost(Items.EMERALD, 20),
                java.util.Optional.empty(), new ItemStack(Items.DIAMOND, 1), 10, 1, 0.05F);
        villager.getOffers().clear();
        villager.getOffers().add(offer);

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

            updateMethod.invoke(villager, haggler);
            h.assertTrue(offer.getCostA().getCount() == firstCost,
                    "reopening accumulated double discount: " + offer.getCostA().getCount() + " vs " + firstCost);

            resetMethod.invoke(villager);
            villager.setTradingPlayer(plain);
            updateMethod.invoke(villager, plain);
            h.assertTrue(offer.getCostA().getCount() == 20,
                    "second customer inherited stale Haggler delta/overcharge: " + offer.getCostA().getCount());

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

    static int total(ChestMenu menu) {
        return menu.slots.stream().mapToInt(s -> s.getItem().getCount()).sum() + menu.getCarried().getCount();
    }
}

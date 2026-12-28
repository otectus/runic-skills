package com.otectus.runicskills.integration.tide;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.HandsOnFishingPresence;
import com.otectus.runicskills.integration.common.IntegrationLimits;
import com.otectus.runicskills.integration.common.IntegrationModule;
import com.otectus.runicskills.integration.common.IntegrationRuntime;
import com.otectus.runicskills.integration.lock.LockAction;
import com.otectus.runicskills.registry.RegistryPerks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Bridges Hands-On Fishing's cast, wait, fight, bait, landing, species-pool, and live-journal
 * lifecycle into Runic Skills' Tide perks and Powers without loading any {@code com.pockyl.*}
 * class directly at link time.
 *
 * <p>Rod durability perks/Powers ({@code tide_patient_hands}, {@code tide_careful_landing},
 * {@code tide_unbroken_thread}) are NOT synthesized here because Hands-On Fishing retires Tide's
 * rods and makes {@code RodItem.isDamageable()} return {@code false}; those three features are
 * suspended via {@code FeatureAvailability.Reason.OWNED_BY_OTHER_MOD} without refunds.</p>
 */
public final class HandsOnTideBridge {
    private static final String HANDSON_NAMESPACE = "handson_fishing";
    private static final String HANDSON_ROD_PATH = "rod";

    private record Live(TideCatchLedger.Cast cast, ItemStack rod) {}

    private static final TideCatchLedger LEDGER = new TideCatchLedger();
    private static final Map<UUID, Live> LIVE = new HashMap<>();
    private static final Map<Entity, Double> CAST_PREPARATION = new WeakHashMap<>();
    private static final AtomicLong GENERATION = new AtomicLong();
    private static final ThreadLocal<LandingScope> LANDING = new ThreadLocal<>();

    private static volatile boolean probed;
    private static Method anglerLinkOf;
    private static Method anglerLinkFishing;
    private static Method tackleAngler;
    private static Method tackleRod;
    private static Method tackleOnLine;
    private static Field catchTackle;
    private static Field catchFromLava;
    private static Field catchFromAir;
    private static Method rodTackleSlots;
    private static Method rodTackleHookStack;
    private static Method tideTackleTempShift;
    private static Method tideBridgeContext;

    public HandsOnTideBridge() {
    }

    /** Pure policy: allows Sneak+Right-Click tackle assembly below the fishing skill threshold. */
    public static boolean isRodPreparationAllowed(@Nullable ResourceLocation itemId,
                                                  boolean sneaking,
                                                  boolean activelyFishing) {
        return itemId != null
                && HANDSON_NAMESPACE.equals(itemId.getNamespace())
                && HANDSON_ROD_PATH.equals(itemId.getPath())
                && sneaking
                && !activelyFishing;
    }

    /**
     * Converts Tide's normal-window bonus ({@code 0.00..0.06}) into a bounded multiplier applied to
     * Hands-On Fishing's {@code FishFight.escaping(slackScale, tearScale, neverLost)} scales.
     * Lower scales widen slack and tension forgiveness without breaking fish fights.
     */
    public static double fightEscapeScale(double windowBonus) {
        double forgiveness = IntegrationLimits.bounded(windowBonus, 0.0, 0.06) * 4.0;
        return IntegrationLimits.bounded(1.0 - forgiveness, 0.75, 1.0);
    }

    /** Applies the shared 25% cap / 6-tick floor cast-preparation reduction to a lure wait time. */
    public static int adjustedWaitTicks(int nativeWaitTicks, double totalPreparationReduction) {
        return IntegrationLimits.preparation(nativeWaitTicks, totalPreparationReduction);
    }

    /** Maps Hands-On Fishing's medium flags into canonical Tide medium identifiers. */
    public static String resolveMedium(boolean fromLava, boolean fromAir) {
        if (fromLava) return "tide:lava";
        if (fromAir) return "tide:void";
        return "tide:water";
    }

    public static void probe() throws ReflectiveOperationException {
        ClassLoader loader = HandsOnTideBridge.class.getClassLoader();
        Class<?> anglerLink = Class.forName("com.pockyl.handson_fishing.tackle.AnglerLink", false, loader);
        Class<?> tackle = Class.forName("com.pockyl.handson_fishing.tackle.TackleEntity", false, loader);
        Class<?> catchCls = Class.forName("com.pockyl.handson_fishing.tackle.Catch", false, loader);
        Class.forName("com.pockyl.handson_fishing.tackle.CatchRoll", false, loader);
        Class.forName("com.pockyl.handson_fishing.tackle.Landing", false, loader);
        Class<?> rodTackle = Class.forName("com.pockyl.handson_fishing.rod.RodTackle", false, loader);
        Class<?> tideTackle = Class.forName("com.pockyl.handson_fishing.compat.tide.TideTackle", false, loader);
        Class<?> tideBridge = Class.forName("com.pockyl.handson_fishing.compat.tide.TideBridge", false, loader);

        anglerLinkOf = anglerLink.getMethod("of", Player.class);
        anglerLinkFishing = anglerLink.getMethod("fishing", Player.class);
        tackleAngler = tackle.getMethod("angler");
        tackleRod = tackle.getMethod("rod");
        tackleOnLine = tackle.getMethod("onLine");

        catchTackle = catchCls.getDeclaredField("tackle");
        catchTackle.setAccessible(true);
        catchFromLava = catchCls.getDeclaredField("fromLava");
        catchFromLava.setAccessible(true);
        catchFromAir = catchCls.getDeclaredField("fromAir");
        catchFromAir.setAccessible(true);

        rodTackleSlots = rodTackle.getMethod("slots", ItemStack.class);
        rodTackleHookStack = rodTackle.getMethod("hookStack", ItemStack.class);
        tideTackleTempShift = tideTackle.getMethod("temperatureShift", Item.class);
        tideBridgeContext = tideBridge.getDeclaredMethod("context",
                ServerLevel.class, Vec3.class, ItemStack.class, int.class, RandomSource.class, float.class, String.class);
        tideBridgeContext.setAccessible(true);
        probed = true;
    }

    /** Lazily ensures {@link #anglerLinkFishing} is ready even when Tide is absent. */
    private static boolean ensureFishingLink() {
        if (anglerLinkFishing != null) return true;
        if (!HandsOnFishingPresence.isVerified()) return false;
        try {
            Class<?> anglerLink = Class.forName("com.pockyl.handson_fishing.tackle.AnglerLink", false,
                    HandsOnTideBridge.class.getClassLoader());
            anglerLinkOf = anglerLink.getMethod("of", Player.class);
            anglerLinkFishing = anglerLink.getMethod("fishing", Player.class);
            return true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            return false;
        }
    }

    /** True iff the player currently has an active Hands-On Fishing line cast. */
    public static boolean isActivelyFishing(@Nullable Player player) {
        if (player == null || !ensureFishingLink()) return false;
        try {
            return Boolean.TRUE.equals(anglerLinkFishing.invoke(null, player));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    /**
     * Server-authoritative cast gate called from {@code MixHandsOnCastGate}
     * ({@code ProjectMmo.allows}). Blocks rod casting (both Right-Click and VR/hand-swing casts)
     * whenever the player does not meet the Runic Skills lock on the rod, while leaving
     * Sneak+Right-Click {@code RodStation} tackle assembly completely unblocked.
     */
    public static boolean allowsCast(@Nullable Player player, @Nullable ItemStack rod) {
        if (player == null || rod == null || rod.isEmpty() || player.isCreative() || player instanceof FakePlayer) {
            return true;
        }
        SkillCapability cap = SkillCapability.get(player);
        return cap == null || cap.canUseItem(player, rod, LockAction.USE);
    }

    private static boolean trackingAvailable() {
        return probed && (TidePowers.availability().available()
                || TideKeeperOfTheBanks.availability().available()
                || TideBaitkeeper.available()
                || TideManyWaters.available()
                || TideEmberAndStar.availability().available()
                || TideJournal.availability(true, false).available());
    }

    /** Called at {@code TackleEntity.cast} RETURN. Consumes cast-prep charges and opens a ledger cast. */
    public static void onCast(@Nullable Player player, @Nullable ItemStack rod, @Nullable Entity tackle) {
        if (!probed || !(player instanceof ServerPlayer server) || player instanceof FakePlayer
                || tackle == null || rod == null || rod.isEmpty()) return;
        SkillCapability cap = SkillCapability.get(player);
        if (cap == null || !cap.canUseItemSilent(player, rod)) return;

        double reduction = TidePowers.preparation(player)
                + TideManyWaters.preparation(player)
                + TideKeeperOfTheBanks.preparation(player)
                + TideEmberAndStar.preparation(player);
        if (TidePreparation.available() && RegistryPerks.TIDE_MEASURED_CAST.get().isEnabled(player)) {
            reduction += HandlerCommonConfig.HANDLER.instance().tideMeasuredCastPercent / 100.0;
        }
        if (reduction > 0) {
            CAST_PREPARATION.put(tackle, reduction);
        }

        if (trackingAvailable()) {
            TidePowers.cast(server);
            TideKeeperOfTheBanks.cast(server);
            TideEmberAndStar.cast(server, tackle);
            TideJournal.cast(server, tackle);
            TideManyWaters.clearCharge(server);

            ResourceLocation rodId = ForgeRegistries.ITEMS.getKey(rod.getItem());
            if (rodId != null) {
                boolean offHand = player.getOffhandItem() == rod;
                long now = server.serverLevel().getGameTime();
                var cast = new TideCatchLedger.Cast(player.getUUID(), tackle.getUUID(), GENERATION.incrementAndGet(),
                        server.level().dimension().location().toString(), rodId.toString(),
                        offHand, "pending", "handson_landing", IntegrationRuntime.configurationRevision(), now, now + 24000);
                if (LEDGER.begin(cast)) {
                    LIVE.put(player.getUUID(), new Live(cast, rod));
                }
            }
        }
    }

    /** Called from {@code MixHandsOnCatch} on {@code Catch.fullWait()}. */
    public static int adjustWait(int nativeWait, Object catchObj) {
        if (!probed || catchObj == null || nativeWait <= 6) return nativeWait;
        try {
            Entity tackle = (Entity) catchTackle.get(catchObj);
            if (tackle == null || tackle.level().isClientSide()) return nativeWait;
            Double cached = CAST_PREPARATION.get(tackle);
            double reduction = cached != null ? cached : passivePreparation(tackle);
            return reduction > 0 ? adjustedWaitTicks(nativeWait, reduction) : nativeWait;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return nativeWait;
        }
    }

    private static double passivePreparation(Entity tackle) throws ReflectiveOperationException {
        Player angler = (Player) tackleAngler.invoke(tackle);
        if (!(angler instanceof ServerPlayer) || angler instanceof FakePlayer || !angler.isAlive()) return 0;
        ItemStack rod = (ItemStack) tackleRod.invoke(tackle);
        SkillCapability cap = SkillCapability.get(angler);
        if (rod == null || rod.isEmpty() || cap == null || !cap.canUseItemSilent(angler, rod)) return 0;
        if (TidePreparation.available() && RegistryPerks.TIDE_MEASURED_CAST.get().isEnabled(angler)) {
            return HandlerCommonConfig.HANDLER.instance().tideMeasuredCastPercent / 100.0;
        }
        return 0;
    }

    /** Called from {@code MixHandsOnCatch} wrapping {@code FishFight.escaping(FFZ)}. */
    public static float fightEscapeMultiplier(Object catchObj) {
        if (!probed || catchObj == null) return 1.0f;
        try {
            Entity tackle = (Entity) catchTackle.get(catchObj);
            if (tackle == null || tackle.level().isClientSide()) return 1.0f;
            Player angler = (Player) tackleAngler.invoke(tackle);
            if (!(angler instanceof ServerPlayer server) || angler instanceof FakePlayer || !angler.isAlive()) return 1.0f;
            ItemStack rod = (ItemStack) tackleRod.invoke(tackle);
            SkillCapability cap = SkillCapability.get(server);
            if (rod == null || rod.isEmpty() || cap == null || !cap.canUseItemSilent(server, rod)) return 1.0f;

            double extra = TideEmberAndStar.window(server, tackle);
            if (TideNormalWindow.availability(false).available() && RegistryPerks.TIDE_SURE_LINE.get().isEnabled(server)) {
                extra += HandlerCommonConfig.HANDLER.instance().tideSureLineHundredths / 100.0;
            }
            return extra > 0 ? (float) fightEscapeScale(extra) : 1.0f;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 1.0f;
        }
    }

    /** Called from {@code MixHandsOnCatchRoll} wrapping {@code CatchRoll.roll(TackleEntity, Pools)}. */
    public static TideJournal.Scope rollScope(@Nullable Entity tackle) {
        if (!probed || tackle == null || tackle.level().isClientSide()) {
            return () -> {};
        }
        try {
            Player angler = (Player) tackleAngler.invoke(tackle);
            if (!(angler instanceof ServerPlayer server) || angler instanceof FakePlayer) {
                return () -> {};
            }
            return TideJournal.rollForEntity(server, tackle);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return () -> {};
        }
    }

    private static final class LandingScope {
        final Entity tackle;
        final Player player;
        final Live live;
        final LandingScope previous;
        final Set<String> species = new TreeSet<>();
        final TideHabitat.Family habitat;
        final String medium;
        boolean eligible;
        boolean baitAttempted;

        LandingScope(Entity tackle, Player player, @Nullable Live live, @Nullable LandingScope previous,
                     TideHabitat.Family habitat, String medium, boolean eligible) {
            this.tackle = tackle;
            this.player = player;
            this.live = live;
            this.previous = previous;
            this.habitat = habitat;
            this.medium = medium;
            this.eligible = eligible;
        }
    }

    /** Called at {@code Landing.land} HEAD. */
    public static void beginLanding(@Nullable Entity tackle, @Nullable Player player) {
        LandingScope previous = LANDING.get();
        if (!probed || tackle == null || !(player instanceof ServerPlayer server) || player instanceof FakePlayer) {
            LANDING.set(new LandingScope(tackle, player, null, previous, TideHabitat.Family.OTHER, "tide:water", false));
            return;
        }
        Live live = LIVE.get(player.getUUID());
        boolean eligible = false;
        TideHabitat.Family habitat = TideHabitat.Family.OTHER;
        String medium = "tide:water";
        try {
            ItemStack rod = (ItemStack) tackleRod.invoke(tackle);
            SkillCapability cap = SkillCapability.get(server);
            eligible = previous == null && trackingAvailable() && live != null
                    && live.cast.hook().equals(tackle.getUUID())
                    && server.isAlive()
                    && rod != null && !rod.isEmpty()
                    && cap != null && cap.canUseItemSilent(server, rod);
            if (eligible) {
                habitat = TideHabitat.family(tackle.level().getBiome(tackle.blockPosition()));
                Object onLine = tackleOnLine.invoke(tackle);
                if (onLine != null) {
                    boolean lava = catchFromLava.getBoolean(onLine);
                    boolean air = catchFromAir.getBoolean(onLine);
                    medium = resolveMedium(lava, air);
                }
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            eligible = false;
        }
        LANDING.set(new LandingScope(tackle, player, live, previous, habitat, medium, eligible));
    }

    /** Called after {@code compat.Tide.landed(ServerPlayer, ItemStack)} inside {@code Landing.land}. */
    public static void observeLandedFish(@Nullable ServerPlayer player, @Nullable ItemStack stack) {
        LandingScope scope = LANDING.get();
        if (scope == null || !scope.eligible || scope.player != player || stack == null || stack.isEmpty()) return;
        try {
            String species = TideNativeAccess.species(stack);
            if (species != null && scope.species.size() < 32) {
                scope.species.add(species);
            }
        } catch (RuntimeException ignored) {
        }
    }

    /**
     * Called wrapping {@code Landing.useBait} inside {@code Landing.land}. Preserves bait at most
     * once per landed Tide fish catch, sharing the 25% cap between {@code tide_baitkeeper} and
     * {@code tide_keeper_of_the_banks}.
     */
    public static boolean shouldPreserveBait(@Nullable Player player, @Nullable ItemStack rod) {
        LandingScope scope = LANDING.get();
        if (scope == null || scope.previous != null || !scope.eligible || scope.baitAttempted
                || scope.species.isEmpty() || scope.player != player || !(player instanceof ServerPlayer server)
                || !server.isAlive() || rod == null || rod.isEmpty()) {
            return false;
        }
        ItemStack bait = readBaitSlot(rod);
        if (bait.isEmpty()) return false;
        SkillCapability cap = SkillCapability.get(server);
        if (cap == null || !cap.canUseItemSilent(server, rod)) return false;

        double chance = (TideBaitkeeper.available() && RegistryPerks.TIDE_BAITKEEPER.get().isEnabled(server))
                ? TideBaitkeeper.chance() : 0.0;
        double keeper = TideKeeperOfTheBanks.baitChance(server);
        if (chance <= 0 && keeper <= 0) return false;
        scope.baitAttempted = true;
        chance += TideKeeperOfTheBanks.spendBait(server);
        return server.getRandom().nextDouble() < Math.min(0.25, chance);
    }

    private static ItemStack readBaitSlot(ItemStack rod) {
        try {
            Object slots = rodTackleSlots.invoke(null, rod);
            if (slots instanceof ItemStackHandler handler && handler.getSlots() > 1) {
                return handler.getStackInSlot(1);
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
        return ItemStack.EMPTY;
    }

    /** Called at {@code Landing.land} RETURN. Commits the catch once and pops the ThreadLocal scope. */
    public static void completeLanding(@Nullable Entity tackle, @Nullable Player player) {
        LandingScope scope = LANDING.get();
        if (scope == null) return;
        if (scope.previous == null) LANDING.remove();
        else LANDING.set(scope.previous);

        if (scope.live == null || scope.previous != null || tackle == null
                || !scope.live.cast.hook().equals(tackle.getUUID())
                || !(player instanceof ServerPlayer server)) {
            return;
        }
        if (scope.species.isEmpty()) {
            return;
        }
        var result = LEDGER.commit(server.getUUID(), tackle.getUUID(), scope.live.cast.generation(),
                server.level().dimension().location().toString(), server.level().getGameTime(),
                scope.eligible && trackingAvailable() && server.isAlive() && !scope.species.isEmpty(),
                TideCatchLedger.Outcome.FISH, scope.species.iterator().next(), false);
        LIVE.remove(server.getUUID(), scope.live);
        CAST_PREPARATION.remove(tackle);
        if (result.isEmpty()) return;

        Set<String> species = Set.copyOf(scope.species);
        TidePowers.caught(server);
        TideManyWaters.caught(server, scope.habitat);
        TideKeeperOfTheBanks.caught(server, species, scope.habitat);
        TideEmberAndStar.caught(server, scope.medium);
        TideJournal.caught(server, species);
    }

    /**
     * Constructs a live Tide {@code FishingContext} from the player's active Hands-On Fishing
     * {@code TackleEntity} so {@code tide_read_the_water}, {@code tide_field_naturalist}, and
     * {@code tide_anglers_almanac} evaluate current habitat conditions live while fishing.
     */
    @Nullable
    public static Object liveContext(ServerPlayer player) {
        if (!probed || player == null || player instanceof FakePlayer) return null;
        try {
            Entity tackle = (Entity) anglerLinkOf.invoke(null, player);
            if (tackle == null || tackle.isRemoved() || tackle.level() != player.serverLevel()) return null;
            ItemStack rod = (ItemStack) tackleRod.invoke(tackle);
            if (rod == null) rod = ItemStack.EMPTY;
            String mediumName = "water";
            Object onLine = tackleOnLine.invoke(tackle);
            if (onLine != null) {
                if (catchFromLava.getBoolean(onLine)) mediumName = "lava";
                else if (catchFromAir.getBoolean(onLine)) mediumName = "void";
            }
            int luck = (int) Math.floor(player.getAttributeValue(Attributes.LUCK))
                    + EnchantmentHelper.getFishingLuckBonus(rod);
            ItemStack hookStack = (ItemStack) rodTackleHookStack.invoke(null, rod);
            float tempShift = hookStack != null && !hookStack.isEmpty()
                    ? ((Number) tideTackleTempShift.invoke(null, hookStack.getItem())).floatValue() : 0.0f;
            return tideBridgeContext.invoke(null, player.serverLevel(), tackle.position(), rod, luck,
                    player.getRandom(), tempShift, mediumName);
        } catch (ReflectiveOperationException | RuntimeException e) {
            RunicSkills.getLOGGER().debug("Hands-On Fishing live journal context unavailable", e);
            return null;
        }
    }

    private static void clear(UUID actor) {
        LIVE.remove(actor);
        LEDGER.clear(actor);
    }

    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent event) { clear(event.getEntity().getUUID()); }
    @SubscribeEvent public void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { clear(event.getEntity().getUUID()); }
    @SubscribeEvent public void death(LivingDeathEvent event) { if (event.getEntity() instanceof Player) clear(event.getEntity().getUUID()); }
    @SubscribeEvent public void leave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide || !probed) return;
        Entity entity = event.getEntity();
        CAST_PREPARATION.remove(entity);
        LandingScope scope = LANDING.get();
        if (scope != null && scope.tackle == entity) return;
        for (Live live : List.copyOf(LIVE.values())) {
            if (live.cast.hook().equals(entity.getUUID())) {
                clear(live.cast.actor());
                break;
            }
        }
    }
    @SubscribeEvent public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.getServer().getTickCount() % 20 != 0 || LIVE.isEmpty()) return;
        long now = event.getServer().overworld().getGameTime();
        for (Live live : List.copyOf(LIVE.values())) {
            if (now < live.cast.started() || now >= live.cast.expires()) clear(live.cast.actor());
        }
    }
    @SubscribeEvent public void stopped(ServerStoppedEvent event) {
        LIVE.clear();
        LEDGER.clear();
        CAST_PREPARATION.clear();
        LANDING.remove();
    }
}

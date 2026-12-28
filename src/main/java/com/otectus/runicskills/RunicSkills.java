package com.otectus.runicskills;

import com.mojang.logging.LogUtils;
import com.otectus.runicskills.common.progression.ProgressionHooks;
import com.otectus.runicskills.config.Configuration;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.*;
import com.otectus.runicskills.network.ServerNetworking;
import com.otectus.runicskills.registry.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.moddiscovery.ModInfo;
import net.minecraftforge.forgespi.language.IModInfo;
import org.apache.commons.lang3.tuple.MutablePair;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URL;
import java.net.URLConnection;
import java.util.concurrent.CompletableFuture;
import java.util.Objects;
import java.util.Optional;

@Mod(RunicSkills.MOD_ID)
public class RunicSkills {
    public static final String MOD_ID = "runicskills";
    public static final String MOD_NAME = "Runic Skills";

    private static final Logger LOGGER = LogUtils.getLogger();

    public static Logger getLOGGER() {
        return LOGGER;
    }

    /**
     * The newer version Forge's update checker found, or {@code null} if there is none yet.
     *
     * <p>Asked at the moment it is needed rather than cached in a field. The old checker kept a
     * mutable pair written on an async thread and read on the login thread with no publication
     * boundary at all — a reader could see a new version string next to a stale flag. Forge already
     * holds the result and publishes it safely, so the honest fix is to have no second copy
     * (RS10-018).
     */
    public static String availableUpdate() {
        return ModList.get().getModContainerById(MOD_ID)
                .map(container -> net.minecraftforge.fml.VersionChecker.getResult(container.getModInfo()))
                .filter(result -> result.status() == net.minecraftforge.fml.VersionChecker.Status.OUTDATED
                        || result.status() == net.minecraftforge.fml.VersionChecker.Status.BETA_OUTDATED)
                .map(result -> result.target() == null ? null : result.target().toString())
                .orElse(null);
    }

    // Required for the titles prefix
    public static MinecraftServer server;

    public RunicSkills() {
        IEventBus eventBus = FMLJavaModLoadingContext.get().getModEventBus();
        eventBus.addListener(this::attributeSetup);
        eventBus.addListener(this::commonSetup);

        Configuration.Init();

        RegistryItems.load(eventBus);
        RegistrySkills.load(eventBus);
        RegistryPassives.load(eventBus);
        RegistryPerks.load(eventBus);
        RegistryPowers.load(eventBus);
        com.otectus.runicskills.integration.common.IntegrationSlow.EFFECTS.register(eventBus);
        RegistryAttributes.load(eventBus);
        RegistrySounds.load(eventBus);
        RegistryArguments.load(eventBus);
        RegistryTitles.load(eventBus);
        RegistryLootModifiers.load(eventBus);

        MinecraftForge.EVENT_BUS.register(new RegistryCommonEvents());
        MinecraftForge.EVENT_BUS.register(new com.otectus.runicskills.registry.events.StandaloneFallbackHandler());
        // The Powers system is split in two. The vanilla half touches no optional-mod types and is
        // always registered: without it, a pack running no magic mod had every cross-cutting Power
        // selectable and inert, and no handler at all to release per-player Power runtime state on
        // logout (RS10-006). The Iron's Spells half imports that mod's event types at class-load
        // time, so it stays gated on its presence to avoid NoClassDefFoundError.
        MinecraftForge.EVENT_BUS.register(new com.otectus.runicskills.registry.events.VanillaPowerEventDispatcher());
        MinecraftForge.EVENT_BUS.register(new com.otectus.runicskills.registry.events.ChannelPowerHandler());
        MinecraftForge.EVENT_BUS.register(new com.otectus.runicskills.registry.events.SummonPowerHandler());
        MinecraftForge.EVENT_BUS.register(new com.otectus.runicskills.registry.events.WeaponCasterPowerHandler());
        MinecraftForge.EVENT_BUS.register(new com.otectus.runicskills.registry.events.UtilityPowerHandler());
        if (IronsSpellbooksIntegration.isModLoaded()) {
            registerIntegration("irons_spellbooks", com.otectus.runicskills.registry.events.IronsSpellbooksPowerEventDispatcher::new);
            registerIntegration("irons_spellbooks", com.otectus.runicskills.registry.events.IronsSpellbooksSchoolPowerDispatcher::new);
        }

        // Integrations that import external mod APIs — loaded via Class.forName so the
        // integration class is never in RunicSkills' constant pool, preventing
        // NoClassDefFoundError when the dependency mod is absent.
        //
        // Registered on MOD PRESENCE ALONE. The enable<Mod>Integration toggles used to be read
        // here, once, at mod construction — which meant reloading one from true to false left the
        // subscriber registered and firing, and reloading false to true could not register a
        // subscriber that had been skipped. Every integration's toggle was therefore
        // restart-only while being documented and synced as live (RS10-011). Each adapter now
        // asks its own isActive() at every entry point, so both directions take effect
        // immediately, and the attribute-owning ones actively remove their modifiers when
        // switched off rather than freezing them in place.
        //
        // Perks belonging to a disabled integration stay registered, so save data is stable
        // across toggle flips; their effects are simply inert.
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();

        tryLoadIntegration("curios",           "com.otectus.runicskills.handler.HandlerCurios");
        tryLoadIntegration("tacz",             "com.otectus.runicskills.integration.TacZIntegration");
        tryLoadIntegration("cgm",              "com.otectus.runicskills.integration.CrayfishGunModIntegration");
        tryLoadIntegration("scguns",           "com.otectus.runicskills.integration.ScorchedGuns2Integration");
        tryLoadIntegration("irons_spellbooks", "com.otectus.runicskills.integration.IronsSpellbooksIntegration");
        tryLoadIntegration("ars_nouveau",      "com.otectus.runicskills.integration.ArsNouveauIntegration");
        tryLoadIntegration("apotheosis",       "com.otectus.runicskills.integration.ApotheosisIntegration");
        // The attributeslib-typed perks load as their own class so an AttributesLib version
        // mismatch (NoClassDefFoundError during class init) degrades only these ten attribute
        // perks instead of also killing affix-rarity and gem gating above.
        if (ApothicAttributesIntegration.isModLoaded())
            tryLoadIntegration("attributeslib", "com.otectus.runicskills.integration.ApothicAttributesPerksIntegration");
        // FTB Quests is the one genuine exception: its task types must be registered into FTB's
        // own registry during startup and there is no removal API, so this toggle is classified
        // RESTART_REQUIRED and reported as such by /skillsreload rather than pretending to be live.
        if (cfg.enableFTBQuestsIntegration)
            tryLoadIntegration("ftbquests",        "com.otectus.runicskills.integration.quests.FTBQuestsIntegration");
        // Integration classes with live @SubscribeEvent landing sites for mod-gated Strength-tree
        // perks (NICHIRIN_BLADE for Nichirin; CLEAVE / TITANS_GRIP / SAMURAIS_EDGE for Samurai).
        // Harmonized dragon perks (Ice and Fire + Saint's Dragons) are owned by DragonCompat.
        tryLoadIntegration("nichirin_dynasty", "com.otectus.runicskills.integration.NichirinDynastyIntegration");
        tryLoadIntegration("samurai_dynasty",  "com.otectus.runicskills.integration.SamuraiDynastyIntegration");
        // Heritage Builder's only landing site: installs the HeritageBuilderHook predicate the
        // PathingStuckHandler mixin calls, and subscribes the explosion handler. Reflective load
        // keeps every MineColonies type out of the main constant pool.
        tryLoadIntegration("minecolonies",     "com.otectus.runicskills.integration.MineColoniesIntegration");
        // Tinker's Construct. Loaded by name for the usual reason, and for one more: the bootstrap
        // has to subscribe ITSELF to the MOD bus, because tryLoadIntegration registers on the FORGE
        // bus and modifier registration is a MOD-bus event. See TConstructBootstrap.
        tryLoadIntegration("tconstruct",       "com.otectus.runicskills.integration.tconstruct.TConstructBootstrap");
        // Apprentice's Codex. The gates are published by the always-loaded lock registry; this
        // bootstrap exists so the jp.aquafactory types the automation policy needs are resolved on
        // installations that have the mod and nowhere else.
        tryLoadIntegration("apprenticecodex",  "com.otectus.runicskills.integration.apprenticecodex.CodexBootstrap");
        // The Immersive series (2.3.0). One bootstrap per mod, each reached by name so a Tanning-only
        // install never resolves a Smithing type; each probes the seams it needs by class name and
        // publishes an ImmersiveCompatibilityStatus row. The station and tool gates are common code
        // in LockProviderRegistry; these register the event bridges, the sister-API gates and the
        // assist sources, and subscribe themselves to the MOD bus where they need common setup.
        tryLoadIntegration("immersive_smithing",   "com.otectus.runicskills.integration.immersive.smithing.SmithingBootstrap");
        tryLoadIntegration("immersive_tanning",    "com.otectus.runicskills.integration.immersive.tanning.TanningBootstrap");
        tryLoadIntegration("immersive_jewelry",    "com.otectus.runicskills.integration.immersive.jewelry.JewelryBootstrap");
        tryLoadIntegration("immersive_enchanting", "com.otectus.runicskills.integration.immersive.enchanting.EnchantingBootstrap");
        tryLoadIntegration("immersive_apotheosis", "com.otectus.runicskills.integration.immersive.apotheosis.ApotheosisPerformanceBootstrap");
        if (cfg.immersiveCompatibilityDiagnostics && com.otectus.runicskills.integration.ImmersivePresence.isAnyLoaded()) {
            for (String line : com.otectus.runicskills.integration.immersive.ImmersiveCompatibilityStatus.describe()) {
                LOGGER.info("[Runic Skills] Immersive: {}", line);
            }
        }
        if (ParCoolPresence.isSupported()) {
            tryLoadIntegration(ParCoolPresence.MOD_ID, "com.otectus.runicskills.integration.parcool.ParCoolBootstrap");
        } else if (ParCoolPresence.isModLoaded()) {
            ParCoolCompatibilityStatus.publish(
                    ParCoolCompatibilityStatus.State.UNSUPPORTED_VERSION,
                    ParCoolPresence.verificationDetail());
        }
        if (cfg.parcoolCompatibilityDiagnostics && ParCoolPresence.isModLoaded()) {
            LOGGER.info("[Runic Skills] ParCool: {}", ParCoolCompatibilityStatus.describe());
        }
        if (EpicFightPresence.isSupported()) {
            tryLoadIntegration(EpicFightPresence.MOD_ID,
                    "com.otectus.runicskills.integration.epicfight.EpicFightBootstrap");
        }
        if (cfg.epicFightCompatibilityDiagnostics && EpicFightPresence.isModLoaded()) {
            LOGGER.info("[Runic Skills] Epic Fight: {}", EpicFightCompatibilityStatus.describe());
        }
        // Installs the ProgressionHooks vetoes that post RunicSkillsEvents.skillLevelUp. Reflective
        // for the usual reason, and because a KubeJS whose event API moved must degrade to "scripts
        // do not gate progression" rather than to "the mod does not load".
        // MCA: Reputation. Installs the ReputationFacade provider the StandingTier title condition
        // reads and subscribes the tier-reward handler. Reflective for the usual reason: it is the
        // only class naming dev.otectus.mcareputation types.
        tryLoadIntegration("mcareputation",    "com.otectus.runicskills.integration.McaReputationIntegration");
        tryLoadIntegration("kubejs",           "com.otectus.runicskills.kubejs.KubeJSEventBridge");
        // tryLoadIntegration's own catch logs a WARN naming the class; this says what it means for
        // the pack, at ERROR, because a pack whose gates are silently inactive is the defect
        // issue #1 reported. It also covers the case where the class loaded but did not install.
        if (KubeJSIntegration.isModLoaded() && !ProgressionHooks.kubejsBridgeInstalled) {
            LOGGER.error("KubeJS is installed but the Runic Skills server event bridge could not "
                    + "initialize. Server-side progression scripts will not run.");
        }

        // Integrations that use only Forge/MC APIs — safe for direct instantiation. Same rule as
        // above: presence decides registration, the toggle decides behaviour, checked live.
        if (SpartanIntegration.isAnyLoaded())
            registerIntegration("spartanweaponry", SpartanIntegration::new);

        // Titan's Grip's weapon test. Two mods can call a stack two-handed and they decide it from
        // unrelated data, so each contributes a source and common code asks TwoHandedWielding
        // rather than either of them. Reflective for the usual reason: these two classes are the
        // only ones that name net.bettercombat and com.oblivioussp, and neither may be resolved on
        // an installation without the mod that declares it.
        com.otectus.runicskills.common.combat.TwoHandedWielding.installSource(
                BetterCombatPresence.MOD_ID,
                "com.otectus.runicskills.integration.bettercombat.BetterCombatTwoHanded");
        if (EpicFightPresence.isSupported()) {
            com.otectus.runicskills.common.combat.TwoHandedWielding.installSource(
                    EpicFightPresence.MOD_ID,
                    "com.otectus.runicskills.integration.epicfight.EpicFightTwoHanded");
        }
        com.otectus.runicskills.common.combat.TwoHandedWielding.installSource(
                "spartanweaponry",
                "com.otectus.runicskills.integration.spartanweaponry.SpartanTwoHanded");
        if (IceAndFireIntegration.isModLoaded())
            registerIntegration("iceandfire", IceAndFireIntegration::new);
        if (CataclysmIntegration.isModLoaded())
            registerIntegration("cataclysm", CataclysmIntegration::new);
        if (MowziesMobsIntegration.isModLoaded())
            registerIntegration("mowziesmobs", MowziesMobsIntegration::new);
        // Culinary layer (since 1.6.0): Farmer's Delight + addons + Let's Do series, detected by
        // registry namespace + FoodProperties. Replaces the farmersdelight-only FarmersDelightIntegration.
        if (CulinaryIntegration.isAnyLoaded())
            registerIntegration("culinary", CulinaryIntegration::new);
        if (StarcatcherIntegration.isModLoaded())
            registerIntegration("starcatcher", StarcatcherIntegration::new);
        if (OvergearedIntegration.isModLoaded())
            registerIntegration("overgeared", OvergearedIntegration::new);
        if (LocksIntegration.isModLoaded())
            registerIntegration("locks", LocksIntegration::new);
        if (SiegeMachinesIntegration.isModLoaded())
            registerIntegration("siegemachines", SiegeMachinesIntegration::new);

        ServerNetworking.init();

        // The update check is Forge's now (RS10-018). `updateJSONURL` in mods.toml points at a
        // version manifest Forge fetches, parses with real version ranges, and reports in the mods
        // list. What used to be here fetched a bare VERSION file from `otectus/runicskills` — a
        // repository that does not exist, so it silently failed for every user who ever ran it —
        // and compared with `!equals`, so had it worked it would have told anyone on a newer
        // development build that an "update" was available. `checkForUpdates` now governs only
        // whether operators are told in chat; see PlayerLifecycleHandler.
    }

    /** Starts an integration class that names another mod's types, so it is only ever reached by name. */
    private static void tryLoadIntegration(String modId, String className) {
        if (!ModList.get().isLoaded(modId)) return;
        startIntegration(modId, className, () -> Class.forName(className).getDeclaredConstructor().newInstance());
    }

    /** Starts an integration class that this class may name, because it uses Forge and Minecraft types only. */
    private static void registerIntegration(String id, java.util.function.Supplier<Object> handler) {
        startIntegration(id, id, handler::get);
    }

    /**
     * One integration that cannot start must cost its own features and nothing else. Everything that
     * depends on it is unavailable from here on, because {@code Availability} reads the record made here.
     *
     * <p>{@code LinkageError} rather than {@code NoClassDefFoundError}: a mod that changed a method or
     * a superclass shows up as {@code NoSuchMethodError} or {@code IncompatibleClassChangeError}, and
     * those used to stop the game from loading.
     */
    private static void startIntegration(String id, String what, java.util.concurrent.Callable<Object> start) {
        try {
            MinecraftForge.EVENT_BUS.register(start.call());
            LOGGER.debug("Loaded integration {} for mod {}", what, id);
        } catch (Exception | LinkageError e) {
            com.otectus.runicskills.registry.availability.IntegrationHealth.failed(id, e.toString());
            // Pass the throwable (not e.getMessage()) so the stack trace is logged — NoClassDefFoundError
            // and NPE often have a null message, which otherwise produced "Failed to load integration …: null".
            // This path only runs when the mod is installed, so a failure here is a real problem.
            LOGGER.warn("Failed to load integration {} for mod {}. Its perks and Powers are unavailable.", what, id, e);
        }
    }

    /**
     * Work that has to happen once, on the main thread, before a world loads.
     *
     * <p>The advancement criteria (§14.5) are registered here rather than from a deferred register
     * because {@code CriteriaTriggers} is not a Forge registry: it is a plain map vanilla fills from
     * its own static initialiser, so the write is enqueued onto the main thread and is complete
     * before the first advancement file is parsed.
     */
    private void commonSetup(net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            com.otectus.runicskills.common.inventory.PlayerStackPolicy.snapshotBaselineMaxStackSizes();
            com.otectus.runicskills.integration.common.IntegrationRuntime.inspectArtifacts();
            com.otectus.runicskills.integration.tide.TideHookVerification.probe();
            com.otectus.runicskills.integration.simplyswords.SwordsInspection.probe();
            com.otectus.runicskills.integration.simplyswords.SwordsHookVerification.probe();
            com.otectus.runicskills.common.durability.WearAvoidance.addSinglePointContributor(com.otectus.runicskills.integration.simplyswords.SwordsWear::contribution);
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new com.otectus.runicskills.integration.tide.TideCatchBridge());
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new com.otectus.runicskills.integration.tide.HandsOnTideBridge());
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new com.otectus.runicskills.integration.tide.TidePowers());
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new com.otectus.runicskills.integration.DragonCompat());
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new com.otectus.runicskills.integration.tom.TomAquaAttunement());
            for (var module : com.otectus.runicskills.integration.common.IntegrationModule.values()) {
                if (module != com.otectus.runicskills.integration.common.IntegrationModule.TOM)
                    com.otectus.runicskills.common.equipment.EquipmentProfileService.register(
                            new com.otectus.runicskills.integration.common.IntegrationEquipmentAdapter(module));
            }
        });
        event.enqueueWork(
                com.otectus.runicskills.common.advancements.RunicCriteriaTriggers::register);
    }

    private void attributeSetup(EntityAttributeModificationEvent event) {
        for (EntityType<? extends LivingEntity> type : event.getTypes()) {
            // Always register non-overlapping custom attributes
            event.add(type, RegistryAttributes.MAGIC_RESIST.get());
            event.add(type, RegistryAttributes.BENEFICIAL_EFFECT.get());
            event.add(type, RegistryAttributes.ENCHANTING_POWER.get());
            event.add(type, RegistryAttributes.XP_BONUS.get());
            event.add(type, RegistryAttributes.REPAIR_EFFICIENCY.get());
            event.add(type, RegistryAttributes.CRAFTING_LUCK.get());

            // Delegation can change on /skillsreload. Keep the owned attributes available at
            // their neutral defaults; only modifiers and effect consumers choose a provider.
            event.add(type, RegistryAttributes.CRITICAL_DAMAGE.get());
            event.add(type, RegistryAttributes.BREAK_SPEED.get());
            event.add(type, RegistryAttributes.PROJECTILE_DAMAGE.get());
        }
    }

}

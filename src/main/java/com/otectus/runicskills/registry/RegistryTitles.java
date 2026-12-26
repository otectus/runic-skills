package com.otectus.runicskills.registry;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.common.util.LogOnce;
import com.otectus.runicskills.config.models.TitleModel;
import com.otectus.runicskills.handler.HandlerConditions;
import com.otectus.runicskills.handler.HandlerTitlesConfig;
import com.otectus.runicskills.registry.title.Title;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.RegistryBuilder;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import com.otectus.runicskills.registry.availability.Availability;
import com.otectus.runicskills.registry.availability.FeatureAvailability;
import net.neoforged.fml.ModList;

public class RegistryTitles {
    public static final ResourceKey<Registry<Title>> TITLES_KEY = ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, "titles"));
    public static final DeferredRegister<Title> TITLES = DeferredRegister.create(TITLES_KEY, RunicSkills.MOD_ID);
    // disableSync(): contents are config-derived and must not join the login handshake.
    // See RegistryPerks for the full rationale (RS-015).
    public static final Registry<Title> TITLES_REGISTRY = TITLES.makeRegistry(builder -> builder.sync(false));

    public static final DeferredHolder<Title, Title> TITLELESS = TITLES.register("titleless", () -> register("titleless", true));
    /** Derived from op status, so it is revocable — de-opping takes it back (RS-056). */
    public static final DeferredHolder<Title, Title> ADMIN = TITLES.register("administrator", () -> register("administrator", false, true));

    public static void load(IEventBus eventBus) {
        mergeDefaultsIntoConfig();

        // Defensive dedup: in 1.3.3 we saw "Duplicate registration rookie" at boot even though
        // the on-disk titles.json5 has rookie exactly once and the compiled `List.of(...)` default
        // has it exactly once. Root cause is a YACL 3.5.0→3.6.6 interaction we couldn't fully
        // unwind via static analysis (bytecode + javap evidence shows YACL's `loadSafely` does a
        // plain reflective field-replacement). The dedup is correct regardless: second occurrences
        // of any TitleId log a one-line warning and skip the DeferredRegister.register call.
        //
        // 1.3.5: after registration, the deduped list also REPLACES the runtime
        // `titleList` field so every downstream consumer (serverPlayerTitles, future
        // iterators) sees only the registered entries. Without this, the skipped
        // duplicate TitleModel lingered in titleList with `_title == null`, causing
        // an NPE in serverPlayerTitles during player join (the 1.3.4 world-join crash).
        Set<String> seenTitleIds = new HashSet<>(Set.of("administrator", "titleless"));
        List<TitleModel> uniqueTitles = new ArrayList<>();
        HandlerTitlesConfig.HANDLER.instance().titleList.forEach(title -> {
            if (!isValidConfiguredTitle(title)) {
                RunicSkills.getLOGGER().warn("Skipping null or invalid title id in titleList: {}", title == null ? null : title.TitleId);
                return;
            }
            if (!seenTitleIds.add(title.TitleId)) {
                RunicSkills.getLOGGER().warn(
                        "Duplicate or reserved title id '{}' in titleList; ignoring entry.",
                        title.TitleId);
                return;
            }
            title.registry(TITLES);
            uniqueTitles.add(title);
        });

        // Replace the runtime titleList with the deduped copy so every downstream
        // consumer (serverPlayerTitles, future iterators) sees only registered entries.
        HandlerTitlesConfig.HANDLER.instance().titleList = List.copyOf(uniqueTitles);

        TITLES.register(eventBus);

        // Title conditions
        HandlerConditions.registerDefaults();
    }

    /**
     * 1.5.2 default-merge: ConfigHolder loads an existing titles.json5 as-is with no merge,
     * so titles added to the built-in defaults in a mod update never reach players who
     * already have a config file. Union any built-in default whose TitleId isn't already
     * present, preserving the user's existing entries and their custom tunings. The save()
     * also rewrites a legacy snake_case file in the current Pascal-case format, healing it.
     * Runs at startup ({@link #load}) and again on {@code /skillsreload} ({@link #rebindAfterReload}).
     */
    private static void mergeDefaultsIntoConfig() {
        List<TitleModel> current = HandlerTitlesConfig.HANDLER.instance().titleList;
        Set<String> presentIds = new HashSet<>();
        for (TitleModel t : current) {
            if (t != null && t.TitleId != null) presentIds.add(t.TitleId);
        }
        List<TitleModel> mergedDefaults = new ArrayList<>(current);
        boolean addedDefaults = false;
        for (TitleModel def : new HandlerTitlesConfig().titleList) {
            if (def.TitleId != null && !presentIds.contains(def.TitleId)) {
                mergedDefaults.add(def);
                presentIds.add(def.TitleId);
                addedDefaults = true;
            }
        }
        if (addedDefaults) {
            HandlerTitlesConfig.HANDLER.instance().titleList = mergedDefaults;
            RunicSkills.getLOGGER().info("Merged {} new built-in title(s) into the titles config.",
                    mergedDefaults.size() - current.size());
            HandlerTitlesConfig.HANDLER.save();
        }
    }

    /**
     * Repairs the runtime titleList after {@code /skillsreload}. The reload replaces every
     * {@link TitleModel} with a fresh Gson-built instance whose transient backing {@code Title}
     * is null — previously that meant EVERY title was skipped by the serverPlayerTitles null
     * guard (with a "titleList desync" warning per title per scan) until a full restart. This
     * re-runs the default-merge, re-applies the dedup, and re-binds each model to its
     * already-registered Title from the (startup-frozen) Forge registry. Config entries whose id
     * was never registered — i.e. titles added to the file after startup — are reported as
     * needing a restart; the frozen registry cannot accept them live.
     */
    public static void rebindAfterReload() {
        mergeDefaultsIntoConfig();

        Set<String> seenTitleIds = new HashSet<>(Set.of("administrator", "titleless"));
        List<TitleModel> boundTitles = new ArrayList<>();
        for (TitleModel title : HandlerTitlesConfig.HANDLER.instance().titleList) {
            if (!isValidConfiguredTitle(title)) {
                RunicSkills.getLOGGER().warn("Skipping null or invalid title id in titleList: {}", title == null ? null : title.TitleId);
                continue;
            }
            if (!seenTitleIds.add(title.TitleId)) {
                RunicSkills.getLOGGER().warn("Duplicate or reserved title id '{}' in titleList; ignoring entry.", title.TitleId);
                continue;
            }
            Title registered = TITLES_REGISTRY.get(ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, title.TitleId));
            if (registered == null) {
                RunicSkills.getLOGGER().warn(
                        "Title '{}' is new since startup; the title registry is frozen, so it will only take effect after a restart.",
                        title.TitleId);
                continue;
            }
            title.bind(registered);
            boundTitles.add(title);
        }
        HandlerTitlesConfig.HANDLER.instance().titleList = List.copyOf(boundTitles);
    }

    private static Title register(String name, boolean requirement) {
        return register(name, requirement, false);
    }

    /** Config title IDs are paths in Runic's namespace, never arbitrary registry keys. */
    private static boolean isValidConfiguredTitle(TitleModel title) {
        return title != null && title.TitleId != null && !title.TitleId.isBlank()
                && ResourceLocation.tryBuild(RunicSkills.MOD_ID, title.TitleId) != null;
    }

    private static Title register(String name, boolean requirement, boolean revocable) {
        ResourceLocation key = ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, name);
        return new Title(key, requirement, true, revocable);
    }

    private static volatile List<Title> cachedValues;
    private static volatile Map<String, Title> cachedByName;

    public static List<Title> getCachedValues() {
        if (cachedValues == null) {
            cachedValues = List.copyOf(TITLES_REGISTRY.stream().toList());
        }
        return cachedValues;
    }

    public static Title getTitle(String titleName) {
        if (cachedByName == null) {
            cachedByName = getCachedValues().stream()
                    .collect(Collectors.toUnmodifiableMap(Title::getName, Title::get));
        }
        return cachedByName.get(titleName);
    }

    /**
     * Re-evaluates which titles this player has unlocked.
     *
     * <p>It used to also write the selected title into the player's vanilla {@code CustomName}, on
     * join, on clone, on every passive change and on a 200-tick timer — unconditionally, ignoring
     * the {@code titlesUseCustomName} option that was supposed to govern it. A nickname, chat, team
     * or tab-list mod therefore had its name overwritten every ten seconds, and the option to stop
     * that did nothing (RS10-010).
     *
     * <p>Nothing here touches a player's name any more. The title is displayed as a prefix composed
     * in {@code PlayerEvent.NameFormat}, which is the event that exists for exactly this and which
     * leaves the name itself alone.
     */
    public static void syncTitles(ServerPlayer serverPlayer) {
        serverPlayerTitles(serverPlayer);
    }

    /**
     * Clears a {@code CustomName} this mod set in an earlier version.
     *
     * <p>Removing the code that wrote it does not remove what it already wrote: a player who logged
     * in under 1.9.0 or earlier has their title baked into their save, and it would have stayed
     * there for good.
     *
     * <p>Only a name this mod can <em>prove</em> it owns is cleared — a translatable component whose
     * key is one of this mod's own title keys. A literal name, a styled nickname, another mod's
     * component, or a translatable from anywhere else is left exactly as it is. Guessing here would
     * be a worse bug than the one being fixed.
     *
     * @return true if a name was cleared
     */
    public static boolean clearLegacyTitleCustomName(ServerPlayer serverPlayer) {
        Component customName = serverPlayer.getCustomName();
        if (customName == null) return false;
        if (!(customName.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents translatable)) {
            return false;
        }
        String key = translatable.getKey();
        if (key == null || !key.startsWith("title." + RunicSkills.MOD_ID + ".")) return false;

        serverPlayer.setCustomName(null);
        serverPlayer.refreshDisplayName();
        serverPlayer.refreshTabListName();
        return true;
    }

    public static void serverPlayerTitles(ServerPlayer serverPlayer) {
        if (!serverPlayer.isDeadOrDying())
            { com.otectus.runicskills.common.capability.SkillCapability capability = com.otectus.runicskills.common.capability.SkillCapability.get(serverPlayer); if (capability != null) {
                for (TitleModel titleModel : HandlerTitlesConfig.HANDLER.instance().titleList) {
                    // 1.3.5 defense-in-depth: after the load() dedup + field-replacement,
                    // every TitleModel here SHOULD have non-null _title. Guard anyway —
                    // if anything ever desyncs (e.g. a future code path adds a TitleModel
                    // without going through load()), we log + skip rather than NPE during
                    // player join (which disconnects with "Invalid player data").
                    Title title = titleModel.getTitle();
                    if (title == null) {
                        LogOnce.warnOnce("title-unbound:" + titleModel.TitleId,
                                "TitleModel '{}' has null backing Title in serverPlayerTitles; skipping (titleList desync).",
                                titleModel.TitleId);
                        continue;
                    }
                    FeatureAvailability availability = Availability.of(title);
                    if (!availability.usable()) {
                        reportMisspelledContent(titleModel, availability);
                        continue;
                    }
                    title.setRequirement(serverPlayer, titleModel.CheckRequirements(serverPlayer));
                }
                ADMIN.get().setRequirement(serverPlayer, serverPlayer.hasPermissions(2));
            } }
    }

    /** Content of an absent mod is expected to be missing. Content of an installed one is a typo. */
    private static void reportMisspelledContent(TitleModel model, FeatureAvailability availability) {
        if (availability.reason() != FeatureAvailability.Reason.CONTENT_MISSING || availability.args().isEmpty()) return;
        String missing = availability.args().get(0);
        ResourceLocation id = ResourceLocation.tryParse(missing);
        if (id != null && !ModList.get().isLoaded(id.getNamespace())) return;
        LogOnce.warnOnce("title-content:" + model.TitleId + ":" + missing,
                "Title '{}' cannot be earned, because '{}' does not exist. Check its conditions in the titles config.",
                model.TitleId, missing);
    }
}

package com.otectus.runicskills.registry.availability;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.registry.RegistryPassives;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistryPowers;
import com.otectus.runicskills.registry.availability.FeatureAvailability.Reason;
import com.otectus.runicskills.registry.content.ContentStatusIndex;
import com.otectus.runicskills.registry.passive.Passive;
import com.otectus.runicskills.registry.perks.Perk;
import com.otectus.runicskills.registry.powers.Power;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import net.neoforged.fml.util.thread.EffectiveSide;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import com.otectus.runicskills.config.models.TitleModel;
import com.otectus.runicskills.registry.RegistryTitles;
import com.otectus.runicskills.registry.title.Title;

/**
 * The one answer to "can this perk, passive, Power or title do anything here?".
 *
 * <p>The skill tree, the Powers screen, the tooltips, the packets, the commands, the budgets, the
 * quest tasks and every effect ask this class. It combines, in this order:
 *
 * <ol>
 *   <li>the server's own switches: the {@code disabled…} lists and a required level of zero;</li>
 *   <li>the built-in dependency rules in {@link FeatureManifest};</li>
 *   <li>requirements added by datapacks ({@link FeatureRequirements}) and by other mods
 *       ({@link #declare}). These can only take a feature away, never grant one.</li>
 * </ol>
 *
 * <p>The logical server decides. A client that has received the server's table answers from it, so
 * a different mod list or config on the client never changes what the player is shown. Server-side
 * the answer is live: a changed config takes effect on the next question. Asking allocates nothing
 * when the feature is available.
 */
public final class Availability {

    /** Extra conditions contributed by other mods, by kind and id. */
    private static final Map<Key, Supplier<FeatureAvailability>> DECLARED = new ConcurrentHashMap<>();

    /** What the server said, on a client. {@code null} until it has said something. */
    @Nullable private static volatile Map<Key, FeatureAvailability> serverTable;

    /** Counts the tables a client received, so an open screen can tell that the answers changed. */
    private static volatile int revision;

    /** One feature. */
    public record Key(FeatureKind kind, ResourceLocation id) {
    }

    private Availability() {
    }

    // -- Questions ------------------------------------------------------------------------------

    public static FeatureAvailability of(@Nullable Perk perk) {
        if (perk == null) return FeatureAvailability.CONFIG_DISABLED;
        FeatureAvailability remote = fromServer(FeatureKind.PERK, perk.key);
        if (remote != null) return remote;
        if (perk.requiredLevel < 1 || RegistryPerks.isListedDisabled(perk)) return FeatureAvailability.CONFIG_DISABLED;
        return evaluate(FeatureKind.PERK, perk.key);
    }

    public static FeatureAvailability of(@Nullable Passive passive) {
        if (passive == null) return FeatureAvailability.CONFIG_DISABLED;
        FeatureAvailability remote = fromServer(FeatureKind.PASSIVE, passive.key);
        if (remote != null) return remote;
        if (RegistryPassives.isListedDisabled(passive)) return FeatureAvailability.CONFIG_DISABLED;
        FeatureAvailability result = evaluate(FeatureKind.PASSIVE, passive.key);
        // The mod is there but did not register the attribute under the expected name.
        return result.usable() && passive.attribute == null
                ? FeatureProbes.hookMissing(FeatureManifest.rule(FeatureKind.PASSIVE, passive.getName())) : result;
    }

    public static FeatureAvailability of(@Nullable Power power) {
        if (power == null) return FeatureAvailability.CONFIG_DISABLED;
        FeatureAvailability remote = fromServer(FeatureKind.POWER, power.key);
        if (remote != null) return remote;
        if (RegistryPowers.isDisabled(power)) return FeatureAvailability.CONFIG_DISABLED;
        if (!ContentStatusIndex.isSelectable(power)) return FeatureAvailability.INERT;
        if (power.requiredModId != null && FeatureManifest.rule(FeatureKind.POWER, power.getName()) == null
                && !ModList.get().isLoaded(power.requiredModId)) {
            return FeatureAvailability.unavailable(Reason.MISSING_MOD, power.requiredModId);
        }
        return evaluate(FeatureKind.POWER, power.key);
    }

    /**
     * Whether a title can be earned here. A title that is unavailable is hidden and cannot be earned;
     * one that a player already earned stays theirs.
     */
    public static FeatureAvailability of(@Nullable Title title) {
        if (title == null) return FeatureAvailability.CONFIG_DISABLED;
        FeatureAvailability remote = fromServer(FeatureKind.TITLE, title.key());
        if (remote != null) return remote;
        TitleModel definition = title.definition();
        FeatureAvailability problem = definition == null ? null : definition.problem();
        return problem != null ? problem : evaluate(FeatureKind.TITLE, title.key());
    }

    /** Whether an effect should use its integration. For features that also have a fallback. */
    public static boolean isNative(DeferredHolder<Perk, Perk> perk) {
        return of(perk.get()).isNative();
    }

    /** Whether an effect should use its standalone behaviour instead. */
    public static boolean isFallback(DeferredHolder<Perk, Perk> perk) {
        return of(perk.get()).isFallback();
    }

    /** Rules, datapacks and other mods, without the switches that belong to one kind of feature. */
    private static FeatureAvailability evaluate(FeatureKind kind, ResourceLocation id) {
        FeatureAvailability result = FeatureAvailability.NATIVE;
        FeatureRule rule = RunicSkills.MOD_ID.equals(id.getNamespace()) ? FeatureManifest.rule(kind, id.getPath()) : null;
        if (rule != null && !rule.standalone()) {
            FeatureAvailability problem = rule.integrationProblem();
            if (problem == null) problem = FeatureProbes.problem(rule);
            if (problem != null) {
                if (!rule.fallback()) return problem;
                result = problem.asFallback();
            }
        }
        FeatureAvailability datapack = FeatureRequirements.problem(kind, id);
        if (datapack != null) return datapack;
        if (!DECLARED.isEmpty()) {
            Supplier<FeatureAvailability> declared = DECLARED.get(new Key(kind, id));
            FeatureAvailability extra = declared == null ? null : declared.get();
            if (extra != null && !extra.usable()) return extra;
        }
        return result;
    }

    // -- Extension --------------------------------------------------------------------------------

    /**
     * Adds a condition to a feature, from another mod's code. Use this when a datapack requirement
     * cannot express it, for example when the answer depends on whether a native hook applied.
     *
     * <p>The supplier is asked on the server, often: it must be cheap and must not allocate when the
     * answer is "available". Return {@link FeatureAvailability#NATIVE} or {@code null} for that. An
     * answer can only take the feature away; it never overrides a built-in rule, a datapack or the
     * server's config. Declaring the same feature twice keeps both conditions.
     */
    public static void declare(FeatureKind kind, ResourceLocation id, Supplier<FeatureAvailability> condition) {
        DECLARED.merge(new Key(kind, id), condition, (first, second) -> () -> {
            FeatureAvailability earlier = first.get();
            return earlier != null && !earlier.usable() ? earlier : second.get();
        });
    }

    /** Test seam: removes a declared condition. */
    public static void undeclareForTests(FeatureKind kind, ResourceLocation id) {
        DECLARED.remove(new Key(kind, id));
    }

    // -- Client view ------------------------------------------------------------------------------

    /** Client side: takes over the server's answers. A feature that is not listed is available. */
    public static void receive(Map<Key, FeatureAvailability> table) {
        serverTable = Map.copyOf(table);
        revision++;
    }

    /** Client side: the server is gone, so its answers are too. */
    public static void disconnect() {
        serverTable = null;
        revision++;
    }

    /** Client side: changes whenever the server's answers do. */
    public static int clientRevision() {
        return revision;
    }

    @Nullable
    private static FeatureAvailability fromServer(FeatureKind kind, ResourceLocation id) {
        Map<Key, FeatureAvailability> table = serverTable;
        // Null on a dedicated server. In single player both sides share this class, and the server
        // thread has to keep evaluating.
        if (table == null || !EffectiveSide.get().isClient()) return null;
        return table.getOrDefault(new Key(kind, id), FeatureAvailability.NATIVE);
    }

    // -- Server view ------------------------------------------------------------------------------

    /** One feature that is not simply available, for the sync packet and the diagnostic command. */
    public record Entry(Key key, FeatureAvailability availability) {
    }

    /** Every feature that is not native right now, in registry order. */
    public static List<Entry> notNative() {
        List<Entry> entries = new ArrayList<>();
        for (Perk perk : RegistryPerks.getCachedValues()) add(entries, FeatureKind.PERK, perk.key, of(perk));
        for (Passive passive : RegistryPassives.getCachedValues()) add(entries, FeatureKind.PASSIVE, passive.key, of(passive));
        for (Power power : RegistryPowers.getCachedValues()) add(entries, FeatureKind.POWER, power.key, of(power));
        for (Title title : RegistryTitles.getCachedValues()) add(entries, FeatureKind.TITLE, title.key(), of(title));
        return entries;
    }

    private static void add(List<Entry> entries, FeatureKind kind, ResourceLocation id, FeatureAvailability availability) {
        if (!availability.isNative()) entries.add(new Entry(new Key(kind, id), availability));
    }
}

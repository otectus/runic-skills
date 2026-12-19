package com.otectus.runicskills.integration.lock;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.config.models.LockItem;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.ArrayList;
import java.util.List;

/**
 * Reusable, Forge-only {@link LockItemProvider} that locks gear discovered by scanning one or more
 * item namespaces and classifying each id via {@link LockGen#classifyGear}. Used to wire the long tail
 * of documented/installed mods (Epic Knights, Aquaculture, Cataclysm, Mowzie's, Saints Dragons, …)
 * without a bespoke class or a pile of per-mod config fields each.
 *
 * <p>Activation/tuning is shared: a pack opts a namespace out via {@code disabledDiscoveredLockMods}
 * and scales all discovered locks with {@code discoveredLockLevelMultiplier}. No upstream mod types are
 * referenced, so registering these in {@link LockProviderRegistry}'s static init is safe even when the
 * target mod is absent (the provider is simply inactive).</p>
 */
public final class GenericNamespaceLockProvider implements LockItemProvider {

    private final String id;
    private final int baseLevel;
    private final List<String> namespaces;
    private final NativeMaterialLocks.Evidence evidence;

    /**
     * @param id         stable provider id (also the config opt-out key for single-namespace providers)
     * @param baseLevel  base lock level fed to {@link LockGen#classifyGear} (gameplay weight of the mod)
     * @param namespaces item namespaces (== mod ids) this provider covers
     */
    public GenericNamespaceLockProvider(String id, int baseLevel, String... namespaces) {
        this(id, baseLevel, NativeMaterialLocks.Evidence.NONE, namespaces);
    }

    public GenericNamespaceLockProvider(
            String id, int baseLevel, NativeMaterialLocks.Evidence evidence, String... namespaces) {
        this.id = id;
        this.baseLevel = baseLevel;
        this.evidence = evidence == null ? NativeMaterialLocks.Evidence.NONE : evidence;
        this.namespaces = List.of(namespaces);
    }

    @Override
    public String id() {
        return id;
    }

    public List<String> namespaces() { return namespaces; }
    public int referenceBase() { return baseLevel; }

    @Override
    public boolean isActive(HandlerCommonConfig cfg) {
        List<String> disabled = cfg.disabledDiscoveredLockMods;
        for (String ns : namespaces) {
            if (disabled != null && (disabled.contains(ns) || disabled.contains(id))) continue;
            // A namespace whose original project this edition omits never activates, even when a
            // different mod has taken the same id.
            if (com.otectus.runicskills.integration.OmittedIntegrations.ownerOfMod(ns).isPresent()) continue;
            if (ModList.get().isLoaded(ns)) return true;
        }
        return false;
    }

    @Override
    public List<LockItem> generateLockItems() {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        float mult = cfg.discoveredLockLevelMultiplier;
        List<String> disabled = cfg.disabledDiscoveredLockMods != null
                ? cfg.disabledDiscoveredLockMods : List.of();
        // Per-item opt-out. Keyword classification is a heuristic over another mod's naming, so
        // there will always be an item it reads wrongly; before this, the only remedy was
        // disabling that mod's locks entirely.
        List<String> disabledItems = cfg.disabledDiscoveredLockItems != null
                ? cfg.disabledDiscoveredLockItems : List.of();

        List<LockItem> items = new ArrayList<>();
        for (ResourceLocation rl : BuiltInRegistries.ITEM.keySet()) {
            String ns = rl.getNamespace();
            if (!namespaces.contains(ns)) continue;
            if (disabled.contains(ns) || disabled.contains(id)) continue;
            if (disabledItems.contains(rl.toString())) continue;
            var resolution = NativeMaterialLocks.resolve(
                    rl.toString(), BuiltInRegistries.ITEM.get(rl), baseLevel, mult, evidence);
            LockItem lock = resolution.rule();
            if (lock != null) lock.Source = id + ":" + resolution.outcome().name().toLowerCase(java.util.Locale.ROOT);
            if (lock != null) items.add(lock);
        }
        if (!items.isEmpty()) {
            RunicSkills.getLOGGER().debug("Discovered-lock provider '{}' generated {} item(s)", id, items.size());
        }
        return items;
    }
}

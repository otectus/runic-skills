package com.otectus.runicskills.integration.lock;

import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.ImmersivePresence;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The reviewed {@code INTERACT_BLOCK} requirements on the Immersive series' stations.
 *
 * <p>Typed rules and nothing else, for the reason {@link TypedGateProvider} gives: an untyped entry for
 * {@code immersive_smithing:smiths_forge} would also forbid an underlevelled player from breaking or
 * placing the block they cannot yet operate, which §12.1 forbids. Operating is the only thing gated.
 *
 * <p>The table is a review, not a formula: the forge and anvil open the smithing loop and sit low; the
 * grindstone refines finished work and sits higher; the trough only finishes work already started (and
 * takes automation fluid) and the vat is a passive, automation-fed tank, so both stay ungated. The
 * jewelry stations ask Fortune, the jewelry aptitude everywhere else in this mod, with the bench also
 * asking a little Tinkering because setting is handwork. Every number is at the reference cap of 32
 * and scales with {@code immersiveLevelMultiplier} and the configured skill cap; a pack overrides any
 * row through {@code data/<ns>/runicskills/gates}, which outranks this layer.
 *
 * <p>Common code: names no Immersive type, only block ids, and answers {@link #isActive} from the mod
 * list, so it sits in {@link LockProviderRegistry}'s static initialiser on every installation.
 */
public final class ImmersiveStationGateProvider implements TypedGateProvider {
    public static final String PROVIDER_ID = "immersive_stations";

    private static final Set<LockAction> OPERATED = Set.of(LockAction.INTERACT_BLOCK);

    /** One reviewed station: its block, the mod it belongs to, and the requirements at cap 32. */
    public record Station(String modId, String path, Map<String, Integer> requirements, String rationale) {
        public ResourceLocation id() {
            return new ResourceLocation(modId, path);
        }
    }

    /** The reviewed table, in a stable order. Stations with an empty map are listed so the audit shows them as reviewed-ungated. */
    public static final List<Station> TABLE = List.of(
            new Station(ImmersivePresence.SMITHING, "smiths_forge", Map.of("tinkering", 4), "opens the smithing loop; melting and the forge minigame"),
            new Station(ImmersivePresence.SMITHING, "smiths_anvil", Map.of("tinkering", 4), "shapes a forged workpiece; the anvil minigame"),
            new Station(ImmersivePresence.SMITHING, "smiths_trough", Map.of(), "only finishes work already started; also takes automation fluid"),
            new Station(ImmersivePresence.SMITHING, "smiths_grindstone", Map.of("tinkering", 12), "refines finished work for experience levels: an upgrade path"),
            new Station(ImmersivePresence.TANNING, "tanners_rack", Map.of("tinkering", 2), "fleshing and finishing; the first station of the tannery"),
            new Station(ImmersivePresence.TANNING, "tanners_vat", Map.of(), "a passive, automation-fed tank"),
            new Station(ImmersivePresence.TANNING, "leatherworkers_bench", Map.of("tinkering", 6), "stitches finished pieces; the stitching minigame"),
            new Station(ImmersivePresence.JEWELRY, "lapidary_wheel", Map.of("fortune", 6), "cuts stones; the cutting minigame"),
            new Station(ImmersivePresence.JEWELRY, "jewelers_bench", Map.of("fortune", 8, "tinkering", 4), "sets stones and reworks pieces; the setting minigame"));

    @Override
    public String id() {
        return PROVIDER_ID;
    }

    @Override
    public boolean isActive(HandlerCommonConfig cfg) {
        return cfg.enableImmersiveLockItems && (ImmersivePresence.isLoaded(ImmersivePresence.SMITHING)
                || ImmersivePresence.isLoaded(ImmersivePresence.TANNING)
                || ImmersivePresence.isLoaded(ImmersivePresence.JEWELRY));
    }

    @Override
    public List<GateRule> generateGateRules() {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        float multiplier = cfg.immersiveLevelMultiplier;
        List<GateRule> rules = new ArrayList<>();
        for (Station station : TABLE) {
            if (station.requirements().isEmpty()) continue;
            if (!ImmersivePresence.isLoaded(station.modId())) continue;
            if (!enabledFor(cfg, station.modId())) continue;
            if (!ForgeRegistries.BLOCKS.containsKey(station.id())) continue;
            Map<String, Integer> scaled = scale(station.requirements(), multiplier);
            if (scaled.isEmpty()) continue;
            rules.add(GateRule.requiring(GateTarget.block(station.id()), OPERATED, scaled, GateSource.CURATED_PROFILE,
                    PROVIDER_ID + ":" + station.path(), GateRule.SCALING_REFERENCE_32, 1));
        }
        return rules;
    }

    /** Whether the owning mod's integration switch is on; the station gates follow their mod's master toggle. */
    static boolean enabledFor(HandlerCommonConfig cfg, String modId) {
        return switch (modId) {
            case ImmersivePresence.SMITHING -> cfg.enableImmersiveSmithingIntegration;
            case ImmersivePresence.TANNING -> cfg.enableImmersiveTanningIntegration;
            case ImmersivePresence.JEWELRY -> cfg.enableImmersiveJewelryIntegration;
            case ImmersivePresence.ENCHANTING -> cfg.enableImmersiveEnchantingIntegration;
            case ImmersivePresence.APOTHEOSIS -> cfg.enableImmersiveApotheosisIntegration;
            default -> false;
        };
    }

    /** Applies the multiplier with the same floor every other generated requirement uses: nothing below 2. */
    static Map<String, Integer> scale(Map<String, Integer> reviewed, float multiplier) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : reviewed.entrySet()) {
            int level = Math.max(2, Math.round(entry.getValue() * multiplier));
            out.put(entry.getKey(), level);
        }
        return out;
    }
}

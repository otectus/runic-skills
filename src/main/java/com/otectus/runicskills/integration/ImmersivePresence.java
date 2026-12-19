package com.otectus.runicskills.integration;

import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModInfo;

import java.util.List;
import java.util.Optional;

/**
 * Whether the Immersive series mods are installed, asked without naming a single one of their classes.
 *
 * <p>Same reasoning as {@link TConstructPresence}: everything this mod knows about Immersive Smithing,
 * Tanning, Jewelry, Enchanting and Apotheosis lives under {@code integration/immersive/<mod>}, which
 * {@code checkSidedImports} forbids common code from touching, and the perk and title registries are
 * common code that must decide at registration time whether the {@code ims_}/{@code imt_}/{@code ime_}/
 * {@code imj_}/{@code ima_} content exists at all. So the probe is a mod id and nothing more.
 *
 * <p><b>Presence is not capability.</b> Each seam an integration needs (an event class, a gate
 * interface) is probed separately by {@code ImmersiveSeams}, so a Runic Skills built against Immersive
 * 1.1.0 degrades on a 1.0.0 install to "seam unavailable" rather than to a linkage error.
 */
public final class ImmersivePresence {
    public static final String SMITHING = "immersive_smithing";
    public static final String TANNING = "immersive_tanning";
    public static final String JEWELRY = "immersive_jewelry";
    public static final String ENCHANTING = "immersive_enchanting";
    public static final String APOTHEOSIS = "immersive_apotheosis";

    /** Every mod of the series, in the order the bootstraps load. */
    public static final List<String> ALL = List.of(SMITHING, TANNING, JEWELRY, ENCHANTING, APOTHEOSIS);

    private ImmersivePresence() {
    }

    /**
     * Always {@code false} on this edition: the Immersive series has no NeoForge 1.21.1 release and this
     * edition carries none of its adapters, so a jar with one of these ids must not register the
     * series' presence-gated perks and titles or switch on its station gates, which would be selectable
     * and inert. See {@link OmittedIntegrations#IMMERSIVE}.
     */
    public static boolean isLoaded(String modId) {
        return false;
    }

    /** Whether any mod of the series is loaded. */
    public static boolean isAnyLoaded() {
        return ALL.stream().anyMatch(ImmersivePresence::isLoaded);
    }

    /** The loaded mod's version string as its own {@code mods.toml} declares it, or empty when absent. */
    public static Optional<String> version(String modId) {
        if (!isLoaded(modId)) return Optional.empty();
        return ModList.get().getModContainerById(modId)
                .map(container -> container.getModInfo())
                .map(IModInfo::getVersion)
                .map(Object::toString);
    }
}

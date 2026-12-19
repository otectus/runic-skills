package com.otectus.runicskills.integration.apotheosis;

import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.Set;

/**
 * The Apotheosis 8 (NeoForge 1.21.1) facts other integrations ask about a piece of gear, in one
 * physically separate class so that only callers that have already confirmed Apotheosis is loaded
 * ever link it.
 *
 * <p>"Rare or better" is decided by the rarity's id, the rule the Apotheosis integration already
 * used for Affix Affinity (its B3 fix): rarities are datapack entries, so an order inferred from a
 * position can shift when a pack adds one, while a name cannot. The Forge line's Iron's perks tested
 * {@code ordinal() >= 2} instead, which is the same set (rare, epic, mythic, ancient) on Apotheosis's
 * own data; keeping one rule means the two integrations can no longer disagree about an item.
 */
public final class ApotheosisGear {
    private ApotheosisGear() {}

    /** Canonical rarity names counted as rare or higher. Apotheosis 8 ships no ancient; a pack may. */
    public static final Set<String> RARE_OR_HIGHER = Set.of("rare", "epic", "mythic", "ancient");

    public static boolean rareOrBetter(ItemStack stack) {
        if (stack.isEmpty() || !AffixHelper.hasAffixes(stack)) return false;
        var rarity = AffixHelper.getRarity(stack);
        if (!rarity.isBound()) return false;
        ResourceLocation id = rarity.getId();
        return id != null && RARE_OR_HIGHER.contains(id.getPath());
    }

    /** Sockets on an affixed item; 0 for an item with no affixes, as on 1.20.1. */
    public static int affixedSockets(ItemStack stack) {
        if (stack.isEmpty() || !AffixHelper.hasAffixes(stack)) return 0;
        return SocketHelper.getSockets(stack);
    }
}

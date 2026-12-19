package com.otectus.runicskills.integration.immersive.jewelry;

import com.otectus.immersivejewelry.api.gem.GemData;
import com.otectus.immersivejewelry.api.jewelry.JewelryData;
import com.otectus.immersivejewelry.api.jewelry.MetalRef;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import com.otectus.immersivejewelry.data.gem.GemDefinition;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.common.equipment.RequirementDecision;
import com.otectus.runicskills.common.util.LockCheck;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.handler.HandlerSkill;
import com.otectus.runicskills.integration.immersive.ImmersiveGateReasons;
import com.otectus.runicskills.integration.lock.GateTarget;
import com.otectus.runicskills.integration.lock.LockAction;
import com.otectus.runicskills.integration.lock.StackLockProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What a piece of Immersive Jewelry asks of its wearer, read from the stack.
 *
 * <p>Every ring shares one registry id, so an id rule would gate a copper band with a chipped amethyst
 * and a netherite circlet with an epic stone alike. The requirement is built from what the piece is:
 * a base per form (rings are the entry piece, circlets the crown), an offset per frame metal, and an
 * offset per the principal stone's rarity. Fortune is the jewelry aptitude everywhere else in this
 * mod; Magic trails it at six tenths, as the Jewelcraft rules did. <b>The grade never adds</b>: a
 * Masterwork is the reward for skill, not a new requirement — that is the decision this integration
 * was built on.
 *
 * <p>An explicit id rule for the form outranks this profile, and {@code CRAFT}/{@code TAKE} are never
 * answered so a finished piece can always leave the bench; the making is gated by the craft gate
 * instead. Blanks, stones and dust are materials and get no rule.
 */
public final class ImmersiveJewelryRequirementResolver implements StackLockProvider {
    public static final String PROVIDER_ID = "immersive_jewelry";

    /** Reviewed Fortune base per form path, at the reference cap of 32. */
    static final Map<String, Integer> FORM_BASE = Map.of("ring", 4, "bracelet", 6, "amulet", 8, "circlet", 10);
    /** Reviewed offset per frame metal path; an unlisted metal counts as a modest one. */
    static final Map<String, Integer> METAL_OFFSET = Map.of(
            "copper", 0, "iron", 2, "gold", 4, "silver", 4, "platinum", 6, "netherite", 8);
    static final int UNKNOWN_FORM_BASE = 6;
    static final int UNKNOWN_METAL_OFFSET = 2;
    /** Per rarity step of the principal stone (common, uncommon, rare, epic). */
    static final int RARITY_STEP = 2;
    static final double MAGIC_SHARE = 0.6;

    @Override
    public String id() {
        return PROVIDER_ID;
    }

    @Override
    public Optional<RequirementDecision> resolve(ServerPlayer player, ItemStack stack, LockAction action) {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        if (!cfg.enableImmersiveJewelryIntegration || !cfg.enableImmersiveLockItems) return Optional.empty();
        if (action != LockAction.EQUIP && action != LockAction.USE) return Optional.empty();
        Optional<JewelryData> data = JewelryData.get(stack);
        if (data.isEmpty()) return Optional.empty();
        // An existing id lock outranks the automatic profile, and the id path already enforces it.
        ResourceLocation itemId = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (itemId != null && HandlerSkill.snapshot().typedVerdict(GateTarget.item(itemId), action).decided()) return Optional.empty();

        Map<String, Integer> requirements = requirements(data.get(), JewelryDefinitions.get(player.level()));
        if (requirements.isEmpty()) return Optional.of(RequirementDecision.allow());
        boolean allowed = meets(player, requirements);
        return Optional.of(new RequirementDecision(allowed, requirements,
                List.of(PROVIDER_ID + ":" + data.get().form().getPath()), List.of(),
                allowed ? null : ImmersiveGateReasons.locked(stack.getHoverName(), requirements)));
    }

    /** The requirement vector for a finished piece. */
    public static Map<String, Integer> requirements(JewelryData data, @Nullable JewelryDefinitions definitions) {
        return requirements(data.form(), data.metal(), data.principal(), definitions);
    }

    /** The requirement vector for a piece of {@code form} in {@code metal} around {@code principal} (null for no stone). */
    public static Map<String, Integer> requirements(ResourceLocation form, @Nullable MetalRef metal, @Nullable GemData principal,
                                                    @Nullable JewelryDefinitions definitions) {
        float multiplier = HandlerCommonConfig.HANDLER.instance().immersiveLevelMultiplier;
        int base = FORM_BASE.getOrDefault(form.getPath(), UNKNOWN_FORM_BASE);
        int metalOffset = metal == null ? UNKNOWN_METAL_OFFSET : METAL_OFFSET.getOrDefault(metal.id().getPath(), UNKNOWN_METAL_OFFSET);
        int rarity = 0;
        if (principal != null && definitions != null) {
            GemDefinition gem = definitions.gemOrGeneric(principal.gem());
            if (gem != null && gem.rarity() != null) rarity = gem.rarity().ordinal() * RARITY_STEP;
        }
        int fortune = Math.max(2, Math.round((base + metalOffset + rarity) * multiplier));
        int magic = (int) Math.round(fortune * MAGIC_SHARE);
        Map<String, Integer> requirements = new LinkedHashMap<>();
        requirements.put("fortune", fortune);
        if (magic >= 2) requirements.put("magic", magic);
        return requirements;
    }

    /** Whether {@code player}'s skills satisfy {@code requirements}; works on either side, the capability is synced. */
    public static boolean meets(Player player, Map<String, Integer> requirements) {
        if (requirements.isEmpty()) return true;
        SkillCapability capability = SkillCapability.get(player);
        return capability != null && LockCheck.meetsRequirements(requirements, capability::getSkillLevel);
    }
}

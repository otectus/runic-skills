package com.otectus.runicskills.integration.immersive;

import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.common.equipment.RequirementDecision;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.handler.HandlerSkill;
import com.otectus.runicskills.integration.lock.GateTarget;
import com.otectus.runicskills.integration.lock.LockAction;
import com.otectus.runicskills.integration.lock.LockProviderRegistry;
import com.otectus.runicskills.integration.lock.TypedVerdict;
import com.otectus.runicskills.registry.RegistrySkills;
import com.otectus.runicskills.registry.skill.Skill;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Map;
import java.util.Optional;

/**
 * The CRAFT decision the Immersive stations ask for, and the sentence that explains it.
 *
 * <p>The forge, the leatherworker's bench and the jeweler's bench hide a recipe the player could not
 * use and tell them why, before any material is spent. The verdict is Runic's ordinary
 * {@link SkillCapability#canUseItemSilent} for {@link LockAction#CRAFT}, so an explicit item lock,
 * a pack gate rule, a typed rule and a stack-aware provider all count exactly as they do at a
 * crafting table's result slot; the reason is assembled from whichever of them decided.
 */
public final class ImmersiveGateReasons {
    private ImmersiveGateReasons() {
    }

    /** Why {@code player} may not make {@code result} at an Immersive station, or empty when they may. */
    public static Optional<Component> craftDenial(ServerPlayer player, ItemStack result) {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        if (player == null || result == null || result.isEmpty()) return Optional.empty();
        if (!cfg.immersiveCraftGates || !cfg.enableItemLocks) return Optional.empty();
        if (player.isCreative()) return Optional.empty();
        SkillCapability capability = SkillCapability.get(player);
        if (capability == null) return Optional.empty();
        if (capability.canUseItemSilent(player, result, LockAction.CRAFT)) return Optional.empty();
        return Optional.of(locked(result.getHoverName(), requirements(player, result, LockAction.CRAFT)));
    }

    /** The requirement vector that decided {@code action} on {@code stack}, or an empty map when nothing did. */
    public static Map<String, Integer> requirements(ServerPlayer player, ItemStack stack, LockAction action) {
        Optional<RequirementDecision> decision = LockProviderRegistry.resolveStack(player, stack, action);
        if (decision.isPresent() && !decision.get().allowed()) return decision.get().requirements();
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null) return Map.of();
        TypedVerdict verdict = HandlerSkill.snapshot().typedVerdict(GateTarget.item(id), action, true);
        if (verdict.decided() && !verdict.rule().allow()) return verdict.rule().requirements();
        return Map.of();
    }

    /** "<item> is beyond your skill: requires Tinkering 12, Fortune 6." */
    public static MutableComponent locked(Component what, Map<String, Integer> requirements) {
        return Component.translatable("message.runicskills.immersive.locked", what, describe(requirements));
    }

    /** "Tinkering 12, Fortune 6", with skill names translated; "your skill" when the map is empty. */
    public static MutableComponent describe(Map<String, Integer> requirements) {
        if (requirements == null || requirements.isEmpty()) {
            return Component.translatable("message.runicskills.immersive.unspecified_requirement");
        }
        MutableComponent out = Component.empty();
        boolean first = true;
        for (Map.Entry<String, Integer> entry : requirements.entrySet()) {
            if (!first) out.append(", ");
            first = false;
            Skill skill = RegistrySkills.getSkill(entry.getKey());
            Component name = skill != null ? Component.translatable(skill.getKey()) : Component.literal(entry.getKey());
            out.append(name).append(" " + entry.getValue());
        }
        return out;
    }
}

package com.otectus.runicskills.common.advancements;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * A Runic advancement criterion that fires for a player and one item.
 *
 * <p>One class, three registered instances: §14.5 asks for triggers on a first native assembly, a
 * first paid native repair and completion of The Great Work, and all three are the same shape — a
 * thing a player did, optionally narrowed to the item they did it with.
 *
 * <p>The optional {@code item} condition is an ordinary vanilla {@link ItemPredicate}, so a pack
 * writes it exactly as it would in any other criterion:
 *
 * <pre>{@code
 * "criteria": {
 *   "first_tool": {
 *     "trigger": "runicskills:tinker_assembly",
 *     "conditions": { "item": { "items": "tconstruct:pickaxe" } }
 *   }
 * }
 * }</pre>
 *
 * <p><b>Only a real player action fires one.</b> On the Forge line the call sites were the committed,
 * once-per-take points inside the Tinkers' bridge. This edition omits Tinkers' Construct, which has no
 * NeoForge 1.21.1 release, so nothing fires these; they stay registered so a pack's advancement that
 * names one still loads instead of failing with an unknown trigger.
 */
public class RunicItemTrigger extends SimpleCriterionTrigger<RunicItemTrigger.TriggerInstance> {

    @Override
    public Codec<TriggerInstance> codec() {
        return TriggerInstance.CODEC;
    }

    /** Fires this criterion for {@code player}, for whatever they just did it with. */
    public void trigger(ServerPlayer player, ItemStack stack) {
        if (player == null) return;
        ItemStack subject = stack == null ? ItemStack.EMPTY : stack;
        trigger(player, instance -> instance.matches(subject));
    }

    /** The conditions one advancement wrote against this criterion. */
    public record TriggerInstance(Optional<ContextAwarePredicate> player, Optional<ItemPredicate> item)
            implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<TriggerInstance> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(TriggerInstance::player),
                ItemPredicate.CODEC.optionalFieldOf("item").forGetter(TriggerInstance::item)
        ).apply(instance, TriggerInstance::new));

        public boolean matches(ItemStack stack) {
            return item.isEmpty() || item.get().test(stack);
        }
    }
}

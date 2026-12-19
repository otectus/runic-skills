package com.otectus.runicskills.registry;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/**
 * The player-progression attachment, registered under the id the Forge capability used:
 * {@code runicskills:skills}.
 *
 * <p>Persistent: NeoForge writes it into the player's {@code neoforge:attachments} compound on every
 * save, through {@link SkillCapability}'s own serializer (schema version, bounded reads, retained
 * unknown keys). The old Forge {@code ForgeCaps} compound is never read by NeoForge;
 * {@code common.migration.LegacyForgeImport} imports it once, explicitly.
 *
 * <p>Clone policy, one owner per case. The type does <em>not</em> opt into {@code copyOnDeath}: a death
 * clone is copied by {@code PlayerLifecycleHandler.onPlayerClone} through
 * {@link SkillCapability#copyFrom}, which carries the death policy. A non-death clone (returning from
 * the End) is copied by NeoForge itself, which serializes the old value and reads it into a fresh one
 * bound to the new body, so the lifecycle handler copies nothing in that case.
 *
 * <p>The holder-aware factory binds the owner at creation, as the Forge attach event did, so the
 * earned-level budgets can ask {@code SkillCapHooks} about it (2.4.0). Fake players never reach this
 * factory: {@link SkillCapability#get} refuses them before asking for the data.
 */
public final class RegistryCapabilities {
    private RegistryCapabilities() {}

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, RunicSkills.MOD_ID);

    public static final Supplier<AttachmentType<SkillCapability>> SKILL = ATTACHMENT_TYPES.register("skills",
            () -> AttachmentType.<CompoundTag, SkillCapability>serializable(holder -> {
                SkillCapability capability = new SkillCapability();
                if (holder instanceof Player player) capability.bindOwner(player);
                return capability;
            }).build());

    public static void load(IEventBus modBus) {
        ATTACHMENT_TYPES.register(modBus);
    }
}

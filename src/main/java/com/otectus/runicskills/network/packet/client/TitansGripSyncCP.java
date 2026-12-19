package com.otectus.runicskills.network.packet.client;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.otectus.runicskills.common.capability.SkillCapability;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
/**
 * One bit about somebody else: whether the player with this network id holds Titan's Grip.
 *
 * <p><b>Why this exists at all.</b> The skill capability is synced to its owner only
 * ({@code SyncSkillCapabilityCP} goes out through {@code PacketDistributor.PLAYER}), which is the
 * right scope for everything else it carries — nobody needs a stranger's perk ranks or cooldowns.
 * Titan's Grip is the exception, because the <em>presentation</em> of one player's off-hand is
 * decided on every other player's client: Better Combat's mixin on {@code Player#getItemBySlot}
 * returns an empty off-hand for any two-handed wielder, and
 * {@code MixPlayerOffhandSlot} only undoes that for a player it can prove holds the perk. On a
 * remote client it could not prove it, so the shield the server had already sent was hidden again
 * on arrival — {@code ServerEntity} reads {@code LivingEntity#getItemBySlot} to build
 * {@code ClientboundSetEquipmentPacket}, the client applies it through
 * {@code Player#setItemSlot}, and the stack really is sitting in {@code inventory.offhand}; only
 * the predicate was missing.
 *
 * <p><b>One bit, and only about the perk.</b> The boolean is
 * {@code RegistryPerks.TITANS_GRIP.isEnabled(player)} — perk taken, active and at level — and
 * nothing about what the player is carrying. The carried items are already replicated to every
 * tracking client by vanilla equipment sync, so the client re-derives the weapon and shield halves
 * of the rule itself and this packet stays a fact about the build rather than a snapshot of a hand
 * that changes several times a second. {@code TitansGripSync} sends it on
 * {@link net.neoforged.neoforge.event.entity.player.PlayerEvent.StartTracking} and on any change, and
 * on nothing else.
 *
 * <p><b>Client state.</b> Stored on the receiving client's own copy of the subject's
 * {@link SkillCapability} — every player entity has one on both sides — as a transient flag that is
 * never serialised and never sent back. That keeps the reader ({@code TwoHandedExemption}) in common
 * code with no client import and no parallel entity map to keep in step with entity lifetime: the
 * flag dies with the entity that holds it.
 *
 * <p>Presentation only. Blocking, the damage bonus and Spartan's penalties are all resolved on the
 * server, where the real capability answers; a forged or missing packet can change what a bystander
 * sees and nothing else.
 */
public record TitansGripSyncCP(int entityId, boolean held) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<TitansGripSyncCP> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(com.otectus.runicskills.RunicSkills.MOD_ID, "titans_grip_sync_cp"));
    public static final StreamCodec<FriendlyByteBuf, TitansGripSyncCP> STREAM_CODEC =
            StreamCodec.ofMember(TitansGripSyncCP::toBytes, TitansGripSyncCP::new);

    @Override
    public CustomPacketPayload.Type<TitansGripSyncCP> type() {
        return TYPE;
    }


    public TitansGripSyncCP(FriendlyByteBuf buffer) {
        this(buffer.readVarInt(), buffer.readBoolean());
    }

    public void toBytes(FriendlyByteBuf buffer) {
        buffer.writeVarInt(entityId);
        buffer.writeBoolean(held);
    }


}

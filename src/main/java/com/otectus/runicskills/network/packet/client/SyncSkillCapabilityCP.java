package com.otectus.runicskills.network.packet.client;

import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.common.combat.TitansGripSync;
import com.otectus.runicskills.network.ServerNetworking;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
public class SyncSkillCapabilityCP implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SyncSkillCapabilityCP> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(com.otectus.runicskills.RunicSkills.MOD_ID, "sync_skill_capability_cp"));
    public static final StreamCodec<FriendlyByteBuf, SyncSkillCapabilityCP> STREAM_CODEC =
            StreamCodec.ofMember(SyncSkillCapabilityCP::toBytes, SyncSkillCapabilityCP::new);

    @Override
    public CustomPacketPayload.Type<SyncSkillCapabilityCP> type() {
        return TYPE;
    }

    private final CompoundTag nbt;

    public SyncSkillCapabilityCP(CompoundTag nbt) {
        this.nbt = nbt;
    }

    public SyncSkillCapabilityCP(FriendlyByteBuf buffer) {
        this.nbt = buffer.readNbt();
        if (this.nbt == null) throw new io.netty.handler.codec.DecoderException("Missing skill capability payload");
    }

    public void toBytes(FriendlyByteBuf buffer) {
        buffer.writeNbt(this.nbt);
    }

    public void handle(IPayloadContext context) {

        {
            // getLocal() is @Nullable: it returns null before client setup or while the local
            // player is absent (login handshake, world unload, fast respawn). A sync arriving in
            // that window must be dropped, not NPE the netty handler thread. Mirrors PlayerMessagesCP.
            SkillCapability cap = SkillCapability.getLocal();
            if (cap != null) cap.deserializeSyncNBT(this.nbt);
        }

    }

    public static void send(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        // get(player) is @Nullable: capability attach can fail / not yet be present (e.g. during
        // EntityJoinLevelEvent on first join). Skip the sync rather than NPE — another lifecycle
        // event re-syncs once the capability exists. This guards ~30 call sites that funnel here.
        SkillCapability cap = SkillCapability.get(player);
        if (cap == null) return;
        ServerNetworking.sendToPlayer(new SyncSkillCapabilityCP(cap.serializeNBT()), serverPlayer);
        // Titan's Grip is the one piece of this payload other people's clients need, because they
        // are the ones deciding whether to draw this player's shield. Every path that can change it
        // already arrives here, so this is the one place it has to be noticed; the call sends
        // nothing unless the value actually moved.
        TitansGripSync.broadcast(serverPlayer);
    }
}



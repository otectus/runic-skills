package com.otectus.runicskills.network.packet.common;

import com.otectus.runicskills.network.ServerNetworking;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.lock.*;
import com.otectus.runicskills.network.*;
import com.otectus.runicskills.network.packet.client.StackRequirementsCP;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;
/** Read only: the client names a visible menu slot, never an arbitrary tool/NBT or another player. */
public record InspectStackSP(int menu, int slot, long request) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<InspectStackSP> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(com.otectus.runicskills.RunicSkills.MOD_ID, "inspect_stack_sp"));
    public static final StreamCodec<FriendlyByteBuf, InspectStackSP> STREAM_CODEC =
            StreamCodec.ofMember(InspectStackSP::toBytes, InspectStackSP::new);

    @Override
    public CustomPacketPayload.Type<InspectStackSP> type() {
        return TYPE;
    }

    public InspectStackSP(FriendlyByteBuf buffer) { this(buffer.readVarInt(), buffer.readVarInt(), buffer.readVarLong()); }
    public void toBytes(FriendlyByteBuf buffer) { buffer.writeVarInt(menu); buffer.writeVarInt(slot); buffer.writeVarLong(request); }
    public void handle(IPayloadContext context) {
var player = ServerNetworking.sender(context);
        if (player != null && PacketRateLimiter.allow(player, "inspect_stack", 5)) {
            StackRequirementsCP response = inspect(player); if (response != null) ServerNetworking.sendToPlayer(response, player);
        }
    }
    public StackRequirementsCP inspect(ServerPlayer player) {
        var container = player.containerMenu;
        if (container.containerId != menu || slot < 0 || slot >= container.slots.size() || !container.stillValid(player)) return null;
        var stack = container.getSlot(slot).getItem();
        var decisions = new EnumMap<LockAction, StackRequirementsCP.View>(LockAction.class);
        // Only the actions a stack can answer. The typed CAST/*_BLOCK actions added in 2.2.1 are
        // statements about a spell definition or the block being acted on, so resolving them here
        // would add four always-absent views per inspection and grow this packet by two thirds for
        // nothing (spec 14.2: review the byte budget, do not raise the counts).
        if (HandlerCommonConfig.HANDLER.instance().enableItemLocks) for (LockAction action : LockAction.values()) {
            if (!action.appliesToStack()) continue;
            LockProviderRegistry.resolveStack(player, stack, action).ifPresent(d -> decisions.put(action,
                    new StackRequirementsCP.View(d.allowed(), d.requirements(), d.matchedRuleIds(), d.unsupportedFacts())));
        }
        return new StackRequirementsCP(menu, slot, request, container.getStateId(), StackRequirementsCP.fingerprint(stack, player.level().registryAccess()), decisions);
    }
}

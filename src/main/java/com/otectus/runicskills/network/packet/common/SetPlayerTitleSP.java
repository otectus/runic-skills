package com.otectus.runicskills.network.packet.common;

import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.otectus.runicskills.common.util.PacketBounds;
import io.netty.handler.codec.DecoderException;
import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.quests.RunicQuestBridge;
import com.otectus.runicskills.network.PacketRateLimiter;
import com.otectus.runicskills.network.ServerNetworking;
import com.otectus.runicskills.network.packet.client.SyncSkillCapabilityCP;
import com.otectus.runicskills.registry.RegistryTitles;
import com.otectus.runicskills.registry.title.Title;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
public class SetPlayerTitleSP implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SetPlayerTitleSP> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(com.otectus.runicskills.RunicSkills.MOD_ID, "set_player_title_sp"));
    public static final StreamCodec<FriendlyByteBuf, SetPlayerTitleSP> STREAM_CODEC =
            StreamCodec.ofMember(SetPlayerTitleSP::toBytes, SetPlayerTitleSP::new);

    @Override
    public CustomPacketPayload.Type<SetPlayerTitleSP> type() {
        return TYPE;
    }

    private final String title;

    public SetPlayerTitleSP(Title title) {
        this.title = title.getName();
    }

    public SetPlayerTitleSP(FriendlyByteBuf buffer) {
        this.title = buffer.readUtf(PacketBounds.MAX_CONTENT_ID_CHARS);
        if (!PacketBounds.isContentIdValid(this.title)) {
            throw new DecoderException("SetPlayerTitleSP: malformed title id");
        }
    }

    public void toBytes(FriendlyByteBuf buffer) {
        buffer.writeUtf(this.title, PacketBounds.MAX_CONTENT_ID_CHARS);
    }

    public void handle(IPayloadContext context) {

        // Admission control first: a rate-limited packet does no work at all (RS-150). NeoForge runs
        // payload handlers on the main thread, so the work below runs here, once, not rescheduled.
        ServerPlayer sender = ServerNetworking.sender(context);
        if (sender == null || !PacketRateLimiter.allow(sender, "set_title", 5)) {
            return;
        }
        {
            ServerPlayer player = ServerNetworking.sender(context);
            if (player == null) return;
            SkillCapability capability = SkillCapability.get(player);
            if (capability == null) return;

            Title title = RegistryTitles.getTitle(this.title);
            if (title == null) {
                RunicSkills.getLOGGER().warn("SetPlayerTitleSP: unknown title '{}' from {}", this.title, player.getName().getString());
                return;
            }

            // Verify the player has actually unlocked this title
            if (!capability.getLockTitle(title)) {
                RunicSkills.getLOGGER().warn("SetPlayerTitleSP: {} tried to set locked title '{}'", player.getName().getString(), this.title);
                return;
            }

            capability.setPlayerTitle(title);
            RunicQuestBridge.onTitleSelected(player, title);

            // The title is a prefix composed in PlayerEvent.NameFormat, not a name this mod owns
            // (RS10-010). Refreshing is still needed — it is what makes the server re-run that
            // event and push the new prefix to chat and the tab list — but nothing is overwritten.
            player.refreshDisplayName();
            player.refreshTabListName();

            SyncSkillCapabilityCP.send(player);
        }
    }

    public static void send(Title title) {
        ServerNetworking.sendToServer(new SetPlayerTitleSP(title));
    }
}



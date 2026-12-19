package com.otectus.runicskills.network.packet.common;

import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.otectus.runicskills.network.PacketRateLimiter;
import com.otectus.runicskills.network.ServerNetworking;
import com.otectus.runicskills.registry.RegistryPerks;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.PlayerEnderChestContainer;
public class OpenEnderChestSP implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<OpenEnderChestSP> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(com.otectus.runicskills.RunicSkills.MOD_ID, "open_ender_chest_sp"));
    public static final StreamCodec<FriendlyByteBuf, OpenEnderChestSP> STREAM_CODEC =
            StreamCodec.ofMember(OpenEnderChestSP::toBytes, OpenEnderChestSP::new);

    @Override
    public CustomPacketPayload.Type<OpenEnderChestSP> type() {
        return TYPE;
    }

    public OpenEnderChestSP() {
    }

    public void handle(IPayloadContext context) {

        // Admission control first: a rate-limited packet does no work at all (RS-150). NeoForge runs
        // payload handlers on the main thread, so the work below runs here, once, not rescheduled.
        ServerPlayer sender = ServerNetworking.sender(context);
        if (sender == null || !PacketRateLimiter.allow(sender, "open_ender_chest", 5)) {
            return;
        }
        {
            ServerPlayer player = ServerNetworking.sender(context);

            if (player != null) {
                // C6: Validate WORMHOLE_STORAGE perk exists and is enabled
                if (RegistryPerks.WORMHOLE_STORAGE == null) return;
                if (!RegistryPerks.WORMHOLE_STORAGE.get().isEnabled(player)) return;
                // Vanilla checks these before opening any container; this path did not, so a
                // client could open its ender chest while dead, spectating or asleep — states in
                // which the player is not supposed to be able to move items at all (RS-151).
                if (!player.isAlive() || player.isSpectator() || player.isSleeping()) return;

                PlayerEnderChestContainer enderChest = player.getEnderChestInventory();
                SimpleMenuProvider enderChestContainer = new SimpleMenuProvider((id, pl, b) -> ChestMenu.threeRows(id, pl, enderChest), Component.translatable(RegistryPerks.WORMHOLE_STORAGE.get().getKey()));
                player.openMenu(enderChestContainer);
            }
        }
    }

    public OpenEnderChestSP(FriendlyByteBuf buffer) {
    }

    public void toBytes(FriendlyByteBuf buffer) {
    }

    public static void send() {
        ServerNetworking.sendToServer(new OpenEnderChestSP());
    }
}



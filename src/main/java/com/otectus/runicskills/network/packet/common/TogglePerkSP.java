package com.otectus.runicskills.network.packet.common;

import com.otectus.runicskills.common.util.PacketBounds;
import io.netty.handler.codec.DecoderException;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.event.PerkToggleEvent;
import com.otectus.runicskills.network.PacketRateLimiter;
import com.otectus.runicskills.network.ServerNetworking;
import com.otectus.runicskills.network.packet.client.NoticeOverlayCP;
import com.otectus.runicskills.network.packet.client.SyncSkillCapabilityCP;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.perks.Perk;
import com.otectus.runicskills.registry.perks.PerkGroup;
import com.otectus.runicskills.registry.perks.PerkGroupManager;

import java.util.function.Supplier;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.network.NetworkEvent;

public class TogglePerkSP {
    private final String perk;
    private final int targetRank;

    public TogglePerkSP(Perk perk, int targetRank) {
        this.perk = perk.getName();
        this.targetRank = targetRank;
    }

    // Legacy constructor for boolean toggle compatibility
    public TogglePerkSP(Perk perk, boolean toggle) {
        this.perk = perk.getName();
        this.targetRank = toggle ? 1 : 0;
    }

    public TogglePerkSP(FriendlyByteBuf buffer) {
        this.perk = buffer.readUtf(PacketBounds.MAX_CONTENT_ID_CHARS);
        if (!PacketBounds.isContentIdValid(this.perk)) {
            throw new DecoderException("TogglePerkSP: malformed perk id");
        }
        this.targetRank = buffer.readVarInt();
    }

    public void toBytes(FriendlyByteBuf buffer) {
        buffer.writeUtf(this.perk, PacketBounds.MAX_CONTENT_ID_CHARS);
        buffer.writeVarInt(this.targetRank);
    }

    public void handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        // Admission control runs on the network thread, BEFORE enqueueWork. Rate limiting used
        // to happen inside the scheduled task, so a flooding client still allocated a lambda and
        // queued a main-thread task for every packet — the limiter discarded the work only after
        // the server had already paid to schedule it (RS-150).
        ServerPlayer sender = context.getSender();
        if (sender == null || !PacketRateLimiter.allow(sender, "toggle_perk", 2)) {
            context.setPacketHandled(true);
            return;
        }
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();

            if (player != null) {
                SkillCapability capability = SkillCapability.get(player);
                if (capability == null) return;

                Perk perk = RegistryPerks.getPerk(this.perk);
                if (perk == null) return;

                // Disabling (rank 0) is always allowed — including for perks disabled via config,
                // so players can clear a stuck rank and get their SP state consistent with the current rules.
                if (this.targetRank <= 0) {
                    int prevRank = capability.getPerkRank(perk);
                    if (MinecraftForge.EVENT_BUS.post(new PerkToggleEvent.Pre(player, perk, prevRank, 0, prevRank > 0, false))) {
                        SyncSkillCapabilityCP.send(player);
                        return;
                    }
                    capability.setPerkRank(perk, 0);
                    MinecraftForge.EVENT_BUS.post(new PerkToggleEvent.Post(player, perk, prevRank, 0, prevRank > 0, false));
                    SyncSkillCapabilityCP.send(player);
                    return;
                }

                boolean exemptFromBudget = !com.otectus.runicskills.handler.HandlerCommonConfig.HANDLER.instance().parcoolPerksCountTowardBudget
                        && com.otectus.runicskills.integration.ParCoolActionCatalog.isParCoolPerk(this.perk);

                // Over-budget freeze (force-respec): if the player already holds more active perks
                // than the effective cap allows (e.g. after a config reload, skill-level loss, or a
                // perksPerGlobalLevel decrease), freeze ALL perk enable/rank-up until they respec.
                // Disabling is handled above and stays allowed; no perk data is altered or lost here.
                if (!exemptFromBudget && RegistryPerks.isOverPerkBudget(capability)) {
                    NoticeOverlayCP.send(player, "overlay.runicskills.perk_over_budget",
                            String.valueOf(RegistryPerks.countEnabledPerks(capability)),
                            String.valueOf(RegistryPerks.effectivePerkCap(capability)));
                    SyncSkillCapabilityCP.send(player);
                    return;
                }

                // Reject enable / rank-up of disabled-via-config perks
                if (RegistryPerks.isDisabled(perk)) {
                    SyncSkillCapabilityCP.send(player);
                    return;
                }

                // Reject enable / rank-up of a perk an addon restricts away from this player (a class
                // perk for a non-member, 2.4.0). Disabling stays allowed above, so a stale rank can
                // always be cleared.
                if (!com.otectus.runicskills.registry.ContentGateHooks.perkAvailable(player, perk)) {
                    SyncSkillCapabilityCP.send(player);
                    return;
                }

                // Validate target rank is within bounds
                if (this.targetRank > perk.getMaxRank()) {
                    SyncSkillCapabilityCP.send(player);
                    return;
                }

                // Validate skill level for the requested rank
                int requiredLevel = perk.getLevelForRank(this.targetRank);
                if (capability.getSkillLevel(perk.getSkill()) < requiredLevel) {
                    SyncSkillCapabilityCP.send(player);
                    return;
                }

                int currentRank = capability.getPerkRank(perk);

                // Global active-perk cap: only when enabling (going from 0 to 1+). 0 = unlimited.
                // Combines the flat maxActivePerks cap with the optional perksPerGlobalLevel scaled
                // cap (smaller non-zero wins) via RegistryPerks.effectivePerkCap.
                if (currentRank == 0 && !exemptFromBudget) {
                    int globalCap = RegistryPerks.effectivePerkCap(capability);
                    if (globalCap > 0 && RegistryPerks.countEnabledPerks(capability) >= globalCap) {
                        SyncSkillCapabilityCP.send(player);
                        return;
                    }
                }

                // Data-driven perk groups (mutual-exclusion / custom caps): only when enabling (0 -> 1+).
                if (currentRank == 0) {
                    PerkGroup blocking = PerkGroupManager.firstBlockingGroup(capability, this.perk);
                    if (blocking != null) {
                        SyncSkillCapabilityCP.send(player);
                        return;
                    }
                }

                // Perk-swap cooldown: only when enabling (0 -> 1+). Rank-ups and disables bypass.
                if (currentRank == 0) {
                    int cdTicks = com.otectus.runicskills.handler.HandlerCommonConfig.HANDLER.instance().perkSwapCooldownTicks;
                    if (cdTicks > 0 && capability.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) > 0) {
                        SyncSkillCapabilityCP.send(player);
                        return;
                    }
                }

                // Fire the public Forge Pre event (since 1.2.0). All built-in validation has passed
                // by this point; subscribers may add custom rules and cancel.
                if (MinecraftForge.EVENT_BUS.post(new PerkToggleEvent.Pre(player, perk, currentRank, this.targetRank, currentRank > 0, true))) {
                    SyncSkillCapabilityCP.send(player);
                    return;
                }

                capability.setPerkRank(perk, this.targetRank);

                // Start the swap cooldown only when a perk was just enabled from rank 0.
                if (currentRank == 0 && this.targetRank >= 1) {
                    int cdTicks = com.otectus.runicskills.handler.HandlerCommonConfig.HANDLER.instance().perkSwapCooldownTicks;
                    if (cdTicks > 0) capability.setCooldown(SkillCapability.COOLDOWN_PERK_SWAP, cdTicks);
                }

                // Fire the Post event after commit. Non-cancelable; observers only.
                MinecraftForge.EVENT_BUS.post(new PerkToggleEvent.Post(player, perk, currentRank, this.targetRank, currentRank > 0, true));

                SyncSkillCapabilityCP.send(player);
            }
        });
        context.setPacketHandled(true);
    }

    // Send with specific rank
    public static void send(Perk perk, int targetRank) {
        ServerNetworking.sendToServer(new TogglePerkSP(perk, targetRank));
    }

    // Legacy send for boolean toggle
    public static void send(Perk perk, boolean toggle) {
        ServerNetworking.sendToServer(new TogglePerkSP(perk, toggle));
    }
}

package com.otectus.runicskills.network.packet.common;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.common.util.PacketBounds;
import com.otectus.runicskills.common.util.PerkSwapCooldownMath;
import com.otectus.runicskills.event.PerkToggleEvent;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.network.PacketRateLimiter;
import com.otectus.runicskills.network.ServerNetworking;
import com.otectus.runicskills.network.packet.client.NoticeOverlayCP;
import com.otectus.runicskills.network.packet.client.SyncSkillCapabilityCP;
import com.otectus.runicskills.registry.ContentGateHooks;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.availability.Availability;
import com.otectus.runicskills.registry.availability.FeatureAvailability;
import com.otectus.runicskills.registry.perks.Perk;
import com.otectus.runicskills.registry.perks.PerkGroup;
import com.otectus.runicskills.registry.perks.PerkGroupManager;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class TogglePerkSP implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<TogglePerkSP> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, "toggle_perk_sp"));
    public static final StreamCodec<FriendlyByteBuf, TogglePerkSP> STREAM_CODEC =
            StreamCodec.ofMember(TogglePerkSP::toBytes, TogglePerkSP::new);

    private static final Set<UUID> IN_FLIGHT_TOGGLES = ConcurrentHashMap.newKeySet();

    @Override
    public CustomPacketPayload.Type<TogglePerkSP> type() {
        return TYPE;
    }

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

    public void handle(IPayloadContext context) {
        // Admission control first: a rate-limited packet does no work at all (RS-150). NeoForge runs
        // payload handlers on the main thread, so the work below runs here, once, not rescheduled.
        ServerPlayer player = ServerNetworking.sender(context);
        if (player == null || !PacketRateLimiter.allow(player, "toggle_perk", 2)) {
            return;
        }
        processToggle(player);
    }

    private void processToggle(ServerPlayer player) {
        if (!IN_FLIGHT_TOGGLES.add(player.getUUID())) {
            return;
        }
        try {
            SkillCapability capability = SkillCapability.get(player);
            if (capability == null) return;

            Perk perk = RegistryPerks.getPerk(this.perk);
            if (perk == null) return;

            if (this.targetRank < 0) {
                SyncSkillCapabilityCP.send(player);
                return;
            }

            // What is stored and what is in play differ for a perk that was suspended while its mod
            // was missing. Bringing it back is an ordinary activation, with every limit that implies.
            int storedRank = capability.getPerkRank(perk);
            int currentRank = capability.isPerkSuspended(perk) ? 0 : storedRank;

            // Disabling (rank 0) is always allowed — including for perks disabled via config or
            // dormant under an older integration profile, so players can clear a retained rank.
            // Ignore a 0 -> 0 no-op so repeated packets never fire duplicate Pre/Post transitions.
            if (this.targetRank == 0) {
                if (storedRank == 0) {
                    SyncSkillCapabilityCP.send(player);
                    return;
                }
                if (NeoForge.EVENT_BUS.post(new PerkToggleEvent.Pre(player, perk, storedRank, 0, true, false)).isCanceled()) {
                    SyncSkillCapabilityCP.send(player);
                    return;
                }
                capability.setPerkRank(perk, 0);
                NeoForge.EVENT_BUS.post(new PerkToggleEvent.Post(player, perk, storedRank, 0, true, false));
                SyncSkillCapabilityCP.send(player);
                return;
            }

            // Before the budget: "this does nothing here" is the more useful answer of the two.
            FeatureAvailability availability = Availability.of(perk);
            if (!availability.usable()) {
                sendNotice(player, availability.langKey(), availability.detail());
                SyncSkillCapabilityCP.send(player);
                return;
            }

            boolean exemptFromBudget = RegistryPerks.isBudgetExempt(perk);

            // Over-budget freeze (force-respec): if the player already holds more active perks
            // than the effective cap allows (e.g. after a config reload, skill-level loss, or a
            // perksPerGlobalLevel decrease), freeze ALL perk enable/rank-up until they respec.
            // Disabling is handled above and stays allowed; no perk data is altered or lost here.
            if (!exemptFromBudget && RegistryPerks.isOverPerkBudget(capability)) {
                sendNotice(player, "overlay.runicskills.perk_over_budget",
                        String.valueOf(RegistryPerks.countEnabledPerks(capability)),
                        String.valueOf(RegistryPerks.effectivePerkCap(capability)));
                SyncSkillCapabilityCP.send(player);
                return;
            }

            // Reject enable / rank-up of a perk an addon restricts away from this player (a class
            // perk for a non-member, 2.4.0). Disabling stays allowed above, so a stale rank can
            // always be cleared.
            if (!ContentGateHooks.perkAvailable(player, perk)) {
                sendNotice(player, "overlay.runicskills.perk_class_restricted");
                SyncSkillCapabilityCP.send(player);
                return;
            }

            // Validate target rank is within bounds and represents a real rank transition.
            if (this.targetRank > perk.getMaxRank() || this.targetRank == currentRank) {
                SyncSkillCapabilityCP.send(player);
                return;
            }

            // Validate skill level for the requested rank
            int requiredLevel = perk.getLevelForRank(this.targetRank);
            if (capability.getSkillLevel(perk.getSkill()) < requiredLevel) {
                SyncSkillCapabilityCP.send(player);
                return;
            }

            // Global active-perk cap: only when enabling (going from 0 to 1+). 0 = unlimited.
            // Combines the flat maxActivePerks cap with the optional perksPerGlobalLevel scaled
            // cap (smaller non-zero wins) via RegistryPerks.effectivePerkCap.
            if (currentRank == 0 && !exemptFromBudget) {
                int globalCap = RegistryPerks.effectivePerkCap(capability);
                int activeCount = RegistryPerks.countEnabledPerks(capability);
                if (globalCap > 0 && activeCount >= globalCap) {
                    sendNotice(player, "overlay.runicskills.perk_cap_reached",
                            String.valueOf(activeCount),
                            String.valueOf(globalCap));
                    SyncSkillCapabilityCP.send(player);
                    return;
                }
            }

            // Data-driven perk groups (mutual-exclusion / custom caps): only when enabling (0 -> 1+).
            // Budget exemption does not bypass mutual-exclusion groups.
            if (currentRank == 0) {
                PerkGroup blocking = PerkGroupManager.firstBlockingGroup(capability, this.perk);
                if (blocking != null) {
                    String customKey = blocking.messageKey();
                    if (customKey != null && !customKey.isBlank()) {
                        sendNotice(player, customKey);
                    } else {
                        sendNotice(player, "overlay.runicskills.perk_group_blocked",
                                String.valueOf(blocking.maxActive()));
                    }
                    SyncSkillCapabilityCP.send(player);
                    return;
                }
            }

            // Perk-swap cooldown: only when enabling (0 -> 1+). Rank-ups and disables bypass.
            // Budget exemption for ParCool is NOT cooldown exemption.
            int configuredSwapTicks = PerkSwapCooldownMath.clampConfiguredTicks(
                    HandlerCommonConfig.HANDLER.instance().perkSwapCooldownTicks);
            int rawSwapRemaining = capability.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP);
            if (configuredSwapTicks <= 0 && rawSwapRemaining > 0) {
                capability.setCooldown(SkillCapability.COOLDOWN_PERK_SWAP, 0);
                rawSwapRemaining = 0;
            }
            if (PerkSwapCooldownMath.blocksTransition(currentRank, this.targetRank, configuredSwapTicks, rawSwapRemaining)) {
                int effectiveRemaining = PerkSwapCooldownMath.effectiveRemainingTicks(rawSwapRemaining, configuredSwapTicks);
                sendNotice(player, "overlay.runicskills.perk_swap_cooldown",
                        String.valueOf(PerkSwapCooldownMath.remainingSecondsCeil(effectiveRemaining)),
                        String.valueOf(PerkSwapCooldownMath.remainingSecondsCeil(configuredSwapTicks)));
                SyncSkillCapabilityCP.send(player);
                return;
            }

            // Fire the public NeoForge Pre event (since 1.2.0). All built-in validation has passed
            // by this point; subscribers may add custom rules and cancel.
            if (NeoForge.EVENT_BUS.post(new PerkToggleEvent.Pre(player, perk, currentRank, this.targetRank, currentRank > 0, true)).isCanceled()) {
                SyncSkillCapabilityCP.send(player);
                return;
            }

            // Re-check class and disable gates after Pre in case an addon subscriber mutated class state.
            if (RegistryPerks.isDisabled(perk) || !ContentGateHooks.perkAvailable(player, perk)) {
                SyncSkillCapabilityCP.send(player);
                return;
            }

            capability.setPerkRank(perk, this.targetRank);

            // Start the swap cooldown only when a perk was just committed from rank 0 -> 1+.
            if (PerkSwapCooldownMath.startsCooldownOnCommit(currentRank, this.targetRank, configuredSwapTicks)) {
                capability.setCooldown(SkillCapability.COOLDOWN_PERK_SWAP, configuredSwapTicks);
            }

            // Fire the Post event after commit. Non-cancelable; observers only.
            NeoForge.EVENT_BUS.post(new PerkToggleEvent.Post(player, perk, currentRank, this.targetRank, currentRank > 0, true));

            SyncSkillCapabilityCP.send(player);
        } finally {
            IN_FLIGHT_TOGGLES.remove(player.getUUID());
        }
    }

    private static void sendNotice(ServerPlayer player, String key, String... args) {
        if (PacketRateLimiter.allow(player, "toggle_perk_notice", 10)) {
            NoticeOverlayCP.send(player, key, args);
        }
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

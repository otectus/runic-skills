package com.otectus.runicskills.client.network;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.client.gui.OverlayGuardGui;
import com.otectus.runicskills.client.gui.OverlayNoticeGui;
import com.otectus.runicskills.client.gui.OverlaySkillGui;
import com.otectus.runicskills.client.gui.OverlayTitleGui;
import com.otectus.runicskills.client.integration.tide.TideJournalScreen;
import com.otectus.runicskills.client.tooltip.StackRequirementTooltip;
import com.otectus.runicskills.client.vfx.PowerProcVfxManager;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.handler.HandlerConfigClient;
import com.otectus.runicskills.network.ClientboundDispatch;
import com.otectus.runicskills.network.packet.client.*;
import com.otectus.runicskills.registry.RegistryTitles;
import com.otectus.runicskills.registry.title.Title;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Every clientbound payload's client-side handling, installed by the client entrypoint into
 * {@link ClientboundDispatch}.
 *
 * <p>The payload classes themselves are common code (the dedicated server loads them to register and
 * encode them), so they name no client class. Payloads whose handling is side-neutral keep it in their
 * own {@code handle}; the ones that touch the client's GUI, player or level are handled here. Handlers
 * already run on the client main thread, so nothing is re-enqueued.
 */
public final class ClientPayloadHandlers {
    private ClientPayloadHandlers() {}

    public static void install() {
        ClientboundDispatch.install(ClientPayloadHandlers::handle);
    }

    static void handle(CustomPacketPayload payload, IPayloadContext context) {
        switch (payload) {
            case ConfigSyncCP p -> p.handle(context);
            case SyncSkillCapabilityCP p -> p.handle(context);
            case PerkGroupsSyncCP p -> p.handle(context);
            case PowerOverridesSyncCP p -> p.handle(context);
            case IntegrationStatusCP p -> p.handle(context);
            case SkillVisualsSyncCP p -> p.handle(context);
            case SkillOverlayCP p -> OverlaySkillGui.showWarning(p.skill());
            case NoticeOverlayCP p -> notice(p);
            case TitleOverlayCP p -> title(p);
            case PlayerMessagesCP p -> playerMessage(p);
            case GuardStateCP p -> OverlayGuardGui.accept(p);
            case TitansGripSyncCP p -> titansGrip(p);
            case FeatureAvailabilityCP p -> p.handle(context);
            case PowerProcCP p -> powerProc(p);
            case StackRequirementsCP p -> StackRequirementTooltip.accept(p);
            case TideJournalCP p -> TideJournalScreen.accept(p.request(), p.page());
            default -> RunicSkills.getLOGGER().warn("No client handler for payload {}", payload.type().id());
        }
    }

    private static void notice(NoticeOverlayCP packet) {
        String[] args = packet.args();
        Object[] resolved = new Object[args.length];
        for (int i = 0; i < args.length; i++) resolved[i] = Component.translatable(args[i]);
        OverlayNoticeGui.show(Component.translatable(packet.key(), resolved));
    }

    private static void title(TitleOverlayCP packet) {
        Title title = RegistryTitles.getTitle(packet.title());
        // A title id this client does not know resolves to null. Enqueuing that null wedged the overlay
        // permanently: OverlayTitleGui#render dereferenced it and threw before reaching the dequeue, so
        // the same NPE recurred every frame and every legitimately earned title afterwards queued up
        // behind it. Titles are registered from each side's own titles.json5, which is not part of the
        // login handshake, so an unknown id is ordinary server customisation (RS-022).
        if (title == null) {
            RunicSkills.getLOGGER().debug(
                    "Ignoring title overlay for unknown title '{}' — this client has no such title registered.",
                    packet.title());
            return;
        }
        OverlayTitleGui.list.enqueue(title);
        OverlayTitleGui.showWarning();
    }

    private static void playerMessage(PlayerMessagesCP packet) {
        LocalPlayer localPlayer = Minecraft.getInstance().player;
        // The player can be gone by the time this runs (world unload / fast respawn).
        if (localPlayer == null) return;
        String message = packet.message();
        if (message.equals("overlay.perk.runicskills.lucky_drop") && HandlerConfigClient.showLuckyDropPerkOverlay.get()) {
            localPlayer.displayClientMessage(Component.translatable(message, packet.amount()), true);
        } else if ((message.equals("overlay.perk.runicskills.critical_roll_1") || message.equals("overlay.perk.runicskills.critical_roll_6"))
                && HandlerConfigClient.showCriticalRollPerkOverlay.get()) {
            localPlayer.displayClientMessage(Component.translatable(message, packet.amount()), true);
        }
    }

    /**
     * Applies a remote player's Titan's Grip flag to that player's client-side capability, or drops
     * the packet. The level (world unload), the entity (left tracking range in the same tick, or its
     * id recycled) and the capability can each legitimately be absent; none of them is an error.
     */
    private static void titansGrip(TitansGripSyncCP packet) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return;
        Entity entity = client.level.getEntity(packet.entityId());
        if (!(entity instanceof Player player)) return;
        SkillCapability capability = SkillCapability.get(player);
        if (capability == null) return;
        capability.setRemoteTitansGrip(packet.held());
    }

    /** Presentation only: a failed effect must never take down the client's network handling. */
    private static void powerProc(PowerProcCP packet) {
        try {
            PowerProcVfxManager.accept(packet);
        } catch (Throwable t) {
            RunicSkills.getLOGGER().debug("Power proc presentation failed: {}", t.toString());
        }
    }
}

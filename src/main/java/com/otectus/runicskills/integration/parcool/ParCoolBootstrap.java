package com.otectus.runicskills.integration.parcool;

import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.event.PerkToggleEvent;
import com.otectus.runicskills.integration.ParCoolActionCatalog;
import com.otectus.runicskills.integration.ParCoolCompatibilityStatus;
import com.otectus.runicskills.integration.ParCoolPresence;
import com.otectus.runicskills.network.packet.client.NoticeOverlayCP;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.perks.Perk;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * ParCool 3.4.3.3 and 4.0.2.0 integration bootstrap, loaded reflectively via
 * {@code RunicSkills.tryLoadIntegration} only when {@link ParCoolPresence#isSupported()} is true.
 *
 * <p>Contains no direct {@code com.alrex} imports so it loads cleanly on both v3 and v4 profiles.
 * Enforces tree prerequisites on {@link PerkToggleEvent.Pre} and cascades explicit parent disables
 * to descendant perks on {@link PerkToggleEvent.Post}.
 */
public class ParCoolBootstrap {

    public ParCoolBootstrap() {
        ParCoolPresence.Profile profile = ParCoolPresence.profile();
        if (profile == ParCoolPresence.Profile.V4_VERIFIED) {
            ParCoolCompatibilityStatus.publish(
                    ParCoolCompatibilityStatus.State.V4_VERIFIED,
                    ParCoolCompatibilityStatus.V4_ACTIVE_NOTE);
        } else if (profile == ParCoolPresence.Profile.V3_VERIFIED) {
            ParCoolCompatibilityStatus.publish(
                    ParCoolCompatibilityStatus.State.V3_VERIFIED,
                    ParCoolCompatibilityStatus.V3_ACTIVE_NOTE);
        }
    }

    @SubscribeEvent
    public void onPerkTogglePre(PerkToggleEvent.Pre event) {
        if (event.getEntity() == null || event.getEntity().level().isClientSide()) return;
        if (event.wasEnabled() || !event.isEnabled()) return;

        Perk perk = event.getPerk();
        if (perk == null || !ParCoolActionCatalog.isParCoolPerk(perk.getName())) return;

        // Dormant v4-only actions (such as parcool_castaway on 3.4.3.3) cannot be activated on v3.
        if (!ParCoolPresence.isActionPerkSupported(perk.getName())) {
            event.setCanceled(true);
            return;
        }

        if (!ParCoolActionCatalog.prerequisitesEnforced()) return;

        Perk missing = ParCoolActionCatalog.missingPrerequisitePerk(event.getEntity(), perk);
        if (missing != null) {
            event.setCanceled(true);
            NoticeOverlayCP.send(event.getEntity(), "overlay.runicskills.parcool.requires_prerequisite", missing.getKey());
        }
    }

    @SubscribeEvent
    public void onPerkTogglePost(PerkToggleEvent.Post event) {
        if (event.getEntity() == null || event.getEntity().level().isClientSide()) return;
        if (!event.wasEnabled() || event.isEnabled()) return;

        if (!ParCoolActionCatalog.prerequisitesEnforced()) return;

        Perk perk = event.getPerk();
        if (perk == null || !ParCoolActionCatalog.isParCoolPerk(perk.getName())) return;

        SkillCapability capability = SkillCapability.get(event.getEntity());
        if (capability == null) return;

        for (String descendantId : ParCoolActionCatalog.descendantPerkIds(perk.getName())) {
            Perk descendant = RegistryPerks.getPerk(descendantId);
            if (descendant != null && capability.getPerkRank(descendant) > 0) {
                capability.setPerkRank(descendant, 0);
            }
        }
    }
}

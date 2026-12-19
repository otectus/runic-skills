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
 * ParCool 4.x integration bootstrap, loaded reflectively via {@code RunicSkills.tryLoadIntegration}
 * only when {@link ParCoolPresence#isSkillTreeSupported()} is true.
 *
 * <p>Handles tree prerequisite enforcement on {@link PerkToggleEvent.Pre} and cascading disable of
 * descendant perks on {@link PerkToggleEvent.Post}.
 */
public class ParCoolBootstrap {

    public ParCoolBootstrap() {
        // describe() re-derives ACTIVE / DISABLED_BY_CONFIG from the live config on every call.
        ParCoolCompatibilityStatus.publish(
                ParCoolCompatibilityStatus.State.ACTIVE, ParCoolCompatibilityStatus.ACTIVE_NOTE);
    }

    @SubscribeEvent
    public void onPerkTogglePre(PerkToggleEvent.Pre event) {
        if (event.getEntity() == null || event.getEntity().level().isClientSide()) return;
        if (event.wasEnabled() || !event.isEnabled()) return;

        if (!ParCoolActionCatalog.prerequisitesEnforced()) return;

        Perk perk = event.getPerk();
        if (perk == null || !ParCoolActionCatalog.isParCoolPerk(perk.getName())) return;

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

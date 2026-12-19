package com.otectus.runicskills.integration.parcool;

import com.alrex.parcool.ParCool;
import com.alrex.parcool.api.action.ActionEntry;
import com.alrex.parcool.common.Parkourability;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.ParCoolActionCatalog;
import com.otectus.runicskills.integration.ParCoolPresence;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;

/**
 * Runtime bridge called by the ParCool mixins.
 *
 * <p>Lives in {@code integration/parcool/} so {@code com.alrex} types never enter common code.
 * Reads configuration live on every call so {@code /skillsreload} takes effect in both directions.
 */
public final class ParCoolActionBridge {

    private ParCoolActionBridge() {
    }

    public static boolean isSkillTreeDisabled() {
        return ParCoolPresence.isSkillTreeSupported()
                && HandlerCommonConfig.HANDLER.instance().enableParCoolIntegration;
    }

    /**
     * Returns whether ParCool is currently configured to use its native stamina pool
     * ({@code parcool:parcool}). Modes such as {@code parcool:hunger} or {@code parcool:none}
     * ignore {@code MAX_STAMINA} and {@code STAMINA_RECOVERY}.
     */
    public static boolean usesParCoolStamina() {
        try {
            var serverConfig = ParCool.getConfig().server();
            if (serverConfig == null) return true;
            ResourceLocation typeId = serverConfig.getStaminaTypeID();
            if (typeId == null) return true;
            return com.alrex.parcool.common.stamina.StaminaTypes.PARCOOL_STAMINA.id().equals(typeId);
        } catch (RuntimeException | LinkageError ignored) {
            return true;
        }
    }

    /**
     * Evaluates whether {@code actionEntry} is learned via Runic Skills.
     *
     * <p>Once the integration owns ParCool's Skill Tree, native learning is unreachable: the tree UI
     * is hidden and {@code ActionCapabilities.unlock} is cancelled. So every answer in that state
     * comes from here, and falling through to ParCool's own capability bits would lock each
     * learnable action for good. With {@code enableParCoolActionGating} off, the Runic perks are
     * disabled too, so nothing gates the actions and all of them count as learned.
     *
     * @return {@code Boolean.TRUE}/{@code Boolean.FALSE} to override ParCool's {@code learned()},
     *         or {@code null} to fall through to ParCool's native logic when the integration is off.
     */
    @Nullable
    public static Boolean overrideLearned(@Nullable Parkourability parkourability, @Nullable ActionEntry<?> actionEntry) {
        if (!isSkillTreeDisabled()) return null;
        if (parkourability == null || actionEntry == null) return null;
        if (!HandlerCommonConfig.HANDLER.instance().enableParCoolActionGating) return Boolean.TRUE;
        if (!actionEntry.option().needLearning()) return Boolean.TRUE;

        try {
            var serverConfig = ParCool.getConfig().server();
            if (serverConfig != null) {
                // ParCool's own "enable_skill_tree = false" means every action is available without
                // learning; honour it exactly like the per-action need_learning switch below.
                if (!serverConfig.enableSkillTree.get()) {
                    return Boolean.TRUE;
                }
                var actionValue = serverConfig.get(actionEntry);
                if (actionValue != null && actionValue.needLearning() != null && !actionValue.needLearning().get()) {
                    return Boolean.TRUE;
                }
            }
        } catch (RuntimeException ignored) {
        }

        ResourceLocation id = actionEntry.id();
        if (id == null || !ParCoolPresence.MOD_ID.equals(id.getNamespace())) {
            // Third-party ParCool addon actions are left usable while ParCool's SkillTree UI is disabled.
            return Boolean.TRUE;
        }

        ParCoolActionCatalog.Entry entry = ParCoolActionCatalog.byActionPath(id.getPath());
        if (entry == null) {
            return Boolean.TRUE;
        }

        boolean enforcePrereqs = HandlerCommonConfig.HANDLER.instance().parcoolEnforceSkillTreePrerequisites;
        return ParCoolActionCatalog.isActionUnlocked(parkourability.player(), entry, enforcePrereqs);
    }
}

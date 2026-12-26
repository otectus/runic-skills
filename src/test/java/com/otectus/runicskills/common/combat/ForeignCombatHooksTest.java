package com.otectus.runicskills.common.combat;

import com.otectus.runicskills.common.actions.ActionOrigin;
import com.otectus.runicskills.common.actions.RunicActionContext;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ForeignCombatHooksTest {

    @AfterEach
    void cleanup() {
        ForeignCombatHooks.installBridge(null);
        ForeignCombatHooks.installExtraStackGate(null);
    }

    @Test
    void runicActionContextDeduplicatesNestedClaimsWhenNoForeignBridgeInstalled() {
        UUID actor = UUID.randomUUID();
        try (RunicActionContext.Scope root = RunicActionContext.push(ActionOrigin.MELEE, actor)) {
            assertTrue(RunicActionContext.claim("combat:cleave"));
            try (RunicActionContext.Scope child = RunicActionContext.push(ActionOrigin.MELEE, actor)) {
                assertFalse(RunicActionContext.claim("combat:cleave"),
                        "Second target inside same root swing must not re-claim primary swing proc");
                assertTrue(RunicActionContext.claim("combat:limit_breaker"),
                        "Different primary swing proc in same swing remains independently claimable once");
            }
        }
    }

    @Test
    void extraStackGateDefaultsToAllowAndRespectsInstalledPredicate() {
        assertTrue(ForeignCombatHooks.checkExtraStackGate(null, null, false));

        Set<Boolean> observedNotifyFlags = new HashSet<>();
        ForeignCombatHooks.installExtraStackGate((player, stack, notify) -> {
            observedNotifyFlags.add(notify);
            return false;
        });

        // Null player/stack guard still short-circuits before calling installed predicate
        assertTrue(ForeignCombatHooks.checkExtraStackGate(null, null, true));
        assertTrue(observedNotifyFlags.isEmpty());
    }

    @Test
    void bridgeInstallationAndRemovalAreClean() {
        assertNull(ForeignCombatHooks.bridge());
        assertFalse(ForeignCombatHooks.isForeignMelee(null));

        ForeignCombatHooks.CombatBridge stub = new ForeignCombatHooks.CombatBridge() {
            @Override public boolean isActive() { return true; }
            @Override public boolean isForeignMeleeSource(@Nullable DamageSource source) { return source == null; }
            @Override public @Nullable ItemStack resolveUsedStack(Player player, @Nullable DamageSource source) { return null; }
            @Override public boolean claimPrimarySwing(Player player, @Nullable DamageSource source, String effectKey) { return false; }
            @Override public boolean isInForeignAttack(Player player) { return true; }
            @Override public boolean claimCurrentPlayerSwing(Player player, String effectKey) { return false; }
        };
        ForeignCombatHooks.installBridge(stub);
        assertSame(stub, ForeignCombatHooks.bridge());
        assertTrue(ForeignCombatHooks.isForeignMelee(null));

        ForeignCombatHooks.installBridge(null);
        assertFalse(ForeignCombatHooks.isForeignMelee(null));
    }
}

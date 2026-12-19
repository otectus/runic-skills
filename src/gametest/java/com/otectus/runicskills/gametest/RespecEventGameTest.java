package com.otectus.runicskills.gametest;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.event.RespecEvent;
import com.otectus.runicskills.registry.RegistrySkills;
import com.otectus.runicskills.registry.skill.Skill;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * {@code /respec} posts {@link RespecEvent} once, after the reset has been committed (2.4.0), and a
 * subscriber's restoration survives into the finished state — the contract a class layer relies on
 * to give back its starting levels.
 */
@GameTestHolder(RunicSkills.MOD_ID)
@PrefixGameTestTemplate(false)
public class RespecEventGameTest {

    private static final String EMPTY = "empty";

    @GameTest(template = EMPTY)
    public static void respecPostsTheEventAfterTheReset(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.onlineServerPlayer(helper, "respec_event");
        try {
            SkillCapability capability = SkillCapability.get(player);
            if (capability == null) throw new GameTestAssertException("player has no skill capability");
            Skill strength = RegistrySkills.getSkill("strength");
            capability.setSkillLevel(strength, 12);

            UUID owner = player.getUUID();
            AtomicInteger fired = new AtomicInteger();
            AtomicInteger levelSeen = new AtomicInteger(-1);
            Consumer<RespecEvent> listener = event -> {
                if (!event.getEntity().getUUID().equals(owner)) return;
                fired.incrementAndGet();
                levelSeen.set(capability.getSkillLevel(strength));
                // A subscriber restoring a grant, as a class layer does.
                capability.setSkillLevel(strength, 8);
            };
            NeoForge.EVENT_BUS.addListener(listener);
            try {
                MinecraftServer server = helper.getLevel().getServer();
                com.otectus.runicskills.gametest.GameTestHolders.command(server, 
                        server.createCommandSourceStack(), "respec " + player.getGameProfile().getName());
            } finally {
                NeoForge.EVENT_BUS.unregister(listener);
            }

            if (fired.get() != 1) {
                throw new GameTestAssertException("RespecEvent fired " + fired.get() + " times, expected 1");
            }
            if (levelSeen.get() != 1) {
                throw new GameTestAssertException("RespecEvent fired before the reset: strength was "
                        + levelSeen.get());
            }
            if (capability.getSkillLevel(strength) != 8) {
                throw new GameTestAssertException("a subscriber's restoration did not survive the respec");
            }
        } finally {
            MockPlayers.logOut(player);
        }
        helper.succeed();
    }
}

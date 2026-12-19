package com.otectus.runicskills.gametest;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.registry.RegistryCapabilities;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;


/**
 * Behavioural coverage for the capability lifecycle (RS10-003).
 *
 * <p>1.9.0 fixed a bug that wiped every player's progression on death, and shipped with the release
 * note "Not verified in a running game." The only test guarding it was a source-scanning invariant
 * whose own comment asked for this file. The bug was not a wrong value — {@code PlayerEvent.Clone}
 * never copied anything, because the shared {@code LazyOptional} had been irreversibly invalidated
 * when the old entity was discarded, so {@code ifPresent} silently no-opped and the blank
 * attach-time capability was written over the player's real save on the next autosave. Every
 * assertion below is therefore about the whole capability, not one field.
 *
 * <p>These drive {@code PlayerEvent.Clone} directly rather than staging a real death. That is the
 * same event, posted on the same bus, carrying the same two entities that {@code PlayerList#respawn}
 * and {@code changeDimension} construct — and it is testable without a client connection, which a
 * scripted death is not. The manual client smoke matrix still covers a real death and a real End
 * exit before release.
 */
@GameTestHolder(RunicSkills.MOD_ID)
@PrefixGameTestTemplate(false)
public class PlayerLifecycleGameTest {

    /**
     * Our own empty template, at {@code data/runicskills/structure/empty.nbt}.
     *
     * <p>Not {@code forge:empty3x3x3}: Forge namespaces every {@code @GameTest} template with the
     * holder's mod id, so any value containing a colon resolves as
     * {@code runicskills:forge:empty3x3x3} and throws {@code ResourceLocationException} before a
     * single test runs. A template can only be loaded from resources as binary {@code .nbt} —
     * {@code .snbt} is read only from a run-directory folder under the {@code minecraft}
     * namespace — so the file is generated rather than hand-written.
     */
    private static final String EMPTY = "empty";

    // -- Helpers -------------------------------------------------------------------------------

    /**
     * Builds a server player that is attached to the world and has somewhere to send packets.
     *
     * <p>Runic's own clone handling would be happy without a connection — capabilities are attached
     * in the {@code Entity} constructor, and it only touches capabilities, attributes, titles and
     * health. But {@link #fireClone} posts the event on the real bus, so every other mod on the
     * classpath handles it too, and some of them answer a clone by sending the player a packet:
     * Ars Nouveau's {@code CapabilityRegistry$EventHandler.playerClone} calls
     * {@code sendToPlayerClient} unconditionally and dies on a null {@code connection}. That is not
     * a defect in either mod, and it is not something these tests are entitled to have an opinion
     * about — the event is genuinely fired on real players in production.
     *
     * <p>So the player gets {@code MockPlayers}' in-memory packet sink, exactly as
     * {@code TinkerFixtures.connectedPlayer} already does for the same reason one package over. The
     * player is otherwise identical, and nothing these tests assert changes.
     */
    private static ServerPlayer newPlayer(GameTestHelper helper, String name) {
        return MockPlayers.connectedServerPlayer(helper, name);
    }

    private static SkillCapability capabilityOf(GameTestHelper helper, ServerPlayer player, String who) {
        return java.util.Optional.ofNullable(SkillCapability.get(player))
                .orElseThrow(() -> new GameTestAssertException(
                        who + " has no Runic Skills attachment"));
    }

    /**
     * Posts the clone event as NeoForge does on respawn and on dimension change. NeoForge 1.21.1 has
     * no capability invalidation step any more (the state is an attachment owned by each entity), so
     * the event is the whole of it; NeoForge's own listener copies serializable attachments on a
     * non-death clone, and Runic Skills' copies on death.
     */
    private static void fireClone(ServerPlayer oldPlayer, ServerPlayer newPlayer, boolean wasDeath) {
        NeoForge.EVENT_BUS.post(new PlayerEvent.Clone(newPlayer, oldPlayer, wasDeath));
    }

    private static void assertSameCapability(SkillCapability expected, SkillCapability actual, String context) {
        String difference = CapabilityFixtures.difference(expected, actual);
        if (difference != null) {
            throw new GameTestAssertException(context + " — " + difference);
        }
    }

    private static void assertProgressionSurvivesClone(GameTestHelper helper, boolean wasDeath) {
        ServerPlayer oldPlayer = newPlayer(helper, wasDeath ? "clone_death_old" : "clone_dim_old");
        ServerPlayer newPlayer = newPlayer(helper, wasDeath ? "clone_death_new" : "clone_dim_new");

        SkillCapability before = capabilityOf(helper, oldPlayer, "the outgoing player");
        CapabilityFixtures.populate(before);
        // Snapshot the expected contents independently of the live object, so a clone that aliases
        // the old capability rather than copying it cannot make the comparison pass trivially.
        SkillCapability expected = new SkillCapability();
        expected.deserializeNBT(before.serializeNBT());

        fireClone(oldPlayer, newPlayer, wasDeath);

        SkillCapability after = capabilityOf(helper, newPlayer, "the incoming player");
        assertSameCapability(expected, after,
                (wasDeath ? "death" : "dimension change") + " lost or altered progression");
        helper.succeed();
    }

    // -- Clone paths ---------------------------------------------------------------------------

    /**
     * The respawn path. {@code keepInventory} does not change it: Forge fires the same clone event
     * either way, and Runic progression is not inventory, so it must survive both settings
     * identically.
     */
    @GameTest(template = EMPTY)
    public static void deathClonePreservesAllProgression(GameTestHelper helper) {
        assertProgressionSurvivesClone(helper, true);
    }

    /** The dimension-change path: Nether and End travel, and the End exit portal's return trip. */
    @GameTest(template = EMPTY)
    public static void dimensionClonePreservesAllProgression(GameTestHelper helper) {
        assertProgressionSurvivesClone(helper, false);
    }

    /**
     * The two entities must own separate state afterwards. An "optimisation" that copies the
     * reference instead of the contents would pass the equality test above and then let a discarded
     * entity's autosave overwrite the live player.
     */
    @GameTest(template = EMPTY)
    public static void clonedProgressionIsIndependentlyMutable(GameTestHelper helper) {
        ServerPlayer oldPlayer = newPlayer(helper, "independent_old");
        ServerPlayer newPlayer = newPlayer(helper, "independent_new");

        SkillCapability before = capabilityOf(helper, oldPlayer, "the outgoing player");
        CapabilityFixtures.populate(before);
        fireClone(oldPlayer, newPlayer, true);

        SkillCapability after = capabilityOf(helper, newPlayer, "the incoming player");
        if (after == before) {
            throw new GameTestAssertException(
                    "the clone shared the outgoing player's capability instance instead of copying it");
        }

        String probe = before.skillLevel.keySet().stream().findFirst().orElseThrow(
                () -> new GameTestAssertException("no skills are registered; the fixture is vacuous"));
        int originalValue = before.skillLevel.get(probe);
        after.skillLevel.put(probe, originalValue + 11);

        if (before.skillLevel.get(probe) != originalValue) {
            throw new GameTestAssertException(
                    "writing to the new player's capability also changed the old player's");
        }
        helper.succeed();
    }

    // -- Attachment invariants (the Forge line's LazyOptional ones) ---------------------------------------------------------------

    /**
     * RS-007, attachment form: the respawned player's state must be its own copy, so nothing that
     * kept a reference to the discarded entity's state can keep writing the live player's progression.
     */
    @GameTest(template = EMPTY)
    public static void previouslyIssuedStateIsNotSharedWithTheClone(GameTestHelper helper) {
        ServerPlayer oldPlayer = newPlayer(helper, "stale_old");
        ServerPlayer newPlayer = newPlayer(helper, "stale_new");

        SkillCapability issuedEarly = capabilityOf(helper, oldPlayer, "the outgoing player");
        CapabilityFixtures.populate(issuedEarly);

        fireClone(oldPlayer, newPlayer, true);

        SkillCapability live = capabilityOf(helper, newPlayer, "the respawned player");
        if (live == issuedEarly) {
            throw new GameTestAssertException(
                    "the respawned player shares the discarded entity's state object; holders would keep "
                    + "writing the live player's progression (RS-007)");
        }
        assertSameCapability(issuedEarly, live, "death clone");
        helper.succeed();
    }

    /**
     * The other half of the same invariant, attachment form: the state must survive the player's own
     * save and load, which is what a relog, a dimension change through disk and a server restart all
     * reduce to. The Forge line asserted the same thing through {@code invalidateCaps()} and
     * {@code reviveCaps()}, which no longer exist.
     */
    @GameTest(template = EMPTY)
    public static void attachmentSurvivesTheOwnersSaveAndLoad(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper, "revive_probe");

        SkillCapability live = capabilityOf(helper, player, "a freshly created player");
        CapabilityFixtures.populate(live);
        CompoundTag saved = player.saveWithoutId(new CompoundTag());

        ServerPlayer reloaded = newPlayer(helper, "revive_probe_reloaded");
        reloaded.load(saved);
        assertSameCapability(live, capabilityOf(helper, reloaded, "the reloaded player"), "save and load");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void nbtRoundTripIsExactAndRetainsUnknownKeys(GameTestHelper helper) {
        CompoundTag saved = CapabilityFixtures.populatedNbtWithOrphan();

        SkillCapability loaded = new SkillCapability();
        loaded.deserializeNBT(saved);
        CompoundTag rewritten = loaded.serializeNBT();

        if (!rewritten.contains(CapabilityFixtures.ORPHAN_KEY)) {
            throw new GameTestAssertException(
                    "an unrecognised key was dropped on the first save; removing a mod for one "
                    + "session would permanently destroy its player data (RS-006)");
        }
        if (!saved.equals(rewritten)) {
            throw new GameTestAssertException("save -> load -> save was not exact: "
                    + "expected " + saved + ", got " + rewritten);
        }

        // Loading the already-normalised data again must be a no-op, or every login would keep
        // rewriting the same file (RS10-017).
        SkillCapability reloaded = new SkillCapability();
        reloaded.deserializeNBT(rewritten);
        if (!rewritten.equals(reloaded.serializeNBT())) {
            throw new GameTestAssertException("a second load changed the data again; sanitation is not idempotent");
        }
        helper.succeed();
    }

    /**
     * Fake players are machines, not people: attaching progression to them would give every
     * automation block a skill tree, and any of them could then trip a per-player reconciliation
     * path. The attach handler excludes them explicitly.
     */
    @GameTest(template = EMPTY)
    public static void fakePlayersGetNoCapability(GameTestHelper helper) {
        FakePlayer fake = FakePlayerFactory.getMinecraft(helper.getLevel());
        if (com.otectus.runicskills.common.capability.SkillCapability.get(fake) != null) {
            throw new GameTestAssertException(
                    "a FakePlayer was given a Runic Skills capability; automation would carry "
                    + "progression and enter per-player reconciliation paths");
        }
        helper.succeed();
    }
}

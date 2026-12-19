package com.otectus.runicskills.gametest;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.network.packet.common.AdjustPassiveSP;
import com.otectus.runicskills.network.packet.common.InspectStackSP;
import com.otectus.runicskills.network.packet.common.OpenEnderChestSP;
import com.otectus.runicskills.network.packet.common.PowerEquipSP;
import com.otectus.runicskills.network.packet.common.SetPlayerTitleSP;
import com.otectus.runicskills.network.packet.common.SkillLevelUpSP;
import com.otectus.runicskills.network.packet.common.TideJournalSP;
import com.otectus.runicskills.network.packet.common.TogglePerkSP;
import com.otectus.runicskills.registry.RegistryPassives;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistryPowers;
import com.otectus.runicskills.registry.RegistrySkills;
import com.otectus.runicskills.registry.RegistryTitles;
import com.otectus.runicskills.registry.perks.Perk;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * What a hostile client can put on the wire for each of the eight serverbound payloads.
 *
 * <p>The Forge line's {@code PacketBoundsGameTest} covered the Tinkers' and Immersive packets, which
 * this edition omits; this is the same discipline applied to the payloads that remain. Every stream
 * below is one a modified client could send, and each must either decode to exactly what an honest
 * client wrote or fail to decode: a truncated stream, an over-long or malformed id and an
 * out-of-range number never become a request. Requests that do decode but ask for something the
 * player cannot have change nothing.
 */
@GameTestHolder(RunicSkills.MOD_ID)
@PrefixGameTestTemplate(false)
public class PayloadBoundsGameTest {
    private static final String EMPTY = "empty";

    private record Sample<T>(String name, StreamCodec<FriendlyByteBuf, T> codec, T value) {}

    private static List<Sample<?>> samples() {
        List<Sample<?>> samples = new ArrayList<>();
        samples.add(new Sample<>("SkillLevelUpSP", SkillLevelUpSP.STREAM_CODEC, new SkillLevelUpSP(RegistrySkills.getSkill("strength"))));
        samples.add(new Sample<>("AdjustPassiveSP", AdjustPassiveSP.STREAM_CODEC, new AdjustPassiveSP(RegistryPassives.getCachedValues().get(0), 3)));
        samples.add(new Sample<>("TogglePerkSP", TogglePerkSP.STREAM_CODEC, new TogglePerkSP(RegistryPerks.getCachedValues().get(0), 1)));
        samples.add(new Sample<>("SetPlayerTitleSP", SetPlayerTitleSP.STREAM_CODEC, new SetPlayerTitleSP(RegistryTitles.getCachedValues().get(0))));
        samples.add(new Sample<>("PowerEquipSP", PowerEquipSP.STREAM_CODEC, new PowerEquipSP(RegistryPowers.getCachedValues().get(0), true)));
        samples.add(new Sample<>("InspectStackSP", InspectStackSP.STREAM_CODEC, new InspectStackSP(3, 12, 99L)));
        samples.add(new Sample<>("TideJournalSP", TideJournalSP.STREAM_CODEC,
                new TideJournalSP(7, ResourceLocation.fromNamespaceAndPath("tide", "trout"), 2, 1, true)));
        return samples;
    }

    private static <T> byte[] encode(StreamCodec<FriendlyByteBuf, T> codec, T value) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            codec.encode(buffer, value);
            byte[] bytes = new byte[buffer.readableBytes()];
            buffer.readBytes(bytes);
            return bytes;
        } finally {
            buffer.release();
        }
    }

    private static <T> T decode(StreamCodec<FriendlyByteBuf, T> codec, byte[] bytes, int length, boolean requireAllRead) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(bytes, 0, length));
        try {
            T value = codec.decode(buffer);
            if (requireAllRead && buffer.readableBytes() != 0) {
                throw new GameTestAssertException("decoder left " + buffer.readableBytes() + " byte(s) unread");
            }
            return value;
        } finally {
            buffer.release();
        }
    }

    private static void refused(String what, Runnable decode) {
        try {
            decode.run();
        } catch (DecoderException | IndexOutOfBoundsException expected) {
            return;
        } catch (RuntimeException other) {
            throw new GameTestAssertException(what + " failed with " + other + " rather than a decoding refusal");
        }
        throw new GameTestAssertException(what + " decoded; it must be refused");
    }

    private static void writeAndRefuse(String what, Consumer<FriendlyByteBuf> writer, StreamCodec<FriendlyByteBuf, ?> codec) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            writer.accept(buffer);
            byte[] bytes = new byte[buffer.readableBytes()];
            buffer.readBytes(bytes);
            refused(what, () -> decode(codec, bytes, bytes.length, false));
        } finally {
            buffer.release();
        }
    }

    @GameTest(template = EMPTY)
    public static void everyPayloadDecodesExactlyWhatItWrote(GameTestHelper helper) {
        for (Sample<?> sample : samples()) roundTrip(sample);
        byte[] empty = encode(OpenEnderChestSP.STREAM_CODEC, new OpenEnderChestSP());
        if (empty.length != 0) throw new GameTestAssertException("OpenEnderChestSP carries " + empty.length + " byte(s); it is a bare intent");
        helper.succeed();
    }

    private static <T> void roundTrip(Sample<T> sample) {
        byte[] bytes = encode(sample.codec(), sample.value());
        T decoded = decode(sample.codec(), bytes, bytes.length, true);
        byte[] again = encode(sample.codec(), decoded);
        if (!java.util.Arrays.equals(bytes, again)) {
            throw new GameTestAssertException(sample.name() + " did not survive a round trip unchanged");
        }
    }

    @GameTest(template = EMPTY)
    public static void everyTruncatedPayloadIsRefused(GameTestHelper helper) {
        for (Sample<?> sample : samples()) truncate(sample);
        helper.succeed();
    }

    private static <T> void truncate(Sample<T> sample) {
        byte[] bytes = encode(sample.codec(), sample.value());
        for (int length = 0; length < bytes.length; length++) {
            int cut = length;
            refused(sample.name() + " cut to " + cut + " of " + bytes.length + " bytes",
                    () -> decode(sample.codec(), bytes, cut, false));
        }
    }

    @GameTest(template = EMPTY)
    public static void malformedIdsAndOutOfRangeNumbersAreRefused(GameTestHelper helper) {
        String overLong = "a".repeat(129);
        writeAndRefuse("an over-long skill id", b -> b.writeUtf(overLong), SkillLevelUpSP.STREAM_CODEC);
        writeAndRefuse("a skill id with illegal characters", b -> b.writeUtf("Strength Up"), SkillLevelUpSP.STREAM_CODEC);
        writeAndRefuse("an over-long perk id", b -> { b.writeUtf(overLong); b.writeVarInt(1); }, TogglePerkSP.STREAM_CODEC);
        writeAndRefuse("an empty perk id", b -> { b.writeUtf(""); b.writeVarInt(1); }, TogglePerkSP.STREAM_CODEC);
        writeAndRefuse("an over-long title id", b -> b.writeUtf(overLong), SetPlayerTitleSP.STREAM_CODEC);
        writeAndRefuse("a Power id with two separators", b -> { b.writeUtf("a:b:c"); b.writeBoolean(true); }, PowerEquipSP.STREAM_CODEC);
        String passive = RegistryPassives.getCachedValues().get(0).getName();
        writeAndRefuse("a passive adjustment far above any level", b -> { b.writeUtf(passive); b.writeVarInt(Integer.MAX_VALUE); }, AdjustPassiveSP.STREAM_CODEC);
        writeAndRefuse("a negative encoded passive adjustment", b -> { b.writeUtf(passive); b.writeVarInt(-1); }, AdjustPassiveSP.STREAM_CODEC);
        writeAndRefuse("a journal page beyond the journal", b -> { b.writeVarInt(1); b.writeUtf("tide:trout"); b.writeVarInt(100_000); b.writeByte(0); b.writeBoolean(false); }, TideJournalSP.STREAM_CODEC);
        writeAndRefuse("an unknown journal filter", b -> { b.writeVarInt(1); b.writeUtf("tide:trout"); b.writeVarInt(0); b.writeByte(9); b.writeBoolean(false); }, TideJournalSP.STREAM_CODEC);
        writeAndRefuse("a malformed fish id", b -> { b.writeVarInt(1); b.writeUtf("Not A Fish"); b.writeVarInt(0); b.writeByte(0); b.writeBoolean(false); }, TideJournalSP.STREAM_CODEC);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void requestsBeyondTheRulesChangeNothing(GameTestHelper helper) {
        Perk perk = RegistryPerks.getCachedValues().stream().filter(p -> p.getMaxRank() >= 1).findFirst()
                .orElseThrow(() -> new GameTestAssertException("no perk with a rank is registered"));
        int[] ranks = {perk.getMaxRank() + 1, Integer.MAX_VALUE};
        for (int i = 0; i < ranks.length; i++) {
            ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "bounds_rank_" + i);
            SkillCapability capability = SkillCapability.get(player);
            if (capability == null) throw new GameTestAssertException("player has no Runic Skills attachment");
            capability.setSkillLevel(perk.getSkill(), Math.max(1, perk.requiredLevel));
            int before = capability.getPerkRank(perk);
            new TogglePerkSP(perk, ranks[i]).handle(TestPayloadContexts.serverbound(player));
            if (capability.getPerkRank(perk) != before) {
                throw new GameTestAssertException("a request for rank " + ranks[i] + " of " + perk.getName()
                        + " (max " + perk.getMaxRank() + ") changed the rank to " + capability.getPerkRank(perk));
            }
        }

        ServerPlayer inspector = MockPlayers.connectedServerPlayer(helper, "bounds_inspect");
        int wrongMenu = inspector.containerMenu.containerId + 1;
        if (new InspectStackSP(wrongMenu, 0, 1L).inspect(inspector) != null
                || new InspectStackSP(inspector.containerMenu.containerId, -1, 1L).inspect(inspector) != null
                || new InspectStackSP(inspector.containerMenu.containerId, 10_000, 1L).inspect(inspector) != null) {
            throw new GameTestAssertException("an inspection request outside the open menu was answered");
        }
        helper.succeed();
    }
}

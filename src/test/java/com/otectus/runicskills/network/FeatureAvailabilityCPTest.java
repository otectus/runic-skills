package com.otectus.runicskills.network;

import com.otectus.runicskills.network.packet.client.FeatureAvailabilityCP;
import com.otectus.runicskills.registry.availability.Availability;
import com.otectus.runicskills.registry.availability.FeatureAvailability;
import com.otectus.runicskills.registry.availability.FeatureAvailability.Reason;
import com.otectus.runicskills.registry.availability.FeatureKind;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The bytes of the availability table, which no GameTest server has a client to receive. */
class FeatureAvailabilityCPTest {

    private static Availability.Entry entry(FeatureKind kind, String id, FeatureAvailability availability) {
        return new Availability.Entry(new Availability.Key(kind, ResourceLocation.parse(id)), availability);
    }

    @Test
    void everyStateSurvivesTheRoundTrip() {
        // The same id as a perk and as a Power is two features.
        FeatureAvailabilityCP sent = new FeatureAvailabilityCP(List.of(
                entry(FeatureKind.PERK, "runicskills:focus", FeatureAvailability.unavailable(Reason.MISSING_ANY_MOD, "A", "B")),
                entry(FeatureKind.POWER, "runicskills:focus", FeatureAvailability.INERT),
                entry(FeatureKind.PASSIVE, "other:thing", FeatureAvailability.unavailable(Reason.MISSING_MOD, "A").asFallback())));
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        sent.toBytes(buffer);
        assertEquals(sent.table(), new FeatureAvailabilityCP(buffer).table());
        assertEquals(0, buffer.readableBytes());
        assertEquals(3, sent.table().size());
        buffer.release();
    }

    /** A custom reason comes from a datapack; its length must not disconnect every player. */
    @Test
    void anOverlongReasonIsShortenedInsteadOfFailing() {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        new FeatureAvailabilityCP(List.of(entry(FeatureKind.PERK, "runicskills:focus",
                FeatureAvailability.unavailable(Reason.DISABLED_BY_DATAPACK, "x".repeat(5000))))).toBytes(buffer);
        assertEquals(256, new FeatureAvailabilityCP(buffer).table().values().iterator().next().detail().length());
        buffer.release();
    }

    @Test
    void aHostileCountIsRefusedBeforeAnythingIsAllocated() {
        for (int count : new int[]{-1, 16385, Integer.MAX_VALUE}) {
            FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
            buffer.writeVarInt(count);
            assertThrows(DecoderException.class, () -> new FeatureAvailabilityCP(buffer));
            buffer.release();
        }
    }
}

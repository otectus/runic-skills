package com.otectus.runicskills.network;

import com.otectus.runicskills.config.models.ESkill;
import com.otectus.runicskills.config.models.LockItem;
import com.otectus.runicskills.network.packet.client.ConfigSyncCP;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A configuration revision is chunked by its encoded size, not only by entry counts.
 *
 * <p>The decoder bounds each chunk's entry counts, but an id may be 256 characters and a source as
 * long again, so those counts alone allow a chunk larger than the clientbound budget. These cases use
 * the longest ids the decoder accepts and every skill on every entry, and check that each chunk the
 * server would send fits the budget, decodes, and that the chunks together carry every entry once,
 * in order.
 */
class ConfigSyncChunkingTest {

    private static List<LockItem> worstCaseEntries(int count) {
        List<LockItem> items = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String path = ("entry_" + i + "_").repeat(40);
            String id = "budget:" + path.substring(0, 256 - "budget:".length());
            LockItem.Skill[] skills = new LockItem.Skill[ESkill.values().length];
            for (int s = 0; s < skills.length; s++) skills[s] = new LockItem.Skill(ESkill.values()[s].toString(), 1_000_000 + i);
            LockItem item = new LockItem(id, skills);
            item.Source = "s".repeat(256);
            items.add(item);
        }
        return items;
    }

    private static ConfigSyncCP decode(ConfigSyncCP packet) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            packet.toBytes(buffer);
            ConfigSyncCP decoded = new ConfigSyncCP(buffer);
            assertEquals(0, buffer.readableBytes(), "a chunk decoder left bytes unread");
            return decoded;
        } finally {
            buffer.release();
        }
    }

    @Test
    void worstCaseChunksFitTheBudgetDecodeAndKeepEveryEntry() {
        List<LockItem> items = worstCaseEntries(3000);
        byte[] config = new byte[200_000];
        List<ConfigSyncCP> packets = ConfigSyncCP.chunk(7, items, List.of(), config);
        assertTrue(packets.size() > 1, "a 3000-entry revision should need several chunks");

        List<String> carried = new ArrayList<>();
        for (ConfigSyncCP packet : packets) {
            assertTrue(packet.encodedSize() <= ServerNetworking.CLIENTBOUND_BUDGET_BYTES,
                    "a chunk encodes to " + packet.encodedSize() + " bytes, over the budget");
            decode(packet);
            FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
            try {
                packet.toBytes(buffer);
                buffer.readVarLong(); buffer.readVarInt(); buffer.readVarInt();
                buffer.readByteArray();
                int count = buffer.readVarInt();
                for (int i = 0; i < count; i++) {
                    carried.add(buffer.readUtf(256));
                    buffer.readBoolean(); buffer.readUtf(256);
                    int skills = buffer.readVarInt();
                    for (int s = 0; s < skills; s++) { buffer.readVarInt(); buffer.readVarInt(); }
                }
            } finally {
                buffer.release();
            }
        }
        assertEquals(items.stream().map(item -> item.Item).toList(), carried, "the chunks must carry every entry once, in order");
    }

    @Test
    void aRevisionThatCannotFitIsRefusedWhole() {
        assertThrows(IllegalStateException.class, () -> ConfigSyncCP.chunk(1, List.of(), List.of(), new byte[262_145]),
                "a configuration above the bound must be refused, not truncated");
        assertThrows(IllegalStateException.class, () -> ConfigSyncCP.chunk(1, worstCaseEntries(128 * 512 + 1), List.of(), new byte[0]),
                "more entries than any chunk layout can carry must be refused, not partly sent");
    }
}

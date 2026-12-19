package com.otectus.runicskills.network.packet.client;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.otectus.runicskills.integration.lock.LockAction;
import com.otectus.runicskills.config.models.ESkill;
import net.minecraft.network.FriendlyByteBuf;
import io.netty.handler.codec.DecoderException;
import java.util.*;
/** Server-computed action requirements, bound to a requested menu state. No native API on clients. */
public record StackRequirementsCP(int menu, int slot, long request, int state, int stackHash, Map<LockAction, View> views) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<StackRequirementsCP> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(com.otectus.runicskills.RunicSkills.MOD_ID, "stack_requirements_cp"));
    public static final StreamCodec<FriendlyByteBuf, StackRequirementsCP> STREAM_CODEC =
            StreamCodec.ofMember(StackRequirementsCP::toBytes, StackRequirementsCP::new);

    @Override
    public CustomPacketPayload.Type<StackRequirementsCP> type() {
        return TYPE;
    }

    public record View(boolean allowed, Map<String, Integer> requirements, List<String> rules, List<String> uncertainty) {
        public View { requirements = Map.copyOf(requirements); rules = List.copyOf(rules); uncertainty = List.copyOf(uncertainty); }
    }
    public StackRequirementsCP {
        views = Map.copyOf(views);
        if (views.keySet().stream().anyMatch(action -> !action.appliesToStack()))
            throw new IllegalArgumentException("Stack inspection cannot answer a spell or block action");
    }
    public StackRequirementsCP(FriendlyByteBuf buffer) {
        this(buffer.readVarInt(), buffer.readVarInt(), buffer.readVarLong(), buffer.readVarInt(), buffer.readInt(), read(buffer));
    }
    private static Map<LockAction, View> read(FriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        // Derived from the stack-answerable actions, not from every action that exists: a peer
        // claiming a view for CAST or a block action is describing something a stack inspection
        // never produces, and the bound is the place that notices.
        if (count < 0 || count > LockAction.stackActionCount()) throw new DecoderException("Invalid stack action count");
        var result = new EnumMap<LockAction, View>(LockAction.class);
        for (int i = 0; i < count; i++) {
            var action = buffer.readEnum(LockAction.class); boolean allowed = buffer.readBoolean();
            if (!action.appliesToStack()) throw new DecoderException("Non-stack action in stack inspection");
            int size = buffer.readVarInt();
            if (size < 0 || size > ESkill.values().length) throw new DecoderException("Invalid stack requirements");
            Map<String, Integer> requirements = new TreeMap<>();
            for (int j = 0; j < size; j++) {
                String skill = buffer.readUtf(32); int level = buffer.readVarInt();
                if (level < 1 || Arrays.stream(ESkill.values()).noneMatch(s -> s.name().equalsIgnoreCase(skill))
                        || requirements.put(skill, level) != null) throw new DecoderException("Invalid stack skill");
            }
            View view = new View(allowed, requirements, readStrings(buffer), readStrings(buffer));
            if (result.put(action, view) != null) throw new DecoderException("Duplicate stack action");
        }
        return result;
    }
    private static List<String> readStrings(FriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        if (count < 0 || count > 32) throw new DecoderException("Too many stack facts");
        List<String> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) result.add(buffer.readUtf(512)); return result;
    }
    private static void writeStrings(FriendlyByteBuf buffer, List<String> values) {
        buffer.writeVarInt(Math.min(32, values.size()));
        values.stream().limit(32).forEach(value -> buffer.writeUtf(value.substring(0, Math.min(512, value.length())), 512));
    }
    /**
     * Identifies the stack an answer is about, the same on the server (the real slot) and the client
     * (the hovered stack). The component patch is hashed through its codec with each side's registry
     * access, which hashes equal stacks equally on both; its own hashCode would not.
     */
    public static int fingerprint(net.minecraft.world.item.ItemStack stack, net.minecraft.core.HolderLookup.Provider registries) {
        return Objects.hash(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()),
                com.otectus.runicskills.common.util.StackData.componentsHash(stack, registries), stack.getCount());
    }
    public void toBytes(FriendlyByteBuf buffer) {
        buffer.writeVarInt(menu); buffer.writeVarInt(slot); buffer.writeVarLong(request); buffer.writeVarInt(state); buffer.writeInt(stackHash);
        buffer.writeVarInt(views.size());
        views.forEach((action, view) -> {
            buffer.writeEnum(action); buffer.writeBoolean(view.allowed()); buffer.writeVarInt(view.requirements().size());
            view.requirements().forEach((skill, level) -> { buffer.writeUtf(skill, 32); buffer.writeVarInt(level); });
            writeStrings(buffer, view.rules()); writeStrings(buffer, view.uncertainty());
        });
    }
}

package com.otectus.runicskills.validation;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.inventory.PlayerStackPolicy;
import com.otectus.runicskills.common.inventory.StackRepresentationProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Opt-in live client driver exercising creative-slot packets, upper-limit rejection, survival split,
 * disconnect/reconnect, and post-server-restart reload against a real dedicated Forge server.
 * Never included in distributable JARs.
 */
@Mod.EventBusSubscriber(modid = "runicskills_validation", value = Dist.CLIENT)
public final class MegaStacksLiveClientChecks {
    private interface Action {
        boolean run(Minecraft mc, int tick) throws Exception;
    }

    private record Step(String name, int timeout, Action action) {}

    private static final Set<String> MARKERS = ConcurrentHashMap.newKeySet();
    private static final List<Step> STEPS = new ArrayList<>();
    private static final List<String> PASSES = new ArrayList<>();
    private static int stepIndex, stepTicks;
    private static boolean initialized, finished, hidden;

    private MegaStacksLiveClientChecks() {}

    @SubscribeEvent
    public static void chat(ClientChatReceivedEvent event) {
        if (!Boolean.getBoolean("runicskills.megastacksLive")) return;
        String text = event.getMessage().getString();
        if (text.contains("MEGASTACKS_PROBE_")) {
            MARKERS.add(text.trim());
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !Boolean.getBoolean("runicskills.megastacksLive") || finished) return;
        Minecraft mc = Minecraft.getInstance();
        if (!hidden && mc.getWindow() != null) {
            GLFW.glfwHideWindow(mc.getWindow().getWindow());
            mc.options.pauseOnLostFocus = false;
            hidden = true;
        }
        if (!initialized) {
            initialized = true;
            buildSteps();
        }
        if (stepIndex >= STEPS.size()) {
            finish(mc, null);
            return;
        }
        Step step = STEPS.get(stepIndex);
        try {
            if (mc.player != null && mc.screen != null
                    && !(mc.screen instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen)) {
                mc.setScreen(null);
            }
            if (step.action().run(mc, ++stepTicks)) {
                PASSES.add(step.name());
                RunicSkills.getLOGGER().info("MEGASTACKS_LIVE_CLIENT step {} done ({} ticks)", step.name(), stepTicks);
                stepIndex++;
                stepTicks = 0;
            } else if (stepTicks >= step.timeout()) {
                throw new IllegalStateException("timed out after " + stepTicks + " ticks");
            }
        } catch (Throwable failure) {
            finish(mc, new IllegalStateException("step " + step.name() + ": " + failure.getMessage(), failure));
        }
    }

    private static void buildSteps() {
        String mode = System.getProperty("runicskills.megastacksLiveMode", "megastacks");
        String phase = System.getProperty("runicskills.megastacksLivePhase", "initial");
        String remote = System.getProperty("runicskills.megastacksLiveRemote", "127.0.0.1:25578");
        boolean mega = "megastacks".equals(mode);
        int validCount = mega ? 500 : 256;
        int overLimitCount = mega ? 1001 : 257;
        int splitHalf = validCount / 2;
        StackRepresentationProvider expectedProvider = mega
                ? StackRepresentationProvider.EXTERNAL_DELEGATED
                : StackRepresentationProvider.RUNIC;

        add("join", 1800, (mc, t) -> mc.player != null && mc.level != null && t > 40);
        add("check_provider", 200, (mc, t) -> {
            check(StackRepresentationProvider.selected() == expectedProvider,
                    "expected provider " + expectedProvider + " but got " + StackRepresentationProvider.selected());
            return true;
        });

        if ("reload".equals(phase)) {
            add("verify_client_after_reload", 400, (mc, t) -> {
                ItemStack s0 = mc.player.getInventory().getItem(0);
                ItemStack s1 = mc.player.getInventory().getItem(1);
                if (s0.isEmpty() || s1.isEmpty()) return false;
                check(s0.is(Items.STONE) && s0.getCount() == splitHalf,
                        "client slot0 after reload expected " + splitHalf + " got " + s0);
                check(s1.is(Items.STONE) && s1.getCount() == splitHalf,
                        "client slot1 after reload expected " + splitHalf + " got " + s1);
                checkCleanTag(s0);
                checkCleanTag(s1);
                return true;
            });
            verifyServer("after_world_reload", splitHalf, splitHalf);
            return;
        }

        add("setup_creative", 400, (mc, t) -> {
            if (t == 1) {
                MARKERS.clear();
                mc.player.connection.sendCommand("megastacks_probe setup " + mode);
            }
            if (!hasMarker("MEGASTACKS_PROBE_READY:" + mode)
                    || mc.gameMode == null
                    || mc.gameMode.getPlayerMode() != GameType.CREATIVE
                    || !mc.player.getInventory().isEmpty()) {
                return false;
            }
            int expectedCap = mega ? 1000 : 256;
            int actualCap = mega ? new ItemStack(Items.STONE).getMaxStackSize()
                    : PlayerStackPolicy.capacity(mc.player, new ItemStack(Items.STONE));
            if (actualCap != expectedCap) {
                if (t < 200) return false;
                check(false, "client effective stone limit expected " + expectedCap + " got " + actualCap);
            }
            return true;
        });

        add("creative_packet_valid", 400, (mc, t) -> {
            if (t == 1) {
                mc.getConnection().send(new ServerboundSetCreativeModeSlotPacket(36, new ItemStack(Items.STONE, validCount)));
            }
            ItemStack s0 = mc.player.getInventory().getItem(0);
            if (s0.isEmpty()) return false;
            check(s0.is(Items.STONE) && s0.getCount() == validCount,
                    "client creative slot0 expected " + validCount + " got " + s0);
            checkCleanTag(s0);
            return true;
        });
        verifyServer("after_creative_valid", validCount, 0);

        add("creative_packet_overlimit", 200, (mc, t) -> {
            if (t == 1) {
                mc.getConnection().send(new ServerboundSetCreativeModeSlotPacket(37, new ItemStack(Items.DIAMOND, overLimitCount)));
            }
            if (t < 30) return false;
            ItemStack s0 = mc.player.getInventory().getItem(0);
            ItemStack s1 = mc.player.getInventory().getItem(1);
            check(s0.is(Items.STONE) && s0.getCount() == validCount,
                    "slot0 mutated during overlimit packet: " + s0);
            check(s1.isEmpty(), "overlimit creative packet was accepted on client: " + s1);
            return true;
        });
        verifyServer("after_creative_overlimit", validCount, 0);

        add("switch_survival", 400, (mc, t) -> {
            if (t == 1) {
                MARKERS.clear();
                mc.player.connection.sendCommand("megastacks_probe survival");
            }
            return hasMarker("MEGASTACKS_PROBE_SURVIVAL")
                    && mc.gameMode != null
                    && mc.gameMode.getPlayerMode() == GameType.SURVIVAL;
        });

        add("survival_split_and_move", 400, (mc, t) -> {
            if (t == 1) {
                int id = mc.player.inventoryMenu.containerId;
                mc.gameMode.handleInventoryMouseClick(id, 36, 1, ClickType.PICKUP, mc.player);
                mc.gameMode.handleInventoryMouseClick(id, 37, 0, ClickType.PICKUP, mc.player);
                return false;
            }
            if (t < 15) return false;
            ItemStack s0 = mc.player.getInventory().getItem(0);
            ItemStack s1 = mc.player.getInventory().getItem(1);
            ItemStack carried = mc.player.inventoryMenu.getCarried();
            if (!carried.isEmpty() || s1.isEmpty()) return false;
            check(s0.is(Items.STONE) && s0.getCount() == splitHalf,
                    "client slot0 after split expected " + splitHalf + " got " + s0);
            check(s1.is(Items.STONE) && s1.getCount() == splitHalf,
                    "client slot1 after split expected " + splitHalf + " got " + s1);
            checkCleanTag(s0);
            checkCleanTag(s1);
            return true;
        });
        verifyServer("after_survival_split", splitHalf, splitHalf);

        add("disconnect", 200, (mc, t) -> {
            if (t == 1) {
                mc.level.disconnect();
                mc.clearLevel();
                mc.setScreen(new JoinMultiplayerScreen(new TitleScreen()));
            }
            return mc.player == null && t > 50;
        });

        add("reconnect", 1800, (mc, t) -> {
            if (t == 1) {
                ConnectScreen.startConnecting(mc.screen, mc, ServerAddress.parseString(remote),
                        new ServerData("MegaStacks verification", remote, false), false);
            }
            return mc.player != null && mc.level != null && t > 60;
        });

        add("verify_client_after_reconnect", 400, (mc, t) -> {
            ItemStack s0 = mc.player.getInventory().getItem(0);
            ItemStack s1 = mc.player.getInventory().getItem(1);
            if (s0.isEmpty() || s1.isEmpty()) return false;
            check(s0.is(Items.STONE) && s0.getCount() == splitHalf,
                    "client slot0 after reconnect expected " + splitHalf + " got " + s0);
            check(s1.is(Items.STONE) && s1.getCount() == splitHalf,
                    "client slot1 after reconnect expected " + splitHalf + " got " + s1);
            checkCleanTag(s0);
            checkCleanTag(s1);
            return true;
        });
        verifyServer("after_reconnect", splitHalf, splitHalf);
    }

    private static void verifyServer(String tag, int slot0, int slot1) {
        add("server_" + tag, 400, (mc, t) -> {
            if (t == 1) {
                MARKERS.clear();
                mc.player.connection.sendCommand("megastacks_probe verify " + tag + " " + slot0 + " " + slot1);
            }
            if (hasMarker("MEGASTACKS_PROBE_FAIL:" + tag)) {
                throw new IllegalStateException("server verification failed for " + tag);
            }
            return hasMarker("MEGASTACKS_PROBE_OK:" + tag);
        });
    }

    private static boolean hasMarker(String marker) {
        return MARKERS.stream().anyMatch(m -> m.contains(marker));
    }

    private static void checkCleanTag(ItemStack stack) {
        check(!stack.hasTag() || !stack.getTag().contains("megastacks:count"),
                "leftover megastacks:count tag on " + stack + " tag=" + stack.getTag());
    }

    private static void add(String name, int timeout, Action action) {
        STEPS.add(new Step(name, timeout, action));
    }

    private static void check(boolean value, String why) {
        if (!value) throw new IllegalStateException(why);
    }

    private static void finish(Minecraft mc, Throwable failure) {
        finished = true;
        String mode = System.getProperty("runicskills.megastacksLiveMode", "megastacks");
        String phase = System.getProperty("runicskills.megastacksLivePhase", "initial");
        try {
            Path out = mc.gameDirectory.toPath().resolve("megastacks-live-evidence");
            Files.createDirectories(out);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("mode", mode);
            result.put("phase", phase);
            result.put("passed", failure == null);
            result.put("provider", StackRepresentationProvider.selected().name());
            result.put("steps", PASSES);
            result.put("failure", failure == null ? "" : failure.toString());
            Files.writeString(out.resolve(mode + "-" + phase + ".json"),
                    new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(result) + "\n",
                    StandardCharsets.UTF_8);
        } catch (Exception writeFailure) {
            RunicSkills.getLOGGER().error("MEGASTACKS_LIVE_CLIENT evidence write failed", writeFailure);
        }
        if (failure == null) {
            RunicSkills.getLOGGER().info("MEGASTACKS_LIVE_CLIENT PASS mode={} phase={} steps={}", mode, phase, PASSES);
        } else {
            RunicSkills.getLOGGER().error("MEGASTACKS_LIVE_CLIENT FAIL mode={} phase={} steps={}", mode, phase, PASSES, failure);
        }
        mc.stop();
    }
}

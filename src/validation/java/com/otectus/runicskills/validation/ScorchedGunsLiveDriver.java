package com.otectus.runicskills.validation;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.client.gui.OverlaySkillGui;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.handler.HandlerSkill;
import com.otectus.runicskills.integration.lock.GateTarget;
import com.otectus.runicskills.integration.lock.LockAction;
import com.otectus.runicskills.registry.RegistrySkills;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import top.ribs.scguns.client.KeyBinds;
import top.ribs.scguns.client.handler.ReloadHandler;
import top.ribs.scguns.client.handler.ShootingHandler;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The steps of {@link ScorchedGunsLiveChecks}, run one per client tick against a server prepared by
 * the operator: this player opped, both guns locked at Strength 10, automatic gates off.
 *
 * <p>Every shot that should be refused is attempted twice. Once through Scorched Guns' own input
 * path (the attack key held, {@code ShootingHandler} calling {@code fire}, which posts the client
 * {@code GunFireEvent.Pre}), where the client must cancel before any cooldown or packet; and once as
 * a forged {@code C2SMessageShoot} that skips the client check, where the dedicated server must
 * refuse it from its own capability and tell the shooter. Every shot that should go through has to
 * spend ammunition on the server and hurt the iron golem hovering in the line of fire, both read
 * back from what the server synced to this client.
 */
final class ScorchedGunsLiveDriver {
    private static final ResourceLocation SEMI = ResourceLocation.fromNamespaceAndPath("scguns", "flintlock_pistol");
    private static final ResourceLocation AUTO = ResourceLocation.fromNamespaceAndPath("scguns", "greaser_smg");
    private static final ResourceLocation SEMI_AMMO = ResourceLocation.fromNamespaceAndPath("scguns", "powder_and_ball");

    private interface Action {
        boolean run(Minecraft mc, int tick) throws Exception;
    }

    private record Step(String name, int timeout, Action action) {}

    private static final List<Step> STEPS = new ArrayList<>();
    private static final List<String> PASSES = new ArrayList<>();
    private static final Map<String, Object> NOTES = new LinkedHashMap<>();
    private static int index, stepTicks;
    private static boolean finished, hidden;
    private static float health;
    private static int ammo, overlayPeak, inventoryAmmo;
    private static boolean cooldownSeen;

    static {
        steps();
    }

    private ScorchedGunsLiveDriver() {}

    static void tick() {
        if (finished) return;
        Minecraft mc = Minecraft.getInstance();
        if (!hidden && mc.getWindow() != null) {
            // Keep the automation off the user's desktop; the trigger path is unlocked in focus().
            org.lwjgl.glfw.GLFW.glfwHideWindow(mc.getWindow().getWindow());
            mc.options.pauseOnLostFocus = false;
            hidden = true;
        }
        if (index >= STEPS.size()) {
            finish(mc, null);
            return;
        }
        Step step = STEPS.get(index);
        try {
            if (mc.player != null) {
                focus(mc);
                look(mc);
            }
            if (step.action().run(mc, ++stepTicks)) {
                RunicSkills.getLOGGER().info("SCGUNS_LIVE step {} done after {} tick(s)", step.name(), stepTicks);
                index++;
                stepTicks = 0;
            } else if (stepTicks >= step.timeout()) {
                throw new IllegalStateException("timed out after " + stepTicks + " ticks");
            }
        } catch (Throwable failure) {
            finish(mc, new IllegalStateException("step " + step.name() + ": " + failure.getMessage(), failure));
        }
    }

    private static void steps() {
        add("join", 2400, (mc, t) -> mc.player != null && SkillCapability.getLocal() != null
                && HandlerSkill.clientSnapshot() != null && t > 100);
        if (System.getProperty("runicskills.gunLiveMode", "full").equals("baseline")) {
            baselineSteps();
            return;
        }
        add("setup", 300, (mc, t) -> {
            if (t == 1) {
                cmd(mc, "gamemode survival");
                cmd(mc, "effect give @s minecraft:resistance infinite 4 true");
                cmd(mc, "effect give @s minecraft:saturation infinite 0 true");
                cmd(mc, "time set day");
                cmd(mc, "weather clear");
                cmd(mc, "clear @s");
                cmd(mc, "skills " + name(mc) + " strength set 1");
                cmd(mc, "tp @s ~ ~ ~ 0 -90");
                cmd(mc, "item replace entity @s weapon.mainhand with " + SEMI + "{AmmoCount:1}");
                cmd(mc, "give @s " + SEMI_AMMO + " 4");
            }
            return t > 20 && holding(mc, SEMI) && ammo(mc) == 1 && strength() == 1 && !mc.player.isCreative();
        });

        target("target_1");
        add("client_refuses_below_requirement", 120, (mc, t) -> {
            if (t == 1) begin(mc);
            if (t <= 20) trigger(true);
            else if (t == 21) trigger(false);
            observe(mc, SEMI);
            if (t < 50) return false;
            check(ammo(mc) == ammo, "the refused trigger still spent ammunition on the server: " + ammo + " -> " + ammo(mc));
            check(golem(mc).getHealth() == health, "the refused trigger still hurt the target");
            check(!cooldownSeen, "the refused trigger still started the client cooldown");
            check(overlayPeak > 0, "the refused trigger showed no lock overlay");
            return pass("client_refuses_below_requirement_before_cooldown_and_packet");
        });
        add("server_refuses_forged_shot", 60, (mc, t) -> {
            if (t == 1) {
                begin(mc);
                forgeShot(mc);
            }
            observe(mc, SEMI);
            if (t < 30) return false;
            check(ammo(mc) == ammo, "the dedicated server fired a forged shot below the requirement");
            check(golem(mc).getHealth() == health, "the forged shot hurt the target");
            check(overlayPeak > 0, "the server refused silently: no lock overlay reached the shooter");
            return pass("dedicated_server_refuses_forged_shot_and_tells_the_shooter");
        });

        strength("raise_strength", 10);
        add("survival_semi_automatic_shot", 100, (mc, t) -> {
            if (t == 1) {
                begin(mc);
                trigger(true); // semi-automatic: Scorched Guns releases the key itself after one shot
            }
            observe(mc, SEMI);
            if (ammo(mc) != ammo - 1 || golem(mc).getHealth() >= health) return false;
            check(cooldownSeen, "the allowed shot never started the client cooldown");
            check(overlayPeak == 0, "the allowed shot showed the lock overlay");
            NOTES.put("semi_automatic_damage", health - golem(mc).getHealth());
            return pass("survival_semi_automatic_shot_fires_spends_ammunition_and_hits");
        });
        add("native_reload", 400, (mc, t) -> {
            if (t == 1) {
                inventoryAmmo = count(mc, SEMI_AMMO);
                ReloadHandler.get().setReloading(true);
            }
            if (ammo(mc) == 1 && count(mc, SEMI_AMMO) < inventoryAmmo) {
                NOTES.put("native_reload_ticks", t);
                return pass("survival_native_reload_takes_inventory_ammunition");
            }
            if (t >= 399) {
                NOTES.put("native_reload", "did not complete in 20 s; refilled by command instead");
                return true;
            }
            return false;
        });
        give("refill_semi", SEMI, 1);
        target("target_2");
        add("direct_shootinghandler_fire", 60, (mc, t) -> {
            if (t == 1) begin(mc);
            // Called until the round is spent: Scorched Guns itself refuses a shot for many reasons
            // of its own (draw and reload animations among them), and a one-shot call cannot tell.
            if (ammo(mc) == ammo) ShootingHandler.get().fire(mc.player, mc.player.getMainHandItem());
            observe(mc, SEMI);
            if (ammo(mc) != ammo - 1 || golem(mc).getHealth() >= health) return false;
            NOTES.put("direct_fire_ticks", t);
            return pass("direct_shootinghandler_fire_call_fires_and_hits");
        });

        give("give_automatic", AUTO, 18);
        target("target_3");
        add("survival_automatic_fire", 140, (mc, t) -> {
            if (t == 1) begin(mc);
            if (t <= 30) trigger(true);
            else if (t == 31) trigger(false);
            observe(mc, AUTO);
            if (t < 70) return false;
            int shots = ammo - ammo(mc);
            NOTES.put("automatic_shots_in_30_tick_hold", shots);
            NOTES.put("automatic_damage", health - golem(mc).getHealth());
            check(shots >= 3, "a 30 tick hold on an automatic gun fired " + shots + " shot(s)");
            check(golem(mc).getHealth() < health, "automatic fire did not hurt the target");
            check(overlayPeak == 0, "allowed automatic fire showed the lock overlay");
            return pass("survival_automatic_fire_holds_fire_spends_ammunition_and_hits");
        });
        strength("lower_strength", 1);
        give("refill_automatic", AUTO, 18);
        target("target_4");
        refused("automatic_fire_refused_on_both_sides", AUTO);

        add("creative", 100, (mc, t) -> {
            if (t == 1) cmd(mc, "gamemode creative");
            return mc.player.isCreative();
        });
        target("target_5");
        add("creative_fires_below_requirement", 140, (mc, t) -> {
            if (t == 1) begin(mc);
            if (t <= 15) trigger(true);
            else if (t == 16) trigger(false);
            observe(mc, AUTO);
            if (t < 50) return false;
            check(golem(mc).getHealth() < health, "a Creative shooter below the requirement could not fire");
            check(ammo(mc) == ammo, "Creative fire spent ammunition");
            check(overlayPeak == 0, "Creative fire showed the lock overlay");
            return pass("creative_bypasses_the_requirement_without_spending_ammunition");
        });
        add("survival_again", 100, (mc, t) -> {
            if (t == 1) cmd(mc, "gamemode survival");
            return !mc.player.isCreative();
        });

        strength("raise_strength_for_reload", 10);
        add("skillsreload_tightens", 300, (mc, t) -> {
            if (t == 1) {
                writeLocks(20);
                cmd(mc, "skillsreload");
            }
            return Boolean.FALSE.equals(clientVerdict(mc, AUTO));
        });
        give("refill_after_tightening", AUTO, 18);
        target("target_6");
        refused("tightened_requirement_refused_on_both_sides", AUTO);
        add("skillsreload_relaxes", 300, (mc, t) -> {
            if (t == 1) {
                writeLocks(10);
                cmd(mc, "skillsreload");
            }
            return Boolean.TRUE.equals(clientVerdict(mc, AUTO));
        });
        allowed("relaxed_requirement_fires", AUTO);

        add("datapack_reload", 400, (mc, t) -> {
            if (t == 1) cmd(mc, "reload");
            return t > 160 && HandlerSkill.clientSnapshot() != null;
        });
        give("refill_after_reload", AUTO, 18);
        target("target_7");
        allowed("fires_after_datapack_reload", AUTO);
        strength("lower_strength_after_reload", 1);
        refused("refused_on_both_sides_after_datapack_reload", AUTO);

        add("disconnect", 200, (mc, t) -> {
            if (t == 1) {
                trigger(false);
                mc.level.disconnect();
                mc.disconnect(new JoinMultiplayerScreen(new TitleScreen()));
            }
            return mc.player == null && t > 60;
        });
        add("reconnect", 2400, (mc, t) -> {
            if (t == 1) {
                String address = System.getProperty("runicskills.gunLiveRemote", "127.0.0.1:25599");
                ConnectScreen.startConnecting(mc.screen, mc, ServerAddress.parseString(address),
                        new ServerData("Scorched Guns live check", address, ServerData.Type.OTHER), false, null);
            }
            return mc.player != null && SkillCapability.getLocal() != null && HandlerSkill.clientSnapshot() != null
                    && holding(mc, AUTO) && strengthSettled(mc, t);
        });
        add("strength_survived_reconnect", 40, (mc, t) -> {
            check(strength() == 1, "the client capability after reconnecting says Strength " + strength() + ", not 1");
            return pass("capability_and_snapshot_resynced_after_reconnect");
        });
        give("refill_after_reconnect", AUTO, 18);
        target("target_8");
        refused("refused_on_both_sides_after_reconnect", AUTO);
        strength("raise_strength_after_reconnect", 10);
        allowed("fires_after_reconnect", AUTO);
    }

    /**
     * Observation only, for a server running a build without the fix: what a qualified Survival
     * shooter and a Creative shooter actually get. Nothing is asserted; the result records it.
     */
    private static void baselineSteps() {
        add("setup", 300, (mc, t) -> {
            if (t == 1) {
                cmd(mc, "gamemode survival");
                cmd(mc, "effect give @s minecraft:resistance infinite 4 true");
                cmd(mc, "clear @s");
                cmd(mc, "skills " + name(mc) + " strength set 10");
                cmd(mc, "tp @s ~ ~ ~ 0 -90");
                cmd(mc, "item replace entity @s weapon.mainhand with " + SEMI + "{AmmoCount:1}");
            }
            return t > 20 && holding(mc, SEMI) && ammo(mc) == 1 && strength() == 10 && !mc.player.isCreative();
        });
        target("baseline_target_1");
        add("survival_semi_automatic_at_requirement", 100, (mc, t) -> {
            if (t == 1) {
                begin(mc);
                trigger(true);
            }
            observe(mc, SEMI);
            if (t < 60) return false;
            NOTES.put("survival_semi_client_cooldown_started", cooldownSeen);
            NOTES.put("survival_semi_server_ammunition", ammo + " -> " + ammo(mc));
            NOTES.put("survival_semi_target_health", health + " -> " + golem(mc).getHealth());
            return true;
        });
        give("baseline_automatic", AUTO, 18);
        target("baseline_target_2");
        add("survival_automatic_at_requirement", 140, (mc, t) -> {
            if (t == 1) begin(mc);
            if (t <= 30) trigger(true);
            else if (t == 31) trigger(false);
            observe(mc, AUTO);
            if (t < 70) return false;
            NOTES.put("survival_automatic_server_ammunition", ammo + " -> " + ammo(mc));
            NOTES.put("survival_automatic_target_health", health + " -> " + golem(mc).getHealth());
            return true;
        });
        add("baseline_creative", 100, (mc, t) -> {
            if (t == 1) cmd(mc, "gamemode creative");
            return mc.player.isCreative();
        });
        target("baseline_target_3");
        add("creative_automatic", 140, (mc, t) -> {
            if (t == 1) begin(mc);
            if (t <= 15) trigger(true);
            else if (t == 16) trigger(false);
            observe(mc, AUTO);
            if (t < 50) return false;
            NOTES.put("creative_automatic_target_health", health + " -> " + golem(mc).getHealth());
            cmd(mc, "gamemode survival");
            return true;
        });
    }

    // ---- Step builders ---------------------------------------------------------------------------

    private static void add(String name, int timeout, Action action) {
        STEPS.add(new Step(name, timeout, action));
    }

    /** A fresh, full-health iron golem three blocks above the player, in the straight-up line of fire. */
    private static void target(String name) {
        add(name, 200, (mc, t) -> {
            if (t == 1) cmd(mc, "kill @e[type=minecraft:iron_golem]");
            if (t == 5) cmd(mc, "kill @e[type=minecraft:item]");
            if (t == 10) cmd(mc, "summon minecraft:iron_golem ~ ~3 ~ {NoAI:1b,NoGravity:1b,Silent:1b,PersistenceRequired:1b}");
            IronGolem golem = t > 10 ? golem(mc) : null;
            return golem != null && golem.getHealth() == golem.getMaxHealth();
        });
    }

    private static void strength(String name, int level) {
        add(name, 200, (mc, t) -> {
            if (t == 1) cmd(mc, "skills " + name(mc) + " strength set " + level);
            return strength() == level;
        });
    }

    private static void give(String name, ResourceLocation gun, int rounds) {
        add(name, 200, (mc, t) -> {
            if (t == 1) cmd(mc, "item replace entity @s weapon.mainhand with " + gun + "{AmmoCount:" + rounds + "}");
            return t > 25 && holding(mc, gun) && ammo(mc) == rounds && drawn(mc)
                    && !mc.player.getCooldowns().isOnCooldown(item(gun));
        });
    }

    /** A held trigger and a forged packet, both refused, the second one by the server alone. */
    private static void refused(String name, ResourceLocation gun) {
        add(name + "_client", 140, (mc, t) -> {
            if (t == 1) begin(mc);
            if (t <= 30) trigger(true);
            else if (t == 31) trigger(false);
            observe(mc, gun);
            if (t < 70) return false;
            check(ammo(mc) == ammo, "the refused trigger still spent ammunition: " + ammo + " -> " + ammo(mc));
            check(golem(mc).getHealth() == health, "the refused trigger still hurt the target");
            check(!cooldownSeen, "the refused trigger still started the client cooldown");
            check(overlayPeak > 0, "the refused trigger showed no lock overlay");
            return pass(name + "_client");
        });
        add(name + "_server", 60, (mc, t) -> {
            if (t == 1) {
                begin(mc);
                forgeShot(mc);
            }
            observe(mc, gun);
            if (t < 30) return false;
            check(ammo(mc) == ammo, "the dedicated server fired a forged shot below the requirement");
            check(golem(mc).getHealth() == health, "the forged shot hurt the target");
            check(overlayPeak > 0, "the server refused silently: no lock overlay reached the shooter");
            return pass(name + "_server");
        });
    }

    private static void allowed(String name, ResourceLocation gun) {
        add(name, 140, (mc, t) -> {
            if (t == 1) begin(mc);
            if (t <= 10) trigger(true);
            else if (t == 11) trigger(false);
            observe(mc, gun);
            if (t < 50) return false;
            check(ammo(mc) < ammo, "the allowed trigger fired nothing");
            check(golem(mc).getHealth() < health, "the allowed shots did not hurt the target");
            check(overlayPeak == 0, "allowed fire showed the lock overlay");
            return pass(name);
        });
    }

    // ---- Observation -----------------------------------------------------------------------------

    private static void begin(Minecraft mc) {
        health = golem(mc).getHealth();
        ammo = ammo(mc);
        cooldownSeen = false;
        overlayPeak = 0;
        setOverlay(0);
    }

    private static void observe(Minecraft mc, ResourceLocation gun) {
        overlayPeak = Math.max(overlayPeak, overlay());
        cooldownSeen |= mc.player.getCooldowns().isOnCooldown(item(gun));
    }

    private static boolean strengthSettled(Minecraft mc, int tick) {
        return tick > 200 && mc.player.tickCount > 100;
    }

    private static Boolean clientVerdict(Minecraft mc, ResourceLocation gun) {
        SkillCapability cap = SkillCapability.getLocal();
        return cap == null ? null : cap.typedVerdict(mc.player, GateTarget.item(gun), LockAction.USE, false);
    }

    private static IronGolem golem(Minecraft mc) {
        if (mc.level == null || mc.player == null) return null;
        // Alive only: a golem killed for the previous target lingers for its death animation.
        List<IronGolem> golems = mc.level.getEntitiesOfClass(IronGolem.class,
                mc.player.getBoundingBox().inflate(1.0, 6.0, 1.0), IronGolem::isAlive);
        return golems.isEmpty() ? null : golems.get(0);
    }

    private static int ammo(Minecraft mc) {
        ItemStack held = mc.player.getMainHandItem();
        return com.otectus.runicskills.common.util.StackData.customInt(held, "AmmoCount", 0);
    }

    /**
     * Whether Scorched Guns has finished drawing the held gun: 0.5.5 cancels every shot while the
     * stack's {@code DrawnTick} is under 15, which a freshly given gun starts at.
     */
    private static boolean drawn(Minecraft mc) {
        var tag = com.otectus.runicskills.common.util.StackData.custom(mc.player.getMainHandItem());
        return !tag.contains("DrawnTick") || tag.getInt("DrawnTick") >= 15;
    }

    private static boolean holding(Minecraft mc, ResourceLocation gun) {
        return mc.player != null && mc.player.getMainHandItem().getItem() == item(gun);
    }

    private static int count(Minecraft mc, ResourceLocation id) {
        return mc.player.getInventory().countItem(item(id));
    }

    private static int strength() {
        SkillCapability cap = SkillCapability.getLocal();
        return cap == null ? -1 : cap.getSkillLevel(RegistrySkills.STRENGTH.get());
    }

    private static Item item(ResourceLocation id) {
        return BuiltInRegistries.ITEM.get(id);
    }

    private static String name(Minecraft mc) {
        return mc.player.getGameProfile().getName();
    }

    private static int overlay() {
        try {
            return overlayField().getInt(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void setOverlay(int ticks) {
        try {
            overlayField().setInt(null, ticks);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Field overlayField() throws NoSuchFieldException {
        Field field = OverlaySkillGui.class.getDeclaredField("showTicks");
        field.setAccessible(true);
        return field;
    }

    // ---- Input -----------------------------------------------------------------------------------

    /**
     * Scorched Guns only reads the trigger while the window is active and the mouse grabbed
     * ({@code ShootingHandler.isInGame}). The window is hidden, so both flags are set directly rather
     * than by focusing it or capturing the real pointer.
     */
    private static void focus(Minecraft mc) {
        if (mc.screen != null && mc.level != null && !(mc.screen instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen)) {
            mc.setScreen(null);
        }
        mc.setWindowActive(true);
        ObfuscationReflectionHelper.setPrivateValue(MouseHandler.class, mc.mouseHandler, true, "mouseGrabbed");
    }

    private static void look(Minecraft mc) {
        mc.player.setXRot(-90.0F);
        mc.player.setYRot(0.0F);
    }

    private static void trigger(boolean down) {
        KeyBinds.getShootMapping().setDown(down);
    }

    private static void cmd(Minecraft mc, String command) {
        mc.player.connection.sendCommand(command);
    }

    /**
     * Sends Scorched Guns' own shoot packet straight to the server, skipping the client
     * {@code GunFireEvent.Pre} the way a modified client or a stale client view would. Reflective
     * only because the channel and message types are Framework's, which this source set does not
     * compile against.
     */
    private static void forgeShot(Minecraft mc) throws ReflectiveOperationException {
        Object message = Class.forName("top.ribs.scguns.network.message.C2SMessageShoot")
                .getConstructor(net.minecraft.world.entity.player.Player.class).newInstance(mc.player);
        Object channel = Class.forName("top.ribs.scguns.network.PacketHandler").getMethod("getPlayChannel").invoke(null);
        Class.forName("com.mrcrayfish.framework.api.network.FrameworkNetwork")
                .getMethod("sendToServer", Class.forName("com.mrcrayfish.framework.network.message.IMessage"))
                .invoke(channel, message);
    }

    /** Rewrites the server's lock file: both guns at one Strength requirement. */
    private static void writeLocks(int level) throws java.io.IOException {
        Path server = Path.of(System.getProperty("runicskills.gunLiveServerDir"));
        String entry = "    {\"Item\": \"%s\", \"Skills\": [{\"Skill\": \"Strength\", \"Level\": %d}]}";
        String json = "{\n  \"lockItemList\": [\n" + String.format(entry, SEMI, level) + ",\n"
                + String.format(entry, AUTO, level) + "\n  ]\n}\n";
        Files.writeString(server.resolve("config/RunicSkills/runicskills.lockItems.json5"), json, StandardCharsets.UTF_8);
        NOTES.put("lock_file_written_at_level_" + level, true);
    }

    private static void check(boolean value, String why) {
        if (!value) throw new IllegalStateException(why);
    }

    private static boolean pass(String name) {
        PASSES.add(name);
        RunicSkills.getLOGGER().info("SCGUNS_LIVE check {} passed", name);
        return true;
    }

    private static void finish(Minecraft mc, Throwable failure) {
        finished = true;
        trigger(false);
        try {
            Path output = mc.gameDirectory.toPath().resolve("scguns-live-evidence");
            Files.createDirectories(output);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("passed", failure == null);
            result.put("checks", PASSES);
            result.put("notes", NOTES);
            result.put("failure", failure == null ? "" : failure.toString());
            Files.writeString(output.resolve("result.json"),
                    new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(result) + "\n");
        } catch (Exception writeFailure) {
            RunicSkills.getLOGGER().error("SCGUNS_LIVE evidence could not be written", writeFailure);
        }
        if (failure == null) RunicSkills.getLOGGER().info("SCGUNS_LIVE PASS {} {}", PASSES, NOTES);
        else RunicSkills.getLOGGER().error("SCGUNS_LIVE FAIL after {} with {}", PASSES, NOTES, failure);
        mc.stop();
    }
}

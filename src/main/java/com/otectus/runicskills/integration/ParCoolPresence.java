package com.otectus.runicskills.integration;

import com.otectus.runicskills.handler.HandlerCommonConfig;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.LoadingModList;
import net.minecraftforge.forgespi.language.IModFileInfo;
import net.minecraftforge.forgespi.language.IModInfo;
import net.minecraftforge.forgespi.locating.IModFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Version-selected presence and archive-signature probe for ParCool without loading any
 * {@code com.alrex} class.
 *
 * <p>Safe at mixin-plugin time (via {@link LoadingModList}) and during mod construction/runtime.
 * Reads class descriptors directly from the ParCool mod archive via ASM so target classes are
 * never loaded prematurely, only one verified adapter ({@link Profile#V3_VERIFIED} for 3.4.3.3 or
 * {@link Profile#V4_VERIFIED} for 4.0.2.0) can be selected per instance, and unknown builds fall
 * back cleanly to {@link Profile#UNSUPPORTED} leaving native ParCool untouched.
 */
public final class ParCoolPresence {
    public static final String MOD_ID = "parcool";
    public static final String VERIFIED_V3_VERSION = "3.4.3.3";
    public static final String VERIFIED_V4_VERSION = "4.0.2.0";

    public enum Profile {
        ABSENT,
        V3_VERIFIED,
        V4_VERIFIED,
        UNSUPPORTED
    }

    private record Resolution(Profile profile, String detail) {}

    private static volatile Resolution cachedResolution;

    private ParCoolPresence() {
    }

    public static boolean isModLoaded() {
        ModList modList = ModList.get();
        if (modList != null) {
            return modList.isLoaded(MOD_ID);
        }
        LoadingModList loading = LoadingModList.get();
        return loading != null && loading.getModFileById(MOD_ID) != null;
    }

    public static Profile profile() {
        return resolve().profile();
    }

    public static String verificationDetail() {
        return resolve().detail();
    }

    /** True when either verified ParCool adapter (3.4.3.3 or 4.0.2.0) is selected. */
    public static boolean isSupported() {
        Profile p = profile();
        return p == Profile.V3_VERIFIED || p == Profile.V4_VERIFIED;
    }

    /**
     * True when ParCool 4.0.2.0 is installed and passes v4 SkillTree archive signature checks.
     */
    public static boolean isSkillTreeSupported() {
        return profile() == Profile.V4_VERIFIED;
    }

    /**
     * True when ParCool 3.4.3.3 is installed and passes v3 action-gating archive signature checks.
     */
    public static boolean isV3Supported() {
        return profile() == Profile.V3_VERIFIED;
    }

    public static boolean isActionPerkSupported(String perkId) {
        return switch (profile()) {
            case V4_VERIFIED -> ParCoolSkillTreeModel.isParCoolPerk(perkId);
            case V3_VERIFIED -> ParCoolSkillTreeModel.isV3PerkSupported(perkId);
            default -> false;
        };
    }

    public static boolean isStaminaAttributesSupported() {
        return isSupported();
    }

    public static boolean isFastRunSpeedSupported() {
        return profile() == Profile.V4_VERIFIED;
    }

    public static String detectedVersion() {
        LoadingModList loading = LoadingModList.get();
        if (loading != null) {
            IModFileInfo info = loading.getModFileById(MOD_ID);
            if (info != null) {
                for (IModInfo mod : info.getMods()) {
                    if (MOD_ID.equals(mod.getModId())) {
                        return mod.getVersion().toString();
                    }
                }
            }
        }
        ModList modList = ModList.get();
        if (modList != null) {
            return modList.getModContainerById(MOD_ID)
                    .map(c -> c.getModInfo().getVersion().toString())
                    .orElse("absent");
        }
        return "absent";
    }

    public static boolean isActive() {
        return isSupported() && HandlerCommonConfig.HANDLER.instance().enableParCoolIntegration;
    }

    /**
     * Server-safe check for whether ParCool's native stamina attributes apply to the active
     * stamina configuration, routed solely to the active verified adapter so v4 classes are never
     * loaded on v3 installs.
     */
    public static boolean usesParCoolStamina() {
        return switch (profile()) {
            case V4_VERIFIED -> invokeBoolean("com.otectus.runicskills.integration.parcool.ParCoolActionBridge", "usesParCoolStamina", true);
            case V3_VERIFIED -> invokeBoolean("com.otectus.runicskills.integration.parcool.ParCoolV3ActionBridge", "usesParCoolStamina", true);
            default -> false;
        };
    }

    /**
     * Client-UI check for whether ParCool's stamina passives should be shown in the Skills screen
     * (accounts for client-selected external stamina modes such as Epic Fight or Hunger on 3.4.3.3).
     */
    public static boolean usesParCoolStaminaForUi() {
        return switch (profile()) {
            case V4_VERIFIED -> invokeBoolean("com.otectus.runicskills.integration.parcool.ParCoolActionBridge", "usesParCoolStamina", true);
            case V3_VERIFIED -> invokeBoolean("com.otectus.runicskills.integration.parcool.ParCoolV3ActionBridge", "usesParCoolStaminaForUi", true);
            default -> false;
        };
    }

    private static boolean invokeBoolean(String className, String methodName, boolean fallback) {
        try {
            Class<?> cls = Class.forName(className);
            Object result = cls.getMethod(methodName).invoke(null);
            return result instanceof Boolean b ? b : fallback;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return fallback;
        }
    }

    private static Resolution resolve() {
        Resolution cached = cachedResolution;
        if (cached != null) return cached;

        IModFile modFile = findModFile();
        if (modFile == null) {
            Resolution res = new Resolution(Profile.ABSENT, "parcool mod file not installed");
            if (LoadingModList.get() != null || ModList.get() != null) {
                cachedResolution = res;
            }
            return res;
        }

        String version = detectedVersion();
        boolean hasV4SkillTree = hasResource(modFile, "com/alrex/parcool/common/skilltree/SkillTree.class");

        Resolution resolved;
        if (hasV4SkillTree) {
            if (!VERIFIED_V4_VERSION.equals(version)) {
                resolved = new Resolution(Profile.UNSUPPORTED,
                        "ParCool " + version + " ships SkillTree.class but differs from verified v4 pin " + VERIFIED_V4_VERSION);
            } else {
                String v4Check = verifyV4Archive(modFile);
                resolved = v4Check == null
                        ? new Resolution(Profile.V4_VERIFIED, "verified ParCool 4.0.2.0 SkillTree + attribute descriptors")
                        : new Resolution(Profile.UNSUPPORTED, "ParCool 4.0.2.0 signature mismatch: " + v4Check);
            }
        } else if (VERIFIED_V3_VERSION.equals(version)) {
            String v3Check = verifyV3Archive(modFile);
            resolved = v3Check == null
                    ? new Resolution(Profile.V3_VERIFIED, "verified ParCool 3.4.3.3 action-gating + attribute descriptors")
                    : new Resolution(Profile.UNSUPPORTED, "ParCool 3.4.3.3 signature mismatch: " + v3Check);
        } else {
            resolved = new Resolution(Profile.UNSUPPORTED,
                    "ParCool " + version + " is outside verified pins (" + VERIFIED_V3_VERSION + ", " + VERIFIED_V4_VERSION + ")");
        }
        cachedResolution = resolved;
        return resolved;
    }

    private static String verifyV4Archive(IModFile modFile) {
        ClassNode parkourability = readClassNode(modFile, "com/alrex/parcool/common/Parkourability.class");
        if (parkourability == null || !hasMethod(parkourability, "learned", "(Lcom/alrex/parcool/api/action/ActionEntry;)Z")) {
            return "missing Parkourability.learned(ActionEntry)Z";
        }
        ClassNode capabilities = readClassNode(modFile, "com/alrex/parcool/common/action/ActionCapabilities.class");
        if (capabilities == null || !hasMethod(capabilities, "unlock",
                "(Lnet/minecraft/server/level/ServerPlayer;Lcom/alrex/parcool/api/action/ActionEntry;)V")) {
            return "missing ActionCapabilities.unlock(ServerPlayer, ActionEntry)V";
        }
        ClassNode attrs = readClassNode(modFile, "com/alrex/parcool/api/ParCoolAttributes.class");
        if (attrs == null || !hasField(attrs, "MAX_STAMINA", null)
                || !hasField(attrs, "STAMINA_RECOVERY", null)
                || !hasField(attrs, "FAST_RUN_SPEED", null)) {
            return "missing ParCoolAttributes fields";
        }
        return null;
    }

    private static String verifyV3Archive(IModFile modFile) {
        ClassNode actionInfo = readClassNode(modFile, "com/alrex/parcool/common/info/ActionInfo.class");
        if (actionInfo == null || !hasMethod(actionInfo, "can", "(Ljava/lang/Class;)Z")) {
            return "missing ActionInfo.can(Class)Z";
        }
        ClassNode parkourability = readClassNode(modFile, "com/alrex/parcool/common/capability/Parkourability.class");
        if (parkourability == null
                || !hasMethod(parkourability, "get", "(Lnet/minecraft/world/entity/player/Player;)Lcom/alrex/parcool/common/capability/Parkourability;")
                || !hasMethod(parkourability, "getActionInfo", "()Lcom/alrex/parcool/common/info/ActionInfo;")
                || !hasMethod(parkourability, "getActionFromID", "(S)Lcom/alrex/parcool/common/action/Action;")) {
            return "missing v3 Parkourability descriptors";
        }
        ClassNode damageHandler = readClassNode(modFile, "com/alrex/parcool/common/handlers/PlayerDamageHandler.class");
        if (damageHandler == null
                || !hasMethod(damageHandler, "onAttack", "(Lnet/minecraftforge/event/entity/living/LivingAttackEvent;)V")
                || !hasMethod(damageHandler, "onFall", "(Lnet/minecraftforge/event/entity/living/LivingFallEvent;)V")) {
            return "missing v3 PlayerDamageHandler descriptors";
        }
        ClassNode syncMsg = readClassNode(modFile, "com/alrex/parcool/common/network/SyncActionStateMessage.class");
        if (syncMsg == null
                || !hasField(syncMsg, "buffer", "[B")
                || !hasMethod(syncMsg, "lambda$handleServer$0", "(Ljava/util/function/Supplier;)V")) {
            return "missing v3 SyncActionStateMessage server handler descriptors";
        }
        ClassNode attrs = readClassNode(modFile, "com/alrex/parcool/api/Attributes.class");
        if (attrs == null || !hasField(attrs, "MAX_STAMINA", null) || !hasField(attrs, "STAMINA_RECOVERY", null)) {
            return "missing v3 Attributes MAX_STAMINA / STAMINA_RECOVERY";
        }
        return null;
    }

    private static boolean hasResource(IModFile modFile, String slashPath) {
        Path p = modFile.findResource(slashPath.split("/"));
        return p != null && Files.exists(p);
    }

    private static ClassNode readClassNode(IModFile modFile, String slashPath) {
        Path p = modFile.findResource(slashPath.split("/"));
        if (p == null || !Files.exists(p)) return null;
        try {
            byte[] bytes = Files.readAllBytes(p);
            ClassNode node = new ClassNode();
            new ClassReader(bytes).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return node;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static boolean hasMethod(ClassNode node, String name, String desc) {
        if (node.methods == null) return false;
        return node.methods.stream().anyMatch(m -> name.equals(m.name) && (desc == null || desc.equals(m.desc)));
    }

    private static boolean hasField(ClassNode node, String name, String desc) {
        if (node.fields == null) return false;
        return node.fields.stream().anyMatch(f -> name.equals(f.name) && (desc == null || desc.equals(f.desc)));
    }

    private static IModFile findModFile() {
        LoadingModList loading = LoadingModList.get();
        if (loading != null) {
            IModFileInfo info = loading.getModFileById(MOD_ID);
            if (info != null) return info.getFile();
        }
        ModList modList = ModList.get();
        if (modList != null) {
            IModFileInfo info = modList.getModFileById(MOD_ID);
            if (info != null) return info.getFile();
        }
        return null;
    }
}

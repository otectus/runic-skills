package com.otectus.runicskills.integration;

import com.otectus.runicskills.handler.HandlerCommonConfig;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.LoadingModList;
import net.minecraftforge.fml.loading.moddiscovery.ModFileInfo;
import net.minecraftforge.forgespi.language.IModInfo;
import net.minecraftforge.forgespi.locating.IModFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Classload-safe presence and archive-signature probe for Epic Fight (Forge 1.20.1) and Official
 * Epic ParCool without referencing any {@code yesman.epicfight} class.
 */
public final class EpicFightPresence {
    public static final String MOD_ID = "epicfight";
    public static final String EPIC_PARCOOL_MOD_ID = "epicparcool";
    public static final String VERIFIED_VERSION = "20.15.5";

    public enum Profile {
        ABSENT,
        VERIFIED,
        COMPATIBLE_API,
        UNSUPPORTED
    }

    private record Resolution(Profile profile, String detail) {}

    private static volatile Resolution cachedResolution;

    private EpicFightPresence() {
    }

    public static boolean isModLoaded() {
        ModList modList = ModList.get();
        if (modList != null) {
            return modList.isLoaded(MOD_ID);
        }
        LoadingModList loading = LoadingModList.get();
        return loading != null && loading.getModFileById(MOD_ID) != null;
    }

    public static boolean isEpicParCoolLoaded() {
        ModList modList = ModList.get();
        if (modList != null) {
            return modList.isLoaded(EPIC_PARCOOL_MOD_ID);
        }
        LoadingModList loading = LoadingModList.get();
        return loading != null && loading.getModFileById(EPIC_PARCOOL_MOD_ID) != null;
    }

    public static Profile profile() {
        return resolve().profile();
    }

    public static String verificationDetail() {
        return resolve().detail();
    }

    public static boolean isSupported() {
        Profile p = profile();
        return p == Profile.VERIFIED || p == Profile.COMPATIBLE_API;
    }

    public static boolean isActive() {
        return isSupported() && HandlerCommonConfig.HANDLER.instance().enableEpicFightIntegration;
    }

    public static String detectedVersion() {
        return detectModVersion(MOD_ID);
    }

    public static String detectedEpicParCoolVersion() {
        return detectModVersion(EPIC_PARCOOL_MOD_ID);
    }

    private static String detectModVersion(String modId) {
        LoadingModList loading = LoadingModList.get();
        if (loading != null) {
            ModFileInfo info = loading.getModFileById(modId);
            if (info != null) {
                for (IModInfo mod : info.getMods()) {
                    if (modId.equals(mod.getModId())) {
                        return mod.getVersion().toString();
                    }
                }
            }
        }
        ModList modList = ModList.get();
        if (modList != null) {
            return modList.getModContainerById(modId)
                    .map(c -> c.getModInfo().getVersion().toString())
                    .orElse("absent");
        }
        return "absent";
    }

    private static Resolution resolve() {
        Resolution cached = cachedResolution;
        if (cached != null) return cached;

        IModFile modFile = findModFile();
        if (modFile == null) {
            Resolution res = new Resolution(Profile.ABSENT, "epicfight mod file not installed");
            if (LoadingModList.get() != null || ModList.get() != null) {
                cachedResolution = res;
            }
            return res;
        }

        String version = detectedVersion();
        String apiMismatch = verifyArchiveSignatures(modFile);
        Resolution resolved;
        if (apiMismatch != null) {
            resolved = new Resolution(Profile.UNSUPPORTED,
                    "Epic Fight " + version + " public API signature mismatch (" + apiMismatch
                            + "); Runic combat adapter stands down so native Epic Fight remains playable");
        } else if (VERIFIED_VERSION.equals(version)) {
            resolved = new Resolution(Profile.VERIFIED,
                    "verified Epic Fight " + VERIFIED_VERSION + " Forge event + capability descriptors");
        } else {
            resolved = new Resolution(Profile.COMPATIBLE_API,
                    "Epic Fight " + version + " matches verified 20.x public API descriptors (pinned reference: "
                            + VERIFIED_VERSION + ")");
        }
        cachedResolution = resolved;
        return resolved;
    }

    private static String verifyArchiveSignatures(IModFile modFile) {
        ClassNode caps = readClassNode(modFile, "yesman/epicfight/world/capabilities/EpicFightCapabilities.class");
        if (caps == null
                || !hasMethod(caps, "getItemStackCapability", "(Lnet/minecraft/world/item/ItemStack;)Lyesman/epicfight/world/capabilities/item/CapabilityItem;")
                || !hasMethod(caps, "getEntityPatch", "(Lnet/minecraft/world/entity/Entity;Ljava/lang/Class;)Lyesman/epicfight/world/capabilities/entitypatch/EntityPatch;")) {
            return "missing EpicFightCapabilities descriptors";
        }
        ClassNode capItem = readClassNode(modFile, "yesman/epicfight/world/capabilities/item/CapabilityItem.class");
        if (capItem == null
                || !hasMethod(capItem, "isEmpty", "()Z")
                || !hasMethod(capItem, "canBePlacedOffhand", "()Z")
                || !hasMethod(capItem, "checkOffhandValid", "(Lyesman/epicfight/world/capabilities/entitypatch/LivingEntityPatch;)Z")) {
            return "missing CapabilityItem descriptors";
        }
        ClassNode playerPatch = readClassNode(modFile, "yesman/epicfight/world/capabilities/entitypatch/player/PlayerPatch.class");
        if (playerPatch == null
                || !hasMethod(playerPatch, "getEventListener", "()Lyesman/epicfight/world/entity/eventlistener/PlayerEventListener;")
                || !hasMethod(playerPatch, "isEpicFightMode", "()Z")) {
            return "missing PlayerPatch descriptors";
        }
        ClassNode serverPatch = readClassNode(modFile, "yesman/epicfight/world/capabilities/entitypatch/player/ServerPlayerPatch.class");
        if (serverPatch == null) {
            return "missing ServerPlayerPatch.class";
        }
        ClassNode dmgSrc = readClassNode(modFile, "yesman/epicfight/world/damagesource/EpicFightDamageSource.class");
        if (dmgSrc == null
                || !hasMethod(dmgSrc, "getUsedItem", "()Lnet/minecraft/world/item/ItemStack;")
                || !hasMethod(dmgSrc, "getAnimation", null)) {
            return "missing EpicFightDamageSource.getUsedItem/getAnimation";
        }
        ClassNode eventType = readClassNode(modFile, "yesman/epicfight/world/entity/eventlistener/PlayerEventListener$EventType.class");
        if (eventType == null
                || !hasField(eventType, "SKILL_CAST_EVENT", null)
                || !hasField(eventType, "BASIC_ATTACK_EVENT", null)
                || !hasField(eventType, "DODGE_SUCCESS_EVENT", null)
                || !hasField(eventType, "ATTACK_PHASE_END_EVENT", null)
                || !hasField(eventType, "ATTACK_ANIMATION_END_EVENT", null)) {
            return "missing PlayerEventListener$EventType constants";
        }
        ClassNode skillCast = readClassNode(modFile, "yesman/epicfight/world/entity/eventlistener/SkillCastEvent.class");
        if (skillCast == null
                || !hasMethod(skillCast, "getSkillContainer", "()Lyesman/epicfight/skill/SkillContainer;")
                || !hasMethod(skillCast, "setSkillExecutable", "(Z)V")) {
            return "missing SkillCastEvent descriptors";
        }
        ClassNode skillCats = readClassNode(modFile, "yesman/epicfight/skill/SkillCategories.class");
        if (skillCats == null
                || !hasField(skillCats, "BASIC_ATTACK", null)
                || !hasField(skillCats, "WEAPON_INNATE", null)
                || !hasField(skillCats, "GUARD", null)
                || !hasField(skillCats, "DODGE", null)) {
            return "missing SkillCategories constants";
        }
        return null;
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
            ModFileInfo info = loading.getModFileById(MOD_ID);
            if (info != null) return info.getFile();
        }
        ModList modList = ModList.get();
        if (modList != null) {
            return modList.getModContainerById(MOD_ID)
                    .map(c -> c.getModInfo().getOwningFile().getFile())
                    .orElse(null);
        }
        return null;
    }
}

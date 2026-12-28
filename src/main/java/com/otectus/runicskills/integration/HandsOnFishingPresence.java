package com.otectus.runicskills.integration;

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
 * Presence and ASM archive-signature probe for Hands-On Fishing without loading any
 * {@code com.pockyl.handson_fishing.*} class.
 *
 * <p>Safe at mixin-plugin time (via {@link LoadingModList}) and during mod construction/runtime.
 * Reads class descriptors directly from the Hands-On Fishing mod archive via ASM so target classes
 * are never loaded prematurely, unverified versions fall back cleanly to {@link Profile#UNSUPPORTED}
 * leaving native Hands-On Fishing untouched, and absence yields {@link Profile#ABSENT}.</p>
 */
public final class HandsOnFishingPresence {
    public static final String MOD_ID = "handson_fishing";

    public enum Profile {
        ABSENT,
        VERIFIED,
        UNSUPPORTED
    }

    private record Resolution(Profile profile, boolean retiresTideRods, String detail) {}

    private static volatile Resolution cachedResolution;

    private HandsOnFishingPresence() {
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

    public static boolean isVerified() {
        return profile() == Profile.VERIFIED;
    }

    /**
     * True when Hands-On Fishing is installed and owns fishing rod items (retiring Tide's rods
     * and making {@code RodItem.isDamageable()} return {@code false}), so Tide's rod-durability
     * wear-avoidance perks/Powers cannot apply.
     */
    public static boolean ownsRodDurability() {
        Resolution res = resolve();
        return res.profile() != Profile.ABSENT && res.retiresTideRods();
    }

    public static String verificationDetail() {
        return resolve().detail();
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

    private static Resolution resolve() {
        Resolution cached = cachedResolution;
        if (cached != null) return cached;

        IModFile modFile = findModFile();
        if (modFile == null) {
            Resolution res = new Resolution(Profile.ABSENT, false, "handson_fishing mod file not installed");
            if (LoadingModList.get() != null || ModList.get() != null) {
                cachedResolution = res;
            }
            return res;
        }

        boolean retiresTideRods = hasResource(modFile, "com/pockyl/handson_fishing/compat/tide/TideRods.class")
                && hasResource(modFile, "com/pockyl/handson_fishing/rod/RodItem.class");
        String mismatch = verifyArchive(modFile);
        Resolution resolved = mismatch == null
                ? new Resolution(Profile.VERIFIED, retiresTideRods,
                        "verified Hands-On Fishing " + detectedVersion() + " tackle/cast/landing/bridge descriptors")
                : new Resolution(Profile.UNSUPPORTED, retiresTideRods,
                        "Hands-On Fishing " + detectedVersion() + " signature mismatch: " + mismatch);
        cachedResolution = resolved;
        return resolved;
    }

    private static String verifyArchive(IModFile modFile) {
        ClassNode projectMmo = readClassNode(modFile, "com/pockyl/handson_fishing/compat/ProjectMmo.class");
        if (projectMmo == null || !hasMethod(projectMmo, "allows",
                "(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)Z")) {
            return "missing ProjectMmo.allows(Player, ItemStack)Z";
        }
        ClassNode tackle = readClassNode(modFile, "com/pockyl/handson_fishing/tackle/TackleEntity.class");
        if (tackle == null
                || !hasMethod(tackle, "cast",
                        "(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)Lcom/pockyl/handson_fishing/tackle/TackleEntity;")
                || !hasMethod(tackle, "angler", "()Lnet/minecraft/world/entity/player/Player;")
                || !hasMethod(tackle, "rod", "()Lnet/minecraft/world/item/ItemStack;")
                || !hasMethod(tackle, "onLine", "()Lcom/pockyl/handson_fishing/tackle/Catch;")) {
            return "missing TackleEntity cast/angler/rod/onLine descriptors";
        }
        ClassNode catchNode = readClassNode(modFile, "com/pockyl/handson_fishing/tackle/Catch.class");
        if (catchNode == null
                || !hasMethod(catchNode, "fullWait", "()I")
                || !hasMethod(catchNode, "hook", "(Ljava/util/List;Lnet/minecraft/world/item/ItemStack;)V")
                || !hasField(catchNode, "tackle", "Lcom/pockyl/handson_fishing/tackle/TackleEntity;")
                || !hasField(catchNode, "fromLava", "Z")
                || !hasField(catchNode, "fromAir", "Z")) {
            return "missing Catch fullWait/hook/tackle/fromLava/fromAir descriptors";
        }
        ClassNode fight = readClassNode(modFile, "com/pockyl/handson_fishing/tackle/FishFight.class");
        if (fight == null || !hasMethod(fight, "escaping", "(FFZ)Lcom/pockyl/handson_fishing/tackle/FishFight;")) {
            return "missing FishFight.escaping(FFZ)FishFight";
        }
        ClassNode catchRoll = readClassNode(modFile, "com/pockyl/handson_fishing/tackle/CatchRoll.class");
        if (catchRoll == null || !hasMethod(catchRoll, "roll",
                "(Lcom/pockyl/handson_fishing/tackle/TackleEntity;Lcom/pockyl/handson_fishing/tackle/CatchRoll$Pools;)Ljava/util/List;")) {
            return "missing CatchRoll.roll(TackleEntity, Pools)List";
        }
        ClassNode landing = readClassNode(modFile, "com/pockyl/handson_fishing/tackle/Landing.class");
        if (landing == null
                || !hasMethod(landing, "land",
                        "(Lcom/pockyl/handson_fishing/tackle/TackleEntity;Lnet/minecraft/world/entity/player/Player;Z)V")
                || !hasMethod(landing, "useBait",
                        "(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/util/RandomSource;)Z")) {
            return "missing Landing land/useBait descriptors";
        }
        ClassNode anglerLink = readClassNode(modFile, "com/pockyl/handson_fishing/tackle/AnglerLink.class");
        if (anglerLink == null
                || !hasMethod(anglerLink, "of", "(Lnet/minecraft/world/entity/player/Player;)Lcom/pockyl/handson_fishing/tackle/TackleEntity;")
                || !hasMethod(anglerLink, "fishing", "(Lnet/minecraft/world/entity/player/Player;)Z")) {
            return "missing AnglerLink of/fishing descriptors";
        }
        ClassNode tideBridge = readClassNode(modFile, "com/pockyl/handson_fishing/compat/tide/TideBridge.class");
        if (tideBridge == null || !hasMethod(tideBridge, "context",
                "(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/item/ItemStack;ILnet/minecraft/util/RandomSource;FLjava/lang/String;)Lcom/li64/tide/data/fishing/FishingContext;")) {
            return "missing TideBridge.context(...)FishingContext";
        }
        ClassNode tideCompat = readClassNode(modFile, "com/pockyl/handson_fishing/compat/Tide.class");
        if (tideCompat == null || !hasMethod(tideCompat, "landed",
                "(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;)V")) {
            return "missing compat.Tide.landed(ServerPlayer, ItemStack)V";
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

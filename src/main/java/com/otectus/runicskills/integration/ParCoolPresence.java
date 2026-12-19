package com.otectus.runicskills.integration;

import com.otectus.runicskills.handler.HandlerCommonConfig;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforgespi.language.IModFileInfo;
import net.neoforged.neoforgespi.language.IModInfo;
import net.neoforged.neoforgespi.locating.IModFile;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Presence and capability probe for ParCool without naming any {@code com.alrex} class.
 *
 * <p>Safe at mixin-plugin time (via {@link LoadingModList}) and during mod construction/runtime.
 * Checks for ParCool 4.x's {@code SkillTree.class} inside the mod archive without loading the
 * class so ParCool 3.x installs and absent installs degrade cleanly without classloader or mixin
 * errors.
 */
public final class ParCoolPresence {
    public static final String MOD_ID = "parcool";

    private static volatile Boolean cachedSkillTreeSupported;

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

    /**
     * True when ParCool is installed and ships the 4.x SkillTree API ({@code SkillTree.class}).
     * Evaluated via resource lookup rather than {@code Class.forName} so mixin target classes are
     * never loaded prematurely.
     */
    public static boolean isSkillTreeSupported() {
        Boolean cached = cachedSkillTreeSupported;
        if (cached != null) return cached;

        boolean supported = false;
        IModFile modFile = findModFile();
        if (modFile != null) {
            Path skillTreeClass = modFile.findResource(
                    "com", "alrex", "parcool", "common", "skilltree", "SkillTree.class");
            supported = skillTreeClass != null && Files.exists(skillTreeClass);
        }
        cachedSkillTreeSupported = supported;
        return supported;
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
        return isSkillTreeSupported() && HandlerCommonConfig.HANDLER.instance().enableParCoolIntegration;
    }

    private static IModFile findModFile() {
        LoadingModList loading = LoadingModList.get();
        if (loading != null) {
            IModFileInfo info = loading.getModFileById(MOD_ID);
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

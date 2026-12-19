package com.otectus.runicskills.common.capability;

import com.otectus.runicskills.support.ProjectRoot;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards the one-owner-per-copy policy that replaced the Forge {@code LazySkillCapability}
 * invariant.
 *
 * <p>On Forge the regression was a capability that died before {@code PlayerEvent.Clone} ran, so no
 * copy happened and the respawned player's blank capability overwrote their progression (1.7.0). On
 * NeoForge the attachment cannot die, but the same wipe has a mirror image: two copies. NeoForge
 * copies a serializable attachment itself on every non-death clone, and on death too when the type
 * opts into {@code copyOnDeath}. {@code PlayerLifecycleHandler.onPlayerClone} copies on death
 * through {@link SkillCapability#copyFrom}, which applies the death policy. If both owners copied, the
 * handler's death-policy copy would be applied over (or under) NeoForge's raw copy, and which one
 * survived would depend on listener order.
 *
 * <p>This pins the shape: the type does not opt into {@code copyOnDeath}, and the handler copies only
 * when {@code isWasDeath()}. The behaviour is exercised by {@code PlayerLifecycleGameTest}.
 */
class SkillAttachmentClonePolicyTest {

    private static final Path REGISTRY =
            ProjectRoot.path("src/main/java/com/otectus/runicskills/registry/RegistryCapabilities.java");
    private static final Path LIFECYCLE =
            ProjectRoot.path("src/main/java/com/otectus/runicskills/registry/events/PlayerLifecycleHandler.java");

    private static String code(Path path) throws IOException {
        assertTrue(Files.exists(path), path + " not found; if the class moved, update this test rather than deleting it.");
        return Files.readString(path).replaceAll("(?s)/\\*.*?\\*/", " ").replaceAll("(?m)//.*$", " ");
    }

    private static String body(String code, String signature) {
        int start = code.indexOf(signature);
        assertTrue(start >= 0, "Expected `" + signature + "`");
        int open = code.indexOf('{', start);
        int end = open;
        for (int depth = 0; end < code.length(); end++) {
            if (code.charAt(end) == '{') depth++;
            else if (code.charAt(end) == '}' && --depth == 0) break;
        }
        return code.substring(open, Math.min(end + 1, code.length()));
    }

    @Test
    void theAttachmentDoesNotCopyItselfOnDeath() throws IOException {
        String registry = code(REGISTRY);
        assertTrue(registry.contains("ATTACHMENT_TYPES.register(\"skills\""),
                "The progression attachment must keep the Forge capability's id, runicskills:skills");
        assertFalse(registry.contains("copyOnDeath"),
                "The skills attachment must not opt into copyOnDeath: PlayerLifecycleHandler owns the "
                        + "death copy, and a second owner makes the surviving copy depend on listener order.");
    }

    @Test
    void theLifecycleHandlerCopiesOnDeathOnly() throws IOException {
        String body = body(code(LIFECYCLE), "public void onPlayerClone(PlayerEvent.Clone event)");
        int guard = body.indexOf("if (event.isWasDeath())");
        int copy = body.indexOf(".copyFrom(");
        assertTrue(guard >= 0 && copy > guard,
                "onPlayerClone must copy progression inside an isWasDeath() guard. Body was: " + body);
        assertTrue(body.indexOf(".copyFrom(", copy + 1) < 0,
                "onPlayerClone must copy progression once. Body was: " + body);
    }
}

package com.otectus.runicskills.gametest;

import com.google.gson.JsonParser;
import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.integration.lock.LockAudit;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * {@code /skills locks audit} writes its report on a server whose rule table holds typed targets
 * ({@code item:minecraft:...}) beside legacy ids. Production validation found the audit parsing every
 * claim key as a bare resource location, which threw on the typed keys.
 */
@GameTestHolder(RunicSkills.MOD_ID)
@PrefixGameTestTemplate(false)
public class LockAuditGameTest {
    @GameTest(template = "empty")
    public static void theLockAuditWritesAReportOverTypedAndLegacyClaims(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        Path report = server.getServerDirectory().resolve("debug/runicskills-locks.json");
        try {
            LockAudit.write(server);
            var json = JsonParser.parseString(Files.readString(report)).getAsJsonObject();
            if (!json.has("items")) throw new GameTestAssertException("the lock audit has no items section: " + json.keySet());
        } catch (java.io.IOException | RuntimeException failure) {
            if (failure instanceof GameTestAssertException assertion) throw assertion;
            throw GameTestHolders.describe(failure);
        }
        helper.succeed();
    }
}

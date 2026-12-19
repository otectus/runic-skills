package com.otectus.runicskills.gametest;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.common.migration.LegacyForgeImport;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A Forge 1.20.1 player record, as Minecraft's data fixer hands it to {@code Entity.load} after a
 * world upgrade, is imported once, and never over a NeoForge record.
 *
 * <p>The Forge record is built from a real NeoForge save of a populated player: its
 * {@code runicskills:skills} attachment moves to {@code ForgeCaps} and its persistent data to
 * {@code ForgeData}, which is exactly where the Forge line wrote the same compounds.
 */
@GameTestHolder(RunicSkills.MOD_ID)
@PrefixGameTestTemplate(false)
public class LegacyForgeImportGameTest {
    private static final String EMPTY = "empty";
    private static final String DAY_STAMP = "runicskills.catch_of_the_day";
    private static final String MIGRATION_VERSION = "rs_attr_migration_version";
    private static final String MANY_WATERS = "runicskills:many_waters_session";
    private static final String FOREIGN = "othermod:forge_only_key";

    private static SkillCapability capabilityOf(ServerPlayer player, String who) {
        SkillCapability capability = SkillCapability.get(player);
        if (capability == null) throw new GameTestAssertException(who + " has no Runic Skills attachment");
        return capability;
    }

    /** A save of a populated player, rewritten into the Forge 1.20.1 layout. */
    private static CompoundTag forgeShapedSave(GameTestHelper helper, String name, SkillCapability[] source) {
        ServerPlayer original = MockPlayers.connectedServerPlayer(helper, name);
        SkillCapability live = capabilityOf(original, "the source player");
        CapabilityFixtures.populate(live);
        source[0] = live;
        CompoundTag saved = original.saveWithoutId(new CompoundTag());

        CompoundTag attachments = saved.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY);
        CompoundTag skills = attachments.getCompound(LegacyForgeImport.SKILLS_ID);
        if (skills.isEmpty()) throw new GameTestAssertException("the NeoForge save has no runicskills:skills attachment");
        attachments.remove(LegacyForgeImport.SKILLS_ID);
        if (attachments.isEmpty()) saved.remove(AttachmentHolder.ATTACHMENTS_NBT_KEY);
        CompoundTag caps = new CompoundTag();
        caps.put(LegacyForgeImport.SKILLS_ID, skills);
        saved.put(LegacyForgeImport.FORGE_CAPS, caps);

        saved.remove("NeoForgeData");
        CompoundTag forgeData = new CompoundTag();
        forgeData.putLong(DAY_STAMP, 42L);
        forgeData.putInt(MIGRATION_VERSION, 2);
        forgeData.putString(FOREIGN, "not ours");
        CompoundTag persisted = new CompoundTag();
        CompoundTag session = new CompoundTag();
        session.putInt("debt", 3);
        persisted.put(MANY_WATERS, session);
        persisted.putBoolean("othermod:persisted", true);
        forgeData.put(Player.PERSISTED_NBT_TAG, persisted);
        saved.put(LegacyForgeImport.FORGE_DATA, forgeData);
        return saved;
    }

    @GameTest(template = EMPTY)
    public static void forgeProgressionAndOwnedDataAreImported(GameTestHelper helper) {
        SkillCapability[] source = new SkillCapability[1];
        CompoundTag forgeSave = forgeShapedSave(helper, "forge_import_source", source);

        ServerPlayer loaded = MockPlayers.connectedServerPlayer(helper, "forge_import_target");
        loaded.load(forgeSave);

        String difference = CapabilityFixtures.difference(source[0], capabilityOf(loaded, "the imported player"));
        if (difference != null) throw new GameTestAssertException("Forge progression was not imported: " + difference);

        CompoundTag data = loaded.getPersistentData();
        if (data.getLong(DAY_STAMP) != 42L) throw new GameTestAssertException("a Runic ForgeData key was not imported: " + data);
        if (data.getInt(MIGRATION_VERSION) != 2) throw new GameTestAssertException("the attribute migration marker was not imported: " + data);
        if (data.contains(FOREIGN)) throw new GameTestAssertException("another mod's ForgeData key was imported: " + data);
        CompoundTag persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        if (persisted.getCompound(MANY_WATERS).getInt("debt") != 3)
            throw new GameTestAssertException("a Runic PlayerPersisted key was not imported: " + persisted);
        if (persisted.contains("othermod:persisted"))
            throw new GameTestAssertException("another mod's PlayerPersisted key was imported: " + persisted);

        CompoundTag marker = data.getCompound(LegacyForgeImport.MARKER);
        if (marker.getInt("version") != LegacyForgeImport.MARKER_VERSION || !marker.getBoolean("progression"))
            throw new GameTestAssertException("the import marker is missing or wrong: " + marker);

        // The next save is NeoForge-shaped: the attachment and NeoForgeData carry everything, and the
        // Forge compounds are gone for good.
        CompoundTag resaved = loaded.saveWithoutId(new CompoundTag());
        if (resaved.contains(LegacyForgeImport.FORGE_CAPS) || resaved.contains(LegacyForgeImport.FORGE_DATA))
            throw new GameTestAssertException("a Forge compound survived the first NeoForge save");
        if (!resaved.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY).contains(LegacyForgeImport.SKILLS_ID, Tag.TAG_COMPOUND))
            throw new GameTestAssertException("the imported progression was not saved as an attachment");

        // A second load of the NeoForge save imports nothing and changes nothing.
        ServerPlayer again = MockPlayers.connectedServerPlayer(helper, "forge_import_again");
        again.load(resaved);
        difference = CapabilityFixtures.difference(source[0], capabilityOf(again, "the reloaded player"));
        if (difference != null) throw new GameTestAssertException("the imported progression did not survive a NeoForge save: " + difference);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void aNeoForgeRecordIsNeverOverwrittenByAForgeOne(GameTestHelper helper) {
        SkillCapability[] source = new SkillCapability[1];
        CompoundTag forgeSave = forgeShapedSave(helper, "forge_conflict_source", source);

        // The same record also carries a NeoForge attachment (a blank player) and a NeoForge value
        // for one of the keys. Both must win.
        ServerPlayer blank = MockPlayers.connectedServerPlayer(helper, "forge_conflict_blank");
        CompoundTag neoforge = blank.saveWithoutId(new CompoundTag());
        CompoundTag attachments = neoforge.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY);
        if (!attachments.contains(LegacyForgeImport.SKILLS_ID))
            throw new GameTestAssertException("the blank player's save has no runicskills:skills attachment");
        forgeSave.put(AttachmentHolder.ATTACHMENTS_NBT_KEY, attachments.copy());
        CompoundTag neoData = new CompoundTag();
        neoData.putLong(DAY_STAMP, 7L);
        forgeSave.put("NeoForgeData", neoData);

        ServerPlayer loaded = MockPlayers.connectedServerPlayer(helper, "forge_conflict_target");
        loaded.load(forgeSave);

        String difference = CapabilityFixtures.difference(capabilityOf(blank, "the blank player"),
                capabilityOf(loaded, "the loaded player"));
        if (difference != null)
            throw new GameTestAssertException("a Forge record was imported over a NeoForge attachment: " + difference);
        CompoundTag data = loaded.getPersistentData();
        if (data.getLong(DAY_STAMP) != 7L)
            throw new GameTestAssertException("a ForgeData value replaced a NeoForgeData value: " + data);
        if (data.getInt(MIGRATION_VERSION) != 2)
            throw new GameTestAssertException("a key only the Forge record had was not imported: " + data);
        if (data.getCompound(LegacyForgeImport.MARKER).getBoolean("progression"))
            throw new GameTestAssertException("the marker claims progression was imported: " + data.getCompound(LegacyForgeImport.MARKER));
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void anOrdinaryNeoForgeSaveIsUntouched(GameTestHelper helper) {
        ServerPlayer original = MockPlayers.connectedServerPlayer(helper, "forge_none_source");
        CapabilityFixtures.populate(capabilityOf(original, "the source player"));
        CompoundTag saved = original.saveWithoutId(new CompoundTag());

        ServerPlayer loaded = MockPlayers.connectedServerPlayer(helper, "forge_none_target");
        loaded.load(saved);
        if (loaded.getPersistentData().contains(LegacyForgeImport.MARKER))
            throw new GameTestAssertException("a NeoForge save was treated as a Forge import");
        String difference = CapabilityFixtures.difference(capabilityOf(original, "the source player"),
                capabilityOf(loaded, "the loaded player"));
        if (difference != null) throw new GameTestAssertException("a NeoForge save did not round-trip: " + difference);
        helper.succeed();
    }
}

package com.otectus.runicskills.handler;

import com.otectus.runicskills.config.Configuration;
import com.otectus.runicskills.config.models.TitleModel;
import com.otectus.runicskills.config.storage.ConfigHolder;
import dev.isxander.yacl3.config.v2.api.SerialEntry;

import java.util.List;

public class HandlerTitlesConfig {

    // Server-safe: ConfigHolder replaces the previous YACL ConfigClassHandler. See
    // HandlerCommonConfig for the full explanation.
    public static final ConfigHolder<HandlerTitlesConfig> HANDLER = new ConfigHolder<>(
            HandlerTitlesConfig.class,
            Configuration.getAbsoluteDirectory().resolve("runicskills.titles.json5"),
            HandlerTitlesConfig::new);

    @SerialEntry(comment = "Titles list")
    // Every title defined here are the default titles from the original mod
    public List<TitleModel> titleList = withImmersiveDefaults(List.of(new TitleModel(),
            new TitleModel("fighter", List.of("skill/Strength/greater_or_equal/16"), false),
            new TitleModel("fighter_great", List.of("skill/Strength/greater_or_equal/32"), false),
            new TitleModel("warrior", List.of("skill/Constitution/greater_or_equal/16"), false),
            new TitleModel("warrior_great", List.of("skill/Constitution/greater_or_equal/32"), false),
            new TitleModel("ranger", List.of("skill/Dexterity/greater_or_equal/16"), false),
            new TitleModel("ranger_great", List.of("skill/Dexterity/greater_or_equal/32"), false),
            new TitleModel("tank", List.of("skill/Endurance/greater_or_equal/16"), false),
            new TitleModel("tank_great", List.of("skill/Endurance/greater_or_equal/32"), false),
            new TitleModel("alchemist", List.of("skill/Intelligence/greater_or_equal/16"), false),
            new TitleModel("alchemist_great", List.of("skill/Intelligence/greater_or_equal/32"), false),
            new TitleModel("miner", List.of("skill/Building/greater_or_equal/16"), false),
            new TitleModel("miner_great", List.of("skill/Building/greater_or_equal/32"), false),
            new TitleModel("magician", List.of("skill/Magic/greater_or_equal/16"), false),
            new TitleModel("magician_great", List.of("skill/Magic/greater_or_equal/32"), false),
            new TitleModel("lucky_one", List.of("skill/Fortune/greater_or_equal/16"), false),
            new TitleModel("lucky_one_great", List.of("skill/Fortune/greater_or_equal/32"), false),
            new TitleModel("dragon_slayer", List.of("EntityKilled/ender_dragon/greater_or_equal/10"), false),
            new TitleModel("player_killer", List.of("EntityKilled/player/greater_or_equal/100"), false),
            new TitleModel("mob_killer", List.of("stat/mob_kills/greater_or_equal/100"), false),
            new TitleModel("mob_killer_great", List.of("stat/mob_kills/greater_or_equal/1000"), false),
            new TitleModel("mob_killer_master", List.of("stat/mob_kills/greater_or_equal/10000"), false),
            new TitleModel("hero", List.of("stat/raid_win/greater_or_equal/100"), false),
            new TitleModel("villain", List.of("EntityKilled/villager/greater_or_equal/100"), false),
            new TitleModel("fisherman", List.of("stat/fish_caught/greater_or_equal/100"), false),
            new TitleModel("fisherman_great", List.of("stat/fish_caught/greater_or_equal/1000"), false),
            new TitleModel("fisherman_master", List.of("stat/fish_caught/greater_or_equal/10000"), false),
            new TitleModel("enchanter", List.of("stat/enchant_item/greater_or_equal/10"), false),
            new TitleModel("enchanter_great", List.of("stat/enchant_item/greater_or_equal/100"), false),
            new TitleModel("enchanter_master", List.of("stat/enchant_item/greater_or_equal/1000"), false),
            new TitleModel("survivor", List.of("stat/time_since_death/greater_or_equal/2400000"), false),
            new TitleModel("businessman", List.of("stat/traded_with_villager/greater_or_equal/100"), false),
            new TitleModel("driver_boat", List.of("stat/boat_one_cm/greater_or_equal/1000000"), false),
            new TitleModel("driver_cart", List.of("stat/minecart_one_cm/greater_or_equal/1000000"), false),
            new TitleModel("rider_horse", List.of("stat/horse_one_cm/greater_or_equal/1000000"), false),
            new TitleModel("rider_pig", List.of("stat/pig_one_cm/greater_or_equal/1000000"), false),
            new TitleModel("rider_strider", List.of("stat/strider_one_cm/greater_or_equal/1000000"), false),
            new TitleModel("traveler_nether", List.of("special/dimension/equals/minecraft:the_nether"), false, true),
            new TitleModel("traveler_end", List.of("special/dimension/equals/minecraft:the_end"), false, true),

            // Hybrid build titles
            new TitleModel("battlemage", List.of("skill/Strength/greater_or_equal/20", "skill/Magic/greater_or_equal/20"), false),
            new TitleModel("spellblade", List.of("skill/Dexterity/greater_or_equal/20", "skill/Magic/greater_or_equal/20"), false),
            new TitleModel("paladin", List.of("skill/Constitution/greater_or_equal/20", "skill/Wisdom/greater_or_equal/20"), false),
            new TitleModel("runesmith", List.of("skill/Building/greater_or_equal/32", "skill/Wisdom/greater_or_equal/32"), false),
            new TitleModel("warlord", List.of("skill/Strength/greater_or_equal/32", "skill/Endurance/greater_or_equal/32"), false),
            new TitleModel("juggernaut", List.of("skill/Endurance/greater_or_equal/32", "skill/Constitution/greater_or_equal/32"), false),
            new TitleModel("shadow", List.of("skill/Dexterity/greater_or_equal/32", "skill/Fortune/greater_or_equal/32"), false),

            // Mastery titles
            new TitleModel("archmage", List.of("skill/Magic/greater_or_equal/32"), false),
            new TitleModel("sage", List.of("skill/Wisdom/greater_or_equal/32"), false),

            // Global level titles
            new TitleModel("grandmaster", List.of("GlobalLevel/global/greater_or_equal/224"), false),
            new TitleModel("transcendent", List.of("GlobalLevel/global/greater_or_equal/256"), false),

            // Boss kill titles - Ice and Fire
            new TitleModel("fire_dragon_slayer", List.of("EntityKilled/iceandfire:fire_dragon/greater_or_equal/1"), false),
            new TitleModel("ice_dragon_slayer", List.of("EntityKilled/iceandfire:ice_dragon/greater_or_equal/1"), false),
            new TitleModel("lightning_dragon_slayer", List.of("EntityKilled/iceandfire:lightning_dragon/greater_or_equal/1"), false),

            // Boss kill titles - Cataclysm
            new TitleModel("abyssal_champion", List.of("EntityKilled/cataclysm:the_leviathan/greater_or_equal/1"), false),
            new TitleModel("ancient_slayer", List.of("EntityKilled/cataclysm:netherite_monstrosity/greater_or_equal/1"), false),

            // Thematic hybrid titles
            new TitleModel("blood_mage", List.of("skill/Magic/greater_or_equal/24", "skill/Constitution/greater_or_equal/20"), false),
            new TitleModel("polymath", List.of("skill/Strength/greater_or_equal/16", "skill/Constitution/greater_or_equal/16", "skill/Dexterity/greater_or_equal/16", "skill/Endurance/greater_or_equal/16", "skill/Intelligence/greater_or_equal/16", "skill/Building/greater_or_equal/16", "skill/Wisdom/greater_or_equal/16", "skill/Magic/greater_or_equal/16", "skill/Fortune/greater_or_equal/16", "skill/Tinkering/greater_or_equal/16"), false),

            // 1.5.2 modpack-themed titles -------------------------------------------------
            // Boss kills (modded entity ids verified against the Runecraft pack jars; a title
            // for an absent mod simply stays locked, the condition just never passes).
            new TitleModel("gorgon_slayer", List.of("EntityKilled/iceandfire:gorgon/greater_or_equal/1"), false),
            new TitleModel("hydra_slayer", List.of("EntityKilled/iceandfire:hydra/greater_or_equal/1"), false),
            new TitleModel("serpent_slayer", List.of("EntityKilled/iceandfire:sea_serpent/greater_or_equal/1"), false),
            new TitleModel("infernal_lord", List.of("EntityKilled/cataclysm:ignis/greater_or_equal/1"), false),
            new TitleModel("void_warden", List.of("EntityKilled/cataclysm:ender_guardian/greater_or_equal/1"), false),
            new TitleModel("lich_bane", List.of("EntityKilled/bosses_of_mass_destruction:lich/greater_or_equal/1"), false),
            new TitleModel("obelisk_breaker", List.of("EntityKilled/bosses_of_mass_destruction:obsidilith/greater_or_equal/1"), false),
            new TitleModel("ironbane", List.of("EntityKilled/mowziesmobs:ferrous_wroughtnaut/greater_or_equal/1"), false),
            new TitleModel("warden_slayer", List.of("EntityKilled/minecraft:warden/greater_or_equal/1"), false),
            new TitleModel("wither_lord", List.of("EntityKilled/minecraft:wither/greater_or_equal/5"), false),

            // Spellcaster titles (Ars Nouveau / Iron's Spellbooks theme)
            new TitleModel("spellweaver", List.of("skill/Magic/greater_or_equal/24"), false),
            new TitleModel("summoner", List.of("skill/Magic/greater_or_equal/20", "skill/Wisdom/greater_or_equal/16"), false),
            new TitleModel("elementalist", List.of("skill/Magic/greater_or_equal/28"), false),

            // Tinkerer titles (exercises the Tinkering skill)
            new TitleModel("artificer", List.of("skill/Tinkering/greater_or_equal/16"), false),
            new TitleModel("master_artificer", List.of("skill/Tinkering/greater_or_equal/32"), false),
            new TitleModel("engineer", List.of("skill/Tinkering/greater_or_equal/20", "skill/Building/greater_or_equal/20"), false),

            // Martial hybrid titles
            new TitleModel("gladiator", List.of("skill/Strength/greater_or_equal/24", "skill/Dexterity/greater_or_equal/24"), false),
            new TitleModel("berserker", List.of("skill/Strength/greater_or_equal/28", "skill/Endurance/greater_or_equal/20"), false),
            new TitleModel("monk", List.of("skill/Wisdom/greater_or_equal/24", "skill/Endurance/greater_or_equal/20"), false),

            // Explorer title (showcases the BlockMined condition)
            new TitleModel("spelunker", List.of("BlockMined/minecraft:ancient_debris/greater_or_equal/16"), false)
    ));

    /**
     * The Immersive series' craft titles (2.3.0), added only when the mod that awards the advancement is
     * installed. A boss-kill title for an absent mod simply never passes, but an advancement condition
     * for an id the server does not know logs an error on every scan, so these are not shipped blind.
     * Each asks for the mod's own mastery advancement and the aptitude the craft lives under.
     */
    static List<TitleModel> withImmersiveDefaults(List<TitleModel> defaults) {
        List<TitleModel> all = new java.util.ArrayList<>(defaults);
        if (com.otectus.runicskills.integration.ImmersivePresence.isLoaded(com.otectus.runicskills.integration.ImmersivePresence.SMITHING)) {
            all.add(new TitleModel("master_smith", List.of("advancement/immersive_smithing:master_smith/equals/true", "skill/Tinkering/greater_or_equal/16"), false));
        }
        if (com.otectus.runicskills.integration.ImmersivePresence.isLoaded(com.otectus.runicskills.integration.ImmersivePresence.TANNING)) {
            all.add(new TitleModel("master_tanner", List.of("advancement/immersive_tanning:master_tanner/equals/true", "skill/Tinkering/greater_or_equal/16"), false));
        }
        if (com.otectus.runicskills.integration.ImmersivePresence.isLoaded(com.otectus.runicskills.integration.ImmersivePresence.JEWELRY)) {
            all.add(new TitleModel("master_jeweler", List.of("advancement/immersive_jewelry:masterwork/equals/true", "skill/Fortune/greater_or_equal/16"), false));
        }
        if (com.otectus.runicskills.integration.ImmersivePresence.isLoaded(com.otectus.runicskills.integration.ImmersivePresence.ENCHANTING)) {
            all.add(new TitleModel("runebinder", List.of("advancement/immersive_enchanting:perfect_binding/equals/true", "skill/Magic/greater_or_equal/16"), false));
        }
        if (com.otectus.runicskills.integration.ImmersivePresence.isLoaded(com.otectus.runicskills.integration.ImmersivePresence.BREWING)) {
            all.add(new TitleModel("master_brewer", List.of("advancement/immersive_brewing:masterwork_batch/equals/true", "skill/Wisdom/greater_or_equal/16"), false));
        }
        return List.copyOf(all);
    }
}

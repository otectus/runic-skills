package com.otectus.runicskills.registry;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.registry.events.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.fml.common.Mod;

/**
 * Registers all COMMON event handlers into the Forge event bus.
 * <p>
 * Event logic is split into domain-specific handlers:
 * <ul>
 *   <li>{@link PlayerLifecycleHandler} - login, clone, world join, commands, capabilities</li>
 *   <li>{@link InteractionEventHandler} - item/block/entity interaction locking</li>
 *   <li>{@link CombatEventHandler} - attack, crit, hurt, archery, teleport</li>
 *   <li>{@link CraftingEventHandler} - crafting, block break, entity drops, XP, containers</li>
 *   <li>{@link CraftRewardDispatcher} - the one bounded budget of bonus crafted copies</li>
 *   <li>{@link TickEventHandler} - per-tick perk effects, cooldowns, title sync</li>
 * </ul>
 */
public class RegistryCommonEvents {

    private final PlayerLifecycleHandler lifecycleHandler = new PlayerLifecycleHandler();
    private final InteractionEventHandler interactionHandler = new InteractionEventHandler();
    private final CombatEventHandler combatHandler = new CombatEventHandler();
    private final CraftingEventHandler craftingHandler = new CraftingEventHandler();
    private final CraftRewardDispatcher craftRewardDispatcher = new CraftRewardDispatcher();
    private final PerkEffectsHandler perkEffectsHandler = new PerkEffectsHandler();
    private final StealthPerkHandler stealthHandler = new StealthPerkHandler();
    private final StationPerkHandler stationHandler = new StationPerkHandler();
    private final AnvilPerkHandler anvilHandler = new AnvilPerkHandler();
    private final EnchantingLorePerkHandler enchantingLoreHandler = new EnchantingLorePerkHandler();
    private final ExplosionPerkHandler explosionHandler = new ExplosionPerkHandler();
    private final WorkshopPerkHandler workshopHandler = new WorkshopPerkHandler();
    private final ArcanePerkHandler arcaneHandler = new ArcanePerkHandler();
    private final ScholarPerkHandler scholarHandler = new ScholarPerkHandler();
    private final MobilityPerkHandler mobilityHandler = new MobilityPerkHandler();
    private final FortunePerkHandler fortuneHandler = new FortunePerkHandler();

    // Registration: NeoForge's bus refuses a class whose listeners mix static and instance methods,
    // and an @EventBusSubscriber class with no static listener. So each handler is uniform. The ones
    // below have instance listeners only and are registered here, once each; TickEventHandler has
    // static listeners only (GameTests call it directly) and registers itself through
    // @EventBusSubscriber.
    public RegistryCommonEvents() {
        NeoForge.EVENT_BUS.register(lifecycleHandler);
        NeoForge.EVENT_BUS.register(interactionHandler);
        NeoForge.EVENT_BUS.register(combatHandler);
        NeoForge.EVENT_BUS.register(craftingHandler);
        NeoForge.EVENT_BUS.register(craftRewardDispatcher);
        NeoForge.EVENT_BUS.register(perkEffectsHandler);
        NeoForge.EVENT_BUS.register(stealthHandler);
        NeoForge.EVENT_BUS.register(stationHandler);
        NeoForge.EVENT_BUS.register(anvilHandler);
        NeoForge.EVENT_BUS.register(enchantingLoreHandler);
        NeoForge.EVENT_BUS.register(explosionHandler);
        NeoForge.EVENT_BUS.register(workshopHandler);
        NeoForge.EVENT_BUS.register(arcaneHandler);
        NeoForge.EVENT_BUS.register(scholarHandler);
        NeoForge.EVENT_BUS.register(mobilityHandler);
        NeoForge.EVENT_BUS.register(fortuneHandler);
    }
}

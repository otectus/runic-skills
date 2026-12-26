package com.otectus.runicskills.integration;

import com.otectus.runicskills.common.combat.DamageMath;
import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.common.util.ApothGateMath;
import com.otectus.runicskills.common.util.ContainerInteraction;
import com.otectus.runicskills.common.util.TransientModifiers;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.network.packet.client.NoticeOverlayCP;
import com.otectus.runicskills.network.packet.client.SkillOverlayCP;
import com.otectus.runicskills.registry.RegistryAttributes;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RunicAttributeModifiers;
import com.otectus.runicskills.registry.RegistrySkills;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.event.CanSocketGemEvent;
import dev.shadowsoffire.apotheosis.event.GetItemSocketsEvent;
import dev.shadowsoffire.apotheosis.event.ItemSocketingEvent;
import dev.shadowsoffire.apotheosis.loot.LootRarity;
import dev.shadowsoffire.apotheosis.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.socket.gem.GemItem;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import dev.shadowsoffire.apotheosis.socket.gem.UnsocketedGem;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import net.neoforged.neoforge.event.enchanting.GetEnchantmentLevelEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import com.otectus.runicskills.common.combat.RunicHurtEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.neoforged.neoforge.event.tick.PlayerTickEvent;
/**
 * Handles integration with Apotheosis 8 (NeoForge 1.21.1).
 * Provides: affix rarity gating, gem purity gating, gem socket bonus, gem attunement perk.
 *
 * <p>What changed from the Apotheosis 7 line this was written for: the {@code adventure} packages
 * are gone (affixes, loot and sockets are top-level modules); affix-item rarities are datapack
 * entries ({@code apotheosis:common} to {@code apotheosis:mythic}, no ancient by default); gems no
 * longer have a rarity but a {@link Purity} (cracked, chipped, flawed, normal, flawless, perfect);
 * socketing posts {@link CanSocketGemEvent} (cancel to refuse) and {@link ItemSocketingEvent} (the
 * result); and enchantment-level queries go through NeoForge's own {@link GetEnchantmentLevelEvent}
 * rather than Placebo's.
 */
public class ApotheosisIntegration {

    public ApotheosisIntegration() {
        com.otectus.runicskills.common.combat.ForeignCombatHooks.installExtraStackGate((player, stack, notify) -> {
            if (!isActive() || player == null || player.isCreative() || player instanceof FakePlayer) {
                return true;
            }
            if (canPlayerUseAffixItem(player, stack)) {
                return true;
            }
            if (notify && player instanceof ServerPlayer serverPlayer) {
                SkillOverlayCP.send(serverPlayer, ResourceLocation.fromNamespaceAndPath("apotheosis", "affix_item").toString());
            }
            return false;
        });
    }

    /**
     * Whether this integration should do anything right now: Apotheosis is installed
     * <em>and</em> {@code enableApotheosisIntegration} is on in the configuration in force.
     *
     * <p>The toggle used to be read once, in the mod constructor, to decide whether to register
     * this subscriber at all — so turning it off on a running server left the handlers registered
     * and firing, and turning it on could not register a subscriber that had been skipped
     * (RS10-011). The adapter is now registered whenever its upstream mod is present and every
     * entry point asks this instead, which makes the toggle work live in both directions.
     */
    public static boolean isActive() {
        return isModLoaded() && HandlerCommonConfig.HANDLER.instance().enableApotheosisIntegration;
    }


    private static final Logger LOGGER = LogUtils.getLogger();

    // B3 fix: rarities Apotheosis recognises by canonical path name. Unknown
    // paths default-deny on rarity gating and log once to surface API drift.
    private static final Set<String> UNKNOWN_RARITIES_LOGGED = ConcurrentHashMap.newKeySet();

    public static boolean isModLoaded() {
        return ModList.get().isLoaded("apotheosis");
    }

    private static void warnOnceForUnknownRarity(ResourceLocation id) {
        String key = id == null ? "null" : id.toString();
        if (UNKNOWN_RARITIES_LOGGED.add(key)) {
            LOGGER.warn("Apotheosis rarity '{}' is not mapped in HandlerCommonConfig — defaulting to deny. " +
                    "Update apothRarity*Level config fields if this rarity should be allowed.", key);
        }
    }

    // ── Affix Rarity Gating ──

    /**
     * Gets the required Fortune level for an item based on its affix rarity.
     * Returns 0 if the item has no affixes or rarity gating is disabled.
     *
     * B3 fix: matches rarity by ResourceLocation path (canonical name) instead
     * of ordinal. Apotheosis's LootRarity is an Apotheosis-reload-managed enum
     * whose ordinal shifts if upstream reorders or inserts tiers; matching by
     * name keeps gating correct across Apotheosis updates and default-denies
     * unknown tiers (returns Integer.MAX_VALUE) so a new rarity can never be
     * silently equipped without a config update.
     */
    /** Shared rarity → required Fortune level mapping (used by both affix-gear and gem gating). */
    private int rarityLevel(ResourceLocation rarityId) {
        HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();
        return switch (rarityId.getPath()) {
            case "common" -> 0;
            case "uncommon" -> config.apothRarityUncommonLevel;
            case "rare" -> config.apothRarityRareLevel;
            case "epic" -> config.apothRarityEpicLevel;
            case "mythic" -> config.apothRarityMythicLevel;
            case "ancient" -> config.apothRarityAncientLevel;
            default -> {
                warnOnceForUnknownRarity(rarityId);
                yield ApothGateMath.UNMAPPED; // default-deny, reported as "unconfigured rarity"
            }
        };
    }

    /** Display name of an item's affix rarity, or "Unknown" if not bound. */
    private static String rarityNameOf(ItemStack stack) {
        DynamicHolder<LootRarity> rarityHolder = AffixHelper.getRarity(stack);
        return rarityHolder.isBound() ? rarityHolder.get().toComponent().getString() : "Unknown";
    }

    private int getRequiredFortuneLevel(ItemStack stack) {
        if (!HandlerCommonConfig.HANDLER.instance().apothEnableAffixRarityGating) return 0;
        if (!AffixHelper.hasAffixes(stack)) return 0;

        DynamicHolder<LootRarity> rarityHolder = AffixHelper.getRarity(stack);
        if (!rarityHolder.isBound()) return 0;

        ResourceLocation rarityId = rarityHolder.getId();
        if (rarityId == null) return 0;
        return rarityLevel(rarityId);
    }

    /**
     * Required Fortune level to socket a gem, scaled by the gem's rarity (i.e. how powerful it is).
     * Returns 0 (ungated) for non-gems, common gems, or when gem gating is disabled. Gems aren't
     * affix items, so the affix path above never covers them — this reads the gem's own LootRarity.
     */
    private int getRequiredFortuneLevelForGem(ItemStack stack) {
        if (!HandlerCommonConfig.HANDLER.instance().apothEnableGemRarityGating) return 0;
        UnsocketedGem gem = UnsocketedGem.of(stack);
        if (!gem.isValid() || gem.purity() == null) return 0;
        return purityLevel(gem.purity());
    }

    /**
     * Required Fortune level for a gem of {@code purity}.
     *
     * <p>Apotheosis 8 replaced gem rarity with purity, six tiers to rarity's six, and converts an
     * Apotheosis 7 gem's rarity to the purity in the same position (common gems become cracked,
     * ancient ones perfect). The gem-gating configuration is keyed by those positions, so each purity
     * reads the level its predecessor rarity had: a gem that needed Fortune 30 before the update needs
     * it after.
     */
    private static int purityLevel(Purity purity) {
        HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();
        return switch (purity) {
            case CRACKED -> 0;
            case CHIPPED -> config.apothRarityUncommonLevel;
            case FLAWED -> config.apothRarityRareLevel;
            case NORMAL -> config.apothRarityEpicLevel;
            case FLAWLESS -> config.apothRarityMythicLevel;
            case PERFECT -> config.apothRarityAncientLevel;
        };
    }

    private boolean canPlayerUseAffixItem(Player player, ItemStack stack) {
        int requiredLevel = getRequiredFortuneLevel(stack);
        if (requiredLevel <= 0) return true;

        SkillCapability capability = SkillCapability.get(player);
        if (capability == null) return true; // capability race — fail open

        int fortuneLevel = capability.getSkillLevel(RegistrySkills.FORTUNE.get());
        return !ApothGateMath.decide(requiredLevel, fortuneLevel).blocks();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onEquipAffixItem(LivingEquipmentChangeEvent event) {
        if (!isActive()) return;
        if (!(event.getEntity() instanceof Player player)) return;
        if (player.isCreative() || player instanceof FakePlayer) return;
        if (event.getSlot().getType() != EquipmentSlot.Type.HUMANOID_ARMOR) return;

        ItemStack item = event.getTo();
        // Compute the gate decision (required level + rarity name) BEFORE any mutation of the
        // stack. The previous code recomputed the required level AFTER item.setCount(0) had
        // emptied the stack, so getRequiredFortuneLevel returned 0 -> the bogus "Fortune 0"
        // denial. A required level of 0 means "no gate" and must never block or message.
        int required = getRequiredFortuneLevel(item);
        if (required <= 0) return;
        SkillCapability capability = SkillCapability.get(player);
        if (capability == null) return; // capability race — fail open
        int fortune = capability.getSkillLevel(RegistrySkills.FORTUNE.get());
        ApothGateMath.Decision decision = ApothGateMath.decide(required, fortune);
        if (!decision.blocks()) return;

        String rarityName = rarityNameOf(item);
        player.drop(item.copy(), false);
        item.setCount(0);
        if (player instanceof ServerPlayer serverPlayer) {
            if (decision.outcome() == ApothGateMath.Outcome.UNMAPPED_RARITY) {
                // Default-deny for a rarity with no apothRarity*Level mapping — report it as
                // unconfigured rather than as a meaningless "Fortune 2147483647".
                NoticeOverlayCP.send(serverPlayer, "overlay.runicskills.affix_rarity_unmapped", rarityName);
            } else {
                // "Requires Fortune %s to use %s Apotheosis-affixed gear." -> level + rarity name.
                NoticeOverlayCP.send(serverPlayer, "overlay.runicskills.affix_rarity_gated",
                        String.valueOf(decision.requiredLevel()), rarityName);
            }
        }
    }

    // Client-only affix-gate tooltip. ItemTooltipEvent fires only on the client, and this class is
    // only registered when Apotheosis is loaded, so referencing AffixHelper stays server-safe. The
    // line identifies the gate source so players can tell it apart from manual / integration locks.
    @SubscribeEvent
    public void onItemTooltip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) {
        if (!isActive()) return;
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) return;
        if (!HandlerCommonConfig.HANDLER.instance().apothEnableAffixRarityGating) return;
        if (!AffixHelper.hasAffixes(stack)) return;
        int required = getRequiredFortuneLevel(stack);
        if (required <= 0) return;
        String rarityName = rarityNameOf(stack);
        if (required == ApothGateMath.UNMAPPED) {
            event.getToolTip().add(net.minecraft.network.chat.Component.translatable(
                    "tooltip.runicskills.affix_gate_unmapped", rarityName)
                    .withStyle(net.minecraft.ChatFormatting.DARK_PURPLE));
        } else {
            event.getToolTip().add(net.minecraft.network.chat.Component.translatable(
                    "tooltip.runicskills.affix_gate", required, rarityName)
                    .withStyle(net.minecraft.ChatFormatting.DARK_PURPLE));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onUseAffixItem(PlayerInteractEvent.RightClickItem event) {
        if (!isActive()) return;
        Player player = event.getEntity();
        if (player.isCreative() || player instanceof FakePlayer) return;

        if (!canPlayerUseAffixItem(player, event.getItemStack())) {
            event.setCanceled(true);
            if (player instanceof ServerPlayer serverPlayer) {
                int required = getRequiredFortuneLevel(event.getItemStack());
                SkillOverlayCP.send(serverPlayer, ResourceLocation.fromNamespaceAndPath("apotheosis", "affix_item").toString());
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onAttackWithAffixItem(net.neoforged.neoforge.event.entity.player.AttackEntityEvent event) {
        if (!isActive()) return;
        Player player = event.getEntity();
        if (player.isCreative() || player instanceof FakePlayer) return;

        if (!canPlayerUseAffixItem(player, player.getMainHandItem())) {
            event.setCanceled(true);
            if (player instanceof ServerPlayer serverPlayer) {
                SkillOverlayCP.send(serverPlayer, ResourceLocation.fromNamespaceAndPath("apotheosis", "affix_item").toString());
            }
        }
    }

    // ── Gem purity gating — block socketing a gem too powerful for the player's Fortune level ──
    // Gems aren't affix items, so the affix-rarity gating above never covers them. CanSocketGemEvent
    // is consumed by Apotheosis's socketing recipe; cancelling it refuses the socket.
    @SubscribeEvent
    public void onCanSocketGem(CanSocketGemEvent event) {
        if (!isActive()) return;
        // Who is socketing: whoever's container click is being processed on this thread.
        // SocketingRecipe is only ever reached from inside AbstractContainerMenu.clicked, so the
        // answer is exact rather than the nearest recent interactor, which used to attribute one
        // player's socket to another player's right-click a tick earlier (HIGH-02). No answer means
        // no gate: the socket is allowed through untouched.
        if (!(ContainerInteraction.currentPlayer() instanceof ServerPlayer player)) return;
        if (player.isRemoved() || player.isCreative() || player instanceof FakePlayer) return;
        int required = getRequiredFortuneLevelForGem(event.getInputGem());
        if (required <= 0) return;
        SkillCapability cap = SkillCapability.get(player);
        if (cap == null) return; // capability race — fail open, matching the affix-gating path
        if (cap.getSkillLevel(RegistrySkills.FORTUNE.get()) >= required) return;
        event.setCanceled(true);
        Purity purity = UnsocketedGem.of(event.getInputGem()).purity();
        String rarityName = purity != null ? purity.toComponent().getString() : "Unknown";
        // "You need Fortune %s to socket %s gems!" → required level + gem rarity name.
        NoticeOverlayCP.send(player, "overlay.runicskills.gem_rarity_gated", String.valueOf(required), rarityName);
    }

    // ── Gem Socket Bonus ──

    @SubscribeEvent
    public void onGetItemSockets(GetItemSocketsEvent event) {
        if (!isActive()) return;
        ItemStack stack = event.getStack();
        if (stack.isEmpty()) return;
        Player owner = findItemOwner(stack);
        if (owner == null) return;

        // Legacy Fortune-threshold bonus socket.
        if (HandlerCommonConfig.HANDLER.instance().apothEnableGemBonusSlot) {
            SkillCapability cap = SkillCapability.get(owner);
            if (cap != null) {
                int fortuneLevel = cap.getSkillLevel(RegistrySkills.FORTUNE.get());
                if (fortuneLevel >= HandlerCommonConfig.HANDLER.instance().apothGemBonusSlotThreshold) {
                    event.setSockets(event.getSockets() + 1);
                }
            }
        }

        // Socket Virtuoso perk: explicit +N sockets regardless of Fortune level.
        if (RegistryPerks.SOCKET_VIRTUOSO != null && RegistryPerks.SOCKET_VIRTUOSO.get().isEnabled(owner)) {
            int bonus = HandlerCommonConfig.HANDLER.instance().socketVirtuosoBonus;
            if (bonus > 0) event.setSockets(event.getSockets() + bonus);
        }

        // Apothic Apprentice perk (1.2.0): higher-tier socket bonus, additive with Socket Virtuoso.
        if (RegistryPerks.APOTHIC_APPRENTICE != null && RegistryPerks.APOTHIC_APPRENTICE.get().isEnabled(owner)) {
            int bonus = HandlerCommonConfig.HANDLER.instance().apothicApprenticeBonus;
            if (bonus > 0) event.setSockets(event.getSockets() + bonus);
        }

        // Modular Equipment — "Equipment modification slots increased". Vanilla has no such slot and
        // no mod this build compiles against has one either, save this: an Apotheosis socket is
        // exactly a slot you put a modification into, and Apotheosis asks how many an item has
        // through this event. The perk is gated on Apotheosis for that reason (see RegistryPerks) —
        // without it there is no slot system for it to describe.
        if (RegistryPerks.MODULAR_EQUIPMENT != null && RegistryPerks.MODULAR_EQUIPMENT.get().isEnabled(owner)) {
            int bonus = Math.round(HandlerCommonConfig.HANDLER.instance().modularEquipmentAmplifier);
            if (bonus > 0) event.setSockets(event.getSockets() + bonus);
        }
    }

    // ── Rarity upgrades (Apotheosis Gems, Arcane Reforging) ──
    //
    // Both perks promise the same thing about different objects: one more tier than you would have
    // had. Apotheosis stores an item's rarity once, in its affix data, and derives every affix's
    // strength from it — so raising that one value is what "upgraded by one tier" means, and it is
    // the same operation for a gem out of a chest and for a freshly reforged weapon.
    //
    // Both entry points are static and take only Minecraft types so the callers — a loot modifier
    // and a mixin — can reach them without pulling Apotheosis classes into their own signatures.

    /**
     * Raises {@code stack}'s tier by one if it is an Apotheosis gem that has one to spare. A gem's
     * tier is its {@link Purity} in Apotheosis 8 (its rarity in 7), so this is one purity step.
     *
     * @return true if the gem was upgraded
     */
    public static boolean upgradeGemRarity(ItemStack stack) {
        if (!isActive() || stack.isEmpty()) return false;
        UnsocketedGem gem = UnsocketedGem.of(stack);
        if (!gem.isValid() || gem.isPerfect() || gem.purity() == null) return false;
        Purity next = gem.purity().next();
        if (next == null || next == gem.purity()) return false;
        GemItem.setPurity(stack, next);
        return true;
    }

    /** The rarity one above {@code rarity} in Apotheosis 8's sorted order, or null at the top. */
    private static LootRarity nextRarity(LootRarity rarity) {
        var sorted = RarityRegistry.getSortedRarities();
        int index = sorted.indexOf(rarity);
        return index < 0 || index + 1 >= sorted.size() ? null : sorted.get(index + 1);
    }

    /**
     * Raises the rarity of a freshly reforged item by one tier.
     *
     * <p>Applied to the finished item rather than to the rarity the table was asked to reforge at,
     * deliberately: that figure also chooses the recipe and therefore the price, so raising it there
     * would have charged the player for the upgrade the perk is supposed to be giving them.
     *
     * @return true if the item was upgraded
     */
    public static boolean upgradeItemRarity(ItemStack stack) {
        if (!isActive() || stack.isEmpty() || !AffixHelper.hasAffixes(stack)) return false;
        DynamicHolder<LootRarity> rarity = AffixHelper.getRarity(stack);
        if (rarity == null || !rarity.isBound()) return false;
        // Apotheosis 7's LootRarity.next(); 8 keeps the order in its registry instead.
        LootRarity next = nextRarity(rarity.get());
        if (next == null || next == rarity.get()) return false;
        AffixHelper.setRarity(stack, next);
        return true;
    }

    // ── APOTHEOSIS_WISDOM — raise the effective enchantment levels on the holder's gear ──
    // On 1.20.1 this listened to Placebo's GetEnchantmentLevelEvent, which Placebo posted from the
    // stack's effective-level accessors: the level an enchantment works at in play, not the level
    // stored on the item and not the enchanting table's cap. NeoForge 1.21.1 posts its own
    // GetEnchantmentLevelEvent from exactly those accessors (IItemStackExtension#getEnchantmentLevel
    // and #getAllEnchantments, which EnchantmentHelper and Apotheosis's own gem bonuses use), and
    // Placebo 9 no longer has one, so that is the layer this stays on. Stored enchantments, tooltips
    // and the table are untouched, as before. The event carries only the stack, so the owner is the
    // player wearing that exact stack. Nothing here queries an enchantment level, so the handler
    // cannot re-enter the event it is answering.
    @SubscribeEvent
    public void onGetEnchantmentLevel(GetEnchantmentLevelEvent event) {
        if (!isActive()) return;
        if (RegistryPerks.APOTHEOSIS_WISDOM == null) return;
        ItemStack stack = event.getStack();
        var enchantments = event.getEnchantments();
        if (stack.isEmpty() || enchantments.keySet().isEmpty()) return;
        int add = Math.round(HandlerCommonConfig.HANDLER.instance().apotheosisWisdomAmplifier);
        if (add <= 0) return;
        Player owner = findItemOwner(stack);
        if (owner == null || owner instanceof FakePlayer || !RegistryPerks.APOTHEOSIS_WISDOM.get().isEnabled(owner)) return;
        // Only raise enchantments already present (lvl > 0); never introduce new ones.
        for (var enchantment : java.util.List.copyOf(enchantments.keySet())) {
            int level = enchantments.getLevel(enchantment);
            if (level > 0) enchantments.set(enchantment, level + add);
        }
    }

    // ── 1.2.0: Gem-Threaded Armor — apply transient ARMOR modifier scaling with equipped socket count ──
    private static final net.minecraft.resources.ResourceLocation APOTH_GEM_THREADED_UUID = RunicAttributeModifiers.APOTH_GEM_THREADED;

    @SubscribeEvent
    public void onEquipChangeGemThreaded(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof Player player && !(player instanceof FakePlayer)) reconcileGemThreaded(player);
    }

    private static void reconcileGemThreaded(Player player) {
        if (RegistryPerks.GEM_THREADED_ARMOR == null) return;
        AttributeInstance armor = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
        if (armor == null) return;

        AttributeModifier existing = armor.getModifier(APOTH_GEM_THREADED_UUID);
        // isActive() folded into the enabled test rather than guarding the whole method, so
        // switching the integration off removes the modifier instead of freezing it (RS10-011).
        if (!isActive() || !RegistryPerks.GEM_THREADED_ARMOR.get().isEnabled(player)) {
            if (existing != null) armor.removeModifier(existing);
            return;
        }

        int totalSockets = countEquippedSockets(player);
        double bonus = totalSockets * HandlerCommonConfig.HANDLER.instance().gemThreadedArmorPerSocket;
        if (bonus > 0) {
            if (existing == null || existing.amount() != bonus) {
                if (existing != null) armor.removeModifier(existing);
                armor.addTransientModifier(new AttributeModifier(APOTH_GEM_THREADED_UUID, bonus,
                        AttributeModifier.Operation.ADD_VALUE));
            }
        } else if (existing != null) {
            armor.removeModifier(existing);
        }
    }

    /** Counts total sockets across equipped Apotheosis-affixed items (sums all slots). */
    static int countEquippedSockets(Player player) {
        int count = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.isEmpty() || !AffixHelper.hasAffixes(stack)) continue;
            count += SocketHelper.getSockets(stack);
        }
        return count;
    }

    /**
     * Finds the player who has the given ItemStack in their equipment slots.
     * Uses reference equality to match the exact ItemStack instance.
     *
     * <p>The recent-interactor fast path that used to sit in front of this scan went with the cache
     * it read (HIGH-02). It was only ever an optimisation: reference equality over the online
     * player list already returns the one true owner, or nobody.
     */
    private Player findItemOwner(ItemStack stack) {
        if (RunicSkills.server == null) return null;
        for (ServerPlayer player : RunicSkills.server.getPlayerList().getPlayers()) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (player.getItemBySlot(slot) == stack) {
                    return player;
                }
            }
        }
        return null;
    }

    // ── Gem Attunement Perk ──

    @SubscribeEvent
    public void onItemSocketing(ItemSocketingEvent event) {
        if (!isActive()) return;
        if (RegistryPerks.GEM_ATTUNEMENT == null) return;

        // Same attribution as the CanSocket gate: the ThreadLocal MixAbstractContainerMenu
        // publishes for the duration of a click. Apotheosis posts this event with no player, but the
        // click that caused it is still on the stack, so the gem is refunded to whoever actually
        // socketed it rather than to whoever last touched anything (HIGH-02). Outside a click there
        // is nobody to pay and the perk sits out.
        if (!(ContainerInteraction.currentPlayer() instanceof ServerPlayer player)) return;
        if (player.isRemoved() || player.isCreative() || player instanceof FakePlayer) return;

        if (!RegistryPerks.GEM_ATTUNEMENT.get().isEnabled(player)) return;

        // Probability roll: 1 in X chance to preserve the gem
        int probability = (int) RegistryPerks.GEM_ATTUNEMENT.get().getActiveValue(player)[0];
        if (probability <= 0) return;

        int roll = (int) Math.floor(Math.random() * probability);
        if (roll == 0) {
            // Give the gem back to the player
            ItemStack gem = event.getInputGem().copy();
            if (!player.getInventory().add(gem)) {
                player.drop(gem, false);
            }
            player.displayClientMessage(
                    net.minecraft.network.chat.Component.translatable("overlay.runicskills.gem_attunement_saved"),
                    true);
        }
    }

    // ════════════════════════════════════════════════════════════════════════
    // ── Phase 2a: Affix Affinity + Enchanting Power scaling ──
    // ════════════════════════════════════════════════════════════════════════
    // The ten Apothic Attributes (apothic_attributes) perks that used to live in this tick handler
    // moved to ApothicAttributesPerksIntegration (1.5.3, M-5) so an AttributesLib version
    // mismatch can no longer take down affix-rarity / gem gating with it. This handler keeps
    // only Apotheosis-typed work: Affix Affinity (vanilla ATTACK_DAMAGE, but counts affixed
    // gear via AffixHelper) and the Enchanting Power scaling.

    private static final net.minecraft.resources.ResourceLocation APOTH_AFFIX_AFFINITY_DMG_UUID = RunicAttributeModifiers.APOTH_AFFIX_AFFINITY;
    private static final net.minecraft.resources.ResourceLocation APOTH_ENCHANTING_POWER_UUID = RunicAttributeModifiers.APOTH_ENCHANTING_POWER;

    @SubscribeEvent
    public void onPlayerTickPhase2a(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) return;
        if ((player.tickCount % 10) != 0) return;

        HandlerCommonConfig c = HandlerCommonConfig.HANDLER.instance();

        // Also here, not only on an equipment change: a perk that is switched off or suspended while
        // the armour stays on has to take its bonus with it, and one switched on has to grant it.
        reconcileGemThreaded(player);

        // Affix Affinity → count rare+ equipped items, apply per-item damage bonus
        // on ATTACK_DAMAGE. Reduction side is handled in onLivingHurtAffixAffinity.
        //
        // The reconcile runs unconditionally and the *amount* carries the state, rather than the
        // whole block sitting inside the enabled test. Previously the removal branch was reachable
        // only while the perk was enabled, so disabling the perk — or, now, the integration — left
        // the damage bonus applied for the rest of the session (RS10-011).
        AttributeInstance attack = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
        if (attack != null) {
            boolean wanted = isActive()
                    && RegistryPerks.AFFIX_AFFINITY != null
                    && RegistryPerks.AFFIX_AFFINITY.get().isEnabled(player);
            double bonus = wanted
                    ? countRareAffixItems(player) * (c.affixAffinityDamagePercent / 100.0)
                    : 0.0;
            AttributeModifier existing = attack.getModifier(APOTH_AFFIX_AFFINITY_DMG_UUID);
            if (bonus > 0) {
                if (existing == null || existing.amount() != bonus) {
                    if (existing != null) attack.removeModifier(existing);
                    attack.addTransientModifier(new AttributeModifier(APOTH_AFFIX_AFFINITY_DMG_UUID, bonus,
                            AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
                }
            } else if (existing != null) {
                attack.removeModifier(existing);
            }
        }

        // Enchanting scaling → ENCHANTING_POWER, which the enchanting-table mixins read as extra
        // bookshelves. apothEnableEnchantingScaling and apothEnchantingScalePerLevel were public,
        // documented and read by nothing (HIGH-05); this is the reader.
        //
        // Reconciled unconditionally for the same reason as Affix Affinity above: the amount
        // carries the state, so turning the toggle or the integration off removes the bonus on the
        // next tick instead of stranding it for the session.
        SkillCapability capability = SkillCapability.get(player);
        boolean scalingWanted = isActive() && c.apothEnableEnchantingScaling && capability != null;
        double enchantingPower = 0.0;
        if (scalingWanted) {
            int levels = capability.getSkillLevel(RegistrySkills.INTELLIGENCE.get())
                    + capability.getSkillLevel(RegistrySkills.WISDOM.get());
            enchantingPower = Math.max(0, levels) * c.apothEnchantingScalePerLevel;
        }
        TransientModifiers.reconcile(player, RegistryAttributes.ENCHANTING_POWER,
                APOTH_ENCHANTING_POWER_UUID, "runicskills:apoth_enchanting_scaling",
                scalingWanted && enchantingPower > 0, enchantingPower,
                AttributeModifier.Operation.ADD_VALUE);
    }

    /** Counts equipped items of Rare rarity or higher. B3 fix: name-keyed instead of ordinal. */
    private static int countRareAffixItems(Player player) {
        int count = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (com.otectus.runicskills.integration.apotheosis.ApotheosisGear.rareOrBetter(player.getItemBySlot(slot))) count++;
        }
        return count;
    }

    /** Affix Affinity damage-reduction side: apply on incoming damage. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onLivingHurtAffixAffinity(RunicHurtEvent event) {
        if (!isActive()) return;
        if (RegistryPerks.AFFIX_AFFINITY == null) return;
        if (!(event.getEntity() instanceof Player player) || player.isCreative()) return;
        if (!RegistryPerks.AFFIX_AFFINITY.get().isEnabled(player)) return;
        int count = countRareAffixItems(player);
        if (count <= 0) return;
        double reduction = Math.min(0.9, count
                * (HandlerCommonConfig.HANDLER.instance().affixAffinityReductionPercent / 100.0));
        event.setAmount(DamageMath.safeAmount(event.getAmount(), (float) (event.getAmount() * (1.0 - reduction))));
    }
}

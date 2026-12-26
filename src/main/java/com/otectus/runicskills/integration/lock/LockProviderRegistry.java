package com.otectus.runicskills.integration.lock;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.equipment.RequirementDecision;
import com.otectus.runicskills.config.models.LockItem;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.IceAndFireIntegration;
import com.otectus.runicskills.integration.JewelcraftIntegration;
import com.otectus.runicskills.integration.LocksIntegration;
import com.otectus.runicskills.integration.MoreVanillaIntegration;
import com.otectus.runicskills.integration.SamuraiDynastyIntegration;
import com.otectus.runicskills.integration.SpartanIntegration;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Central registry of {@link LockItemProvider}s. {@link com.otectus.runicskills.handler.HandlerSkill}
 * iterates this list instead of hard-coding each integration, so adding a documented lock integration
 * is a single {@code register(...)} line and the build guards enforce that none are forgotten.
 *
 * <p>Registration order is preserved as iteration order, matching the historical injection order
 * (Spartan, Blood Magic, Ice &amp; Fire, Locks, Samurai Dynasty, More Vanilla, Jewelcraft) so the
 * {@code putIfAbsent} merge precedence is unchanged.</p>
 */
public final class LockProviderRegistry {

    private static final List<LockItemProvider> PROVIDERS = new ArrayList<>();

    /**
     * Stack-aware providers, consulted before the id-only list above.
     *
     * <p>A second list rather than a widened interface: the id-only providers generate config
     * entries at startup and are iterated by {@code HandlerSkill} to build the lock table, while a
     * stack provider answers one live question per attempted action. Folding them together would
     * mean every generated-lock integration implementing a method it can never answer.
     */
    private static final List<StackLockProvider> STACK_PROVIDERS = new ArrayList<>();

    /**
     * Providers that publish typed, action-scoped rules (2.2.1).
     *
     * <p>A third list for the same reason there is a second one: these answer a different question.
     * An id-only provider produces one verdict per registry entry, and a typed provider produces
     * rules that name the actions they are about — which is the only way to gate operating a
     * workstation without also forbidding breaking it.
     */
    private static final List<TypedGateProvider> TYPED_PROVIDERS = new ArrayList<>();

    /**
     * Content ownership, consulted before any generic id default is installed.
     *
     * <p>Held as an immutable value replaced wholesale rather than a mutable list, so a rule build
     * reading it concurrently with a late integration registering a claim sees one consistent table.
     */
    private static volatile LockOwnership ownership = LockOwnership.empty();

    static {
        registerDefaults();
        registerDefaultOwnership();
    }

    private LockProviderRegistry() {
    }

    /** Registers a provider. Order of registration is preserved as iteration order. */
    public static synchronized void register(LockItemProvider provider) {
        PROVIDERS.add(provider);
    }

    /** Immutable snapshot of all registered providers, in registration order. */
    public static synchronized List<LockItemProvider> providers() {
        return Collections.unmodifiableList(new ArrayList<>(PROVIDERS));
    }

    /** Registers a stack-aware provider. Order of registration is preserved as iteration order. */
    public static synchronized void registerStackProvider(StackLockProvider provider) {
        if (provider != null) STACK_PROVIDERS.add(provider);
    }

    /** Immutable snapshot of the stack-aware providers, in registration order. */
    public static synchronized List<StackLockProvider> stackProviders() {
        return Collections.unmodifiableList(new ArrayList<>(STACK_PROVIDERS));
    }

    /** Registers a typed rule provider. Order of registration is preserved as iteration order. */
    public static synchronized void registerTypedProvider(TypedGateProvider provider) {
        if (provider != null) TYPED_PROVIDERS.add(provider);
    }

    /** Immutable snapshot of the typed rule providers, in registration order. */
    public static synchronized List<TypedGateProvider> typedProviders() {
        return Collections.unmodifiableList(new ArrayList<>(TYPED_PROVIDERS));
    }

    /**
     * Claims a set of content ids for {@code ownerId}, so no other generator's id default can
     * preempt the owner's live view of them.
     *
     * <p>The predicate is evaluated every time a rule table is built, never at registration, so it
     * may consult {@code ModList} and the game registries: this method is reachable from a static
     * initialiser that runs long before either is ready.
     */
    public static synchronized void registerOwnership(String ownerId, Predicate<String> claims) {
        if (ownerId == null || ownerId.isBlank() || claims == null) return;
        ownership = ownership.with(new LockOwnership.Claim(ownerId, claims));
    }

    /** The ownership table in force. */
    public static LockOwnership ownership() {
        return ownership;
    }

    /** The integration that owns {@code id}, or empty when it is unclaimed. */
    public static Optional<String> ownerOf(String id) {
        return ownership.ownerOf(id);
    }

    /**
     * Whether a <em>generated</em> rule for {@code id} produced by {@code providerId} must be
     * dropped because another integration owns that content. Explicit rules are never suppressed.
     */
    public static boolean suppressesGenerated(String providerId, String id) {
        return ownership.suppressesGenerated(providerId, id);
    }

    /** Test seam: restores the shipped claims. */
    static synchronized void resetOwnership() {
        ownership = LockOwnership.empty();
        registerDefaultOwnership();
    }

    private static void registerDefaultOwnership() {
        // Tinkers' Construct owns its own namespace. TConstructRequirementResolver reads the real
        // material tiers off the stack and declines the moment an id rule exists for the item, so a
        // generic id default for tconstruct:pickaxe would not compete with the material profile —
        // it would switch it off (spec §11.3). Addon modifiable tools in other namespaces are
        // covered by the tag claim below, which is a no-op until item tags are loaded.
        registerOwnership(com.otectus.runicskills.integration.TConstructPresence.MOD_ID,
                id -> com.otectus.runicskills.integration.TConstructPresence.isModLoaded()
                        && id.startsWith(com.otectus.runicskills.integration.TConstructPresence.MOD_ID + ":"));
        registerOwnership(com.otectus.runicskills.integration.TConstructPresence.MOD_ID,
                LockProviderRegistry::isModifiableTool);

        // Apprentice's Codex owns its namespace whenever the mod is installed, and deliberately
        // regardless of enableApprenticeCodexIntegration. Spec §6.3: turning the integration off
        // must also stop the universal engine recreating the same Codex-specific restrictions
        // behind the operator's back, so "off" means ungated rather than "gated by whatever the
        // generic estimator would have guessed". The claim costs nothing when the mod is absent.
        registerOwnership(ApprenticeCodexLockProvider.PROVIDER_ID,
                id -> ApprenticeCodexLockProvider.isCodexContent(id));

        // The Immersive series owns its three item namespaces whenever the mod is installed, on the
        // same terms as Codex: the reviewed station, tool and jewelry providers speak for that content
        // (Immersive Jewelry's pieces share one id per form and can only be judged from the stack), and
        // switching the integration off must leave it ungated rather than handed to the estimator.
        for (String modId : java.util.List.of(com.otectus.runicskills.integration.ImmersivePresence.SMITHING,
                com.otectus.runicskills.integration.ImmersivePresence.TANNING,
                com.otectus.runicskills.integration.ImmersivePresence.JEWELRY)) {
            registerOwnership(modId, id -> com.otectus.runicskills.integration.ImmersivePresence.isLoaded(modId)
                    && id != null && id.startsWith(modId + ":"));
        }

        // ParCool! owns its namespace whenever installed so AutoGateEngine never guesses requirements
        // for parcool_guide or zipline items when ParCoolLockProvider is active or switched off.
        registerOwnership(com.otectus.runicskills.integration.ParCoolPresence.MOD_ID,
                id -> com.otectus.runicskills.integration.ParCoolPresence.isModLoaded()
                        && id != null && id.startsWith(com.otectus.runicskills.integration.ParCoolPresence.MOD_ID + ":"));
    }

    /**
     * Whether {@code id} is a Tinkers'-modifiable tool, asked without naming a Tinkers' class.
     *
     * <p>The tag id is a literal for the same reason {@code TConstructPresence} exists: everything
     * that names {@code slimeknights.*} lives under {@code integration/tconstruct}, which
     * {@code checkSidedImports} forbids the rest of the mod from importing, and this registry is
     * always loaded. Returns false whenever tags are not available yet, which is the honest answer
     * during registry construction and keeps pre-tag rule builds behaving exactly as before.
     */
    private static boolean isModifiableTool(String id) {
        if (!com.otectus.runicskills.integration.TConstructPresence.isModLoaded()) return false;
        net.minecraft.resources.ResourceLocation parsed = net.minecraft.resources.ResourceLocation.tryParse(id);
        if (parsed == null) return false;
        var item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(parsed);
        if (item == null) return false;
        try {
            return new ItemStack(item).is(net.minecraft.tags.ItemTags.create(
                    new net.minecraft.resources.ResourceLocation("tconstruct", "modifiable")));
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    /**
     * The first stack-aware verdict on {@code stack}, or empty when no provider claims it.
     *
     * <p>First answer wins rather than most restrictive: a provider speaks about its own mod's
     * items, so two providers claiming one stack means one of them is wrong about it, and picking
     * the harsher verdict would hide that behind a plausible-looking refusal. A provider that
     * throws is treated as having declined — an integration's failure must not lock a player out
     * of an item the rest of the mod would have allowed.
     */
    public static Optional<RequirementDecision> resolveStack(ServerPlayer player, ItemStack stack,
                                                             LockAction action) {
        if (player == null || stack == null || stack.isEmpty()) return Optional.empty();
        for (StackLockProvider provider : stackProviders()) {
            try {
                Optional<RequirementDecision> decision = provider.resolve(player, stack, action);
                if (decision != null && decision.isPresent()) return decision;
            } catch (RuntimeException e) {
                RunicSkills.getLOGGER().warn(
                        "[Runic Skills] stack lock provider {} threw; the item-id rules decide instead",
                        provider.id(), e);
            }
        }
        return Optional.empty();
    }

    /** Convenience adapter for the existing static {@code generateLockItems()} methods. */
    public static LockItemProvider adapter(String id,
                                           Predicate<HandlerCommonConfig> active,
                                           Supplier<List<LockItem>> generator) {
        return new LockItemProvider() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public boolean isActive(HandlerCommonConfig cfg) {
                return active.test(cfg);
            }

            @Override
            public List<LockItem> generateLockItems() {
                List<LockItem> generated = generator.get();
                return generated != null ? generated : List.of();
            }
        };
    }

    private static void registerDefaults() {
        // Order mirrors the pre-1.3.8 HandlerSkill.injectIntegrationItems chain exactly so the
        // putIfAbsent merge precedence between generated providers is preserved.
        register(adapter("spartan",
                cfg -> cfg.enableSpartanIntegration && SpartanIntegration.isAnyLoaded(),
                SpartanIntegration::generateLockItems));
        register(adapter("iceandfire",
                cfg -> cfg.enableIceAndFireIntegration && IceAndFireIntegration.isModLoaded(),
                IceAndFireIntegration::generateLockItems));
        register(adapter("locks",
                cfg -> LocksIntegration.isModLoaded(),
                LocksIntegration::generateLockItems));
        register(adapter("samurai_dynasty",
                cfg -> SamuraiDynastyIntegration.isModLoaded(),
                SamuraiDynastyIntegration::generateLockItems));
        register(adapter("more_vanilla",
                cfg -> MoreVanillaIntegration.isAnyLoaded(),
                MoreVanillaIntegration::generateLockItems));
        register(adapter("jewelcraft",
                cfg -> cfg.enableJewelcraftIntegration && JewelcraftIntegration.isModLoaded(),
                JewelcraftIntegration::generateLockItems));

        // Standalone Forge-only providers (since 1.3.8). These live in this package precisely because
        // their target mods' event-handler integration classes hard-reference the mod API, which must
        // not be eagerly resolved from this always-loaded static initializer.
        register(new IronsSpellbooksLockProvider());

        // Apprentice's Codex (2.2.1). Typed rules only: a Codex gate is always a statement about a
        // particular action — equipping a grimoire, firing a spellgun, operating a workbench — and
        // publishing it into the action-blind id table as well would mean the gate on operating a
        // workstation also forbade breaking it.
        registerTypedProvider(new ApprenticeCodexLockProvider());

        // Registry-driven (discovered) providers for the long tail of installed + documented mods.
        // Base level ~ gameplay weight. All gated by disabledDiscoveredLockMods + scaled by
        // discoveredLockLevelMultiplier; inactive (no-op) when the target mod is absent.
        // -- Installed-in-Runecraft mods that previously had no lock coverage --
        // Epic Knights family. Namespaces verified against the Runecraft jars' assets/ folders:
        // base = magistuarmory, plus the Japanese Armory (double underscore), and
        // Antique Legacy (assets namespace is "antiquelegacy", NOT "epic_knights_antique_legacy").
        // Epic Knights: Ice & Fire ("epic_knights_ice_and_fire") is handled inside IceAndFireIntegration
        // so dragonbone (22), dragonsteel (28), and myrmex (14-16) weapons keep Ice & Fire's progression
        // tiers instead of falling back to level 12.
        // 2.4.1: the family's own wood/stone tiers, cloth armour and plank-repaired shields carry vanilla
        // material evidence (NativeMaterialLocks), so a wooden short sword is gated like a wooden sword
        // rather than as level-12 gear. Only magistuarmory's untiered bows (the longbow) were inspected.
        register(new GenericNamespaceLockProvider("epic_knights", 12,
                new NativeMaterialLocks.Evidence(true, java.util.Set.of("magistuarmory")),
                "magistuarmory", "magistuarmoryaddon", "darkagesarmory",
                "epic_knights__japanese_armory", "antiquelegacy"));
        register(new GenericNamespaceLockProvider("aquaculture", 10, "aquaculture"));
        // Call of the Yucatan — flint/jade/hematite-tier spears, shields, helmets, axes.
        register(new GenericNamespaceLockProvider("call_of_yucutan", 8, "call_of_yucutan"));
        register(new GenericNamespaceLockProvider("galosphere", 8, "galosphere"));
        register(new GenericNamespaceLockProvider("undergarden", 10, "undergarden"));
        register(new DeeperDarkerLockProvider());
        register(new GenericNamespaceLockProvider("dragonsteel", 16, "dragonsteel"));
        register(new GenericNamespaceLockProvider("cataclysm", 20, "cataclysm"));
        register(new GenericNamespaceLockProvider("mowziesmobs", 14, "mowziesmobs"));
        register(new GenericNamespaceLockProvider("farmersdelight", 4, "farmersdelight"));
        register(new GenericNamespaceLockProvider("siegemachines", 12, "siegemachines"));
        // -- README-advertised mods (may be absent locally; activate when present) --
        register(new GenericNamespaceLockProvider("fantasy_armor", 8, "fantasy_armor"));
        register(new GenericNamespaceLockProvider("naturesaura", 8, "naturesaura"));
        register(new GenericNamespaceLockProvider("bosses_of_mass_destruction", 18, "bosses_of_mass_destruction"));
        register(new GenericNamespaceLockProvider("jet_and_elias", 10, "jet_and_elias_armors"));
        register(new GenericNamespaceLockProvider("nichirin_dynasty", 12, "nichirin_dynasty"));
        register(new GenericNamespaceLockProvider("saintsdragons", 14, "saintsdragons"));
        register(new GenericNamespaceLockProvider("stalwart_dungeons", 12, "stalwart_dungeons"));

        // -- Culinary layer (since 1.6.0): Farmer's Delight addons + Let's Do series --
        // Only gear-like items match LockGen keywords (knives, tools, the odd armor piece); food,
        // crops, seeds and decoration never classify, so they are never locked. Mod ids verified
        // against upstream mods.toml (Let's Do jars are letsdo-<x>-forge but register the bare id).
        register(new GenericNamespaceLockProvider("dungeonsdelight", 6, "dungeonsdelight"));
        register(new GenericNamespaceLockProvider("fruitsdelight", 4, "fruitsdelight"));
        register(new GenericNamespaceLockProvider("rusticdelight", 4, "rusticdelight"));
        register(new GenericNamespaceLockProvider("vintagedelight", 4, "vintagedelight"));
        register(new GenericNamespaceLockProvider("brewinandchewin", 4, "brewinandchewin"));
        register(new GenericNamespaceLockProvider("letsdo", 5,
                "vinery", "bakery", "brewery", "candlelight", "meadow",
                "farm_and_charm", "beachparty", "herbalbrews"));

        // -- Bespoke Forge-only providers (since 1.6.0) --
        // Custom rules instead of GenericNamespaceLockProvider because LockGen keywords would
        // misfile them: "rod" → magic (Starcatcher fishing rods), "hammer" → melee weapon and
        // "_head"/"_blade" component false-positives (Overgeared smithing kit).
        register(new StarcatcherLockProvider());
        register(new OvergearedLockProvider());

        // Finished equipment from the four newest integrations. Manual locks retain precedence.
        for (var module : com.otectus.runicskills.integration.common.IntegrationModule.values()) {
            register(new RecentEquipmentLockProvider(module));
        }

        // The Immersive series (2.3.0): reviewed INTERACT_BLOCK rules on the stations and id rules on
        // the hand tools. Both name only ids, so they load everywhere; the stack-aware jewelry rule
        // names Immersive Jewelry's records and is registered by JewelryBootstrap when that mod is present.
        registerTypedProvider(new ImmersiveStationGateProvider());
        register(new ImmersiveToolLockProvider());
        registerTypedProvider(new ParCoolLockProvider());
    }
}

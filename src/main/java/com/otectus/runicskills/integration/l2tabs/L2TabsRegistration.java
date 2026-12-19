package com.otectus.runicskills.integration.l2tabs;

import com.otectus.runicskills.RunicSkills;
import dev.xkmc.l2tabs.init.L2Tabs;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Registers Runic Skills' entries in L2Tabs 3's tab registry ({@code l2tabs:tab}).
 *
 * <p>L2Tabs 0.3 (Forge 1.20.1) took a tab through a client-side {@code TabRegistry.registerTab} call.
 * L2Tabs 3 (inside L2Library for NeoForge 1.21.1) makes every tab a registry entry whose icon and
 * order are the {@code l2tabs:icon} and {@code l2tabs:order} data maps; data maps are server data,
 * synced to clients, so the entries have to exist on the server as well, the way L2Tabs registers its
 * own Inventory and Attributes tabs. The icon and order rows are in
 * {@code data/l2tabs/data_maps/l2tabs/tab/}; the order (3500, then 3600 for the CustomNPCs bridge
 * tabs) is the priority the Forge line passed to {@code registerTab}.
 *
 * <p>Nothing here names a client class. A token only stores a supplier for its tab factory, which
 * L2Tabs calls when it builds a tab on the client; the factories themselves are provided by
 * {@code L2TabsClientIntegration} from the client entry point. Raw types are used for the same reason:
 * the tab type parameter is bounded by L2Tabs' {@code TabBase}, a client widget.
 *
 * <p>Called only when L2Tabs is installed ({@code RunicSkills.tryLoadIntegration}); the registry
 * does not exist otherwise.
 */
public final class L2TabsRegistration {
    private L2TabsRegistration() {}

    public static final String SKILLS = "skills";
    public static final String CUSTOMNPCS_FACTIONS = "customnpcs_factions";
    public static final String CUSTOMNPCS_QUESTS = "customnpcs_quests";

    /** L2Tabs' tab registry, named by id so this class needs no L2Core types. */
    private static final ResourceKey<Registry<Object>> TABS =
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath("l2tabs", "tab"));

    /** Registered tokens by Runic id; the client adapter reads them to build and recognise tabs. */
    private static final Map<String, Object> TOKENS = new ConcurrentHashMap<>();
    /** Tab factories by Runic id, supplied from the client; absent on a dedicated server. */
    private static final Map<String, Supplier<Object>> FACTORIES = new ConcurrentHashMap<>();

    public static void register(IEventBus modBus) {
        DeferredRegister<Object> tabs = DeferredRegister.create(TABS, RunicSkills.MOD_ID);
        tabs.register(SKILLS, () -> token(SKILLS, Component.translatable("screen.skill.title")));
        // The CustomNPCs destinations L2 hosts as its own tabs when both strips are installed.
        if (ModList.get().isLoaded("customnpcs")) {
            tabs.register(CUSTOMNPCS_FACTIONS, () -> token(CUSTOMNPCS_FACTIONS, Component.translatable("menu.factions")));
            tabs.register(CUSTOMNPCS_QUESTS, () -> token(CUSTOMNPCS_QUESTS, Component.translatable("quest.quest")));
        }
        tabs.register(modBus);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static Object token(String id, Component title) {
        Supplier factory = () -> {
            Supplier<Object> provided = FACTORIES.get(id);
            if (provided == null) throw new IllegalStateException("No L2 tab factory for runicskills:" + id + " on this side");
            return provided.get();
        };
        Object token = L2Tabs.GROUP.registerTab(factory, title);
        TOKENS.put(id, token);
        return token;
    }

    /** Supplies the client-side factory for one of the tokens above. */
    public static void provideFactory(String id, Supplier<Object> factory) {
        FACTORIES.put(id, factory);
    }

    /** The registered token for {@code id}, or null if it was not registered. */
    public static Object token(String id) {
        return TOKENS.get(id);
    }
}

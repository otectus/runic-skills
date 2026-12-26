package com.otectus.runicskills.common.command;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.otectus.runicskills.registry.RegistryPassives;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistryPowers;
import com.otectus.runicskills.registry.availability.Availability;
import com.otectus.runicskills.registry.availability.FeatureAvailability;
import com.otectus.runicskills.registry.availability.FeatureKind;
import com.otectus.runicskills.registry.availability.Integration;
import com.otectus.runicskills.registry.availability.IntegrationHealth;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import com.otectus.runicskills.registry.RegistryTitles;

/** {@code /skills integrations features}: what this server can run, and why not the rest. Read-only. */
final class FeaturesCommand {

    private FeaturesCommand() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("features")
                .executes(c -> summary(c.getSource()))
                .then(Commands.argument("feature", ResourceLocationArgument.id())
                        .suggests((c, b) -> SharedSuggestionProvider.suggestResource(all().map(Availability.Key::id).distinct(), b))
                        .executes(c -> explain(c.getSource(), ResourceLocationArgument.getId(c, "feature"))));
    }

    private static Stream<Availability.Key> all() {
        return Stream.of(
                RegistryPerks.getCachedValues().stream().map(p -> new Availability.Key(FeatureKind.PERK, p.key)),
                RegistryPassives.getCachedValues().stream().map(p -> new Availability.Key(FeatureKind.PASSIVE, p.key)),
                RegistryPowers.getCachedValues().stream().map(p -> new Availability.Key(FeatureKind.POWER, p.key)),
                RegistryTitles.getCachedValues().stream().map(t -> new Availability.Key(FeatureKind.TITLE, t.key())))
                .flatMap(s -> s);
    }

    /** One line per cause, so a pack without a magic mod prints one line for all its spell perks. */
    private static int summary(CommandSourceStack source) {
        Map<FeatureAvailability, Integer> causes = new LinkedHashMap<>();
        for (Availability.Entry entry : Availability.notNative()) causes.merge(entry.availability(), 1, Integer::sum);
        int unavailable = 0;
        int fallback = 0;
        for (Map.Entry<FeatureAvailability, Integer> cause : causes.entrySet()) {
            if (cause.getKey().usable()) fallback += cause.getValue();
            else unavailable += cause.getValue();
        }
        int total = (int) all().count();
        int shownFallback = fallback;
        int shownUnavailable = unavailable;
        source.sendSuccess(() -> Component.translatable("commands.runicskills.features.summary",
                total - shownFallback - shownUnavailable, shownFallback, shownUnavailable), false);
        causes.entrySet().stream()
                .sorted(Map.Entry.<FeatureAvailability, Integer>comparingByValue().reversed())
                .forEach(cause -> source.sendSuccess(() -> Component.literal("  " + cause.getValue() + ": ")
                        .append(describe(cause.getKey())), false));
        return Math.max(1, total - unavailable);
    }

    private static int explain(CommandSourceStack source, ResourceLocation id) {
        // The argument type puts a bare name into the minecraft namespace.
        ResourceLocation wanted = "minecraft".equals(id.getNamespace())
                ? ResourceLocation.fromNamespaceAndPath(com.otectus.runicskills.RunicSkills.MOD_ID, id.getPath()) : id;
        int found = 0;
        for (Availability.Key key : all().filter(k -> k.id().equals(wanted)).toList()) {
            FeatureAvailability answer = switch (key.kind()) {
                case PERK -> Availability.of(RegistryPerks.getPerk(key.id().getPath()));
                case PASSIVE -> Availability.of(RegistryPassives.getPassive(key.id().getPath()));
                case POWER -> Availability.of(RegistryPowers.getPower(key.id().getPath()));
                case TITLE -> Availability.of(RegistryTitles.getTitle(key.id().getPath()));
            };
            source.sendSuccess(() -> Component.literal(key.kind().id() + " " + key.id() + ": ").append(describe(answer)), false);
            found++;
        }
        if (found == 0) source.sendFailure(Component.translatable("commands.runicskills.features.unknown", wanted.toString()));
        return found;
    }

    private static MutableComponent describe(FeatureAvailability availability) {
        if (availability.isNative()) {
            return Component.translatable("commands.runicskills.features.native").withStyle(ChatFormatting.GREEN);
        }
        return availability.isFallback()
                ? Component.translatable("tooltip.runicskills.feature.fallback", availability.describe()).withStyle(ChatFormatting.AQUA)
                : availability.describe().withStyle(ChatFormatting.YELLOW);
    }

    /** The same answers for the diagnostic report, in full. */
    static JsonObject report() {
        JsonObject root = new JsonObject();
        JsonObject integrations = new JsonObject();
        for (Integration integration : Integration.values()) {
            FeatureAvailability problem = integration.problem();
            integrations.addProperty(integration.name().toLowerCase(Locale.ROOT), problem == null ? "usable" : name(problem.reason()));
        }
        root.add("integrations", integrations);
        JsonObject failures = new JsonObject();
        IntegrationHealth.failures().forEach(failures::addProperty);
        root.add("start_failures", failures);
        JsonArray entries = new JsonArray();
        for (Availability.Entry entry : Availability.notNative()) {
            JsonObject line = new JsonObject();
            line.addProperty("kind", entry.key().kind().id());
            line.addProperty("id", entry.key().id().toString());
            line.addProperty("state", entry.availability().state().name().toLowerCase(Locale.ROOT));
            line.addProperty("reason", name(entry.availability().reason()));
            line.addProperty("detail", String.join(", ", entry.availability().args()));
            entries.add(line);
        }
        root.add("not_native", entries);
        return root;
    }

    private static String name(FeatureAvailability.Reason reason) {
        return reason.name().toLowerCase(Locale.ROOT);
    }
}

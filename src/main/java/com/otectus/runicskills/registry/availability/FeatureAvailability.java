package com.otectus.runicskills.registry.availability;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;
import java.util.Locale;

/**
 * One answer to "can this feature do anything on this server right now?".
 *
 * <p>Instances are immutable. The common ones are shared constants, because the question is asked
 * from {@code Perk.isEnabled}, which runs around a hundred times per melee hit.
 *
 * @param state  whether the feature runs natively, through its standalone fallback, or not at all
 * @param reason why it is not native; {@link Reason#NONE} for a native feature
 * @param args   what the reason refers to: mod names, a config key, a content id
 */
public record FeatureAvailability(State state, Reason reason, List<String> args) {

    public enum State {
        /** Every requirement is met, or the feature never had one. */
        NATIVE,
        /** The integration is not usable, and the feature runs its own standalone behaviour instead. */
        FALLBACK,
        /** The feature cannot do anything and must not be offered, unlocked, equipped or applied. */
        UNAVAILABLE
    }

    /**
     * Why a feature is not running natively. The lang key is {@code availability.runicskills.reason.<name>}.
     * Reasons that may or may not name something have a second text under {@code <key>.named}.
     */
    public enum Reason {
        NONE,
        /** A required mod is not installed. Argument: the mod's name. */
        MISSING_MOD,
        /** None of several alternative mods is installed. Argument: their names. */
        MISSING_ANY_MOD,
        /** The mod is installed in a version this release does not support. Argument: the mod's name. */
        UNSUPPORTED_VERSION,
        /** The mod is supported, but its integration is switched off in the server config. */
        INTEGRATION_DISABLED,
        /** The integration did not start. Argument: the mod's name. */
        INTEGRATION_FAILED,
        /** The integration runs, but the specific hook, registry entry or attribute is not there. */
        CAPABILITY_MISSING(true),
        /** No installed mod or datapack supplies the items or tags this feature acts on. */
        CONTENT_MISSING(true),
        /** Another installed mod owns the mechanic, so this feature steps aside. */
        OWNED_BY_OTHER_MOD,
        /** The integration does not exist for this loader and Minecraft version. */
        NOT_ON_THIS_PLATFORM,
        /** Switched off, or set to a value with no effect, in the server config. */
        DISABLED_BY_CONFIG,
        /** A datapack disabled it or added a requirement that is not met. */
        DISABLED_BY_DATAPACK(true),
        /** Registered for old saves only; it has no behaviour. */
        INERT;

        /** Whether the name is optional, and the reason therefore has two texts. */
        public final boolean optionalName;

        Reason() {
            this(false);
        }

        Reason(boolean optionalName) {
            this.optionalName = optionalName;
        }

        public String langKey() {
            return "availability.runicskills.reason." + name().toLowerCase(Locale.ROOT);
        }
    }

    /** The result of the overwhelming majority of checks. */
    public static final FeatureAvailability NATIVE = new FeatureAvailability(State.NATIVE, Reason.NONE, List.of());
    public static final FeatureAvailability CONFIG_DISABLED = unavailable(Reason.DISABLED_BY_CONFIG);
    public static final FeatureAvailability INERT = unavailable(Reason.INERT);

    public FeatureAvailability {
        args = List.copyOf(args);
    }

    public static FeatureAvailability unavailable(Reason reason, String... args) {
        return new FeatureAvailability(State.UNAVAILABLE, reason, List.of(args));
    }

    /** The same cause, answered by the feature's standalone behaviour instead of by disabling it. */
    public FeatureAvailability asFallback() {
        return new FeatureAvailability(State.FALLBACK, reason, args);
    }

    /** Whether the feature may be offered, unlocked, equipped and applied. */
    public boolean usable() {
        return state != State.UNAVAILABLE;
    }

    public boolean isNative() {
        return state == State.NATIVE;
    }

    public boolean isFallback() {
        return state == State.FALLBACK;
    }

    /**
     * Whether menus leave the feature out for a player who does not own it.
     *
     * @param hideSwitchedOff the server's preference for features it switched off itself
     */
    public boolean hidden(boolean hideSwitchedOff) {
        if (usable()) return false;
        return switch (reason) {
            // The player can see the mechanic working through the other mod, so a silent gap in the
            // tree would look like a bug.
            case OWNED_BY_OTHER_MOD -> false;
            case DISABLED_BY_CONFIG -> hideSwitchedOff;
            default -> true;
        };
    }

    /** The lang key of {@link #describe()}; its one argument is {@link #detail()}. */
    public String langKey() {
        return reason.optionalName && !args.isEmpty() ? reason.langKey() + ".named" : reason.langKey();
    }

    /** The names the reason refers to, or an empty string. */
    public String detail() {
        return String.join(", ", args);
    }

    /** The localized reason, or an empty component for a native feature. */
    public MutableComponent describe() {
        if (reason == Reason.NONE) return Component.empty();
        return Component.translatable(langKey(), detail());
    }
}

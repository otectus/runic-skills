package com.otectus.runicskills.common.inventory;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraftforge.fml.loading.LoadingModList;
import net.minecraftforge.fml.loading.moddiscovery.ModFileInfo;
import net.minecraftforge.forgespi.language.IModInfo;
import net.minecraftforge.forgespi.locating.IModFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.jar.Attributes;
import java.util.jar.Manifest;

/**
 * Single startup decision for stack-count representation and Pack Mule capacity ownership on Forge 1.20.1.
 *
 * <p>Resolved once from {@link LoadingModList} before any affected Minecraft or Forge class transforms,
 * identically on both physical sides. Never reads gameplay config, never calls {@code ModList.get()},
 * never initializes optional mod classes, never matches filenames, and isolates SHA-256 diagnostic
 * failures from ownership detection.
 *
 * <p>If {@link LoadingModList} is unavailable or fails to resolve when an affected target transforms,
 * this fails closed to {@link #UNSUPPORTED_OVERLAP} with {@code resolutionFailed = true} and
 * {@code safeDecodePath = false} rather than caching {@link #RUNIC}.
 */
public enum StackRepresentationProvider {
    RUNIC(StackCapacityMath.MAX_SERIALIZED_COUNT, true, true, true),
    EXTERNAL_DELEGATED(Integer.MAX_VALUE, false, false, false),
    UNSUPPORTED_OVERLAP(Integer.MAX_VALUE, false, false, false);

    private static final Logger LOGGER = LoggerFactory.getLogger("runicskills");

    public static final String LOADER = "forge";
    public static final String MC_VERSION = "1.20.1";

    static final String BIGGER_STACKS = "biggerstacks";
    static final String VERIFIED_BIGGER_STACKS = "1.20.1-2026.06.17";
    static final String INSPECTED_BIGGER_STACKS_SHA256 =
            "70840af81e6f734a6ea9c5eecf1f540eb470e42ce8339a5f4cb381a3cfc36204";

    static final String MEGA_STACKS = "megastacks";
    static final String VERIFIED_MEGA_STACKS = "1.0.0";
    static final String INSPECTED_MEGA_STACKS_SHA256 =
            "7de5ec5648534a9b68f66541e5f4eaee9c922709eae363c76ace2e325cd9c8e8";

    static final String NUMISMATIC_OVERHAUL = "numismaticoverhaul";
    static final String VERIFIED_NUMISMATIC_2_0_0 = "2.0.0";
    static final String VERIFIED_NUMISMATIC_2_0_1 = "2.0.1";
    static final String VERIFIED_NUMISMATIC_2_0_2 = "2.0.2";
    static final Set<String> VERIFIED_NUMISMATIC_VERSIONS = Set.of(
            VERIFIED_NUMISMATIC_2_0_0, VERIFIED_NUMISMATIC_2_0_1, VERIFIED_NUMISMATIC_2_0_2);
    public static final String INSPECTED_NUMISMATIC_2_0_0_SHA256 =
            "55ea3827007ca76442467173e2940fb11103a17d16b94c14912610208a9c8dfe";
    public static final String INSPECTED_NUMISMATIC_2_0_1_SHA256 =
            "80a59ed9c69cc657fef5e6007b8eee864de5273ee5bcc4e63688bed58d896532";
    public static final String INSPECTED_NUMISMATIC_2_0_2_SHA256 =
            "c4ea475a3ed4be1725d1e3871a24565454cad8df1b88ac2aece0d1c9e1be12cd";

    static final String ALL_STACKS_INFINITE = "allstacksinfinite";
    public static final String VERIFIED_ALL_STACKS_INFINITE = "14.3.0.11";
    public static final String INSPECTED_ALL_STACKS_INFINITE_SHA256 =
            "48aa4979bdd4d493f05dd229b1d755523512025c5bb702c324b568813e78703f";

    static final List<String> WATCHED_MOD_IDS = List.of(
            ALL_STACKS_INFINITE, BIGGER_STACKS, MEGA_STACKS, NUMISMATIC_OVERHAUL);

    /** Legacy metadata record retained for existing callers and unit tests. */
    public record DetectedMod(String modId, String version, String sha256) {}

    /** Pure legacy selection result retained for existing callers and unit tests. */
    public record Selection(StackRepresentationProvider provider, String detail) {}

    /** Inspected metadata for one watched mod from the early loading mod list. */
    public record ArtifactMetadata(
            String modId,
            String version,
            String sha256,
            String mixinPackage,
            List<String> mixinConfigs,
            Set<String> registeredMixins,
            boolean metadataReadable) {

        public ArtifactMetadata {
            modId = modId == null ? "" : modId.trim().toLowerCase(Locale.ROOT);
            version = (version == null || version.isBlank()) ? "unknown" : version.trim();
            sha256 = (sha256 == null || sha256.isBlank()) ? "unavailable" : sha256.trim();
            mixinPackage = mixinPackage == null ? "" : mixinPackage.trim();
            mixinConfigs = mixinConfigs == null ? List.of() : List.copyOf(new TreeSet<>(mixinConfigs));
            registeredMixins = registeredMixins == null ? Set.of() : Set.copyOf(new TreeSet<>(registeredMixins));
        }

        public static ArtifactMetadata fromDetected(DetectedMod mod) {
            if (mod == null) return null;
            return new ArtifactMetadata(mod.modId(), mod.version(), mod.sha256(), "", List.of(), Set.of(), false);
        }

        public String shortSha256() {
            if (sha256 == null || sha256.isEmpty() || "unhashed".equals(sha256)) return "unhashed";
            return sha256.length() > 12 ? sha256.substring(0, 12) : sha256;
        }

        public boolean hasRegisteredMixinEndingWith(String suffix) {
            for (String m : registeredMixins) {
                if (m.endsWith(suffix)) return true;
            }
            return false;
        }
    }

    /** Per-operation ownership breakdown consumed by diagnostics, commands, and tests. */
    public record OperationOwners(
            String saveCounts,
            String ordinaryPacketCounts,
            String creativeDecodeAndPlacement,
            String playerCapacity,
            String menus,
            String wrappers) {}

    /** Complete immutable startup decision shared by the mixin plugin, policy, persistence, commands, and UI. */
    public record Decision(
            StackRepresentationProvider provider,
            String loader,
            String minecraftVersion,
            String primaryOwnerModId,
            String primaryOwnerLabel,
            List<ArtifactMetadata> participants,
            OperationOwners owners,
            boolean ownsSaveCountWrites,
            boolean readsLegacyRunicSaves,
            boolean ownsOrdinaryPacketCounts,
            boolean ownsCreativeDecode,
            boolean ownsCreativePlacement,
            boolean grantsPackMuleCapacity,
            boolean appliesMenuCapacityHooks,
            boolean appliesWrapperCapacityHooks,
            int maxRepresentableCount,
            boolean boundKnown,
            boolean safeDecodePath,
            boolean resolutionFailed,
            String wireSignature,
            String reason,
            String detail) {

        public Decision {
            participants = participants == null ? List.of() : List.copyOf(participants);
        }

        public boolean ownsNbtCount() {
            return ownsSaveCountWrites;
        }

        public boolean ownsNetworkCount() {
            return ownsOrdinaryPacketCounts;
        }

        public Selection toSelection() {
            return new Selection(provider, detail);
        }
    }

    private static volatile Decision selectedDecision;

    private final int maxRepresentableCount;
    private final boolean ownsNbtCount;
    private final boolean ownsNetworkCount;
    private final boolean grantsPackMuleCapacity;

    StackRepresentationProvider(int maxRepresentableCount, boolean ownsNbtCount,
            boolean ownsNetworkCount, boolean grantsPackMuleCapacity) {
        this.maxRepresentableCount = maxRepresentableCount;
        this.ownsNbtCount = ownsNbtCount;
        this.ownsNetworkCount = ownsNetworkCount;
        this.grantsPackMuleCapacity = grantsPackMuleCapacity;
    }

    public int maxRepresentableCount() {
        return maxRepresentableCount;
    }

    public boolean ownsNetworkCount() {
        return ownsNetworkCount;
    }

    public boolean ownsNbtCount() {
        return ownsNbtCount;
    }

    public boolean grantsPackMuleCapacity() {
        return grantsPackMuleCapacity;
    }

    /** Whether the startup decision has already been resolved and locked in. */
    public static boolean isResolved() {
        return selectedDecision != null;
    }

    /** The immutable startup decision, resolved once on first need and never changed after transforms. */
    public static Decision decision() {
        Decision current = selectedDecision;
        return current != null ? current : select();
    }

    /** The selected owner enum, chosen on first call and unchanged for the lifetime of the process. */
    public static StackRepresentationProvider selected() {
        return decision().provider();
    }

    /** One sentence naming the observed environment and why this owner was chosen. */
    public static String selectionDetail() {
        return decision().detail();
    }

    /** Early handshake signature validated before PLAY-state item packets are exchanged. */
    public static String wireProtocolSignature() {
        return decision().wireSignature();
    }

    private static synchronized Decision select() {
        if (selectedDecision != null) return selectedDecision;
        Decision result = resolveFromSupplier(StackRepresentationProvider::collectFromLoadingModList);
        selectedDecision = result;
        if (result.resolutionFailed()) {
            LOGGER.error("Runic Skills stack representation FAILED TO RESOLVE ({}): {}. "
                    + "All Runic count/capacity mixins are suppressed; world saves will not be modified until resolved.",
                    result.provider(), result.detail());
        } else {
            LOGGER.info("Runic Skills stack representation [{} {}]: {} — {}. "
                    + "Owners: save={}, packet={}, creative={}, capacity={}, menus={}, wrappers={}. "
                    + "Max representable count {}; wire signature={}; Pack Mule capacity {}.",
                    result.loader(), result.minecraftVersion(), result.provider(), result.detail(),
                    result.owners().saveCounts(), result.owners().ordinaryPacketCounts(),
                    result.owners().creativeDecodeAndPlacement(), result.owners().playerCapacity(),
                    result.owners().menus(), result.owners().wrappers(),
                    result.boundKnown() ? String.valueOf(result.maxRepresentableCount()) : "unknown",
                    result.wireSignature(),
                    result.grantsPackMuleCapacity() ? "available" : "deferred");
        }
        return result;
    }

    /**
     * Resolves ownership using an injected artifact supplier so loader-free tests can verify
     * null-list, exception, and populated-list paths without touching global state.
     */
    public static Decision resolveFromSupplier(Supplier<List<ArtifactMetadata>> supplier) {
        try {
            List<ArtifactMetadata> artifacts = supplier.get();
            if (artifacts == null) {
                return unresolvedDecision("LoadingModList was unavailable before stack-class transformation");
            }
            return evaluateArtifacts(artifacts);
        } catch (RuntimeException | LinkageError failure) {
            return unresolvedDecision("LoadingModList inspection failed (" + failure + ")");
        }
    }

    private static Decision unresolvedDecision(String cause) {
        String detail = cause + "; Runic Skills refuses to guess RUNIC ownership, suppresses all "
                + "Runic count/capacity hooks, and halts save writes until the mod list can be inspected";
        return new Decision(
                UNSUPPORTED_OVERLAP,
                LOADER, MC_VERSION,
                "unresolved", "unresolved stack provider",
                List.of(),
                new OperationOwners("unresolved", "unresolved", "unresolved",
                        "deferred (unresolved)", "vanilla/unresolved", "vanilla/unresolved"),
                false, false, false, false, false, false, false, false,
                Integer.MAX_VALUE, false, false, true,
                "unresolved",
                cause,
                detail);
    }

    /** Legacy 2-argument evaluator retained for compatibility with existing unit tests. */
    public static Selection evaluate(DetectedMod biggerStacks, DetectedMod megaStacks) {
        List<ArtifactMetadata> mods = new ArrayList<>();
        if (biggerStacks != null) mods.add(ArtifactMetadata.fromDetected(biggerStacks));
        if (megaStacks != null) mods.add(ArtifactMetadata.fromDetected(megaStacks));
        return evaluateArtifacts(mods).toSelection();
    }

    /**
     * Deterministic, order-independent evaluation over all detected relevant artifacts.
     */
    public static Decision evaluateArtifacts(Collection<ArtifactMetadata> rawArtifacts) {
        List<ArtifactMetadata> sorted = normalizeAndSort(rawArtifacts);
        if (sorted.isEmpty()) {
            return runicDecision(List.of(), "no other stack-representation mod was found");
        }

        List<ArtifactMetadata> globalProviders = new ArrayList<>();
        List<ArtifactMetadata> coexisting = new ArrayList<>();
        for (ArtifactMetadata mod : sorted) {
            if (!WATCHED_MOD_IDS.contains(mod.modId())) continue;
            if (isGlobalProviderOnForge(mod)) {
                globalProviders.add(mod);
            } else {
                coexisting.add(mod);
            }
        }

        if (globalProviders.isEmpty()) {
            String note = coexisting.isEmpty()
                    ? "no other stack-representation mod was found"
                    : "only non-conflicting mods were found (" + describeList(coexisting) + ")";
            return runicDecision(coexisting, note);
        }

        List<ArtifactMetadata> allParticipants = new ArrayList<>(globalProviders.size() + coexisting.size());
        allParticipants.addAll(globalProviders);
        allParticipants.addAll(coexisting);
        allParticipants.sort(Comparator.comparing(ArtifactMetadata::modId));

        if (globalProviders.size() > 1) {
            return multiProviderConflict(globalProviders, allParticipants);
        }

        return evaluateSingleGlobalProvider(globalProviders.get(0), allParticipants);
    }

    private static List<ArtifactMetadata> normalizeAndSort(Collection<ArtifactMetadata> rawArtifacts) {
        if (rawArtifacts == null || rawArtifacts.isEmpty()) return List.of();
        List<ArtifactMetadata> cleaned = new ArrayList<>();
        Set<String> seenIds = new LinkedHashSet<>();
        List<ArtifactMetadata> copy = new ArrayList<>();
        for (ArtifactMetadata item : rawArtifacts) {
            if (item != null && !item.modId().isEmpty()) copy.add(item);
        }
        copy.sort(Comparator.comparing(ArtifactMetadata::modId)
                .thenComparing(ArtifactMetadata::version)
                .thenComparing(ArtifactMetadata::sha256));
        for (ArtifactMetadata item : copy) {
            if (seenIds.add(item.modId())) cleaned.add(item);
        }
        return Collections.unmodifiableList(cleaned);
    }

    private static boolean isGlobalProviderOnForge(ArtifactMetadata mod) {
        return switch (mod.modId()) {
            case BIGGER_STACKS, MEGA_STACKS, ALL_STACKS_INFINITE -> true;
            case NUMISMATIC_OVERHAUL -> {
                if (!mod.metadataReadable()) yield true;
                yield numismaticHasGlobalHooks(mod);
            }
            default -> false;
        };
    }

    private static boolean numismaticHasGlobalHooks(ArtifactMetadata mod) {
        return mod.hasRegisteredMixinEndingWith(".ItemStackMixin")
                || mod.hasRegisteredMixinEndingWith(".FriendlyByteBufMixin")
                || mod.hasRegisteredMixinEndingWith(".ServerGamePacketListenerImplMixin")
                || mod.hasRegisteredMixinEndingWith(".InvWrapperMixin");
    }

    private static Decision runicDecision(List<ArtifactMetadata> participants, String detail) {
        return new Decision(
                RUNIC,
                LOADER, MC_VERSION,
                "runicskills", "Runic Skills",
                participants,
                new OperationOwners(
                        "runicskills (int32 Count > 127)",
                        "runicskills (-128 + VarInt)",
                        "runicskills (destination slot / Pack Mule)",
                        "runicskills (64/128/192/256)",
                        "runicskills (MixPackMuleMenu)",
                        "runicskills (narrowed MixInvWrapper)"),
                true, true, true, true, true, true, true, true,
                StackCapacityMath.MAX_SERIALIZED_COUNT, true, true, false,
                "runic:forge1201:v1",
                "Runic Skills owns stack counts and Pack Mule capacity",
                detail);
    }

    private static Decision multiProviderConflict(List<ArtifactMetadata> globalProviders,
                                                  List<ArtifactMetadata> allParticipants) {
        String names = describeList(globalProviders);
        StringBuilder sig = new StringBuilder("ext:conflict");
        for (ArtifactMetadata mod : globalProviders) {
            sig.append(':').append(mod.modId());
        }
        boolean hasNumismaticAndBigger = globalProviders.stream().anyMatch(m -> NUMISMATIC_OVERHAUL.equals(m.modId()))
                && globalProviders.stream().anyMatch(m -> BIGGER_STACKS.equals(m.modId()));
        String caveat = hasNumismaticAndBigger
                ? " Note: Numismatic Overhaul Reforged Again 2.0.1/2.0.2 ConfigPlugin checks stale com.nyfaria keys "
                        + "and does not disable its conflicting mixins under Bigger Stacks."
                : "";
        String detail = "multiple global stack-representation mods are installed (" + names
                + "); Runic Skills cannot resolve collisions between third-party stack providers, "
                + "installs no count codec or Pack Mule capacity/creative-slot hook of its own, "
                + "leaves stored counts untouched, and defers Pack Mule capacity." + caveat;
        return new Decision(
                UNSUPPORTED_OVERLAP,
                LOADER, MC_VERSION,
                "conflict", "multiple stack mods",
                allParticipants,
                new OperationOwners(
                        "conflict (" + names + ")",
                        "conflict (" + names + ")",
                        "conflict (" + names + ")",
                        "deferred (conflict: " + names + ")",
                        "vanilla/foreign (Runic skipped)",
                        "vanilla/foreign (Runic skipped)"),
                false, true, false, false, false, false, false, false,
                Integer.MAX_VALUE, false, true, false,
                sig.toString(),
                "Multiple global stack providers installed: " + names,
                detail);
    }

    private static Decision evaluateSingleGlobalProvider(ArtifactMetadata mod, List<ArtifactMetadata> allParticipants) {
        return switch (mod.modId()) {
            case BIGGER_STACKS -> evaluateBiggerStacks(mod, allParticipants);
            case MEGA_STACKS -> evaluateMegaStacks(mod, allParticipants);
            case NUMISMATIC_OVERHAUL -> evaluateNumismatic(mod, allParticipants);
            case ALL_STACKS_INFINITE -> evaluateAllStacksInfinite(mod, allParticipants);
            default -> evaluateUnknownGlobal(mod, allParticipants);
        };
    }

    private static Decision evaluateBiggerStacks(ArtifactMetadata mod, List<ArtifactMetadata> participants) {
        boolean versionMatches = VERIFIED_BIGGER_STACKS.equals(mod.version());
        boolean hashMatches = INSPECTED_BIGGER_STACKS_SHA256.equals(mod.sha256());
        boolean hooksMatch = !mod.metadataReadable()
                || "portb.biggerstacks.mixin".equals(mod.mixinPackage())
                || mod.mixinConfigs().contains("biggerstacks.mixins.json");
        if (!versionMatches || !hooksMatch) {
            String detail = "Bigger Stacks " + mod.version() + " (sha256 " + mod.sha256()
                    + ") owns item counts, but this release has only read the representation of "
                    + VERIFIED_BIGGER_STACKS + ". Runic Skills is installing no count codec of its own and is "
                    + "neither validating nor rewriting stored counts; existing data is left exactly as it is. "
                    + "Pack Mule capacity is deferred. Install Bigger Stacks " + VERIFIED_BIGGER_STACKS
                    + " for a supported combination";
            return unsupportedSingle(mod, "Bigger Stacks", participants, detail,
                    "ext:biggerstacks:unverified");
        }
        String detail = "Bigger Stacks " + mod.version() + " owns item counts (sha256 " + mod.sha256()
                + (hashMatches ? ", matching the inspected artifact"
                        : ", differing from the inspected " + INSPECTED_BIGGER_STACKS_SHA256
                                + " — expected for a remapped development jar")
                + "); Runic Skills delegates count persistence, packet counts, and Pack Mule capacity/creative-slot hooks to it";
        return new Decision(
                EXTERNAL_DELEGATED, LOADER, MC_VERSION,
                BIGGER_STACKS, "Bigger Stacks",
                participants,
                new OperationOwners(
                        "biggerstacks (Count byte + BigCount int)",
                        "biggerstacks (int32 FriendlyByteBuf)",
                        "biggerstacks (ServerGamePacketListenerImpl)",
                        "deferred (biggerstacks)",
                        "biggerstacks",
                        "biggerstacks"),
                false, true, false, false, false, false, false, false,
                Integer.MAX_VALUE, true, true, false,
                "ext:biggerstacks:forge1201:v1",
                "Bigger Stacks " + mod.version() + " owns stack representation",
                detail);
    }

    private static Decision evaluateMegaStacks(ArtifactMetadata mod, List<ArtifactMetadata> participants) {
        boolean versionMatches = VERIFIED_MEGA_STACKS.equals(mod.version());
        boolean hashMatches = INSPECTED_MEGA_STACKS_SHA256.equals(mod.sha256());
        if (!versionMatches) {
            String detail = "Mega Stacks " + mod.version() + " (sha256 " + mod.sha256()
                    + ") owns item counts and the creative-slot limit, but this release has only read the "
                    + "representation of " + VERIFIED_MEGA_STACKS + ". Runic Skills is installing no count codec "
                    + "or Pack Mule capacity hook of its own and is neither validating nor rewriting stored counts; "
                    + "existing data is left exactly as it is. Pack Mule capacity is deferred. Install Mega Stacks "
                    + VERIFIED_MEGA_STACKS + " for a supported combination";
            return unsupportedSingle(mod, "Mega Stacks", participants, detail,
                    "ext:megastacks:unverified");
        }
        String detail = "Mega Stacks " + mod.version() + " owns item counts, stack limits, and the creative-slot limit "
                + "(sha256 " + mod.sha256()
                + (hashMatches ? ", matching the inspected artifact"
                        : ", differing from the inspected " + INSPECTED_MEGA_STACKS_SHA256
                                + " — expected for a Sinytra Connector or remapped jar")
                + "); Runic Skills delegates NBT count persistence, packet count encoding, and "
                + "Pack Mule capacity/creative-slot hooks to it";
        return new Decision(
                EXTERNAL_DELEGATED, LOADER, MC_VERSION,
                MEGA_STACKS, "Mega Stacks",
                participants,
                new OperationOwners(
                        "megastacks (int32 Count)",
                        "megastacks (megastacks:count share tag)",
                        "megastacks (ServerPlayNetworkHandlerMixin)",
                        "deferred (megastacks)",
                        "megastacks",
                        "megastacks"),
                false, true, false, false, false, false, false, false,
                Integer.MAX_VALUE, true, true, false,
                "ext:megastacks:forge1201:v1",
                "Mega Stacks " + mod.version() + " owns stack representation",
                detail);
    }

    private static Decision evaluateNumismatic(ArtifactMetadata mod, List<ArtifactMetadata> participants) {
        boolean versionVerified = VERIFIED_NUMISMATIC_VERSIONS.contains(mod.version());
        boolean expectedPackage = !mod.metadataReadable()
                || "tallestred.numismaticoverhaul.mixin".equals(mod.mixinPackage())
                || "com.nyfaria.numismaticoverhaul.mixin".equals(mod.mixinPackage());
        boolean expectedHooks = !mod.metadataReadable()
                || (mod.hasRegisteredMixinEndingWith(".ItemStackMixin")
                        && mod.hasRegisteredMixinEndingWith(".FriendlyByteBufMixin")
                        && mod.hasRegisteredMixinEndingWith(".ServerGamePacketListenerImplMixin"));
        if (!versionVerified || !expectedPackage || !expectedHooks) {
            return evaluateUnknownNumismatic(mod, participants);
        }
        String expectedSha = switch (mod.version()) {
            case VERIFIED_NUMISMATIC_2_0_0 -> INSPECTED_NUMISMATIC_2_0_0_SHA256;
            case VERIFIED_NUMISMATIC_2_0_1 -> INSPECTED_NUMISMATIC_2_0_1_SHA256;
            default -> INSPECTED_NUMISMATIC_2_0_2_SHA256;
        };
        boolean hashMatches = expectedSha.equals(mod.sha256());
        String pkgNote = mod.mixinPackage().isEmpty() ? "" : ", package " + mod.mixinPackage();
        String detail = "Numismatic Overhaul " + mod.version() + " (Forge Reforged Again" + pkgNote
                + ", sha256 " + mod.sha256()
                + (hashMatches ? ", matching the inspected artifact"
                        : ", differing from the inspected " + expectedSha
                                + " — expected for a remapped development jar")
                + ") owns global int32 NBT Count, 4-byte FriendlyByteBuf item counts, and the creative-slot limit (99); "
                + "Runic Skills delegates count persistence, packet counts, and Pack Mule capacity/creative-slot hooks to it "
                + "while retaining learned Pack Mule ranks and coin exclusions";
        return new Decision(
                EXTERNAL_DELEGATED, LOADER, MC_VERSION,
                NUMISMATIC_OVERHAUL, "Numismatic Overhaul",
                participants,
                new OperationOwners(
                        "numismaticoverhaul (int32 Count; reads byte/int)",
                        "numismaticoverhaul (4-byte int FriendlyByteBuf)",
                        "numismaticoverhaul (creative limit 99)",
                        "deferred (numismaticoverhaul; slot limit 99 / coins 99)",
                        "vanilla/numismaticoverhaul (Runic skipped)",
                        "numismaticoverhaul (InvWrapperMixin)"),
                false, true, false, false, false, false, false, false,
                Integer.MAX_VALUE, true, true, false,
                "ext:numismaticoverhaul:forge1201:int32",
                "Numismatic Overhaul " + mod.version() + " owns Forge stack count and creative hooks",
                detail);
    }

    private static Decision evaluateUnknownNumismatic(ArtifactMetadata mod, List<ArtifactMetadata> participants) {
        boolean nbtConflict = !mod.metadataReadable() || mod.hasRegisteredMixinEndingWith(".ItemStackMixin");
        boolean netConflict = !mod.metadataReadable() || mod.hasRegisteredMixinEndingWith(".FriendlyByteBufMixin");
        boolean creativeConflict = !mod.metadataReadable() || mod.hasRegisteredMixinEndingWith(".ServerGamePacketListenerImplMixin");
        boolean wrapperConflict = !mod.metadataReadable() || mod.hasRegisteredMixinEndingWith(".InvWrapperMixin");
        String detail = "Unverified Numismatic Overhaul build " + mod.version() + " (sha256 " + mod.sha256()
                + (mod.mixinPackage().isEmpty() ? "" : ", package " + mod.mixinPackage())
                + ") registers conflicting stack hooks (nbt=" + nbtConflict + ", packet=" + netConflict
                + ", creative=" + creativeConflict + ", wrapper=" + wrapperConflict
                + "); this release has verified Forge Reforged Again 2.0.0–2.0.2. "
                + "Conflicting Runic hooks are suppressed, existing data is preserved untouched, and Pack Mule capacity is deferred";
        return new Decision(
                UNSUPPORTED_OVERLAP, LOADER, MC_VERSION,
                NUMISMATIC_OVERHAUL, "Numismatic Overhaul",
                participants,
                new OperationOwners(
                        nbtConflict ? "numismaticoverhaul (unverified)" : "runicskills",
                        netConflict ? "numismaticoverhaul (unverified)" : "runicskills",
                        creativeConflict ? "numismaticoverhaul (unverified)" : "deferred",
                        "deferred (unverified numismaticoverhaul)",
                        "vanilla/foreign (Runic skipped)",
                        wrapperConflict ? "numismaticoverhaul (unverified)" : "vanilla (Runic skipped)"),
                !nbtConflict, true, !netConflict, false, false, false, false, false,
                Integer.MAX_VALUE, false, true, false,
                "ext:numismaticoverhaul:unverified",
                "Unverified Numismatic Overhaul " + mod.version(),
                detail);
    }

    private static Decision evaluateAllStacksInfinite(ArtifactMetadata mod, List<ArtifactMetadata> participants) {
        boolean versionVerified = VERIFIED_ALL_STACKS_INFINITE.equals(mod.version());
        boolean hooksMatch = !mod.metadataReadable()
                || ("net.rexbeto.allstacksinfinite.mixin".equals(mod.mixinPackage())
                        && mod.hasRegisteredMixinEndingWith(".ItemStackMixin")
                        && mod.hasRegisteredMixinEndingWith(".ServerGamePacketListenerImplMixin"));
        if (!versionVerified || !hooksMatch) {
            String detail = "All Stacks Infinite " + mod.version() + " (sha256 " + mod.sha256()
                    + ") modifies stack counts and creative limits, but this release has only verified Forge "
                    + VERIFIED_ALL_STACKS_INFINITE + ". Runic Skills suppresses conflicting count/capacity hooks, "
                    + "leaves stored counts untouched, and defers Pack Mule capacity";
            return unsupportedSingle(mod, "All Stacks Infinite", participants, detail,
                    "ext:allstacksinfinite:unverified");
        }
        boolean hashMatches = INSPECTED_ALL_STACKS_INFINITE_SHA256.equals(mod.sha256());
        String detail = "All Stacks Infinite " + mod.version() + " (sha256 " + mod.sha256()
                + (hashMatches ? ", matching the inspected artifact"
                        : ", differing from the inspected " + INSPECTED_ALL_STACKS_INFINITE_SHA256
                                + " — expected for a remapped development jar")
                + ") owns int32 NBT Count, InventoryPacketStackCodec on inventory packets (vanilla FriendlyByteBuf elsewhere), "
                + "the creative-slot constant, and menu/slot limits; Runic Skills delegates count, creative, and Pack Mule hooks to it";
        return new Decision(
                EXTERNAL_DELEGATED, LOADER, MC_VERSION,
                ALL_STACKS_INFINITE, "All Stacks Infinite",
                participants,
                new OperationOwners(
                        "allstacksinfinite (int32 Count)",
                        "allstacksinfinite (InventoryPacketStackCodec on inventory packets; vanilla FriendlyByteBuf)",
                        "allstacksinfinite (ServerGamePacketListenerImpl + creative packet)",
                        "deferred (allstacksinfinite)",
                        "allstacksinfinite",
                        "vanilla/allstacksinfinite (Runic skipped)"),
                false, true, false, false, false, false, false, false,
                Integer.MAX_VALUE, true, true, false,
                "ext:allstacksinfinite:forge1201:invcodec",
                "All Stacks Infinite " + mod.version() + " owns stack counts and inventory packet codecs",
                detail);
    }

    private static Decision evaluateUnknownGlobal(ArtifactMetadata mod, List<ArtifactMetadata> participants) {
        return unsupportedSingle(mod, mod.modId(), participants,
                mod.modId() + " " + mod.version() + " (sha256 " + mod.sha256()
                        + ") is an unverified global stack provider; Runic Skills suppresses conflicting hooks and defers Pack Mule capacity",
                "ext:" + mod.modId() + ":unverified");
    }

    private static Decision unsupportedSingle(ArtifactMetadata mod, String label, List<ArtifactMetadata> participants,
                                              String detail, String wireSignature) {
        return new Decision(
                UNSUPPORTED_OVERLAP, LOADER, MC_VERSION,
                mod.modId(), label,
                participants,
                new OperationOwners(
                        mod.modId() + " (unverified)",
                        mod.modId() + " (unverified)",
                        mod.modId() + " (unverified)",
                        "deferred (unverified " + mod.modId() + ")",
                        "vanilla/foreign (Runic skipped)",
                        "vanilla/foreign (Runic skipped)"),
                false, true, false, false, false, false, false, false,
                Integer.MAX_VALUE, false, true, false,
                wireSignature,
                "Unverified " + label + " " + mod.version(),
                detail);
    }

    private static String describeList(List<ArtifactMetadata> mods) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < mods.size(); i++) {
            if (i > 0) sb.append(", ");
            ArtifactMetadata m = mods.get(i);
            sb.append(displayName(m.modId())).append(' ').append(m.version())
                    .append(" (sha256 ").append(m.sha256()).append(')');
        }
        return sb.toString();
    }

    private static String displayName(String modId) {
        return switch (modId) {
            case BIGGER_STACKS -> "Bigger Stacks";
            case MEGA_STACKS -> "Mega Stacks";
            case NUMISMATIC_OVERHAUL -> "Numismatic Overhaul";
            case ALL_STACKS_INFINITE -> "All Stacks Infinite";
            default -> modId;
        };
    }

    private static List<ArtifactMetadata> collectFromLoadingModList() {
        LoadingModList list = LoadingModList.get();
        if (list == null) return null;
        List<ArtifactMetadata> found = new ArrayList<>();
        for (String modId : WATCHED_MOD_IDS) {
            ArtifactMetadata mod = inspectMod(list, modId);
            if (mod != null) found.add(mod);
        }
        return found;
    }

    private static ArtifactMetadata inspectMod(LoadingModList list, String modId) {
        ModFileInfo fileInfo = list.getModFileById(modId);
        if (fileInfo == null) return null;
        String version = "unknown";
        for (IModInfo mod : fileInfo.getMods()) {
            if (modId.equals(mod.getModId()) && mod.getVersion() != null) {
                version = mod.getVersion().toString();
            }
        }
        IModFile modFile = fileInfo.getFile();
        String sha256 = safeSha256(modFile);
        List<String> mixinConfigs = new ArrayList<>();
        Set<String> registeredMixins = new TreeSet<>();
        String primaryPackage = "";
        boolean readable = false;
        if (modFile != null) {
            try {
                Path manifestPath = modFile.findResource("META-INF", "MANIFEST.MF");
                if (manifestPath != null && Files.isRegularFile(manifestPath)) {
                    try (InputStream in = Files.newInputStream(manifestPath)) {
                        Manifest manifest = new Manifest(in);
                        Attributes attrs = manifest.getMainAttributes();
                        String configs = attrs.getValue("MixinConfigs");
                        if (configs != null && !configs.isBlank()) {
                            for (String entry : configs.split(",")) {
                                String trimmed = entry.trim();
                                if (!trimmed.isEmpty()) mixinConfigs.add(trimmed);
                            }
                        }
                    }
                    readable = true;
                }
                for (String cfg : mixinConfigs) {
                    Path cfgPath = modFile.findResource(cfg.split("/"));
                    if (cfgPath == null || !Files.isRegularFile(cfgPath)) continue;
                    try (InputStream in = Files.newInputStream(cfgPath);
                         InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                        JsonElement parsed = JsonParser.parseReader(reader);
                        if (!parsed.isJsonObject()) continue;
                        JsonObject obj = parsed.getAsJsonObject();
                        String pkg = obj.has("package") && obj.get("package").isJsonPrimitive()
                                ? obj.get("package").getAsString().trim() : "";
                        if (primaryPackage.isEmpty() && !pkg.isEmpty()) primaryPackage = pkg;
                        collectMixinEntries(obj, "mixins", pkg, registeredMixins);
                        collectMixinEntries(obj, "client", pkg, registeredMixins);
                        collectMixinEntries(obj, "server", pkg, registeredMixins);
                        readable = true;
                    }
                }
            } catch (IOException | RuntimeException e) {
                LOGGER.warn("Could not inspect mixin config resources for {} {}: {}", modId, version, e.toString());
            }
        }
        return new ArtifactMetadata(modId, version, sha256, primaryPackage, mixinConfigs, registeredMixins, readable);
    }

    private static void collectMixinEntries(JsonObject obj, String key, String pkg, Set<String> out) {
        if (!obj.has(key) || !obj.get(key).isJsonArray()) return;
        JsonArray arr = obj.getAsJsonArray(key);
        for (JsonElement el : arr) {
            if (!el.isJsonPrimitive()) continue;
            String name = el.getAsString().trim();
            if (name.isEmpty()) continue;
            out.add(pkg.isEmpty() ? name : pkg + "." + name);
        }
    }

    private static String safeSha256(IModFile modFile) {
        if (modFile == null) return "unavailable";
        try {
            Path path = modFile.getFilePath();
            if (path == null || !Files.isRegularFile(path)) return "unavailable";
            return Objects.requireNonNullElse(
                    com.otectus.runicskills.integration.common.IntegrationRuntime.sha256(path),
                    "unavailable");
        } catch (Throwable failure) {
            LOGGER.warn("Diagnostic SHA-256 unavailable for {}: {}", modFile.getFileName(), failure.toString());
            return "unavailable";
        }
    }
}

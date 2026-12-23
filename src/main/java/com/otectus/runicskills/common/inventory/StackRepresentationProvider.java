package com.otectus.runicskills.common.inventory;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import net.neoforged.neoforgespi.language.IModInfo;
import net.neoforged.neoforgespi.locating.IModFile;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Single startup decision for stack-count representation and Pack Mule capacity ownership on NeoForge 1.21.1.
 *
 * <p>Resolved once from {@link LoadingModList} before the first affected stack/menu/wrapper class
 * transforms — never requested for unrelated mixins — identically on both physical sides. Never reads
 * gameplay config, never calls {@code ModList.get()}, never initializes optional mod classes, never
 * matches filenames, and isolates SHA-256 diagnostic failures from ownership detection.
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

    public static final String LOADER = "neoforge";
    public static final String MC_VERSION = "1.21.1";

    static final String BIGGER_STACKS = "biggerstacks";
    static final String VERIFIED_BIGGER_STACKS = "1.21.1-1.0.2";
    static final String INSPECTED_BIGGER_STACKS_SHA256 =
            "6621256ad2d6ecac7510a497667a98ff81d9d52a5f55d4810f6b19c74563dfc5";

    static final String MEGA_STACKS = "megastacks";

    static final String NUMISMATIC_OVERHAUL = "numismaticoverhaul";
    static final String VERIFIED_NUMISMATIC_REFORGED_2_0_0 = "2.0.0";
    static final String VERIFIED_NUMISMATIC_REFORGED_2_0_1 = "2.0.1";
    static final String VERIFIED_NUMISMATIC_NEOFORGED_4_0_0 = "4.0.0";
    static final String INSPECTED_NUMISMATIC_2_0_0_SHA256 =
            "ef787efd8ae6f7b2d0e362ebe428caecf8d4b8ed5972fad99add4f86bd455e1e";
    static final String INSPECTED_NUMISMATIC_2_0_1_SHA256 =
            "8e1602a17edf721f983f2f888da19061d366d7b5b0d8f8553c929bde4053b9e2";
    static final String INSPECTED_NUMISMATIC_4_0_0_SHA256 =
            "f448e76f5bbf7b2760cb1a7320b737c2a334cf00ceb40b56a92d11f2bdf812a9";

    static final String ALL_STACKS_INFINITE = "allstacksinfinite";
    static final String VERIFIED_ALL_STACKS_INFINITE = "14.1.0.11";
    static final String INSPECTED_ALL_STACKS_INFINITE_SHA256 =
            "eabadf536a79216df210efeb15f6221350986ac2d30c22e70e5a9060945353a3";

    /** Bigstacks: bigstacks-2.0.0.jar declares internal version "1.0.0". Matched by metadata+structure or pinned hash. */
    static final String BIGSTACKS = "bigstacks";
    static final String VERIFIED_BIGSTACKS_INTERNAL_VERSION = "1.0.0";
    static final String INSPECTED_BIGSTACKS_SHA256 =
            "84e06f1db186a88ebeeaee092d214f34f25d69b3c10f38b8ee9ced14b5b4ae91";

    static final String STACKCRAFT = "stackcraft";
    static final String VERIFIED_STACKCRAFT = "1.21.1-0.6.0";
    static final String INSPECTED_STACKCRAFT_SHA256 =
            "31504faa11a2538dbcb6ea2dcd6f2ae3f8e74efdd98bfa3c514d93d448923527";
    static final int STACKCRAFT_MAX_COUNT = 1_073_741_823;

    static final String STACK_SIZE_TWEAKS = "stacksizetweaks";
    static final String VERIFIED_STACK_SIZE_TWEAKS = "0.3.4+1.21";
    static final String INSPECTED_STACK_SIZE_TWEAKS_SHA256 =
            "1a56c601d276f98ff1dff7881be1dc0c62bc7f08d0fd5d43762aa9a10ffdb90a";
    static final int STACK_SIZE_TWEAKS_MAX_COUNT = 1_000_000_000;

    /** Negative control: item-specific overrides only, no global item-count codec. */
    static final String UPSTACK = "upstack";
    static final String VERIFIED_UPSTACK = "1.0.1";
    static final String INSPECTED_UPSTACK_SHA256 =
            "45415dedbcfb977d0de8f72f90a2cc17dde5a6573966e4b6fd86326b7704a68b";

    static final List<String> WATCHED_MOD_IDS = List.of(
            ALL_STACKS_INFINITE, BIGGER_STACKS, BIGSTACKS, MEGA_STACKS,
            NUMISMATIC_OVERHAUL, STACKCRAFT, STACK_SIZE_TWEAKS, UPSTACK);

    private static final Pattern MIXIN_CONFIG_TOML = Pattern.compile("(?m)^\\s*config\\s*=\\s*[\"']([^\"']+)[\"']");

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
            return ownsCreativeDecode;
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

    /** Early configuration handshake signature validated before PLAY-state item packets are exchanged. */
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
                new OperationOwners("unresolved", "vanilla (VarInt)", "unresolved",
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
            if (isGlobalProviderOnNeoForge(mod)) {
                globalProviders.add(mod);
            } else {
                coexisting.add(mod);
            }
        }

        List<ArtifactMetadata> allParticipants = new ArrayList<>(globalProviders.size() + coexisting.size());
        allParticipants.addAll(globalProviders);
        allParticipants.addAll(coexisting);
        allParticipants.sort(Comparator.comparing(ArtifactMetadata::modId));

        if (globalProviders.isEmpty()) {
            if (coexisting.isEmpty()) {
                return runicDecision(List.of(), "no other stack-representation mod was found");
            }
            return runicWithCoexisting(coexisting);
        }

        if (globalProviders.size() > 1) {
            return multiProviderConflict(globalProviders, allParticipants);
        }

        return evaluateSingleGlobalProvider(globalProviders.get(0), allParticipants);
    }

    private static List<ArtifactMetadata> normalizeAndSort(Collection<ArtifactMetadata> rawArtifacts) {
        if (rawArtifacts == null || rawArtifacts.isEmpty()) return List.of();
        List<ArtifactMetadata> copy = new ArrayList<>();
        for (ArtifactMetadata item : rawArtifacts) {
            if (item != null && !item.modId().isEmpty()) copy.add(item);
        }
        copy.sort(Comparator.comparing(ArtifactMetadata::modId)
                .thenComparing(ArtifactMetadata::version)
                .thenComparing(ArtifactMetadata::sha256));
        List<ArtifactMetadata> cleaned = new ArrayList<>();
        Set<String> seenIds = new LinkedHashSet<>();
        for (ArtifactMetadata item : copy) {
            if (seenIds.add(item.modId())) cleaned.add(item);
        }
        return Collections.unmodifiableList(cleaned);
    }

    private static boolean isGlobalProviderOnNeoForge(ArtifactMetadata mod) {
        return switch (mod.modId()) {
            case BIGGER_STACKS, BIGSTACKS, MEGA_STACKS, ALL_STACKS_INFINITE, STACKCRAFT, STACK_SIZE_TWEAKS -> true;
            case NUMISMATIC_OVERHAUL -> hasConflictingGlobalCodecOrCreativeHook(mod);
            case UPSTACK -> hasConflictingGlobalCodecOrCreativeHook(mod);
            default -> false;
        };
    }

    private static boolean hasConflictingGlobalCodecOrCreativeHook(ArtifactMetadata mod) {
        if (!mod.metadataReadable()) {
            // Known NeoForge Numismatic (2.0.0, 2.0.1, 4.0.0) and Upstack (1.0.1) do not register
            // global count-codec or creative-slot hooks; an unknown build without readable metadata
            // must be treated cautiously.
            if (NUMISMATIC_OVERHAUL.equals(mod.modId())) {
                return !(VERIFIED_NUMISMATIC_REFORGED_2_0_0.equals(mod.version())
                        || VERIFIED_NUMISMATIC_REFORGED_2_0_1.equals(mod.version())
                        || VERIFIED_NUMISMATIC_NEOFORGED_4_0_0.equals(mod.version()));
            }
            if (UPSTACK.equals(mod.modId())) {
                return !VERIFIED_UPSTACK.equals(mod.version());
            }
            return true;
        }
        return mod.hasRegisteredMixinEndingWith(".ItemStackMixin")
                || mod.hasRegisteredMixinEndingWith(".ItemStackCodecMixin")
                || mod.hasRegisteredMixinEndingWith(".ExtraCodecsMixin")
                || mod.hasRegisteredMixinEndingWith(".DataComponentsMixin")
                || mod.hasRegisteredMixinEndingWith(".FriendlyByteBufMixin")
                || mod.hasRegisteredMixinEndingWith(".ServerGamePacketListenerImplMixin");
    }

    private static Decision runicDecision(List<ArtifactMetadata> participants, String detail) {
        return new Decision(
                RUNIC,
                LOADER, MC_VERSION,
                "runicskills", "Runic Skills",
                participants,
                new OperationOwners(
                        "runicskills (native <= 99 + runicskills:count sidecar)",
                        "vanilla (VarInt)",
                        "runicskills (MixCreativeSlotCodec + MixPackMulePacketListener)",
                        "runicskills (64/128/192/256)",
                        "runicskills (MixPackMuleMenu)",
                        "runicskills (narrowed MixInvWrapper)"),
                true, true, false, true, true, true, true, true,
                StackCapacityMath.MAX_SERIALIZED_COUNT, true, true, false,
                "runic:nf1211:v1",
                "Runic Skills owns stack sidecars and Pack Mule capacity",
                detail);
    }

    private static Decision runicWithCoexisting(List<ArtifactMetadata> coexisting) {
        List<String> notes = new ArrayList<>();
        boolean numismaticWrapperCoexist = false;
        for (ArtifactMetadata mod : coexisting) {
            if (NUMISMATIC_OVERHAUL.equals(mod.modId())) {
                boolean isNeoforged4 = VERIFIED_NUMISMATIC_NEOFORGED_4_0_0.equals(mod.version())
                        || "notsosig.numismaticoverhaul.mixin".equals(mod.mixinPackage())
                        || mod.hasRegisteredMixinEndingWith(".InvWrapperMixin");
                if (isNeoforged4) {
                    numismaticWrapperCoexist = true;
                    notes.add("Numismatic Overhaul: Neoforged " + mod.version()
                            + " (notsosig, InvWrapperMixin coexists with narrowed Runic MixInvWrapper; coins retain 99)");
                } else if (VERIFIED_NUMISMATIC_REFORGED_2_0_0.equals(mod.version())
                        || VERIFIED_NUMISMATIC_REFORGED_2_0_1.equals(mod.version())) {
                    notes.add("Numismatic Overhaul: Reforged Again " + mod.version()
                            + " (no global count/creative hooks registered; Pack Mule remains active for ordinary items, coins retain 99)");
                } else {
                    notes.add("Numismatic Overhaul " + mod.version()
                            + " (unverified build, no conflicting global count/creative hooks found in registered mixins; coins retain 99)");
                }
            } else if (UPSTACK.equals(mod.modId())) {
                notes.add("Upstack " + mod.version()
                        + " (per-item overrides only, no global count codec; Runic respects item-specific overrides)");
            } else {
                notes.add(displayName(mod.modId()) + " " + mod.version() + " (non-conflicting)");
            }
        }
        String detail = "Runic Skills retains stack sidecar and Pack Mule ownership alongside "
                + String.join("; ", notes);
        return new Decision(
                RUNIC,
                LOADER, MC_VERSION,
                "runicskills", "Runic Skills",
                coexisting,
                new OperationOwners(
                        "runicskills (native <= 99 + runicskills:count sidecar)",
                        "vanilla (VarInt)",
                        "runicskills (MixCreativeSlotCodec + MixPackMulePacketListener)",
                        "runicskills (64/128/192/256; Numismatic coins excluded)",
                        "runicskills (MixPackMuleMenu)",
                        numismaticWrapperCoexist
                                ? "runicskills (narrowed MixInvWrapper for eligible boosted player slots; native/numismaticoverhaul otherwise)"
                                : "runicskills (narrowed MixInvWrapper)"),
                true, true, false, true, true, true, true, true,
                StackCapacityMath.MAX_SERIALIZED_COUNT, true, true, false,
                "runic:nf1211:v1",
                "Runic Skills owns stack sidecars and Pack Mule capacity (coexisting cleanly)",
                detail);
    }

    private static Decision multiProviderConflict(List<ArtifactMetadata> globalProviders,
                                                  List<ArtifactMetadata> allParticipants) {
        String names = describeList(globalProviders);
        StringBuilder sig = new StringBuilder("ext:conflict");
        for (ArtifactMetadata mod : globalProviders) {
            sig.append(':').append(mod.modId());
        }
        String detail = "multiple global stack-representation mods are installed (" + names
                + "); Runic Skills cannot resolve collisions between third-party stack providers, "
                + "installs no count codec or Pack Mule capacity/creative-slot hook of its own, "
                + "preserves legacy runicskills:count sidecar reads without rewriting foreign counts, "
                + "and defers Pack Mule capacity";
        return new Decision(
                UNSUPPORTED_OVERLAP,
                LOADER, MC_VERSION,
                "conflict", "multiple stack mods",
                allParticipants,
                new OperationOwners(
                        "conflict (" + names + ")",
                        "vanilla (VarInt)",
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

    private static Decision evaluateSingleGlobalProvider(ArtifactMetadata mod, List<ArtifactMetadata> participants) {
        return switch (mod.modId()) {
            case BIGGER_STACKS -> evaluateBiggerStacks(mod, participants);
            case ALL_STACKS_INFINITE -> evaluateAllStacksInfinite(mod, participants);
            case BIGSTACKS -> evaluateBigstacks(mod, participants);
            case STACKCRAFT -> evaluateStackcraft(mod, participants);
            case STACK_SIZE_TWEAKS -> evaluateStackSizeTweaks(mod, participants);
            case MEGA_STACKS -> evaluateMegaStacks(mod, participants);
            default -> evaluateUnknownGlobal(mod, participants);
        };
    }

    private static Decision evaluateBiggerStacks(ArtifactMetadata mod, List<ArtifactMetadata> participants) {
        boolean versionMatches = VERIFIED_BIGGER_STACKS.equals(mod.version());
        boolean hashMatches = INSPECTED_BIGGER_STACKS_SHA256.equals(mod.sha256());
        if (!versionMatches) {
            String detail = "Bigger Stacks " + mod.version() + " (sha256 " + mod.sha256()
                    + ") owns item counts, but this release has only read the representation of "
                    + VERIFIED_BIGGER_STACKS + ". Runic Skills is installing no count codec of its own and is "
                    + "neither validating nor rewriting stored counts; existing data is left exactly as it is. "
                    + "Pack Mule capacity is deferred. Install Bigger Stacks " + VERIFIED_BIGGER_STACKS
                    + " for a supported combination";
            return unsupportedSingle(mod, "Bigger Stacks", participants, detail, "ext:biggerstacks:unverified");
        }
        String detail = "Bigger Stacks " + mod.version() + " owns item counts (sha256 " + mod.sha256()
                + (hashMatches ? ", matching the inspected artifact"
                        : ", differing from the inspected " + INSPECTED_BIGGER_STACKS_SHA256)
                + "); Runic Skills delegates count persistence, creative validation, and Pack Mule capacity to it";
        return delegatedSingle(mod, "Bigger Stacks", participants,
                "biggerstacks (ExtraCodecs intRange -> Integer.MAX_VALUE)",
                "biggerstacks (widened ItemStack.CODEC)",
                "biggerstacks", "biggerstacks",
                Integer.MAX_VALUE, "ext:biggerstacks:nf1211:v1", detail);
    }

    private static Decision evaluateAllStacksInfinite(ArtifactMetadata mod, List<ArtifactMetadata> participants) {
        boolean versionMatches = VERIFIED_ALL_STACKS_INFINITE.equals(mod.version());
        boolean hooksMatch = !mod.metadataReadable()
                || ("net.rexbeto.allstacksinfinite.mixin".equals(mod.mixinPackage())
                        && mod.hasRegisteredMixinEndingWith(".ItemStackCodecMixin")
                        && mod.hasRegisteredMixinEndingWith(".ServerGamePacketListenerImplMixin"));
        if (!versionMatches || !hooksMatch) {
            String detail = "All Stacks Infinite " + mod.version() + " (sha256 " + mod.sha256()
                    + ") widens item codecs and creative limits, but this release has only verified NeoForge "
                    + VERIFIED_ALL_STACKS_INFINITE + ". Runic Skills suppresses conflicting validation/capacity hooks "
                    + "and defers Pack Mule capacity";
            return unsupportedSingle(mod, "All Stacks Infinite", participants, detail, "ext:allstacksinfinite:unverified");
        }
        boolean hashMatches = INSPECTED_ALL_STACKS_INFINITE_SHA256.equals(mod.sha256());
        String detail = "All Stacks Infinite " + mod.version() + " (sha256 " + mod.sha256()
                + (hashMatches ? ", matching the inspected artifact"
                        : ", differing from the inspected " + INSPECTED_ALL_STACKS_INFINITE_SHA256)
                + ") widens ItemStack.CODEC and redirects creative ItemStack.getMaxStackSize(); "
                + "Runic Skills delegates count persistence, creative validation/placement, and Pack Mule capacity to it";
        return delegatedSingle(mod, "All Stacks Infinite", participants,
                "allstacksinfinite (ItemStackCodecMixin -> Integer.MAX_VALUE)",
                "allstacksinfinite (ItemStackCodecMixin + ServerGamePacketListenerImplMixin)",
                "allstacksinfinite", "vanilla/allstacksinfinite (Runic skipped)",
                Integer.MAX_VALUE, "ext:allstacksinfinite:nf1211:v1", detail);
    }

    private static Decision evaluateBigstacks(ArtifactMetadata mod, List<ArtifactMetadata> participants) {
        boolean versionMatches = VERIFIED_BIGSTACKS_INTERNAL_VERSION.equals(mod.version());
        boolean hashMatches = INSPECTED_BIGSTACKS_SHA256.equals(mod.sha256());
        boolean structureMatches = mod.metadataReadable()
                && "com.bigstacks.mixin".equals(mod.mixinPackage())
                && mod.hasRegisteredMixinEndingWith(".ExtraCodecsMixin")
                && mod.hasRegisteredMixinEndingWith(".ItemStackMixin")
                && mod.hasRegisteredMixinEndingWith(".SlotMixin")
                && mod.hasRegisteredMixinEndingWith(".ContainerMixin");
        // Bigstacks 2.0.0 declares internal version 1.0.0; require version match PLUS either pinned
        // hash or verified registered mixin structure so unrelated artifacts declaring 1.0.0 cannot spoof it.
        if (!versionMatches || (!hashMatches && !structureMatches)) {
            String detail = "Bigstacks " + mod.version() + " (sha256 " + mod.sha256()
                    + ") did not match the inspected bigstacks-2.0.0.jar artifact (internal version 1.0.0, "
                    + "package com.bigstacks.mixin, hash " + INSPECTED_BIGSTACKS_SHA256
                    + "); Runic Skills suppresses conflicting count/capacity hooks and defers Pack Mule capacity";
            return unsupportedSingle(mod, "Bigstacks", participants, detail, "ext:bigstacks:unverified");
        }
        String detail = "Bigstacks (file 2.0.0, declared version " + mod.version() + ", sha256 " + mod.sha256()
                + (hashMatches ? ", matching the inspected artifact" : ", verified by registered com.bigstacks.mixin structure")
                + ") intercepts ExtraCodecs.intRange(1,99), item and slot limits; "
                + "Runic Skills delegates count persistence and Pack Mule capacity to it without rewriting native saves as 99";
        return delegatedSingle(mod, "Bigstacks", participants,
                "bigstacks (ExtraCodecsMixin -> Integer.MAX_VALUE)",
                "bigstacks (widened ExtraCodecs + ItemStackMixin)",
                "bigstacks", "vanilla/bigstacks (Runic skipped)",
                Integer.MAX_VALUE, "ext:bigstacks:nf1211:v1", detail);
    }

    private static Decision evaluateStackcraft(ArtifactMetadata mod, List<ArtifactMetadata> participants) {
        boolean versionMatches = VERIFIED_STACKCRAFT.equals(mod.version());
        boolean hooksMatch = !mod.metadataReadable()
                || ("com.iactu.stackcraft.mixin".equals(mod.mixinPackage())
                        && mod.hasRegisteredMixinEndingWith(".ItemStackMixin")
                        && mod.hasRegisteredMixinEndingWith(".DataComponentsMixin"));
        if (!versionMatches || !hooksMatch) {
            String detail = "Stackcraft " + mod.version() + " (sha256 " + mod.sha256()
                    + ") widens item count/component ranges, but this release has only verified "
                    + VERIFIED_STACKCRAFT + "; Runic Skills suppresses conflicting hooks and defers Pack Mule capacity";
            return unsupportedSingle(mod, "Stackcraft", participants, detail, "ext:stackcraft:unverified");
        }
        boolean hashMatches = INSPECTED_STACKCRAFT_SHA256.equals(mod.sha256());
        String detail = "Stackcraft " + mod.version() + " (sha256 " + mod.sha256()
                + (hashMatches ? ", matching the inspected artifact"
                        : ", differing from the inspected " + INSPECTED_STACKCRAFT_SHA256)
                + ") widens item count and max_stack_size codecs to " + STACKCRAFT_MAX_COUNT
                + "; Runic Skills delegates count persistence and Pack Mule capacity to it";
        return delegatedSingle(mod, "Stackcraft", participants,
                "stackcraft (ItemStackMixin + DataComponentsMixin -> " + STACKCRAFT_MAX_COUNT + ")",
                "stackcraft (widened ItemStack.CODEC -> " + STACKCRAFT_MAX_COUNT + ")",
                "stackcraft", "stackcraft (ItemStackHandlerMixin/ComponentItemHandlerMixin)",
                STACKCRAFT_MAX_COUNT, "ext:stackcraft:nf1211:v1", detail);
    }

    private static Decision evaluateStackSizeTweaks(ArtifactMetadata mod, List<ArtifactMetadata> participants) {
        boolean versionMatches = VERIFIED_STACK_SIZE_TWEAKS.equals(mod.version());
        boolean hooksMatch = !mod.metadataReadable()
                || ("me.timbas.stacksizetweaks.mixin".equals(mod.mixinPackage())
                        || (mod.hasRegisteredMixinEndingWith(".ItemStackMixin")
                                && mod.hasRegisteredMixinEndingWith(".DataComponentsMixin")));
        if (!versionMatches || !hooksMatch) {
            String detail = "Stack Size Tweaks " + mod.version() + " (sha256 " + mod.sha256()
                    + ") widens item count/component ranges, but this release has only verified "
                    + VERIFIED_STACK_SIZE_TWEAKS + "; Runic Skills suppresses conflicting hooks and defers Pack Mule capacity";
            return unsupportedSingle(mod, "Stack Size Tweaks", participants, detail, "ext:stacksizetweaks:unverified");
        }
        boolean hashMatches = INSPECTED_STACK_SIZE_TWEAKS_SHA256.equals(mod.sha256());
        String detail = "Stack Size Tweaks " + mod.version() + " (sha256 " + mod.sha256()
                + (hashMatches ? ", matching the inspected artifact"
                        : ", differing from the inspected " + INSPECTED_STACK_SIZE_TWEAKS_SHA256)
                + ") widens item count and max_stack_size codecs to " + STACK_SIZE_TWEAKS_MAX_COUNT
                + "; Runic Skills delegates count persistence and Pack Mule capacity to it";
        return delegatedSingle(mod, "Stack Size Tweaks", participants,
                "stacksizetweaks (ItemStackMixin + DataComponentsMixin -> " + STACK_SIZE_TWEAKS_MAX_COUNT + ")",
                "stacksizetweaks (widened ItemStack.CODEC -> " + STACK_SIZE_TWEAKS_MAX_COUNT + ")",
                "stacksizetweaks", "stacksizetweaks (ComponentItemHandlerMixin/ItemStackHandlerMixin)",
                STACK_SIZE_TWEAKS_MAX_COUNT, "ext:stacksizetweaks:nf1211:v1", detail);
    }

    private static Decision evaluateMegaStacks(ArtifactMetadata mod, List<ArtifactMetadata> participants) {
        String detail = "Mega Stacks " + mod.version() + " (sha256 " + mod.sha256()
                + ") modifies stack counts and stack limits, and no Mega Stacks build has "
                + "been verified for NeoForge 1.21.1. Runic Skills is installing no count "
                + "codec or Pack Mule capacity/creative-slot hook of its own, leaves stored "
                + "counts untouched, and defers Pack Mule capacity";
        return unsupportedSingle(mod, "Mega Stacks", participants, detail, "ext:megastacks:unverified");
    }

    private static Decision evaluateUnknownGlobal(ArtifactMetadata mod, List<ArtifactMetadata> participants) {
        String detail = displayName(mod.modId()) + " " + mod.version() + " (sha256 " + mod.sha256()
                + ") registers conflicting global stack hooks not verified for this release; "
                + "Runic Skills suppresses conflicting count/capacity hooks and defers Pack Mule capacity";
        return unsupportedSingle(mod, displayName(mod.modId()), participants, detail,
                "ext:" + mod.modId() + ":unverified");
    }

    private static Decision delegatedSingle(ArtifactMetadata mod, String label, List<ArtifactMetadata> participants,
                                            String saveOwner, String creativeOwner, String menuOwner,
                                            String wrapperOwner, int maxCount, String wireSignature, String detail) {
        return new Decision(
                EXTERNAL_DELEGATED, LOADER, MC_VERSION,
                mod.modId(), label,
                participants,
                new OperationOwners(
                        saveOwner,
                        "vanilla (VarInt)",
                        creativeOwner,
                        "deferred (" + mod.modId() + ")",
                        menuOwner,
                        wrapperOwner),
                false, true, false, false, false, false, false, false,
                maxCount, true, true, false,
                wireSignature,
                label + " " + mod.version() + " owns stack representation",
                detail);
    }

    private static Decision unsupportedSingle(ArtifactMetadata mod, String label, List<ArtifactMetadata> participants,
                                              String detail, String wireSignature) {
        return new Decision(
                UNSUPPORTED_OVERLAP, LOADER, MC_VERSION,
                mod.modId(), label,
                participants,
                new OperationOwners(
                        mod.modId() + " (unverified)",
                        "vanilla (VarInt)",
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
            case BIGSTACKS -> "Bigstacks";
            case MEGA_STACKS -> "Mega Stacks";
            case NUMISMATIC_OVERHAUL -> "Numismatic Overhaul";
            case ALL_STACKS_INFINITE -> "All Stacks Infinite";
            case STACKCRAFT -> "Stackcraft";
            case STACK_SIZE_TWEAKS -> "Stack Size Tweaks";
            case UPSTACK -> "Upstack";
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
        Set<String> mixinConfigs = new TreeSet<>();
        Set<String> registeredMixins = new TreeSet<>();
        String primaryPackage = "";
        boolean readable = false;
        if (modFile != null) {
            try {
                Path tomlPath = modFile.findResource("META-INF", "neoforge.mods.toml");
                if (tomlPath != null && Files.isRegularFile(tomlPath)) {
                    String toml = Files.readString(tomlPath, StandardCharsets.UTF_8);
                    Matcher matcher = MIXIN_CONFIG_TOML.matcher(toml);
                    while (matcher.find()) {
                        String cfg = matcher.group(1).trim();
                        if (!cfg.isEmpty()) mixinConfigs.add(cfg);
                    }
                    readable = true;
                }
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
        return new ArtifactMetadata(modId, version, sha256, primaryPackage,
                List.copyOf(mixinConfigs), registeredMixins, readable);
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

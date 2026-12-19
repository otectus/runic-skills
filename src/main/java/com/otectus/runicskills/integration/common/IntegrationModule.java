package com.otectus.runicskills.integration.common;

import java.util.Arrays;
import java.util.Optional;

/**
 * Exact research profiles, not a claim that every native capability is supported.
 *
 * <p>Each profile is one NeoForge 1.21.1 file, identified by its declared version and SHA-256; any
 * other build reports {@code UNVERIFIED_VERSION} or {@code UNVERIFIED_ARTIFACT} instead of guessing.
 * The files are the ones pinned in {@code gradle/dependencies.gradle} and described in
 * {@code compat/neoforge-1.21.1.json}. {@link #TOM} stays as an identity only: that integration is
 * omitted from this edition ({@code OmittedIntegrations.TOM}) and always reports {@code EXCLUDED}.
 */
public enum IntegrationModule {
    SIMPLY_SWORDS("simply_swords", "simplyswords", "ss_1702_neoforge1211", "1.70.2-1.21.1",
            "5e75bd66ea489079d60c9c1ed98762550fbc0bee88cd7af399f17bbeb56608c3"),
    SIMPLY_MORE("simply_more", "simplymore", "sm_123_ss1702_neoforge1211", "1.2.3",
            "c6456bcfa47e00cbbc6bf95403062d61e150f6b36d7c89a496087b7ab45834d4"),
    TOM("tom", "traveloptics", "tom_630_forge1201", "6.3.0-1.20.1",
            "878a0fb5a2057de530698fd63091b9fa1c23af0139054af108e9d566840a0fa9"),
    TIDE("tide", "tide", "tide2_211_neoforge1211", "2.1.1",
            "f7c4592c593901cf14de8fc24e9252fd1a959e6559964ce128bc8e2c8660c8ca");

    public final String id, modId, profile, version, sha256;
    IntegrationModule(String id, String modId, String profile, String version, String sha256) {
        this.id = id;
        this.modId = modId;
        this.profile = profile;
        this.version = version;
        this.sha256 = sha256;
    }
    public static Optional<IntegrationModule> fromId(String id) {
        return Arrays.stream(values()).filter(module -> module.id.equals(id)).findFirst();
    }
    public static Optional<IntegrationModule> owner(String namespace) {
        return Arrays.stream(values()).filter(module -> module.modId.equals(namespace)).findFirst();
    }
}

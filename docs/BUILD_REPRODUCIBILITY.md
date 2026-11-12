# Build inputs, reproducibility, and the Gradle 9 baseline

Reference for the release-engineering half of the 2.0.0 work (audit findings RS10-001 and
RS10-023). If you are just trying to build the mod, [`README.md`](../README.md#building) is
enough — a fresh clone builds with no manual setup.

## A fresh clone must build

1.9.0 could not be built by anyone but its author. `build.gradle` compiled against
`sfiomn.legendarytabs:legendarytabs:1.20.1-2.0`, resolved from `flatDir('libs')`, but that jar is
excluded by `.gitignore` and is not tracked — while `.gitignore` still carried an exception for the
*previous* `1.1.3.1` jar, which the 2.0 API can no longer compile against. CI was green throughout,
because it restored a warm Gradle cache and never had to resolve the missing artifact from a clean
state.

Two things prevent a repeat:

- **No third-party jar is needed to compile.** Legendary Tabs is compiled against
  [`src/legendarytabsApi/java`](../src/legendarytabsApi/java) — a hand-written signature mirror of
  the 2.0 API, built by the `legendarytabsApi` source set and placed on the compile classpath only.
  CustomNPCs is compiled the same way via [`src/customnpcsApi/java`](../src/customnpcsApi/java).
  L2Tabs still uses the tracked stub jar `libs/l2tabs-0.3.3.jar`.
- **`fresh-clone-build` is the release gate.** It builds with no cache action, a `GRADLE_USER_HOME`
  inside the workspace, and an explicit check that the checkout contains no untracked file and no
  untracked jar in `libs/`. The cached `build` job stays for speed, but it is not evidence.

If you ever need to add a jar to `libs/` again, add the `.gitignore` exception **and** confirm
`fresh-clone-build` passes. That job failing is the only reliable signal.

### Keeping the stub honest

Each stub mirrors a specific upstream version and is deliberately minimal: it declares only the
members Runic Skills calls, so calling anything else is a compile error rather than a runtime
`NoSuchMethodError` against a real install.

**Legendary Tabs:** When the API changes, update the stub and the corresponding `versionRange`
in `mods.toml` in the same change. Signatures were taken from `javap` on the 2.0 release.

**CustomNPCs:** Compatibility is guarded only by the runtime reflective probe in
`CustomNpcsIntegration.registerClientTabs()`, which logs a warning and falls back to the
built-in tab strip on mismatch. The stub header records the CustomNPCs jar it was verified
against (currently `CustomNPCs-1.20.1-GBPort-Unofficial-1.20.1.20260711.jar`).

### The Immersive series (2.3.0)

The five sibling mods have no Maven coordinate. `tools/sync_immersive_libs.py` copies their built jars
(`../Immersive<X>/build/libs/immersive-<x>-<version>.jar`, versions from `immersive_*_version` in
`gradle.properties`) into `libs/`, where the `local.mods` Ivy pattern repository gives each file a coordinate
`fg.deobf` can remap. Those jars are gitignored: a fresh clone builds without them, and build.gradle then
excludes exactly `integration/immersive/<mod>/**` and `gametest/immersive/<mod>/**` for each missing one and
warns, naming the script. `-PrequireImmersive=true` turns the warning into a failure, which is the release
gate; `-PimmersiveProfile=true` (with `-PimmersiveMods=…` for a subset) puts the jars and the Apotheosis stack
on the runtime classpath for the dev client and the GameTest server.

## Reproducible jars

Two clean builds of one commit must produce identical bytes.

- `Implementation-Timestamp` comes from `SOURCE_DATE_EPOCH` (release CI sets it from the commit
  date), falling back to the Unix epoch. It was `new Date()`, which guaranteed every build differed.
- `jar` sets `preserveFileTimestamps = false` and `reproducibleFileOrder = true`.
- The Gradle wrapper distribution is pinned by `distributionSha256Sum`.
- Every GitHub Action is pinned to a full commit SHA, with Dependabot proposing bumps
  ([`.github/dependabot.yml`](../.github/dependabot.yml)). A moved tag can otherwise change what CI
  runs with no commit in this repository.

The `reproducible-build` job builds the same commit in two independent containers and fails if the
distributable hashes differ. It runs on `v*` tags and on manual dispatch, not on every push — it is
two full cold builds.

## Stable compilation and optional runtime profiles

Tinkers and Mantle compile against the stable API through immutable official Modrinth versions
`tinkers-construct:kJ9LD194` (3.11.2.166) and `mantle:E5Nuh0oh` (1.11.97). Their SHA-512 hashes
match the original SlimeKnights stable jars exactly. Runtime profiles retain the SlimeKnights
coordinates in `gradle.properties`. Distinct module identities prevent ForgeGradle's shared
`__obfuscated` configuration from evicting the stable compiler input when beta runtime is selected.
Update and verify both identities together when deliberately raising the minimum supported API.

Main Java compilation disables javac's incremental mode and declares the annotation processor's
aggregate refmap as a required task output. An ABI-identical classpath change must not clean the
temporary refmap and then skip all annotation processing. Gradle still skips the whole compile
task when its inputs and required outputs are unchanged; changed inputs regenerate the complete
refmap before the strict remapping and shipped-jar checks run.

## MixinExtras is a bundled dependency, not a Forge-supplied one

Forge 1.20.1 47.x does not provide MixinExtras — confirmed absent from the launcher libraries and
from the forge/fmlcore/fmlearlydisplay jars of the 47.4.22 runtime in a live pack — yet ten
mixins depend on its injector annotations
(`MixItemStack`, `MixGrindstoneMenu`, `MixPlayerAction`, `MixAbstractContainerMenu`, `MixTinkerStationBlockEntity`, `MixExperienceOrb`, `MixModifiableBowItem`,
`MixModifiableCrossbowItem`, `MixThrowingModule`, `MixToolHarvestLogic`). `mixinextras-forge` is
declared as a `jarJar` dependency for exactly this reason: the `jar` task produces a slim, un-bundled
artifact (`runicskills-<version>-slim.jar`), and the `jarJar` task produces the distributable
(`runicskills-<version>.jar`), which carries `mixinextras-forge` under `META-INF/jarjar/`. The two
tasks' `archiveClassifier`s are set so the unclassified name is the bundle a player is meant to
install.

`verifyShippedRefmap` (wired into `build`) enforces the artifact's contents directly: it opens the
`jarJar` output and fails if `META-INF/jarjar/mixinextras-forge-*.jar` is missing, if the shipped
`runicskills.refmap.json` disagrees with the one the annotation processor produced, if any Tinkers'
mixin's refmap entry lacks an SRG name (`m_*`/`f_*`), or if README does not name the exact jar file
it just inspected.

## Mappings

`gradle.properties` declares `mapping_channel` / `mapping_version` and `build.gradle` reads them.
Until 2.0.0 those properties said `official` / `1.20.1` while `build.gradle` hardcoded Parchment
`2023.09.03-1.20.1`, so the declared settings were dead and actively misleading. They now say what
the build actually uses.

## Gradle 9 deprecation baseline

Recorded from `./gradlew --no-daemon clean build --warning-mode all` at the 2.0.0 branch point,
Gradle 8.10:

| Deprecation | Source | Owned by us? |
|---|---|---|
| `org.gradle.util.VersionNumber` (×2) | ForgeGradle, via `build.gradle:25` plugin application | No |
| `ResolvedConfiguration.getFirstLevelModuleDependencies(Spec)` | ForgeGradle, during `compileJava` | No |

**Zero deprecations originate in this project's own build scripts.** All three come from
ForgeGradle 6.0.24 / MixinGradle 0.7.38. The Gradle 9 upgrade is therefore gated on those plugins,
not on work here; re-record this table before attempting the bump, and treat any new row attributed
to `build.gradle` as something to fix first.

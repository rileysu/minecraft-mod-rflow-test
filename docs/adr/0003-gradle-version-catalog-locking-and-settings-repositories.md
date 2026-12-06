# Use Gradle version catalog locking and settings repositories

RTech uses `gradle/libs.versions.toml`, settings-level repository management in `settings.gradle.kts`, `RepositoriesMode.FAIL_ON_PROJECT_REPOS`, `net.neoforged.moddev.repositories`, `mavenCentral()`, ModDevGradle NeoForged/Mojang repositories, no `mavenLocal()`, no second JVM package manager, and no extra content filtering or `exclusiveContent`. Dependency locking uses `dependencyLocking { lockAllConfigurations() }`, `LockMode.STRICT`, `./gradlew dependencies --write-locks`, committed `gradle.lockfile`, no dynamic versions, no `-SNAPSHOT`, no `mavenLocal`, and no `buildscript-gradle.lockfile`. Version catalogs declare requested versions; `gradle.lockfile` records generated resolved lock state. Netty's platform-specific native transports (`io.netty:netty-transport-native-epoll` on Linux, `io.netty:netty-transport-native-kqueue` on macOS) are listed in `ignoredDependencies`, since locking one OS's module would make the committed lockfile single-platform and fail CI on the other. `gradle/verification-metadata.xml` is optional hardening, not chosen. Current ModDevGradle repository behavior is re-checked on upgrades.

## Considered Options

- Inline versions only: rejected; no type-safe central catalog.
- BOM-only: rejected; a BOM does not replace `gradle/libs.versions.toml`.
- Optional BOM/platform or `enforcedPlatform`: not selected for foundation; avoid accidental alignment overrides.
- No locking or no `gradle.lockfile`: rejected; reproducible resolved versions require locking.
- `LockMode.LENIENT` or `LockMode.DEFAULT`: not selected; `STRICT` is chosen.
- `mavenLocal()`, project repositories, `PREFER_PROJECT`, `PREFER_SETTINGS`, extra filtering, `exclusiveContent`, `buildscript-gradle.lockfile`, artifact verification: not selected.
- Hand-editing `gradle.lockfile`: rejected; generated output is regenerated, not manually edited.

## Consequences

- Exact versions are not fixed here; ticket #7 and `gradle/libs.versions.toml` hold version values.
- `gradle.lockfile` is generated committed output, not hand-authored architecture; concrete contents are implementation detail.
- No code scaffolding is implied by this ADR.

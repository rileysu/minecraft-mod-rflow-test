# Use Gradle ModDevGradle Kotlin DSL single-module layout

RTech uses Gradle with NeoForge ModDevGradle `net.neoforged.moddev` plus Kotlin JVM `org.jetbrains.kotlin.jvm`, one Gradle project, Kotlin DSL `settings.gradle.kts` and `build.gradle.kts`, `plugins {}`, and no convention plugins. There is no `net.neoforged.moddev.kotlin`; no `kotlin-dsl` for app build logic; no `buildSrc` or `build-logic`; no `allprojects` or `subprojects`; Kotlin provider is KotlinForForge `kotlinforforge`; see ADR-0006. This keeps Minecraft artifact wiring and NeoForge runs from ModDevGradle while using Kotlin for mod source and build scripts.

## Considered Options

- Build without ModDevGradle: rejected; it loses ModDevGradle's Minecraft artifact pipeline, NeoForge dependency wiring, runs, and checks.
- NeoGradle: supported elsewhere, but not selected; ModDevGradle is the chosen NeoForge Gradle plugin.
- `net.neoforged.moddev.kotlin`: rejected; it does not exist.
- Formerly KotlinForForge rejected as not required; reversed by ticket #7, which selects KotlinForForge 6.5.0 `kotlinforforge` (ADR-0006).
- Kotlin convention plugins in `buildSrc` or `build-logic`: rejected for current single-module simplicity; `K+C` is not chosen over `K`.
- Multi-module or `allprojects`/`subprojects`: rejected for foundation simplicity.
- Groovy DSL or hybrid DSL: rejected; pure Kotlin DSL is chosen.
- Kotlin `object` `@Mod` under stock `javafml`: rejected there, because stock `javafml` has no Kotlin handling; superseded on the Kotlin provider by ADR-0006, where KotlinForForge `kotlinforforge` instantiates a Kotlin `object` `@Mod`. Kotlin `class` stays the choice for plain Kotlin under `javafml`.

## Consequences

- Kotlin source and Kotlin DSL use one language; `kotlin-stdlib` 2.4.21 is supplied by Kotlin Gradle plugin + KotlinForForge and must be on runtime classpath; no manual `kotlin-stdlib` pin.
- Exact versions are selected in ticket #7 (ADR-0006); they are to be pinned in `gradle/libs.versions.toml` at scaffolding.
- No code scaffolding is implied by this ADR.

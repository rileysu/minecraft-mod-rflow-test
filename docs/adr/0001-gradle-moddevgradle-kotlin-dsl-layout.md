# Use Gradle ModDevGradle Kotlin DSL single-module layout

RTech uses Gradle with NeoForge ModDevGradle `net.neoforged.moddev` plus Kotlin JVM `org.jetbrains.kotlin.jvm`, one Gradle project, Kotlin DSL `settings.gradle.kts` and `build.gradle.kts`, `plugins {}`, and no convention plugins. There is no `net.neoforged.moddev.kotlin`; no `kotlin-dsl` for app build logic; no `buildSrc` or `build-logic`; no `allprojects` or `subprojects`; no Kotlin-on-NeoForge framework such as KotlinForForge is required; NeoForge `javafml` with a Kotlin `class` `@Mod` entrypoint is used. This keeps Minecraft artifact wiring and NeoForge runs from ModDevGradle while using Kotlin for mod source and build scripts.

## Considered Options

- Build without ModDevGradle: rejected; it loses ModDevGradle's Minecraft artifact pipeline, NeoForge dependency wiring, runs, and checks.
- NeoGradle: supported elsewhere, but not selected; ModDevGradle is the chosen NeoForge Gradle plugin.
- `net.neoforged.moddev.kotlin`: rejected; it does not exist.
- KotlinForForge: rejected as not required; optional third-party `kotlinforforge` is not the foundation.
- Kotlin convention plugins in `buildSrc` or `build-logic`: rejected for current single-module simplicity; `K+C` is not chosen over `K`.
- Multi-module or `allprojects`/`subprojects`: rejected for foundation simplicity.
- Groovy DSL or hybrid DSL: rejected; pure Kotlin DSL is chosen.
- Kotlin `object` `@Mod` under stock `javafml`: rejected; Kotlin `class` is used.

## Consequences

- Kotlin source and Kotlin DSL use one language; `kotlin-stdlib` is supplied by Kotlin Gradle plugin and must be on runtime classpath.
- Exact versions are not fixed here; they are selected in ticket #7 and pinned in `gradle/libs.versions.toml`.
- No code scaffolding is implied by this ADR.

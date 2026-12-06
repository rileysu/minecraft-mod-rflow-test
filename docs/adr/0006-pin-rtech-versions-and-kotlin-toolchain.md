# Pin RTech versions and Kotlin toolchain

RTech pins, for Minecraft 26.3, newest-stable verified mutually compatible versions rather than floating to snapshots or to unchecked latest. Chosen (ticket #7, verified 2026-12-06 against primary sources): Minecraft **26.3**; NeoForge **`net.neoforged:neoforge:26.3.0.119`**; **Kotlin 2.4.21** + `org.jetbrains.kotlin.jvm` **2.4.21** + `kotlin-stdlib` **2.4.21**; **KotlinForForge 6.5.0** `thedarkcolour:kotlinforforge-neoforge`; **ModDevGradle `net.neoforged.moddev` 2.0.149**; committed **Gradle 9.9.3** `bin` wrapper + `distributionSha256Sum=4f2135b741f272acc88c168a52202a0a63fceee0cd61ee753da79694cd2b1e4b` + `networkTimeout=10000` + `validateDistributionUrl=true` + `org.gradle.toolchains.foojay-resolver-convention` **1.0.0**; **JDK 25** to run Gradle and tests; Kotlin DSL `settings.gradle.kts` + `build.gradle.kts`; `modLoader="kotlinforforge"`; `loaderVersion="[6.0,)"`; `minecraft_version=26.3`, `minecraft_version_range=[26.3]`, `neo_version=26.3.0.119`, `neoforge` `versionRange="[26.3.0.119,)"`, `minecraft` `[26.3]`; Java `JavaLanguageVersion.of(25)`, `java.toolchain.languageVersion=25`, Kotlin `kotlin { jvmToolchain(25) }`, `jvmTarget=JvmTarget.JVM_25`, `kotlin.jvm.target.validation.mode=error`, `org.gradle.jvm.version=25`, `org.gradle.configuration-cache=true`, `org.gradle.caching=true`; Kotlin `languageVersion`/`apiVersion` left at compiler default; "Kotlin DSL version" = Gradle-embedded Kotlin **2.4.21** language **2.2** on Gradle 9.9.3, pinned by the Gradle distribution; `kotlin-stdlib` supplied by Kotlin Gradle plugin + KotlinForForge, no manual pin, no `kotlin.stdlib.default.dependency=false`. Rejected with reasons: plain Kotlin + `modLoader="javafml"`; official NeoForge Kotlin provider (none); `net.neoforged.moddev.kotlin` (does not exist); NeoGradle; pnpm/Node; second JVM package manager; `mavenLocal`; snapshot/RC/beta; older Minecraft; Kotlin 2.5.0 over KotlinForForge-compatible 2.4.21; Gradle 9.2.1 over newest stable when integrity-pinned 9.9.3 is available.

## Considered Options

- Kotlin 2.5.0 current stable + `org.jetbrains.kotlin.jvm` 2.5.0: rejected; KotlinForForge 6.5.0 ships Kotlin 2.4.21 runtime, Gradle 9.9.3 embeds Kotlin DSL Kotlin 2.4.21, KGP 2.5.0 is tested only to Gradle 9.8.1; Kotlin 2.4.21 is current stable on its line and mutually compatible.
- Gradle 9.2.1 official MDK-26.3 pin: rejected; Gradle 9.9.3 is current stable, `net.neoforged.moddev` 2.0.149 has minimum Gradle 8.8 no maximum; wrapper stays integrity-pinned. 
- Separately pin Kotlin DSL Kotlin: rejected; Kotlin DSL version follows the Gradle distribution, no independent pin.
- Kotlin 2.5.0 `kotlin-stdlib` + KotlinForForge 2.4.21 runtime: rejected; avoids runtime/stdlib mismatch.
- Plain Kotlin `modLoader="javafml"` / no Kotlin-on-NeoForge framework: rejected; ticket #7 rejects plain Kotlin + `javafml`; supersedes ticket #6 ADR-0001 KotlinForForge/`javafml` lines.
- Official NeoForge Kotlin provider / `net.neoforged.moddev.kotlin`: rejected; no such NeoForge provider or ModDevGradle plugin exists.
- NeoGradle `net.neoforged.gradle.userdev`: rejected per ticket #6; `net.neoforged.moddev` chosen.
- Kotlin `languageVersion`/`apiVersion` separate pin: not chosen; compiler default.
- JDK 17 / 21: rejected; Minecraft 26.3 + NeoForge require Java 25; Kotlin/JDK 25 supported.
- JDK 27: rejected; JDK 27 is not an LTS release (Oracle's LTS line is 8, 11, 17, 21 and 25, with 29 next), Kotlin 2.4.21 tops out at `jvmTarget` `JVM_26` so it cannot emit Java 27 bytecode, `jvmToolchain(27)` fails `kotlin.jvm.target.validation.mode=error` against Java 27, and nothing in Minecraft 26.3, NeoForge 26.3.0.119, Gradle 9.9.3 or KotlinForForge 6.5.0 targets it. Gradle 9.9.3 running on JDK 27 is not a reason, since running Gradle on a JDK is not the same as the project targeting it.
- `kotlin.stdlib.default.dependency=false`: rejected per ticket #6; KotlinForForge sets it internally, not for RTech.
- `kotlin-stdlib` manual pin: rejected per ticket #6.
- `kotlin-dsl` for app build logic, `kotlin("multiplatform")`, `mavenLocal`, pnpm/Node: rejected per ticket #6.
- Snapshot / RC / beta / older Minecraft: rejected; newest stable verified.
- KotlinForForge `modLoader` vs `javafml`: `kotlinforforge` chosen for Kotlin provider + bundled Kotlin runtime; `javafml` would be plain Kotlin rejected here.

## Consequences

- Ticket #6's map `Decisions so far` line is revised: `javafml` Kotlin `class` and "no Kotlin-on-NeoForge framework required" are superseded by ticket #7 KotlinForForge on Kotlin provider; `net.neoforged.moddev` + `org.jetbrains.kotlin.jvm`, Kotlin DSL, no `net.neoforged.moddev.kotlin`, no `kotlin-dsl`, single-module, no convention plugins remain.
- ADR-0001 ticket #6 KotlinForForge/`javafml`/Kotlin-`class`/`kotlin-stdlib` lines are superseded on Kotlin provider by this ADR; Gradle layout choice stands.
- Exact pins land in `gradle/libs.versions.toml` + committed `gradle.lockfile` `STRICT` at scaffolding; this ADR fixes the versions, no code scaffolding implied.
- KotlinForForge `kotlinforforge` provides Kotlin 2.4.21 runtime; no manual `kotlin-stdlib` pin; `kotlin-stdlib` on runtime classpath.
- `@EventBusSubscriber`/`@SubscribeEvent` need JVM-static; Kotlin `@JvmStatic` or KotlinForForge `object` handling; Kotlin `object` vs `class` `@Mod` under KotlinForForge is not separately pinned here.

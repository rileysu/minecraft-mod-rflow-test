# Use layered Kotlin/JUnit and GameTest testing

RTech uses four test layers: pure Kotlin/JUnit tests with no Minecraft runtime; NeoForge-loaded JUnit tests through ModDevGradle `unitTest.enable()`; an optional NeoForge testframework ephemeral-server layer for JUnit tests that need datapack-loaded server context; and in-world GameTests run by `GameTestServer`. Pure and NeoForge-loaded JUnit tests use `kotlin.test` / `kotlin-test-junit5`, JUnit Jupiter, `junit-platform-launcher`, `useJUnitPlatform()`, and `src/test/kotlin`; NeoForge-loaded tests set `testedMod` and `loadedMods`, with `loadedMods` containing `testedMod`. `./gradlew test` runs the JUnit layers, `./gradlew check` runs `test` as the verification gate, and `./gradlew runGameTestServer` runs in-world GameTests separately through a `gameTestServer` run of type `gameTestServer`; `check` does not depend on `runGameTestServer`. CI runs `./gradlew check` and `./gradlew runGameTestServer` on JDK 25. `net.neoforged:testframework` is optional; it adds `EphemeralTestServerProvider` and the testframework annotations. In-world GameTests register through `RegisterGameTestsEvent` with `GameTestInstance`, `TestData`, `TestEnvironmentDefinition`, and `TEST_FUNCTION`, and use structure templates under `data/<namespace>/structure/`; optional testframework GameTests use `@TestHolder` with `@GameTest` (`net.neoforged.testframework.gametest.GameTest`) on static Kotlin methods exposed with `@JvmStatic`. No test scaffolding is part of this decision.

## Considered Options

- GameTest-only: rejected; slow and coarse, with no isolated unit feedback.
- No tests: rejected; no automated verification.
- pnpm/Node testing: rejected; the established stack is Gradle/JVM and no Node/pnpm is in the build.
- Kotlin-specific NeoForge testing artifact: rejected; no such artifact exists. `kotlin.test` is JetBrains and NeoForge testing is Java.
- Manual in-game commands only: rejected; not automated or reproducible.
- Requiring `net.neoforged:testframework`: rejected; it is optional because pure and NeoForge-loaded JUnit and base GameTest do not need it.
- `check` depending on `runGameTestServer`: rejected; ModDevGradle does not wire it, and CI runs both tasks.
- Vanilla `@GameTest`, `@GameTestHolder`, or `templateNamespace`: rejected; Minecraft 26.3 has no vanilla `@GameTest`, registration is `RegisterGameTestsEvent` and `GameTestInstance`, and the older names do not apply.
- `net.neoforged.moddev.kotlin`: rejected; it does not exist, as ADR-0001 records.

## Consequences

- Exact test dependency versions land in `gradle/libs.versions.toml` and `gradle.lockfile` at scaffolding; this ADR does not pin them.
- `runGameTestServer` exists only after a `gameTestServer` run with `type = "gameTestServer"` is added at scaffolding.
- Concrete tests, GameTest templates, CI workflow files, and `src/test` scaffolding are deferred.
- `check` remains `test` only; CI must run `runGameTestServer` separately.
- GameTest methods need static exposure in Kotlin; `@JvmStatic` is the Kotlin mechanism.
- No Kotlin-specific NeoForge testing artifact and no pnpm/Node testing.

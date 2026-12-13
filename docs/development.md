# Development

RTech is a NeoForge **26.3** mod for Minecraft **26.3** written in Kotlin, built with the committed
Gradle **9.9.3** wrapper. `just` is optional thin glue over Gradle; it is not a build system and never
replaces `gradlew` (ADR-0004). `docs/glossary.md` holds what project terms mean; `docs/adr/` holds why
hard decisions went the way they did. There is **no linter, formatter, publishing or release workflow**,
and no second JVM/Node package manager.

## Requirements

- **JDK 25.** One JDK builds, runs and tests the project. Minecraft 26.3 + NeoForge 26.3.0.119 require
  Java 25. Gradle itself runs on JDK 25 (`org.gradle.jvm.version=25`); the project targets a Java 25
  toolchain (`java { toolchain { languageVersion = JavaLanguageVersion.of(25) } }`); Kotlin
  `kotlin { jvmToolchain(25) }` with `jvmTarget = JVM_25` and `kotlin.jvm.target.validation.mode=error`;
  and ModDevGradle `NeoFormRuntime` tasks are pointed at the JDK 25 toolchain through `javaExecutable`.
  Install **Eclipse Temurin 25** and expose it via `JAVA_HOME`/`PATH`. **JDK 21 is not needed**; no
  second JDK is required, installed or downloaded for NeoForm/NeoForge (ADR-0006). The committed
  `org.gradle.toolchains.foojay-resolver-convention` settings plugin only lets Gradle provision a
  matching JDK 25 toolchain when one is missing; it is not a second package manager.
- **Gradle** comes from the committed wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/`), pinned to
  Gradle 9.9.3 `bin` with `distributionSha256Sum`, `networkTimeout`, `validateDistributionUrl=true`;
  no system Gradle is required (ADR-0002). Run every command from the repository root; on Windows use
  `gradlew.bat`.
- **`just`** is optional and not vendored; install it separately to use the `just` recipes. Recipes
  call `gradlew` and add nothing (ADR-0004). The named Gradle tasks remain the contract.

## Commands

`just` recipes match `justfile` names exactly; the `just` equivalents below are `just <recipe>`.

| Goal | Gradle command | `just` equivalent |
| --- | --- | --- |
| Build the mod jar and run all checks | `./gradlew build` | `just build` |
| Run JUnit tests | `./gradlew test` | `just test` |
| Run the verification gate | `./gradlew check` | `just check` |
| Run NeoForge datagen into `src/generated/resources` | `./gradlew runData` | `just data` |
| Run in-world GameTests on a GameTest server | `./gradlew runGameTestServer` | `just gametest` |
| Launch a development Minecraft client | `./gradlew runClient` | `just client` |
| Draw a placeholder for each missing Texture template | `./gradlew drawPlaceholderTemplates` | `just placeholders` |

Notes:

- `check` runs `test` as its verification gate; `check` does **not** run `runGameTestServer`
  (ADR-0007). `test` runs the JUnit layers (`kotlin.test`/`kotlin-test-junit5` + JUnit 5, pure Kotlin
  and NeoForge-loaded `unitTest`); in-world GameTests are separate.
- `build` runs `assemble` + `check`. `build` does **not** run `runData`.
- **Datagen** (`runData`, `data` run `clientData`, mod `rtech`, `--all`, output `src/generated/resources`,
  existing `src/main/resources`) writes committed, reproducible generated resources; don't hand-edit
  generated files; `src/generated/**/.cache` is ignored and excluded; `runData` is separate from
  `build`; run `runData` before `build` when generated inputs change and review the diff (ADR-0005).
- **GameTests** (`runGameTestServer`, `gameTestServer` run, `neoforge.enabledGameTestNamespaces=rtech`,
  `--tests rtech:*`, `minecraft:empty` template) run in-world on a GameTest server and print
  `All N required tests passed :)`, with N the number of `rtech` GameTests; separate from `check`. `net.neoforged:testframework` is not added.
  A GameTest runs only when its feature's `*GameTests.ALL` list holds it and `RTechGameTests.ALL` includes that list.
- **Client** (`runClient`, `client` run from the `devClient` source set, `neoforge.enabledGameTestNamespaces=rtech`)
  launches a development Minecraft client with JEI; it needs a display and a full asset download; it is not run in CI and is
  not part of `check`.
- **Placeholder templates** (`drawPlaceholderTemplates`, `art` source set under `src/art/kotlin`)
  write a placeholder PNG for each Texture template missing from `src/art/templates` and keep every
  existing file (ADR 0021). To replace a placeholder, save the hand-drawn 16x16 PNG over it at the same
  path. To redraw a placeholder after changing its shapes, delete its PNG and run the task. The `art`
  source set is not in the jar; it joins the `rtech` mod in dev runs so the NeoForge-loaded tests see it.

## JEI

JEI is an optional dependency (ADR 0029). `mezz.jei:jei-26.3-neoforge-api` is `compileOnly`, so the jar
needs no JEI. `mezz.jei:jei-26.3-neoforge` is `devClientRuntimeOnly`, a dependency of the `devClient`
source set that only the `client` run starts from, so `runClient` loads JEI while `check`,
`runGameTestServer` and `runData` run without it. Both come from `maven.blamejared.com`, listed in
`settings.gradle.kts`, and are in the strict lockfile (ADR 0003). `RTechJeiPlugin` in
`com.rileysu.rtech.jei` loads only when JEI is installed.
`RecipeDisplay` takes a `RecipeSummary`, which `MachineRecipe` implements, and holds the labels the
plugin draws; it is tested in the pure layer with a fake recipe. Drawing is checked by hand in
`runClient`.

## Textures

`runData` colours each Texture template in `src/art/templates` with a Palette into
`src/generated/resources/assets/rtech/textures/` (ADR 0021). The `data` run and the `test` task pass the
folder as the `rtech.templates` system property. `Textures.render` in `com.rileysu.rtech.texture` makes
every texture, and `TextureProvider` only writes what it returns. `CommittedTexturesTest` in `check`
renders the templates again and fails when any committed PNG differs, so run `runData` and commit the
diff after changing a template, a Palette or a machine.

ADR 0021 holds the template rules. The 5 template grays map to Palette shades as follows.

| Gray | Palette shade |
| --- | --- |
| `#333333` | darkest |
| `#666666` | dark |
| `#999999` | mid |
| `#CCCCCC` | light |
| `#FFFFFF` | lightest |

- **Add a template:** add a `Template` entry and its placeholder sprite in
  `src/art/kotlin/com/rileysu/rtech/art/PlaceholderTemplates.kt`, which `drawPlaceholderTemplates` and
  the `TexturesTest` fixtures read, then run `drawPlaceholderTemplates` or draw it at
  `src/art/templates/<template>.png`. Add a `Form` entry in `com.rileysu.rtech.material.Material.kt`
  with that template, its item or block kind, its texture name pattern, its `c:` tag path and its English
  name, add the form to each `Material` that has it, then run `runData`. `MaterialContent` registers an item
  or block for each form, and names, tags, models, loot and recipes follow from it.
- **Add a Palette:** add a `Material` entry with its 5 shades, darkest to lightest, and its forms, then
  run `runData`. A material with no forms, such as Invar, colours only its `Tier`'s textures. A material
  registers its items and blocks (`MaterialContent[material, form]`) unless it sets `hasContent = false`,
  as Steel and Coke do until their tier ships.
- **Add a machine front:** add a `Machine` with its id and tier range to `Machine.ALL`, then run
  `runData`. It gets `textures/block/<signature material>_<machine>_front.png` for each tier in its range,
  from `src/art/templates/fronts/<machine>.png` laid over the tier casing, or from
  `fronts/placeholder.png` until that front is drawn.

## Verifying a change

The full local gate is exactly what CI runs:

```sh
./gradlew check                # just check
./gradlew runGameTestServer    # just gametest
```

If you changed datagen inputs, run `./gradlew runData` (`just data`) first and commit any
`src/generated/resources` diff. If you intentionally changed dependencies, regenerate strict lock
state with `./gradlew dependencies --write-locks` and commit `gradle.lockfile` (and
`settings-gradle.lockfile`); nothing in `check`/`runGameTestServer` or CI writes lock state.

## Dependency locking

Strict dependency locking is on: `dependencyLocking { lockAllConfigurations(); lockMode = LockMode.STRICT }`,
versions live in `gradle/libs.versions.toml`, resolved lock state is committed `gradle.lockfile`
(plus settings-plugin `settings-gradle.lockfile`), no dynamic versions / `-SNAPSHOT` / `mavenLocal`,
project repositories are forbidden (`RepositoriesMode.FAIL_ON_PROJECT_REPOS`; repositories in
`settings.gradle.kts`, `net.neoforged.moddev.repositories`, `mavenCentral`, KotlinForForge repo,
`maven.blamejared.com` for JEI),
and no `gradle.lockfile` means **strict locking fails the build** (ADR-0003). Netty's
platform-specific native transports (`netty-transport-native-epoll` on Linux,
`netty-transport-native-kqueue` on macOS) are in `ignoredDependencies`, because locking one OS's
module would make the committed lockfile single-platform and break the other OS.

## CI

`.github/workflows/ci.yml` (`RTech CI`) runs on **pushes to `master`** and on **pull requests**, on
**`ubuntu-latest`**, one job `verify`.

- **Permissions:** `permissions: contents: read`, read-only repository access; nothing writes back.
- **Concurrency:** group `${{ github.workflow }}-${{ github.ref }}` with `cancel-in-progress: true`,
  so superseded runs on the same ref are cancelled.
- **JDK:** `actions/setup-java@v6`, `distribution: temurin`, `java-version: '25'`, Eclipse Temurin 25;
  JDK 21 is not needed.
- **Checkout:** `actions/checkout@v7`.
- **Gradle:** `gradle/actions/setup-gradle@v6`, Gradle setup with caching and wrapper validation
  (`validate-wrappers: true`; every `gradle-wrapper.jar` checked against known checksums; snapshot
  wrappers not allowed). Caching affects Gradle User Home only; it does not write lock state.

**What CI enforces:** both `./gradlew check` and `./gradlew runGameTestServer` must pass on JDK 25;
Gradle **wrapper validation**; **strict dependency locking** against the committed lockfile; and
**CI never writes lock state** (no `--write-locks`/`--update-locks`, no lock regeneration step). `just`
is not used in CI. A deliberately broken test fails the `check` step. There is no linter, formatter,
publishing or release workflow, no branch protection / required status checks, no `runData` in CI
(generated output is committed), and no `runClient` verification in CI.

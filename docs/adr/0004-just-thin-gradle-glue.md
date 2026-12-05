# Use just as thin Gradle glue

RTech chooses `just`, for now, as thin command-runner glue. `justfile` recipes call `gradlew`; `just` is not a build system, not a package manager, not a second JVM package manager, and does not replace `gradlew`, `gradlew.bat`, ModDevGradle, or Gradle tasks. `mise`, `Task`, `mise.lock`, `Taskfile.yml`, `scripts/`, `devbox`, `nix`, and SDKMAN are not chosen. `org.gradle.toolchains.foojay-resolver-convention` may exist only as Gradle toolchain support, not as a second package manager.

## Considered Options

- No `just`: rejected for this ticket; user chose `just` for now.
- `mise`, `Task`, `devbox`, `nix`, or SDKMAN as build/package replacement: rejected.
- `mise` only for environment/toolchain pinning or `just`/Task only as glue in future: noted elsewhere, not chosen here.
- `scripts/` shell glue: not required.
- Replacing `gradlew` with `just`: rejected.

## Consequences

- `justfile` name, recipes, and recipe names are implementation details.
- The named Gradle tasks remain the repository scripting contract.
- No code scaffolding is implied by this ADR.

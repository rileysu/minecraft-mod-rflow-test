# Commit Gradle wrapper with distribution integrity

RTech commits `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, and `gradle/wrapper/gradle-wrapper.properties`. `gradlew`/`gradlew.bat` are the build launchers. Wrapper pinning uses official `distributionUrl`, `distributionType=bin`, `distributionSha256Sum`, `networkTimeout`, `validateDistributionUrl=true`, and verified wrapper JAR. `distributionSha256Sum` pins downloaded Gradle ZIP bytes; it is not a replacement for verifying `gradle-wrapper.jar`. `just` may call `gradlew`, but does not replace it. No Node/pnpm or second JVM package manager is added.

## Considered Options

- Uncommitted wrapper or relying on system Gradle: rejected; builds are not reproducible.
- Replacing `gradlew` with `just`, `mise`, `Task`, SDKMAN, `nix`, `devbox`, or another tool: rejected; those are glue or environment tools, not a replacement for `gradlew`.
- `distributionType=all`: rejected for foundation; `bin` is preferred.
- No `distributionSha256Sum`, no URL validation, credentials in URL, untrusted distribution URL, or unverified wrapper JAR: rejected.
- pnpm/Node or a second JVM package manager: rejected.

## Consequences

- Exact Gradle version and exact checksum value are implementation details, not chosen here; version selection is ticket #7.
- `networkTimeout`, `retries`, `retryBackOffMs`, `distributionBase`, `distributionPath`, `zipStoreBase`, `zipStorePath`, `gradle-wrapper.properties` contents are implementation details.
- No code scaffolding is implied by this ADR.

# Thin Gradle glue only; the named Gradle tasks remain the contract (ADR-0004).

gradlew := if os_family() == "windows" { "gradlew.bat" } else { "./gradlew" }

# Build the mod (jar) and run all checks.
build:
    {{gradlew}} build

# Run JUnit tests.
test:
    {{gradlew}} test

# Run the verification gate (tests etc.).
check:
    {{gradlew}} check

# Run NeoForge datagen (`data` run) writing to src/generated/resources.
data:
    {{gradlew}} runData

# Run in-world GameTests on a GameTest server.
gametest:
    {{gradlew}} runGameTestServer

# Launch the Minecraft client in a development run.
client:
    {{gradlew}} runClient

# Draw a placeholder for each Texture template missing from src/art/templates.
placeholders:
    {{gradlew}} drawPlaceholderTemplates

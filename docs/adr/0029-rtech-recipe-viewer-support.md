# Support JEI as RTech's only recipe viewer

Machine recipes name a minimum machine tier (ADR 0016) and give chance outputs (ADR 0017), so players need a recipe viewer to look them up. RTech ships a JEI plugin only, compiled against JEI's API as a `compileOnly` dependency from `maven.blamejared.com`, and loaded only when JEI is installed. JEI is the one viewer with a NeoForge 26.3 release build that reads server recipes through NeoForge's own recipe sync (`RecipesReceivedEvent`), and it needs one extra mod.

## Considered Options

- EMI: rejected; it has no 26.x build, its newest supports 1.21.1, and its maintainer said in October 2026 that 1.21.11 comes first. EMI's built-in chance display was its main draw.
- REI: rejected; its NeoForge 26.3 builds are beta only, it needs Architectury and Cloth Config, and its 26.3 source does not use NeoForge's recipe sync, so its dedicated server path is unconfirmed.
- JEI and REI together: rejected; a second adapter doubles viewer code for one more viewer.
- No recipe viewer: rejected; minimum tiers and chance outputs are not visible anywhere else in game.

## Consequences

- RTech sends each of its recipe types to clients with `OnDatapackSyncEvent#sendRecipes`, since JEI shows only recipes the client receives.
- `settings.gradle.kts` lists `maven.blamejared.com`, and the JEI artifacts are in the strict lockfile (ADR 0003). JEI runs only in development clients.
- RTech draws chance amounts and minimum tiers itself, since JEI has no built-in chance display.
- If EMI ships a 26.x build, its JEI compatibility layer may show RTech's JEI plugin with no RTech change.

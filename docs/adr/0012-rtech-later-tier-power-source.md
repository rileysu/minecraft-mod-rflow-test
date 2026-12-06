# Power tiers 3 to 5 with steam

RTech's later tiers need a power source that grows with them instead of a new generator block per tier. Steam powers tiers 3 to 5. Tier 3 adds a single-block Boiler, which burns fuel 2.5 times slower than a furnace and heats up before it makes steam, and a Steam Engine that turns that steam into FE. Tier 4 adds a Large Boiler multiblock, whose steam rate is the lowest of its heat, water supply and size, and a Steam Turbine. Tier 5 adds an Endsteel upgrade that raises the Steam Turbine to tier 5 output.

## Considered Options

- A direct-FE generator in tier 3 that burns coal slowly, with steam only from tier 4: rejected; Modern Industrialization's slow coal burner is its Bronze Boiler, and starting steam in tier 3 gives tier 4 a chain to scale up.
- A turbine efficiency sweet spot, a condenser water loop, or high-pressure steam in tier 4: rejected; the sweet spot adds a tuning decision the Large Boiler's sizing decision already gives, the condenser is plumbing with no decision in it, and high-pressure steam is a second chain that leans expert.
- A chorus fruit reactor in tier 5: rejected; vanilla chorus farms need flowers broken by hand, so it would need an RTech harvester and chunk loading to run unattended.
- A refined End fluid reactor with cooling in tier 5: rejected; the mods that use this pattern (Mekanism, Oritech, Draconic Evolution) each ship a config to turn off or shrink their meltdowns.

## Consequences

- Steam is RTech's first fluid that moves between blocks, so tier 3 needs fluid transfer through NeoForge's `ResourceHandler<FluidResource>` (ADR 0008).
- Boilers never explode. A boiler short of water, heat or size only makes less steam, and a boiler with a full steam tank pauses and burns no fuel.
- Tier 5 power runs unattended whenever tier 4 power does, since both burn the same fuel.

# Make one FE from half a millibucket of steam

Steam powers tiers 3 to 5 (ADR 0012), so one ratio sets every Boiler's steam rate, every Pump's water rate and every steam generator's fuel use. A steam generator makes 1 FE from 0.5 mB of steam, and a Boiler makes 1 mB of steam from 1 mB of water. A tier 3 Steam Engine at 320 FE/t uses 160 mB/t, a tier 4 Steam Turbine 640 mB/t and a tier 5 Steam Turbine 2,560 mB/t. The Pump pushes 250 mB/t at tier 3, ×4 per tier, so each tier's Pump keeps up with its tier's steam generator.

## Considered Options

- 2 mB of steam per FE: rejected; it is 4× the 0.5 mB per FE that Railcraft Reborn, GregTech CEu and Thermal 1.12 use, and needs 640 mB/t of water for one tier 3 Steam Engine.
- 0.25 mB of steam per FE, Mekanism's turbine at full blades: rejected; Mekanism reaches it only through turbine sizing, which RTech does not have (ADR 0012).
- More than 1 mB of steam per mB of water, as in Modern Industrialization (16) or Railcraft (160): rejected; 0.5 mB per FE already keeps water needs within one Pump per generator.

## Consequences

- Changing the ratio after content exists rescales every Boiler, Pump, Steam Engine and Steam Turbine.

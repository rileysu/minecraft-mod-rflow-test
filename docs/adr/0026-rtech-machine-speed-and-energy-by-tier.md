# Double machine speed and quadruple machine energy per tier

A machine's tier (ADR 0014) needs one rule for how fast it runs and how much energy it draws, so that every machine across five tiers can be sized against ADR 0011's generators without a separate balance pass. A tier 1 processing machine draws 10 FE/t and takes 200 ticks per operation, the speed of a vanilla furnace. Each tier above doubles its speed and quadruples its FE/t, so each tier's main generator runs 2 of that tier's machines, and an operation costs twice the FE of the tier before.

| Tier | FE/t | Ticks per operation | FE per operation | Energy buffer |
| --- | --- | --- | --- | --- |
| 1 Bronze | 10 | 200 | 2,000 | 10,000 FE |
| 2 Steel | 40 | 100 | 4,000 | 40,000 FE |
| 3 Invar | 160 | 50 | 8,000 | 160,000 FE |
| 4 Titanium | 640 | 25 | 16,000 | 640,000 FE |
| 5 Endsteel | 2,560 | 12.5 | 32,000 | 2,560,000 FE |

## Considered Options

- Speed ×2 and FE/t ×2 per tier, keeping FE per operation flat: rejected; each tier's generator would run twice as many machines as the tier before, so generator count would stop tracking machine count, and Efficiency Upgrades would have no cost to offset.

## Consequences

- A machine with a slower recipe, such as the Alloy Smelter at 200 ticks per operation at tier 2, keeps its tier's FE/t and takes longer.
- Efficiency Upgrades (ADR 0015) are the way to bring FE per operation back down at higher tiers.
- Changing the rule after content exists rescales every machine's speed, energy and fuel balance.

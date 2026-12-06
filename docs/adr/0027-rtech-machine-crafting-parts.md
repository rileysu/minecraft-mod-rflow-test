# Build machines on one Casing per tier

Machine recipes need a shared base so that a tier's machines feel like one family and cost its signature material. RTech has one crafting part, a Casing per tier made from 8 of that tier's signature material ingots for 2 Casings, and every machine and Upgrade Kit of that tier is crafted around it with vanilla items. The art policy already draws each machine on its tier's casing texture (ADR 0021), so the part matches what players see.

## Considered Options

- No crafting parts, with machine recipes using ingots and vanilla items only: rejected; recipes would repeat the same ingots with nothing tying a tier's machines together.
- A set of parts such as Casing, Motor, Heating Coil and Circuit: rejected; survey #24 places long crafting chains toward expert play, and RTech aims at moderate complexity.

## Consequences

- Tier 1 recipes use no redstone, since redstone is tier 2's vanilla gate (ADR 0010).
- Changing the part list after content exists reworks every machine recipe.

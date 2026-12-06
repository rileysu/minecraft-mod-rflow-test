# Gate machine recipes by minimum machine tier

Each tier's signature material is made in the previous tier's machines (ADR 0010), and machines are raised in place rather than replaced (ADR 0014). Each machine recipe names a minimum machine tier, and a machine runs it only at that tier or above. The Alloy Smelter makes Invar from tier 2, Titanium alloy from tier 3 and Endsteel from tier 4.

## Considered Options

- Every machine runs all its recipes at any tier, with a new machine type for each signature material: rejected; tiers 4 and 5 would each need a new alloy machine, and raising a machine's tier would add speed and slots but no new recipes.

## Consequences

- RTech's machine recipe type carries a minimum tier field, which datagen writes (ADR 0005) and a recipe viewer must show.
- Tier 4's high-heat processing goal is met by tier 4 recipes in existing machines, with no new block.
- Moving a recipe to another tier changes when its output becomes reachable, so tier gates are checked against the minimum tiers of the recipes that make each signature material.

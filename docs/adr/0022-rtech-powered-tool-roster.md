# Mirror vanilla tools as powered tools crafted up each tier

RTech's tools (#32) need a roster that grows across five tiers (ADR 0010) without competing with vanilla's own tool ladder (ADR 0009). RTech adds a powered version of each of five vanilla tools, being the Drill (pickaxe), Chainsaw (axe), Power Shovel (shovel), Tiller (hoe) and Chainblade (sword), from tier 2 to tier 5. Each tier's tool is crafted from the previous tier's tool plus the signature material, keeping its energy and enchantments, and tier 5 crafts all five Endsteel tools into one Multitool.

## Considered Options

- Bronze and Steel unpowered tool and armor sets: rejected; they sit between iron and diamond and add items that compete with vanilla tools rather than extend them.
- Powered shears: rejected; shears have no task that gains from an energy cost or an area mode over vanilla shears.
- Powered tools only from tier 3, with area modes: rejected; a tier 2 tool lets the first playable version cover item energy and charging before area modes are built on top.
- Raising a tool with the machine Upgrade Kit: rejected; crafting up matches the Battery recipe, and the Upgrade Kit stays a placed-machine item (ADR 0014).
- Crafting each tier's tool from scratch: rejected; it throws away the previous tool's energy and enchantments.
- No combined tool, or one that merges only the Drill, Power Shovel and Chainsaw: rejected; a Multitool from all five Endsteel tools gives the tool ladder a last step that uses a full set the player already built.

## Consequences

- Tier 1 has no powered tool, and its only RTech tool is the Wrench.
- Every tier from 2 to 5 adds five tool recipes, each needing the previous tier's tool, so renaming a tier or its signature material reworks them.
- The Multitool's use action depends on the block: it strips logs and tills dirt and grass, and it never makes paths, since tilling and paths clash on grass.
- Enchantments carry through every crafting step, so the Multitool keeps the highest level of each enchantment from its parts and drops one that conflicts with an earlier part in the order Drill, Power Shovel, Chainsaw, Tiller, Chainblade.

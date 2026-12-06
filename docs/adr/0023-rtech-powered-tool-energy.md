# Make empty powered tools weak and charge them at blocks

Each powered tool (ADR 0022) stores energy through the item `EnergyHandler` capability (ADR 0008) and spends a fixed amount per block mined, block used or mob hit, so RTech needs a rule for an empty tool and a way to refill it. An empty tool goes weak rather than breaking: it works at hand speed and hand damage, on one block at a time, with no area mode. A tool charges in a charge slot on every Battery from tier 1, and from tier 4 on a Charging Pad that charges the powered tools of a player standing on it.

## Considered Options

- An empty tool that stops working: rejected; a player far from a Battery loses the tool's job entirely, and RTech's moderate complexity means nothing punishes mistakes harshly (#21).
- Durability once energy runs out, so the tool can break: rejected; it brings back the durability grind that an energy buffer removes, and the loss of an enchanted tool is harsh.
- Wireless charging within a range: rejected; survey #24 marks it casual, and it removes the trip back to a Battery that gives tool capacity its weight.
- A separate Charger block from tier 1: rejected; a Battery slot charges a tool with no extra block, and the Charging Pad covers hands-free charging later.

## Consequences

- Any other mod's charger charges RTech tools, and RTech's Battery slot charges other mods' items, since both sides use only `EnergyHandler`.
- Every area mode block or mob costs the per-action energy, so an area mode drains a tool as fast as single actions on the same blocks.
- Use actions such as stripping, tilling and making paths cost energy and follow the area mode like mining does.

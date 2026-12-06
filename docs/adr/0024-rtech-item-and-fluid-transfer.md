# Push items and fluids through uncapped pipes that never pull

RTech asks for simple logistics at moderate complexity (#21), and its machines already push outputs through Auto-output (ADR 0015). RTech has one Item Pipe from tier 2 and one Fluid Pipe from tier 3, with no pipe tiers. A pipe never pulls and holds nothing. It moves what a sender pushes into it instantly, so the sender sets the rate, and it sends each push round-robin to the connected blocks that accept it, never back to the sender. Pipes have no filters, and a push that no block accepts stays in the sender. RTech's logistics stop at moving items and fluids between blocks.

| Tier | Items | Fluids |
| --- | --- | --- |
| 1 Bronze | No pipes. Vanilla hoppers at 2.5 items/s | None |
| 2 Steel | Item Pipe. Auto-output moves 8 items every 10 ticks, 16 items/s | Creosote leaves the Coke Oven by bucket |
| 3 Invar | 32 items/s | Fluid Pipe. Auto-output moves 1,000 mB/t, ×4 per tier after |

## Considered Options

- Pipes that pull, through an extract mode on each connection: rejected; players then have to work out whether the machine ejects or the pipe pulls (Mekanism #7787), and pulling pipes feed items back into their own source (Pipez #95, MI #685).
- One pipe per tier with a cap on each connection, like energy cables (ADR 0011): rejected; the machine's tier already sets its Auto-output rate, so pipe tiers would add crafting with no decision in it. GregTech CEu caps its pipes because its pipes come in tiers.
- Items that travel visibly through pipes: rejected; Mekanism's travelling items cause reported lag and watchdog crashes (Mekanism #7983, #8602), and instant transfer sends no item packets to clients.
- Nearest first, the default in GregTech, Mekanism and Pipez: rejected; it keeps the closest machine full and starves the rest (Pipez #14), and the usual tier 2 build is one Crusher feeding several Electric Furnaces.
- Priority numbers or ghost-slot filters on each connection: rejected for now; side configuration already lets a face refuse inputs, and a filter can be added if playtesting asks for one.
- Items that wait in pipes or drop into the world when no block accepts them: rejected; waiting items cause Mekanism's backlogs, and dropped items litter the base.
- Block breakers, placers, harvesters, item storage networks or sorters: rejected; they are a separate system from moving items, and vanilla hoppers, chests and copper golems already sort and store.

## Consequences

- Emptying a chest into a pipe needs a vanilla hopper, since chests do not push.
- The tier 3 Tank has side configuration with Auto-output, so fluid can leave it.
- A pipe holds no buffer and has no block entity, so different fluids share a Fluid Pipe with no mixing rule, and a pipe network can be rebuilt from blocks at any time with nothing to save.
- A sender moves resources with NeoForge's `ResourceHandlerUtil.move` inside one transaction, which simulates the extract before the insert so nothing is lost or duplicated (ADR 0008).
- Charcoal and log Creosote stay non-automatable fuels, as ADR 0020 says, since RTech adds no tree harvester.

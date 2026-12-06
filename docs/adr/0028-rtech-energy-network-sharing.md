# Share network energy by endpoint role with caps at each endpoint

ADR 0011 makes cables lossless, bufferless and capped per connection, but leaves open how an Energy network splits energy when blocks can both give and take, when cable tiers mix, and when generators sit next to the blocks they feed. Each tick a network sorts the blocks it touches by role: one that only gives energy is a provider, one that only takes it is a consumer, and one that does both, such as a Battery or another mod's storage, is storage. Providers feed consumers evenly, any surplus goes evenly into storage, any shortfall comes evenly out of storage, and storage never feeds storage. Cables of every tier join one network, and each connection between a cable and a block is capped by that cable's tier. Generators also push their output evenly into every adjacent handler, a cable face counting as one, while networks still pull from any provider, and Batteries never push.

## Considered Options

- One even split over every endpoint that can give or take: rejected; two Batteries on one network pass energy back and forth, and a machine fed by a generator and a Battery drains the Battery first.
- Cables of different tiers that never connect, with a Battery joining a Bronze and a Steel network: rejected; players would rebuild a whole network to raise its tier, where mixed tiers let them replace cable one endpoint at a time.
- A network capped by its lowest cable tier: rejected; one Bronze Cable would slow every connection, and the cap would depend on the whole network rather than the connection ADR 0011 names.
- Energy that moves only through networks, so a generator next to a machine does nothing until a cable joins them: rejected; players expect a generator to feed the block it touches, and pushing also feeds other mods' blocks that never pull.
- Batteries that push like generators: rejected; a pushing Battery acts as a provider on its own network, so storage would feed storage.

## Consequences

- Cable tier matters only where a cable meets a block, so a Bronze Cable run between two Steel Cable endpoint connections carries Steel rates.
- Every cable exposes an `EnergyHandler` whose `insert` passes energy straight to its network's consumers and then storage inside the caller's `Transaction`, so other mods' generators that push can feed an RTech network.
- A generator can lose energy to a push or to a network pull in either order each tick, and its buffer bounds both, so tick order changes only which tick energy arrives on.
- Another mod's block that both gives and takes energy is treated as storage, even when it is a machine with an output buffer.

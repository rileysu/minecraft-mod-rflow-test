# Interoperate through NeoForge capabilities and common tags

RTech is played with friends alongside a few other mods, so its energy, items and fluids must be able to cross mod boundaries. RTech exposes energy, item and fluid storage on its blocks and items only through NeoForge's standard capabilities, and names shared materials such as ores, ingots and dusts through NeoForge's `c:` common tags. The exact capability types for Minecraft 26.3 are a separate research question and are not fixed here.

## Considered Options

- A private RTech energy and item API: rejected; it costs the same to build as using NeoForge's capabilities and cuts RTech off from every other mod's cables, machines and storage.
- Integration built around one companion mod: rejected; it ties every content decision to another mod's release schedule and design.
- RTech-only material tags: rejected; they duplicate ores and ingots that other mods already register under `c:` tags, so players end up with several incompatible copies of one metal.

## Consequences

- Every RTech block that stores or moves energy, items or fluids exposes it through a NeoForge capability, so other mods' cables and machines connect with no RTech-specific code.
- RTech recipes accept `c:` tag inputs, so another mod's copper or tin works in RTech machines.
- RTech balances only against vanilla plus a few non-tech mods. Working inside a pack with other tech mods comes from this interoperability, not from balancing against them.

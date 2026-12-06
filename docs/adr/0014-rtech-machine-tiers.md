# Raise a machine's tier in place with an Upgrade Kit

RTech's five tiers (ADR 0010) scale machine energy use by 4 per tier (ADR 0011), so each machine needs a way to reach a higher tier. Each machine type is one block that stores its own tier, from the tier it first appears in up to tier 5. An Upgrade Kit made from the next tier's signature material, used on the placed machine, raises its tier by one and keeps its contents, upgrades, side configuration and energy.

## Considered Options

- A separate block per tier, crafted from the previous tier's block like the Battery: rejected; the player breaks, crafts and places the machine again, and loses its contents and configuration each time.
- Untiered machines that exist at one tier each, sped up only by upgrade items: rejected; a tier 1 machine would stop being useful after tier 1, and later tiers would need a new machine type for every role.

## Consequences

- A machine's block, item and saved data all carry its tier, and its name shows that tier, eg "Steel Crusher".
- The Steam Turbine's Endsteel upgrade (ADR 0012) is the tier 5 Upgrade Kit applied to a tier 4 Steam Turbine.
- Batteries keep their craft-up recipe and are not raised by Upgrade Kits.
- Changing a machine's tier range after content exists changes which Upgrade Kits it accepts and which recipes it runs.

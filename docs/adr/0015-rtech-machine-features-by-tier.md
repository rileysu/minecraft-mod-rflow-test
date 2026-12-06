# Unlock machine features with the machine's tier

A machine's tier (ADR 0014) needs to give more than speed, or raising it is only a number. A tier 1 machine has fixed faces like a vanilla furnace, takes input on top, gives output on the bottom, accepts energy on any face, and has no upgrade slots. From tier 2, a machine gains side configuration with Auto-output, Redstone Control, and one upgrade slot, plus one more upgrade slot per tier up to 4 at tier 5. Upgrades are Speed and Efficiency, and have no tier of their own.

## Considered Options

- Side configuration from tier 1: rejected; tier 2's goal is automation (ADR 0010), and the furnace layout lets hoppers work in tier 1 with nothing new to learn.
- Fixed faces at every tier with Auto-output only: rejected; machines that share one output line need per-face control once automation arrives.
- No upgrade items, with tier as the only dial: rejected; upgrade slots give a reason to raise a machine's tier beyond its speed.
- Thermal-style augments with one exclusive specialization per machine: rejected; specializations such as byproduct boosts overlap resource processing (#29), and survey #24 rates stacked Speed and Efficiency upgrades as moderate with lower build cost.

## Consequences

- Tier 3 adds fluid groups to side configuration when steam arrives (ADR 0012).
- Tier 4's "top machine upgrades" goal means tier 4 and 5 Upgrade Kits and the 3rd and 4th upgrade slots, with no extra upgrade item.
- Side configuration and Redstone Control change through server-side menu actions, so they work on a dedicated server.

# Place each new ore where its tier's vanilla gate sends the player

Worldgen fixes where an ore is in every chunk a world has already generated, so it is hard to change once friends start playing. Each new ore generates near the vanilla gate of its tier (ADR 0010). Index below is veins per chunk times vein size; vanilla copper is 160, gold 40 and ancient debris 5.

| Ore | Placement | Count, size | Index |
| --- | --- | --- | --- |
| Tin | Overworld stone and deepslate, trapezoid Y -16 to 112, copper's band | 8, 10 | 80, half of copper |
| Nickel | Overworld stone and deepslate, trapezoid Y -64 to 16, discard 0.5 | 4, 9 | 36, about gold |
| Titanium | Nether `base_stone_nether`, scattered like ancient debris, trapezoid Y 8 to 40, discard 1.0 | 2, 5 | 10, about 2 times debris |

## Considered Options

- Nickel in deepslate only: rejected; all six mods surveyed for #29 also generate nickel in stone, and deepslate ends near Y 8.
- Titanium in deep Overworld deepslate, like Oritech platinum: rejected; the Nether puts titanium beside the netherite scrap that gates tier 4. No surveyed mod generates titanium in the Nether, so this is a deliberate departure.
- Tin as common as iron: rejected; Bronze needs more copper than tin, and surveyed mods put tin at indexes 48 to 164.

## Consequences

- RTech worldgen files for 26.3 go in `worldgen/feature/` with an inline config, not `worldgen/configured_feature/`.
- Overworld ores that should replace tuff target vanilla 26.3's `height_specific_ore_replaceables` tag, since tuff left `deepslate_ore_replaceables`.

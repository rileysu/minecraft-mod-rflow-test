# Climb a five-tier grounded metallurgy ladder

RTech's tiered tree (ADR 0009) needs a theme and a fixed set of tiers that every block, item, recipe and ore can name. RTech uses grounded metallurgy, meaning real alloys and new ores, over five tiers. Each tier's signature material is made in the previous tier's machines from an input that includes a vanilla gate material, and each tier adds at most one new ore.

| Tier | Signature material | Vanilla gate | New ore |
| --- | --- | --- | --- |
| 1 Bronze | Bronze (copper + tin), made in an unpowered bloomery | Iron ingot | Tin |
| 2 Steel | Steel (iron + carbon), made in a blast furnace multiblock | Redstone | None |
| 3 Invar | Invar (iron + nickel) | Diamond and Nether quartz | Nickel |
| 4 Titanium | Titanium alloy (titanium + iron) | Netherite scrap | Titanium |
| 5 Endsteel | Endsteel (titanium alloy + ender pearl), the one fictional alloy | Shulker shell | None |

## Considered Options

- Vanilla-native industry, with tech built from vanilla's own materials: rejected; it gives no clear ladder of materials to climb.
- Steam to electric: rejected; it puts a fluid system in tier 1.
- Sci-fi: rejected; it clashes with vanilla's look.
- Four tiers: rejected; it puts everything before diamonds in one tier, leaving the first playable version one tier deep.
- Six or more tiers: rejected; survey #24 marks long ladders as expert, and RTech aims at moderate complexity.
- Gating by a vanilla milestone alone, or by RTech's own material alone: rejected; the first lets RTech skip its own tiers, and the second lets RTech skip vanilla progression.
- No new ores, or a full ore set: rejected; real alloys need metals vanilla lacks, and a full set grows into a GregTech-style ore list.
- Tungsten carbide for tier 4: rejected by preference for titanium, which players read as a high tier on sight.
- Fictional alloys for tiers 4 and 5: rejected for tier 4 to keep the theme grounded, and accepted only for tier 5, where real metallurgy has no hook past vanilla's endgame.
- End stone, shulker shell alone or popped chorus fruit as Endsteel's End material: rejected; ender pearls are the usual End input in other mods' ender alloys (Ender IO, Thermal), and End farms supply them in bulk.
- Renaming Endsteel because Ender IO ships an End Steel: rejected; only packs with Ender IO show both, and a distinct tag stops unification merging them.
- Nether star or dragon's breath as tier 5's gate: rejected; a group would be stuck behind repeated boss fights, while shulker shells follow the dragon kill and can be farmed.

## Consequences

- Tin, nickel and titanium need worldgen, and their `c:ores/<metal>`, `c:raw_materials/<metal>` and `c:ingots/<metal>` tags (ADR 0008).
- Endsteel's ingot is tagged `c:ingots/endsteel`, not `c:ingots/end_steel`, so unification never merges it with Ender IO's End Steel.
- Tier 1 has no previous tier, so the bloomery is the one signature material machine built from vanilla materials alone.
- Renaming a tier or swapping a signature material after content exists means reworking that tier's recipes and the next tier's gate.

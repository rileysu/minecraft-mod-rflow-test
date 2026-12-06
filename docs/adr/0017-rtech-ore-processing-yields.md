# Multiply ore through a Crusher and an Ore Washer

RTech's tiers add ore doubling in tier 1 and multiplication past doubling with a reagent in tier 3 (ADR 0010), at moderate complexity. Ore goes through two machines, each giving dust that smelts 1 to 1 into ingots. The tier 1 Crusher gives 1.5 dust per raw ore. The tier 3 Ore Washer gives 3 with water, and its tier 4 recipe gives 4 with Sulfuric Acid, which the Ore Washer makes at tier 4 from Sulfur Dust and water (ADR 0016). An ore block yields 1.5 times a raw ore's yield, times the raw ores that block drops on average with no Fortune, so silk touch beats mining without Fortune and Fortune III beats silk touch for every ore. Fractions are chance outputs.

## Considered Options

- 2 dust per raw ore from the Crusher, with an ore block equal to one raw ore: rejected; research for #29 found 1.25 to 1.8 per raw ore in 7 of 8 mods, and ore blocks worth about 1.5 times raw ore in 7 of 8.
- A flat ore block yield for every metal: rejected; vanilla copper ore drops 2 to 5 raw copper, so silk-touched copper would yield less than mining it.
- Sulfur Dust fed straight into the Ore Washer at tier 3, with Blaze Powder at tier 4: rejected; no surveyed mod feeds sulfur to ore without making acid first, and the water then acid order follows Oritech.
- A ladder of 4 or 5 stages: rejected; survey #24 rates it expert.

## Consequences

- Each Overworld ore needs its own ore block recipes, scaled by its loot table's average drop with no Fortune.
- Every stage outputs dust directly, so RTech adds no crushed ore, clump or shard items.
- Byproducts and their chances are recipe data, set in #29's resolution and easy to change.

# Fuel later-tier generators with automatable chains

RTech is played with friends who leave bases running, and players' main complaints about tech mod fuel are fuel that burns too fast and fuel chains that use much of the energy they make. From tier 3 on, every generator accepts at least one fuel that can be produced with no player present, and each such fuel chain returns at least about 10 times the energy it costs to run. Tiers 1 and 2 may run on mined coal.

## Considered Options

- The same rule from tier 2: rejected; tier 1 and 2 generators burn coal, and an early automation requirement adds farm building before automation is a tier goal.
- A preference rather than a rule: rejected; ticket #29's resource processing needs a fixed constraint for the fuels it designs.
- Automation alone with no return floor: rejected; one reported IE biodiesel setup used about 1,600 RF/t to make 2,048 RF/t, and its player called the build wasted time.

## Consequences

- Tier 3 Boilers burn any item with a furnace burn time and lava, so vanilla kelp and bamboo farms and dripstone lava meet the rule with no RTech harvester.
- Charcoal is not automatable in vanilla without block-breaking exploits, so a fuel that depends on logs needs an RTech tree harvester to count.
- Every later-tier fuel recipe states its energy cost so the return floor can be checked.

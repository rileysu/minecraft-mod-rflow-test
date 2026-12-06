# Move energy losslessly with tier limits scaled by four

RTech's energy system needs one rule for how energy moves and one rule for how its numbers grow, so that every generator, cable and storage block across five tiers (ADR 0010) can be sized without a separate balance pass. Energy moves through cables with no loss and no failure, each cable tier caps the rate per connection, and each tier multiplies generator output, cable limit and storage capacity by 4 over the tier before it.

| Tier | Combustion generator | Cable limit per connection | Storage block |
| --- | --- | --- | --- |
| 1 Bronze | 20 FE/t | 128 FE/t | 100,000 FE |
| 2 Steel | 80 FE/t | 512 FE/t | 400,000 FE |
| 3 Invar | 320 FE/t | 2,048 FE/t | 1,600,000 FE |
| 4 Titanium | 1,280 FE/t | 8,192 FE/t | 6,400,000 FE |
| 5 Endsteel | 5,120 FE/t | 32,768 FE/t | 25,600,000 FE |

## Considered Options

- Loss over distance or cable burnout when over the limit: rejected; survey #24 marks both as expert, and RTech's moderate complexity (#21) means nothing punishes mistakes harshly.
- Cables that hold a buffer of energy: rejected; a hidden buffer gives players nothing to plan around and makes the network more than a graph of endpoints.
- ×8 per tier: rejected; it spans 4,096× from tier 1 to tier 5 against 256× at ×4, and reaches millions of FE per tick by tier 5.
- Numbers picked by hand per tier: rejected; tiers 3 to 5 stay at outline depth (ADR 0009), and a rule gives them numbers before they are designed.

## Consequences

- A player who overloads a cable gets a slower transfer, never a destroyed block, so cable tier is a throughput choice only.
- Cable networks store no energy, so a network's state is its set of connected `EnergyHandler` endpoints (ADR 0008).
- Changing the multiplier after content exists rescales every generator, cable, storage block and machine cost in every tier.

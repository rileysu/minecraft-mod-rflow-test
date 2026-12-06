# Limit RTech material forms to dusts, ingots, nuggets and blocks

Every RTech recipe names its inputs by form, so the set of forms fixes how all content is written. RTech adds dusts for the six ore metals (iron, copper, gold, tin, nickel, titanium) under `c:dusts/<metal>`, a raw ore, ingot, nugget and storage block for tin, nickel and titanium, and an ingot, nugget and storage block for each signature alloy. Its other materials are Sulfur Dust (`c:dusts/sulfur`), Coke, Creosote and Sulfuric Acid. It adds no plates, gears or alloy dusts.

## Considered Options

- Plates with a Press machine: rejected; NeoForge 26.3 defines no `c:plates` tag (#23), and plates add a machine and a recipe step that give the player no new decision.
- Alloy dusts: rejected; mixing them in a crafting grid would skip the Bloomery, Blast Furnace and Alloy Smelter that gate each tier (ADR 0010).

## Consequences

- Recipes that other mods would write with plates or gears use ingots instead.

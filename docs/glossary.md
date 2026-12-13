# RTech

RTech is a tech mod for Minecraft 26.3 built on NeoForge, written in Kotlin.

## Language

**RTech**:
A Kotlin NeoForge tech mod for Minecraft 26.3.
_Avoid_: minecraft-mod-rflow-test, create-minecraft-mod

**KotlinForForge**:
The Kotlin provider and library mod for NeoForge that registers `kotlinforforge`, supplies the Kotlin runtime, and provides Kotlin `@Mod` handling; RTech uses `modLoader="kotlinforforge"`, not NeoForge `javafml`.
_Avoid_: `net.neoforged.moddev.kotlin`, official NeoForge Kotlin provider, plain Kotlin `javafml`, `net.neoforged` Kotlin

**Test layer**:
One of RTech's four testing environments: pure Kotlin/JUnit, NeoForge-loaded JUnit, optional NeoForge testframework with an ephemeral server, and in-world GameTest.
_Avoid_: test level, test type

**GameTest**:
An automated in-world Minecraft test registered as a `GameTestInstance` and run by `GameTestServer`, through `RegisterGameTestsEvent` or optional NeoForge testframework annotations.
_Avoid_: gametest, game test, vanilla `@GameTest`

**Ephemeral test server**:
A `net.neoforged:testframework` `MinecraftServer` that loads datapack data without a usable world, used only for server-context JUnit tests.
_Avoid_: test server, JUnit server

**Tier**:
A stage of RTech's progression, entered by making its signature material in the previous tier's machines from an input that includes a vanilla gate material. Every RTech block, item and recipe belongs to the tier it first appears in, and a placed machine also has a current tier, which an Upgrade Kit raises.
_Avoid_: level, age, era, stage

**Signature material**:
The one alloy whose recipe gates a tier, made in the previous tier's machines, or in the bloomery for tier 1, which has no previous tier.
_Avoid_: tier material, gate alloy, key material

**Vanilla gate**:
The vanilla material that a tier's signature material recipe requires, so that a player reaches each tier only after the matching vanilla milestone.
_Avoid_: gate item, milestone, vanilla requirement


**Machine**:
An RTech block that processes materials, generates energy or pumps water and stores its own tier, which an Upgrade Kit raises in place up to the machine's top tier. A machine whose tier range is one tier, such as the Bloomery, Blast Furnace or Solar Panel, accepts no Upgrade Kit.
_Avoid_: device, block entity, tile

**Upgrade Kit**:
An item made from a tier's signature material that raises a placed machine one tier to that tier, keeping its contents, upgrades, side configuration and energy.
_Avoid_: tier upgrade, installer, frame, Upgrade

**Upgrade**:
A Speed Upgrade or Efficiency Upgrade item placed in a machine's upgrade slot, where a machine has one slot per tier above tier 1.
_Avoid_: augment, module, addon, card, Upgrade Kit

**Side configuration**:
The per-face setting of a tier 2 or higher machine that marks each face as None, Input, Output or Input and Output for each slot group or tank.
_Avoid_: side config, face config, IO config, reconfigurable sides

**Auto-output**:
The side configuration toggle that makes a machine push its outputs into the neighbour on each Output face.
_Avoid_: auto-eject, auto-push, ejector

**Redstone Control**:
The tier 2 or higher machine setting that makes a machine ignore redstone, run only with a redstone signal, or run only without one.
_Avoid_: redstone mode, redstone config

**Wrench**:
The RTech tool that toggles a single cable connection and rotates a machine.
_Avoid_: configurator, screwdriver, hammer

**Battery**:
A tiered RTech block that stores energy, one per tier, crafted from the previous tier's battery plus the tier's signature material, and keeping its stored energy when broken or crafted up.
_Avoid_: energy cell, accumulator, energy cube, capacitor

**Energy network**:
A set of connected RTech cables of any tier, with the blocks they touch, that moves energy from providers to consumers and holds none.
_Avoid_: grid, power net, cable network, Item Pipe

**Generator**:
An RTech machine that makes energy and pushes it into adjacent blocks, such as the Combustion Generator or Solar Panel.
_Avoid_: dynamo, engine, datagen generator, `DataProvider`

**Boiler**:
An RTech block that burns fuel to heat water into steam, either the single-block tier 3 Boiler or the tier 4 Large Boiler multiblock, whose steam rate is the lowest of its heat, water supply and size.
_Avoid_: furnace, firebox, steam generator

**Steam Engine**:
The tier 3 single-block generator that turns steam into energy.
_Avoid_: steam generator, steam dynamo, small turbine

**Steam Turbine**:
The tier 4 generator that turns steam into energy at tier 4 output, raised to tier 5 output by an Endsteel upgrade.
_Avoid_: large steam engine, turbine generator, dynamo

**Bloomery**:
The unpowered tier 1 machine that burns furnace fuel to make Bronze from copper, tin and an iron nugget, before the player has any energy.
_Avoid_: alloy furnace, primitive smelter, Alloy Smelter

**Crusher**:
The tier 1 machine that grinds raw ore or an ore block into dust, the first stage of ore processing.
_Avoid_: pulverizer, macerator, grinder, SAG mill

**Ore Washer**:
The tier 3 machine that turns raw ore or an ore block into more dust than the Crusher by consuming a reagent, and from tier 4 also makes Sulfuric Acid.
_Avoid_: ore purifier, chemical bath, leaching vat, ore refinery

**Reagent**:
An input that an ore processing recipe consumes to raise its yield, without becoming part of the output, such as water or Sulfuric Acid in the Ore Washer.
_Avoid_: catalyst, additive, chemical

**Byproduct**:
A secondary output that an ore processing recipe gives only at a chance, usually another metal's dust.
_Avoid_: secondary output, bonus output, side product

**Coke Oven**:
The unpowered tier 2 multiblock that turns coal into Coke and logs into charcoal, each with Creosote.
_Avoid_: pyrolyzer, coking oven, charcoal pit

**Material**:
A substance RTech makes forms of, such as tin, Bronze or Coke, with exactly one Palette.
_Avoid_: metal, resource, element

**Form**:
The shape a material takes as one item or block, such as dust, ingot, nugget, raw ore, raw block, storage block or ore, with one Texture template.
_Avoid_: shape, variant, item type

**Texture template**:
A hand-drawn grayscale RTech texture for one form, such as ingot, dust or ore overlay, that datagen colours with each material's Palette to make that form's texture for every material.
_Avoid_: base texture, mask, greyscale sprite

**Palette**:
The five shades, darkest to lightest, defined once in code for one RTech material, and the only colours any texture of that material uses.
_Avoid_: colour scheme, tint, colour ramp

**Powered tool**:
An RTech tool that stores energy and spends a fixed amount per block or mob it acts on, and goes weak rather than breaking when empty, being the Drill, Chainsaw, Power Shovel, Tiller, Chainblade or Multitool.
_Avoid_: electric tool, energy tool, flux tool, the Wrench

**Area mode**:
A powered tool setting, unlocked by the tool's tier and cycled with sneak and use, that makes one action hit every block or mob in a pattern such as 3×3, 5×5 or a vein.
_Avoid_: AoE, mining mode, Efficiency, sweep

**Multitool**:
The tier 5 powered tool crafted from all five Endsteel powered tools, which does the job of each of them.
_Avoid_: omnitool, combined tool, paxel

**Charging Pad**:
The tier 4 block that charges the powered tools of a player standing on it.
_Avoid_: charger, charging station, wireless charger, Battery charge slot

**Item Pipe**:
The tier 2 RTech block that carries items instantly from a sender, such as a machine's Auto-output or a hopper, to the connected blocks that accept them, and never pulls or holds items.
_Avoid_: conduit, duct, transporter, cable

**Fluid Pipe**:
The tier 3 RTech block that carries fluids instantly from a sender to the connected blocks that accept them, and never pulls or holds fluid.
_Avoid_: fluid conduit, fluiduct, mechanical pipe, cable

**Pump**:
The unpowered tier 3 machine that pushes water at a fixed rate from 2 or more adjacent infinite water sources without removing them.
_Avoid_: water generator, aqueous accumulator, fluid collector

**Casing**:
The crafting part made from a tier's signature material that every machine and Upgrade Kit of that tier is crafted around, such as the Bronze Casing or Steel Casing.
_Avoid_: machine frame, hull, chassis, the casing texture of a machine's art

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
A stage of RTech's progression, entered by making its signature material in the previous tier's machines from an input that includes a vanilla gate material. Every RTech block, item and recipe belongs to exactly one tier.
_Avoid_: level, age, era, stage

**Signature material**:
The one alloy whose recipe gates a tier, made in the previous tier's machines, or in the bloomery for tier 1, which has no previous tier.
_Avoid_: tier material, gate alloy, key material

**Vanilla gate**:
The vanilla material that a tier's signature material recipe requires, so that a player reaches each tier only after the matching vanilla milestone.
_Avoid_: gate item, milestone, vanilla requirement

**Battery**:
A tiered RTech block that stores energy, one per tier, crafted from the previous tier's battery plus the tier's signature material, and keeping its stored energy when broken or crafted up.
_Avoid_: energy cell, accumulator, energy cube, capacitor

**Boiler**:
An RTech block that burns fuel to heat water into steam, either the single-block tier 3 Boiler or the tier 4 Large Boiler multiblock, whose steam rate is the lowest of its heat, water supply and size.
_Avoid_: furnace, firebox, steam generator

**Steam Engine**:
The tier 3 single-block generator that turns steam into energy.
_Avoid_: steam generator, steam dynamo, small turbine

**Steam Turbine**:
The tier 4 generator that turns steam into energy at tier 4 output, raised to tier 5 output by an Endsteel upgrade.
_Avoid_: large steam engine, turbine generator, dynamo

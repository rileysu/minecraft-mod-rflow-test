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

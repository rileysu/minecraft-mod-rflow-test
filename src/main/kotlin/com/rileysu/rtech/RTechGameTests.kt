package com.rileysu.rtech

import com.rileysu.rtech.energy.CableGameTests
import com.rileysu.rtech.machine.BatteryGameTests
import com.rileysu.rtech.machine.BloomeryGameTests
import com.rileysu.rtech.machine.CrusherGameTests
import com.rileysu.rtech.machine.MachineGameTests
import com.rileysu.rtech.machine.MachineMenuGameTests
import com.rileysu.rtech.material.BronzeGameTests
import com.rileysu.rtech.material.TinGameTests
import com.rileysu.rtech.recipe.RecipeSyncGameTests
import com.rileysu.rtech.tool.WrenchGameTests
import java.util.function.Consumer
import java.util.function.Supplier
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.FunctionGameTestInstance
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.gametest.framework.TestData
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.world.level.block.Blocks
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.event.RegisterGameTestsEvent
import net.neoforged.neoforge.registries.RegisterEvent

/** One in-world GameTest: [body] runs against an empty 1x1x1 structure and ends by calling `helper.succeed()`. */
data class RTechGameTest(val name: String, val maxTicks: Int, val body: Consumer<GameTestHelper>) {
    val id: Identifier = Identifier.fromNamespaceAndPath(RTech.MOD_ID, name)
    val function: ResourceKey<Consumer<GameTestHelper>> = ResourceKey.create(Registries.TEST_FUNCTION, id)
}

/** RTech in-world GameTests (ADR 0007). Lives in main sources; registration runs on the mod event bus. */
class RTechGameTests {
    /** Static mod event bus subscriber reached by `@EventBusSubscriber`. */
    @EventBusSubscriber(modid = RTech.MOD_ID)
    companion object {
        /** Empty test environment owned by `rtech`, no definitions applied. */
        private val EMPTY_ENVIRONMENT: Identifier = Identifier.fromNamespaceAndPath(RTech.MOD_ID, "empty")

        /** Vanilla `minecraft:empty` structure: a 1x1x1 air block at the origin. */
        private val MINECRAFT_EMPTY: Identifier = Identifier.withDefaultNamespace("empty")

        /** Ticks allowed for the smoke test; enough for the assertion to run on the first tick. */
        private const val SMOKE_TICKS = 100

        /** Ticks to settle structure placement before a test starts counting. */
        private const val SETUP_TICKS = 1

        /** Every test must pass for the run to succeed. */
        private const val REQUIRED = true

        /** Asserts the placed `minecraft:empty` structure is air at the origin, then succeeds. */
        private val SMOKE = RTechGameTest("smoke", SMOKE_TICKS) { helper ->
            helper.assertBlockPresent(Blocks.AIR, BlockPos.ZERO)
            helper.succeed()
        }

        /** Every RTech GameTest. Each feature adds its tests here. */
        private val ALL: List<RTechGameTest> = listOf(SMOKE) + MachineGameTests.ALL + BatteryGameTests.ALL + MachineMenuGameTests.ALL + CableGameTests.ALL + WrenchGameTests.ALL + TinGameTests.ALL + BronzeGameTests.ALL + BloomeryGameTests.ALL + CrusherGameTests.ALL + RecipeSyncGameTests.ALL

        /** Registers each test function in the game test function registry. */
        @JvmStatic
        @SubscribeEvent
        fun registerTestFunctions(event: RegisterEvent) {
            ALL.forEach { test ->
                event.register(Registries.TEST_FUNCTION, test.id, Supplier { test.body })
            }
        }

        /** Registers each test instance with the shared empty environment. */
        @JvmStatic
        @SubscribeEvent
        fun registerGameTests(event: RegisterGameTestsEvent) {
            val environment = event.registerEnvironment(EMPTY_ENVIRONMENT)
            ALL.forEach { test ->
                event.registerTest(
                    test.id,
                    FunctionGameTestInstance(
                        test.function,
                        TestData(environment, MINECRAFT_EMPTY, test.maxTicks, SETUP_TICKS, REQUIRED),
                    ),
                )
            }
        }
    }
}

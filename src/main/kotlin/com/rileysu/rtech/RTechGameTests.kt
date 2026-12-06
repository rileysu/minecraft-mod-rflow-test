package com.rileysu.rtech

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

/** RTech in-world GameTests (ADR 0007). Lives in main sources; registration runs on the mod event bus. */
class RTechGameTests {
    /** Static mod event bus subscriber reached by `@EventBusSubscriber`. */
    @EventBusSubscriber(modid = RTech.MOD_ID)
    companion object {
        /** Empty test environment owned by `rtech`, no definitions applied. */
        private val EMPTY_ENVIRONMENT: Identifier = Identifier.fromNamespaceAndPath(RTech.MOD_ID, "empty")

        /** Smoke test instance and test function share the `rtech:smoke` key. */
        private val SMOKE_TEST: Identifier = Identifier.fromNamespaceAndPath(RTech.MOD_ID, "smoke")

        /** Vanilla `minecraft:empty` structure: a 1x1x1 air block at the origin. */
        private val MINECRAFT_EMPTY: Identifier = Identifier.withDefaultNamespace("empty")

        /** Key of the smoke test function in the `minecraft:test_function` registry. */
        private val SMOKE_TEST_FUNCTION: ResourceKey<Consumer<GameTestHelper>> =
            ResourceKey.create(Registries.TEST_FUNCTION, SMOKE_TEST)

        /** Ticks allowed before the test fails; enough for the assertion to run on the first tick. */
        private const val MAX_TICKS = 100

        /** Ticks to settle structure placement before the test starts counting. */
        private const val SETUP_TICKS = 1

        /** The smoke test must pass for the run to succeed. */
        private const val REQUIRED = true

        /** Asserts the placed `minecraft:empty` structure is air at the origin, then succeeds. */
        @JvmStatic
        fun smokeTest(helper: GameTestHelper) {
            helper.assertBlockPresent(Blocks.AIR, BlockPos.ZERO)
            helper.succeed()
        }

        /** Registers the `rtech:smoke` test function in the game test function registry. */
        @JvmStatic
        @SubscribeEvent
        fun registerTestFunction(event: RegisterEvent) {
            event.register(Registries.TEST_FUNCTION, SMOKE_TEST, Supplier { Consumer(RTechGameTests::smokeTest) })
        }

        /** Registers the `rtech:smoke` test instance with its own empty environment. */
        @JvmStatic
        @SubscribeEvent
        fun registerGameTests(event: RegisterGameTestsEvent) {
            val environment = event.registerEnvironment(EMPTY_ENVIRONMENT)
            event.registerTest(
                SMOKE_TEST,
                FunctionGameTestInstance(
                    SMOKE_TEST_FUNCTION,
                    TestData(
                        environment,
                        MINECRAFT_EMPTY,
                        MAX_TICKS,
                        SETUP_TICKS,
                        REQUIRED,
                    ),
                ),
            )
        }
    }
}

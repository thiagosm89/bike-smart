package com.appbike.painel.ftms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutEngineTest {
    @Test
    fun advancesBlocksAndFinishes() {
        val workout = Workout(
            id = "t",
            name = "Teste",
            steps = listOf(
                WorkoutStep("a", "Leve", 2, 6),
                WorkoutStep("b", "Forte", 2, 20),
            ),
        )
        val engine = WorkoutEngine(workout)
        engine.start()
        assertEquals(6, engine.currentStep!!.level)
        assertFalse(engine.tick(1_500))
        assertEquals(0, engine.stepIndex)
        assertTrue(engine.tick(500))
        assertEquals(1, engine.stepIndex)
        assertEquals(20, engine.currentStep!!.level)
        assertTrue(engine.tick(2_000))
        assertTrue(engine.finished)
        assertFalse(engine.running)
    }

    @Test
    fun pauseHoldsTheClock() {
        val workout = Workout(
            id = "t",
            name = "Teste",
            steps = listOf(WorkoutStep("a", "Bloco", 10, 8)),
        )
        val engine = WorkoutEngine(workout)
        engine.start()
        engine.tick(1_000)
        engine.pause()
        assertFalse(engine.tick(5_000))
        assertEquals(1_000, engine.elapsedInStepMs)
        engine.resume()
        engine.tick(500)
        assertEquals(1_500, engine.elapsedInStepMs)
    }

    @Test
    fun aLongTickSkipsFinishedBlocks() {
        val workout = Workout(
            id = "t",
            name = "Teste",
            steps = listOf(
                WorkoutStep("a", "Um", 2, 4),
                WorkoutStep("b", "Dois", 2, 8),
            ),
        )
        val engine = WorkoutEngine(workout)
        engine.start()
        assertTrue(engine.tick(5_000))
        assertTrue(engine.finished)
    }
}

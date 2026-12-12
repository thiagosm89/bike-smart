package com.appbike.painel.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutChartTest {
    @Test
    fun loadFillsOnlyUpToTheCurrentStep() {
        assertEquals(1f, stepLoadFraction(0, 1, 500, 1_000, false), 0.001f)
        assertEquals(0.5f, stepLoadFraction(1, 1, 500, 1_000, false), 0.001f)
        assertEquals(0f, stepLoadFraction(2, 1, 500, 1_000, false), 0.001f)
    }

    @Test
    fun loadStaysEmptyBeforeTheWorkoutStarts() {
        assertEquals(0f, stepLoadFraction(0, -1, 0, 1_000, false), 0.001f)
    }

    @Test
    fun finishedWorkoutFillsEveryCompletedStep() {
        assertEquals(1f, stepLoadFraction(0, 2, 1_000, 1_000, true), 0.001f)
        assertEquals(1f, stepLoadFraction(2, 2, 1_000, 1_000, true), 0.001f)
        assertEquals(0f, stepLoadFraction(3, 2, 0, 1_000, true), 0.001f)
    }
}

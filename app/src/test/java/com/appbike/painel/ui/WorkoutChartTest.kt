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
    fun shifterAboveThePlanIsAPositiveGap() {
        assertEquals(3, planDelta(planned = 10, reported = 13, target = 10))
        assertEquals("+3 acima", planDeltaLabel(3))
    }

    @Test
    fun shifterBelowThePlanIsANegativeGap() {
        assertEquals(-2, planDelta(planned = 10, reported = 8, target = 10))
        assertEquals("2 abaixo", planDeltaLabel(-2))
    }

    @Test
    fun matchingLevelHasNoGap() {
        assertEquals(0, planDelta(planned = 10, reported = 10, target = 10))
        assertEquals(null, planDeltaLabel(0))
    }

    @Test
    fun screenCommandShowsBeforeTheBikeConfirms() {
        assertEquals(2, planDelta(planned = 10, reported = 10, target = 12))
    }

    @Test
    fun finishedWorkoutFillsEveryCompletedStep() {
        assertEquals(1f, stepLoadFraction(0, 2, 1_000, 1_000, true), 0.001f)
        assertEquals(1f, stepLoadFraction(2, 2, 1_000, 1_000, true), 0.001f)
        assertEquals(0f, stepLoadFraction(3, 2, 0, 1_000, true), 0.001f)
    }
}

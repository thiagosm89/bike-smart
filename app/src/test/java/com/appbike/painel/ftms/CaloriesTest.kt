package com.appbike.painel.ftms

import com.appbike.painel.data.Rider
import com.appbike.painel.data.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CaloriesTest {
    @Test
    fun usesBodyWeightWhenTheRiderIsKnown() {
        val kcal = rideCaloriesKcal(watts = 150, elapsedSec = 60.0, weightKg = 80.0)
        assertEquals(10.9, kcal, 0.2)
    }

    @Test
    fun fallsBackToPowerWhenWeightIsMissing() {
        val kcal = rideCaloriesKcal(watts = 100, elapsedSec = 10.0, weightKg = null)
        assertEquals(1.0, kcal, 0.001)
    }

    @Test
    fun basalIsHigherForTheSameBodyWhenMale() {
        val female = sample(Sex.FEMININO)
        val male = sample(Sex.MASCULINO)
        assertTrue(basalKcal(male, 2026) > basalKcal(female, 2026))
    }

    private fun sample(sex: Sex) = Rider(
        id = "1",
        name = "Ana",
        sex = sex,
        birthYear = 1990,
        weightKg = 80.0,
        heightCm = 170,
        goalWeightKg = 72.0,
    )
}

package com.appbike.painel.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class PerformanceTest {
    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 12, 11)

    @Test
    fun sameDayRidesAddUpAndEmptyDaysStay() {
        val rides = listOf(
            sample("a", today, 10.0, 2.0, 60_000),
            sample("b", today, 5.5, 1.0, 30_000),
            sample("c", today.minusDays(20), 99.0, 9.0, 90_000),
        )
        val bars = performanceBars(rides, PerformanceSpan.DIA, today, zone)
        assertEquals(14, bars.size)
        assertEquals(0, bars.first().sessions)
        assertEquals(2, bars.last().sessions)
        assertEquals(15.5, bars.last().calories, 0.01)
        assertEquals(3.0, bars.last().distanceKm, 0.01)
    }

    @Test
    fun weekStartsOnMonday() {
        val monday = LocalDate.of(2026, 12, 7)
        val rides = listOf(sample("a", monday, 8.0, 1.0, 120_000))
        val bars = performanceBars(rides, PerformanceSpan.SEMANA, today, zone)
        assertEquals(8, bars.size)
        assertEquals("07/12", bars.last().label)
        assertEquals(8.0, bars.last().calories, 0.01)
        assertEquals(2.0, bars.last().value(PerformanceMetric.TEMPO), 0.01)
    }

    @Test
    fun monthBucketKeepsSixMonths() {
        val rides = listOf(sample("a", LocalDate.of(2026, 12, 2), 4.0, 0.5, 10_000))
        val bars = performanceBars(rides, PerformanceSpan.MES, today, zone)
        assertEquals(6, bars.size)
        assertEquals("Dez", bars.last().label)
        assertEquals(1, bars.last().sessions)
        assertEquals(0, bars[bars.lastIndex - 1].sessions)
    }

    private fun sample(id: String, day: LocalDate, kcal: Double, km: Double, durationMs: Long) = RideRecord(
        id = id,
        riderId = "pessoa",
        startedAtMs = day.atStartOfDay(zone).toInstant().toEpochMilli(),
        durationMs = durationMs,
        distanceKm = km,
        calories = kcal,
        avgSpeedKmh = 20.0,
        avgPowerW = 100,
        avgCadence = 80,
        title = "Livre",
    )
}

package com.appbike.painel.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

enum class PerformanceSpan(val label: String) {
    DIA("Diário"),
    SEMANA("Semanal"),
    MES("Mensal"),
}

enum class PerformanceMetric(val label: String, val unit: String) {
    CALORIAS("Calorias", "kcal"),
    DISTANCIA("Distância", "km"),
    TEMPO("Tempo", "min"),
}

data class PerformanceBar(
    val label: String,
    val calories: Double,
    val distanceKm: Double,
    val durationMs: Long,
    val sessions: Int,
) {
    fun value(metric: PerformanceMetric): Double = when (metric) {
        PerformanceMetric.CALORIAS -> calories
        PerformanceMetric.DISTANCIA -> distanceKm
        PerformanceMetric.TEMPO -> durationMs / 60_000.0
    }
}

private val locale: Locale = Locale.forLanguageTag("pt-BR")
private val dayLabel: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM", locale)
private val monthLabel: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM", locale)

/**
 * Barras do período, incluindo dias, semanas ou meses sem pedal.
 * Diário: 14 dias até hoje. Semanal: 8 semanas começando na segunda. Mensal: 6 meses.
 */
fun performanceBars(
    rides: List<RideRecord>,
    span: PerformanceSpan,
    today: LocalDate = LocalDate.now(),
    zone: ZoneId = ZoneId.systemDefault(),
): List<PerformanceBar> {
    val slots = slots(span, today)
    return slots.map { slot ->
        val inside = rides.filter { ride ->
            val day = Instant.ofEpochMilli(ride.startedAtMs).atZone(zone).toLocalDate()
            !day.isBefore(slot.start) && day.isBefore(slot.end)
        }
        PerformanceBar(
            label = slot.label,
            calories = inside.sumOf { it.calories },
            distanceKm = inside.sumOf { it.distanceKm },
            durationMs = inside.sumOf { it.durationMs },
            sessions = inside.size,
        )
    }
}

private data class Slot(val start: LocalDate, val end: LocalDate, val label: String)

private fun slots(span: PerformanceSpan, today: LocalDate): List<Slot> = when (span) {
    PerformanceSpan.DIA -> (0 until 14).map { index ->
        val start = today.minusDays((13 - index).toLong())
        Slot(start, start.plusDays(1), dayLabel.format(start))
    }
    PerformanceSpan.SEMANA -> {
        val thisWeek = today.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        (0 until 8).map { index ->
            val start = thisWeek.minusWeeks((7 - index).toLong())
            Slot(start, start.plusWeeks(1), dayLabel.format(start))
        }
    }
    PerformanceSpan.MES -> {
        val thisMonth = today.withDayOfMonth(1)
        (0 until 6).map { index ->
            val start = thisMonth.minusMonths((5 - index).toLong())
            Slot(
                start,
                start.plusMonths(1),
                monthLabel.format(start).replace(".", "").replaceFirstChar { it.titlecase(locale) },
            )
        }
    }
}

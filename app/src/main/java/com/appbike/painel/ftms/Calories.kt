package com.appbike.painel.ftms

import com.appbike.painel.data.Rider
import com.appbike.painel.data.Sex
import java.time.Year

/**
 * Gasto do pedal em kcal.
 * Com o peso da pessoa, usa a equação da esteira ergométrica de pernas do ACSM:
 * VO2 = 10,8 × watts / kg + 7, e 5 kcal por litro de oxigênio.
 * Sem o peso, usa a potência mecânica com rendimento de cerca de 24%.
 */
fun rideCaloriesKcal(watts: Int, elapsedSec: Double, weightKg: Double?): Double {
    if (watts <= 0 || elapsedSec <= 0.0) return 0.0
    val minutes = elapsedSec / 60.0
    return if (weightKg != null && weightKg > 0.0) {
        val vo2 = (10.8 * watts / weightKg) + 7.0
        vo2 * weightKg * 5.0 / 1000.0 * minutes
    } else {
        watts * elapsedSec / 1000.0
    }
}

fun ageYears(birthYear: Int, todayYear: Int = Year.now().value): Int =
    (todayYear - birthYear).coerceAtLeast(0)

/** Metabolismo basal em kcal/dia, Mifflin-St Jeor. Serve de referência para o emagrecimento. */
fun basalKcal(rider: Rider, todayYear: Int = Year.now().value): Int {
    val age = ageYears(rider.birthYear, todayYear).coerceAtLeast(1)
    val base = 10.0 * rider.weightKg + 6.25 * rider.heightCm - 5.0 * age
    val sexAdjust = if (rider.sex == Sex.MASCULINO) 5.0 else -161.0
    return (base + sexAdjust).toInt().coerceAtLeast(0)
}

package com.appbike.painel.data

enum class Sex(val label: String) {
    FEMININO("Feminino"),
    MASCULINO("Masculino"),
}

data class Rider(
    val id: String,
    val name: String,
    val sex: Sex,
    val birthYear: Int,
    val weightKg: Double,
    val heightCm: Int,
    val goalWeightKg: Double,
)

data class RideRecord(
    val id: String,
    val riderId: String,
    val startedAtMs: Long,
    val durationMs: Long,
    val distanceKm: Double,
    val calories: Double,
    val avgSpeedKmh: Double,
    val avgPowerW: Int,
    val avgCadence: Int,
    val title: String,
)

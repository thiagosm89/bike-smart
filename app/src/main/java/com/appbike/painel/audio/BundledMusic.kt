package com.appbike.painel.audio

/**
 * Faixas de treino incluídas no app.
 * Música de Kevin MacLeod (incompetech.com), licença Creative Commons BY 4.0.
 * https://creativecommons.org/licenses/by/4.0/
 */
object BundledMusic {
    private const val PKG = "com.appbike.painel"

    val tracks: List<RideTrack> = listOf(
        track("ride_full_on", "Full On · 128 bpm"),
        track("ride_movement", "Movement Proposition · 126 bpm"),
        track("ride_chase", "Chase · 148 bpm"),
        track("ride_volatile", "Volatile Reaction · 155 bpm"),
        track("ride_neon", "Neon Laser Horizon · 160 bpm"),
    )

    const val CREDIT = "Kevin MacLeod (incompetech.com), licença CC BY 4.0"

    private fun track(rawName: String, title: String) =
        RideTrack("android.resource://$PKG/raw/$rawName", title)
}

package com.appbike.painel.ftms

fun defaultWorkouts(): List<Workout> = listOf(
    intervalado(),
    subidas(),
    piramide(),
    constante(),
)

private fun step(id: String, name: String, durationSec: Int, level: Int) =
    WorkoutStep(id = id, name = name, durationSec = durationSec, level = level)

private fun intervalado(): Workout {
    val steps = mutableListOf(
        step("intervalado-aquece", "Aquecimento", 4 * 60, 5),
    )
    repeat(6) { index ->
        val n = index + 1
        steps += step("intervalado-tiro-$n", "Tiro $n", 45, 22)
        steps += step("intervalado-rec-$n", "Recuperação $n", 75, 8)
    }
    steps += step("intervalado-calma", "Volta à calma", 3 * 60, 4)
    return Workout(id = "preset-intervalado", name = "Intervalado 6 tiros", steps = steps)
}

private fun subidas(): Workout = Workout(
    id = "preset-subidas",
    name = "Subidas",
    steps = listOf(
        step("subida-plano", "Plano", 3 * 60, 6),
        step("subida-leve", "Subida leve", 3 * 60, 12),
        step("subida-media", "Subida", 3 * 60, 18),
        step("subida-forte", "Subida forte", 2 * 60, 26),
        step("subida-desce", "Alívio", 2 * 60, 8),
        step("subida-final", "Subida final", 2 * 60, 22),
        step("subida-solta", "Solta", 3 * 60, 5),
    ),
)

private fun piramide(): Workout = Workout(
    id = "preset-piramide",
    name = "Pirâmide",
    steps = listOf(6, 10, 14, 18, 22, 18, 14, 10, 6).mapIndexed { index, level ->
        step("piramide-$index", "Nível $level", 2 * 60, level)
    },
)

private fun constante(): Workout = Workout(
    id = "preset-constante",
    name = "Ritmo constante",
    steps = listOf(
        step("constante-ritmo", "Ritmo", 20 * 60, 10),
    ),
)

fun pesoQualidade(level: Int, maxLevel: Int): String {
    val span = maxLevel.coerceAtLeast(1)
    val ratio = level.toFloat() / span
    return when {
        ratio < 0.26f -> "leve"
        ratio < 0.51f -> "moderado"
        ratio < 0.76f -> "pesado"
        else -> "muito pesado"
    }
}

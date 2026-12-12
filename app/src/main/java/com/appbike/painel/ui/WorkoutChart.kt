package com.appbike.painel.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appbike.painel.ftms.Workout
import com.appbike.painel.ui.theme.BikeColors

/** Diferença entre o peso que a bike está usando e o bloco planejado. Positivo = acima. */
fun planDelta(planned: Int, reported: Int?, target: Int?): Int {
    val actual = when {
        reported != null && reported != planned -> reported
        target != null && target != planned -> target
        else -> planned
    }
    return actual - planned
}

fun planDeltaLabel(delta: Int): String? = when {
    delta > 0 -> "+$delta acima"
    delta < 0 -> "${-delta} abaixo"
    else -> null
}

fun stepLoadFraction(
    index: Int,
    currentIndex: Int,
    elapsedInStepMs: Long,
    stepDurationMs: Long,
    finished: Boolean,
): Float {
    if (finished) return if (index <= currentIndex) 1f else 0f
    if (currentIndex < 0 || index > currentIndex) return 0f
    if (index < currentIndex) return 1f
    if (stepDurationMs <= 0L) return 0f
    return (elapsedInStepMs.toFloat() / stepDurationMs).coerceIn(0f, 1f)
}

@Composable
fun WorkoutProfileChart(
    workout: Workout,
    active: ActiveWorkout?,
    reportedLevel: Int? = null,
    targetLevel: Int? = null,
    barHeight: Dp = 112.dp,
) {
    if (workout.steps.isEmpty()) return
    val currentIndex = active?.stepIndex ?: -1
    val finished = active?.finished == true
    val currentStep = workout.steps.getOrNull(currentIndex)
    val delta = if (currentStep != null && active != null && !finished) {
        planDelta(currentStep.level, reportedLevel, targetLevel)
    } else {
        0
    }
    val peak = maxOf(
        workout.steps.maxOf { it.level },
        (currentStep?.level ?: 0) + delta.coerceAtLeast(0),
    ).coerceAtLeast(1)
    CardBlock {
        Text("PERCURSO DO TREINO", color = BikeColors.muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text(workout.name, color = BikeColors.text, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        val gap = planDeltaLabel(delta)
        if (gap != null) {
            Text(
                "Borboleta $gap do bloco planejado",
                color = if (delta > 0) BikeColors.danger else BikeColors.mint,
                fontWeight = FontWeight.Bold,
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            workout.steps.forEachIndexed { index, step ->
                val current = active != null && index == currentIndex && !finished
                val load = stepLoadFraction(
                    index = index,
                    currentIndex = currentIndex,
                    elapsedInStepMs = if (current || (finished && index == currentIndex)) active?.elapsedInStepMs ?: 0L else 0L,
                    stepDurationMs = step.durationSec * 1000L,
                    finished = finished,
                )
                val stepDelta = if (current) delta else 0
                val barColor = when {
                    current && stepDelta > 0 -> BikeColors.danger
                    current && stepDelta < 0 -> BikeColors.mint
                    current -> BikeColors.lime
                    index < currentIndex || (finished && index <= currentIndex) -> BikeColors.mint
                    else -> BikeColors.card2
                }
                val drawnLevel = if (current) step.level + stepDelta else step.level
                Column(
                    Modifier.weight(step.durationSec.coerceAtLeast(1).toFloat()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        planDeltaLabel(stepDelta) ?: step.level.toString(),
                        color = when {
                            current && stepDelta > 0 -> BikeColors.danger
                            current && stepDelta < 0 -> BikeColors.mint
                            current -> BikeColors.lime
                            else -> BikeColors.muted
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(barHeight),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .fillMaxHeight((drawnLevel.coerceAtLeast(1) / peak.toFloat()).coerceIn(0.08f, 1f))
                                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                .background(barColor)
                                .then(
                                    if (current) {
                                        Modifier.border(2.dp, BikeColors.text, RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                    } else {
                                        Modifier
                                    },
                                ),
                        )
                    }
                    LoadTrack(load = load, active = current)
                    Text(
                        step.name,
                        color = if (current) BikeColors.text else BikeColors.muted,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        formatClock(step.durationSec * 1000L),
                        color = BikeColors.muted,
                        fontSize = 10.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadTrack(load: Float, active: Boolean) {
    Box(
        Modifier
            .padding(top = 6.dp, bottom = 4.dp)
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (active) BikeColors.line else BikeColors.bg),
    ) {
        if (load > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(load.coerceIn(0.01f, 1f))
                    .fillMaxHeight()
                    .background(if (active) BikeColors.amber else BikeColors.mint),
            )
        }
    }
}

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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appbike.painel.ftms.Workout
import com.appbike.painel.ui.theme.BikeColors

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
fun WorkoutProfileChart(workout: Workout, active: ActiveWorkout?) {
    if (workout.steps.isEmpty()) return
    val peak = workout.steps.maxOf { it.level }.coerceAtLeast(1)
    val currentIndex = active?.stepIndex ?: -1
    val finished = active?.finished == true
    CardBlock {
        Text("PERCURSO DO TREINO", color = BikeColors.muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text(workout.name, color = BikeColors.text, fontWeight = FontWeight.Bold, fontSize = 20.sp)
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
                val barColor = when {
                    current -> BikeColors.lime
                    index < currentIndex || (finished && index <= currentIndex) -> BikeColors.mint
                    else -> BikeColors.card2
                }
                Column(
                    Modifier.weight(step.durationSec.coerceAtLeast(1).toFloat()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        step.level.toString(),
                        color = if (current) BikeColors.lime else BikeColors.muted,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(112.dp),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .fillMaxHeight((step.level / peak.toFloat()).coerceIn(0.08f, 1f))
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

package com.appbike.painel.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appbike.painel.ui.theme.BikeColors

@Composable
fun WorkoutRideScreen(state: DashState, viewModel: BikeViewModel) {
    val workout = state.ridePlan?.takeIf { it.id == state.active?.workoutId }
        ?: state.workouts.firstOrNull { it.id == (state.active?.workoutId ?: state.selectedWorkoutId) }
    val active = state.active
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppMenu(state, viewModel) {
            Text("Treino em barras", color = BikeColors.text, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        }
        if (workout != null && workout.steps.isNotEmpty()) {
            WorkoutProfileChart(
                workout = workout,
                active = active,
                reportedLevel = state.reportedLevel,
                targetLevel = state.targetLevel,
                barHeight = 168.dp,
            )
        } else {
            CardBlock {
                Text("Nenhum treino escolhido", color = BikeColors.text, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                Text("Monte os blocos e volte para ver o percurso.", color = BikeColors.muted)
                PrimaryButton(Modifier, "Abrir lista") { viewModel.openWorkouts() }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuietStat(Modifier.weight(1f), "Velocidade", "${formatNumber(state.speedKmh)} km/h")
            QuietStat(Modifier.weight(1f), "Cadência", "${formatNumber(state.cadenceRpm, 0)} rpm")
            QuietStat(Modifier.weight(1f), "Potência", "${formatInt(state.powerW)} W")
            QuietStat(Modifier.weight(1f), "Calorias", "${formatNumber(state.caloriesKcal, 1)} kcal")
        }
        WorkoutControls(state, viewModel)
        GearNudge(state, viewModel)
        MusicCard(state, viewModel)
    }
}

@Composable
private fun QuietStat(modifier: Modifier, label: String, value: String) {
    CardBlock(modifier) {
        Text(label, color = BikeColors.muted, fontSize = 12.sp)
        Text(value, color = BikeColors.text, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
    }
}

@Composable
private fun WorkoutControls(state: DashState, viewModel: BikeViewModel) {
    val active = state.active
    val selected = state.workouts.firstOrNull { it.id == state.selectedWorkoutId }
    CardBlock {
        if (active == null) {
            Text(selected?.name ?: "Escolha um treino", color = BikeColors.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(
                if (selected == null) "A lista fica no botão ao lado do percurso."
                else "${selected.steps.size} blocos · ${formatClock(selected.totalSec * 1000L)}",
                color = BikeColors.muted,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(Modifier.weight(1f), "Iniciar treino") { viewModel.startSelectedWorkout() }
                TonalButton("Trocar") { viewModel.openWorkouts() }
            }
        } else {
            Text(active.stepName, color = BikeColors.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            val caption = when {
                active.finished -> "Treino concluído"
                active.paused -> "Pausado · bloco ${active.stepIndex + 1} de ${active.stepCount}"
                else -> "Bloco ${active.stepIndex + 1} de ${active.stepCount}"
            }
            Text(caption, color = BikeColors.muted)
            Text(
                if (active.finished) formatClock(active.elapsedMs) else formatClock(active.remainingInStepMs),
                color = BikeColors.lime,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 40.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!active.finished) {
                    PrimaryButton(Modifier.weight(1f), if (active.paused) "Continuar" else "Pausar") {
                        viewModel.pauseOrResume()
                    }
                }
                TonalButton("Encerrar") { viewModel.stopWorkout() }
                TonalButton("Trocar") { viewModel.openWorkouts() }
            }
        }
    }
}

@Composable
private fun GearNudge(state: DashState, viewModel: BikeViewModel) {
    val level = state.reportedLevel ?: state.targetLevel
    val planned = state.active?.stepLevel
    val delta = if (planned != null && state.active?.finished != true) {
        planDelta(planned, state.reportedLevel, state.targetLevel)
    } else {
        0
    }
    CardBlock {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text("PESO AGORA", color = BikeColors.muted, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(
                    level?.toString() ?: "—",
                    color = BikeColors.text,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 28.sp,
                )
                Text(
                    when {
                        state.active == null || state.active?.finished == true -> "nível da bike"
                        else -> planDeltaLabel(delta) ?: "no plano"
                    },
                    color = when {
                        delta > 0 && state.active?.finished != true -> BikeColors.danger
                        delta < 0 && state.active?.finished != true -> BikeColors.mint
                        else -> BikeColors.muted
                    },
                    fontSize = 13.sp,
                )
            }
            TonalButton("−") { viewModel.nudge(-1) }
            TonalButton("+") { viewModel.nudge(1) }
        }
    }
}

package com.appbike.painel.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appbike.painel.ble.LinkState
import com.appbike.painel.ftms.pesoQualidade
import com.appbike.painel.ui.theme.BikeColors
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(state: DashState, viewModel: BikeViewModel) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Header(state, viewModel)
        val chartWorkout = state.workouts.firstOrNull { workout ->
            workout.id == (state.active?.workoutId ?: state.selectedWorkoutId)
        }
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .padding(top = 12.dp),
        ) {
            val wide = maxWidth >= 760.dp
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (chartWorkout != null && chartWorkout.steps.isNotEmpty()) {
                    WorkoutProfileChart(chartWorkout, state.active)
                }
                if (wide) {
                    Row(
                        Modifier.height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Column(
                            Modifier.weight(1.15f),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) { Metrics(state) }
                        Column(
                            Modifier.weight(0.9f),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) { RideControls(state, viewModel) }
                    }
                } else {
                    Metrics(state)
                    RideControls(state, viewModel)
                }
            }
        }
    }
}

@Composable
private fun Header(state: DashState, viewModel: BikeViewModel) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier
                        .size(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(linkColor(state)),
                )
                Text("Painel Smart 13K", color = BikeColors.text, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            }
            Text(
                statusLine(state),
                color = BikeColors.muted,
                fontSize = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TonalButton("Treinos") { viewModel.openWorkouts() }
            TonalButton(if (state.link == LinkState.READY) "Trocar bike" else "Conectar") {
                viewModel.openConnection()
            }
        }
    }
}

@Composable
private fun Metrics(state: DashState) {
    val level = state.reportedLevel ?: state.targetLevel
    CardBlock {
        Text("VELOCIDADE", color = BikeColors.muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                formatNumber(state.speedKmh),
                color = BikeColors.lime,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 88.sp,
                lineHeight = 88.sp,
            )
            Text(
                "km/h",
                color = BikeColors.lime,
                modifier = Modifier.padding(start = 8.dp, bottom = 14.dp),
                fontSize = 22.sp,
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MetricCard(
            modifier = Modifier.weight(1f),
            label = "Cadência",
            value = formatNumber(state.cadenceRpm, 0),
            unit = "rpm",
            accent = BikeColors.mint,
        )
        MetricCard(
            modifier = Modifier.weight(1f),
            label = "Peso",
            value = formatInt(level),
            unit = if (level == null) "nível" else pesoQualidade(level, state.maxLevel),
            accent = BikeColors.amber,
        )
        MetricCard(
            modifier = Modifier.weight(1f),
            label = "Potência",
            value = formatInt(state.powerW),
            unit = "W",
            accent = BikeColors.text,
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SmallStat(Modifier.weight(1f), "Distância", "${formatNumber(state.distanceKm, 2)} km")
        SmallStat(Modifier.weight(1f), "Tempo", formatClock(state.elapsedMs))
        SmallStat(Modifier.weight(1f), "FC", if (state.heartRate == null) "—" else "${state.heartRate} bpm")
    }
}

@Composable
private fun RideControls(state: DashState, viewModel: BikeViewModel) {
    val active = state.active
    val selected = state.workouts.firstOrNull { it.id == state.selectedWorkoutId }
    CardBlock {
        if (active == null) {
            Text("TREINO", color = BikeColors.muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(
                selected?.name ?: "Nenhum treino escolhido",
                color = BikeColors.text,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                if (selected == null) "Monte os blocos de peso antes de pedalar."
                else "${selected.steps.size} blocos · ${formatClock(selected.totalSec * 1000L)}",
                color = BikeColors.muted,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(Modifier.weight(1f), "Iniciar treino") { viewModel.startSelectedWorkout() }
                TonalButton("Zerar") { viewModel.resetRide() }
            }
        } else {
            Text(active.name.uppercase(), color = BikeColors.muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(active.stepName, color = BikeColors.text, fontSize = 28.sp, fontWeight = FontWeight.Bold)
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
                fontSize = 48.sp,
            )
            Text(if (active.finished) "tempo total" else "restante neste bloco", color = BikeColors.muted, fontSize = 13.sp)
            if (active.nextName != null && !active.finished) {
                Text("Próximo: ${active.nextName} · peso ${active.nextLevel}", color = BikeColors.muted)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!active.finished) {
                    PrimaryButton(Modifier.weight(1f), if (active.paused) "Continuar" else "Pausar") {
                        viewModel.pauseOrResume()
                    }
                }
                TonalButton("Encerrar") { viewModel.stopWorkout() }
            }
        }
    }
    LevelControl(state, viewModel)
    MusicCard(state, viewModel)
    if (state.demo) {
        CardBlock {
            Text("Demonstração ligada. Os números são simulados.", color = BikeColors.amber)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TonalButton(if (state.demoPedaling) "Parar pedalada" else "Simular pedal") {
                    viewModel.toggleDemoPedaling()
                }
                TonalButton("Desligar demo") { viewModel.toggleDemo() }
            }
        }
    }
}

@Composable
private fun MusicCard(state: DashState, viewModel: BikeViewModel) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        viewModel.addTracks(uris)
    }
    val current = state.tracks.getOrNull(state.musicIndex)
    CardBlock {
        Text("MÚSICAS", color = BikeColors.muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text(
            current?.title ?: "Nenhuma faixa carregada",
            color = BikeColors.text,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            if (state.musicPlaying) "Tocando durante o treino" else "A lista toca quando o treino começa",
            color = BikeColors.muted,
            fontSize = 13.sp,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = viewModel::previousTrack, enabled = state.tracks.isNotEmpty()) {
                Icon(Icons.Filled.SkipPrevious, contentDescription = "Faixa anterior", tint = BikeColors.text)
            }
            IconButton(onClick = viewModel::toggleMusic, enabled = state.tracks.isNotEmpty()) {
                Icon(
                    if (state.musicPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (state.musicPlaying) "Pausar música" else "Tocar música",
                    tint = BikeColors.lime,
                    modifier = Modifier.size(36.dp),
                )
            }
            IconButton(onClick = viewModel::nextTrack, enabled = state.tracks.isNotEmpty()) {
                Icon(Icons.Filled.SkipNext, contentDescription = "Próxima faixa", tint = BikeColors.text)
            }
            Box(Modifier.weight(1f))
            TonalButton("Carregar") { picker.launch(arrayOf("audio/*")) }
        }
        state.tracks.forEach { track ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    track.title,
                    color = if (track.uri == current?.uri && state.musicPlaying) BikeColors.lime else BikeColors.text,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(onClick = { viewModel.removeTrack(track.uri) }) {
                    Icon(Icons.Filled.Close, contentDescription = "Tirar ${track.title}", tint = BikeColors.muted)
                }
            }
        }
    }
}

@Composable
private fun LevelControl(state: DashState, viewModel: BikeViewModel) {
    val shown = state.targetLevel ?: state.reportedLevel ?: state.minLevel
    var slider by remember(shown, state.maxLevel) { mutableFloatStateOf(shown.toFloat()) }
    CardBlock {
        Text("PESO DA PEDALADA", color = BikeColors.muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RoundAction("-") { viewModel.nudge(-1) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    slider.roundToInt().toString(),
                    color = BikeColors.amber,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 64.sp,
                    lineHeight = 64.sp,
                )
                Text(pesoCaption(state), color = BikeColors.muted, fontSize = 13.sp)
            }
            RoundAction("+") { viewModel.nudge(1) }
        }
        val fraction = ((slider - state.minLevel) / (state.maxLevel - state.minLevel).coerceAtLeast(1)).coerceIn(0f, 1f)
        Box(
            Modifier
                .fillMaxWidth()
                .height(16.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(BikeColors.line),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .background(BikeColors.amber),
            )
        }
        androidx.compose.material3.Slider(
            value = slider,
            onValueChange = { slider = it },
            onValueChangeFinished = { viewModel.setLevel(slider.roundToInt()) },
            valueRange = state.minLevel.toFloat()..state.maxLevel.toFloat(),
            steps = (state.maxLevel - state.minLevel - 1).coerceAtLeast(0),
        )
        Text("Nível ${state.minLevel} a ${state.maxLevel}. A bike tem 32 marchas magnéticas.", color = BikeColors.muted, fontSize = 13.sp)
    }
}

@Composable
private fun MetricCard(modifier: Modifier, label: String, value: String, unit: String, accent: Color) {
    CardBlock(modifier) {
        Text(label.uppercase(), color = BikeColors.muted, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Text(value, color = accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 36.sp)
        Text(unit, color = BikeColors.muted, fontSize = 14.sp)
    }
}

@Composable
private fun SmallStat(modifier: Modifier, label: String, value: String) {
    CardBlock(modifier) {
        Text(label, color = BikeColors.muted, fontSize = 12.sp)
        Text(value, color = BikeColors.text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
    }
}

@Composable
internal fun CardBlock(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(BikeColors.card)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        content()
    }
}

@Composable
private fun RoundAction(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.size(76.dp),
        shape = RoundedCornerShape(24.dp),
        colors = ButtonDefaults.buttonColors(containerColor = BikeColors.card2, contentColor = BikeColors.text),
        contentPadding = ButtonDefaults.TextButtonContentPadding,
    ) {
        if (label == "+") {
            androidx.compose.material3.Icon(Icons.Filled.Add, contentDescription = "Aumentar peso", modifier = Modifier.size(36.dp))
        } else {
            androidx.compose.material3.Icon(Icons.Filled.Remove, contentDescription = "Diminuir peso", modifier = Modifier.size(36.dp))
        }
    }
}

@Composable
internal fun PrimaryButton(modifier: Modifier = Modifier, text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.height(56.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = BikeColors.lime, contentColor = BikeColors.ink),
    ) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
internal fun TonalButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.height(56.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = BikeColors.card2, contentColor = BikeColors.text),
    ) {
        Text(text, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun QuietButton(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(text, color = BikeColors.lime, fontWeight = FontWeight.Bold)
    }
}

private fun linkColor(state: DashState): Color = when {
    state.demo -> BikeColors.amber
    state.link == LinkState.READY -> BikeColors.lime
    state.link == LinkState.CONNECTING || state.link == LinkState.SCANNING -> BikeColors.amber
    else -> BikeColors.danger
}

private fun statusLine(state: DashState): String = when {
    state.demo -> "Demonstração · sem a bike"
    state.link == LinkState.READY -> state.deviceName?.let { "$it · ${state.status}" } ?: state.status
    else -> state.status
}

private fun pesoCaption(state: DashState): String {
    val reported = state.reportedLevel
    val target = state.targetLevel
    return when {
        reported != null && target != null && reported != target -> "bike $reported · alvo $target"
        reported != null -> "informado pela bike"
        target != null && state.link != LinkState.READY && !state.demo -> "alvo, assim que a bike conectar"
        target != null -> "comandado pelo app"
        else -> "sem leitura ainda"
    }
}

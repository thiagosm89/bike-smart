package com.appbike.painel.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import com.appbike.painel.audio.BundledMusic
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
    AppMenu(state, viewModel) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier
                    .size(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(linkColor(state)),
            )
            Text("Treino livre", color = BikeColors.text, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        }
        Text(
            statusLine(state),
            color = BikeColors.muted,
            fontSize = 14.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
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
                fontSize = 104.sp,
                lineHeight = 104.sp,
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
            label = "Potência",
            value = formatInt(state.powerW),
            unit = "W",
            accent = BikeColors.text,
        )
        MetricCard(
            modifier = Modifier.weight(1f),
            label = "Calorias",
            value = formatNumber(state.caloriesKcal, 1),
            unit = "kcal",
            accent = BikeColors.amber,
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SmallStat(Modifier.weight(1f), "Distância", "${formatNumber(state.distanceKm, 2)} km")
        SmallStat(Modifier.weight(1f), "Tempo", formatClock(state.elapsedMs))
        SmallStat(Modifier.weight(1f), "FC", if (state.heartRate == null) "—" else "${state.heartRate} bpm")
        SmallStat(
            Modifier.weight(1f),
            "Peso",
            if (level == null) "—" else "$level · ${pesoQualidade(level, state.maxLevel)}",
        )
    }
}

@Composable
private fun RideControls(state: DashState, viewModel: BikeViewModel) {
    CardBlock {
        Text("BIKE", color = BikeColors.muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text(
            if (state.sessionActive) "Sessão aberta" else "Parada",
            color = BikeColors.text,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            "O botão inicia a bike e passa a contar tempo, distância e calorias. As borboletas mudam o peso nesta tela.",
            color = BikeColors.muted,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton(Modifier.weight(1f), if (state.sessionActive) "Encerrar pedal" else "Iniciar bike") {
                if (state.sessionActive) viewModel.stopBike() else viewModel.startBike()
            }
            TonalButton("Zerar") { viewModel.resetRide() }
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
internal fun MusicCard(state: DashState, viewModel: BikeViewModel) {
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
        Text(BundledMusic.CREDIT, color = BikeColors.muted, fontSize = 12.sp)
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
internal fun PrimaryButton(modifier: Modifier = Modifier, text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(56.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = BikeColors.lime, contentColor = BikeColors.ink),
    ) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
internal fun TonalButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.height(56.dp),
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

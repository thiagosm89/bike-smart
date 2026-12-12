package com.appbike.painel.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appbike.painel.ble.DiscoveredBike
import com.appbike.painel.ble.LinkState
import com.appbike.painel.ftms.ResistanceCommandFormat
import com.appbike.painel.ui.theme.BikeColors

@Composable
fun ConnectionScreen(state: DashState, viewModel: BikeViewModel) {
    val ftms = state.devices.filter { it.ftms }
    val others = state.devices.filterNot { it.ftms }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppMenu(state, viewModel) {
            ScreenTitle("Conectar a bike", state.status) { viewModel.goPainel() }
        }
        CardBlock {
            Text(
                "A Smart Advanced 13K fala Bluetooth FTMS. Ela manda velocidade, cadência e o peso da marcha, e recebe o nível de volta.",
                color = BikeColors.text,
            )
            Text(
                "Se ela não aparecer, pedale alguns segundos ou ligue um cabo USB-C. O rádio dela acende com a energia da pedalada. Feche Zwift, Kinomap e outros apps: só um pode segurar a conexão.",
                color = BikeColors.muted,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton(
                Modifier.weight(1f),
                if (state.link == LinkState.SCANNING) "Procurando…" else "Procurar de novo",
            ) { viewModel.startScan() }
            if (state.link == LinkState.READY) {
                TonalButton("Desconectar") { viewModel.disconnect() }
            }
        }
        if (state.lastName != null && state.link != LinkState.READY) {
            TonalButton("Reconectar ${state.lastName}") { viewModel.reconnectLast() }
        }
        if (ftms.isEmpty() && others.isEmpty() && state.link != LinkState.SCANNING) {
            Text("Nenhuma bike encontrada nesta busca.", color = BikeColors.muted)
        }
        if (ftms.isNotEmpty()) {
            Text("Bikes FTMS", color = BikeColors.lime, fontWeight = FontWeight.Bold)
            ftms.forEach { DeviceRow(it) { viewModel.connect(it.address) } }
        }
        if (others.isNotEmpty()) {
            Text("Outros aparelhos", color = BikeColors.muted, fontWeight = FontWeight.Bold)
            others.forEach { DeviceRow(it) { viewModel.connect(it.address) } }
        }
        CardBlock {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Conectar sozinho na última bike", color = BikeColors.text, fontWeight = FontWeight.Bold)
                    Text("Útil no tablet que fica ao lado da bike.", color = BikeColors.muted, fontSize = 13.sp)
                }
                Switch(checked = state.autoReconnect, onCheckedChange = viewModel::toggleAutoReconnect)
            }
        }
        QuietButton(if (state.showDetails) "Esconder detalhes" else "Detalhes do protocolo") {
            viewModel.toggleDetails()
        }
        if (state.showDetails) {
            CardBlock {
                Text("Faixa de peso", color = BikeColors.muted, fontSize = 12.sp)
                Text(state.rangeLabel, color = BikeColors.text)
                Text("Controle", color = BikeColors.muted, fontSize = 12.sp)
                Text(state.controlDetail.ifBlank { "Ainda sem controle." }, color = BikeColors.text)
                Text("Último pacote", color = BikeColors.muted, fontSize = 12.sp)
                Text(
                    state.packetHex.ifBlank { "—" },
                    color = BikeColors.lime,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                )
                Text(
                    "Se o peso não mudar, force um formato. O automático tenta décimos FTMS, que é o padrão das bikes de 32 níveis.",
                    color = BikeColors.muted,
                    fontSize = 13.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormatChip("Automático", state.formatOverride == null) { viewModel.setFormat(null) }
                    FormatChip("Décimos", state.formatOverride == ResistanceCommandFormat.TENTHS_SINT16) {
                        viewModel.setFormat(ResistanceCommandFormat.TENTHS_SINT16)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormatChip("1 byte", state.formatOverride == ResistanceCommandFormat.LEVEL_UINT8) {
                        viewModel.setFormat(ResistanceCommandFormat.LEVEL_UINT8)
                    }
                    FormatChip("2 bytes", state.formatOverride == ResistanceCommandFormat.LEVEL_SINT16) {
                        viewModel.setFormat(ResistanceCommandFormat.LEVEL_SINT16)
                    }
                }
                state.formatInUse?.let {
                    Text("Último formato aceito: ${it.label}", color = BikeColors.mint, fontSize = 13.sp)
                }
            }
        }
        TonalButton(if (state.demo) "Demo ligada" else "Abrir demonstração") { viewModel.toggleDemo() }
    }
}

@Composable
private fun DeviceRow(bike: DiscoveredBike, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(BikeColors.card)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(bike.name, color = BikeColors.text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(
                if (bike.ftms) "Protocolo FTMS · ${bike.address}" else bike.address,
                color = BikeColors.muted,
                fontSize = 13.sp,
            )
        }
        Text("${bike.rssi} dBm", color = BikeColors.lime, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun FormatChip(text: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(text) })
}

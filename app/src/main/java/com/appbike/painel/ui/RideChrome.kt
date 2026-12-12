package com.appbike.painel.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appbike.painel.ble.LinkState
import com.appbike.painel.ui.theme.BikeColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal class MenuDrawer(
    private val scope: CoroutineScope,
    private val state: DrawerState,
) {
    fun open() {
        scope.launch { state.open() }
    }

    fun close() {
        scope.launch { state.close() }
    }
}

internal val LocalMenuDrawer = staticCompositionLocalOf<MenuDrawer?> { null }

@Composable
fun AppMenu(
    @Suppress("UNUSED_PARAMETER") state: DashState,
    @Suppress("UNUSED_PARAMETER") viewModel: BikeViewModel,
    title: @Composable () -> Unit = {},
) {
    val drawer = LocalMenuDrawer.current
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        IconButton(onClick = { drawer?.open() }) {
            Icon(Icons.Filled.Menu, contentDescription = "Abrir menu", tint = BikeColors.text)
        }
        Column(Modifier.weight(1f)) { title() }
    }
}

@Composable
internal fun SideMenu(state: DashState, viewModel: BikeViewModel) {
    val drawer = LocalMenuDrawer.current
    fun choose(action: () -> Unit) {
        drawer?.close()
        action()
    }
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Menu", color = BikeColors.text, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        MenuEntry("Livre", state.screen == AppScreen.PAINEL) { choose(viewModel::goPainel) }
        MenuEntry("Treino", state.screen == AppScreen.TREINO_RIDE) { choose(viewModel::openPlannedRide) }
        MenuEntry("Pessoas", state.screen == AppScreen.PESSOAS) { choose(viewModel::openPeople) }
        MenuEntry("Histórico", state.screen == AppScreen.HISTORICO) { choose(viewModel::openHistory) }
        MenuEntry("Desempenho", state.screen == AppScreen.DESEMPENHO) { choose(viewModel::openPerformance) }
        MenuEntry(
            if (state.link == LinkState.READY) "Bike" else "Conectar",
            state.screen == AppScreen.CONEXAO,
        ) { choose(viewModel::openConnection) }
        MenuEntry("Configurações", state.screen == AppScreen.CONFIG) { choose(viewModel::openSettings) }
        Text("Pessoa", color = BikeColors.muted, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        if (state.riders.isEmpty()) {
            Text("Nenhuma pessoa selecionada", color = BikeColors.amber, fontSize = 14.sp)
        } else {
            state.riders.forEach { person ->
                MenuEntry(
                    "${person.name} · ${formatNumber(person.weightKg, 1)} kg",
                    person.id == state.riderId,
                ) {
                    viewModel.selectRider(person.id)
                    drawer?.close()
                }
            }
        }
    }
}

@Composable
private fun MenuEntry(label: String, selected: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) BikeColors.lime else BikeColors.card2,
            contentColor = if (selected) BikeColors.ink else BikeColors.text,
        ),
    ) {
        Text(label, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth())
    }
}


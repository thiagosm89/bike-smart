package com.appbike.painel.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appbike.painel.ble.LinkState
import com.appbike.painel.ui.theme.BikeColors

@Composable
fun AppMenu(state: DashState, viewModel: BikeViewModel) {
    val rider = state.riders.firstOrNull { it.id == state.riderId }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NavChip("Livre", state.screen == AppScreen.PAINEL) { viewModel.goPainel() }
            NavChip("Treino", state.screen == AppScreen.TREINO_RIDE) { viewModel.openPlannedRide() }
            NavChip("Pessoas", state.screen == AppScreen.PESSOAS) { viewModel.openPeople() }
            NavChip("Histórico", state.screen == AppScreen.HISTORICO) { viewModel.openHistory() }
            NavChip(
                if (state.link == LinkState.READY) "Bike" else "Conectar",
                state.screen == AppScreen.CONEXAO,
            ) { viewModel.openConnection() }
        }
        if (state.riders.isEmpty()) {
            Text(
                "Nenhuma pessoa selecionada",
                color = BikeColors.amber,
                fontSize = 13.sp,
            )
        } else {
            RiderCombo(state, viewModel)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RiderCombo(state: DashState, viewModel: BikeViewModel) {
    var expanded by remember { mutableStateOf(false) }
    val rider = state.riders.firstOrNull { it.id == state.riderId }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        OutlinedTextField(
            value = rider?.let { "${it.name} · ${formatNumber(it.weightKg, 1)} kg" } ?: "Escolha a pessoa",
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text("Pessoa") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            state.riders.forEach { person ->
                DropdownMenuItem(
                    text = {
                        Text(
                            "${person.name} · ${formatNumber(person.weightKg, 1)} kg",
                            fontWeight = if (person.id == state.riderId) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                    onClick = {
                        viewModel.selectRider(person.id)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun NavChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.height(44.dp),
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) BikeColors.lime else BikeColors.card2,
            contentColor = if (selected) BikeColors.ink else BikeColors.text,
        ),
    ) {
        Text(label, fontWeight = FontWeight.Bold)
    }
}

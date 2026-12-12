package com.appbike.painel.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appbike.painel.data.Rider
import com.appbike.painel.data.Sex
import com.appbike.painel.ftms.ageYears
import com.appbike.painel.ftms.basalKcal
import com.appbike.painel.ftms.newId
import androidx.compose.ui.window.Dialog
import com.appbike.painel.ui.theme.BikeColors
import java.time.Year

@Composable
fun PeopleScreen(state: DashState, viewModel: BikeViewModel) {
    var editing by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<String?>(null) }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppMenu(state, viewModel) {
            ScreenTitle(
                "Pessoas",
                "Nome, sexo, ano, peso, altura e meta. Com isso o app calcula calorias e o caminho até o peso desejado.",
            ) { viewModel.goPainel() }
        }
        state.riders.forEach { rider ->
            val selected = rider.id == state.riderId
            CardBlock {
                Text(
                    if (selected) "NO PEDAL" else "CADASTRADA",
                    color = if (selected) BikeColors.lime else BikeColors.muted,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                )
                Text(rider.name, color = BikeColors.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text(riderSummary(rider), color = BikeColors.muted)
                Text(
                    "Metabolismo de repouso: cerca de ${basalKcal(rider)} kcal por dia.",
                    color = BikeColors.text,
                    fontSize = 14.sp,
                )
                val gap = rider.weightKg - rider.goalWeightKg
                Text(
                    if (gap > 0.4) "Faltam ${formatNumber(gap, 1)} kg para a meta."
                    else "Peso atual já está na meta ou abaixo.",
                    color = BikeColors.amber,
                    fontSize = 14.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    QuietButton("Editar") { editing = rider.id }
                    QuietButton("Apagar") { pendingDelete = rider.id }
                }
            }
        }
        PrimaryButton(Modifier.fillMaxWidth(), "Nova pessoa") { editing = "nova" }
    }
    if (editing != null) {
        RiderForm(
            key = editing ?: "nova",
            existing = state.riders.firstOrNull { it.id == editing },
            onSave = {
                viewModel.saveRider(it)
                editing = null
            },
            onCancel = { editing = null },
        )
    }
    val condemned = state.riders.firstOrNull { it.id == pendingDelete }
    if (condemned != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Apagar ${condemned.name}?") },
            text = { Text("A pessoa e o histórico dela saem deste tablet.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteRider(condemned.id)
                    if (editing == condemned.id) editing = null
                    pendingDelete = null
                }) { Text("Apagar", color = BikeColors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun RiderForm(
    key: String,
    existing: Rider?,
    onSave: (Rider) -> Unit,
    onCancel: () -> Unit,
) {
    val year = Year.now().value
    var name by remember(key) { mutableStateOf(existing?.name ?: "") }
    var sex by remember(key) { mutableStateOf(existing?.sex ?: Sex.FEMININO) }
    var birthYear by remember(key) { mutableStateOf(existing?.birthYear ?: (year - 30)) }
    var weight by remember(key) { mutableStateOf(existing?.weightKg?.let { formatNumber(it, 1) } ?: "70,0") }
    var height by remember(key) { mutableStateOf(existing?.heightCm?.toString() ?: "170") }
    var goal by remember(key) { mutableStateOf(existing?.goalWeightKg?.let { formatNumber(it, 1) } ?: "65,0") }
    Dialog(onDismissRequest = onCancel) {
        Column(
            Modifier
                .widthIn(max = 560.dp)
                .heightIn(max = 640.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(BikeColors.card)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
        Text(
            if (existing == null) "Nova pessoa" else "Editar ${existing.name}",
            color = BikeColors.text,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Nome") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Sex.entries.forEach { option ->
                if (sex == option) {
                    PrimaryButton(Modifier.weight(1f), option.label) { sex = option }
                } else {
                    TonalButton(option.label) { sex = option }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Ano ${birthYear} · ${ageYears(birthYear)} anos", color = BikeColors.text, modifier = Modifier.weight(1f))
            TonalButton("−") { birthYear = (birthYear - 1).coerceAtLeast(1920) }
            TonalButton("+") { birthYear = (birthYear + 1).coerceAtMost(year - 8) }
        }
        OutlinedTextField(
            value = weight,
            onValueChange = { weight = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Peso atual (kg)") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        OutlinedTextField(
            value = height,
            onValueChange = { height = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Altura (cm)") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        OutlinedTextField(
            value = goal,
            onValueChange = { goal = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Peso que quer chegar (kg)") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        Text(
            "O peso entra na conta das calorias do pedal. Sexo, idade e altura dão o gasto de repouso, para comparar o treino com o dia.",
            color = BikeColors.muted,
            fontSize = 13.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton(Modifier.weight(1f), "Salvar pessoa") {
                onSave(
                    Rider(
                        id = existing?.id ?: newId(),
                        name = name,
                        sex = sex,
                        birthYear = birthYear,
                        weightKg = parseDecimal(weight) ?: 70.0,
                        heightCm = height.filter { it.isDigit() }.toIntOrNull() ?: 170,
                        goalWeightKg = parseDecimal(goal) ?: 65.0,
                    ),
                )
            }
            TonalButton("Cancelar") { onCancel() }
        }
        }
    }
}

@Composable
fun HistoryScreen(state: DashState, viewModel: BikeViewModel) {
    var pendingDelete by remember { mutableStateOf<String?>(null) }
    val rider = state.riders.firstOrNull { it.id == state.riderId }
    val rides = state.history.filter { it.riderId == rider?.id }.sortedByDescending { it.startedAtMs }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppMenu(state, viewModel) {
            ScreenTitle("Histórico", "Cada pedal de pelo menos 15 segundos fica neste tablet, na pessoa que estava selecionada.") {
                viewModel.goPainel()
            }
        }
        if (rider == null) {
            CardBlock {
                Text("Escolha uma pessoa para ver os treinos dela.", color = BikeColors.text)
                PrimaryButton(Modifier, "Abrir pessoas") { viewModel.openPeople() }
            }
        } else {
            val totalKcal = rides.sumOf { it.calories }
            val totalMs = rides.sumOf { it.durationMs }
            CardBlock {
                Text(rider.name, color = BikeColors.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text(
                    "${rides.size} treinos · ${formatClock(totalMs)} · ${formatNumber(totalKcal, 1)} kcal",
                    color = BikeColors.lime,
                    fontWeight = FontWeight.Bold,
                )
                val gap = rider.weightKg - rider.goalWeightKg
                Text(
                    if (gap > 0.4) {
                        "Meta: ${formatNumber(rider.goalWeightKg, 1)} kg. Faltam ${formatNumber(gap, 1)} kg. Cerca de 7.700 kcal somadas equivalem a 1 kg."
                    } else {
                        "Meta de ${formatNumber(rider.goalWeightKg, 1)} kg já alcançada neste cadastro."
                    },
                    color = BikeColors.muted,
                )
                QuietButton("Ver desempenho") { viewModel.openPerformance() }
            }
            if (rides.isEmpty()) {
                CardBlock {
                    Text("Ainda não há pedal salvo para ${rider.name}.", color = BikeColors.text)
                }
            }
            rides.forEach { ride ->
                CardBlock {
                    Text(ride.title, color = BikeColors.text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(formatWhen(ride.startedAtMs), color = BikeColors.muted, fontSize = 13.sp)
                    Text(
                        "${formatClock(ride.durationMs)} · ${formatNumber(ride.distanceKm, 2)} km · ${formatNumber(ride.calories, 1)} kcal",
                        color = BikeColors.lime,
                    )
                    Text(
                        "média ${formatNumber(ride.avgSpeedKmh, 1)} km/h · ${ride.avgPowerW} W · ${ride.avgCadence} rpm",
                        color = BikeColors.muted,
                        fontSize = 14.sp,
                    )
                    QuietButton("Tirar") { pendingDelete = ride.id }
                }
            }
        }
    }
    val condemned = rides.firstOrNull { it.id == pendingDelete }
    if (condemned != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Tirar este pedal?") },
            text = { Text("${condemned.title} de ${formatWhen(condemned.startedAtMs)} sai do histórico e dos gráficos.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteRide(condemned.id)
                    pendingDelete = null
                }) { Text("Tirar", color = BikeColors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancelar") }
            },
        )
    }
}

private fun riderSummary(rider: Rider): String {
    val sex = rider.sex.label
    return "$sex · ${ageYears(rider.birthYear)} anos · ${formatNumber(rider.weightKg, 1)} kg · ${rider.heightCm} cm"
}

private fun parseDecimal(raw: String): Double? =
    raw.trim().replace(',', '.').toDoubleOrNull()

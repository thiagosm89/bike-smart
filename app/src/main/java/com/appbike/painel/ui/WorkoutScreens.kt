package com.appbike.painel.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appbike.painel.ftms.WorkoutStep
import com.appbike.painel.ui.theme.BikeColors

@Composable
fun WorkoutListScreen(state: DashState, viewModel: BikeViewModel) {
    var pendingDelete by remember { mutableStateOf<String?>(null) }
    var confirmRestore by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val person = state.riders.firstOrNull { it.id == state.riderId }
        AppMenu(state, viewModel) {
            ScreenTitle(
                if (person == null) "Treinos" else "Treinos de ${person.name}",
                "Cada bloco manda um peso para a bike e segura pelo tempo escolhido.",
            ) {
                viewModel.goPainel()
            }
        }
        PrimaryButton(Modifier.fillMaxWidth(), "Novo treino") { viewModel.newWorkout() }
        TonalButton("Falar treino", Modifier.fillMaxWidth()) { viewModel.openVoice() }
        state.workouts.forEach { workout ->
            val selected = workout.id == state.selectedWorkoutId
            CardBlock {
                Text(
                    if (selected) "ESCOLHIDO" else "TREINO",
                    color = if (selected) BikeColors.lime else BikeColors.muted,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                )
                Text(workout.name, color = BikeColors.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                if (workout.importance.isNotBlank()) {
                    Text(workout.importance, color = BikeColors.muted, fontSize = 14.sp, maxLines = 3)
                }
                Text(
                    "${workout.steps.size} blocos · ${formatClock(workout.totalSec * 1000L)}",
                    color = BikeColors.muted,
                )
                workout.steps.take(4).forEach { step ->
                    Text(
                        "${formatClock(step.durationSec * 1000L)}  ·  peso ${step.level}  ·  ${step.name}",
                        color = BikeColors.text,
                        fontSize = 14.sp,
                    )
                }
                if (workout.steps.size > 4) {
                    Text("+ ${workout.steps.size - 4} blocos", color = BikeColors.muted, fontSize = 13.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    PrimaryButton(Modifier.weight(1f), if (selected) "Abrir no painel" else "Escolher") {
                        viewModel.selectWorkout(workout.id)
                        viewModel.openPlannedRide()
                    }
                    QuietButton("Editar") { viewModel.editWorkout(workout.id) }
                    QuietButton("Copiar") { viewModel.duplicateWorkout(workout.id) }
                    QuietButton("Apagar") { pendingDelete = workout.id }
                }
            }
        }
        val owner = state.riders.firstOrNull { it.id == state.riderId }?.name
        CardBlock {
            Text("RESTAURAR EXEMPLOS", color = BikeColors.danger, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text(
                if (owner == null) {
                    "Apaga os treinos desta lista e as alterações feitas nos exemplos. A lista volta a ter só Intervalado 6 tiros, Subidas, Pirâmide e Ritmo constante."
                } else {
                    "Apaga os treinos de $owner e as alterações feitas nos exemplos. A lista de $owner volta a ter só Intervalado 6 tiros, Subidas, Pirâmide e Ritmo constante. As outras pessoas não mudam."
                },
                color = BikeColors.text,
            )
            Button(
                onClick = { confirmRestore = true },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BikeColors.danger, contentColor = Color.White),
            ) {
                Text("Restaurar exemplos", fontWeight = FontWeight.Bold)
            }
        }
    }
    val condemned = state.workouts.firstOrNull { it.id == pendingDelete }
    if (condemned != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Apagar ${condemned.name}?") },
            text = { Text("O treino sai deste tablet. A bike não é alterada.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteWorkout(condemned.id)
                    pendingDelete = null
                }) { Text("Apagar", color = BikeColors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancelar") }
            },
        )
    }
    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = { confirmRestore = false },
            title = { Text("Apagar os treinos personalizados?") },
            text = {
                val ownerName = state.riders.firstOrNull { it.id == state.riderId }?.name
                Text(
                    if (ownerName == null) {
                        "Os treinos criados nesta lista e as mudanças nos exemplos serão perdidos. Ficam só os quatro exemplos originais. A bike não é alterada."
                    } else {
                        "Os treinos criados por $ownerName e as mudanças nos exemplos serão perdidos. Ficam só os quatro exemplos originais de $ownerName. A bike não é alterada."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.restorePresets()
                    confirmRestore = false
                }) { Text("Apagar e restaurar", color = BikeColors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestore = false }) { Text("Cancelar") }
            },
        )
    }
}

@Composable
fun WorkoutEditorScreen(state: DashState, viewModel: BikeViewModel) {
    val draft = state.draft
    if (draft == null) {
        Column(Modifier.padding(20.dp)) {
            Text("Nenhum treino aberto.", color = BikeColors.text)
            QuietButton("Voltar") { viewModel.goBack() }
        }
        return
    }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppMenu(state, viewModel) {
            ScreenTitle("Montar treino", "Total ${formatClock(draft.totalSec * 1000L)}") {
                viewModel.goBack()
            }
        }
        OutlinedTextField(
            value = draft.name,
            onValueChange = viewModel::updateDraftName,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Nome") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            shape = RoundedCornerShape(16.dp),
        )
        if (draft.importance.isNotBlank()) {
            CardBlock {
                Text("POR QUE ESTE TREINO", color = BikeColors.lime, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(draft.importance, color = BikeColors.text)
            }
        }
        if (draft.basis.isNotBlank()) {
            CardBlock {
                Text("EMBASAMENTO", color = BikeColors.amber, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(draft.basis, color = BikeColors.text)
            }
        }
        draft.steps.forEachIndexed { index, step ->
            StepEditor(
                index = index,
                step = step,
                maxLevel = state.maxLevel,
                canUp = index > 0,
                canDown = index < draft.steps.lastIndex,
                onChange = viewModel::updateDraftStep,
                onDelete = { viewModel.deleteDraftStep(step.id) },
                onMove = { up -> viewModel.moveDraftStep(step.id, up) },
            )
        }
        TonalButton("Adicionar bloco") { viewModel.addDraftStep() }
        PrimaryButton(Modifier.fillMaxWidth(), "Salvar treino") { viewModel.saveDraft() }
    }
}

@Composable
private fun StepEditor(
    index: Int,
    step: WorkoutStep,
    maxLevel: Int,
    canUp: Boolean,
    canDown: Boolean,
    onChange: (WorkoutStep) -> Unit,
    onDelete: () -> Unit,
    onMove: (Boolean) -> Unit,
) {
    CardBlock {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Bloco ${index + 1}",
                color = BikeColors.lime,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { onMove(true) }, enabled = canUp) {
                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Subir bloco", tint = BikeColors.text)
            }
            IconButton(onClick = { onMove(false) }, enabled = canDown) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Descer bloco", tint = BikeColors.text)
            }
            QuietButton("Tirar") { onDelete() }
        }
        OutlinedTextField(
            value = step.name,
            onValueChange = { onChange(step.copy(name = it)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Nome do bloco") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Tempo", color = BikeColors.muted, modifier = Modifier.weight(1f))
            TonalButton("−15s") {
                onChange(step.copy(durationSec = (step.durationSec - 15).coerceAtLeast(15)))
            }
            Text(formatClock(step.durationSec * 1000L), color = BikeColors.text, fontWeight = FontWeight.Bold)
            TonalButton("+15s") { onChange(step.copy(durationSec = step.durationSec + 15)) }
            TonalButton("+1 min") { onChange(step.copy(durationSec = step.durationSec + 60)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Peso ${step.level}", color = BikeColors.amber, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TonalButton("−") { onChange(step.copy(level = (step.level - 1).coerceAtLeast(1))) }
            TonalButton("+") { onChange(step.copy(level = (step.level + 1).coerceAtMost(maxLevel))) }
        }
    }
}

@Composable
internal fun ScreenTitle(title: String, subtitle: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = BikeColors.text)
        }
        Column {
            Text(title, color = BikeColors.text, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = BikeColors.muted)
        }
    }
}

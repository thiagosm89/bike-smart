package com.appbike.painel.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appbike.painel.ui.theme.BikeColors

@Composable
fun VoiceWorkoutScreen(state: DashState, viewModel: BikeViewModel) {
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.beginListening() else viewModel.noteVoice("Permita o microfone para falar o treino.")
    }
    DisposableEffect(Unit) {
        onDispose { viewModel.leaveVoice() }
    }
    val person = state.riders.firstOrNull { it.id == state.riderId }?.name
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppMenu(state, viewModel) {
            ScreenTitle(
                "Falar treino",
                if (person == null) "Escolha a pessoa na gaveta." else "A conversa fica com $person.",
            ) { viewModel.goBack() }
        }
        Text(
            "A voz é transcrita neste tablet. Só o texto segue para a OpenAI. A conversa lembra o que já foi respondido até você trocar de pessoa ou tocar em Nova conversa.",
            color = BikeColors.muted,
        )
        state.coachExchanges.forEach { exchange ->
            CardBlock {
                Text(person ?: "Você", color = BikeColors.lime, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(exchange.personSaid, color = BikeColors.text)
            }
            CardBlock {
                Text("OPENAI", color = BikeColors.amber, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(exchange.assistantShown, color = BikeColors.text)
            }
        }
        state.coachProposals.forEachIndexed { index, workout ->
            CardBlock {
                Text("TREINO ${index + 1}", color = BikeColors.lime, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(workout.name, color = BikeColors.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(
                    "${workout.steps.size} blocos · ${formatClock(workout.totalSec * 1000L)}",
                    color = BikeColors.muted,
                )
                Text("Por que este treino", color = BikeColors.lime, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(workout.importance, color = BikeColors.text)
                Text("Embasamento", color = BikeColors.amber, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(workout.basis, color = BikeColors.text)
                PrimaryButton(Modifier.fillMaxWidth(), "Revisar") { viewModel.reviewCoachProposal(index) }
                TonalButton("Guardar", Modifier.fillMaxWidth()) { viewModel.saveCoachProposal(index) }
            }
        }
        if (state.coachProposals.size > 1) {
            PrimaryButton(Modifier.fillMaxWidth(), "Guardar todos") { viewModel.saveAllCoachProposals() }
        }
        CardBlock {
            Text("SUA FALA", color = BikeColors.muted, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            OutlinedTextField(
                value = state.voiceTranscript,
                onValueChange = viewModel::updateTranscript,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(if (state.coachExchanges.isEmpty()) "O que você quer pedalar" else "Sua resposta") },
                minLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(16.dp),
            )
            if (state.voiceNote.isNotBlank()) {
                Text(state.voiceNote, color = BikeColors.amber)
            }
            PrimaryButton(
                Modifier.fillMaxWidth(),
                if (state.voiceListening) "Parar" else "Falar",
                enabled = !state.voiceBusy,
            ) {
                if (state.voiceListening) viewModel.stopListening()
                else micPermission.launch(Manifest.permission.RECORD_AUDIO)
            }
            PrimaryButton(
                Modifier.fillMaxWidth(),
                if (state.voiceBusy) "Enviando…" else "Enviar",
                enabled = !state.voiceBusy && !state.voiceListening,
            ) { viewModel.askCoach() }
            if (state.coachExchanges.isNotEmpty() || state.coachProposals.isNotEmpty()) {
                QuietButton("Nova conversa") { viewModel.resetCoachTalk() }
            }
        }
    }
}

package com.appbike.painel.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appbike.painel.ui.theme.BikeColors

@Composable
fun SettingsScreen(state: DashState, viewModel: BikeViewModel) {
    var keyDraft by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppMenu(state, viewModel) {
            ScreenTitle(
                "Configurações",
                "A chave da OpenAI fica só neste tablet.",
            ) { viewModel.goPainel() }
        }
        CardBlock {
            Text(
                "A chave fica só neste tablet.",
                color = BikeColors.text,
            )
            Text(
                if (state.openAiReady) "Chave guardada neste tablet." else "Guarde a chave da OpenAI neste tablet.",
                color = BikeColors.muted,
            )
            OutlinedTextField(
                value = keyDraft,
                onValueChange = { keyDraft = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Chave da OpenAI") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(16.dp),
            )
            if (note.isNotBlank()) {
                Text(note, color = BikeColors.amber, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            TonalButton("Guardar chave", Modifier.fillMaxWidth()) {
                if (keyDraft.isBlank()) {
                    note = "Cole a chave da OpenAI antes de guardar."
                } else {
                    viewModel.saveOpenAiKey(keyDraft)
                    keyDraft = ""
                    note = ""
                }
            }
            if (state.openAiReady) {
                QuietButton("Apagar chave") {
                    viewModel.clearOpenAiKey()
                    keyDraft = ""
                    note = "Apaguei a chave deste tablet."
                }
            }
        }
    }
}

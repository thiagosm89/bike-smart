package com.appbike.painel.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

class VoiceCapture(private val context: Context) {
    private var recognizer: SpeechRecognizer? = null

    fun available(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun start(
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onError: (String) -> Unit,
    ) {
        release()
        if (!available()) {
            onError("Este tablet não reconhece voz. Escreva a intenção no campo.")
            return
        }
        val session = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = session
        session.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit

            override fun onPartialResults(partialResults: Bundle?) {
                val text = firstText(partialResults)
                if (text.isNotBlank()) onPartial(text)
            }

            override fun onResults(results: Bundle?) {
                onFinal(firstText(results))
            }

            override fun onError(error: Int) {
                onError(voiceError(error))
            }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            session.startListening(intent)
        } catch (_: SecurityException) {
            release()
            onError("Permita o microfone para falar o treino.")
        }
    }

    fun stop() {
        try {
            recognizer?.stopListening()
        } catch (_: Exception) {
            release()
        }
    }

    fun release() {
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
            // o serviço de voz já pode ter caído
        }
        recognizer = null
    }
}

private fun firstText(bundle: Bundle?): String =
    bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()

internal fun voiceError(code: Int): String = when (code) {
    SpeechRecognizer.ERROR_AUDIO -> "O microfone não respondeu."
    SpeechRecognizer.ERROR_CLIENT -> "O reconhecimento de voz falhou."
    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permita o microfone para falar o treino."
    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "O reconhecimento de voz precisa de internet."
    SpeechRecognizer.ERROR_NO_MATCH -> "Não entendi. Fale de novo ou escreva."
    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "O reconhecimento ainda está ocupado."
    SpeechRecognizer.ERROR_SERVER -> "O serviço de voz falhou."
    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Não ouvi nada. Fale depois de tocar em Falar."
    else -> "Não consegui transcrever a voz."
}

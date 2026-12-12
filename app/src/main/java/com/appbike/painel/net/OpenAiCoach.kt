package com.appbike.painel.net

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

internal fun openAiCoachReply(apiKey: String, requestBody: String): String {
    val connection = (URL("https://api.openai.com/v1/chat/completions").openConnection() as HttpURLConnection)
    try {
        connection.requestMethod = "POST"
        connection.connectTimeout = 20_000
        connection.readTimeout = 90_000
        connection.doOutput = true
        connection.setRequestProperty("Authorization", "Bearer $apiKey")
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        connection.outputStream.use { stream ->
            stream.write(requestBody.toByteArray(Charsets.UTF_8))
        }
        val code = connection.responseCode
        val payload = (if (code in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()
            ?.use { it.readText() }
            .orEmpty()
        if (code == 401) throw IllegalArgumentException("A OpenAI recusou a chave. Confira a chave neste tablet.")
        if (code == 429) throw IllegalArgumentException("A OpenAI limitou os pedidos. Espere um pouco e tente de novo.")
        if (code !in 200..299) throw IllegalArgumentException("A OpenAI respondeu $code.")
        return coachReplyText(payload)
    } catch (error: IllegalArgumentException) {
        throw error
    } catch (_: UnknownHostException) {
        throw IllegalArgumentException("Sem internet para falar com a OpenAI.")
    } catch (_: SocketTimeoutException) {
        throw IllegalArgumentException("A OpenAI demorou demais. Tente de novo.")
    } catch (_: Exception) {
        throw IllegalArgumentException("Não consegui falar com a OpenAI.")
    } finally {
        connection.disconnect()
    }
}

internal fun coachReplyText(raw: String): String {
    val message = try {
        JSONObject(raw).getJSONArray("choices").getJSONObject(0).getJSONObject("message")
    } catch (_: Exception) {
        throw IllegalArgumentException("A OpenAI não devolveu o treino.")
    }
    val content = message.optString("content", "")
    if (content.isNotBlank()) return content
    val refusal = message.optString("refusal", "")
    if (refusal.isNotBlank()) throw IllegalArgumentException("A OpenAI não montou o treino.")
    throw IllegalArgumentException("A OpenAI não devolveu o treino.")
}

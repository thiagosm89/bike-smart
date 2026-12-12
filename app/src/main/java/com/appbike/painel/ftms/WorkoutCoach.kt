package com.appbike.painel.ftms

import com.appbike.painel.data.Rider
import org.json.JSONArray
import org.json.JSONObject

const val COACH_MODEL = "gpt-6.3-astra"

data class CoachExchange(
    val personSaid: String,
    val assistantRaw: String,
    val assistantShown: String,
)

data class CoachTurnResult(
    val ready: Boolean,
    val reply: String,
    val workouts: List<Workout>,
)

fun coachRequestJson(
    rider: Rider,
    todayYear: Int,
    history: List<CoachExchange>,
    nextPersonText: String,
): String {
    val messages = JSONArray().put(
        JSONObject().put("role", "developer").put("content", coachDeveloper(rider, todayYear)),
    )
    history.takeLast(12).forEach { exchange ->
        messages.put(JSONObject().put("role", "user").put("content", exchange.personSaid))
        if (exchange.assistantRaw.isNotBlank()) {
            messages.put(JSONObject().put("role", "assistant").put("content", exchange.assistantRaw))
        }
    }
    messages.put(JSONObject().put("role", "user").put("content", nextPersonText.trim().take(2000)))
    return JSONObject()
        .put("model", COACH_MODEL)
        .put("reasoning_effort", "low")
        .put(
            "response_format",
            JSONObject()
                .put("type", "json_schema")
                .put(
                    "json_schema",
                    JSONObject()
                        .put("name", "conversa_treino")
                        .put("strict", true)
                        .put("schema", coachSchema()),
                ),
        )
        .put("messages", messages)
        .toString()
}

fun coachMemoryRaw(turn: CoachTurnResult): String {
    val workouts = JSONArray()
    if (turn.ready) {
        turn.workouts.forEach { workout ->
            val steps = JSONArray()
            workout.steps.forEach { step ->
                steps.put(
                    JSONObject()
                        .put("name", step.name)
                        .put("durationSec", step.durationSec)
                        .put("level", step.level),
                )
            }
            workouts.put(
                JSONObject()
                    .put("name", workout.name)
                    .put("importance", workout.importance)
                    .put("basis", workout.basis)
                    .put("steps", steps),
            )
        }
    }
    return JSONObject()
        .put("ready", turn.ready && workouts.length() > 0)
        .put("reply", turn.reply)
        .put("workouts", workouts)
        .toString()
}

fun parseCoachReply(raw: String, nextId: () -> String = ::newId): CoachTurnResult {
    val obj = try {
        JSONObject(stripJsonFence(raw))
    } catch (_: Exception) {
        throw IllegalArgumentException("A resposta da OpenAI não veio em JSON.")
    }
    val reply = obj.optString("reply", "").trim().take(800)
    val ready = obj.optBoolean("ready", false)
    val workouts = parseCoachWorkouts(obj.optJSONArray("workouts"), nextId)
    if (!ready || workouts.isEmpty()) {
        if (reply.isBlank()) throw IllegalArgumentException("A OpenAI não fez a pergunta.")
        return CoachTurnResult(ready = false, reply = reply, workouts = emptyList())
    }
    return CoachTurnResult(ready = true, reply = reply, workouts = workouts)
}

private fun coachDeveloper(rider: Rider, todayYear: Int): String {
    val age = ageYears(rider.birthYear, todayYear)
    val gap = rider.weightKg - rider.goalWeightKg
    return """
Você conversa em português para montar treinos de bike ergométrica. A marcha magnética vai de 1 (mais leve) a 32 (mais pesado).
O perfil já está abaixo. Não pergunte de novo nome, sexo, idade, peso, altura nem meta.
A conversa anterior chega nas mensagens. Não repita pergunta cuja resposta já esteja no perfil ou nessa conversa.
Se o objetivo, o tempo disponível ou o quanto a pessoa aguenta ainda não estiver claro, faça uma só pergunta, com ready false, reply com a pergunta e workouts vazio.
Quando der para decidir, ready true. Devolva um treino se um basta. Devolva mais de um só quando isso cumprir melhor o objetivo, no máximo 4.
Cada treino precisa de importance (por que aquele treino importa para o objetivo desta pessoa) e basis (o princípio técnico da decisão: progressão, intervalado, contínuo moderado, aquecimento e volta à calma). Sem diagnóstico médico e sem citar estudo inventado.
Blocos: nome, durationSec de 15 a 1200, level de 1 a 32, no máximo 24 por treino. Treino acima de 8 minutos começa com aquecimento e termina com volta à calma.

Pessoa: ${rider.name}
Sexo: ${rider.sex.label}
Idade: $age anos
Peso atual: ${rider.weightKg} kg
Altura: ${rider.heightCm} cm
Peso desejado: ${rider.goalWeightKg} kg
Diferença para a meta: $gap kg
""".trimIndent()
}

private fun coachSchema(): JSONObject {
    val step = JSONObject()
        .put("type", "object")
        .put("additionalProperties", false)
        .put("required", JSONArray().put("name").put("durationSec").put("level"))
        .put(
            "properties",
            JSONObject()
                .put("name", JSONObject().put("type", "string"))
                .put("durationSec", JSONObject().put("type", "integer"))
                .put("level", JSONObject().put("type", "integer")),
        )
    val workout = JSONObject()
        .put("type", "object")
        .put("additionalProperties", false)
        .put("required", JSONArray().put("name").put("importance").put("basis").put("steps"))
        .put(
            "properties",
            JSONObject()
                .put("name", JSONObject().put("type", "string"))
                .put("importance", JSONObject().put("type", "string"))
                .put("basis", JSONObject().put("type", "string"))
                .put("steps", JSONObject().put("type", "array").put("items", step)),
        )
    return JSONObject()
        .put("type", "object")
        .put("additionalProperties", false)
        .put("required", JSONArray().put("ready").put("reply").put("workouts"))
        .put(
            "properties",
            JSONObject()
                .put("ready", JSONObject().put("type", "boolean"))
                .put("reply", JSONObject().put("type", "string"))
                .put("workouts", JSONObject().put("type", "array").put("items", workout)),
        )
}

private fun parseCoachWorkouts(array: JSONArray?, nextId: () -> String): List<Workout> {
    if (array == null) return emptyList()
    return buildList {
        val count = minOf(array.length(), 4)
        for (index in 0 until count) {
            val item = array.optJSONObject(index) ?: continue
            val importance = item.optString("importance", "").trim().take(600)
            val basis = item.optString("basis", "").trim().take(600)
            if (importance.isBlank() || basis.isBlank()) continue
            val steps = parseCoachSteps(item.optJSONArray("steps"), nextId)
            if (steps.isEmpty()) continue
            val name = item.optString("name", "").trim().take(80).ifBlank { "Treino por voz" }
            add(Workout(id = nextId(), name = name, steps = steps, importance = importance, basis = basis))
        }
    }
}

private fun parseCoachSteps(array: JSONArray?, nextId: () -> String): List<WorkoutStep> {
    if (array == null) return emptyList()
    return buildList {
        val count = minOf(array.length(), 24)
        for (index in 0 until count) {
            val step = array.optJSONObject(index) ?: continue
            val duration = flexibleInt(step, "durationSec") ?: continue
            val level = flexibleInt(step, "level") ?: continue
            val stepName = step.optString("name", "").trim().take(40).ifBlank { "Bloco" }
            add(
                WorkoutStep(
                    id = nextId(),
                    name = stepName,
                    durationSec = duration.coerceIn(15, 1200),
                    level = level.coerceIn(1, 32),
                ),
            )
        }
    }
}

internal fun stripJsonFence(raw: String): String {
    val trimmed = raw.trim()
    if (!trimmed.startsWith("```")) return trimmed
    return trimmed
        .removePrefix("```json")
        .removePrefix("```JSON")
        .removePrefix("```")
        .removeSuffix("```")
        .trim()
}

private fun flexibleInt(obj: JSONObject, key: String): Int? {
    if (!obj.has(key) || obj.isNull(key)) return null
    return when (val value = obj.get(key)) {
        is Int -> value
        is Number -> value.toInt()
        is String -> value.toIntOrNull()
        else -> null
    }
}

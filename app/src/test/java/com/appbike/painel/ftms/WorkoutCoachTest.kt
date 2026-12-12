package com.appbike.painel.ftms

import com.appbike.painel.data.Rider
import com.appbike.painel.data.Sex
import com.appbike.painel.net.coachReplyText
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutCoachTest {
    private val rider = Rider("r1", "Thiago", Sex.MASCULINO, 1990, 104.0, 180, 85.0)

    @Test
    fun requestKeepsProfileAndEarlierAnswers() {
        val history = listOf(
            CoachExchange(
                personSaid = "quero emagrecer",
                assistantRaw = """{"ready":false,"reply":"Quantos minutos você tem?","workouts":[]}""",
                assistantShown = "Quantos minutos você tem?",
            ),
        )
        val body = coachRequestJson(rider, 2026, history, "vinte minutos")
        val json = JSONObject(body)
        assertEquals(COACH_MODEL, json.getString("model"))
        assertTrue(body.contains("Thiago"))
        assertTrue(body.contains("104.0 kg"))
        assertTrue(body.contains("36 anos"))
        assertTrue(body.contains("quero emagrecer"))
        assertTrue(body.contains("Quantos minutos você tem?"))
        assertTrue(body.contains("vinte minutos"))
        assertFalse(body.contains("sk-"))
        val messages = json.getJSONArray("messages")
        assertEquals("developer", messages.getJSONObject(0).getString("role"))
        assertEquals("assistant", messages.getJSONObject(2).getString("role"))
        assertEquals("user", messages.getJSONObject(3).getString("role"))
    }

    @Test
    fun unclearGoalStaysAQuestion() {
        val turn = parseCoachReply("""{"ready":false,"reply":"Quantos minutos você tem hoje?","workouts":[]}""")
        assertFalse(turn.ready)
        assertEquals("Quantos minutos você tem hoje?", turn.reply)
        assertTrue(turn.workouts.isEmpty())
    }

    @Test
    fun readyReplyCanBringMoreThanOneWorkoutWithRationale() {
        val raw = """
            {"ready":true,"reply":"Separei dois treinos.","workouts":[
              {"name":"Curto","importance":"Cabe num dia corrido.","basis":"Contínuo moderado.","steps":[
                {"name":"Solta","durationSec":5,"level":0}
              ]},
              {"name":"Longo","importance":"Aumenta o gasto.","basis":"Progressão de carga.","steps":[
                {"name":"Tiro","durationSec":9000,"level":40}
              ]}
            ]}
        """.trimIndent()
        var n = 0
        val turn = parseCoachReply(raw) { "id-${n++}" }
        assertTrue(turn.ready)
        assertEquals(2, turn.workouts.size)
        assertEquals("Cabe num dia corrido.", turn.workouts[0].importance)
        assertEquals("Contínuo moderado.", turn.workouts[0].basis)
        assertEquals(15, turn.workouts[0].steps[0].durationSec)
        assertEquals(1, turn.workouts[0].steps[0].level)
        assertEquals(1200, turn.workouts[1].steps[0].durationSec)
        assertEquals(32, turn.workouts[1].steps[0].level)
    }

    @Test
    fun workoutWithoutRationaleIsDropped() {
        val raw = """
            {"ready":true,"reply":"Ficou só o completo.","workouts":[
              {"name":"Sem texto","importance":"","basis":"Intervalado.","steps":[{"name":"A","durationSec":60,"level":8}]},
              {"name":"Completo","importance":"Serve à meta.","basis":"Intervalado.","steps":[{"name":"B","durationSec":60,"level":10}]}
            ]}
        """.trimIndent()
        val turn = parseCoachReply(raw)
        assertEquals(listOf("Completo"), turn.workouts.map { it.name })
    }

    @Test
    fun replyTextReadsTheAssistantContent() {
        val raw = """{"choices":[{"message":{"role":"assistant","content":"{\"ready\":false}"}}]}"""
        assertTrue(coachReplyText(raw).contains("\"ready\":false"))
    }
}

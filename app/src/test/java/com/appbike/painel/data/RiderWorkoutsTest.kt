package com.appbike.painel.data

import com.appbike.painel.ftms.Workout
import com.appbike.painel.ftms.WorkoutStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RiderWorkoutsTest {
    @Test
    fun legacyListBelongsToTheSelectedPerson() {
        val raw = """[{"id":"w1","name":"Meu","steps":[{"id":"s1","name":"Bloco","durationSec":60,"level":10}]}]"""
        val library = parseWorkoutLibrary(raw, "w1", "thiago")
        assertEquals(listOf("thiago"), library.people.keys.toList())
        assertEquals("Meu", library.people.getValue("thiago").items.single().name)
        assertEquals("w1", library.people.getValue("thiago").selectedId)
        assertNull(library.people["aline"])
    }

    @Test
    fun twoPeopleKeepSeparateLists() {
        val thiago = Workout("a", "Curto", listOf(WorkoutStep("s", "Tiro", 30, 20)))
        val aline = Workout("b", "Leve", listOf(WorkoutStep("s2", "Plano", 120, 6)))
        val stored = serializeWorkoutLibrary(
            WorkoutLibrary(
                mapOf(
                    "thiago" to RiderPlan("a", listOf(thiago)),
                    "aline" to RiderPlan("b", listOf(aline)),
                ),
            ),
        )
        val library = parseWorkoutLibrary(stored, null, "ignored")
        assertEquals("Curto", library.people.getValue("thiago").items.single().name)
        assertEquals(20, library.people.getValue("thiago").items.single().steps.single().level)
        assertEquals("Leve", library.people.getValue("aline").items.single().name)
        assertEquals("b", library.people.getValue("aline").selectedId)
    }
}

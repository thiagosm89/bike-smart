package com.appbike.painel.data

import com.appbike.painel.ftms.Workout
import org.json.JSONArray
import org.json.JSONObject

internal data class RiderPlan(
    val selectedId: String?,
    val items: List<Workout>,
)

internal data class WorkoutLibrary(
    val people: Map<String, RiderPlan>,
)

internal fun parseWorkoutLibrary(raw: String?, legacySelected: String?, ownerId: String): WorkoutLibrary {
    if (raw.isNullOrBlank()) return WorkoutLibrary(emptyMap())
    val trimmed = raw.trim()
    if (trimmed.startsWith("[")) {
        val items = parseWorkouts(trimmed)
        if (items.isEmpty()) return WorkoutLibrary(emptyMap())
        val selected = legacySelected?.takeIf { id -> items.any { it.id == id } }
        return WorkoutLibrary(mapOf(ownerId to RiderPlan(selected, items)))
    }
    val peopleJson = JSONObject(trimmed).optJSONObject("people") ?: return WorkoutLibrary(emptyMap())
    val people = buildMap {
        val keys = peopleJson.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val entry = peopleJson.getJSONObject(key)
            val items = parseWorkouts(entry.optJSONArray("items")?.toString() ?: "[]")
            val selected = entry.optString("selected", "")
                .takeIf { id -> id.isNotBlank() && items.any { it.id == id } }
            put(key, RiderPlan(selected, items))
        }
    }
    return WorkoutLibrary(people)
}

internal fun serializeWorkoutLibrary(library: WorkoutLibrary): String {
    val people = JSONObject()
    library.people.forEach { (key, plan) ->
        val entry = JSONObject()
        if (plan.selectedId != null) entry.put("selected", plan.selectedId)
        entry.put("items", JSONArray(serializeWorkouts(plan.items)))
        people.put(key, entry)
    }
    return JSONObject().put("people", people).toString()
}

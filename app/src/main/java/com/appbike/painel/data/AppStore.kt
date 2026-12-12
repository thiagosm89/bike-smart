package com.appbike.painel.data

import android.content.Context
import com.appbike.painel.audio.RideTrack
import com.appbike.painel.ftms.ResistanceCommandFormat
import com.appbike.painel.ftms.Workout
import com.appbike.painel.ftms.WorkoutStep
import com.appbike.painel.ftms.defaultWorkouts
import org.json.JSONArray
import org.json.JSONObject

class AppStore(context: Context) {
    private val prefs = context.getSharedPreferences("smart13k", Context.MODE_PRIVATE)

    fun loadWorkouts(): List<Workout> {
        val raw = prefs.getString(KEY_WORKOUTS, null) ?: return defaultWorkouts().also(::saveWorkouts)
        return try {
            val parsed = parseWorkouts(raw)
            parsed.ifEmpty { defaultWorkouts().also(::saveWorkouts) }
        } catch (_: Exception) {
            defaultWorkouts()
        }
    }

    fun saveWorkouts(workouts: List<Workout>) {
        prefs.edit().putString(KEY_WORKOUTS, serializeWorkouts(workouts)).apply()
    }

    var selectedWorkoutId: String?
        get() = prefs.getString(KEY_SELECTED, null)
        set(value) {
            prefs.edit().putString(KEY_SELECTED, value).apply()
        }

    var lastAddress: String?
        get() = prefs.getString(KEY_ADDRESS, null)
        set(value) {
            prefs.edit().putString(KEY_ADDRESS, value).apply()
        }

    var lastName: String?
        get() = prefs.getString(KEY_NAME, null)
        set(value) {
            prefs.edit().putString(KEY_NAME, value).apply()
        }

    var autoReconnect: Boolean
        get() = prefs.getBoolean(KEY_AUTO, true)
        set(value) {
            prefs.edit().putBoolean(KEY_AUTO, value).apply()
        }

    fun loadTracks(): List<RideTrack> {
        val raw = prefs.getString(KEY_TRACKS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    val uri = item.getString("uri")
                    if (uri.isNotBlank()) add(RideTrack(uri, item.optString("title", "Faixa")))
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveTracks(tracks: List<RideTrack>) {
        val array = JSONArray()
        tracks.forEach { track ->
            array.put(JSONObject().put("uri", track.uri).put("title", track.title))
        }
        prefs.edit().putString(KEY_TRACKS, array.toString()).apply()
    }

    var formatOverride: ResistanceCommandFormat?
        get() = prefs.getString(KEY_FORMAT, null)?.let { name ->
            ResistanceCommandFormat.entries.firstOrNull { it.name == name }
        }
        set(value) {
            prefs.edit().putString(KEY_FORMAT, value?.name).apply()
        }

    companion object {
        private const val KEY_WORKOUTS = "workouts"
        private const val KEY_SELECTED = "selected"
        private const val KEY_ADDRESS = "address"
        private const val KEY_NAME = "name"
        private const val KEY_AUTO = "auto"
        private const val KEY_FORMAT = "format"
        private const val KEY_TRACKS = "tracks"
    }
}

internal fun serializeWorkouts(workouts: List<Workout>): String {
    val array = JSONArray()
    workouts.forEach { workout ->
        val steps = JSONArray()
        workout.steps.forEach { step ->
            steps.put(
                JSONObject()
                    .put("id", step.id)
                    .put("name", step.name)
                    .put("durationSec", step.durationSec)
                    .put("level", step.level),
            )
        }
        array.put(
            JSONObject()
                .put("id", workout.id)
                .put("name", workout.name)
                .put("steps", steps),
        )
    }
    return array.toString()
}

internal fun parseWorkouts(raw: String): List<Workout> {
    val array = JSONArray(raw)
    return buildList {
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val stepsJson = obj.getJSONArray("steps")
            val steps = buildList {
                for (s in 0 until stepsJson.length()) {
                    val step = stepsJson.getJSONObject(s)
                    add(
                        WorkoutStep(
                            id = step.getString("id"),
                            name = step.getString("name"),
                            durationSec = step.getInt("durationSec"),
                            level = step.getInt("level"),
                        ),
                    )
                }
            }
            add(
                Workout(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    steps = steps,
                ),
            )
        }
    }
}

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

    fun tracksForStartup(defaults: List<RideTrack>): List<RideTrack> {
        if (!prefs.contains(KEY_TRACKS)) {
            saveTracks(defaults)
            return defaults
        }
        return loadTracks()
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

    fun loadRiders(): List<Rider> {
        val raw = prefs.getString(KEY_RIDERS, null) ?: return emptyList()
        return try {
            parseRiders(raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveRiders(riders: List<Rider>) {
        prefs.edit().putString(KEY_RIDERS, ridersToJson(riders)).apply()
    }

    var selectedRiderId: String?
        get() = prefs.getString(KEY_RIDER, null)
        set(value) {
            prefs.edit().putString(KEY_RIDER, value).apply()
        }

    fun loadHistory(): List<RideRecord> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return try {
            parseHistory(raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveHistory(records: List<RideRecord>) {
        prefs.edit().putString(KEY_HISTORY, historyToJson(records)).apply()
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
        private const val KEY_RIDERS = "riders"
        private const val KEY_RIDER = "rider"
        private const val KEY_HISTORY = "history"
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

internal fun ridersToJson(riders: List<Rider>): String {
    val array = JSONArray()
    riders.forEach { rider ->
        array.put(
            JSONObject()
                .put("id", rider.id)
                .put("name", rider.name)
                .put("sex", rider.sex.name)
                .put("birthYear", rider.birthYear)
                .put("weightKg", rider.weightKg)
                .put("heightCm", rider.heightCm)
                .put("goalWeightKg", rider.goalWeightKg),
        )
    }
    return array.toString()
}

internal fun parseRiders(raw: String): List<Rider> {
    val array = JSONArray(raw)
    return buildList {
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val sex = Sex.entries.firstOrNull { it.name == obj.getString("sex") } ?: Sex.FEMININO
            add(
                Rider(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    sex = sex,
                    birthYear = obj.getInt("birthYear"),
                    weightKg = obj.getDouble("weightKg"),
                    heightCm = obj.getInt("heightCm"),
                    goalWeightKg = obj.getDouble("goalWeightKg"),
                ),
            )
        }
    }
}

internal fun historyToJson(records: List<RideRecord>): String {
    val array = JSONArray()
    records.forEach { record ->
        array.put(
            JSONObject()
                .put("id", record.id)
                .put("riderId", record.riderId)
                .put("startedAtMs", record.startedAtMs)
                .put("durationMs", record.durationMs)
                .put("distanceKm", record.distanceKm)
                .put("calories", record.calories)
                .put("avgSpeedKmh", record.avgSpeedKmh)
                .put("avgPowerW", record.avgPowerW)
                .put("avgCadence", record.avgCadence)
                .put("title", record.title),
        )
    }
    return array.toString()
}

internal fun parseHistory(raw: String): List<RideRecord> {
    val array = JSONArray(raw)
    return buildList {
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            add(
                RideRecord(
                    id = obj.getString("id"),
                    riderId = obj.getString("riderId"),
                    startedAtMs = obj.getLong("startedAtMs"),
                    durationMs = obj.getLong("durationMs"),
                    distanceKm = obj.getDouble("distanceKm"),
                    calories = obj.getDouble("calories"),
                    avgSpeedKmh = obj.getDouble("avgSpeedKmh"),
                    avgPowerW = obj.getInt("avgPowerW"),
                    avgCadence = obj.getInt("avgCadence"),
                    title = obj.getString("title"),
                ),
            )
        }
    }
}

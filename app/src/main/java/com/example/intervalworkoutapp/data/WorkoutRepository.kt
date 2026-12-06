package com.example.intervalworkoutapp.data

import android.content.Context
import com.example.intervalworkoutapp.model.Interval
import com.example.intervalworkoutapp.model.IntervalType
import com.example.intervalworkoutapp.model.Workout
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Stores workouts in a single JSON file in the app's private storage.
 * Writes go through a temporary file and are renamed into place, so a crash
 * mid-write cannot leave a truncated workout list behind.
 */
object WorkoutRepository {

    private const val FILE_NAME = "workouts.json"
    private const val KEY_WORKOUTS = "workouts"

    private var loaded = false
    private val workouts = mutableListOf<Workout>()

    @Synchronized
    fun all(context: Context): List<Workout> {
        ensureLoaded(context)
        return workouts.toList()
    }

    @Synchronized
    fun find(context: Context, id: String): Workout? {
        ensureLoaded(context)
        return workouts.firstOrNull { it.id == id }
    }

    @Synchronized
    fun create(context: Context, name: String, color: String = ""): Workout {
        ensureLoaded(context)
        val workout = Workout(name = name, color = color)
        workouts.add(workout)
        persist(context)
        return workout
    }

    @Synchronized
    fun update(context: Context, workout: Workout) {
        ensureLoaded(context)
        val index = workouts.indexOfFirst { it.id == workout.id }
        if (index >= 0) workouts[index] = workout else workouts.add(workout)
        persist(context)
    }

    @Synchronized
    fun delete(context: Context, id: String) {
        ensureLoaded(context)
        workouts.removeAll { it.id == id }
        persist(context)
    }

    /** Reorders the list in memory; the caller saves once the drag finishes. */
    @Synchronized
    fun move(from: Int, to: Int) {
        if (from !in workouts.indices || to !in workouts.indices || from == to) return
        workouts.add(to, workouts.removeAt(from))
    }

    /** Writes the current list, keeping its order, to disk. */
    @Synchronized
    fun save(context: Context) {
        ensureLoaded(context)
        persist(context)
    }

    @Synchronized
    fun duplicate(context: Context, id: String): Workout? {
        ensureLoaded(context)
        val index = workouts.indexOfFirst { it.id == id }
        if (index < 0) return null
        val source = workouts[index]
        // A duplicate keeps the source's name, so it reads as the same workout.
        val copy = source.copyWithNewIds()
        workouts.add(index + 1, copy)
        persist(context)
        return copy
    }

    private fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        val file = File(context.applicationContext.filesDir, FILE_NAME)
        if (!file.exists()) return
        val raw = runCatching { file.readText() }.getOrNull() ?: return
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return
        val array = root.optJSONArray(KEY_WORKOUTS) ?: return
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            workouts.add(item.toWorkout())
        }
    }

    private fun persist(context: Context) {
        val array = JSONArray()
        workouts.forEach { array.put(it.toJson()) }
        val root = JSONObject().put(KEY_WORKOUTS, array)

        val directory = context.applicationContext.filesDir
        val target = File(directory, FILE_NAME)
        val temp = File(directory, "$FILE_NAME.tmp")
        runCatching {
            temp.writeText(root.toString())
            if (!temp.renameTo(target)) {
                target.writeText(root.toString())
                temp.delete()
            }
        }
    }
}

private fun Interval.toJson(): JSONObject = JSONObject()
    .put("id", id)
    .put("type", type.name)
    .put("durationSeconds", durationSeconds)
    .put("description", description)

private fun Workout.toJson(): JSONObject = JSONObject()
    .put("id", id)
    .put("name", name)
    .put("color", color)
    .put(
        "intervals",
        JSONArray().apply { intervals.forEach { put(it.toJson()) } }
    )

private fun JSONObject.toWorkout(): Workout {
    val intervalArray = optJSONArray("intervals") ?: JSONArray()
    val intervals = buildList {
        for (index in 0 until intervalArray.length()) {
            val item = intervalArray.optJSONObject(index) ?: continue
            add(
                Interval(
                    id = item.optString("id").ifBlank { Interval.newId() },
                    type = IntervalType.fromStorage(item.optString("type")),
                    durationSeconds = item.optInt("durationSeconds", Interval.DEFAULT_DURATION_SECONDS)
                        .coerceIn(Interval.MIN_DURATION_SECONDS, Interval.MAX_DURATION_SECONDS),
                    description = item.optString("description")
                )
            )
        }
    }
    return Workout(
        id = optString("id").ifBlank { Workout.newId() },
        name = optString("name"),
        intervals = intervals,
        color = optString("color")
    )
}

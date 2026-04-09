/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.routines

import android.content.Context
import android.util.Log
import xyz.simoneesposito.openassistant.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class RoutineManager(private val context: Context) {

    companion object {
        private const val TAG = "RoutineManager"
        private val VALID_STEP_TYPES = setOf("weather", "notifications", "speak", "media_play", "flashlight_on")
    }

    private val file = File(context.filesDir, "routines.json")
    private val _routines = MutableStateFlow<List<Routine>>(emptyList())
    val routines: StateFlow<List<Routine>> = _routines.asStateFlow()

    init {
        loadRoutines()
    }

    fun findByTrigger(message: String): Routine? {
        val lower = message.lowercase().trim()
        return _routines.value.firstOrNull { routine ->
            val pattern = "\\b${Regex.escape(routine.triggerPhrase.lowercase())}\\b"
            Regex(pattern).containsMatchIn(lower)
        }
    }

    fun saveRoutine(routine: Routine) {
        _routines.value = _routines.value.filter { it.id != routine.id } + routine
        persistRoutines()
    }

    fun deleteRoutine(id: String) {
        _routines.value = _routines.value.filter { it.id != id }
        persistRoutines()
    }

    private fun loadRoutines() {
        if (!file.exists()) {
            // Create default "Good morning" routine
            _routines.value = listOf(
                Routine(
                    name = context.getString(R.string.routine_good_morning_name),
                    triggerPhrase = context.getString(R.string.routine_good_morning_trigger),
                    steps = listOf(
                        RoutineStep(type = "weather", params = mapOf("location" to "current")),
                        RoutineStep(type = "notifications"),
                        RoutineStep(type = "speak", params = mapOf("text" to context.getString(R.string.routine_good_morning_greeting)))
                    )
                )
            )
            persistRoutines()
            return
        }
        try {
            val json = JSONArray(file.readText())
            val list = mutableListOf<Routine>()
            for (i in 0 until json.length()) {
                try {
                    val obj = json.getJSONObject(i)
                    val stepsArr = obj.getJSONArray("steps")
                    val steps = mutableListOf<RoutineStep>()
                    for (j in 0 until stepsArr.length()) {
                        val stepObj = stepsArr.getJSONObject(j)
                        val stepType = stepObj.getString("type")
                        if (stepType !in VALID_STEP_TYPES) {
                            Log.w(TAG, "Skipping unknown step type: $stepType")
                            continue
                        }
                        val params = mutableMapOf<String, String>()
                        val paramsObj = stepObj.optJSONObject("params")
                        if (paramsObj != null) {
                            paramsObj.keys().forEach { key -> params[key] = paramsObj.getString(key) }
                        }
                        steps.add(RoutineStep(type = stepType, params = params))
                    }
                    list.add(Routine(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        triggerPhrase = obj.getString("triggerPhrase"),
                        steps = steps
                    ))
                } catch (e: Exception) {
                    Log.w(TAG, "Skipping corrupted routine entry at index $i", e)
                }
            }
            _routines.value = list
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load routines", e)
            _routines.value = emptyList()
        }
    }

    private fun persistRoutines() {
        val arr = JSONArray()
        _routines.value.forEach { routine ->
            val obj = JSONObject().apply {
                put("id", routine.id)
                put("name", routine.name)
                put("triggerPhrase", routine.triggerPhrase)
                put("steps", JSONArray().apply {
                    routine.steps.forEach { step ->
                        put(JSONObject().apply {
                            put("type", step.type)
                            put("params", JSONObject(step.params))
                        })
                    }
                })
            }
            arr.put(obj)
        }
        file.writeText(arr.toString(2))
    }
}

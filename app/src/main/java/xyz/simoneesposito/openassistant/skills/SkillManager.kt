/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.skills

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SkillManager(context: Context) {

    companion object {
        private const val TAG = "SkillManager"
    }

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val file = File(context.filesDir, "custom_skills.json")
    private val prefs = context.getSharedPreferences("skill_prefs", Context.MODE_PRIVATE)

    private val _skills = MutableStateFlow<List<Skill>>(emptyList())
    val skills: StateFlow<List<Skill>> = _skills.asStateFlow()

    private val _activeSkill = MutableStateFlow<Skill?>(null)
    val activeSkill: StateFlow<Skill?> = _activeSkill.asStateFlow()

    private val _autoActivate = MutableStateFlow(false)
    val autoActivate: StateFlow<Boolean> = _autoActivate.asStateFlow()

    init {
        loadSkills()
        _autoActivate.value = prefs.getBoolean("auto_activate", false)
    }

    fun setAutoActivate(enabled: Boolean) {
        _autoActivate.value = enabled
        prefs.edit { putBoolean("auto_activate", enabled) }
    }

    fun activateSkill(id: String) {
        _activeSkill.value = _skills.value.firstOrNull { it.id == id }
    }

    fun deactivateSkill() {
        _activeSkill.value = null
    }

    fun getActiveSystemPrompt(): String? {
        return _activeSkill.value?.systemPrompt
    }

    fun findSkillByTrigger(message: String): Skill? {
        val lower = message.lowercase().trim()
        return _skills.value.firstOrNull { skill ->
            skill.triggerPhrases.any { trigger ->
                val pattern = "\\b${Regex.escape(trigger.lowercase())}\\b"
                Regex(pattern).containsMatchIn(lower)
            }
        }
    }

    fun addSkill(skill: Skill) {
        _skills.value += skill
        persistCustomSkills()
    }

    fun updateSkill(updated: Skill) {
        _skills.value = _skills.value.map { if (it.id == updated.id) updated else it }
        if (_activeSkill.value?.id == updated.id) _activeSkill.value = updated
        persistCustomSkills()
    }

    fun removeSkill(id: String) {
        val skill = _skills.value.firstOrNull { it.id == id } ?: return
        if (_activeSkill.value?.id == id) _activeSkill.value = null

        if (skill.isBuiltIn) {
            // Track hidden built-in skills
            val hidden = getHiddenBuiltInIds().toMutableSet()
            hidden.add(id)
            prefs.edit { putStringSet("hidden_builtins", hidden) }
        }

        _skills.value = _skills.value.filter { it.id != id }
        persistCustomSkills()
    }

    fun resetToDefaults() {
        _activeSkill.value = null
        prefs.edit { remove("hidden_builtins") }
        file.delete()
        _skills.value = BUILT_IN_SKILLS.toList()
    }

    private fun getHiddenBuiltInIds(): Set<String> {
        return prefs.getStringSet("hidden_builtins", emptySet()) ?: emptySet()
    }

    private fun loadSkills() {
        val hiddenIds = getHiddenBuiltInIds()
        val visibleBuiltIns = BUILT_IN_SKILLS.filter { it.id !in hiddenIds }
        val customSkills = loadCustomSkills()
        _skills.value = visibleBuiltIns + customSkills
    }

    private fun loadCustomSkills(): List<Skill> {
        if (!file.exists()) return emptyList()
        return try {
            val arr = JSONArray(file.readText())
            val list = mutableListOf<Skill>()
            for (i in 0 until arr.length()) {
                try {
                    val obj = arr.getJSONObject(i)
                    val triggers = mutableListOf<String>()
                    val triggersArr = obj.optJSONArray("triggerPhrases")
                    if (triggersArr != null) {
                        for (j in 0 until triggersArr.length()) {
                            triggers.add(triggersArr.getString(j))
                        }
                    }
                    list.add(Skill(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        icon = obj.optString("icon", "🔧"),
                        description = obj.optString("description", ""),
                        systemPrompt = obj.getString("systemPrompt"),
                        triggerPhrases = triggers,
                        isBuiltIn = false
                    ))
                } catch (e: Exception) {
                    Log.w(TAG, "Skipping corrupted skill entry at index $i", e)
                }
            }
            list
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load custom skills", e)
            emptyList()
        }
    }

    private fun persistCustomSkills() {
        val customSkills = _skills.value.filter { !it.isBuiltIn }
        val arr = JSONArray()
        customSkills.forEach { skill ->
            arr.put(JSONObject().apply {
                put("id", skill.id)
                put("name", skill.name)
                put("icon", skill.icon)
                put("description", skill.description)
                put("systemPrompt", skill.systemPrompt)
                put("triggerPhrases", JSONArray(skill.triggerPhrases))
            })
        }
        ioScope.launch {
            try {
                file.writeText(arr.toString(2))
            } catch (e: Exception) {
                Log.e(TAG, "Failed to persist skills", e)
            }
        }
    }
}

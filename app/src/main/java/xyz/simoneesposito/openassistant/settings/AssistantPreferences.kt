/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "assistant_prefs")

class AssistantPreferences(private val context: Context) {

    companion object {
        private val KEY_AI_BACKEND = stringPreferencesKey("ai_backend")
    }

    val aiBackend: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_AI_BACKEND] ?: "cpu"
    }

    suspend fun setAiBackend(backend: String) {
        context.dataStore.edit { prefs -> prefs[KEY_AI_BACKEND] = backend }
    }
}

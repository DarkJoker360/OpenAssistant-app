/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.setup

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

class SetupManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("openassistant_setup", Context.MODE_PRIVATE)

    val isSetupComplete: Boolean
        get() = prefs.getBoolean(KEY_SETUP_COMPLETE, false)

    val isModelsDownloaded: Boolean
        get() = prefs.getBoolean(KEY_MODELS_DOWNLOADED, false)

    val isMicPermissionGranted: Boolean
        get() = prefs.getBoolean(KEY_MIC_GRANTED, false)

    val isDefaultAssistant: Boolean
        get() = prefs.getBoolean(KEY_DEFAULT_ASSISTANT, false)

    fun markSetupComplete() {
        prefs.edit { putBoolean(KEY_SETUP_COMPLETE, true) }
    }

    fun markModelsDownloaded() {
        prefs.edit { putBoolean(KEY_MODELS_DOWNLOADED, true) }
    }

    fun markMicPermissionGranted(granted: Boolean) {
        prefs.edit { putBoolean(KEY_MIC_GRANTED, granted) }
    }

    fun markDefaultAssistant(isDefault: Boolean) {
        prefs.edit { putBoolean(KEY_DEFAULT_ASSISTANT, isDefault) }
    }

    fun resetSetup() {
        prefs.edit { clear() }
    }

    companion object {
        private const val KEY_SETUP_COMPLETE = "setup_complete"
        private const val KEY_MODELS_DOWNLOADED = "models_downloaded"
        private const val KEY_MIC_GRANTED = "mic_granted"
        private const val KEY_DEFAULT_ASSISTANT = "default_assistant"
    }
}

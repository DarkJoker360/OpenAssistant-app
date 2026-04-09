/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.assistant

import android.service.voice.VoiceInteractionService
import android.util.Log

class OpenAssistantInteractionService : VoiceInteractionService() {

    companion object {
        private const val TAG = "OAInteractionService"
    }

    override fun onReady() {
        super.onReady()
        Log.i(TAG, "VoiceInteractionService is ready — OpenAssistant is the system assistant")
    }

    override fun onShutdown() {
        super.onShutdown()
        Log.i(TAG, "VoiceInteractionService shutting down")
    }
}

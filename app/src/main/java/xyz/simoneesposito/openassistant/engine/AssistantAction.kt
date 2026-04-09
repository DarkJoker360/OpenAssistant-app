/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.engine

sealed class AssistantAction {

    // Navigation & Maps
    data class ShowMap(
        val location: String,
        val latitude: Double? = null,
        val longitude: Double? = null
    ) : AssistantAction()

    // Calendar
    data class CreateCalendarEvent(
        val title: String,
        val description: String = "",
        val startTime: String = "",
        val endTime: String = "",
        val location: String = ""
    ) : AssistantAction()

    // Contacts
    data class CreateContact(
        val name: String,
        val phone: String = "",
        val email: String = ""
    ) : AssistantAction()

    // Email
    data class SendEmail(
        val to: String,
        val subject: String = "",
        val body: String = ""
    ) : AssistantAction()

    // Phone
    data class MakeCall(val number: String) : AssistantAction()
    data class SendSms(val number: String, val message: String) : AssistantAction()

    // System Controls
    data class SetFlashlight(val on: Boolean) : AssistantAction()
    data object OpenWifiSettings : AssistantAction()
    data object OpenBluetoothSettings : AssistantAction()
    data class SetAlarm(val hour: Int, val minute: Int, val label: String = "") : AssistantAction()
    data class SetTimer(val seconds: Int, val label: String = "") : AssistantAction()
    data class SetReminder(val text: String, val hour: Int? = null, val minute: Int? = null, val delayMinutes: Int? = null) : AssistantAction()
    data class SetBrightness(val level: Int) : AssistantAction() // 0-100
    data class SetDoNotDisturb(val on: Boolean) : AssistantAction()

    // Apps
    data class OpenApp(val packageName: String) : AssistantAction()
    data class WebSearch(val query: String) : AssistantAction()
    data class Weather(val location: String) : AssistantAction()

    // Media
    data class MediaControl(val action: String) : AssistantAction() // action = "play", "pause", "next", "previous"
    data class PlayMusic(val query: String, val app: String? = null) : AssistantAction()

    // Volume
    data class SetVolume(val level: Int? = null, val direction: String? = null) : AssistantAction() // direction = "up", "down", "mute", "unmute"

    // Calculator
    data class Calculate(val expression: String, val result: String) : AssistantAction()

    // Conversion
    data class Convert(val expression: String, val result: String) : AssistantAction()

    // Notifications
    data object ReadNotifications : AssistantAction()

    // Routines
    data class RunRoutine(val routineName: String) : AssistantAction()

    // MCP
    data class MCPToolResult(val toolName: String, val result: String) : AssistantAction()

    // Responses
    data class Speak(val text: String) : AssistantAction()
    data class ShowResult(val title: String, val body: String) : AssistantAction()
    data class Failure(val message: String) : AssistantAction()
}

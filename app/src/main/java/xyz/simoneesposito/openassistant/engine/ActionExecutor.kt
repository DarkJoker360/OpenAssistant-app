/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.engine

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.app.NotificationManager
import android.os.Build
import android.util.Log
import android.view.KeyEvent
import xyz.simoneesposito.openassistant.R
import xyz.simoneesposito.openassistant.notifications.NotificationReader
import xyz.simoneesposito.openassistant.notifications.ReminderReceiver
import java.util.Calendar
import androidx.core.net.toUri

/**
 * Executes AssistantActions by calling Android system APIs and Intents.
 */
class ActionExecutor(private val context: Context) {

    private val cameraManager: CameraManager by lazy {
        context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    }

    private fun isLikelyPhoneNumber(input: String): Boolean {
        val digitsOnly = input.filter { it.isDigit() || it == '+' }
        return digitsOnly.length in 7..15
    }

    private fun isLikelyContactName(input: String): Boolean {
        return input.all { it.isLetter() || it.isWhitespace() || it == '\'' || it == '-' }
            && input.length in 2..50
    }

    fun execute(action: AssistantAction): String {
        return try {
            when (action) {
                is AssistantAction.ShowMap -> showMap(action)
                is AssistantAction.CreateCalendarEvent -> createCalendarEvent(action)
                is AssistantAction.CreateContact -> createContact(action)
                is AssistantAction.SendEmail -> sendEmail(action)
                is AssistantAction.MakeCall -> makeCall(action)
                is AssistantAction.SendSms -> sendSms(action)
                is AssistantAction.SetFlashlight -> setFlashlight(action)
                is AssistantAction.OpenWifiSettings -> openSettings(Settings.ACTION_WIFI_SETTINGS, context.getString(R.string.action_settings_wifi_name))
                is AssistantAction.OpenBluetoothSettings -> openSettings(Settings.ACTION_BLUETOOTH_SETTINGS, context.getString(R.string.action_settings_bluetooth_name))
                is AssistantAction.SetAlarm -> setAlarm(action)
                is AssistantAction.SetTimer -> setTimer(action)
                is AssistantAction.SetReminder -> setReminder(action)
                is AssistantAction.SetBrightness -> setBrightness(action)
                is AssistantAction.SetDoNotDisturb -> setDoNotDisturb(action)
                is AssistantAction.OpenApp -> openApp(action)
                is AssistantAction.WebSearch -> webSearch(action)
                is AssistantAction.Weather -> context.getString(R.string.action_weather_checking, action.location)
                is AssistantAction.PlayMusic -> playMusic(action)
                is AssistantAction.MediaControl -> mediaControl(action)
                is AssistantAction.SetVolume -> setVolume(action)
                is AssistantAction.Calculate -> "${action.expression} = ${action.result}"
                is AssistantAction.Convert -> "${action.expression} = ${action.result}"
                is AssistantAction.ReadNotifications -> readNotifications()
                is AssistantAction.RunRoutine -> context.getString(R.string.action_routine_running, action.routineName)
                is AssistantAction.MCPToolResult -> "${action.toolName}: ${action.result}"
                is AssistantAction.Speak -> action.text
                is AssistantAction.ShowResult -> "${action.title}\n${action.body}"
                is AssistantAction.Failure -> action.message
            }
        } catch (e: Exception) {
            Log.e("ActionExecutor", "Failed to execute action: $action", e)
            context.getString(R.string.error_action_failed)
        }
    }

    private fun showMap(action: AssistantAction.ShowMap): String {
        val uri = if (action.latitude != null && action.longitude != null) {
            if (action.latitude !in -90.0..90.0 || action.longitude !in -180.0..180.0) {
                return context.getString(R.string.action_invalid_coordinates)
            }
            "geo:${action.latitude},${action.longitude}?q=${Uri.encode(action.location)}".toUri()
        } else {
            "geo:0,0?q=${Uri.encode(action.location)}".toUri()
        }
        launchIntent(Intent(Intent.ACTION_VIEW, uri))
        return context.getString(R.string.action_map_opening, action.location)
    }

    private fun createCalendarEvent(action: AssistantAction.CreateCalendarEvent): String {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, action.title)
            if (action.description.isNotBlank()) {
                putExtra(CalendarContract.Events.DESCRIPTION, action.description)
            }
            if (action.location.isNotBlank()) {
                putExtra(CalendarContract.Events.EVENT_LOCATION, action.location)
            }
        }
        launchIntent(intent)
        return context.getString(R.string.action_calendar_creating, action.title)
    }

    private fun createContact(action: AssistantAction.CreateContact): String {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            type = ContactsContract.Contacts.CONTENT_TYPE
            putExtra(ContactsContract.Intents.Insert.NAME, action.name)
            if (action.phone.isNotBlank()) {
                putExtra(ContactsContract.Intents.Insert.PHONE, action.phone)
            }
            if (action.email.isNotBlank()) {
                putExtra(ContactsContract.Intents.Insert.EMAIL, action.email)
            }
        }
        launchIntent(intent)
        return context.getString(R.string.action_contact_creating, action.name)
    }

    private fun sendEmail(action: AssistantAction.SendEmail): String {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = "mailto:${action.to}".toUri()
            putExtra(Intent.EXTRA_SUBJECT, action.subject)
            putExtra(Intent.EXTRA_TEXT, action.body)
        }
        launchIntent(intent)
        return context.getString(R.string.action_email_opening, action.to)
    }

    private fun makeCall(action: AssistantAction.MakeCall): String {
        val input = action.number.trim()
        return if (isLikelyPhoneNumber(input)) {
            // Direct dial
            val intent = Intent(Intent.ACTION_DIAL, "tel:$input".toUri())
            launchIntent(intent)
            "Calling $input"
        } else if (isLikelyContactName(input)) {
            val resolved = resolveContactNumber(input)
            if (resolved != null) {
                val intent = Intent(Intent.ACTION_DIAL, "tel:$resolved".toUri())
                launchIntent(intent)
                "Calling $input"
            } else {
                "Couldn't find contact: $input"
            }
        } else {
            context.getString(R.string.action_invalid_phone_or_contact)
        }
    }

    private fun sendSms(action: AssistantAction.SendSms): String {
        val input = action.number.trim()
        return if (isLikelyPhoneNumber(input)) {
            // Direct SMS
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = "smsto:$input".toUri()
                putExtra("sms_body", action.message)
            }
            launchIntent(intent)
            context.getString(R.string.action_sms_opening, input)
        } else if (isLikelyContactName(input)) {
            val resolved = resolveContactNumber(input)
            if (resolved != null) {
                val intent = Intent(Intent.ACTION_SENDTO).apply {
                    data = "smsto:$resolved".toUri()
                    putExtra("sms_body", action.message)
                }
                launchIntent(intent)
                context.getString(R.string.action_sms_opening, input)
            } else {
                "Couldn't find contact: $input"
            }
        } else {
            context.getString(R.string.action_invalid_phone_or_contact)
        }
    }

    private fun resolveContactNumber(name: String): String? {
        val safeName = name.replace("%", "").replace("_", "").trim()
        if (safeName.isBlank()) return null
        return try {
            val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ? OR ${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
            val selectionArgs = arrayOf("$safeName%", "% $safeName%")
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                selection,
                selectionArgs,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (e: SecurityException) {
            Log.w("ActionExecutor", "READ_CONTACTS permission not granted", e)
            null
        }
    }

    private fun playMusic(action: AssistantAction.PlayMusic): String {
        val intent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/audio")
            putExtra(SearchManager.QUERY, action.query)
            if (action.app != null) {
                val pkg = resolveAppPackage(action.app)
                if (pkg != null) setPackage(pkg)
            }
        }
        return try {
            launchIntent(intent)
            context.getString(R.string.action_music_playing, action.query)
        } catch (_: Exception) {
            val fallbackIntent = Intent(Intent.ACTION_VIEW).apply {
                data = "https://music.youtube.com/search?q=${Uri.encode(action.query)}".toUri()
            }
            launchIntent(fallbackIntent)
            context.getString(R.string.action_music_searching, action.query)
        }
    }

    private fun resolveAppPackage(appName: String): String? =
        queryAppPackage(context, appName)

    private fun setFlashlight(action: AssistantAction.SetFlashlight): String {
        return try {
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (cameraId != null) {
                cameraManager.setTorchMode(cameraId, action.on)
                if (action.on) context.getString(R.string.action_flashlight_on) else context.getString(R.string.action_flashlight_off)
            } else {
                context.getString(R.string.action_flashlight_unavailable)
            }
        } catch (e: Exception) {
            context.getString(R.string.action_flashlight_error, e.message ?: "")
        }
    }

    private fun openSettings(settingsAction: String, name: String): String {
        launchIntent(Intent(settingsAction))
        return context.getString(R.string.action_settings_opening, name)
    }

    private fun setAlarm(action: AssistantAction.SetAlarm): String {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, action.hour)
            putExtra(AlarmClock.EXTRA_MINUTES, action.minute)
            if (action.label.isNotBlank()) {
                putExtra(AlarmClock.EXTRA_MESSAGE, action.label)
            }
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        }
        launchIntent(intent)
        return context.getString(R.string.action_alarm_setting, action.hour.toString(), action.minute.toString().padStart(2, '0'))
    }

    private fun setTimer(action: AssistantAction.SetTimer): String {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, action.seconds)
            if (action.label.isNotBlank()) {
                putExtra(AlarmClock.EXTRA_MESSAGE, action.label)
            }
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        }
        launchIntent(intent)
        val mins = action.seconds / 60
        val secs = action.seconds % 60
        val timerDesc = context.getString(R.string.action_timer_setting_prefix) +
            (if (mins > 0) context.getString(R.string.action_timer_minutes, mins) else "") +
            context.getString(R.string.action_timer_seconds, secs)
        return timerDesc
    }

    private fun setReminder(action: AssistantAction.SetReminder): String {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
            ?: return context.getString(R.string.action_reminder_no_service)

        val triggerTime = when {
            action.delayMinutes != null ->
                System.currentTimeMillis() + action.delayMinutes * 60 * 1000L
            action.hour != null -> {
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, action.hour)
                    set(Calendar.MINUTE, action.minute ?: 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    if (timeInMillis <= System.currentTimeMillis()) {
                        add(Calendar.DAY_OF_YEAR, 1)
                    }
                }
                cal.timeInMillis
            }
            else -> System.currentTimeMillis() + 30 * 60 * 1000L
        }

        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("reminder_text", action.text)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            action.text.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !alarmManager.canScheduleExactAlarms()) {
            return context.getString(R.string.action_reminder_no_permission)
        }
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)

        val timeDesc = when {
            action.delayMinutes != null -> context.resources.getQuantityString(R.plurals.action_reminder_in_minutes, action.delayMinutes, action.delayMinutes)
            action.hour != null -> context.getString(R.string.action_reminder_at_time, action.hour, (action.minute ?: 0).toString().padStart(2, '0'))
            else -> context.getString(R.string.action_reminder_in_30)
        }
        return context.getString(R.string.action_reminder_set, timeDesc, action.text)
    }

    private fun setBrightness(action: AssistantAction.SetBrightness): String {
        return try {
            val value = (action.level * 255 / 100).coerceIn(0, 255)
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, value)
            context.getString(R.string.action_brightness_set, action.level)
        } catch (_: Exception) {
            context.getString(R.string.action_brightness_error)
        }
    }

    private fun setDoNotDisturb(action: AssistantAction.SetDoNotDisturb): String {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return context.getString(R.string.action_dnd_no_service)
        return try {
            if (!nm.isNotificationPolicyAccessGranted) {
                val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return context.getString(R.string.action_dnd_grant_access)
            }
            nm.setInterruptionFilter(
                if (action.on) NotificationManager.INTERRUPTION_FILTER_NONE
                else NotificationManager.INTERRUPTION_FILTER_ALL
            )
            if (action.on) context.getString(R.string.action_dnd_on) else context.getString(R.string.action_dnd_off)
        } catch (e: Exception) {
            context.getString(R.string.action_dnd_error, e.message ?: "")
        }
    }

    private fun openApp(action: AssistantAction.OpenApp): String {
        val intent = context.packageManager.getLaunchIntentForPackage(action.packageName)
        return if (intent != null) {
            launchIntent(intent)
            context.getString(R.string.action_app_opening)
        } else {
            context.getString(R.string.action_app_not_found, action.packageName)
        }
    }

    private fun webSearch(action: AssistantAction.WebSearch): String {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = "https://duckduckgo.com/?q=${Uri.encode(action.query)}".toUri()
        }
        launchIntent(intent)
        return context.getString(R.string.action_search_web, action.query)
    }

    private fun mediaControl(action: AssistantAction.MediaControl): String {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val keyCode = when (action.action) {
            "play" -> KeyEvent.KEYCODE_MEDIA_PLAY
            "pause" -> KeyEvent.KEYCODE_MEDIA_PAUSE
            "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "previous" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            else -> return context.getString(R.string.action_media_unknown, action.action)
        }
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        return when (action.action) {
            "play" -> context.getString(R.string.action_media_playing)
            "pause" -> context.getString(R.string.action_media_paused)
            "next" -> context.getString(R.string.action_media_next)
            "previous" -> context.getString(R.string.action_media_previous)
            else -> context.getString(R.string.action_media_unknown, action.action)
        }
    }

    private fun setVolume(action: AssistantAction.SetVolume): String {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return when (action.direction) {
            "up" -> {
                audioManager.adjustVolume(AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                context.getString(R.string.action_volume_up)
            }
            "down" -> {
                audioManager.adjustVolume(AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                context.getString(R.string.action_volume_down)
            }
            "mute" -> {
                audioManager.adjustVolume(AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                context.getString(R.string.action_volume_muted)
            }
            "unmute" -> {
                audioManager.adjustVolume(AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
                context.getString(R.string.action_volume_unmuted)
            }
            else -> {
                if (action.level != null) {
                    val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                    val targetVolume = (action.level * maxVolume / 100).coerceIn(0, maxVolume)
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVolume, AudioManager.FLAG_SHOW_UI)
                    context.getString(R.string.action_volume_set, action.level)
                } else {
                    context.getString(R.string.action_volume_unknown)
                }
            }
        }
    }

    private fun readNotifications(): String {
        val notifications = NotificationReader.notifications.value
        if (notifications.isEmpty()) return context.getString(R.string.action_notifications_none)
        val summary = notifications.take(5).joinToString("\n") { notif ->
            val title = notif.title ?: ""
            val text = notif.text ?: ""
            "${notif.appName}: $title${if (text.isNotBlank()) " - $text" else ""}"
        }
        val count = notifications.size
        return context.resources.getQuantityString(R.plurals.action_notifications_count, count, count, summary)
    }

    private fun launchIntent(intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Log.e("ActionExecutor", "No activity found to handle intent: $intent", e)
        }
    }
}

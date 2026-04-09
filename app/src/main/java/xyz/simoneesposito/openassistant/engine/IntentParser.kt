/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.engine

import android.content.Context
import android.util.Log
import net.objecthunter.exp4j.ExpressionBuilder
import xyz.simoneesposito.openassistant.R
import xyz.simoneesposito.openassistant.conversion.UnitConverter
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

fun interface IntentParser {
    fun parse(lower: String, original: String): AssistantAction?
}

// ---------------------------------------------------------------------------
// Regex constants used across multiple parsers
// ---------------------------------------------------------------------------

private val DIGIT_REGEX = Regex("\\d+")
private val DIGIT_EXTRACT_REGEX = Regex("(\\d+)")
private val MATH_EXPR_REGEX = Regex("\\d+\\s*[+\\-*/^]\\s*\\d+")
private val COLON_TIME_REGEX = Regex("(\\d{1,2}):(\\d{2})\\s*(am|pm)?")
private val AMPM_TIME_REGEX = Regex("(\\d{1,2})\\s*(am|pm)")
private val IN_HOURS_REGEX = Regex("in\\s+(\\d+)\\s*hour")
private val MINUTES_REGEX = Regex("(\\d+)\\s*min")
private val SECONDS_REGEX = Regex("(\\d+)\\s*sec")
private val CONVERT_REGEX = Regex("(\\d+\\.?\\d*)\\s*(\\w+)\\s+(?:to|in)\\s+(\\w+)")
private val ON_APP_REGEX = Regex("^(.+?)\\s+on\\s+(\\w+)$")
private val APP_SEARCH_REGEX = Regex("(?:search|find|order|book)\\s+(.+?)\\s+on\\s+(.+)")
private val SMS_SAYING_REGEX = Regex("^(.+?)\\s+(?:saying|that|say)\\s+(.+)$")

class TimeIntentParser(private val context: Context) : IntentParser {
    override fun parse(lower: String, original: String): AssistantAction? {
        return when {
            lower.contains("what time") || lower.contains("current time") || lower == "time" ->
                AssistantAction.Speak(
                    text = context.getString(
                        R.string.engine_time_response,
                        LocalDateTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
                    )
                )
            lower.contains("what day") || lower.contains("what date") || lower.contains("today's date") ||
            lower.contains("what is the date") || lower.contains("what's the date") ->
                AssistantAction.Speak(
                    text = context.getString(
                        R.string.engine_date_response,
                        LocalDateTime.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy"))
                    )
                )
            else -> null
        }
    }
}

object VolumeIntentParser : IntentParser {
    override fun parse(lower: String, original: String): AssistantAction? {
        return when {
            lower.contains("volume up") || lower.contains("louder") ||
            (lower.contains("turn up") && lower.contains("volume")) ->
                AssistantAction.SetVolume(direction = "up")
            lower.contains("volume down") || lower.contains("quieter") ||
            (lower.contains("turn down") && lower.contains("volume")) ->
                AssistantAction.SetVolume(direction = "down")
            lower.contains("unmute") ->
                AssistantAction.SetVolume(direction = "unmute")
            lower.contains("mute") ->
                AssistantAction.SetVolume(direction = "mute")
            lower.contains("set volume") && lower.contains(DIGIT_REGEX) ->
                AssistantAction.SetVolume(
                    level = DIGIT_EXTRACT_REGEX.find(lower)?.groupValues?.get(1)?.toIntOrNull(),
                    direction = null
                )
            else -> null
        }
    }
}

object MusicIntentParser : IntentParser {
    override fun parse(lower: String, original: String): AssistantAction? {
        if (!lower.startsWith("play ") || lower.contains("play music") || lower.contains("continue playing")) {
            return null
        }
        val parts = lower.removePrefix("play ").trim()
        val onAppMatch = ON_APP_REGEX.find(parts)
        return if (onAppMatch != null) {
            AssistantAction.PlayMusic(
                query = onAppMatch.groupValues[1].trim(),
                app = onAppMatch.groupValues[2].trim()
            )
        } else {
            AssistantAction.PlayMusic(query = parts)
        }
    }
}

object MediaIntentParser : IntentParser {
    override fun parse(lower: String, original: String): AssistantAction? {
        return when {
            lower.contains("pause") || lower.contains("stop music") || lower.contains("stop playing") ->
                AssistantAction.MediaControl(action = "pause")
            lower.contains("resume") || lower.contains("play music") ||
            lower.contains("continue playing") || lower == "play" ->
                AssistantAction.MediaControl(action = "play")
            lower.contains("next song") || lower.contains("next track") || lower.contains("skip") ->
                AssistantAction.MediaControl(action = "next")
            lower.contains("previous song") || lower.contains("previous track") ->
                AssistantAction.MediaControl(action = "previous")
            else -> null
        }
    }
}

object SystemIntentParser : IntentParser {
    override fun parse(lower: String, original: String): AssistantAction? {
        return when {
            // Flashlight
            lower.contains("flashlight on") ||
            (lower.contains("turn on") && lower.contains("flashlight")) ||
            lower.contains("torch on") ->
                AssistantAction.SetFlashlight(on = true)
            lower.contains("flashlight off") ||
            (lower.contains("turn off") && lower.contains("flashlight")) ||
            lower.contains("torch off") ->
                AssistantAction.SetFlashlight(on = false)

            // Brightness
            lower.contains("brightness") -> {
                val level = DIGIT_EXTRACT_REGEX.find(lower)?.groupValues?.get(1)?.toIntOrNull()
                when {
                    lower.contains("max") || lower.contains("full") ->
                        AssistantAction.SetBrightness(level = 100)
                    lower.contains("min") || lower.contains("low") || lower.contains("dim") ->
                        AssistantAction.SetBrightness(level = 10)
                    level != null ->
                        AssistantAction.SetBrightness(level = level.coerceIn(0, 100))
                    else ->
                        AssistantAction.SetBrightness(level = 50)
                }
            }

            // Do Not Disturb
            lower.contains("do not disturb") || lower.contains("don't disturb") || lower.contains("dnd") -> {
                val on = !lower.contains("off") && !lower.contains("disable") && !lower.contains("turn off")
                AssistantAction.SetDoNotDisturb(on = on)
            }

            // Settings shortcuts
            lower.contains("wifi") || lower.contains("wi-fi") ->
                AssistantAction.OpenWifiSettings
            lower.contains("bluetooth") ->
                AssistantAction.OpenBluetoothSettings

            else -> null
        }
    }
}

object CommunicationIntentParser : IntentParser {
    override fun parse(lower: String, original: String): AssistantAction? {
        return when {
            lower.contains("email") || lower.contains("send mail") ->
                AssistantAction.SendEmail(to = "", subject = "")
            lower.startsWith("call") ->
                AssistantAction.MakeCall(number = lower.replace("call", "").trim())
            lower.startsWith("text") || lower.startsWith("sms") || lower.startsWith("message") -> {
                val content = lower.replace("text", "").replace("sms", "").replace("message", "").trim()
                val sayingMatch = SMS_SAYING_REGEX.find(content)
                if (sayingMatch != null) {
                    AssistantAction.SendSms(
                        number = sayingMatch.groupValues[1].trim(),
                        message = sayingMatch.groupValues[2].trim()
                    )
                } else {
                    AssistantAction.SendSms(number = content, message = "")
                }
            }
            lower.contains("contact") || lower.startsWith("add contact") ->
                AssistantAction.CreateContact(
                    name = lower.replace("create contact", "")
                        .replace("add contact", "")
                        .replace("new contact", "")
                        .trim()
                        .ifBlank { "New Contact" }
                )
            else -> null
        }
    }
}

object NavigationIntentParser : IntentParser {
    override fun parse(lower: String, original: String): AssistantAction? {
        if ((lower.startsWith("show") && lower.contains("map")) ||
            lower.startsWith("navigate") ||
            lower.startsWith("directions") ||
            lower.startsWith("where is")
        ) {
            val loc = lower
                .replace("show me on map", "")
                .replace("show on map", "")
                .replace("navigate to", "")
                .replace("directions to", "")
                .replace("where is", "")
                .trim()
            return AssistantAction.ShowMap(location = loc.ifBlank { "current location" })
        }
        return null
    }
}

object CalendarIntentParser : IntentParser {
    override fun parse(lower: String, original: String): AssistantAction? {
        if (lower.contains("calendar") || lower.contains("event") ||
            lower.contains("meeting") || lower.contains("schedule") || lower.contains("reminder")
        ) {
            val title = lower
                .replace("create event", "")
                .replace("add event", "")
                .replace("schedule", "")
                .replace("calendar", "")
                .replace("meeting", "Meeting:")
                .replace("reminder", "Reminder:")
                .trim()
            return AssistantAction.CreateCalendarEvent(title = title.ifBlank { "New Event" })
        }
        return null
    }
}

class AlarmTimerIntentParser(private val context: Context) : IntentParser {
    override fun parse(lower: String, original: String): AssistantAction? {
        return when {
            lower.contains("alarm") || lower.contains("wake me") -> parseAlarm(lower)
            lower.contains("timer") -> parseTimer(lower)
            else -> null
        }
    }

    private fun parseAlarm(lower: String): AssistantAction {
        val colonMatch = COLON_TIME_REGEX.find(lower)
        val ampmMatch = AMPM_TIME_REGEX.find(lower)
        val inHoursMatch = IN_HOURS_REGEX.find(lower)

        return when {
            colonMatch != null -> {
                var hour = colonMatch.groupValues[1].toInt()
                val minute = colonMatch.groupValues[2].toInt()
                val ampm = colonMatch.groupValues[3]
                if (ampm == "pm" && hour < 12) hour += 12
                if (ampm == "am" && hour == 12) hour = 0
                AssistantAction.SetAlarm(hour = hour, minute = minute)
            }
            ampmMatch != null -> {
                var hour = ampmMatch.groupValues[1].toInt()
                val ampm = ampmMatch.groupValues[2]
                if (ampm == "pm" && hour < 12) hour += 12
                if (ampm == "am" && hour == 12) hour = 0
                AssistantAction.SetAlarm(hour = hour, minute = 0)
            }
            inHoursMatch != null -> {
                val hoursFromNow = inHoursMatch.groupValues[1].toInt()
                val target = LocalDateTime.now().plusHours(hoursFromNow.toLong())
                AssistantAction.SetAlarm(hour = target.hour, minute = target.minute)
            }
            lower.contains("morning") ->
                AssistantAction.SetAlarm(hour = 7, minute = 0, label = context.getString(R.string.engine_alarm_label_morning))
            lower.contains("noon") ->
                AssistantAction.SetAlarm(hour = 12, minute = 0, label = context.getString(R.string.engine_alarm_label_noon))
            lower.contains("evening") ->
                AssistantAction.SetAlarm(hour = 18, minute = 0, label = context.getString(R.string.engine_alarm_label_evening))
            else ->
                AssistantAction.SetAlarm(hour = 7, minute = 0, label = context.getString(R.string.engine_alarm_label_default))
        }
    }

    private fun parseTimer(lower: String): AssistantAction {
        val mins = MINUTES_REGEX.find(lower)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val secs = SECONDS_REGEX.find(lower)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val totalSeconds = (mins * 60 + secs).let { if (it > 0) it else 300 }
        return AssistantAction.SetTimer(seconds = totalSeconds)
    }
}

object WeatherIntentParser : IntentParser {
    override fun parse(lower: String, original: String): AssistantAction? {
        if (lower.contains("weather") || lower.contains("temperature") ||
            lower.contains("forecast") || lower.contains("how hot") || lower.contains("how cold")
        ) {
            val loc = lower
                .replace("what's the weather in", "")
                .replace("what is the weather in", "")
                .replace("weather in", "")
                .replace("weather for", "")
                .replace("temperature in", "")
                .replace("forecast for", "")
                .replace("weather", "")
                .replace("temperature", "")
                .replace("forecast", "")
                .replace("how hot is it in", "")
                .replace("how cold is it in", "")
                .replace("?", "")
                .trim()
            return AssistantAction.Weather(location = loc)
        }
        return null
    }
}

object NotificationIntentParser : IntentParser {
    override fun parse(lower: String, original: String): AssistantAction? {
        if (lower.contains("notification") || lower.contains("notifications")) {
            return AssistantAction.ReadNotifications
        }
        return null
    }
}

object ConversionIntentParser : IntentParser {
    override fun parse(lower: String, original: String): AssistantAction? {
        if (!lower.contains("convert") || !lower.contains(" to ")) return null
        val m = CONVERT_REGEX.find(lower.replace("convert", "").trim()) ?: return null
        val result = UnitConverter.convert(
            m.groupValues[1].toDoubleOrNull() ?: 0.0,
            m.groupValues[2],
            m.groupValues[3]
        ) ?: return null
        val fmt = if (result.result == result.result.toLong().toDouble()) {
            result.result.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", result.result)
        }
        return AssistantAction.Convert(
            expression = "${m.groupValues[1]} ${m.groupValues[2]}",
            result = "$fmt ${m.groupValues[3]}"
        )
    }
}

object CalculatorIntentParser : IntentParser {
    override fun parse(lower: String, original: String): AssistantAction? {
        val isCalcIntent = lower.contains(MATH_EXPR_REGEX) ||
            lower.startsWith("calculate") ||
            (lower.startsWith("what is") && lower.contains(DIGIT_REGEX)) ||
            (lower.startsWith("what's") && lower.contains(DIGIT_REGEX))
        if (!isCalcIntent) return null

        val expr = lower
            .replace("calculate", "")
            .replace("what is", "")
            .replace("what's", "")
            .replace("equals", "")
            .replace("?", "")
            .replace("x", "*")
            .replace("×", "*")
            .replace("÷", "/")
            .trim()
        return try {
            val result = ExpressionBuilder(expr).build().evaluate()
            val fmt = if (result == result.toLong().toDouble()) {
                result.toLong().toString()
            } else {
                String.format(Locale.US, "%.4f", result).trimEnd('0').trimEnd('.')
            }
            AssistantAction.Calculate(expression = expr, result = fmt)
        } catch (e: Exception) {
            Log.w("CalculatorIntentParser", "Calculator parse failed", e)
            null
        }
    }
}

class SearchIntentParser(
    private val resolveAppPackage: (String) -> String?
) : IntentParser {
    override fun parse(lower: String, original: String): AssistantAction? {
        // App-specific search — "search pizza on uber eats", "order food on doordash"
        if (APP_SEARCH_REGEX.containsMatchIn(lower)) {
            val match = APP_SEARCH_REGEX.find(lower)
            if (match != null) {
                val query = match.groupValues[1].trim()
                val appName = match.groupValues[2].trim()
                val pkg = resolveAppPackage(appName)
                return if (pkg != null) {
                    AssistantAction.OpenApp(packageName = pkg)
                } else {
                    AssistantAction.WebSearch(query = "$query $appName")
                }
            }
        }
        if (lower.startsWith("search") || lower.startsWith("google") ||
            lower.startsWith("look up") || lower.startsWith("find")
        ) {
            val q = lower
                .replace("search for", "")
                .replace("search", "")
                .replace("google", "")
                .replace("look up", "")
                .replace("find", "")
                .trim()
            return AssistantAction.WebSearch(query = q.ifBlank { original })
        }

        return null
    }
}

class AppIntentParser(
    private val context: Context,
    private val resolveAppPackage: (String) -> String?
) : IntentParser {
    override fun parse(lower: String, original: String): AssistantAction? {
        if (!lower.startsWith("open")) return null
        val appName = lower.replace("open", "").trim()
        val pkg = resolveAppPackage(appName)
        return if (pkg != null) {
            AssistantAction.OpenApp(packageName = pkg)
        } else {
            AssistantAction.ShowResult(
                title = context.getString(R.string.engine_app_not_found_title),
                body = context.getString(R.string.engine_app_not_found_body, appName)
            )
        }
    }
}

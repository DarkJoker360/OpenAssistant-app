/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.engine

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import xyz.simoneesposito.openassistant.R
import xyz.simoneesposito.openassistant.mcp.MCPManager
import xyz.simoneesposito.openassistant.model.ModelDownloadManager
import xyz.simoneesposito.openassistant.routines.Routine
import xyz.simoneesposito.openassistant.routines.RoutineManager
import xyz.simoneesposito.openassistant.search.DuckDuckGoSearchService
import xyz.simoneesposito.openassistant.skills.SkillManager
import xyz.simoneesposito.openassistant.weather.WeatherService
import java.io.File

class AssistantEngine(private val context: Context) {

    companion object {
        private const val TAG = "AssistantEngine"
        private const val MAX_CHAT_TURNS = 15
        // Regex to strip <think>...</think> tags from model output
        private val THINK_TAG_REGEX = Regex("<think>[\\s\\S]*?</think>", RegexOption.DOT_MATCHES_ALL)
        private val ORPHAN_THINK_TAG_REGEX = Regex("</?think>")
        private val MCP_CALL_REGEX = Regex("""call:(\w+)\{([^}]*)\}""")
    }

    private val actionExecutor = ActionExecutor(context)
    private val modelManager = ModelDownloadManager(context)
    var routineManager: RoutineManager? = null
    var mcpManager: MCPManager? = null
    var skillManager: SkillManager? = null
    var preferredBackend: Backend = Backend.CPU()

    private var chatEngine: Engine? = null
    private var chatConversation: Conversation? = null
    private var chatTurnCount = 0
    private val sessionLock = Mutex()

    private val _isReady = MutableStateFlow(false)

    suspend fun initialize() = withContext(Dispatchers.IO) {
        try {
            val chatModelPath = modelManager.getModelPath("gemma3_1b")
                ?: modelManager.getModelPath("qwen3_06b")
            if (chatModelPath != null && File(chatModelPath).exists()) {
                Log.i(TAG, "Loading AI model from $chatModelPath")
                chatEngine = Engine(EngineConfig(
                    modelPath = chatModelPath,
                    backend = preferredBackend,
                    cacheDir = context.cacheDir.absolutePath
                ))
                chatEngine!!.initialize()
                Log.i(TAG, "AI model loaded")
            } else {
                Log.w(TAG, "No AI model found — download from Settings")
            }
            _isReady.value = true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize AI model", e)
            _isReady.value = true
        }
    }

    /**
     * Strip thinking tags and clean up model output.
     */
    private fun cleanModelOutput(raw: String): String {
        return raw
            .replace(THINK_TAG_REGEX, "") // Remove <think>...</think> blocks
            .replace(ORPHAN_THINK_TAG_REGEX, "") // Remove any orphaned tags
            .trim()
    }

    /**
     * Process a user message: routines → rules → search+AI → AI alone
     */
    suspend fun processMessage(message: String): AssistantResult = withContext(Dispatchers.Default) {
        try {
            // 0. Auto-activate skill by trigger phrase (if enabled)
            val sm = skillManager
            if (sm != null && sm.autoActivate.value) {
                sm.findSkillByTrigger(message)?.let { skill ->
                    if (sm.activeSkill.value?.id != skill.id) {
                        sm.activateSkill(skill.id)
                        chatConversation?.close()
                        chatConversation = null
                        chatTurnCount = 0
                    }
                }
            }

            // 1. Routines
            routineManager?.findByTrigger(message)?.let { routine ->
                return@withContext executeRoutine(routine)
            }

            // 2. Rule-based parser
            parseIntent(message)?.let { ruleAction ->
                if (ruleAction is AssistantAction.WebSearch) return@withContext handleSearchAndAnswer(ruleAction.query)
                if (ruleAction is AssistantAction.Weather) return@withContext handleWeatherAction(ruleAction)
                val result = actionExecutor.execute(ruleAction)
                return@withContext AssistantResult(result, ruleAction, ruleAction !is AssistantAction.Failure)
            }

            // 2.5 MCP Tools — if AI model available and MCP tools exist, let AI decide
            val mcp = mcpManager
            if (mcp != null && mcp.hasTools() && chatEngine != null) {
                val mcpResult = tryMCPToolCall(message, mcp)
                if (mcpResult != null) return@withContext mcpResult
            }

            // 3. No rule matched — use AI (with optional DDG context if online)
            return@withContext handleSearchAndAnswer(message)
        } catch (e: Exception) {
            Log.e(TAG, "Error processing message", e)
            val errorMsg = context.getString(R.string.engine_generic_error)
            AssistantResult(errorMsg, AssistantAction.Failure(e.message ?: errorMsg), false)
        }
    }

    private suspend fun handleSearchAndAnswer(query: String): AssistantResult {
        var searchContext: String? = null

        if (isOnline()) {
            try {
                val searchResult = DuckDuckGoSearchService.search(query)
                val contextText = searchResult.instantAnswer
                    ?: searchResult.snippets.joinToString("\n").takeIf { it.isNotBlank() }
                if (!contextText.isNullOrBlank()) {
                    searchContext = contextText
                }
            } catch (e: Exception) { Log.w(TAG, "DDG search failed", e) }
        }

        if (chatEngine != null) {
            return if (searchContext != null) {
                answerWithContext(query, searchContext)
            } else {
                chatWithAI(query)
            }
        }

        if (searchContext != null) {
            return AssistantResult(searchContext, AssistantAction.Speak(text = searchContext), true)
        }

        val msg = context.getString(R.string.engine_no_model_response)
        return AssistantResult(msg, AssistantAction.Speak(text = msg), false)
    }

    private suspend fun answerWithContext(query: String, searchContext: String): AssistantResult {
        return sessionLock.withLock {
            try {
                chatConversation?.close()
                chatConversation = null
                chatTurnCount = 0

                val engine = chatEngine ?: return@withLock AssistantResult(searchContext, AssistantAction.Speak(text = searchContext), true)
                val skillContext = skillManager?.getActiveSystemPrompt()?.let { it + "\n\n" } ?: ""
                engine.createConversation(
                    ConversationConfig(
                        systemInstruction = Contents.of("${skillContext}Answer the question using the context below. Be direct and concise. Do not mention searching the web."),
                        samplerConfig = SamplerConfig(topK = 40, topP = 0.9, temperature = 0.5)
                    )
                ).use { conv ->
                    val sanitizedContext = searchContext
                        .replace(Regex("<[^>]+>"), "")
                        .take(2000)
                    val raw = conv.sendMessage("Context: $sanitizedContext\n\nQuestion: $query").toString()
                    val response = cleanModelOutput(raw)
                    return@withLock AssistantResult(response, AssistantAction.Speak(text = response), true)
                }
            } catch (e: Exception) {
                Log.e(TAG, "AI context-answer failed", e)
                return@withLock AssistantResult(searchContext, AssistantAction.Speak(text = searchContext), true)
            }
        }
    }

    suspend fun chatDirectly(message: String): AssistantResult = chatWithAI(message)

    private suspend fun chatWithAI(message: String): AssistantResult {
        return sessionLock.withLock {
            try {
                val conv = getOrCreateChatConversation()
                val raw = conv.sendMessage(message).toString()
                val response = cleanModelOutput(raw)
                AssistantResult(response, AssistantAction.Speak(text = response), true)
            } catch (e: Exception) {
                Log.e(TAG, "AI chat failed, resetting", e)
                chatConversation?.close()
                chatConversation = null
                chatTurnCount = 0
                try {
                    val conv = getOrCreateChatConversation()
                    val raw = conv.sendMessage(message).toString()
                    val response = cleanModelOutput(raw)
                    AssistantResult(response, AssistantAction.Speak(text = response), true)
                } catch (e2: Exception) {
                    Log.e(TAG, "AI retry failed", e2)
                    val troubleMsg = context.getString(R.string.engine_ai_trouble)
                    AssistantResult(troubleMsg, AssistantAction.Speak(text = troubleMsg), false)
                }
            }
        }
    }

    private fun getOrCreateChatConversation(): Conversation {
        val existing = chatConversation
        if (existing != null && chatTurnCount < MAX_CHAT_TURNS) {
            chatTurnCount++
            return existing
        }
        chatConversation?.close()
        chatTurnCount = 1
        val engine = chatEngine ?: throw IllegalStateException("Chat engine is not initialized")
        val skillPrompt = skillManager?.getActiveSystemPrompt()
        val systemPrompt = skillPrompt ?: "/no_think You are OpenAssistant, a helpful AI. Be concise and natural. Do not use thinking tags or internal reasoning."
        val conv = engine.createConversation(
            ConversationConfig(
                systemInstruction = Contents.of(systemPrompt),
                samplerConfig = SamplerConfig(topK = 40, topP = 0.9, temperature = 0.0)
            )
        )
        chatConversation = conv
        return conv
    }

    private fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        return caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }

    @SuppressLint("StringFormatMatches")
    private suspend fun handleWeatherAction(action: AssistantAction.Weather): AssistantResult {
        if (!isOnline()) {
            val offlineMsg = context.getString(R.string.engine_weather_offline)
            return AssistantResult(offlineMsg, AssistantAction.Speak(text = offlineMsg), false)
        }
        if (action.location.isBlank()) {
            val noLocMsg = context.getString(R.string.engine_weather_not_found, "your area")
            return AssistantResult(noLocMsg, AssistantAction.Speak(text = noLocMsg), false)
        }
        val location = action.location
        val weather = WeatherService.getWeather(context, location)
            ?: run {
                val notFoundMsg = context.getString(R.string.engine_weather_not_found, location)
                return AssistantResult(notFoundMsg, AssistantAction.Speak(text = notFoundMsg), false)
            }

        val response = context.getString(R.string.engine_weather_result, weather.temperature, weather.city, weather.description.lowercase(), weather.windSpeed)
        return AssistantResult(response, AssistantAction.Speak(text = response), true)
    }

    private suspend fun executeRoutine(routine: Routine): AssistantResult {
        val results = mutableListOf<String>()
        for (step in routine.steps) {
            val r = when (step.type) {
                "weather" -> handleWeatherAction(AssistantAction.Weather(location = step.params["location"] ?: "")).response
                "notifications" -> actionExecutor.execute(AssistantAction.ReadNotifications)
                "speak" -> step.params["text"] ?: ""
                "media_play" -> actionExecutor.execute(AssistantAction.MediaControl(action = "play"))
                "flashlight_on" -> actionExecutor.execute(AssistantAction.SetFlashlight(on = true))
                else -> context.getString(R.string.engine_routine_unknown_step, step.type)
            }
            if (r.isNotBlank()) results.add(r)
        }
        return AssistantResult(results.joinToString("\n"), AssistantAction.RunRoutine(routineName = routine.name), true)
    }

    private val intentParsers: List<IntentParser> = listOf(
        TimeIntentParser(context),
        VolumeIntentParser,
        MusicIntentParser,
        MediaIntentParser,
        SystemIntentParser,
        CommunicationIntentParser,
        NavigationIntentParser,
        CalendarIntentParser,
        AlarmTimerIntentParser(context),
        WeatherIntentParser,
        NotificationIntentParser,
        ConversionIntentParser,
        CalculatorIntentParser,
        SearchIntentParser(::resolveAppPackage),
        AppIntentParser(context, ::resolveAppPackage)
    )

    private fun parseIntent(message: String): AssistantAction? {
        val lower = message.lowercase().trim()
        return intentParsers.firstNotNullOfOrNull { it.parse(lower, message) }
    }

    private suspend fun tryMCPToolCall(
        message: String,
        mcp: MCPManager
    ): AssistantResult? {
        return sessionLock.withLock {
            try {
                chatConversation?.close()
                chatConversation = null
                chatTurnCount = 0

                val toolDescriptions = mcp.getToolDescriptions()
                val engine = chatEngine ?: return@withLock null

                engine.createConversation(
                    ConversationConfig(
                        systemInstruction = Contents.of(
                            "/no_think You have these MCP tools available:\n$toolDescriptions\n\n" +
                            "If the user's request matches a tool, respond EXACTLY with: call:tool_name{param1:value1,param2:value2}\n" +
                            "If no tool matches, respond with: no_match"
                        ),
                        samplerConfig = SamplerConfig(topK = 10, topP = 0.95, temperature = 0.0)
                    )
                ).use { conv ->
                    val raw = cleanModelOutput(conv.sendMessage(message).toString()).trim()

                    val callMatch = MCP_CALL_REGEX.find(raw)
                        ?: return@withLock null
                    val toolName = callMatch.groupValues[1]
                    val argsBlock = callMatch.groupValues[2]

                    if (mcp.findTool(toolName) == null) {
                        Log.w(TAG, "AI requested unknown MCP tool: $toolName")
                        return@withLock null
                    }

                    val args = mutableMapOf<String, String>()
                    if (argsBlock.isNotBlank()) {
                        argsBlock.split(",").forEach { pair ->
                            val colonIdx = pair.indexOf(':')
                            if (colonIdx > 0) {
                                val key = pair.substring(0, colonIdx).trim()
                                val value = pair.substring(colonIdx + 1).trim()
                                    .replace(Regex("[\\x00-\\x1F]"), "")
                                args[key] = value
                            }
                        }
                    }

                    val result = mcp.callTool(toolName, args)
                    AssistantResult(result, AssistantAction.MCPToolResult(toolName = toolName, result = result), true)
                }
            } catch (e: Exception) {
                Log.e(TAG, "MCP tool call failed", e)
                null
            }
        }
    }

    private fun resolveAppPackage(appName: String): String? =
        queryAppPackage(context, appName)

    suspend fun resetConversation() {
        sessionLock.withLock {
            chatConversation?.close()
            chatConversation = null
            chatTurnCount = 0
        }
    }

    suspend fun release() {
        sessionLock.withLock {
            try {
                chatConversation?.close()
                chatConversation = null
                chatEngine?.close()
            } catch (e: Exception) {
                Log.e(TAG, "Error closing engine", e)
            }
            chatEngine = null
            _isReady.value = false
        }
    }
}

package com.talkietalkie.app.live

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Robust WebSocket client for Google's Gemini Live API (`BidiGenerateContent`).
 *
 * Key safeguards:
 * - Automatic model fallback (`gemini-4-live` -> `gemini-4-live compat` -> `gemini-3.8-live`)
 *   when setup fails before `setupComplete`.
 * - Outgoing audio gating while any `toolCall` is pending (`pendingToolCallIds`) to avoid
 *   WebSocket 1008 policy violations.
 * - Setup timeout watchdog + `sessionResumptionUpdate` / `goAway` reconnection.
 */
class GeminiLiveClient(
    private val httpClient: OkHttpClient = defaultOkHttpClient(),
    private val endpointBaseUrl: String = DEFAULT_WS_URL
) {
    companion object {
        const val DEFAULT_WS_URL =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"
        private const val SETUP_TIMEOUT_MS = 12_000L

        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build()
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _events = MutableSharedFlow<LiveServerEvent>(extraBufferCapacity = 128)
    val events: SharedFlow<LiveServerEvent> = _events.asSharedFlow()

    @Volatile
    private var webSocket: WebSocket? = null

    @Volatile
    private var activeConfig: TalkSessionConfig? = null

    @Volatile
    private var activeApiKey: String? = null

    @Volatile
    private var setupProfiles: List<SetupProfile> = emptyList()

    @Volatile
    private var currentProfileIndex: Int = 0

    @Volatile
    private var latestResumptionHandle: String? = null

    @Volatile
    private var setupCompleted = false

    private val manualClose = AtomicBoolean(false)
    private val connectionAttemptSeq = AtomicInteger(0)
    private val pendingToolCallIds = ConcurrentHashMap.newKeySet<String>()

    private var reconnectAttempts = 0
    private var reconnectJob: Job? = null
    private var setupTimeoutJob: Job? = null

    val isToolCallPending: Boolean
        get() = pendingToolCallIds.isNotEmpty()

    fun connect(apiKey: String, config: TalkSessionConfig) {
        activeApiKey = apiKey.trim()
        activeConfig = config
        setupProfiles = LiveSetupBuilder.profilesFor(config.modelPreference)
        currentProfileIndex = 0
        latestResumptionHandle = null
        reconnectAttempts = 0
        pendingToolCallIds.clear()
        manualClose.set(false)
        openSocket(resumptionHandle = null)
    }

    private fun openSocket(resumptionHandle: String?) {
        val apiKey = activeApiKey ?: return
        val config = activeConfig ?: return
        val profile = setupProfiles.getOrElse(currentProfileIndex) {
            LiveSetupBuilder.profilesFor(LiveModelPreference.GEMINI_3_8_LIVE).first()
        }

        val seq = connectionAttemptSeq.incrementAndGet()
        setupCompleted = false
        pendingToolCallIds.clear()
        setupTimeoutJob?.cancel()
        webSocket?.cancel()

        emitEvent(LiveServerEvent.Connecting(profile.label))

        val separator = if (endpointBaseUrl.contains("?")) "&" else "?"
        val fullUrl = "$endpointBaseUrl${separator}key=$apiKey"
        val request = Request.Builder().url(fullUrl).build()

        setupTimeoutJob = scope.launch {
            delay(SETUP_TIMEOUT_MS)
            if (!setupCompleted && !manualClose.get() && connectionAttemptSeq.get() == seq) {
                webSocket?.cancel()
                tryFallbackOrFail(
                    reason = "${profile.label} setup timed out",
                    isAuthError = false
                )
            }
        }

        webSocket = httpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (connectionAttemptSeq.get() != seq) return
                reconnectAttempts = 0
                emitEvent(LiveServerEvent.Connected)
                val setupPayload = LiveSetupBuilder.buildSetupJson(
                    config = config,
                    profile = profile,
                    resumptionHandle = resumptionHandle
                ).toString()
                webSocket.send(setupPayload)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (connectionAttemptSeq.get() != seq) return
                parseServerFrame(text)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                if (connectionAttemptSeq.get() != seq) return
                parseServerFrame(bytes.utf8())
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, reason)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (connectionAttemptSeq.get() != seq) return
                setupTimeoutJob?.cancel()
                val detail = reason.ifBlank { "WebSocket closed (code $code)" }
                handleSocketTermination(
                    reason = detail,
                    isAuthError = isApiKeyFailure(detail, code)
                )
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (connectionAttemptSeq.get() != seq) return
                setupTimeoutJob?.cancel()
                val bodySnippet = runCatching { response?.body?.string()?.take(240) }.getOrNull()
                val httpInfo = response?.let { "HTTP ${it.code} ${it.message}".trim() }
                val detail = listOfNotNull(
                    t.message?.takeIf { it.isNotBlank() },
                    httpInfo?.takeIf { it.isNotBlank() },
                    bodySnippet?.takeIf { it.isNotBlank() }
                ).joinToString(" · ").ifBlank { "Network connection failed" }
                handleSocketTermination(
                    reason = detail,
                    isAuthError = response?.code in setOf(401, 403) || isApiKeyFailure(detail, response?.code ?: 0)
                )
            }
        })
    }

    private fun handleSocketTermination(reason: String, isAuthError: Boolean) {
        val wasSetupComplete = setupCompleted
        setupCompleted = false
        pendingToolCallIds.clear()

        if (manualClose.get()) {
            emitEvent(LiveServerEvent.Disconnected(reason = reason, willReconnect = false))
            return
        }

        // If setup hadn't completed yet (and it's not a pure auth failure), try fallback model/profile
        if (!wasSetupComplete) {
            tryFallbackOrFail(reason = reason, isAuthError = isAuthError)
            return
        }

        // Mid-session disconnect: attempt session resumption if we have a handle
        val handle = latestResumptionHandle
        if (!isAuthError && !handle.isNullOrBlank() && reconnectAttempts < 3) {
            reconnectAttempts++
            emitEvent(LiveServerEvent.Disconnected(reason = reason, willReconnect = true))
            reconnectJob?.cancel()
            reconnectJob = scope.launch {
                delay(400L * reconnectAttempts)
                if (!manualClose.get()) {
                    openSocket(resumptionHandle = handle)
                }
            }
        } else {
            emitEvent(LiveServerEvent.Error(message = reason, isFatal = true))
        }
    }

    private fun tryFallbackOrFail(reason: String, isAuthError: Boolean) {
        if (!isAuthError && currentProfileIndex + 1 < setupProfiles.size && !manualClose.get()) {
            val nextProfile = setupProfiles[currentProfileIndex + 1]
            currentProfileIndex++
            emitEvent(
                LiveServerEvent.Disconnected(
                    reason = "Switching to ${nextProfile.label}...",
                    willReconnect = true
                )
            )
            reconnectJob?.cancel()
            reconnectJob = scope.launch {
                delay(250L)
                if (!manualClose.get()) {
                    openSocket(resumptionHandle = null)
                }
            }
        } else {
            val activeLabel = setupProfiles.getOrNull(currentProfileIndex)?.label ?: "Gemini Live"
            emitEvent(LiveServerEvent.Error(message = "$activeLabel: $reason", isFatal = true))
        }
    }

    internal fun parseServerFrame(rawText: String) {
        val root = runCatching { json.parseToJsonElement(rawText).jsonObject }.getOrNull() ?: return

        if (root.containsKey("setupComplete")) {
            setupTimeoutJob?.cancel()
            setupCompleted = true
            val profile = setupProfiles.getOrNull(currentProfileIndex)
            emitEvent(LiveServerEvent.SetupComplete(profile?.modelId ?: LiveSetupBuilder.MODEL_4_LIVE))
        }

        root["error"]?.jsonObject?.let { err ->
            setupTimeoutJob?.cancel()
            val msg = err["message"]?.jsonPrimitive?.contentOrNull ?: "Gemini Live API error"
            val wasSetupComplete = setupCompleted
            setupCompleted = false
            if (!wasSetupComplete) {
                tryFallbackOrFail(reason = msg, isAuthError = isApiKeyFailure(msg, 0))
            } else {
                emitEvent(LiveServerEvent.Error(msg, isFatal = true))
            }
            return
        }

        root["sessionResumptionUpdate"]?.jsonObject?.let { update ->
            val handle = update["newHandle"]?.jsonPrimitive?.contentOrNull
            val resumable = update["resumable"]?.jsonPrimitive?.booleanOrNull ?: false
            if (!handle.isNullOrBlank() && resumable) {
                latestResumptionHandle = handle
                emitEvent(LiveServerEvent.SessionResumptionUpdate(handle, resumable))
            }
        }

        root["goAway"]?.jsonObject?.let { goAway ->
            val timeLeft = goAway["timeLeft"]?.jsonPrimitive?.contentOrNull
            emitEvent(LiveServerEvent.GoAway(timeLeft))
            val handle = latestResumptionHandle
            if (!handle.isNullOrBlank() && !manualClose.get()) {
                reconnectJob?.cancel()
                reconnectJob = scope.launch {
                    openSocket(resumptionHandle = handle)
                }
            }
        }

        root["toolCall"]?.jsonObject?.let { toolCall ->
            val calls = toolCall["functionCalls"]?.jsonArray.orEmpty().mapNotNull { item ->
                val obj = item.jsonObject
                val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val args = obj["args"]?.jsonObject ?: JsonObject(emptyMap())
                LiveServerEvent.ToolCall(id = id, name = name, args = args)
            }
            if (calls.isNotEmpty()) {
                // Gate outgoing realtime audio immediately until all tool responses are sent
                calls.forEach { pendingToolCallIds.add(it.id) }
                emitEvent(LiveServerEvent.ToolCallBatch(calls))
            }
        }

        root["toolCallCancellation"]?.jsonObject?.let { cancellation ->
            val ids = cancellation["ids"]?.jsonArray
                ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                .orEmpty()
            ids.forEach { pendingToolCallIds.remove(it) }
            if (ids.isNotEmpty()) {
                emitEvent(LiveServerEvent.ToolCallCancelled(ids))
            }
        }

        root["serverContent"]?.jsonObject?.let { content ->
            if (content["interrupted"]?.jsonPrimitive?.booleanOrNull == true) {
                emitEvent(LiveServerEvent.Interrupted)
            }

            content["inputTranscription"]?.jsonObject
                ?.get("text")?.jsonPrimitive?.contentOrNull
                ?.takeIf { it.isNotBlank() }
                ?.let { emitEvent(LiveServerEvent.InputTranscript(it)) }

            content["outputTranscription"]?.jsonObject
                ?.get("text")?.jsonPrimitive?.contentOrNull
                ?.takeIf { it.isNotBlank() }
                ?.let { emitEvent(LiveServerEvent.OutputTranscript(it)) }

            content["modelTurn"]?.jsonObject?.get("parts")?.jsonArray?.forEach { partEl ->
                val inlineData = partEl.jsonObject["inlineData"]?.jsonObject ?: return@forEach
                val mimeType = inlineData["mimeType"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val base64 = inlineData["data"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                if (mimeType.startsWith("audio/pcm")) {
                    val bytes = decodeBase64(base64)
                    if (bytes.isNotEmpty()) {
                        emitEvent(LiveServerEvent.AudioChunk(bytes))
                    }
                }
            }

            if (content["turnComplete"]?.jsonPrimitive?.booleanOrNull == true) {
                emitEvent(LiveServerEvent.TurnComplete)
            }
        }
    }

    fun sendPcmAudio16k(pcmBytes: ByteArray): Boolean {
        if (!setupCompleted || pcmBytes.isEmpty() || pendingToolCallIds.isNotEmpty()) {
            return false
        }
        val encoded = Base64.getEncoder().encodeToString(pcmBytes)
        return webSocket?.send(LiveSetupBuilder.buildAudioChunkJson(encoded)) ?: false
    }

    fun sendAudioStreamEnd(): Boolean {
        if (!setupCompleted || pendingToolCallIds.isNotEmpty()) return false
        return webSocket?.send(LiveSetupBuilder.buildAudioStreamEndJson()) ?: false
    }

    fun sendStartGreeting(openingPrompt: String = "Hello! I am ready to start."): Boolean {
        if (!setupCompleted) return false
        return webSocket?.send(LiveSetupBuilder.buildStartGreetingClientContentJson(openingPrompt)) ?: false
    }

    fun sendEndSession(): Boolean {
        if (!setupCompleted) return false
        if (pendingToolCallIds.isEmpty()) {
            webSocket?.send(LiveSetupBuilder.buildAudioStreamEndJson())
        }
        return webSocket?.send(LiveSetupBuilder.buildEndSessionClientContentJson()) ?: false
    }

    fun sendSilentToolResponses(responses: List<Triple<String, String, String>>): Boolean {
        if (responses.isEmpty()) return false
        val payload = LiveSetupBuilder.buildToolResponsesJson(responses)
        val sent = webSocket?.send(payload) ?: false
        responses.forEach { (id, _, _) -> pendingToolCallIds.remove(id) }
        return sent
    }

    fun sendSilentToolResponse(callId: String, toolName: String, result: String = "saved"): Boolean {
        return sendSilentToolResponses(listOf(Triple(callId, toolName, result)))
    }

    fun disconnect() {
        manualClose.set(true)
        setupTimeoutJob?.cancel()
        reconnectJob?.cancel()
        setupCompleted = false
        pendingToolCallIds.clear()
        webSocket?.close(1000, "User ended call")
        webSocket = null
    }

    private fun isApiKeyFailure(message: String, code: Int): Boolean {
        if (code == 401 || code == 403) return true
        val lower = message.lowercase()
        return lower.contains("api key not valid") ||
            lower.contains("api_key_invalid") ||
            lower.contains("invalid api key") ||
            lower.contains("permission denied")
    }

    private fun decodeBase64(encoded: String): ByteArray {
        return runCatching { Base64.getDecoder().decode(encoded) }.getOrDefault(ByteArray(0))
    }

    private fun emitEvent(event: LiveServerEvent) {
        _events.tryEmit(event)
    }
}

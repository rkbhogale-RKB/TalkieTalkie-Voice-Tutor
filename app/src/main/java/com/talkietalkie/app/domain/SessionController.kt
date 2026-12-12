package com.talkietalkie.app.domain

import com.talkietalkie.app.audio.AudioStreamManager
import com.talkietalkie.app.data.db.AttemptEntity
import com.talkietalkie.app.data.db.MistakeEntity
import com.talkietalkie.app.data.db.TalkDao
import com.talkietalkie.app.data.prefs.UserPreferencesRepository
import com.talkietalkie.app.live.GeminiLiveClient
import com.talkietalkie.app.live.LiveServerEvent
import com.talkietalkie.app.live.LiveSetupBuilder
import com.talkietalkie.app.live.TalkSessionConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID

enum class CallPhase {
    IDLE,
    CONNECTING,
    LISTENING,
    AI_SPEAKING,
    PREPARING_SCORECARD,
    FINISHED,
    ERROR
}

data class TranscriptLine(
    val id: String,
    val isUser: Boolean,
    val text: String
)

data class CallUiState(
    val phase: CallPhase = CallPhase.IDLE,
    val sessionTitle: String = "",
    val persona: String = "",
    val helpLanguageLabel: String = "",
    val activeModelLabel: String = "",
    val elapsedSeconds: Int = 0,
    val isMuted: Boolean = false,
    val showTranscript: Boolean = true,
    val micLevel: Float = 0f,
    val speakerLevel: Float = 0f,
    val mistakeCount: Int = 0,
    val learnerTurns: Int = 0,
    val transcript: List<TranscriptLine> = emptyList(),
    val statusBanner: String? = null,
    val errorMessage: String? = null,
    val completedAttemptId: String? = null
)

class SessionController(
    private val talkDao: TalkDao,
    private val prefsRepo: UserPreferencesRepository,
    private val liveClient: GeminiLiveClient = GeminiLiveClient(),
    private val audioManager: AudioStreamManager = AudioStreamManager()
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }

    private val _uiState = MutableStateFlow(CallUiState())
    val uiState: StateFlow<CallUiState> = _uiState.asStateFlow()

    private var eventJob: Job? = null
    private var timerJob: Job? = null
    private var levelJob: Job? = null
    private var endTimeoutJob: Job? = null

    private var activeApiKey: String = ""
    private var activeConfig: TalkSessionConfig? = null
    private var activeLessonId: String = "free_talk"
    private var activeMode: String = "free_talk"
    private var sessionStartedAt: Long = 0L

    private var greetingSent = false
    private var endRequested = false
    private var userTurnOpen = true
    private var grammarMistakeTurns = 0
    private var turnHadGrammarMistake = false
    private val loggedMistakeKeys = mutableSetOf<String>()
    private var finalized = false

    fun startSession(
        apiKey: String,
        config: TalkSessionConfig,
        lessonId: String,
        mode: String
    ) {
        cleanupJobs()

        activeApiKey = apiKey
        activeConfig = config
        activeLessonId = lessonId
        activeMode = mode
        sessionStartedAt = System.currentTimeMillis()
        greetingSent = false
        endRequested = false
        userTurnOpen = true
        grammarMistakeTurns = 0
        turnHadGrammarMistake = false
        loggedMistakeKeys.clear()
        finalized = false

        _uiState.value = CallUiState(
            phase = CallPhase.CONNECTING,
            sessionTitle = config.title,
            persona = config.persona,
            helpLanguageLabel = config.helpLanguage.shortLabel,
            statusBanner = "Connecting to ${config.persona}..."
        )

        scope.launch {
            talkDao.insertAttempt(
                AttemptEntity(
                    id = config.sessionId,
                    lessonId = lessonId,
                    title = config.title,
                    mode = mode,
                    helpLanguage = config.helpLanguage.displayName,
                    startedAt = sessionStartedAt,
                    targetPhrasesJson = json.encodeToString(config.targetPhrases)
                )
            )
        }

        eventJob = scope.launch {
            liveClient.events.collect { event -> handleServerEvent(event) }
        }

        levelJob = scope.launch {
            launch {
                audioManager.micLevel.collect { lvl ->
                    _uiState.update { it.copy(micLevel = lvl) }
                }
            }
            launch {
                audioManager.speakerLevel.collect { lvl ->
                    _uiState.update { it.copy(speakerLevel = lvl) }
                }
            }
        }

        liveClient.connect(apiKey = apiKey, config = config)
    }

    fun retryLastSession() {
        val config = activeConfig ?: return
        val key = activeApiKey
        if (key.isBlank()) return
        val freshConfig = config.copy(sessionId = UUID.randomUUID().toString())
        startSession(
            apiKey = key,
            config = freshConfig,
            lessonId = activeLessonId,
            mode = activeMode
        )
    }

    private fun handleServerEvent(event: LiveServerEvent) {
        when (event) {
            is LiveServerEvent.Connecting -> {
                _uiState.update {
                    it.copy(
                        activeModelLabel = event.modelLabel,
                        statusBanner = "Connecting (${event.modelLabel})..."
                    )
                }
            }

            LiveServerEvent.Connected -> {
                _uiState.update { it.copy(statusBanner = "Setting up voice session...") }
            }

            is LiveServerEvent.SetupComplete -> {
                val modelBadge = when (event.activeModelId) {
                    LiveSetupBuilder.MODEL_3_8_LIVE -> "Gemini 3.8 Live"
                    else -> "Gemini 4 Live"
                }
                _uiState.update {
                    it.copy(
                        phase = CallPhase.LISTENING,
                        activeModelLabel = modelBadge,
                        statusBanner = null
                    )
                }
                startTimer()
                audioManager.start { pcmChunk ->
                    liveClient.sendPcmAudio16k(pcmChunk)
                }
                if (!greetingSent) {
                    greetingSent = true
                    val opening = activeConfig?.openingPrompt ?: "Hello! I am ready to start."
                    liveClient.sendStartGreeting(opening)
                }
            }

            is LiveServerEvent.AudioChunk -> {
                if (_uiState.value.phase != CallPhase.PREPARING_SCORECARD) {
                    _uiState.update { it.copy(phase = CallPhase.AI_SPEAKING) }
                }
                audioManager.enqueuePlayback(event.pcm24kBytes)
            }

            is LiveServerEvent.InputTranscript -> {
                appendTranscript(isUser = true, chunk = event.text)
                if (userTurnOpen) {
                    userTurnOpen = false
                    turnHadGrammarMistake = false
                    _uiState.update { it.copy(learnerTurns = it.learnerTurns + 1) }
                }
            }

            is LiveServerEvent.OutputTranscript -> {
                appendTranscript(isUser = false, chunk = event.text)
            }

            LiveServerEvent.TurnComplete -> {
                userTurnOpen = true
                if (_uiState.value.phase != CallPhase.PREPARING_SCORECARD && !finalized) {
                    _uiState.update { it.copy(phase = CallPhase.LISTENING) }
                }
            }

            LiveServerEvent.Interrupted -> {
                audioManager.flushPlayback()
                userTurnOpen = true
                if (_uiState.value.phase != CallPhase.PREPARING_SCORECARD && !finalized) {
                    _uiState.update { it.copy(phase = CallPhase.LISTENING) }
                }
            }

            is LiveServerEvent.ToolCallBatch -> handleToolCallBatch(event.calls)

            is LiveServerEvent.ToolCallCancelled -> Unit

            is LiveServerEvent.SessionResumptionUpdate -> Unit

            is LiveServerEvent.GoAway -> {
                _uiState.update { it.copy(statusBanner = "Refreshing live connection...") }
            }

            is LiveServerEvent.Disconnected -> {
                if (event.willReconnect) {
                    _uiState.update { it.copy(statusBanner = event.reason) }
                } else if (!finalized && _uiState.value.phase != CallPhase.PREPARING_SCORECARD) {
                    if (_uiState.value.learnerTurns > 0) {
                        finalizeSession(
                            goalCompleted = null,
                            phrasesUsed = emptyList(),
                            strength = null
                        )
                    } else {
                        deleteEmptyAttempt()
                        _uiState.update {
                            it.copy(
                                phase = CallPhase.ERROR,
                                errorMessage = event.reason.ifBlank { "Disconnected before talk started." },
                                statusBanner = null
                            )
                        }
                    }
                }
            }

            is LiveServerEvent.Error -> {
                audioManager.stop()
                timerJob?.cancel()
                if (_uiState.value.learnerTurns > 0 && !finalized) {
                    finalizeSession(
                        goalCompleted = null,
                        phrasesUsed = emptyList(),
                        strength = null
                    )
                } else {
                    deleteEmptyAttempt()
                    _uiState.update {
                        it.copy(
                            phase = CallPhase.ERROR,
                            errorMessage = event.message.ifBlank { "Could not start live session." },
                            statusBanner = null
                        )
                    }
                }
            }
        }
    }

    private fun handleToolCallBatch(calls: List<LiveServerEvent.ToolCall>) {
        val config = activeConfig ?: return
        val responses = mutableListOf<Triple<String, String, String>>()
        var scorecardCall: LiveServerEvent.ToolCall? = null

        for (call in calls) {
            when (call.name) {
                "log_mistake" -> {
                    responses.add(Triple(call.id, call.name, "saved"))
                    recordMistake(config.sessionId, call.args)
                }

                "submit_scorecard" -> {
                    if (config.isFreeTalk && !endRequested) {
                        // Guard against premature wrap-up during continuous free talk
                        responses.add(Triple(call.id, call.name, "continue_conversation"))
                    } else {
                        responses.add(Triple(call.id, call.name, "scorecard_recorded"))
                        scorecardCall = call
                    }
                }

                else -> {
                    responses.add(Triple(call.id, call.name, "ignored"))
                }
            }
        }

        // Send all tool responses before un-gating outgoing audio
        liveClient.sendSilentToolResponses(responses)

        scorecardCall?.let { call ->
            val args: JsonObject = call.args
            val goalCompleted = args["goal_completed"]?.jsonPrimitive?.booleanOrNull ?: false
            val phrasesUsed = args["target_phrases_used"]?.jsonArray
                ?.mapNotNull { it.jsonPrimitive.contentOrNull?.trim() }
                ?.filter { it.isNotBlank() }
                .orEmpty()
            val strength = args["strength"]?.jsonPrimitive?.contentOrNull?.trim()

            finalizeSession(
                goalCompleted = goalCompleted,
                phrasesUsed = phrasesUsed,
                strength = strength
            )
        }
    }

    private fun recordMistake(sessionId: String, args: JsonObject) {
        val said = args["said"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val better = args["better"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val type = args["type"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase() ?: "other"
        val hint = args["hint"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()

        if (said.isBlank() || better.isBlank()) return
        val dedupeKey = "${said.lowercase()}->${better.lowercase()}"
        if (!loggedMistakeKeys.add(dedupeKey)) return

        if (type != "politeness" && !turnHadGrammarMistake) {
            turnHadGrammarMistake = true
            grammarMistakeTurns++
        }

        _uiState.update { it.copy(mistakeCount = it.mistakeCount + 1) }

        scope.launch {
            talkDao.insertMistake(
                MistakeEntity(
                    attemptId = sessionId,
                    said = said,
                    better = better,
                    type = type,
                    hint = hint
                )
            )
        }
    }

    fun toggleMute() {
        val nextMuted = !_uiState.value.isMuted
        audioManager.setMuted(nextMuted)
        if (nextMuted) {
            liveClient.sendAudioStreamEnd()
        }
        _uiState.update { it.copy(isMuted = nextMuted) }
    }

    fun toggleTranscript() {
        _uiState.update { it.copy(showTranscript = !it.showTranscript) }
    }

    fun endCall() {
        if (finalized || _uiState.value.phase == CallPhase.PREPARING_SCORECARD) return
        endRequested = true

        audioManager.stop()
        timerJob?.cancel()

        if (_uiState.value.learnerTurns == 0) {
            finalizeSession(
                goalCompleted = false,
                phrasesUsed = emptyList(),
                strength = null
            )
            return
        }

        _uiState.update {
            it.copy(
                phase = CallPhase.PREPARING_SCORECARD,
                statusBanner = "Preparing your scorecard..."
            )
        }

        val sent = liveClient.sendEndSession()
        if (!sent) {
            finalizeSession(
                goalCompleted = null,
                phrasesUsed = emptyList(),
                strength = null
            )
            return
        }

        endTimeoutJob?.cancel()
        endTimeoutJob = scope.launch {
            delay(10_000L)
            if (!finalized) {
                finalizeSession(
                    goalCompleted = null,
                    phrasesUsed = emptyList(),
                    strength = null
                )
            }
        }
    }

    private fun finalizeSession(
        goalCompleted: Boolean?,
        phrasesUsed: List<String>,
        strength: String?
    ) {
        if (finalized) return
        finalized = true

        endTimeoutJob?.cancel()
        timerJob?.cancel()
        audioManager.stop()
        liveClient.disconnect()

        val config = activeConfig ?: return
        val state = _uiState.value
        val endedAt = System.currentTimeMillis()
        val breakdown = ScoreCalculator.calculate(
            learnerTurns = state.learnerTurns,
            goalCompleted = goalCompleted,
            phrasesUsedCount = phrasesUsed.size,
            totalTargetPhrases = config.targetPhrases.size,
            grammarMistakeTurns = grammarMistakeTurns
        )

        scope.launch {
            talkDao.updateAttempt(
                AttemptEntity(
                    id = config.sessionId,
                    lessonId = activeLessonId,
                    title = config.title,
                    mode = activeMode,
                    helpLanguage = config.helpLanguage.displayName,
                    startedAt = sessionStartedAt,
                    endedAt = endedAt,
                    durationSeconds = state.elapsedSeconds,
                    learnerTurns = state.learnerTurns,
                    goalCompleted = goalCompleted,
                    score = breakdown.totalScore,
                    phrasesUsedJson = json.encodeToString(phrasesUsed),
                    targetPhrasesJson = json.encodeToString(config.targetPhrases),
                    strength = strength
                )
            )
            if (state.learnerTurns > 0) {
                prefsRepo.recordPracticeToday()
            }
            _uiState.update {
                it.copy(
                    phase = CallPhase.FINISHED,
                    statusBanner = null,
                    completedAttemptId = config.sessionId
                )
            }
        }
    }

    private fun deleteEmptyAttempt() {
        val id = activeConfig?.sessionId ?: return
        scope.launch { talkDao.deleteAttempt(id) }
    }

    fun resetState() {
        cleanupJobs()
        audioManager.stop()
        liveClient.disconnect()
        _uiState.value = CallUiState()
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (true) {
                delay(1000L)
                _uiState.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
            }
        }
    }

    private fun appendTranscript(isUser: Boolean, chunk: String) {
        _uiState.update { state ->
            val current = state.transcript.toMutableList()
            val last = current.lastOrNull()
            if (last != null && last.isUser == isUser) {
                val merged = mergeTranscriptText(last.text, chunk)
                current[current.lastIndex] = last.copy(text = merged)
            } else {
                current.add(
                    TranscriptLine(
                        id = "${System.nanoTime()}_${current.size}",
                        isUser = isUser,
                        text = chunk.trim()
                    )
                )
            }
            state.copy(transcript = current)
        }
    }

    private fun mergeTranscriptText(existing: String, incoming: String): String {
        val trimmedIncoming = incoming.trim()
        if (trimmedIncoming.isEmpty()) return existing
        if (existing.endsWith(" ") || incoming.startsWith(" ") || trimmedIncoming.firstOrNull()?.isLetterOrDigit() == false) {
            return (existing + incoming).replace("  ", " ").trim()
        }
        return "$existing $trimmedIncoming".trim()
    }

    private fun cleanupJobs() {
        eventJob?.cancel()
        timerJob?.cancel()
        levelJob?.cancel()
        endTimeoutJob?.cancel()
    }
}

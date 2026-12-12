package com.talkietalkie.app.domain

import com.talkietalkie.app.audio.AudioStreamManager
import com.talkietalkie.app.data.db.AttemptWithMistakes
import com.talkietalkie.app.live.GeminiLiveClient
import com.talkietalkie.app.live.HelpLanguage
import com.talkietalkie.app.live.LiveModelPreference
import com.talkietalkie.app.live.LiveServerEvent
import com.talkietalkie.app.live.MemoryTier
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
import java.util.UUID

enum class VoiceCoachPhase {
    IDLE,
    PREPARING,
    SPEAKING,
    DONE,
    ERROR
}

data class VoiceCoachUiState(
    val phase: VoiceCoachPhase = VoiceCoachPhase.IDLE,
    val caption: String = "",
    val languageLabel: String = "",
    val errorMessage: String? = null
)

/**
 * Triggers a lightweight 1-turn Gemini Live voice summary on the Scorecard screen,
 * speaking in the learner's selected help language (Marathi / Hindi / Simple English)
 * about their score and which mistake areas to focus on next.
 */
class ScorecardVoiceCoach(
    private val liveClient: GeminiLiveClient = GeminiLiveClient(),
    private val audioManager: AudioStreamManager = AudioStreamManager()
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _uiState = MutableStateFlow(VoiceCoachUiState())
    val uiState: StateFlow<VoiceCoachUiState> = _uiState.asStateFlow()

    private var eventJob: Job? = null
    private var timeoutJob: Job? = null

    fun playSummary(
        apiKey: String,
        attemptWithMistakes: AttemptWithMistakes,
        helpLanguage: HelpLanguage,
        voiceName: String,
        modelPreference: LiveModelPreference
    ) {
        if (apiKey.isBlank()) return
        stop()

        val summaryPrompt = buildCoachingPrompt(attemptWithMistakes, helpLanguage)
        val systemPrompt = """
            You are a warm, encouraging spoken-English coach for an Indian learner on TalkieTalkie.
            Speak ONLY 2-3 short, friendly sentences in ${helpLanguage.displayName}.
            Tell the learner what went well based on their score, and clearly mention the 1-2 specific English areas they should focus on next (keeping short English example phrases in English where helpful).
            Do not ask questions or wait for a reply.
        """.trimIndent()

        val config = TalkSessionConfig(
            sessionId = "coach_${UUID.randomUUID()}",
            title = "Scorecard Summary",
            persona = "Coach",
            voiceName = voiceName,
            userGoal = "Summarize feedback",
            helpLanguage = helpLanguage,
            targetPhrases = emptyList(),
            isFreeTalk = true,
            modelPreference = modelPreference,
            openingPrompt = summaryPrompt,
            memoryTier = MemoryTier.SHORT,
            customSystemInstructionOverride = systemPrompt,
            enableTools = false
        )

        _uiState.value = VoiceCoachUiState(
            phase = VoiceCoachPhase.PREPARING,
            languageLabel = helpLanguage.shortLabel
        )

        timeoutJob = scope.launch {
            delay(25_000L)
            if (_uiState.value.phase == VoiceCoachPhase.PREPARING ||
                _uiState.value.phase == VoiceCoachPhase.SPEAKING
            ) {
                finishCleanly()
            }
        }

        eventJob = scope.launch {
            liveClient.events.collect { event ->
                when (event) {
                    is LiveServerEvent.SetupComplete -> {
                        audioManager.startPlaybackOnly()
                        liveClient.sendStartGreeting(summaryPrompt)
                    }

                    is LiveServerEvent.AudioChunk -> {
                        _uiState.update { it.copy(phase = VoiceCoachPhase.SPEAKING) }
                        audioManager.enqueuePlayback(event.pcm24kBytes)
                    }

                    is LiveServerEvent.OutputTranscript -> {
                        _uiState.update { state ->
                            val nextCaption = if (state.caption.isBlank()) {
                                event.text.trim()
                            } else {
                                "${state.caption} ${event.text.trim()}".replace("  ", " ").trim()
                            }
                            state.copy(caption = nextCaption)
                        }
                    }

                    LiveServerEvent.TurnComplete -> {
                        delay(600L)
                        finishCleanly()
                    }

                    is LiveServerEvent.Error -> {
                        timeoutJob?.cancel()
                        audioManager.stop()
                        liveClient.disconnect()
                        _uiState.update {
                            it.copy(
                                phase = VoiceCoachPhase.ERROR,
                                errorMessage = event.message
                            )
                        }
                    }

                    else -> Unit
                }
            }
        }

        liveClient.connect(apiKey = apiKey, config = config)
    }

    private fun finishCleanly() {
        timeoutJob?.cancel()
        liveClient.disconnect()
        scope.launch {
            delay(400L)
            audioManager.stop()
            _uiState.update {
                if (it.phase != VoiceCoachPhase.ERROR) it.copy(phase = VoiceCoachPhase.DONE) else it
            }
        }
    }

    fun stop() {
        timeoutJob?.cancel()
        eventJob?.cancel()
        audioManager.stop()
        liveClient.disconnect()
        _uiState.value = VoiceCoachUiState()
    }

    companion object {
        fun buildCoachingPrompt(
            data: AttemptWithMistakes,
            helpLanguage: HelpLanguage
        ): String {
            val attempt = data.attempt
            val mistakes = data.mistakes
            val scoreText = attempt.score?.let { "$it out of 100" } ?: "not scored (very short call)"
            val topCategories = mistakes
                .groupingBy { it.type }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .take(3)
                .joinToString(", ") { "${it.key} (${it.value})" }
                .ifBlank { "none" }
            val sampleCorrections = mistakes
                .take(2)
                .joinToString("; ") { "'${it.said}' -> '${it.better}'" }
                .ifBlank { "none" }

            return """
                Please speak a short 2-3 sentence summary in ${helpLanguage.displayName} for this English talk:
                - Topic: ${attempt.title}
                - Score: $scoreText
                - Learner turns: ${attempt.learnerTurns}
                - Top mistake areas: $topCategories
                - Example corrections: $sampleCorrections
                - Observed strength: ${attempt.strength ?: "Good effort speaking"}
                Focus on telling the learner which area to practice next!
            """.trimIndent()
        }
    }
}

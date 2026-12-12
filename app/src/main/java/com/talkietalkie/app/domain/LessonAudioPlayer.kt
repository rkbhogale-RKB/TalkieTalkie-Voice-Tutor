package com.talkietalkie.app.domain

import com.talkietalkie.app.audio.AudioStreamManager
import com.talkietalkie.app.data.lessons.GuidedLesson
import com.talkietalkie.app.live.GeminiLiveClient
import com.talkietalkie.app.live.HelpLanguage
import com.talkietalkie.app.live.LiveModelPreference
import com.talkietalkie.app.live.LiveServerEvent
import com.talkietalkie.app.live.MemoryTier
import com.talkietalkie.app.live.TalkSessionConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

enum class LessonAudioPhase {
    IDLE,
    LOADING,
    SPEAKING,
    ERROR
}

data class LessonAudioUiState(
    val phase: LessonAudioPhase = LessonAudioPhase.IDLE,
    val activeLineIndex: Int = -1,
    val errorMessage: String? = null
)

/**
 * Dual-voice (Male + Female) cached audio player for Guided Lessons.
 *
 * Optimization:
 * - Caches synthesized 24 kHz PCM audio in memory by (voiceName, lineText) so replays
 *   cost 0 tokens and start instantaneously.
 * - Reuses one Male and one Female Gemini Live WebSocket per open lesson instead of
 *   reconnecting on every line.
 */
class LessonAudioPlayer(
    private val audioManager: AudioStreamManager = AudioStreamManager()
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pcmCache = ConcurrentHashMap<String, ByteArray>()

    private val _uiState = MutableStateFlow(LessonAudioUiState())
    val uiState: StateFlow<LessonAudioUiState> = _uiState.asStateFlow()

    private var activeLessonId: String? = null
    private var maleVoice: String = "Puck"
    private var femaleVoice: String = "Kore"
    private var maleClient: GeminiLiveClient? = null
    private var femaleClient: GeminiLiveClient? = null
    private var maleReady: CompletableDeferred<Boolean>? = null
    private var femaleReady: CompletableDeferred<Boolean>? = null

    private var activeSpeakJob: Job? = null
    private var maleListenerJob: Job? = null
    private var femaleListenerJob: Job? = null

    @Volatile
    private var currentTurnBuffer: ByteArrayOutputStream? = null

    @Volatile
    private var currentTurnDone: CompletableDeferred<Unit>? = null

    fun prepareLesson(lesson: GuidedLesson) {
        if (activeLessonId != lesson.id) {
            release()
            activeLessonId = lesson.id
            maleVoice = lesson.maleVoice
            femaleVoice = lesson.femaleVoice
        }
    }

    fun speakLine(
        apiKey: String,
        lesson: GuidedLesson,
        lineIndex: Int,
        speaker: String,
        text: String,
        modelPreference: LiveModelPreference,
        onFinished: (() -> Unit)? = null
    ) {
        prepareLesson(lesson)
        activeSpeakJob?.cancel()
        audioManager.flushPlayback()

        val voice = if (speaker == "M") lesson.maleVoice else lesson.femaleVoice
        val cacheKey = "$voice::$text"

        activeSpeakJob = scope.launch {
            val cached = pcmCache[cacheKey]
            if (cached != null && cached.isNotEmpty()) {
                playCachedPcm(lineIndex, cached)
                onFinished?.invoke()
                return@launch
            }

            if (apiKey.isBlank()) {
                _uiState.value = LessonAudioUiState(
                    phase = LessonAudioPhase.ERROR,
                    activeLineIndex = lineIndex,
                    errorMessage = "Add your Gemini API key in Settings to hear lesson voices."
                )
                return@launch
            }

            _uiState.value = LessonAudioUiState(
                phase = LessonAudioPhase.LOADING,
                activeLineIndex = lineIndex
            )

            val client = ensureVoiceClient(
                apiKey = apiKey,
                isMale = speaker == "M",
                voiceName = voice,
                modelPreference = modelPreference
            )
            if (client == null) {
                _uiState.value = LessonAudioUiState(
                    phase = LessonAudioPhase.ERROR,
                    activeLineIndex = lineIndex,
                    errorMessage = "Could not connect to lesson voice."
                )
                return@launch
            }

            audioManager.startPlaybackOnly()
            val turnBuffer = ByteArrayOutputStream()
            val turnDone = CompletableDeferred<Unit>()
            currentTurnBuffer = turnBuffer
            currentTurnDone = turnDone

            val prompt = "Read ONLY this exact English sentence aloud clearly at a friendly learning pace, adding nothing else: \"$text\""
            val sent = client.sendStartGreeting(prompt)
            if (!sent) {
                _uiState.value = LessonAudioUiState(
                    phase = LessonAudioPhase.ERROR,
                    activeLineIndex = lineIndex,
                    errorMessage = "Voice connection interrupted. Tap to retry."
                )
                return@launch
            }

            withTimeoutOrNull(18_000L) { turnDone.await() }
            val recorded = turnBuffer.toByteArray()
            if (recorded.isNotEmpty()) {
                if (pcmCache.size > 80) {
                    pcmCache.clear()
                }
                pcmCache[cacheKey] = recorded
            }
            currentTurnBuffer = null
            currentTurnDone = null

            delay(350L)
            _uiState.value = LessonAudioUiState(phase = LessonAudioPhase.IDLE, activeLineIndex = lineIndex)
            onFinished?.invoke()
        }
    }

    private suspend fun playCachedPcm(lineIndex: Int, pcmBytes: ByteArray) {
        _uiState.value = LessonAudioUiState(
            phase = LessonAudioPhase.SPEAKING,
            activeLineIndex = lineIndex
        )
        audioManager.startPlaybackOnly()
        val chunkSize = 4800 // 100ms at 24kHz 16-bit mono
        var offset = 0
        while (offset < pcmBytes.size) {
            val end = (offset + chunkSize).coerceAtMost(pcmBytes.size)
            audioManager.enqueuePlayback(pcmBytes.copyOfRange(offset, end))
            offset = end
        }
        // Estimated audio duration: bytes / (24000 * 2) seconds
        val durationMs = ((pcmBytes.size.toLong() * 1000L) / 48_000L).coerceAtLeast(350L)
        delay(durationMs + 200L)
        _uiState.value = LessonAudioUiState(phase = LessonAudioPhase.IDLE, activeLineIndex = lineIndex)
    }

    private suspend fun ensureVoiceClient(
        apiKey: String,
        isMale: Boolean,
        voiceName: String,
        modelPreference: LiveModelPreference
    ): GeminiLiveClient? {
        val existing = if (isMale) maleClient else femaleClient
        val existingReady = if (isMale) maleReady else femaleReady
        if (existing != null && existingReady != null) {
            val ok = withTimeoutOrNull(12_000L) { existingReady.await() } ?: false
            if (ok) return existing
        }

        val client = GeminiLiveClient()
        val ready = CompletableDeferred<Boolean>()
        if (isMale) {
            maleClient?.disconnect()
            maleListenerJob?.cancel()
            maleClient = client
            maleReady = ready
        } else {
            femaleClient?.disconnect()
            femaleListenerJob?.cancel()
            femaleClient = client
            femaleReady = ready
        }

        val listenerJob = scope.launch {
            client.events.collect { event ->
                when (event) {
                    is LiveServerEvent.SetupComplete -> {
                        if (!ready.isCompleted) ready.complete(true)
                    }
                    is LiveServerEvent.AudioChunk -> {
                        _uiState.value = _uiState.value.copy(phase = LessonAudioPhase.SPEAKING)
                        currentTurnBuffer?.write(event.pcm24kBytes)
                        audioManager.enqueuePlayback(event.pcm24kBytes)
                    }
                    LiveServerEvent.TurnComplete -> {
                        currentTurnDone?.complete(Unit)
                    }
                    is LiveServerEvent.Error -> {
                        if (!ready.isCompleted) ready.complete(false)
                        currentTurnDone?.complete(Unit)
                        _uiState.value = LessonAudioUiState(
                            phase = LessonAudioPhase.ERROR,
                            activeLineIndex = _uiState.value.activeLineIndex,
                            errorMessage = event.message
                        )
                    }
                    else -> Unit
                }
            }
        }
        if (isMale) maleListenerJob = listenerJob else femaleListenerJob = listenerJob

        val systemInstruction = """
            You are a clear spoken-English voice narrator for an Indian learner.
            When given a sentence in quotes, read ONLY that exact English sentence aloud at a clear, natural, slightly unhurried pace.
            Do not add greetings, explanations, or extra words.
        """.trimIndent()

        val config = TalkSessionConfig(
            sessionId = "lesson_${UUID.randomUUID()}",
            title = "Guided Lesson Narration",
            persona = if (isMale) "Male Voice" else "Female Voice",
            voiceName = voiceName,
            userGoal = "Read dialogue line aloud",
            helpLanguage = HelpLanguage.ENGLISH_ONLY,
            targetPhrases = emptyList(),
            isFreeTalk = true,
            modelPreference = modelPreference,
            memoryTier = MemoryTier.SHORT,
            customSystemInstructionOverride = systemInstruction,
            enableTools = false
        )

        client.connect(apiKey = apiKey, config = config)
        val connected = withTimeoutOrNull(14_000L) { ready.await() } ?: false
        return if (connected) client else null
    }

    fun stopPlayback() {
        activeSpeakJob?.cancel()
        currentTurnDone?.complete(Unit)
        audioManager.stop()
        _uiState.value = LessonAudioUiState(phase = LessonAudioPhase.IDLE, activeLineIndex = _uiState.value.activeLineIndex)
    }

    fun release() {
        stopPlayback()
        maleListenerJob?.cancel()
        femaleListenerJob?.cancel()
        maleClient?.disconnect()
        femaleClient?.disconnect()
        maleClient = null
        femaleClient = null
        maleReady = null
        femaleReady = null
        activeLessonId = null
    }
}

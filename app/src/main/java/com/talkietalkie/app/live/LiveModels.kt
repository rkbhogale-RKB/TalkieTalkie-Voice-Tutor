package com.talkietalkie.app.live

import kotlinx.serialization.json.JsonObject

/**
 * Supported Gemini Live model modes.
 * AUTO starts with Gemini 4 Live and falls back cleanly to Gemini 3.8 Live if setup is rejected.
 */
enum class LiveModelPreference(val displayName: String) {
    AUTO("Auto (4 Live -> 3.8 Live)"),
    GEMINI_4_LIVE("Gemini 4 Live"),
    GEMINI_3_8_LIVE("Gemini 3.8 Live")
}

/**
 * Controls how much conversational history is kept before sliding-window compression runs.
 * - SHORT: ~3 turns (Free Talk & Basic 5-6 turn scenes)
 * - MEDIUM: ~5-6 turns (Office & Admin scenes)
 * - LONG: ~6-8+ turns (Interview & Business 20+ turn scenes)
 */
enum class MemoryTier(val triggerTokens: Int, val targetTokens: Int) {
    SHORT(triggerTokens = 3500, targetTokens = 1500),
    MEDIUM(triggerTokens = 6000, targetTokens = 2800),
    LONG(triggerTokens = 9000, targetTokens = 4500)
}

/**
 * Configuration describing the spoken-English session sent to Gemini Live.
 */
data class TalkSessionConfig(
    val sessionId: String,
    val title: String,
    val persona: String,
    val voiceName: String,
    val userGoal: String,
    val helpLanguage: HelpLanguage,
    val targetPhrases: List<String>,
    val isFreeTalk: Boolean,
    val modelPreference: LiveModelPreference = LiveModelPreference.AUTO,
    val openingPrompt: String = "Hello! I am ready to start.",
    val memoryTier: MemoryTier = MemoryTier.SHORT,
    val turnRangeHint: String = "5-6 turns",
    val customSystemInstructionOverride: String? = null,
    val enableTools: Boolean = true
)

enum class HelpLanguage(val displayName: String, val shortLabel: String) {
    MARATHI("Marathi", "मराठी"),
    HINDI("Hindi", "हिंदी"),
    ENGLISH_ONLY("Simple English", "English")
}

sealed interface LiveServerEvent {
    data class Connecting(val modelLabel: String) : LiveServerEvent
    data object Connected : LiveServerEvent
    data class SetupComplete(val activeModelId: String) : LiveServerEvent
    data class AudioChunk(val pcm24kBytes: ByteArray) : LiveServerEvent {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is AudioChunk) return false
            return pcm24kBytes.contentEquals(other.pcm24kBytes)
        }

        override fun hashCode(): Int = pcm24kBytes.contentHashCode()
    }

    data class InputTranscript(val text: String) : LiveServerEvent
    data class OutputTranscript(val text: String) : LiveServerEvent
    data object TurnComplete : LiveServerEvent
    data object Interrupted : LiveServerEvent
    data class ToolCallBatch(val calls: List<ToolCall>) : LiveServerEvent
    data class ToolCall(
        val id: String,
        val name: String,
        val args: JsonObject
    )

    data class ToolCallCancelled(val ids: List<String>) : LiveServerEvent
    data class SessionResumptionUpdate(val newHandle: String, val resumable: Boolean) : LiveServerEvent
    data class GoAway(val timeLeft: String?) : LiveServerEvent
    data class Disconnected(val reason: String, val willReconnect: Boolean) : LiveServerEvent
    data class Error(val message: String, val isFatal: Boolean = true) : LiveServerEvent
}

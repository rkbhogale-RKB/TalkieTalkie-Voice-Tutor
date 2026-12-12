package com.talkietalkie.app.data.lessons

import com.talkietalkie.app.live.HelpLanguage
import com.talkietalkie.app.live.LiveModelPreference
import com.talkietalkie.app.live.MemoryTier
import com.talkietalkie.app.live.TalkSessionConfig
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

@Serializable
data class LessonsCatalog(
    val lessons: List<LessonItem> = emptyList()
)

@Serializable
data class LessonItem(
    val id: String,
    val section: String = "lesson",
    val category: String = "Basic Day-to-Day",
    val track: String,
    val difficulty: String = "Basic",
    @SerialName("memory_tier") val memoryTier: String = "SHORT",
    @SerialName("turn_range_hint") val turnRangeHint: String = "5-6 turns",
    @SerialName("target_turns_min") val targetTurnsMin: Int = 5,
    @SerialName("target_turns_max") val targetTurnsMax: Int = 6,
    @SerialName("scenario_title") val scenarioTitle: String,
    val subtitle: String = "",
    val persona: String,
    val voice: String = "Kore",
    @SerialName("user_goal") val userGoal: String,
    @SerialName("duration_hint") val durationHint: String = "2-3 min",
    @SerialName("is_coming_soon") val isComingSoon: Boolean = false,
    @SerialName("opening_variations") val openingVariations: List<String> = emptyList(),
    @SerialName("target_phrases") val targetPhrases: List<TargetPhrase> = emptyList()
) {
    fun resolvedMemoryTier(): MemoryTier =
        runCatching { MemoryTier.valueOf(memoryTier.uppercase()) }.getOrDefault(MemoryTier.SHORT)

    fun toSessionConfig(
        helpLanguage: HelpLanguage,
        modelPreference: LiveModelPreference = LiveModelPreference.AUTO
    ): TalkSessionConfig {
        val openingDirective = pickVariationFor(id, openingVariations)
        val greetingTrigger = if (openingDirective != null) {
            "I am ready to start the roleplay '$scenarioTitle'. Opening angle: $openingDirective"
        } else {
            "Hello! I am ready to start the roleplay '$scenarioTitle'."
        }
        return TalkSessionConfig(
            sessionId = UUID.randomUUID().toString(),
            title = scenarioTitle,
            persona = persona,
            voiceName = voice,
            userGoal = userGoal,
            helpLanguage = helpLanguage,
            targetPhrases = targetPhrases.map { it.en },
            isFreeTalk = false,
            modelPreference = modelPreference,
            openingPrompt = greetingTrigger,
            memoryTier = resolvedMemoryTier(),
            turnRangeHint = turnRangeHint
        )
    }

    companion object {
        private val lastVariationIndexById = ConcurrentHashMap<String, Int>()

        fun pickVariationFor(id: String, variations: List<String>): String? {
            if (variations.isEmpty()) return null
            if (variations.size == 1) return variations.first()
            val prev = lastVariationIndexById[id]
            val candidates = variations.indices.filter { it != prev }
            val chosen = candidates.random()
            lastVariationIndexById[id] = chosen
            return variations[chosen]
        }
    }
}

@Serializable
data class TargetPhrase(
    val en: String,
    val mr: String = "",
    val hi: String = ""
) {
    fun hintFor(language: HelpLanguage): String = when (language) {
        HelpLanguage.MARATHI -> mr
        HelpLanguage.HINDI -> hi
        HelpLanguage.ENGLISH_ONLY -> ""
    }
}

object FreeTalkFactory {
    const val FREE_TALK_LESSON_ID = "free_talk"

    val VARIETY_TOPICS = listOf(
        "Your favourite street food or comfort dish",
        "A movie, cricket match, or series you watched recently",
        "Chai vs. coffee and your morning routine",
        "A dream place in India or abroad you want to visit",
        "Your favourite festival and how you celebrate it",
        "What you enjoy doing on a lazy Sunday",
        "A skill or hobby you want to learn this year",
        "A funny or memorable school or college memory",
        "Living in a big city vs. a peaceful hometown",
        "Music or songs you listen to while travelling",
        "How technology or AI helps you in daily life",
        "Cooking at home vs. ordering food online",
        "Your favourite season (monsoon, winter, or summer) and why",
        "A person who inspires you in real life",
        "Planning a short weekend trip with friends or family",
        "Your favourite sport or fitness routine",
        "Something interesting that happened to you this week",
        "Books, podcasts, or YouTube channels you enjoy"
    )

    @Volatile
    private var lastPickedIndex = -1

    fun pickNextTopic(): String {
        val indices = VARIETY_TOPICS.indices.filter { it != lastPickedIndex }
        val chosen = indices.random()
        lastPickedIndex = chosen
        return VARIETY_TOPICS[chosen]
    }

    fun createConfig(
        helpLanguage: HelpLanguage,
        topicPrompt: String? = null,
        voiceName: String = "Kore",
        modelPreference: LiveModelPreference = LiveModelPreference.AUTO
    ): TalkSessionConfig {
        val chosenTopic = topicPrompt?.takeIf { it.isNotBlank() } ?: pickNextTopic()
        val title = topicPrompt?.takeIf { it.isNotBlank() } ?: "Everyday English Talk"
        val goal = "Have an engaging, continuous English conversation starting with: $chosenTopic"
        val opening = "Hi! Let's practice English together. Please greet me briefly and ask an interesting question about: $chosenTopic"
        return TalkSessionConfig(
            sessionId = UUID.randomUUID().toString(),
            title = title,
            persona = "Tara",
            voiceName = voiceName,
            userGoal = goal,
            helpLanguage = helpLanguage,
            targetPhrases = emptyList(),
            isFreeTalk = true,
            modelPreference = modelPreference,
            openingPrompt = opening
        )
    }
}

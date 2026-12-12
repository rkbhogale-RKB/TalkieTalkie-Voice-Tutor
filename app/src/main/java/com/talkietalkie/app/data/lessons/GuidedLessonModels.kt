package com.talkietalkie.app.data.lessons

import com.talkietalkie.app.live.HelpLanguage
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GuidedLessonsCatalog(
    val lessons: List<GuidedLesson> = emptyList()
)

@Serializable
data class GuidedLesson(
    val id: String,
    val level: String, // "Basic" or "Intermediate"
    val topic: String,
    val title: String,
    val subtitle: String,
    @SerialName("male_name") val maleName: String = "Neel",
    @SerialName("male_voice") val maleVoice: String = "Puck",
    @SerialName("female_name") val femaleName: String = "Tara",
    @SerialName("female_voice") val femaleVoice: String = "Kore",
    @SerialName("related_roleplay_id") val relatedRoleplayId: String? = null,
    val concepts: List<LessonConcept> = emptyList(),
    val dialogue: List<DialogueLine> = emptyList()
)

@Serializable
data class LessonConcept(
    @SerialName("rule_title") val ruleTitle: String,
    val pattern: String,
    @SerialName("explanation_mr") val explanationMr: String,
    @SerialName("explanation_hi") val explanationHi: String,
    @SerialName("explanation_en") val explanationEn: String,
    @SerialName("example_en") val exampleEn: String,
    @SerialName("avoid_en") val avoidEn: String = ""
) {
    fun explanationFor(language: HelpLanguage): String = when (language) {
        HelpLanguage.MARATHI -> explanationMr
        HelpLanguage.HINDI -> explanationHi
        HelpLanguage.ENGLISH_ONLY -> explanationEn
    }
}

@Serializable
data class DialogueLine(
    val speaker: String, // "M" or "F"
    val en: String,
    val mr: String,
    val hi: String,
    @SerialName("note_mr") val noteMr: String,
    @SerialName("note_hi") val noteHi: String,
    @SerialName("note_en") val noteEn: String
) {
    fun translationFor(language: HelpLanguage): String = when (language) {
        HelpLanguage.MARATHI -> mr
        HelpLanguage.HINDI -> hi
        HelpLanguage.ENGLISH_ONLY -> ""
    }

    fun noteFor(language: HelpLanguage): String = when (language) {
        HelpLanguage.MARATHI -> noteMr
        HelpLanguage.HINDI -> noteHi
        HelpLanguage.ENGLISH_ONLY -> noteEn
    }
}

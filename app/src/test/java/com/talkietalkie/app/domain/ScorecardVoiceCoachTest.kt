package com.talkietalkie.app.domain

import com.talkietalkie.app.data.db.AttemptEntity
import com.talkietalkie.app.data.db.AttemptWithMistakes
import com.talkietalkie.app.data.db.MistakeEntity
import com.talkietalkie.app.data.lessons.LessonsCatalog
import com.talkietalkie.app.live.HelpLanguage
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ScorecardVoiceCoachTest {

    @Test
    fun `coaching prompt summarizes score, top mistake categories, and help language`() {
        val data = AttemptWithMistakes(
            attempt = AttemptEntity(
                id = "a1",
                lessonId = "rp_int_hr_01",
                title = "HR First-Round Interview",
                mode = "roleplay",
                helpLanguage = "Marathi",
                startedAt = 1000L,
                endedAt = 2000L,
                durationSeconds = 120,
                learnerTurns = 12,
                goalCompleted = true,
                score = 84,
                strength = "Clear confidence"
            ),
            mistakes = listOf(
                MistakeEntity(
                    id = 1,
                    attemptId = "a1",
                    said = "I am working here since 2 years",
                    better = "I have been working here for two years",
                    type = "tense",
                    hint = "Use present perfect continuous"
                ),
                MistakeEntity(
                    id = 2,
                    attemptId = "a1",
                    said = "I go yesterday",
                    better = "I went yesterday",
                    type = "tense",
                    hint = "Past tense"
                ),
                MistakeEntity(
                    id = 3,
                    attemptId = "a1",
                    said = "discussed about project",
                    better = "discussed the project",
                    type = "preposition",
                    hint = "No about after discuss"
                )
            )
        )

        val prompt = ScorecardVoiceCoach.buildCoachingPrompt(data, HelpLanguage.MARATHI)
        assertTrue(prompt.contains("Marathi"))
        assertTrue(prompt.contains("84 out of 100"))
        assertTrue(prompt.contains("tense (2)"))
        assertTrue(prompt.contains("preposition (1)"))
    }

    @Test
    fun `lessons json catalog parses all 5 roleplay categories cleanly`() {
        val assetFile = File("src/main/assets/lessons.json").takeIf { it.exists() }
            ?: File("app/src/main/assets/lessons.json")
        assertTrue("lessons.json must exist at ${assetFile.absolutePath}", assetFile.exists())

        val catalog = Json { ignoreUnknownKeys = true }
            .decodeFromString<LessonsCatalog>(assetFile.readText())
        val roleplays = catalog.lessons.filter { it.section == "roleplay" }
        val categories = roleplays.map { it.category }.toSet()

        assertEquals(16, roleplays.size)
        assertTrue(
            categories.containsAll(
                listOf(
                    "Basic Day-to-Day",
                    "Interview Level",
                    "Office (Non-Tech)",
                    "Admin & Ops",
                    "Business Scenes"
                )
            )
        )
        assertTrue(roleplays.all { it.openingVariations.size >= 2 })
    }
}

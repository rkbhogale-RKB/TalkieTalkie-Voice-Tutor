package com.talkietalkie.app.data.lessons

import com.talkietalkie.app.live.HelpLanguage
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GuidedLessonCatalogTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val allowedMaleVoices = setOf("Puck", "Charon")
    private val allowedFemaleVoices = setOf("Kore", "Aoede")

    @Test
    fun `guided_lessons json contains 10 basic and 10 intermediate lessons with valid 2-voice setup`() {
        val guidedFile = File("src/main/assets/guided_lessons.json").takeIf { it.exists() }
            ?: File("app/src/main/assets/guided_lessons.json")
        assertTrue(guidedFile.exists())

        val roleplayFile = File("src/main/assets/lessons.json").takeIf { it.exists() }
            ?: File("app/src/main/assets/lessons.json")
        assertTrue(roleplayFile.exists())

        val guidedCatalog = json.decodeFromString<GuidedLessonsCatalog>(guidedFile.readText())
        val roleplayCatalog = json.decodeFromString<LessonsCatalog>(roleplayFile.readText())
        val roleplayIds = roleplayCatalog.lessons.map { it.id }.toSet()

        val lessons = guidedCatalog.lessons
        assertEquals(20, lessons.size)
        assertEquals(10, lessons.count { it.level == "Basic" })
        assertEquals(10, lessons.count { it.level == "Intermediate" })

        lessons.forEach { lesson ->
            assertTrue("${lesson.id} maleVoice invalid", lesson.maleVoice in allowedMaleVoices)
            assertTrue("${lesson.id} femaleVoice invalid", lesson.femaleVoice in allowedFemaleVoices)
            assertTrue("${lesson.id} needs concepts", lesson.concepts.isNotEmpty())
            assertTrue("${lesson.id} needs >=2 dialogue lines", lesson.dialogue.size >= 2)

            lesson.concepts.forEach { concept ->
                assertTrue(concept.explanationFor(HelpLanguage.MARATHI).isNotBlank())
                assertTrue(concept.explanationFor(HelpLanguage.HINDI).isNotBlank())
                assertTrue(concept.explanationFor(HelpLanguage.ENGLISH_ONLY).isNotBlank())
                assertTrue(concept.exampleEn.isNotBlank())
            }

            lesson.dialogue.forEach { line ->
                assertTrue(line.speaker == "M" || line.speaker == "F")
                assertTrue(line.en.isNotBlank())
                assertTrue(line.translationFor(HelpLanguage.MARATHI).isNotBlank())
                assertTrue(line.translationFor(HelpLanguage.HINDI).isNotBlank())
                assertTrue(line.noteFor(HelpLanguage.MARATHI).isNotBlank())
                assertTrue(line.noteFor(HelpLanguage.HINDI).isNotBlank())
                assertTrue(line.noteFor(HelpLanguage.ENGLISH_ONLY).isNotBlank())
            }

            lesson.relatedRoleplayId?.let { linkedId ->
                assertNotNull("$linkedId missing from lessons.json", linkedId.takeIf { it in roleplayIds })
            }
        }
    }
}

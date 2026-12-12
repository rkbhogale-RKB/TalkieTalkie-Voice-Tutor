package com.talkietalkie.app.live

import com.talkietalkie.app.data.lessons.FreeTalkFactory
import com.talkietalkie.app.data.lessons.LessonItem
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveSetupBuilderTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `setup json contains verified gemini-4-live fields and non-blocking tools`() {
        val config = TalkSessionConfig(
            sessionId = "s1",
            title = "Ordering at a café",
            persona = "Neel",
            voiceName = "Puck",
            userGoal = "Order coffee and pay",
            helpLanguage = HelpLanguage.MARATHI,
            targetPhrases = listOf("Can I have a coffee, please?"),
            isFreeTalk = false,
            memoryTier = MemoryTier.MEDIUM
        )

        val profile = LiveSetupBuilder.profilesFor(LiveModelPreference.AUTO).first()
        val root = LiveSetupBuilder.buildSetupJson(config, profile = profile, resumptionHandle = "handle_123")
        val setup = root["setup"]!!.jsonObject

        assertEquals("models/gemini-4-live", setup["model"]!!.jsonPrimitive.content)

        val genConfig = setup["generationConfig"]!!.jsonObject
        assertEquals("AUDIO", genConfig["responseModalities"]!!.jsonArray[0].jsonPrimitive.content)
        assertEquals(
            "MINIMAL",
            genConfig["thinkingConfig"]!!.jsonObject["thinkingLevel"]!!.jsonPrimitive.content
        )

        val speechConfig = genConfig["speechConfig"]!!.jsonObject
        assertEquals("en-IN", speechConfig["languageCode"]!!.jsonPrimitive.content)
        assertEquals(
            "Puck",
            speechConfig["voiceConfig"]!!.jsonObject["prebuiltVoiceConfig"]!!.jsonObject["voiceName"]!!.jsonPrimitive.content
        )

        val vad = setup["realtimeInputConfig"]!!.jsonObject["automaticActivityDetection"]!!.jsonObject
        assertEquals(900, vad["silenceDurationMs"]!!.jsonPrimitive.intOrNull)

        val compression = setup["contextWindowCompression"]!!.jsonObject
        assertEquals(6000, compression["triggerTokens"]!!.jsonPrimitive.intOrNull)
        assertEquals(
            2800,
            compression["slidingWindow"]!!.jsonObject["targetTokens"]!!.jsonPrimitive.intOrNull
        )

        assertEquals(
            "handle_123",
            setup["sessionResumption"]!!.jsonObject["handle"]!!.jsonPrimitive.content
        )

        assertTrue(setup.containsKey("inputAudioTranscription"))
        assertTrue(setup.containsKey("outputAudioTranscription"))

        val declarations = setup["tools"]!!.jsonArray[0].jsonObject["functionDeclarations"]!!.jsonArray
        assertEquals(2, declarations.size)
        declarations.forEach { decl ->
            assertEquals("NON_BLOCKING", decl.jsonObject["behavior"]!!.jsonPrimitive.content)
        }
    }

    @Test
    fun `long memory tier for interview and business keeps 6-8+ turn window`() {
        val item = LessonItem(
            id = "rp_int_hr_01",
            section = "roleplay",
            category = "Interview Level",
            track = "Interview Level",
            difficulty = "Advanced",
            memoryTier = "LONG",
            turnRangeHint = "15-20+ turns",
            scenarioTitle = "HR First-Round Interview",
            persona = "Tara",
            userGoal = "Introduce yourself",
            openingVariations = listOf("Variation A", "Variation B")
        )

        val config = item.toSessionConfig(HelpLanguage.MARATHI)
        assertEquals(MemoryTier.LONG, config.memoryTier)

        val setup = LiveSetupBuilder.buildSetupJson(config)["setup"]!!.jsonObject
        val compression = setup["contextWindowCompression"]!!.jsonObject
        assertEquals(9000, compression["triggerTokens"]!!.jsonPrimitive.intOrNull)
        assertEquals(4500, compression["slidingWindow"]!!.jsonObject["targetTokens"]!!.jsonPrimitive.intOrNull)

        val firstVariation = LessonItem.pickVariationFor("test_var", item.openingVariations)
        val secondVariation = LessonItem.pickVariationFor("test_var", item.openingVariations)
        assertNotEquals(firstVariation, secondVariation)
    }

    @Test
    fun `free talk uses tight compression, continuous prompt, and rohit gemini credits`() {
        val config = FreeTalkFactory.createConfig(helpLanguage = HelpLanguage.MARATHI)
        val setup = LiveSetupBuilder.buildSetupJson(config)["setup"]!!.jsonObject

        val compression = setup["contextWindowCompression"]!!.jsonObject
        assertEquals(3500, compression["triggerTokens"]!!.jsonPrimitive.intOrNull)
        assertEquals(1500, compression["slidingWindow"]!!.jsonObject["targetTokens"]!!.jsonPrimitive.intOrNull)

        val prompt = setup["systemInstruction"]!!.jsonObject["parts"]!!
            .jsonArray[0].jsonObject["text"]!!.jsonPrimitive.content
        assertTrue(prompt.contains("NEVER call `submit_scorecard` on your own"))
        assertTrue(prompt.contains("Rohit"))
        assertTrue(prompt.contains("Google Gemini"))
    }

    @Test
    fun `voice summary config disables tools and uses custom system prompt override`() {
        val config = TalkSessionConfig(
            sessionId = "coach_1",
            title = "Scorecard Summary",
            persona = "Coach",
            voiceName = "Kore",
            userGoal = "Summarize",
            helpLanguage = HelpLanguage.MARATHI,
            targetPhrases = emptyList(),
            isFreeTalk = true,
            customSystemInstructionOverride = "Speak 2 short Marathi sentences.",
            enableTools = false
        )

        val setup = LiveSetupBuilder.buildSetupJson(config)["setup"]!!.jsonObject
        assertFalse(setup.containsKey("tools"))
        val prompt = setup["systemInstruction"]!!.jsonObject["parts"]!!
            .jsonArray[0].jsonObject["text"]!!.jsonPrimitive.content
        assertEquals("Speak 2 short Marathi sentences.", prompt)
    }

    @Test
    fun `free talk factory avoids repeating consecutive opening topics`() {
        val first = FreeTalkFactory.pickNextTopic()
        val second = FreeTalkFactory.pickNextTopic()
        assertNotEquals(first, second)
        assertTrue(FreeTalkFactory.VARIETY_TOPICS.size >= 15)
    }

    @Test
    fun `gemini 3_8 live fallback profile omits thinkingConfig and speech languageCode`() {
        val config = TalkSessionConfig(
            sessionId = "s2",
            title = "Free Talk",
            persona = "Tara",
            voiceName = "Kore",
            userGoal = "Chat naturally",
            helpLanguage = HelpLanguage.HINDI,
            targetPhrases = emptyList(),
            isFreeTalk = true,
            modelPreference = LiveModelPreference.GEMINI_3_8_LIVE
        )

        val profile = LiveSetupBuilder.profilesFor(LiveModelPreference.GEMINI_3_8_LIVE).first()
        val setup = LiveSetupBuilder.buildSetupJson(config, profile = profile)["setup"]!!.jsonObject

        assertEquals("models/gemini-3.8-live", setup["model"]!!.jsonPrimitive.content)
        val genConfig = setup["generationConfig"]!!.jsonObject
        assertFalse(genConfig.containsKey("thinkingConfig"))
        assertFalse(genConfig["speechConfig"]!!.jsonObject.containsKey("languageCode"))
    }

    @Test
    fun `toolResponse places scheduling SILENT at top level of functionResponse`() {
        val raw = LiveSetupBuilder.buildToolResponseJson(
            id = "call_1",
            name = "log_mistake",
            resultMessage = "saved"
        )
        val obj = json.parseToJsonElement(raw).jsonObject
        val fnResp = obj["toolResponse"]!!.jsonObject["functionResponses"]!!.jsonArray[0].jsonObject

        assertEquals("call_1", fnResp["id"]!!.jsonPrimitive.content)
        assertEquals("log_mistake", fnResp["name"]!!.jsonPrimitive.content)
        assertEquals("SILENT", fnResp["scheduling"]!!.jsonPrimitive.content)
        assertEquals("saved", fnResp["response"]!!.jsonObject["result"]!!.jsonPrimitive.content)
    }

    @Test
    fun `audio chunk uses realtimeInput audio field instead of deprecated mediaChunks`() {
        val raw = LiveSetupBuilder.buildAudioChunkJson("AQID")
        val obj = json.parseToJsonElement(raw).jsonObject
        val realtimeInput = obj["realtimeInput"]!!.jsonObject
        val audio = realtimeInput["audio"]!!.jsonObject

        assertEquals("audio/pcm;rate=16000", audio["mimeType"]!!.jsonPrimitive.content)
        assertEquals("AQID", audio["data"]!!.jsonPrimitive.content)
    }

    @Test
    fun `end session uses clientContent turnComplete true`() {
        val raw = LiveSetupBuilder.buildEndSessionClientContentJson()
        val obj = json.parseToJsonElement(raw).jsonObject
        val clientContent = obj["clientContent"]!!.jsonObject

        assertEquals(true, clientContent["turnComplete"]!!.jsonPrimitive.booleanOrNull)
        val text = clientContent["turns"]!!.jsonArray[0].jsonObject["parts"]!!.jsonArray[0].jsonObject["text"]!!.jsonPrimitive.content
        assertEquals("END_SESSION", text)
    }
}

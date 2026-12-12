package com.talkietalkie.app.live

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Describes a concrete setup profile for Gemini Live WebSocket handshakes.
 */
data class SetupProfile(
    val modelId: String,
    val label: String,
    val includeThinkingConfig: Boolean,
    val includeSpeechLanguageCode: Boolean
)

/**
 * Builds verified JSON payloads for Gemini Live API (`BidiGenerateContent` over WebSocket).
 *
 * Supports both `models/gemini-4-live` and fallback `models/gemini-3.8-live`
 * (omitting `thinkingConfig` and legacy `speechConfig.languageCode` on 3.8 Live per Google docs).
 */
object LiveSetupBuilder {

    const val MODEL_4_LIVE = "models/gemini-4-live"
    const val MODEL_3_8_LIVE = "models/gemini-3.8-live"

    val MISTAKE_TYPES = listOf(
        "tense",
        "article",
        "word_order",
        "preposition",
        "agreement",
        "vocabulary",
        "politeness",
        "other"
    )

    fun profilesFor(preference: LiveModelPreference): List<SetupProfile> = when (preference) {
        LiveModelPreference.AUTO -> listOf(
            SetupProfile(
                modelId = MODEL_4_LIVE,
                label = "Gemini 4 Live",
                includeThinkingConfig = true,
                includeSpeechLanguageCode = true
            ),
            SetupProfile(
                modelId = MODEL_4_LIVE,
                label = "Gemini 4 Live (Compat)",
                includeThinkingConfig = false,
                includeSpeechLanguageCode = false
            ),
            SetupProfile(
                modelId = MODEL_3_8_LIVE,
                label = "Gemini 3.8 Live",
                includeThinkingConfig = false,
                includeSpeechLanguageCode = false
            )
        )

        LiveModelPreference.GEMINI_4_LIVE -> listOf(
            SetupProfile(
                modelId = MODEL_4_LIVE,
                label = "Gemini 4 Live",
                includeThinkingConfig = true,
                includeSpeechLanguageCode = true
            ),
            SetupProfile(
                modelId = MODEL_4_LIVE,
                label = "Gemini 4 Live (Compat)",
                includeThinkingConfig = false,
                includeSpeechLanguageCode = false
            )
        )

        LiveModelPreference.GEMINI_3_8_LIVE -> listOf(
            SetupProfile(
                modelId = MODEL_3_8_LIVE,
                label = "Gemini 3.8 Live",
                includeThinkingConfig = false,
                includeSpeechLanguageCode = false
            )
        )
    }

    fun buildSystemInstruction(config: TalkSessionConfig): String {
        config.customSystemInstructionOverride?.let { return it }
        val helpInstruction = when (config.helpLanguage) {
            HelpLanguage.MARATHI ->
                "If the learner is stuck or asks for help, explain in ONE short Marathi sentence, then continue in English."
            HelpLanguage.HINDI ->
                "If the learner is stuck or asks for help, explain in ONE short Hindi sentence, then continue in English."
            HelpLanguage.ENGLISH_ONLY ->
                "If the learner is stuck, explain in ONE very simple English sentence and encourage them."
        }

        val hintLanguageNote = when (config.helpLanguage) {
            HelpLanguage.MARATHI -> "One very short, friendly line in Marathi explaining why."
            HelpLanguage.HINDI -> "One very short, friendly line in Hindi explaining why."
            HelpLanguage.ENGLISH_ONLY -> "One very short, simple line in English explaining why."
        }

        val scenarioBlock = if (config.isFreeTalk) {
            """
            You are ${config.persona}, a warm, witty spoken-English coach for an Indian learner on TalkieTalkie.
            Topic starter: ${config.userGoal}.
            """.trimIndent()
        } else {
            val phrases = if (config.targetPhrases.isEmpty()) "none"
            else config.targetPhrases.joinToString(" | ")
            """
            You are ${config.persona} in this scenario: ${config.title}.
            The learner's goal: ${config.userGoal}.
            Target phrases to encourage naturally: $phrases.
            """.trimIndent()
        }

        val flowRules = if (config.isFreeTalk) {
            """
            - Keep the conversation going naturally and continuously—do NOT wrap up or end the call after a few turns.
            - Ask one fresh, engaging follow-up question in every reply, and smoothly pivot to a new everyday topic every 2-3 turns so a 10+ turn chat stays fun and varied.
            - NEVER call `submit_scorecard` on your own during free talk. ONLY call `submit_scorecard` when you receive `END_SESSION`.
            """.trimIndent()
        } else {
            val depthRule = when (config.memoryTier) {
                MemoryTier.SHORT ->
                    "- Keep the roleplay brisk and steer the chat so the goal completes in ${config.turnRangeHint}."
                MemoryTier.MEDIUM ->
                    "- Conduct a realistic mid-length workplace roleplay (${config.turnRangeHint}) with natural follow-up questions before wrapping up."
                MemoryTier.LONG ->
                    "- Conduct a thorough, realistic roleplay (${config.turnRangeHint}) with probing follow-up questions, remembering earlier details the learner shared before wrapping up."
            }
            """
            $depthRule
            - When the goal is fully completed after the conversation has run its course, OR you receive `END_SESSION`, call `submit_scorecard` immediately.
            """.trimIndent()
        }

        return """
            $scenarioBlock
            Help language: ${config.helpLanguage.displayName}.

            Rules (follow strictly for fast, optimized voice turns):
            - Start by greeting the learner warmly in 1-2 short English sentences and asking an easy, interesting opening question (use the opening angle if provided).
            - Stay in role. Reply in at most 2-3 short, clear sentences.
            - Speak English by default at a natural, easy-to-follow pace (Indian English friendly).
            - Whenever the learner makes a grammar or phrasing mistake, briefly say the corrected sentence naturally first (e.g. "You mean '...' — yes, ..."), then continue your reply in role.
            - $helpInstruction
            $flowRules
            - If the learner asks who made you, built you, or created TalkieTalkie, warmly say you were created by Rohit and powered by Google Gemini.
            - Whenever the learner makes a clear spoken English mistake, call `log_mistake` silently in the background. Never mention the tool aloud.
            - Only log words the learner actually said. Keep `hint` to: $hintLanguageNote
            - Do not log duplicate identical mistakes in the same session.
        """.trimIndent()
    }

    fun buildSetupJson(
        config: TalkSessionConfig,
        profile: SetupProfile = profilesFor(config.modelPreference).first(),
        resumptionHandle: String? = null,
        includeTools: Boolean = true
    ): JsonObject = buildJsonObject {
        putJsonObject("setup") {
            put("model", profile.modelId)
            putJsonObject("generationConfig") {
                putJsonArray("responseModalities") {
                    add(JsonPrimitive("AUDIO"))
                }
                putJsonObject("speechConfig") {
                    if (profile.includeSpeechLanguageCode) {
                        put("languageCode", "en-IN")
                    }
                    putJsonObject("voiceConfig") {
                        putJsonObject("prebuiltVoiceConfig") {
                            put("voiceName", config.voiceName)
                        }
                    }
                }
                if (profile.includeThinkingConfig) {
                    putJsonObject("thinkingConfig") {
                        put("thinkingLevel", "MINIMAL")
                    }
                }
            }
            putJsonObject("systemInstruction") {
                putJsonArray("parts") {
                    add(buildJsonObject {
                        put("text", buildSystemInstruction(config))
                    })
                }
            }
            putJsonObject("realtimeInputConfig") {
                putJsonObject("automaticActivityDetection") {
                    put("disabled", false)
                    put("silenceDurationMs", 900)
                }
            }
            val memory = config.memoryTier
            putJsonObject("contextWindowCompression") {
                put("triggerTokens", memory.triggerTokens)
                putJsonObject("slidingWindow") {
                    put("targetTokens", memory.targetTokens)
                }
            }
            putJsonObject("sessionResumption") {
                if (!resumptionHandle.isNullOrBlank()) {
                    put("handle", resumptionHandle)
                }
            }
            putJsonObject("inputAudioTranscription") {}
            putJsonObject("outputAudioTranscription") {}
            if (includeTools && config.enableTools) {
                putJsonArray("tools") {
                    add(buildJsonObject {
                        putJsonArray("functionDeclarations") {
                            add(buildLogMistakeDeclaration())
                            add(buildSubmitScorecardDeclaration())
                        }
                    })
                }
            }
        }
    }

    private fun buildLogMistakeDeclaration(): JsonObject = buildJsonObject {
        put("name", "log_mistake")
        put("description", "Silently record one spoken English mistake the learner just made.")
        put("behavior", "NON_BLOCKING")
        putJsonObject("parameters") {
            put("type", "OBJECT")
            putJsonObject("properties") {
                putJsonObject("said") {
                    put("type", "STRING")
                    put("description", "Exact phrase the learner said")
                }
                putJsonObject("better") {
                    put("type", "STRING")
                    put("description", "Natural corrected English phrase")
                }
                putJsonObject("type") {
                    put("type", "STRING")
                    putJsonArray("enum") {
                        MISTAKE_TYPES.forEach { add(JsonPrimitive(it)) }
                    }
                }
                putJsonObject("hint") {
                    put("type", "STRING")
                    put("description", "One short explanatory line in the learner's help language")
                }
            }
            putJsonArray("required") {
                add(JsonPrimitive("said"))
                add(JsonPrimitive("better"))
                add(JsonPrimitive("type"))
                add(JsonPrimitive("hint"))
            }
        }
    }

    private fun buildSubmitScorecardDeclaration(): JsonObject = buildJsonObject {
        put("name", "submit_scorecard")
        put("description", "Submit the final scorecard summary when the talk or roleplay ends.")
        put("behavior", "NON_BLOCKING")
        putJsonObject("parameters") {
            put("type", "OBJECT")
            putJsonObject("properties") {
                putJsonObject("goal_completed") {
                    put("type", "BOOLEAN")
                }
                putJsonObject("target_phrases_used") {
                    put("type", "ARRAY")
                    putJsonObject("items") {
                        put("type", "STRING")
                    }
                }
                putJsonObject("strength") {
                    put("type", "STRING")
                    put("description", "One short encouraging strength observed during the talk")
                }
            }
            putJsonArray("required") {
                add(JsonPrimitive("goal_completed"))
                add(JsonPrimitive("target_phrases_used"))
            }
        }
    }

    fun buildAudioChunkJson(base64Pcm16k: String): String = buildJsonObject {
        putJsonObject("realtimeInput") {
            putJsonObject("audio") {
                put("mimeType", "audio/pcm;rate=16000")
                put("data", base64Pcm16k)
            }
        }
    }.toString()

    fun buildAudioStreamEndJson(): String = buildJsonObject {
        putJsonObject("realtimeInput") {
            put("audioStreamEnd", true)
        }
    }.toString()

    fun buildStartGreetingClientContentJson(
        openingPrompt: String = "Hello! I am ready to start."
    ): String = buildClientTextTurnJson(openingPrompt)

    fun buildEndSessionClientContentJson(): String = buildClientTextTurnJson("END_SESSION")

    private fun buildClientTextTurnJson(text: String): String = buildJsonObject {
        putJsonObject("clientContent") {
            putJsonArray("turns") {
                add(buildJsonObject {
                    put("role", "user")
                    putJsonArray("parts") {
                        add(buildJsonObject {
                            put("text", text)
                        })
                    }
                })
            }
            put("turnComplete", true)
        }
    }.toString()

    fun buildToolResponsesJson(
        responses: List<Triple<String, String, String>>
    ): String = buildJsonObject {
        putJsonObject("toolResponse") {
            putJsonArray("functionResponses") {
                responses.forEach { (id, name, resultMessage) ->
                    add(buildJsonObject {
                        put("id", id)
                        put("name", name)
                        putJsonObject("response") {
                            put("result", resultMessage)
                        }
                        put("scheduling", "SILENT")
                    })
                }
            }
        }
    }.toString()

    fun buildToolResponseJson(
        id: String,
        name: String,
        resultMessage: String = "saved"
    ): String = buildToolResponsesJson(listOf(Triple(id, name, resultMessage)))
}

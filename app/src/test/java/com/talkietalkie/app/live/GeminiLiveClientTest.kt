package com.talkietalkie.app.live

import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

class GeminiLiveClientTest {

    @Test
    fun `parseServerFrame handles setupComplete, transcriptions, audio, toolCallBatch, and gates audio`() = runTest {
        val client = GeminiLiveClient()
        val collected = async { client.events.take(6).toList() }

        kotlinx.coroutines.yield()

        val pcmSample = byteArrayOf(1, 2, 3, 4)
        val b64 = Base64.getEncoder().encodeToString(pcmSample)

        client.parseServerFrame("""{"setupComplete":{}}""")
        client.parseServerFrame("""{"serverContent":{"inputTranscription":{"text":"I goes to market"}}}""")
        client.parseServerFrame(
            """{"serverContent":{"modelTurn":{"parts":[{"inlineData":{"mimeType":"audio/pcm;rate=24000","data":"$b64"}}]},"turnComplete":true}}"""
        )
        client.parseServerFrame(
            """{"toolCall":{"functionCalls":[{"id":"c1","name":"log_mistake","args":{"said":"I goes","better":"I went","type":"tense","hint":"Past tense"}}]}}"""
        )
        assertTrue(client.isToolCallPending)
        assertFalse(client.sendPcmAudio16k(byteArrayOf(5, 6)))

        client.parseServerFrame("""{"toolCallCancellation":{"ids":["c1"]}}""")
        assertFalse(client.isToolCallPending)

        val events = collected.await()
        assertTrue(events[0] is LiveServerEvent.SetupComplete)
        assertEquals("I goes to market", (events[1] as LiveServerEvent.InputTranscript).text)
        assertArrayEquals(pcmSample, (events[2] as LiveServerEvent.AudioChunk).pcm24kBytes)
        assertTrue(events[3] is LiveServerEvent.TurnComplete)
        val batch = events[4] as LiveServerEvent.ToolCallBatch
        assertEquals("c1", batch.calls.first().id)
        assertEquals("log_mistake", batch.calls.first().name)
        assertTrue(events[5] is LiveServerEvent.ToolCallCancelled)
    }

    @Test
    fun `falls back from gemini-4-live to gemini-3_8-live when setup closes with 1008`() = runBlocking {
        val server = MockWebServer()
        // Attempt 1 (Gemini 4 Live): close with 1008
        server.enqueue(MockResponse().withWebSocketUpgrade(object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                webSocket.close(1008, "Unsupported config")
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, reason)
            }
        }))
        // Attempt 2 (Gemini 4 Live Compat): close with 1008
        server.enqueue(MockResponse().withWebSocketUpgrade(object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                webSocket.close(1008, "Model not supported on tier")
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, reason)
            }
        }))
        // Attempt 3 (Gemini 3.8 Live): accept setupComplete & verify custom greeting
        val greetingReceived = CompletableFuture<String>()
        server.enqueue(MockResponse().withWebSocketUpgrade(object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                if (text.contains("models/gemini-3.8-live")) {
                    webSocket.send("""{"setupComplete":{}}""")
                } else if (text.contains("clientContent")) {
                    greetingReceived.complete(text)
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, reason)
            }
        }))
        server.start()

        try {
            val wsUrl = server.url("/ws").toString().replace("http://", "ws://")
            val client = GeminiLiveClient(endpointBaseUrl = wsUrl)
            val config = TalkSessionConfig(
                sessionId = "s_fallback",
                title = "Free Talk",
                persona = "Tara",
                voiceName = "Kore",
                userGoal = "Chat",
                helpLanguage = HelpLanguage.MARATHI,
                targetPhrases = emptyList(),
                isFreeTalk = true,
                modelPreference = LiveModelPreference.AUTO,
                openingPrompt = "Let's talk about street food!"
            )

            val setupEventDeferred = async {
                withTimeout(10_000) {
                    client.events.first { it is LiveServerEvent.SetupComplete } as LiveServerEvent.SetupComplete
                }
            }
            kotlinx.coroutines.yield()

            client.connect("test_key", config)
            val setupEvent = setupEventDeferred.await()
            assertEquals(LiveSetupBuilder.MODEL_3_8_LIVE, setupEvent.activeModelId)

            assertTrue(client.sendStartGreeting(config.openingPrompt))
            val sentText = greetingReceived.get(3, TimeUnit.SECONDS)
            assertTrue(sentText.contains("Let's talk about street food!"))

            client.disconnect()
        } finally {
            runCatching { server.shutdown() }
        }
    }
}

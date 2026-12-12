package com.talkietalkie.app.audio

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Handles full-duplex low-latency PCM audio for Gemini 4 Live:
 * - Mic capture: 16 kHz, 16-bit mono PCM (3200 bytes = 100 ms chunks)
 * - Speaker playback: 24 kHz, 16-bit mono PCM
 */
class AudioStreamManager {

    companion object {
        const val INPUT_SAMPLE_RATE = 16_000
        const val OUTPUT_SAMPLE_RATE = 24_000
        private const val INPUT_CHUNK_BYTES = 3200 // 100 ms at 16 kHz, 16-bit mono
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _micLevel = MutableStateFlow(0f)
    val micLevel: StateFlow<Float> = _micLevel.asStateFlow()

    private val _speakerLevel = MutableStateFlow(0f)
    val speakerLevel: StateFlow<Float> = _speakerLevel.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private var audioRecord: AudioRecord? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var audioTrack: AudioTrack? = null

    private var recordJob: Job? = null
    private var playbackJob: Job? = null
    private var playbackQueue = Channel<ByteArray>(capacity = Channel.UNLIMITED)

    @SuppressLint("MissingPermission")
    fun start(onMicPcmChunk: (ByteArray) -> Unit) {
        stop()
        _isMuted.value = false
        playbackQueue = Channel(capacity = Channel.UNLIMITED)

        startPlaybackLoop()
        startRecordingLoop(onMicPcmChunk)
    }

    fun startPlaybackOnly() {
        stop()
        playbackQueue = Channel(capacity = Channel.UNLIMITED)
        startPlaybackLoop()
    }

    @SuppressLint("MissingPermission")
    private fun startRecordingLoop(onMicPcmChunk: (ByteArray) -> Unit) {
        val minBuf = AudioRecord.getMinBufferSize(
            INPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(INPUT_CHUNK_BYTES * 2)

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            INPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf
        )

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return
        }

        val sessionId = recorder.audioSessionId
        if (AcousticEchoCanceler.isAvailable()) {
            echoCanceler = runCatching {
                AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
            }.getOrNull()
        }
        if (NoiseSuppressor.isAvailable()) {
            noiseSuppressor = runCatching {
                NoiseSuppressor.create(sessionId)?.apply { enabled = true }
            }.getOrNull()
        }

        audioRecord = recorder
        recorder.startRecording()

        recordJob = scope.launch {
            val buffer = ByteArray(INPUT_CHUNK_BYTES)
            while (isActive && recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                val read = recorder.read(buffer, 0, buffer.size)
                if (read > 0) {
                    if (_isMuted.value) {
                        _micLevel.value = 0f
                    } else {
                        val copy = buffer.copyOf(read)
                        _micLevel.value = computeNormalizedRms(copy, read)
                        onMicPcmChunk(copy)
                    }
                }
            }
            _micLevel.value = 0f
        }
    }

    private fun startPlaybackLoop() {
        val minBuf = AudioTrack.getMinBufferSize(
            OUTPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4800)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(OUTPUT_SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(minBuf * 2)
            .setSessionId(AudioManager.AUDIO_SESSION_ID_GENERATE)
            .build()

        audioTrack = track
        track.play()

        playbackJob = scope.launch {
            for (chunk in playbackQueue) {
                if (!isActive) break
                _speakerLevel.value = computeNormalizedRms(chunk, chunk.size)
                var offset = 0
                while (offset < chunk.size && isActive) {
                    val written = track.write(chunk, offset, chunk.size - offset)
                    if (written <= 0) break
                    offset += written
                }
                if (playbackQueue.isEmpty) {
                    _speakerLevel.value = 0f
                }
            }
            _speakerLevel.value = 0f
        }
    }

    fun enqueuePlayback(pcm24kBytes: ByteArray) {
        if (pcm24kBytes.isNotEmpty()) {
            playbackQueue.trySend(pcm24kBytes)
        }
    }

    fun flushPlayback() {
        while (playbackQueue.tryReceive().isSuccess) {
            // drain queued audio chunks immediately on barge-in
        }
        runCatching {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.play()
        }
        _speakerLevel.value = 0f
    }

    fun setMuted(muted: Boolean) {
        _isMuted.value = muted
        if (muted) {
            _micLevel.value = 0f
        }
    }

    fun stop() {
        recordJob?.cancel()
        recordJob = null

        playbackJob?.cancel()
        playbackJob = null
        playbackQueue.close()

        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null

        runCatching { echoCanceler?.release() }
        echoCanceler = null

        runCatching { noiseSuppressor?.release() }
        noiseSuppressor = null

        runCatching {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.stop()
            audioTrack?.release()
        }
        audioTrack = null

        _micLevel.value = 0f
        _speakerLevel.value = 0f
    }

    private fun computeNormalizedRms(pcmBytes: ByteArray, length: Int): Float {
        val sampleCount = length / 2
        if (sampleCount <= 0) return 0f
        val shortBuffer = ByteBuffer.wrap(pcmBytes, 0, sampleCount * 2)
            .order(ByteOrder.LITTLE_ENDIAN)
            .asShortBuffer()
        var sumSq = 0.0
        for (i in 0 until sampleCount) {
            val s = shortBuffer.get(i).toDouble()
            sumSq += s * s
        }
        val rms = sqrt(sumSq / sampleCount)
        return (rms / 7500.0).toFloat().coerceIn(0f, 1f)
    }
}

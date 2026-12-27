package com.example.ai

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "AudioEngine"

/**
 * Wraps raw 16-bit PCM mono audio into a valid RIFF/WAVE byte array, or returns bytes directly
 * if they already begin with a RIFF header.
 */
object PcmWavEncoder {
    fun ensureWavBytes(audioBytes: ByteArray, sampleRateHz: Int = 24_000, channels: Int = 1): ByteArray {
        if (audioBytes.size >= 4 &&
            audioBytes[0] == 'R'.code.toByte() &&
            audioBytes[1] == 'I'.code.toByte() &&
            audioBytes[2] == 'F'.code.toByte() &&
            audioBytes[3] == 'F'.code.toByte()
        ) {
            return audioBytes
        }

        val byteRate = sampleRateHz * channels * 2
        val blockAlign = channels * 2
        val totalDataLen = audioBytes.size + 36
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1.toShort()) // AudioFormat = PCM
            putShort(channels.toShort())
            putInt(sampleRateHz)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(16.toShort()) // Bits per sample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(audioBytes.size)
        }.array()

        return ByteArrayOutputStream(header.size + audioBytes.size).use { out ->
            out.write(header)
            out.write(audioBytes)
            out.toByteArray()
        }
    }
}

class StudioAudioRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var meterJob: Job? = null
    private var startedAtMs: Long = 0L

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _elapsedMs = MutableStateFlow(0L)
    val elapsedMs: StateFlow<Long> = _elapsedMs.asStateFlow()

    fun start(targetFile: File, scope: CoroutineScope): Result<Unit> {
        return runCatching {
            stopAndDiscard()
            outputFile = targetFile
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(96_000)
            mr.setAudioSamplingRate(44_100)
            mr.setOutputFile(targetFile.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            startedAtMs = System.currentTimeMillis()
            _isRecording.value = true
            _elapsedMs.value = 0L
            meterJob = scope.launch(Dispatchers.Default) {
                while (isActive && _isRecording.value) {
                    val raw = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                    val normalized = (raw.toFloat() / 22_000f).coerceIn(0f, 1f)
                    _amplitude.value = (_amplitude.value * 0.45f) + (normalized * 0.55f)
                    _elapsedMs.value = System.currentTimeMillis() - startedAtMs
                    delay(65L)
                }
            }
        }.onFailure { e ->
            Log.e(TAG, "Failed to start audio recorder", e)
            stopAndDiscard()
        }
    }

    fun stopAndKeep(): Pair<File, Long>? {
        val file = outputFile
        val duration = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
        meterJob?.cancel()
        meterJob = null
        val mr = recorder
        recorder = null
        _isRecording.value = false
        _amplitude.value = 0f
        if (mr != null) {
            runCatching { mr.stop() }
            runCatching { mr.release() }
        }
        return if (file != null && file.exists() && file.length() > 0L) {
            file to duration
        } else {
            null
        }
    }

    fun stopAndDiscard() {
        val file = outputFile
        outputFile = null
        meterJob?.cancel()
        meterJob = null
        val mr = recorder
        recorder = null
        _isRecording.value = false
        _amplitude.value = 0f
        _elapsedMs.value = 0L
        if (mr != null) {
            runCatching { mr.stop() }
            runCatching { mr.release() }
        }
        file?.takeIf { it.exists() }?.delete()
    }
}

data class PlaybackState(
    val activeKey: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
)

class StudioAudioPlayer {
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    fun togglePlay(key: String, filePath: String, scope: CoroutineScope) {
        val current = _state.value
        val mp = mediaPlayer
        if (current.activeKey == key && mp != null) {
            if (current.isPlaying) {
                mp.pause()
                progressJob?.cancel()
                _state.value = current.copy(isPlaying = false)
            } else {
                mp.start()
                _state.value = current.copy(isPlaying = true)
                startPolling(scope)
            }
            return
        }

        playFile(key, filePath, scope)
    }

    fun playFile(key: String, filePath: String, scope: CoroutineScope, onComplete: (() -> Unit)? = null) {
        stop()
        val file = File(filePath)
        if (!file.exists()) {
            Log.e(TAG, "Audio file missing: $filePath")
            return
        }
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    progressJob?.cancel()
                    _state.value = PlaybackState(
                        activeKey = key,
                        isPlaying = false,
                        positionMs = 0L,
                        durationMs = it.duration.toLong()
                    )
                    runCatching { it.seekTo(0) }
                    onComplete?.invoke()
                }
                start()
            }
            mediaPlayer = mp
            _state.value = PlaybackState(
                activeKey = key,
                isPlaying = true,
                positionMs = 0L,
                durationMs = mp.duration.toLong().coerceAtLeast(1L)
            )
            startPolling(scope)
        }.onFailure { e ->
            Log.e(TAG, "Playback failed for $filePath", e)
            stop()
        }
    }

    fun seekTo(positionMs: Long) {
        val mp = mediaPlayer ?: return
        val clamped = positionMs.coerceIn(0L, mp.duration.toLong().coerceAtLeast(0L))
        runCatching { mp.seekTo(clamped.toInt()) }
        _state.value = _state.value.copy(positionMs = clamped)
    }

    fun stop() {
        progressJob?.cancel()
        progressJob = null
        mediaPlayer?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        mediaPlayer = null
        _state.value = PlaybackState()
    }

    private fun startPolling(scope: CoroutineScope) {
        progressJob?.cancel()
        progressJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                val mp = mediaPlayer ?: break
                if (!runCatching { mp.isPlaying }.getOrDefault(false)) break
                _state.value = _state.value.copy(
                    isPlaying = true,
                    positionMs = runCatching { mp.currentPosition.toLong() }.getOrDefault(0L),
                    durationMs = runCatching { mp.duration.toLong() }.getOrDefault(1L).coerceAtLeast(1L)
                )
                delay(80L)
            }
        }
    }
}

/**
 * Offline Android TextToSpeech wrapper used when the user selects Local Studio (No-AI) mode.
 */
class LocalDeviceTts(context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                tts?.language = Locale.getDefault()
            } else {
                Log.w(TAG, "Device TextToSpeech initialization failed with status $status")
            }
        }
    }

    suspend fun synthesizeToWavFile(text: String, outputFile: File, pitch: Float = 1.0f, rate: Float = 1.0f): File {
        val engine = tts ?: error("Device speech engine unavailable.")
        if (!ready) {
            // Brief wait for lazy engine binding
            delay(450L)
            if (!ready) error("Device Text-to-Speech engine is still initializing. Please try again.")
        }
        engine.setPitch(pitch.coerceIn(0.6f, 1.5f))
        engine.setSpeechRate(rate.coerceIn(0.6f, 1.5f))

        return suspendCancellableCoroutine { cont ->
            val utteranceId = "vela_${UUID.randomUUID()}"
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) = Unit
                override fun onDone(id: String?) {
                    if (id == utteranceId && cont.isActive) {
                        cont.resume(outputFile)
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) {
                    if (id == utteranceId && cont.isActive) {
                        cont.resumeWithException(IllegalStateException("Device TTS synthesis failed."))
                    }
                }

                override fun onError(id: String?, errorCode: Int) {
                    if (id == utteranceId && cont.isActive) {
                        cont.resumeWithException(IllegalStateException("Device TTS failed (code $errorCode)."))
                    }
                }
            })
            val params = Bundle()
            val result = engine.synthesizeToFile(text, params, outputFile, utteranceId)
            if (result != TextToSpeech.SUCCESS && cont.isActive) {
                cont.resumeWithException(IllegalStateException("Could not queue device speech synthesis."))
            }
            cont.invokeOnCancellation {
                runCatching { engine.stop() }
            }
        }
    }

    fun release() {
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
        ready = false
    }
}

package com.example.util

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import android.util.Log
import java.io.File
import kotlin.math.min

data class RecordedVoiceClip(
    val durationMs: Long,
    val sizeBytes: Long,
    val base64Audio: String?,
    val waveform: String,
    val localPath: String
)

class VoiceRecorderHelper(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var startTimeMs: Long = 0L
    private val amplitudeSamples = mutableListOf<Int>()

    val isRecording: Boolean
        get() = recorder != null

    fun startRecording(): Boolean {
        return try {
            stopAndCancel()
            val outFile = File(context.cacheDir, "zashi_voice_${System.currentTimeMillis()}.m4a")
            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(24_000)
                setAudioSamplingRate(16_000)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            recorder = mediaRecorder
            currentFile = outFile
            startTimeMs = System.currentTimeMillis()
            amplitudeSamples.clear()
            true
        } catch (e: Exception) {
            Log.e("VoiceRecorder", "Failed to start audio recording", e)
            stopAndCancel()
            false
        }
    }

    fun sampleNormalizedAmplitude(): Float {
        val raw = try {
            recorder?.maxAmplitude ?: 0
        } catch (_: Exception) {
            0
        }
        val normalized = (raw.toFloat() / 20_000f).coerceIn(0.12f, 1.0f)
        amplitudeSamples.add((normalized * 100).toInt())
        if (amplitudeSamples.size > 160) {
            amplitudeSamples.removeAt(0)
        }
        return normalized
    }

    fun stopAndFinish(): RecordedVoiceClip? {
        val activeRecorder = recorder ?: return null
        val file = currentFile ?: return null
        val duration = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(600L)
        return try {
            activeRecorder.stop()
            activeRecorder.release()
            recorder = null
            currentFile = null

            val bytes = if (file.exists()) file.readBytes() else ByteArray(0)
            val encoded = if (bytes.isNotEmpty() && bytes.size <= 220_000) {
                Base64.encodeToString(bytes, Base64.NO_WRAP)
            } else {
                null
            }
            val wave = compressWaveform(amplitudeSamples)
            RecordedVoiceClip(
                durationMs = duration,
                sizeBytes = bytes.size.toLong(),
                base64Audio = encoded,
                waveform = wave,
                localPath = file.absolutePath
            )
        } catch (e: Exception) {
            Log.e("VoiceRecorder", "Failed to finalize recording", e)
            stopAndCancel()
            null
        }
    }

    fun stopAndCancel() {
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        currentFile?.delete()
        currentFile = null
        amplitudeSamples.clear()
    }

    private fun compressWaveform(samples: List<Int>): String {
        val targetBars = 24
        if (samples.isEmpty()) {
            return List(targetBars) { idx -> 25 + ((idx * 17) % 55) }.joinToString(",")
        }
        val bars = (0 until targetBars).map { i ->
            val start = (i * samples.size) / targetBars
            val end = min(samples.size, ((i + 1) * samples.size) / targetBars).coerceAtLeast(start + 1)
            val slice = samples.subList(start.coerceAtMost(samples.lastIndex), end.coerceAtMost(samples.size))
            val avg = slice.average().toInt()
            avg.coerceIn(18, 100)
        }
        return bars.joinToString(",")
    }
}

class VoicePlaybackManager(private val context: Context) {
    private var mediaPlayer: MediaPlayer? = null
    private var activeMessageId: String? = null

    fun playBase64(
        messageId: String,
        base64Audio: String,
        onComplete: () -> Unit,
        onError: () -> Unit
    ) {
        stop()
        try {
            val bytes = Base64.decode(base64Audio, Base64.DEFAULT)
            val tempFile = File(context.cacheDir, "zashi_play_${messageId.hashCode()}.m4a")
            tempFile.writeBytes(bytes)
            val player = MediaPlayer().apply {
                setDataSource(tempFile.absolutePath)
                setOnCompletionListener {
                    stop()
                    onComplete()
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    onError()
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = player
            activeMessageId = messageId
        } catch (e: Exception) {
            Log.e("VoicePlayback", "Failed to play voice message", e)
            stop()
            onError()
        }
    }

    fun getCurrentPlayingId(): String? = activeMessageId

    fun progressFraction(): Float {
        val player = mediaPlayer ?: return 0f
        return try {
            val duration = player.duration.coerceAtLeast(1)
            (player.currentPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
        } catch (_: Exception) {
            0f
        }
    }

    fun stop() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        activeMessageId = null
    }
}

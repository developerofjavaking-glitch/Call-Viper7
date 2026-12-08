package com.example.media

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import java.io.File

/**
 * Handles real on-device voice note recording (.m4a AAC) and playback
 * stored privately inside app internal storage.
 */
class VoiceNoteManager(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var currentRecordingFile: File? = null
    private var recordingStartMs: Long = 0L

    private var player: MediaPlayer? = null
    private var playingPath: String? = null

    fun startRecording(): Boolean {
        stopRecording(discard = true)
        return try {
            val dir = File(context.filesDir, "voice_notes").apply { mkdirs() }
            val file = File(dir, "vn_${System.currentTimeMillis()}.m4a")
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
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            currentRecordingFile = file
            recordingStartMs = System.currentTimeMillis()
            true
        } catch (_: Exception) {
            currentRecordingFile?.delete()
            currentRecordingFile = null
            recorder = null
            false
        }
    }

    fun stopRecording(discard: Boolean = false): Pair<String, Int>? {
        val mr = recorder ?: return null
        val file = currentRecordingFile
        val elapsedSec = ((System.currentTimeMillis() - recordingStartMs) / 1000L).toInt().coerceAtLeast(1)
        recorder = null
        currentRecordingFile = null
        return try {
            mr.stop()
            mr.release()
            if (discard || file == null || !file.exists()) {
                file?.delete()
                null
            } else {
                file.absolutePath to elapsedSec
            }
        } catch (_: Exception) {
            try {
                mr.release()
            } catch (_: Exception) {
            }
            file?.delete()
            null
        }
    }

    fun togglePlayback(filePath: String, onStateChanged: (String?) -> Unit) {
        if (playingPath == filePath && player?.isPlaying == true) {
            stopPlayback()
            onStateChanged(null)
            return
        }
        stopPlayback()
        val file = File(filePath)
        if (!file.exists()) {
            onStateChanged(null)
            return
        }
        try {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    stopPlayback()
                    onStateChanged(null)
                }
                start()
            }
            player = mp
            playingPath = filePath
            onStateChanged(filePath)
        } catch (_: Exception) {
            stopPlayback()
            onStateChanged(null)
        }
    }

    fun stopPlayback() {
        try {
            player?.stop()
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        playingPath = null
    }

    fun release() {
        stopRecording(discard = true)
        stopPlayback()
    }
}

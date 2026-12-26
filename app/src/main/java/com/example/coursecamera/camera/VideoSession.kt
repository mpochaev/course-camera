package com.example.coursecamera.camera

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.video.ExperimentalPersistentRecording
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import com.example.coursecamera.storage.MediaRepository

class VideoSession(
    private val context: Context,
    private val capture: VideoCapture<Recorder>,
    private val repository: MediaRepository,
    private val onEvent: (VideoRecordEvent) -> Unit,
    private val onError: (Exception) -> Unit
) {
    private var recording: Recording? = null
    private var finalizing = false
    private var closed = false

    val isActive: Boolean get() = recording != null

    @OptIn(ExperimentalPersistentRecording::class)
    fun start(withAudio: Boolean) {
        if (closed || recording != null || finalizing) return
        try {
            var pending = capture.output
                .prepareRecording(context, repository.videoOutputOptions())
                .asPersistentRecording()
            if (withAudio) {
                val granted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) throw SecurityException("Нет разрешения на запись звука")
                pending = pending.withAudioEnabled()
            }
            recording = pending.start(ContextCompat.getMainExecutor(context), ::handleEvent)
            Log.d(CAMERA_TAG, "Старт записи, звук: $withAudio")
        } catch (error: Exception) {
            Log.e(CAMERA_TAG, "Не удалось начать запись", error)
            onError(error)
        }
    }

    private fun handleEvent(event: VideoRecordEvent) {
        when (event) {
            is VideoRecordEvent.Start -> Log.d(CAMERA_TAG, "Запись началась")
            is VideoRecordEvent.Finalize -> {
                recording?.close()
                recording = null
                finalizing = false
                if (event.hasError()) {
                    Log.e(CAMERA_TAG, "Запись завершена с ошибкой ${event.error}", event.cause)
                } else {
                    Log.d(CAMERA_TAG, "Видео сохранено: ${event.outputResults.outputUri}")
                }
            }
        }
        onEvent(event)
    }

    fun stop() {
        val active = recording ?: return
        if (finalizing) return
        finalizing = true
        active.stop()
        Log.d(CAMERA_TAG, "Остановка записи")
    }

    fun close() {
        closed = true
        recording?.close()
    }
}

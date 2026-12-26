package com.example.coursecamera

import android.net.Uri
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.video.AudioStats
import androidx.camera.video.VideoRecordEvent
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.example.coursecamera.camera.CAMERA_TAG
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class CameraStatus {
    PREPARING,
    READY,
    TAKING_PHOTO,
    RECORDING,
    SAVING,
    ERROR
}

data class CameraUiState(
    val status: CameraStatus = CameraStatus.PREPARING,
    val lens: Int = CameraSelector.LENS_FACING_BACK,
    val canSwitch: Boolean = false,
    val switching: Boolean = false,
    val zoom: Float = 1f,
    val maxZoom: Float = 1f,
    val error: String? = null,
    val seconds: Long = 0,
    val withAudio: Boolean = false,
    val audioSilenced: Boolean = false,
    val lastResult: String? = null
)

class CameraViewModel(private val savedState: SavedStateHandle) : ViewModel() {
    private val _uiState = MutableStateFlow(
        CameraUiState(lens = savedState[LENS_KEY] ?: CameraSelector.LENS_FACING_BACK)
    )
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    // сюда вернёмся, если новая камера не откроется
    private var lensBeforeSwitch = _uiState.value.lens
    private var stoppedAutomatically = false

    fun onCamerasFound(hasBack: Boolean, hasFront: Boolean) {
        _uiState.update { state ->
            val lens = when {
                state.lens == CameraSelector.LENS_FACING_BACK && !hasBack && hasFront -> CameraSelector.LENS_FACING_FRONT
                state.lens == CameraSelector.LENS_FACING_FRONT && !hasFront && hasBack -> CameraSelector.LENS_FACING_BACK
                else -> state.lens
            }
            if (!hasBack && !hasFront) state.copy(status = CameraStatus.ERROR, error = "Камера не найдена")
            else state.copy(lens = lens, canSwitch = hasBack && hasFront)
        }
        savedState[LENS_KEY] = _uiState.value.lens
    }

    fun onCameraOpened() {
        _uiState.update { state ->
            val status = if (state.status == CameraStatus.PREPARING || state.status == CameraStatus.ERROR)
                CameraStatus.READY else state.status
            state.copy(status = status, switching = false, error = null)
        }
    }

    fun onCameraError(text: String, critical: Boolean): String? {
        val state = _uiState.value
        return when {
            critical && state.switching -> {
                Log.e(CAMERA_TAG, "Переключение не удалось, возвращаем камеру $lensBeforeSwitch")
                _uiState.update { it.copy(lens = lensBeforeSwitch, switching = false) }
                savedState[LENS_KEY] = lensBeforeSwitch
                "Не удалось переключить камеру: $text"
            }
            critical && (state.status == CameraStatus.PREPARING || state.status == CameraStatus.READY) -> {
                _uiState.update { it.copy(status = CameraStatus.ERROR, error = text) }
                null
            }
            else -> {
                _uiState.update { it.copy(error = text) }
                null
            }
        }
    }

    fun onZoom(ratio: Float, max: Float) = _uiState.update { it.copy(zoom = ratio, maxZoom = max) }

    fun onSwitchClick() {
        val state = _uiState.value
        val allowed = state.status == CameraStatus.READY || state.status == CameraStatus.RECORDING ||
            state.status == CameraStatus.ERROR
        if (!state.canSwitch || state.switching || !allowed) return

        lensBeforeSwitch = state.lens
        val newLens = if (state.lens == CameraSelector.LENS_FACING_BACK) CameraSelector.LENS_FACING_FRONT
        else CameraSelector.LENS_FACING_BACK
        Log.d(CAMERA_TAG, "Переключение камеры, идёт запись: ${state.status == CameraStatus.RECORDING}")
        _uiState.update { it.copy(lens = newLens, switching = true, error = null) }
        savedState[LENS_KEY] = newLens
    }

    fun onPhotoStart(): Boolean {
        val state = _uiState.value
        if (state.status != CameraStatus.READY || state.switching) return false
        _uiState.update { it.copy(status = CameraStatus.TAKING_PHOTO) }
        return true
    }

    fun onPhotoResult(result: Result<Uri?>): String {
        _uiState.update {
            it.copy(status = if (it.status == CameraStatus.TAKING_PHOTO) CameraStatus.READY else it.status)
        }
        val error = result.exceptionOrNull() as? ImageCaptureException
        return when {
            result.isSuccess -> "Фото сохранено"
            error?.imageCaptureError == ImageCapture.ERROR_FILE_IO ->
                "Не удалось записать фото. Возможно, нет места на устройстве"
            error?.imageCaptureError == ImageCapture.ERROR_CAMERA_CLOSED ->
                "Камера закрылась во время съёмки, фото не сохранено"
            else -> "Не удалось сделать фото"
        }
    }

    fun onRecordStart(withAudio: Boolean): Boolean {
        val state = _uiState.value
        if (state.status != CameraStatus.READY || state.switching) return false
        stoppedAutomatically = false
        _uiState.update {
            it.copy(status = CameraStatus.RECORDING, seconds = 0, withAudio = withAudio,
                audioSilenced = false, lastResult = null)
        }
        return true
    }

    fun onRecordError(error: Exception): String {
        val text = "Не удалось начать запись: ${error.message}"
        _uiState.update { it.copy(status = CameraStatus.READY, lastResult = text) }
        return text
    }

    fun onStopClick() = _uiState.update { it.copy(status = CameraStatus.SAVING) }

    fun onStopAutomatically() {
        stoppedAutomatically = true
        _uiState.update { it.copy(status = CameraStatus.SAVING) }
    }

    fun onVideoEvent(event: VideoRecordEvent): String? {
        when (event) {
            is VideoRecordEvent.Status -> {
                val stats = event.recordingStats
                _uiState.update {
                    it.copy(
                        seconds = stats.recordedDurationNanos / 1_000_000_000,
                        audioSilenced = stats.audioStats.audioState == AudioStats.AUDIO_STATE_SOURCE_SILENCED
                    )
                }
            }
            is VideoRecordEvent.Finalize -> {
                val text = finalizeText(event)
                _uiState.update { it.copy(status = CameraStatus.READY, seconds = 0, lastResult = text) }
                return text
            }
        }
        return null
    }

    private fun finalizeText(event: VideoRecordEvent.Finalize): String {
        val reason = if (stoppedAutomatically) " (запись остановлена: экран закрыт или приложение свёрнуто)" else ""
        stoppedAutomatically = false
        return when (event.error) {
            VideoRecordEvent.Finalize.ERROR_NONE -> "Видео сохранено$reason"
            VideoRecordEvent.Finalize.ERROR_SOURCE_INACTIVE -> "Видео сохранено, но камера отключилась во время записи"
            VideoRecordEvent.Finalize.ERROR_INSUFFICIENT_STORAGE -> "Закончилось место, записанная часть сохранена"
            VideoRecordEvent.Finalize.ERROR_NO_VALID_DATA -> "Видео не сохранено: запись слишком короткая"
            else -> "Не удалось сохранить видео (ошибка ${event.error})"
        }
    }

    private companion object {
        const val LENS_KEY = "lens"
    }
}

package com.example.coursecamera

import android.Manifest
import android.content.pm.ActivityInfo
import android.view.Surface
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.VideoCapture
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.coursecamera.camera.CameraPreview
import com.example.coursecamera.camera.VideoSession
import com.example.coursecamera.camera.lensName
import com.example.coursecamera.storage.MediaRepository

@Composable
fun VideoScreen(
    repository: MediaRepository,
    onPhoto: (lens: Int) -> Unit,
    onGallery: () -> Unit,
    model: CameraViewModel = viewModel()
) {
    ScreenLifecycleLog("VideoScreen")
    val state by model.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val appContext = context.applicationContext
    val view = LocalView.current
    val activity = LocalActivity.current

    val videoCapture = remember {
        val recorder = Recorder.Builder()
            .setQualitySelector(
                QualitySelector.fromOrderedList(
                    listOf(Quality.HD, Quality.SD),
                    FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
                )
            )
            .build()
        VideoCapture.withOutput(recorder)
    }

    val session = remember {
        VideoSession(
            context = appContext,
            capture = videoCapture,
            repository = repository,
            onEvent = { event ->
                model.onVideoEvent(event)?.let { text ->
                    Toast.makeText(appContext, text, Toast.LENGTH_LONG).show()
                }
            },
            onError = { error ->
                Toast.makeText(appContext, model.onRecordError(error), Toast.LENGTH_LONG).show()
            }
        )
    }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (session.isActive) {
            model.onStopAutomatically()
            session.stop()
        }
    }
    DisposableEffect(session) {
        onDispose { session.close() }
    }

    val busy = state.status == CameraStatus.RECORDING || state.status == CameraStatus.SAVING
    DisposableEffect(busy) {
        activity?.requestedOrientation =
            if (busy) ActivityInfo.SCREEN_ORIENTATION_LOCKED else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        onDispose { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }

    val mic = rememberPermission(
        permission = Manifest.permission.RECORD_AUDIO,
        title = "Доступ к микрофону",
        rationale = "Микрофон нужен, чтобы записывать видео со звуком. " +
            "Без него видео запишется без звука."
    )

    CameraPermissionGate(onGallery = onGallery) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            CameraPreview(
                lens = state.lens,
                useCase = videoCapture,
                onCamerasFound = model::onCamerasFound,
                onOpened = model::onCameraOpened,
                onError = { text, critical ->
                    model.onCameraError(text, critical)?.let {
                        Toast.makeText(appContext, it, Toast.LENGTH_LONG).show()
                    }
                },
                onZoom = model::onZoom,
                modifier = Modifier.fillMaxSize()
            )

            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                StatusLine(
                    text = videoStatusText(state),
                    zoom = state.zoom,
                    maxZoom = state.maxZoom,
                    textColor = if (state.status == CameraStatus.RECORDING) RecordRed else Color.White,
                    extra = when {
                        state.status != CameraStatus.ERROR && state.error != null -> state.error
                        state.status == CameraStatus.READY -> state.lastResult
                        else -> null
                    }
                )
                SoundLine(
                    state = state,
                    micGranted = mic.granted,
                    micBlocked = mic.blocked,
                    onAllow = mic.request,
                    onSettings = { openAppSettings(context) }
                )
                Spacer(Modifier.weight(1f))
                CameraBottomPanel(
                    isVideoMode = true,
                    onPhotoMode = { onPhoto(state.lens) },
                    onVideoMode = {},
                    onGallery = onGallery,
                    canSwitch = state.canSwitch && !state.switching &&
                        (state.status == CameraStatus.READY || state.status == CameraStatus.RECORDING ||
                            state.status == CameraStatus.ERROR),
                    onSwitch = model::onSwitchClick
                ) {
                    ShutterButton(
                        isVideo = true,
                        recording = state.status == CameraStatus.RECORDING,
                        enabled = !state.switching &&
                            (state.status == CameraStatus.READY || state.status == CameraStatus.RECORDING),
                        onClick = {
                            if (state.status == CameraStatus.RECORDING) {
                                model.onStopClick()
                                session.stop()
                            } else if (model.onRecordStart(withAudio = mic.granted)) {
                                videoCapture.targetRotation = view.display?.rotation ?: Surface.ROTATION_0
                                session.start(withAudio = mic.granted)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SoundLine(
    state: CameraUiState,
    micGranted: Boolean,
    micBlocked: Boolean,
    onAllow: () -> Unit,
    onSettings: () -> Unit
) {
    val recording = state.status == CameraStatus.RECORDING
    val text = when {
        recording && !state.withAudio -> "Запись без звука"
        recording && state.audioSilenced -> "Микрофон выключен в системе, записывается тишина"
        recording -> "Звук записывается"
        micGranted -> "Звук: включён"
        else -> "Без звука: нет доступа к микрофону"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, color = Color.White, modifier = Modifier.weight(1f).padding(vertical = 10.dp))
        if (!micGranted && !recording) {
            val colors = ButtonDefaults.textButtonColors(contentColor = Color.White)
            if (micBlocked) TextButton(onClick = onSettings, colors = colors) { Text("Настройки") }
            else TextButton(onClick = onAllow, colors = colors) { Text("Разрешить") }
        }
    }
}

private fun videoStatusText(state: CameraUiState): String = when {
    state.switching && state.status == CameraStatus.RECORDING ->
        "● Запись ${formatSeconds(state.seconds)} · переключение камеры…"
    state.switching -> "Переключение камеры…"
    state.status == CameraStatus.PREPARING -> "Подготовка камеры…"
    state.status == CameraStatus.RECORDING ->
        "● Запись ${formatSeconds(state.seconds)} · ${lensName(state.lens)} камера"
    state.status == CameraStatus.SAVING -> "Сохранение видео…"
    state.status == CameraStatus.ERROR -> state.error ?: "Камера недоступна"
    else -> "Готово к записи · ${lensName(state.lens)} камера"
}

package com.example.coursecamera

import android.view.Surface
import android.widget.Toast
import androidx.camera.core.ImageCapture
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.coursecamera.camera.CameraPreview
import com.example.coursecamera.camera.capturePhoto
import com.example.coursecamera.camera.lensName
import com.example.coursecamera.storage.MediaRepository
import kotlinx.coroutines.launch

@Composable
fun PhotoScreen(
    repository: MediaRepository,
    onVideo: (lens: Int) -> Unit,
    onGallery: () -> Unit,
    model: CameraViewModel = viewModel()
) {
    ScreenLifecycleLog("PhotoScreen")
    val state by model.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }
    val flash = remember { Animatable(0f) }

    CameraPermissionGate(onGallery = onGallery) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            CameraPreview(
                lens = state.lens,
                useCase = imageCapture,
                onCamerasFound = model::onCamerasFound,
                onOpened = model::onCameraOpened,
                onError = { text, critical ->
                    model.onCameraError(text, critical)?.let {
                        Toast.makeText(context.applicationContext, it, Toast.LENGTH_LONG).show()
                    }
                },
                onZoom = model::onZoom,
                modifier = Modifier.fillMaxSize()
            )
            Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = flash.value)))

            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                StatusLine(
                    text = photoStatusText(state),
                    zoom = state.zoom,
                    maxZoom = state.maxZoom,
                    extra = if (state.status != CameraStatus.ERROR) state.error else null
                )
                Spacer(Modifier.weight(1f))
                CameraBottomPanel(
                    isVideoMode = false,
                    onPhotoMode = {},
                    onVideoMode = { onVideo(state.lens) },
                    onGallery = onGallery,
                    canSwitch = state.canSwitch && !state.switching &&
                        (state.status == CameraStatus.READY || state.status == CameraStatus.ERROR),
                    onSwitch = model::onSwitchClick
                ) {
                    ShutterButton(
                        isVideo = false,
                        recording = false,
                        enabled = state.status == CameraStatus.READY && !state.switching,
                        onClick = {
                            if (model.onPhotoStart()) {
                                scope.launch {
                                    flash.snapTo(0.8f)
                                    flash.animateTo(0f, tween(durationMillis = 300))
                                }
                                imageCapture.targetRotation = view.display?.rotation ?: Surface.ROTATION_0
                                capturePhoto(context, imageCapture, repository.photoOutputOptions()) { result ->
                                    val text = model.onPhotoResult(result)
                                    Toast.makeText(context.applicationContext, text, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

private fun photoStatusText(state: CameraUiState): String = when {
    state.switching -> "Переключение камеры…"
    state.status == CameraStatus.PREPARING -> "Подготовка камеры…"
    state.status == CameraStatus.TAKING_PHOTO -> "Съёмка…"
    state.status == CameraStatus.ERROR -> state.error ?: "Камера недоступна"
    else -> "Фото · ${lensName(state.lens)} камера"
}

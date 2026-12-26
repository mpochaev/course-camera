package com.example.coursecamera.camera

import android.util.Log
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.UseCase
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.viewfinder.compose.MutableCoordinateTransformer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

const val CAMERA_TAG = "CAMERA"

@Composable
fun CameraPreview(
    lens: Int,
    useCase: UseCase,
    onCamerasFound: (hasBack: Boolean, hasFront: Boolean) -> Unit,
    onOpened: () -> Unit,
    onError: (text: String, critical: Boolean) -> Unit,
    onZoom: (ratio: Float, max: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current

    val provider by produceState<ProcessCameraProvider?>(null) {
        value = try {
            ProcessCameraProvider.awaitInstance(context.applicationContext)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.e(CAMERA_TAG, "Не удалось получить ProcessCameraProvider", error)
            onError("Не удалось запустить камеру", true)
            null
        }
    }

    val preview = remember { Preview.Builder().build() }
    var surfaceRequest by remember { mutableStateOf<SurfaceRequest?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }

    DisposableEffect(provider, owner, lens, useCase) {
        val cameraProvider = provider
        if (cameraProvider != null) {
            val hasBack = hasCamera(cameraProvider, CameraSelector.DEFAULT_BACK_CAMERA)
            val hasFront = hasCamera(cameraProvider, CameraSelector.DEFAULT_FRONT_CAMERA)
            onCamerasFound(hasBack, hasFront)

            val selector = selectorFor(lens)
            if (hasCamera(cameraProvider, selector)) {
                preview.setSurfaceProvider { request -> surfaceRequest = request }
                try {
                    camera = cameraProvider.bindToLifecycle(owner, selector, preview, useCase)
                    Log.d(CAMERA_TAG, "Привязана камера: ${lensName(lens)}")
                } catch (error: Exception) {
                    Log.e(CAMERA_TAG, "Ошибка привязки камеры: ${lensName(lens)}", error)
                    onError("Не удалось подключить камеру: ${lensName(lens)}", true)
                }
            }
        }
        onDispose {
            cameraProvider?.unbind(preview, useCase)
            preview.setSurfaceProvider(null)
            camera = null
            surfaceRequest = null
        }
    }

    val cameraState = camera?.cameraInfo?.cameraState?.observeAsState()?.value
    LaunchedEffect(cameraState) {
        val state = cameraState ?: return@LaunchedEffect
        val error = state.error
        when {
            error != null -> {
                val critical = error.type == CameraState.ErrorType.CRITICAL
                Log.e(CAMERA_TAG, "Ошибка камеры: код ${error.code}, критичная: $critical")
                onError(cameraErrorText(error.code), critical)
            }
            state.type == CameraState.Type.OPEN -> {
                Log.d(CAMERA_TAG, "Камера открыта: ${lensName(lens)}")
                onOpened()
            }
        }
    }

    val zoomState = camera?.cameraInfo?.zoomState?.observeAsState()?.value
    LaunchedEffect(zoomState) {
        zoomState?.let { onZoom(it.zoomRatio, it.maxZoomRatio) }
    }

    val transformer = remember { MutableCoordinateTransformer() }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var focusHint by remember { mutableStateOf<String?>(null) }

    Box(modifier.background(Color.Black)) {
        surfaceRequest?.let { request ->
            CameraXViewfinder(
                surfaceRequest = request,
                coordinateTransformer = transformer,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(camera, request) {
                        detectTapGestures { tap ->
                            val cam = camera ?: return@detectTapGestures
                            val point = with(transformer) { tap.transform() }
                            val width = request.resolution.width.toFloat()
                            val height = request.resolution.height.toFloat()
                            if (point.x !in 0f..width || point.y !in 0f..height) return@detectTapGestures

                            val factory = SurfaceOrientedMeteringPointFactory(width, height)
                            val action = FocusMeteringAction.Builder(factory.createPoint(point.x, point.y)).build()
                            if (cam.cameraInfo.isFocusMeteringSupported(action)) {
                                cam.cameraControl.startFocusAndMetering(action)
                                focusPoint = tap
                                Log.d(CAMERA_TAG, "Фокус по касанию: $point")
                            } else {
                                focusHint = "Эта камера не поддерживает фокусировку по касанию"
                            }
                        }
                    }
                    .pointerInput(camera) {
                        detectTransformGestures { _, _, zoomChange, _ ->
                            val cam = camera ?: return@detectTransformGestures
                            val zoom = cam.cameraInfo.zoomState.value ?: return@detectTransformGestures
                            val ratio = (zoom.zoomRatio * zoomChange)
                                .coerceIn(zoom.minZoomRatio, zoom.maxZoomRatio)
                            cam.cameraControl.setZoomRatio(ratio)
                        }
                    }
            )
        }

        focusPoint?.let { point ->
            val radius = with(LocalDensity.current) { 32.dp.toPx() }
            Box(
                Modifier
                    .offset { IntOffset((point.x - radius).toInt(), (point.y - radius).toInt()) }
                    .size(64.dp)
                    .border(2.dp, Color.White, CircleShape)
            )
            LaunchedEffect(point) {
                delay(1000)
                focusPoint = null
            }
        }

        focusHint?.let { text ->
            Text(
                text, color = Color.White,
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
            LaunchedEffect(text) {
                delay(2000)
                focusHint = null
            }
        }
    }
}

fun selectorFor(lens: Int): CameraSelector =
    if (lens == CameraSelector.LENS_FACING_FRONT) CameraSelector.DEFAULT_FRONT_CAMERA
    else CameraSelector.DEFAULT_BACK_CAMERA

fun lensName(lens: Int): String =
    if (lens == CameraSelector.LENS_FACING_FRONT) "фронтальная" else "основная"

private fun hasCamera(provider: ProcessCameraProvider, selector: CameraSelector): Boolean =
    try {
        provider.hasCamera(selector)
    } catch (error: Exception) {
        false
    }

private fun cameraErrorText(code: Int): String = when (code) {
    CameraState.ERROR_CAMERA_IN_USE,
    CameraState.ERROR_MAX_CAMERAS_IN_USE -> "Камера занята другим приложением"
    CameraState.ERROR_CAMERA_DISABLED -> "Камера отключена на устройстве"
    CameraState.ERROR_DO_NOT_DISTURB_MODE_ENABLED -> "Камера недоступна в режиме «Не беспокоить»"
    else -> "Ошибка камеры (код $code)"
}

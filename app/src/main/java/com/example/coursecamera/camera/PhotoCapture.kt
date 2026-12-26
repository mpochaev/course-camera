package com.example.coursecamera.camera

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.core.content.ContextCompat

fun capturePhoto(
    context: Context,
    capture: ImageCapture,
    options: ImageCapture.OutputFileOptions,
    onResult: (Result<Uri?>) -> Unit
) {
    capture.takePicture(
        options,
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                Log.d(CAMERA_TAG, "Фото сохранено: ${output.savedUri}")
                onResult(Result.success(output.savedUri))
            }

            override fun onError(error: ImageCaptureException) {
                Log.e(CAMERA_TAG, "Ошибка съёмки, код ${error.imageCaptureError}", error)
                onResult(Result.failure(error))
            }
        }
    )
}

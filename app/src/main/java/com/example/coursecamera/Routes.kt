package com.example.coursecamera

import androidx.camera.core.CameraSelector
import kotlinx.serialization.Serializable

sealed class Routes {
    @Serializable
    data class Photo(val lens: Int = CameraSelector.LENS_FACING_BACK)

    @Serializable
    data class Video(val lens: Int = CameraSelector.LENS_FACING_BACK)

    @Serializable
    object Gallery

    @Serializable
    data class Viewer(val uri: String)
}

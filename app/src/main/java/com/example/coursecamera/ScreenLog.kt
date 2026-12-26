package com.example.coursecamera

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

const val LIFECYCLE_TAG = "CAMERA_LIFECYCLE"

@Composable
fun ScreenLifecycleLog(screen: String) {
    val owner = LocalLifecycleOwner.current

    DisposableEffect(owner) {
        Log.d(LIFECYCLE_TAG, "$screen: ENTER_COMPOSITION")
        val observer = LifecycleEventObserver { _, event ->
            Log.d(LIFECYCLE_TAG, "$screen: ${event.name}")
        }
        owner.lifecycle.addObserver(observer)

        onDispose {
            owner.lifecycle.removeObserver(observer)
            Log.d(LIFECYCLE_TAG, "$screen: LEAVE_COMPOSITION")
        }
    }
}

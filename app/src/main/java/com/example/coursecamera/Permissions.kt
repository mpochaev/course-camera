package com.example.coursecamera

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

const val PERMISSION_TAG = "CAMERA_PERMISSION"

class PermissionState(
    val granted: Boolean,
    val denied: Boolean,
    val blocked: Boolean,
    val request: () -> Unit
)

@Composable
fun rememberPermission(permission: String, title: String, rationale: String): PermissionState {
    val activity = LocalActivity.current
    val context = LocalContext.current
    var granted by remember { mutableStateOf(isGranted(context, permission)) }
    var denied by rememberSaveable { mutableStateOf(false) }
    var blocked by rememberSaveable { mutableStateOf(false) }
    var showRationale by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        Log.d(PERMISSION_TAG, "$permission: ${if (ok) "выдано" else "отказ"}")
        granted = ok
        denied = !ok
        blocked = !ok && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        granted = isGranted(context, permission)
    }

    if (showRationale) {
        AlertDialog(
            onDismissRequest = { showRationale = false },
            title = { Text(title) },
            text = { Text(rationale) },
            confirmButton = {
                TextButton(onClick = {
                    showRationale = false
                    launcher.launch(permission)
                }) { Text("Продолжить") }
            },
            dismissButton = {
                TextButton(onClick = { showRationale = false }) { Text("Не сейчас") }
            }
        )
    }

    return PermissionState(granted, denied, blocked) {
        when {
            isGranted(context, permission) -> granted = true
            activity != null && ActivityCompat.shouldShowRequestPermissionRationale(activity, permission) ->
                showRationale = true
            else -> launcher.launch(permission)
        }
    }
}

fun isGranted(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

fun openAppSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null)
    )
    context.startActivity(intent)
}

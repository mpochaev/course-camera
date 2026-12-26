package com.example.coursecamera

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

@Composable
fun CameraPermissionGate(onGallery: () -> Unit, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val hasCamera = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    val camera = rememberPermission(
        permission = Manifest.permission.CAMERA,
        title = "Доступ к камере",
        rationale = "Камера нужна, чтобы делать фото и записывать видео. " +
            "Без неё съёмка недоступна, но галерея будет работать."
    )

    when {
        !hasCamera -> NoCameraAccess(
            text = "На этом устройстве нет камеры. Можно посмотреть уже снятые файлы.",
            denied = false, blocked = false, onRequest = null, onSettings = {}, onGallery = onGallery
        )
        camera.granted -> {
            SystemBarIcons(darkBackground = true)
            content()
        }
        else -> NoCameraAccess(
            text = "Чтобы снимать фото и видео, приложению нужен доступ к камере. " +
                "Уже снятые файлы можно смотреть и без него.",
            denied = camera.denied,
            blocked = camera.blocked,
            onRequest = camera.request,
            onSettings = { openAppSettings(context) },
            onGallery = onGallery
        )
    }
}

@Composable
fun NoCameraAccess(
    text: String,
    denied: Boolean,
    blocked: Boolean,
    onRequest: (() -> Unit)?,
    onSettings: () -> Unit,
    onGallery: () -> Unit
) {
    SystemBarIcons()
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Камера недоступна", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(12.dp))
            Text(text, textAlign = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            if (onRequest != null && !blocked) {
                if (denied) {
                    Text("Доступ не выдан.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                }
                Button(onClick = onRequest, modifier = Modifier.fillMaxWidth()) {
                    Text("Разрешить доступ к камере")
                }
            }
            if (blocked) {
                Text(
                    "Система больше не показывает запрос. " +
                        "Включите разрешение «Камера» в настройках приложения.",
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = onSettings, modifier = Modifier.fillMaxWidth()) {
                    Text("Открыть настройки")
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onGallery, modifier = Modifier.fillMaxWidth()) {
                Text("Открыть галерею")
            }
        }
    }
}

@Composable
fun StatusLine(
    text: String,
    zoom: Float,
    maxZoom: Float,
    textColor: Color = Color.White,
    extra: String? = null
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(8.dp)
            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text, color = textColor, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("%.1fx (до %.1fx)".format(zoom, maxZoom), color = Color.White)
        }
        if (extra != null) {
            Text(extra, color = Color.White, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun CameraBottomPanel(
    isVideoMode: Boolean,
    onPhotoMode: () -> Unit,
    onVideoMode: () -> Unit,
    onGallery: () -> Unit,
    canSwitch: Boolean,
    onSwitch: () -> Unit,
    shutter: @Composable () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.6f))
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row {
            ModeTab("Фото", selected = !isVideoMode, onClick = onPhotoMode)
            ModeTab("Видео", selected = isVideoMode, onClick = onVideoMode)
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onGallery,
                colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                modifier = Modifier.width(120.dp)
            ) { Text("Галерея") }

            shutter()

            TextButton(
                onClick = onSwitch,
                enabled = canSwitch,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = Color.White,
                    disabledContentColor = Color.Gray
                ),
                modifier = Modifier.width(120.dp)
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Камера")
            }
        }
    }
}

@Composable
private fun ModeTab(text: String, selected: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        colors = ButtonDefaults.textButtonColors(
            contentColor = if (selected) CameraAccent else Color.LightGray
        )
    ) {
        Text(text, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
fun ShutterButton(
    isVideo: Boolean,
    recording: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val label = when {
        !isVideo -> "Сделать фото"
        recording -> "Остановить запись"
        else -> "Начать запись"
    }
    Box(
        Modifier
            .size(76.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .border(4.dp, Color.White, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        when {
            !isVideo -> Box(Modifier.size(60.dp).background(Color.White, CircleShape))
            recording -> Box(Modifier.size(30.dp).background(RecordRed, RoundedCornerShape(6.dp)))
            else -> Box(Modifier.size(60.dp).background(RecordRed, CircleShape))
        }
    }
}

fun formatSeconds(seconds: Long): String = "%02d:%02d".format(seconds / 60, seconds % 60)

@Preview(name = "Нет доступа к камере")
@Composable
private fun NoCameraAccessPreview() {
    CourseCameraTheme {
        NoCameraAccess(
            text = "Чтобы снимать фото и видео, приложению нужен доступ к камере.",
            denied = true, blocked = true, onRequest = {}, onSettings = {}, onGallery = {}
        )
    }
}

@Preview(name = "Панель видео во время записи", widthDp = 400)
@Composable
private fun BottomPanelPreview() {
    CourseCameraTheme {
        CameraBottomPanel(
            isVideoMode = true, onPhotoMode = {}, onVideoMode = {}, onGallery = {},
            canSwitch = true, onSwitch = {}
        ) {
            ShutterButton(isVideo = true, recording = true, enabled = true, onClick = {})
        }
    }
}

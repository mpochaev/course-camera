package com.example.coursecamera

import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.example.coursecamera.storage.MEDIA_TAG
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScreen(model: GalleryViewModel, uri: String, onBack: () -> Unit) {
    ScreenLifecycleLog("ViewerScreen")
    SystemBarIcons()
    val state by model.uiState.collectAsStateWithLifecycle()
    val file = (state as? GalleryState.Ready)?.files?.find { it.uri.toString() == uri }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var askDelete by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(file?.let { (if (it.isVideo) "Видео · " else "Фото · ") + formatDate(it.date) } ?: "Просмотр")
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    if (file != null) {
                        IconButton(onClick = { askDelete = true }, enabled = !deleting) {
                            Icon(Icons.Filled.Delete, contentDescription = "Удалить")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding()
        ) {
            when {
                deleting || state is GalleryState.Loading ->
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
                file == null -> FileMissing(onBack, Modifier.align(Alignment.Center))
                file.isVideo -> VideoPlayer(file.uri)
                else -> PhotoView(file.uri)
            }
        }
    }

    if (askDelete && file != null) {
        AlertDialog(
            onDismissRequest = { askDelete = false },
            title = { Text(if (file.isVideo) "Удалить видео?" else "Удалить фото?") },
            text = { Text("Файл будет удалён с устройства. Отменить это действие нельзя.") },
            confirmButton = {
                TextButton(onClick = {
                    askDelete = false
                    deleting = true
                    scope.launch {
                        val ok = model.delete(file)
                        deleting = false
                        Toast.makeText(
                            context.applicationContext,
                            if (ok) "Файл удалён" else "Не удалось удалить файл",
                            Toast.LENGTH_SHORT
                        ).show()
                        if (ok) onBack()
                    }
                }) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { askDelete = false }) { Text("Отмена") }
            }
        )
    }
}

@Composable
private fun FileMissing(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "Файл не найден. Возможно, он был удалён вне приложения.",
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onBack) { Text("Вернуться в галерею") }
    }
}

@Composable
private fun PhotoView(uri: Uri) {
    var failed by remember(uri) { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        AsyncImage(
            model = uri,
            contentDescription = "Фото",
            contentScale = ContentScale.Fit,
            onError = { failed = true },
            modifier = Modifier.fillMaxSize()
        )
        if (failed) {
            Text("Не удалось открыть фото", modifier = Modifier.align(Alignment.Center))
        }
    }
}

@Composable
private fun VideoPlayer(uri: Uri) {
    val context = LocalContext.current
    var position by rememberSaveable { mutableLongStateOf(0L) }
    var playing by rememberSaveable { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            seekTo(position)
            playWhenReady = playing
            prepare()
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(e: PlaybackException) {
                Log.e(MEDIA_TAG, "Ошибка воспроизведения $uri", e)
                error = "Не удалось воспроизвести видео. Возможно, файл удалён или повреждён."
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
            Log.d(MEDIA_TAG, "Плеер освобождён")
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        position = player.currentPosition
        playing = player.playWhenReady
        player.pause()
    }

    val text = error
    if (text != null) {
        Box(Modifier.fillMaxSize()) {
            Text(text, textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center).padding(24.dp))
        }
    } else {
        AndroidView(
            factory = { PlayerView(it).apply { this.player = player } },
            onRelease = { it.player = null },
            modifier = Modifier.fillMaxSize().background(Color.Black)
        )
    }
}

package com.example.coursecamera

import android.content.res.Configuration
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.example.coursecamera.storage.MediaFile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GalleryScreen(
    model: GalleryViewModel,
    onOpen: (MediaFile) -> Unit,
    onPhoto: () -> Unit,
    onVideo: () -> Unit,
    onBack: () -> Unit
) {
    ScreenLifecycleLog("GalleryScreen")
    SystemBarIcons()
    val state by model.uiState.collectAsStateWithLifecycle()
    GalleryContent(state, onOpen, onPhoto, onVideo, onBack)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryContent(
    state: GalleryState,
    onOpen: (MediaFile) -> Unit,
    onPhoto: () -> Unit,
    onVideo: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Галерея") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(onClick = onPhoto, modifier = Modifier.weight(1f)) { Text("Снять фото") }
                    Button(onClick = onVideo, modifier = Modifier.weight(1f)) { Text("Снять видео") }
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                GalleryState.Loading ->
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
                is GalleryState.Error ->
                    Text(state.text, Modifier.align(Alignment.Center).padding(24.dp), textAlign = TextAlign.Center)
                is GalleryState.Ready ->
                    if (state.files.isEmpty()) EmptyGallery(Modifier.align(Alignment.Center))
                    else MediaGrid(state.files, onOpen)
            }
        }
    }
}

@Composable
private fun EmptyGallery(modifier: Modifier = Modifier) {
    Column(modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Здесь пока пусто", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            "Фото и видео, снятые в приложении, появятся здесь. " +
                "Нажмите «Снять фото» или «Снять видео».",
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun MediaGrid(files: List<MediaFile>, onOpen: (MediaFile) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 110.dp),
        contentPadding = PaddingValues(8.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                "Файлов: ${files.size}. Нажмите на файл, чтобы открыть или удалить его.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(4.dp)
            )
        }
        items(files, key = { it.id }) { file ->
            MediaTile(file, onClick = { onOpen(file) })
        }
    }
}

@Composable
private fun MediaTile(file: MediaFile, onClick: () -> Unit) {
    var failed by remember(file.uri) { mutableStateOf(false) }

    Column(
        Modifier
            .padding(4.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(Color.DarkGray)
        ) {
            AsyncImage(
                model = file.uri,
                contentDescription = if (file.isVideo) "Превью видео" else "Превью фото",
                contentScale = ContentScale.Crop,
                onError = { failed = true },
                modifier = Modifier.fillMaxSize()
            )
            if (failed) {
                Text("Файл недоступен", color = Color.White, modifier = Modifier.align(Alignment.Center))
            }
            if (file.isVideo) {
                Text(
                    "▶ ${formatDuration(file.durationMs)}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
        Text(if (file.isVideo) "Видео" else "Фото", style = MaterialTheme.typography.labelLarge)
        Text(formatDate(file.date), style = MaterialTheme.typography.bodySmall)
    }
}

fun formatDate(millis: Long): String =
    SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.forLanguageTag("ru")).format(Date(millis))

fun formatDuration(millis: Long): String = formatSeconds(millis / 1000)

@Preview(name = "Пустая галерея")
@Composable
private fun EmptyGalleryPreview() {
    CourseCameraTheme {
        GalleryContent(GalleryState.Ready(emptyList()), {}, {}, {}, {})
    }
}

@Preview(name = "Галерея с файлами")
@Preview(name = "Галерея с файлами, тёмная тема", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun GalleryPreview() {
    val files = listOf(
        MediaFile(2, Uri.EMPTY, isVideo = true, date = 1_765_380_000_000, durationMs = 42_000),
        MediaFile(1, Uri.EMPTY, isVideo = false, date = 1_765_370_000_000, durationMs = 0)
    )
    CourseCameraTheme {
        GalleryContent(GalleryState.Ready(files), {}, {}, {}, {})
    }
}

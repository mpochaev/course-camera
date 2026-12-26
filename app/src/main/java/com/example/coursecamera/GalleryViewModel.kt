package com.example.coursecamera

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.coursecamera.storage.MEDIA_TAG
import com.example.coursecamera.storage.MediaFile
import com.example.coursecamera.storage.MediaRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface GalleryState {
    data object Loading : GalleryState
    data class Ready(val files: List<MediaFile>) : GalleryState
    data class Error(val text: String) : GalleryState
}

class GalleryViewModel(private val repository: MediaRepository) : ViewModel() {
    val uiState: StateFlow<GalleryState> = repository.observeMedia()
        .map<List<MediaFile>, GalleryState> { files -> GalleryState.Ready(files) }
        .catch { error ->
            Log.e(MEDIA_TAG, "Ошибка чтения медиатеки", error)
            emit(GalleryState.Error("Не удалось прочитать список файлов"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GalleryState.Loading)

    suspend fun delete(file: MediaFile): Boolean = repository.delete(file.uri)
}

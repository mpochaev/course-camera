package com.example.coursecamera.storage

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.camera.core.ImageCapture
import androidx.camera.video.MediaStoreOutputOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

const val MEDIA_TAG = "CAMERA_MEDIA"

private const val FOLDER = "CourseCamera"

data class MediaFile(
    val id: Long,
    val uri: Uri,
    val isVideo: Boolean,
    val date: Long,
    val durationMs: Long
)

class MediaRepository(context: Context) {
    private val resolver = context.applicationContext.contentResolver

    fun photoOutputOptions(): ImageCapture.OutputFileOptions {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "photo_${System.currentTimeMillis()}.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$FOLDER")
        }
        return ImageCapture.OutputFileOptions.Builder(
            resolver, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values
        ).build()
    }

    fun videoOutputOptions(): MediaStoreOutputOptions {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "video_${System.currentTimeMillis()}.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/$FOLDER")
        }
        return MediaStoreOutputOptions.Builder(resolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
            .setContentValues(values)
            .build()
    }

    suspend fun loadMedia(): List<MediaFile> = withContext(Dispatchers.IO) {
        val photos = query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, isVideo = false)
        val videos = query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, isVideo = true)
        val all = (photos + videos).sortedWith(
            compareByDescending<MediaFile> { it.date }.thenByDescending { it.id }
        )
        Log.d(MEDIA_TAG, "В медиатеке: фото ${photos.size}, видео ${videos.size}")
        all
    }

    private fun query(collection: Uri, isVideo: Boolean): List<MediaFile> {
        val result = mutableListOf<MediaFile>()
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.DURATION
        )
        val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
        val args = arrayOf("%$FOLDER%")

        resolver.query(collection, projection, selection, args, null)?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DURATION)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                result += MediaFile(
                    id = id,
                    uri = ContentUris.withAppendedId(collection, id),
                    isVideo = isVideo,
                    // DATE_ADDED хранится в секундах
                    date = cursor.getLong(dateColumn) * 1000,
                    durationMs = cursor.getLong(durationColumn)
                )
            }
        }
        return result
    }

    fun observeMedia(): Flow<List<MediaFile>> = callbackFlow {
        val observer = object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        resolver.registerContentObserver(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, observer)
        resolver.registerContentObserver(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, observer)
        trySend(Unit)
        awaitClose { resolver.unregisterContentObserver(observer) }
    }
        .conflate()
        .map { loadMedia() }

    suspend fun delete(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val rows = resolver.delete(uri, null, null)
            Log.d(MEDIA_TAG, "Удаление $uri: строк $rows")
            rows > 0
        } catch (error: SecurityException) {
            Log.e(MEDIA_TAG, "Нет прав на удаление $uri", error)
            false
        }
    }
}

package com.rivocamera.app.gallery

import android.app.PendingIntent
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.rivocamera.app.R
import com.rivocamera.app.data.MediaDateGroup
import com.rivocamera.app.data.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MediaRepository(private val context: Context) {

    suspend fun loadMediaGrouped(): List<MediaDateGroup> = withContext(Dispatchers.IO) {
        val allItems = mutableListOf<MediaItem>()

        // Query Images
        queryCollection(
            uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            isVideo = false,
            outList = allItems
        )
        // Query Videos
        queryCollection(
            uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            isVideo = true,
            outList = allItems
        )

        val sorted = allItems.sortedByDescending { it.dateAddedSec }
        groupItemsByDate(sorted)
    }

    suspend fun getLatestMediaItem(): MediaItem? = withContext(Dispatchers.IO) {
        val list = mutableListOf<MediaItem>()
        queryCollection(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, isVideo = false, outList = list, limit = 5)
        queryCollection(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, isVideo = true, outList = list, limit = 5)
        list.maxByOrNull { it.dateAddedSec }
    }

    private fun queryCollection(
        uri: Uri,
        isVideo: Boolean,
        outList: MutableList<MediaItem>,
        limit: Int = 200
    ) {
        val projection = mutableListOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.WIDTH,
            MediaStore.MediaColumns.HEIGHT
        )
        if (isVideo) {
            projection.add(MediaStore.Video.VideoColumns.DURATION)
        }

        val sortOrder = "${MediaStore.MediaColumns.DATE_ADDED} DESC"
        runCatching {
            context.contentResolver.query(uri, projection.toTypedArray(), null, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val widthCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.WIDTH)
                val heightCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.HEIGHT)
                val durCol = if (isVideo) cursor.getColumnIndex(MediaStore.Video.VideoColumns.DURATION) else -1

                var count = 0
                while (cursor.moveToNext() && count < limit) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(uri, id)
                    val duration = if (durCol >= 0) cursor.getLong(durCol) else 0L
                    outList.add(
                        MediaItem(
                            id = id,
                            uri = contentUri,
                            displayName = cursor.getString(nameCol) ?: "RIVO_MEDIA",
                            dateAddedSec = cursor.getLong(dateCol),
                            mimeType = cursor.getString(mimeCol) ?: if (isVideo) "video/mp4" else "image/jpeg",
                            isVideo = isVideo,
                            durationMs = duration,
                            sizeBytes = cursor.getLong(sizeCol),
                            width = cursor.getInt(widthCol),
                            height = cursor.getInt(heightCol)
                        )
                    )
                    count++
                }
            }
        }
    }

    private fun groupItemsByDate(items: List<MediaItem>): List<MediaDateGroup> {
        if (items.isEmpty()) return emptyList()
        val todayLabel = context.getString(R.string.gallery_today)
        val yesterdayLabel = context.getString(R.string.gallery_yesterday)
        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

        val calToday = Calendar.getInstance()
        val calYesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val calItem = Calendar.getInstance()

        val grouped = LinkedHashMap<String, MutableList<MediaItem>>()
        for (item in items) {
            calItem.timeInMillis = item.dateAddedSec * 1000L
            val label = when {
                isSameDay(calItem, calToday) -> todayLabel
                isSameDay(calItem, calYesterday) -> yesterdayLabel
                else -> dateFormat.format(Date(item.dateAddedSec * 1000L))
            }
            grouped.getOrPut(label) { mutableListOf() }.add(item)
        }
        return grouped.map { MediaDateGroup(it.key, it.value) }
    }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }

    fun buildDeletePendingIntent(uris: List<Uri>): PendingIntent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            MediaStore.createDeleteRequest(context.contentResolver, uris)
        } else {
            null
        }
    }

    suspend fun deleteLegacy(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching { context.contentResolver.delete(uri, null, null) > 0 }.getOrDefault(false)
    }

    fun shareMedia(item: MediaItem) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = item.mimeType
            putExtra(Intent.EXTRA_STREAM, item.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, context.getString(R.string.gallery_share)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}

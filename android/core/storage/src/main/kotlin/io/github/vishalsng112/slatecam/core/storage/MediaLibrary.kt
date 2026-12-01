package io.github.vishalsng112.slatecam.core.storage

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.MediaStore
import android.util.Size
import io.github.vishalsng112.slatecam.core.common.ClipNaming
import java.io.File
import java.io.FileOutputStream

data class StoredClip(
    val id: String,
    val volume: String,
    val name: String,
    val uri: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val dateAddedMs: Long,
)

data class StorageInfo(val freeBytes: Long, val totalBytes: Long)

data class StorageDestination(
    val id: String,
    val label: String,
    val freeBytes: Long,
    val totalBytes: Long,
    val removable: Boolean,
)


class MediaLibrary(private val context: Context) {

    private val resolver get() = context.contentResolver
    private val storageManager =
        context.getSystemService(Context.STORAGE_SERVICE) as StorageManager

    fun volumeNames(): List<String> = runCatching {
        MediaStore.getExternalVolumeNames(context).toList()
    }.getOrDefault(emptyList())
        .ifEmpty { listOf(MediaStore.VOLUME_EXTERNAL_PRIMARY) }
        .distinct()

    fun destinations(): List<StorageDestination> {
        val volumes = runCatching { storageManager.storageVolumes }.getOrDefault(emptyList())
        return volumeNames().map { name ->
            val volume = volumes.firstOrNull { it.mediaStoreVolumeName == name }
            val path = runCatching { volume?.directory?.path }.getOrNull()
            val stat = runCatching { StatFs(path ?: Environment.getExternalStorageDirectory().path) }
                .getOrNull()
            StorageDestination(
                id = name,
                label = volume?.getDescription(context) ?: if (
                    name == MediaStore.VOLUME_EXTERNAL_PRIMARY
                ) {
                    "Internal"
                } else {
                    name
                },
                freeBytes = stat?.availableBytes ?: 0L,
                totalBytes = stat?.totalBytes ?: 0L,
                removable = volume?.isRemovable == true,
            )
        }
    }

    private fun collectionFor(volume: String): Uri =
        MediaStore.Video.Media.getContentUri(volume)

    private fun parseId(id: String): Pair<String, Long>? {
        val separator = id.lastIndexOf(':')
        if (separator <= 0) return null
        val volume = id.substring(0, separator)
        val numericId = id.substring(separator + 1).toLongOrNull() ?: return null
        return volume to numericId
    }

    fun list(limit: Int = 500): List<StoredClip> {
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.DATE_ADDED,
        )
        val selection =
            "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ? AND " +
                "${MediaStore.Video.Media.IS_PENDING} = 0"
        val args = arrayOf("%${Environment.DIRECTORY_MOVIES}/SlateCam%")
        val clips = mutableListOf<StoredClip>()

        for (volume in volumeNames()) {
            val collection = collectionFor(volume)
            runCatching {
                resolver.query(
                    collection,
                    projection,
                    selection,
                    args,
                    "${MediaStore.Video.Media.DATE_ADDED} DESC",
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                    val nameCol =
                        cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                    val durationCol =
                        cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                    val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                    val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                    val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        clips += StoredClip(
                            id = "$volume:$id",
                            volume = volume,
                            name = cursor.getString(nameCol) ?: "SlateCam clip",
                            uri = ContentUris.withAppendedId(collection, id).toString(),
                            durationMs = cursor.getLong(durationCol).coerceAtLeast(0L),
                            sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L),
                            width = cursor.getInt(widthCol).coerceAtLeast(0),
                            height = cursor.getInt(heightCol).coerceAtLeast(0),
                            dateAddedMs = cursor.getLong(dateCol).coerceAtLeast(0L) * 1_000L,
                        )
                    }
                }
            }
        }
        return clips.sortedByDescending { it.dateAddedMs }.take(limit)
    }

    fun frameRate(id: String): Double {
        val (volume, numericId) = parseId(id) ?: return 0.0
        val uri = ContentUris.withAppendedId(collectionFor(volume), numericId)
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val capture = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
                ?.toDoubleOrNull()
            if (capture != null && capture > 0.0) return capture
            val frames = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)
                ?.toLongOrNull()
            val duration = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
            if (frames != null && frames > 0 && duration != null && duration > 0) {
                frames * 1000.0 / duration
            } else {
                0.0
            }
        } catch (_: Throwable) {
            0.0
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun thumbnail(id: String): String? {
        val (volume, numericId) = parseId(id) ?: return null
        val dir = File(context.cacheDir, THUMB_DIR).apply { mkdirs() }
        val file = File(dir, "${id.replace(':', '_')}.jpg")
        if (file.length() > 0L) return file.absolutePath
        val uri = ContentUris.withAppendedId(collectionFor(volume), numericId)
        return runCatching {
            val bitmap: Bitmap = resolver.loadThumbnail(uri, Size(480, 270), null)
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
            bitmap.recycle()
            file.absolutePath
        }.getOrNull()
    }

    fun delete(id: String): Boolean {
        val (volume, numericId) = parseId(id) ?: return false
        val name = displayName(volume, numericId)
        val uri = ContentUris.withAppendedId(collectionFor(volume), numericId)
        val deleted = runCatching { resolver.delete(uri, null, null) > 0 }
            .getOrDefault(false)
        if (!deleted) return false
        name?.let { clipName ->
            val base = clipName.substringBeforeLast('.')
            File(File(context.filesDir, GYRO_DIR), "$base.gyro.json").delete()
        }
        File(File(context.cacheDir, THUMB_DIR), "${id.replace(':', '_')}.jpg").delete()
        return true
    }

    fun rename(id: String, name: String): String? {
        val (volume, numericId) = parseId(id) ?: return null
        val sanitized = ClipNaming.sanitize(name) ?: return null
        val oldName = displayName(volume, numericId) ?: return null
        if (oldName == sanitized) return sanitized
        val uri = ContentUris.withAppendedId(collectionFor(volume), numericId)
        val updated = runCatching {
            resolver.update(
                uri,
                ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, sanitized)
                },
                null,
                null,
            )
        }.getOrDefault(0)
        if (updated <= 0) return null
        val oldBase = oldName.substringBeforeLast('.')
        val newBase = sanitized.substringBeforeLast('.')
        if (oldBase != newBase) {
            val directory = File(context.filesDir, GYRO_DIR)
            val oldSidecar = File(directory, "$oldBase.gyro.json")
            if (oldSidecar.isFile) {
                runCatching {
                    oldSidecar.renameTo(File(directory, "$newBase.gyro.json"))
                }
            }
        }
        return sanitized
    }

    fun share(id: String): Boolean {
        val (volume, numericId) = parseId(id) ?: return false
        val uri = ContentUris.withAppendedId(collectionFor(volume), numericId)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return runCatching {
            context.startActivity(
                Intent.createChooser(send, "Share clip")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            true
        }.getOrDefault(false)
    }

    fun storage(volume: String? = null): StorageInfo = runCatching {
        val id = volume ?: MediaStore.VOLUME_EXTERNAL_PRIMARY
        val volumeInfo = runCatching { storageManager.storageVolumes }
            .getOrDefault(emptyList())
            .firstOrNull { it.mediaStoreVolumeName == id }
        val path = runCatching { volumeInfo?.directory?.path }.getOrNull()
            ?: Environment.getExternalStorageDirectory().path
        val stat = StatFs(path)
        StorageInfo(stat.availableBytes, stat.totalBytes)
    }.getOrElse { StorageInfo(0L, 0L) }

    private fun displayName(volume: String, numericId: Long): String? = runCatching {
        resolver.query(
            ContentUris.withAppendedId(collectionFor(volume), numericId),
            arrayOf(MediaStore.Video.Media.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

    private companion object {
        const val THUMB_DIR = "clip-thumbnails"
        const val GYRO_DIR = "gyro"
    }
}

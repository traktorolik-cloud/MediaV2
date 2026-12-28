package ua.retro.mediaa200.data

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class Track(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val trackNo: Int,
)

data class Album(val id: Long, val title: String, val artist: String, val tracks: List<Track>)

data class Artist(val name: String, val tracks: List<Track>, val albums: List<Album>)

/** [dateMs] — час зйомки (або додавання), мс. */
data class PhotoItem(val id: Long, val uri: Uri, val bucket: String, val dateMs: Long)

data class VideoItem(val id: Long, val uri: Uri, val title: String, val durationMs: Long)

class Library(
    val tracks: List<Track>,
    val photos: List<PhotoItem>,
    val videos: List<VideoItem>,
    val audioAllowed: Boolean,
    val imagesAllowed: Boolean,
    val videoAllowed: Boolean,
) {
    private val byId: Map<String, Track> = tracks.associateBy { it.id.toString() }

    val albums: List<Album> = tracks
        .groupBy { it.albumId }
        .map { (id, list) ->
            val artists = list.map { it.artist }.distinct()
            Album(
                id = id,
                title = list.first().album,
                artist = if (artists.size == 1) artists[0] else "Різні виконавці",
                tracks = list.sortedWith(compareBy<Track>({ it.trackNo }, { it.title.lowercase() })),
            )
        }
        .sortedBy { it.title.lowercase() }

    val artists: List<Artist> = tracks
        .groupBy { it.artist }
        .map { (name, list) ->
            val albumIds = list.map { it.albumId }.toSet()
            Artist(name, list.sortedBy { it.title.lowercase() }, albums.filter { it.id in albumIds })
        }
        .sortedBy { it.name.lowercase() }

    val photoBuckets: List<Pair<String, List<PhotoItem>>> = photos
        .groupBy { it.bucket }
        .toList()
        .sortedBy { it.first.lowercase() }

    fun track(mediaId: String?): Track? = mediaId?.let { byId[it] }

    /** Фото з папки камери (або всі, якщо такої немає). */
    val cameraPhotos: List<PhotoItem> = photos
        .filter { p -> CAMERA_NAMES.any { p.bucket.contains(it, ignoreCase = true) } }
        .ifEmpty { photos }

    private companion object {
        val CAMERA_NAMES = listOf("camera", "камера", "dcim")
    }
}

/** Місяць фото: «Березень 2008» і список фото в ньому (новіші — першими). */
data class PhotoMonth(val label: String, val photos: List<PhotoItem>)

private val MONTHS_UA = listOf(
    "Січень", "Лютий", "Березень", "Квітень", "Травень", "Червень",
    "Липень", "Серпень", "Вересень", "Жовтень", "Листопад", "Грудень",
)

fun monthGroups(photos: List<PhotoItem>): List<PhotoMonth> {
    val cal = java.util.Calendar.getInstance()
    return photos
        .groupBy { p ->
            cal.timeInMillis = p.dateMs
            cal.get(java.util.Calendar.YEAR) * 12 + cal.get(java.util.Calendar.MONTH)
        }
        .toList()
        .sortedByDescending { it.first }
        .map { (key, list) -> PhotoMonth("${MONTHS_UA[key % 12]} ${key / 12}", list) }
}

/** «1 файл», «3 файли», «7 файлів». */
fun filesLabel(n: Int): String {
    val m100 = n % 100
    val m10 = n % 10
    val word = when {
        m100 in 11..14 -> "файлів"
        m10 == 1 -> "файл"
        m10 in 2..4 -> "файли"
        else -> "файлів"
    }
    return "$n $word"
}

object MediaRepository {

    suspend fun load(context: Context): Library = withContext(Dispatchers.IO) {
        val cr = context.contentResolver
        val audioOk = granted(context, Manifest.permission.READ_MEDIA_AUDIO)
        val imagesOk = granted(context, Manifest.permission.READ_MEDIA_IMAGES)
        val videoOk = granted(context, Manifest.permission.READ_MEDIA_VIDEO)
        Library(
            tracks = if (audioOk) safe { loadTracks(cr) } else emptyList(),
            photos = if (imagesOk) safe { loadPhotos(cr) } else emptyList(),
            videos = if (videoOk) safe { loadVideos(cr) } else emptyList(),
            audioAllowed = audioOk,
            imagesAllowed = imagesOk,
            videoAllowed = videoOk,
        )
    }

    private fun granted(context: Context, permission33: String): Boolean {
        val permission = if (Build.VERSION.SDK_INT >= 33) permission33 else Manifest.permission.READ_EXTERNAL_STORAGE
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    private inline fun <T> safe(block: () -> List<T>): List<T> =
        try {
            block()
        } catch (e: Exception) {
            emptyList()
        }

    private fun loadTracks(cr: ContentResolver): List<Track> {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.TRACK,
        )
        val out = ArrayList<Track>()
        cr.query(
            collection,
            projection,
            "${MediaStore.Audio.Media.IS_MUSIC} != 0",
            null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC",
        )?.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val iTitle = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val iArtist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val iAlbum = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val iAlbumId = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val iDuration = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val iTrack = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            while (c.moveToNext()) {
                val id = c.getLong(iId)
                out += Track(
                    id = id,
                    uri = ContentUris.withAppendedId(collection, id),
                    title = clean(c.getString(iTitle), "Без назви"),
                    artist = clean(c.getString(iArtist), "Невідомий виконавець"),
                    album = clean(c.getString(iAlbum), "Невідомий альбом"),
                    albumId = c.getLong(iAlbumId),
                    durationMs = c.getLong(iDuration),
                    trackNo = c.getInt(iTrack) % 1000,
                )
            }
        }
        return out
    }

    private fun loadPhotos(cr: ContentResolver): List<PhotoItem> {
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.DATE_ADDED,
        )
        val out = ArrayList<PhotoItem>()
        cr.query(collection, projection, null, null, "${MediaStore.Images.Media.DATE_ADDED} DESC")?.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val iBucket = c.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            val iTaken = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
            val iAdded = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            while (c.moveToNext()) {
                val id = c.getLong(iId)
                val taken = c.getLong(iTaken)
                val date = if (taken > 0) taken else c.getLong(iAdded) * 1000L
                out += PhotoItem(id, ContentUris.withAppendedId(collection, id), clean(c.getString(iBucket), "Інше"), date)
            }
        }
        return out.sortedByDescending { it.dateMs }
    }

    private fun loadVideos(cr: ContentResolver): List<VideoItem> {
        val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DURATION,
        )
        val out = ArrayList<VideoItem>()
        cr.query(collection, projection, null, null, "${MediaStore.Video.Media.DATE_ADDED} DESC")?.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val iTitle = c.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
            val iDuration = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            while (c.moveToNext()) {
                val id = c.getLong(iId)
                out += VideoItem(id, ContentUris.withAppendedId(collection, id), clean(c.getString(iTitle), "Відео"), c.getLong(iDuration))
            }
        }
        return out
    }

    private fun clean(value: String?, fallback: String): String =
        if (value.isNullOrBlank() || value == MediaStore.UNKNOWN_STRING) fallback else value
}

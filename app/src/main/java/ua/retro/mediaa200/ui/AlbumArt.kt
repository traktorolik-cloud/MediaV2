package ua.retro.mediaa200.ui

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ua.retro.mediaa200.data.Track
import java.util.Collections

private object ArtCache {
    val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    val failed: MutableSet<String> = Collections.synchronizedSet(HashSet())
}

private val ALBUM_ART: Uri = Uri.parse("content://media/external/audio/albumart")

/** Обкладинка альбому для треку (асинхронно, з кешем). */
@Composable
fun rememberAlbumArt(track: Track?, sizePx: Int): ImageBitmap? {
    val context = LocalContext.current
    val key = track?.let { "${it.albumId}:$sizePx" }
    val art by produceState(initialValue = key?.let { ArtCache.cache.get(it)?.asImageBitmap() }, key) {
        if (track == null || key == null) {
            value = null
            return@produceState
        }
        val bitmap = withContext(Dispatchers.IO) { loadAlbumArt(context, track, sizePx) }
        value = bitmap?.asImageBitmap()
    }
    return art
}

fun loadAlbumArt(context: Context, track: Track, sizePx: Int): Bitmap? {
    val key = "${track.albumId}:$sizePx"
    ArtCache.cache.get(key)?.let { return it }
    if (key in ArtCache.failed) return null
    val bitmap = tryLoad(context, track, sizePx)
    if (bitmap != null) ArtCache.cache.put(key, bitmap) else ArtCache.failed.add(key)
    return bitmap
}

private fun tryLoad(context: Context, track: Track, sizePx: Int): Bitmap? {
    val cr = context.contentResolver
    if (Build.VERSION.SDK_INT >= 29) {
        try {
            return cr.loadThumbnail(track.uri, Size(sizePx, sizePx), null)
        } catch (_: Exception) {
        }
    }
    try {
        cr.openInputStream(ContentUris.withAppendedId(ALBUM_ART, track.albumId))?.use { stream ->
            BitmapFactory.decodeStream(stream)?.let { return scaleDown(it, sizePx) }
        }
    } catch (_: Exception) {
    }
    try {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, track.uri)
            val bytes = retriever.embeddedPicture
            if (bytes != null) {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { return scaleDown(it, sizePx) }
            }
        } finally {
            retriever.release()
        }
    } catch (_: Exception) {
    }
    return null
}

private fun scaleDown(bitmap: Bitmap, max: Int): Bitmap {
    val largest = maxOf(bitmap.width, bitmap.height)
    if (largest <= max) return bitmap
    val ratio = max.toFloat() / largest
    return Bitmap.createScaledBitmap(
        bitmap,
        (bitmap.width * ratio).toInt().coerceAtLeast(1),
        (bitmap.height * ratio).toInt().coerceAtLeast(1),
        true,
    )
}

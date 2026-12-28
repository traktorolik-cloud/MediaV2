package ua.retro.mediaa200.playback

import android.app.PendingIntent
import android.content.Intent
import android.content.SharedPreferences
import android.media.AudioManager
import android.media.audiofx.Equalizer
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import ua.retro.mediaa200.MainActivity
import ua.retro.mediaa200.data.EqPresets
import ua.retro.mediaa200.data.Prefs

/**
 * Фоновий сервіс відтворення: ExoPlayer + MediaSession.
 * Дає сповіщення з керуванням, роботу з кнопками гарнітури, екраном блокування,
 * а також застосовує пресет еквалайзера до аудіосесії плеєра.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null
    private var equalizer: Equalizer? = null
    private lateinit var prefs: SharedPreferences

    // Тримаємо сильне посилання, інакше SharedPreferences може зібрати слухача GC.
    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == Prefs.KEY_EQ) applyEqualizer()
    }

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs.get(this)
        prefs.registerOnSharedPreferenceChangeListener(prefListener)

        val attributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(attributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true) // пауза, коли висмикнули навушники
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        val audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        val audioSessionId = audioManager.generateAudioSessionId()
        player.audioSessionId = audioSessionId

        equalizer = try {
            Equalizer(0, audioSessionId).apply { enabled = true }
        } catch (e: Exception) {
            null // на деяких пристроях ефекти недоступні
        }
        applyEqualizer()

        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        session = MediaSession.Builder(this, player)
            .setSessionActivity(openApp)
            .setCallback(object : MediaSession.Callback {
                // Контролер передає URI через RequestMetadata — відновлюємо його тут.
                override fun onAddMediaItems(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    mediaItems: MutableList<MediaItem>,
                ): ListenableFuture<MutableList<MediaItem>> {
                    val resolved = mediaItems.map { item ->
                        val uri = item.requestMetadata.mediaUri
                        if (item.localConfiguration == null && uri != null) {
                            item.buildUpon().setUri(uri).build()
                        } else {
                            item
                        }
                    }.toMutableList()
                    return Futures.immediateFuture(resolved)
                }
            })
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        try {
            equalizer?.release()
        } catch (_: Exception) {
        }
        equalizer = null
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    private fun applyEqualizer() {
        val eq = equalizer ?: return
        val preset = prefs.getInt(Prefs.KEY_EQ, 0)
        try {
            val range = eq.bandLevelRange
            val min = range[0].toInt()
            val max = range[1].toInt()
            for (b in 0 until eq.numberOfBands.toInt()) {
                val band = b.toShort()
                val hz = eq.getCenterFreq(band) / 1000 // мГц → Гц
                val level = EqPresets.gainMillibels(preset, hz).coerceIn(min, max)
                eq.setBandLevel(band, level.toShort())
            }
        } catch (_: Exception) {
        }
    }
}

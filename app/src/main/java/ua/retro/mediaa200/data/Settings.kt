package ua.retro.mediaa200.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ua.retro.mediaa200.ui.Accents

object Prefs {
    const val FILE = "settings"
    const val KEY_ACCENT = "accent"
    const val KEY_EQ = "eq"
    const val KEY_SHAKE = "shake"
    const val KEY_RATING_PREFIX = "rating_"

    fun get(context: Context): SharedPreferences =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}

/** Пресети еквалайзера Walkman (Mega Bass, Підсилення високих, Рок, Поп…). */
object EqPresets {
    /** Опорні частоти кривих, Гц. */
    val freqs = floatArrayOf(60f, 230f, 910f, 3600f, 14000f)

    val names = listOf(
        "Звичайна", "Mega Bass", "Bass", "Підсилення високих", "Рок",
        "Поп", "Танцювальна", "Джаз", "Класика", "Голос",
    )

    /** Підсилення в дБ на опорних частотах. */
    val curves: List<FloatArray> = listOf(
        floatArrayOf(0f, 0f, 0f, 0f, 0f),
        floatArrayOf(10f, 7f, 1f, 0f, 0f),
        floatArrayOf(6f, 4f, 0f, 0f, 0f),
        floatArrayOf(0f, 0f, 0f, 4f, 7f),
        floatArrayOf(5f, 3f, -2f, 3f, 5f),
        floatArrayOf(-1f, 3f, 5f, 2f, -1f),
        floatArrayOf(6f, 3f, 0f, 2f, 4f),
        floatArrayOf(3f, 1f, -1f, 2f, 4f),
        floatArrayOf(4f, 2f, 0f, 2f, 3f),
        floatArrayOf(-3f, -1f, 4f, 4f, 1f),
    )

    /** Підсилення (дБ) для довільної частоти — інтерполяція по логарифму частоти. */
    fun gainDb(preset: Int, hz: Float): Float {
        val curve = curves.getOrElse(preset) { curves[0] }
        val lf = kotlin.math.log10(hz.coerceIn(freqs.first(), freqs.last()))
        for (i in 0 until freqs.size - 1) {
            val a = kotlin.math.log10(freqs[i])
            val b = kotlin.math.log10(freqs[i + 1])
            if (lf <= b) {
                val t = ((lf - a) / (b - a)).coerceIn(0f, 1f)
                return curve[i] + (curve[i + 1] - curve[i]) * t
            }
        }
        return curve.last()
    }

    /** Підсилення (мілібели) для смуги з центральною частотою [hz]. */
    fun gainMillibels(preset: Int, hz: Int): Int = (gainDb(preset, hz.toFloat()) * 100f).toInt()
}

class AppSettings(context: Context) {
    private val prefs = Prefs.get(context)

    var accent by mutableIntStateOf(prefs.getInt(Prefs.KEY_ACCENT, 0))
        private set
    var eq by mutableIntStateOf(prefs.getInt(Prefs.KEY_EQ, 0))
        private set
    var shake by mutableStateOf(prefs.getBoolean(Prefs.KEY_SHAKE, true))
        private set

    fun cycleAccent() {
        accent = (accent + 1) % Accents.size
        prefs.edit().putInt(Prefs.KEY_ACCENT, accent).apply()
    }

    fun selectAccent(index: Int) {
        accent = index.coerceIn(0, Accents.lastIndex)
        prefs.edit().putInt(Prefs.KEY_ACCENT, accent).apply()
    }

    fun cycleEq() {
        eq = (eq + 1) % EqPresets.names.size
        prefs.edit().putInt(Prefs.KEY_EQ, eq).apply()
    }

    fun selectEq(preset: Int) {
        eq = preset.coerceIn(0, EqPresets.names.lastIndex)
        prefs.edit().putInt(Prefs.KEY_EQ, eq).apply()
    }

    /** Оцінка треку 0..5 (діалог «Оцінка» із зірками). */
    fun rating(trackId: String?): Int = if (trackId == null) 0 else prefs.getInt(Prefs.KEY_RATING_PREFIX + trackId, 0)

    var ratingVersion by mutableIntStateOf(0)
        private set

    fun setRating(trackId: String?, stars: Int) {
        if (trackId == null) return
        prefs.edit().putInt(Prefs.KEY_RATING_PREFIX + trackId, stars.coerceIn(0, 5)).apply()
        ratingVersion++
    }

    fun toggleShake() {
        shake = !shake
        prefs.edit().putBoolean(Prefs.KEY_SHAKE, shake).apply()
    }
}

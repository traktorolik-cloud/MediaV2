package ua.retro.mediaa200.ui

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import java.util.Locale

/** Колір «іскор» на тлі (у Satio — блакитно-білі). */
data class Accent(val name: String, val color: Color)

val Accents = listOf(
    Accent("Блакитні іскри", Color(0xFF9FF3FF)),
    Accent("Зелені іскри", Color(0xFFA8FFB4)),
    Accent("Золоті іскри", Color(0xFFFFE08A)),
    Accent("Білі іскри", Color(0xFFFFFFFF)),
)

val LocalAccent = compositionLocalOf { Accents[0] }

/** Палітра медіаменю Sony Ericsson Satio. */
object SPalette {
    val text = Color(0xFFFFFFFF)
    val dim = Color(0xFFB4BAC0)
    val faint = Color(0xFF6E757B)
    val barTop = Color(0xFF3A3D40)
    val barBottom = Color(0xFF0B0C0D)
    val barLine = Color(0xFF6A6F73)
    val panel = Color(0xF2111315)
    val panelBorder = Color(0xFF5C6266)
    val selected = Color(0x33FFFFFF)
}

fun formatTime(ms: Long): String {
    if (ms <= 0) return "0:00"
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%d:%02d", m, s)
    }
}

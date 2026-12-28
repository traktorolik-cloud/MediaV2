package ua.retro.mediaa200.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import ua.retro.mediaa200.data.PhotoItem
import ua.retro.mediaa200.data.PhotoMonth
import ua.retro.mediaa200.data.Track
import ua.retro.mediaa200.data.VideoItem

/** Меню, які будуються «наживо» з поточного стану; решта — статичні списки. */
enum class MenuKind { MUSIC, PHOTO, VIDEO, SETTINGS, STATIC }

/** Вкладка музики, підсвічена в рядку вгорі. */
enum class Section { NONE, ARTISTS, ALBUMS, TRACKS }

/** Рядок контексту під вкладками («Maroon 5», або обкладинка з назвою альбому). */
data class ContextInfo(
    val title: String,
    val subtitle: String? = null,
    val icon: ImageVector? = null,
    val artTrack: Track? = null,
)

sealed class Screen {
    object Root : Screen()

    class Menu(
        val title: String,
        val kind: MenuKind,
        val entries: List<Entry> = emptyList(),
        val context: ContextInfo? = null,
        val section: Section = Section.NONE,
        /** Що грати кнопкою ▶ на нижній панелі. */
        val playAll: List<Track>? = null,
    ) : Screen() {
        val listState = LazyListState()
    }

    object Player : Screen()

    class PhotoGrid(val title: String, val months: List<PhotoMonth>, val startMonth: Int) : Screen() {
        val gridState = LazyGridState()
        var scrolledToStart = false
    }

    class PhotoView(val photos: List<PhotoItem>, val start: Int, val autoplay: Boolean = false) : Screen()

    class Video(val video: VideoItem) : Screen()
}

class Navigator {
    val stack = mutableStateListOf<Screen>(Screen.Root)

    /** true — йдемо вглиб (новий екран заїжджає справа), false — назад. */
    var forward by mutableStateOf(true)
        private set

    val current: Screen get() = stack.last()
    val canPop: Boolean get() = stack.size > 1

    fun push(screen: Screen) {
        forward = true
        stack.add(screen)
    }

    fun pop(): Boolean {
        if (stack.size <= 1) return false
        forward = false
        stack.removeAt(stack.lastIndex)
        return true
    }

    /** Перемикання вкладки (Виконавці / Альбоми / Треки) — замінює поточний список. */
    fun switchTo(screen: Screen) {
        forward = true
        stack[stack.lastIndex] = screen
    }

    fun popToRoot() {
        forward = false
        while (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    /** Із плеєра — назад до останнього списку. */
    fun popToMenu() {
        forward = false
        while (stack.size > 1 && stack.last() !is Screen.Menu) stack.removeAt(stack.lastIndex)
    }
}

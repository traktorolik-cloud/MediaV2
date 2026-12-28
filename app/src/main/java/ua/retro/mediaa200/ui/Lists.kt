package ua.retro.mediaa200.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * «Каскад» як у Satio: елементи по черзі заїжджають збоку (справа — коли йдемо вглиб,
 * зліва — коли повертаємось). [order] — порядковий номер елемента на екрані.
 */
@Composable
fun rememberCascade(forward: Boolean): (Int) -> Modifier {
    val dir = remember { if (forward) 1f else -1f }
    val clock = remember { Animatable(0f) }
    LaunchedEffect(Unit) { clock.animateTo(3f, tween(3000, easing = LinearEasing)) }
    return { order ->
        Modifier.graphicsLayer {
            val p = ((clock.value - order * 0.045f) / 0.3f).coerceIn(0f, 1f)
            val e = 1f - (1f - p) * (1f - p) * (1f - p)
            translationX = (1f - e) * size.width * 0.55f * dir
            alpha = e
        }
    }
}

/** Головний екран: Фото / Музика / Відео. */
@Composable
fun RootScreen(
    forward: Boolean,
    onPhoto: () -> Unit,
    onMusic: () -> Unit,
    onVideo: () -> Unit,
    onSettings: () -> Unit,
    onExit: () -> Unit,
) {
    val cascade = rememberCascade(forward)
    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.CenterStart,
        ) {
            Column(
                Modifier.padding(start = 44.dp, bottom = 60.dp),
                verticalArrangement = Arrangement.spacedBy(26.dp),
            ) {
                RootItem(Icons.Filled.PhotoCamera, "Фото", cascade(0), onPhoto)
                RootItem(Icons.Filled.MusicNote, "Музика", cascade(1), onMusic)
                RootItem(Icons.Filled.Movie, "Відео", cascade(2), onVideo)
            }
        }
        BottomBar(
            listOf(
                BarItem(Icons.Filled.Settings, "Налаштування") { onSettings() },
                BarItem(Icons.Filled.Close, "Вийти") { onExit() },
            )
        )
    }
}

@Composable
private fun RootItem(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlowIcon(icon, 46.dp)
        Spacer(Modifier.width(18.dp))
        Text(
            label,
            color = SPalette.text,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(shadow = TextShadow),
        )
    }
}

/** Список: вкладки вгорі, рядок контексту, пункти, нижня панель «▶ | ↩». */
@Composable
fun ListScreen(
    screen: Screen.Menu,
    entries: List<Entry>,
    tabs: List<HeaderTab>,
    options: List<OptionItem>,
    forward: Boolean,
    onHome: () -> Unit,
    onBack: () -> Unit,
    onPlayAll: (() -> Unit)?,
) {
    val cascade = rememberCascade(forward)
    val firstVisible = remember { screen.listState.firstVisibleItemIndex }
    var optionsOpen by remember { mutableStateOf(false) }
    BackHandler(enabled = optionsOpen) { optionsOpen = false }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            HeaderBar(tabs, onHome = onHome, onOptions = { optionsOpen = true }, modifier = cascade(0))
            val ctx = screen.context
            if (ctx != null) {
                ContextRow(ctx.title, ctx.subtitle, ctx.icon, ctx.artTrack, cascade(1))
            }
            if (entries.isEmpty()) {
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Порожньо", color = SPalette.dim, fontSize = 17.sp)
                }
            } else {
                LazyColumn(
                    state = screen.listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 6.dp),
                ) {
                    itemsIndexed(entries) { i, e ->
                        ListRow(e, cascade(2 + (i - firstVisible).coerceIn(0, 12)))
                    }
                }
            }
            BottomBar(
                listOf(
                    if (onPlayAll != null) {
                        BarItem(Icons.Filled.PlayArrow, "Відтворити все") { onPlayAll() }
                    } else {
                        BarItem(Icons.Filled.CheckBoxOutlineBlank, "—", enabled = false) {}
                    },
                    BarItem(Icons.Filled.Undo, "Назад") { onBack() },
                )
            )
        }
        Fade(optionsOpen) {
            OptionsPopup(options, Alignment.TopEnd) { optionsOpen = false }
        }
    }
}

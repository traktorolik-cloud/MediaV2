package ua.retro.mediaa200.ui

import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import ua.retro.mediaa200.data.Track

/** Пункт списку. */
data class Entry(
    val title: String,
    val subtitle: String? = null,
    val icon: ImageVector? = null,
    val artTrack: Track? = null,
    val imageUri: Uri? = null,
    /** Велика мініатюра (хронологія фото, відео). */
    val bigThumb: Boolean = false,
    val onClick: () -> Unit = {},
)

val TextShadow = Shadow(color = Color.Black.copy(alpha = 0.9f), offset = Offset(0f, 1.5f), blurRadius = 3f)

/** Біла іконка з м'яким кольоровим ореолом. */
@Composable
fun GlowIcon(icon: ImageVector, size: Dp, modifier: Modifier = Modifier, alpha: Float = 1f) {
    val accent = LocalAccent.current.color
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent.copy(alpha = 0.30f * alpha),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.14f
                    scaleY = 1.14f
                },
        )
        Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = alpha), modifier = Modifier.fillMaxSize())
    }
}

/** Плавна поява/зникнення без AnimatedVisibility (працює в будь-якому місці розмітки). */
@Composable
fun Fade(visible: Boolean, content: @Composable () -> Unit) {
    val a by animateFloatAsState(if (visible) 1f else 0f, tween(200), label = "fade")
    if (a > 0.001f) {
        Box(
            Modifier
                .fillMaxSize()
                .alpha(a)
        ) { content() }
    }
}

// ---------------------- Верхній рядок вкладок ----------------------

data class HeaderTab(val icon: ImageVector, val selected: Boolean, val onClick: () -> Unit)

/** Верхній рядок: «дім» | вкладки розділу | кружок опцій. */
@Composable
fun HeaderBar(tabs: List<HeaderTab>, onHome: () -> Unit, onOptions: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TabButton(Icons.Filled.FilterNone, true, onHome)
        Box(
            Modifier
                .padding(horizontal = 4.dp)
                .width(1.dp)
                .height(26.dp)
                .background(Color.White.copy(alpha = 0.35f))
        )
        tabs.forEach { t -> TabButton(t.icon, t.selected, t.onClick) }
        Spacer(Modifier.weight(1f))
        TabButton(Icons.Filled.RemoveCircle, true, onOptions)
    }
}

@Composable
private fun TabButton(icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        GlowIcon(icon, 26.dp, alpha = if (selected) 1f else 0.55f)
        if (selected && icon != Icons.Filled.FilterNone && icon != Icons.Filled.RemoveCircle) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 3.dp)
                    .size(width = 18.dp, height = 2.dp)
                    .background(Color.White.copy(alpha = 0.85f))
            )
        }
    }
}

// ---------------------- Рядок контексту ----------------------

/** «Maroon 5» з іконкою або обкладинка з назвою альбому, під ними світла лінія. */
@Composable
fun ContextRow(title: String, subtitle: String?, icon: ImageVector?, artTrack: Track?, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (artTrack != null) {
                AlbumThumb(artTrack, 40.dp)
            } else {
                GlowIcon(icon ?: Icons.Filled.Circle, 32.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    title,
                    color = SPalette.text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(shadow = TextShadow),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(subtitle, color = SPalette.dim, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .height(2.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0.65f), Color.White.copy(alpha = 0.15f))
                    )
                )
        )
    }
}

@Composable
fun AlbumThumb(track: Track, size: Dp) {
    val art = rememberAlbumArt(track, 200)
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(3.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF3A3F44), Color(0xFF121416)))),
        contentAlignment = Alignment.Center,
    ) {
        if (art != null) {
            Image(art, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(Icons.Filled.Album, contentDescription = null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.fillMaxSize(0.7f))
        }
    }
}

// ---------------------- Рядок списку ----------------------

@Composable
fun ListRow(entry: Entry, modifier: Modifier = Modifier) {
    val thumb = if (entry.bigThumb) 56.dp else 34.dp
    Row(
        modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = entry.onClick,
            )
            .padding(horizontal = 16.dp, vertical = if (entry.bigThumb) 5.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(thumb), contentAlignment = Alignment.Center) {
            when {
                entry.imageUri != null -> AsyncImage(
                    model = entry.imageUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(3.dp)),
                )
                entry.artTrack != null -> AlbumThumb(entry.artTrack, thumb)
                else -> GlowIcon(entry.icon ?: Icons.Filled.Circle, 30.dp)
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                entry.title,
                color = SPalette.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(shadow = TextShadow),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            entry.subtitle?.let {
                Text(it, color = SPalette.dim, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

// ---------------------- Нижня панель ----------------------

data class BarItem(val icon: ImageVector, val label: String, val enabled: Boolean = true, val onClick: () -> Unit)

/** Тонка темна панель з іконками, розділеними рисками (як у Satio). */
@Composable
fun BottomBar(items: List<BarItem>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(SPalette.barLine)
        )
        Row(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(Brush.verticalGradient(listOf(SPalette.barTop, SPalette.barBottom))),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { i, item ->
                if (i > 0) {
                    Box(
                        Modifier
                            .width(1.dp)
                            .height(24.dp)
                            .background(Color.White.copy(alpha = 0.35f))
                    )
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(enabled = item.enabled, onClick = item.onClick),
                    contentAlignment = Alignment.Center,
                ) {
                    GlowIcon(item.icon, 26.dp, alpha = if (item.enabled) 1f else 0.3f)
                }
            }
        }
    }
}

// ---------------------- Панелі й меню ----------------------

/** Темна панель поверх екрана з заголовком. Дотик поза нею закриває. */
@Composable
fun SatioPanel(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .padding(horizontal = 16.dp, vertical = 40.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(SPalette.panel)
                .border(1.dp, SPalette.panelBorder, RoundedCornerShape(10.dp))
                .pointerInput(Unit) { detectTapGestures { } }
        ) {
            Text(
                title,
                color = SPalette.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.4f))
            )
            content()
        }
    }
}

data class OptionItem(val label: String, val enabled: Boolean = true, val onClick: () -> Unit)

/** Спливаюче меню опцій біля кута екрана. */
@Composable
fun OptionsPopup(items: List<OptionItem>, alignment: Alignment, onDismiss: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.25f))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } },
        contentAlignment = alignment,
    ) {
        LazyColumn(
            Modifier
                .padding(horizontal = 8.dp, vertical = 52.dp)
                .widthIn(min = 210.dp, max = 290.dp)
                .heightIn(max = 440.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(SPalette.panel)
                .border(1.dp, SPalette.panelBorder, RoundedCornerShape(8.dp))
        ) {
            itemsIndexed(items) { i, item ->
                if (i > 0) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Color.White.copy(alpha = 0.12f))
                    )
                }
                Text(
                    item.label,
                    color = if (item.enabled) SPalette.text else SPalette.faint,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = item.enabled) {
                            onDismiss()
                            item.onClick()
                        }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                )
            }
        }
    }
}

/** Рядок вибору з «радіо» (для еквалайзера й налаштувань). */
@Composable
fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val accent = LocalAccent.current.color
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (selected) Modifier.background(SPalette.selected) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(16.dp)
                .clip(RoundedCornerShape(50))
                .border(2.dp, Color.White, RoundedCornerShape(50)),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(accent)
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Text(label, color = SPalette.text, fontSize = 17.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

package ua.retro.mediaa200.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import ua.retro.mediaa200.data.PhotoItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

/** Сітка мініатюр усіх місяців із заголовками «Березень 2008», як у Satio. */
@Composable
fun PhotoGridScreen(
    screen: Screen.PhotoGrid,
    forward: Boolean,
    onHome: () -> Unit,
    onBack: () -> Unit,
    onOpen: (photos: List<PhotoItem>, index: Int, autoplay: Boolean) -> Unit,
) {
    val cascade = rememberCascade(forward)
    val all = remember(screen) { screen.months.flatMap { it.photos } }
    // індекс заголовка кожного місяця в сітці
    val headerIndex = remember(screen) {
        var idx = 0
        screen.months.map { m -> idx.also { idx += 1 + m.photos.size } }
    }
    LaunchedEffect(screen) {
        if (!screen.scrolledToStart) {
            screen.scrolledToStart = true
            headerIndex.getOrNull(screen.startMonth)?.let { screen.gridState.scrollToItem(it) }
        }
    }
    var optionsOpen by remember { mutableStateOf(false) }
    BackHandler(enabled = optionsOpen) { optionsOpen = false }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            HeaderBar(emptyList(), onHome = onHome, onOptions = { optionsOpen = true }, modifier = cascade(0))
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                state = screen.gridState,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(cascade(1)),
            ) {
                var offset = 0
                screen.months.forEach { month ->
                    val base = offset
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            month.label,
                            color = SPalette.text,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            style = TextStyle(shadow = TextShadow),
                            modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 6.dp),
                        )
                    }
                    items(month.photos.size) { k ->
                        val photo = month.photos[k]
                        AsyncImage(
                            model = photo.uri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .padding(3.dp)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color.White.copy(alpha = 0.06f))
                                .clickable { onOpen(all, base + k, false) },
                        )
                    }
                    offset += month.photos.size
                }
            }
            BottomBar(
                listOf(
                    BarItem(Icons.Filled.Slideshow, "Слайд-шоу", enabled = all.isNotEmpty()) { onOpen(all, 0, true) },
                    BarItem(Icons.Filled.Undo, "Назад") { onBack() },
                )
            )
        }
        Fade(optionsOpen) {
            OptionsPopup(
                listOf(OptionItem("Слайд-шоу", enabled = all.isNotEmpty()) { onOpen(all, 0, true) }),
                Alignment.TopEnd,
            ) { optionsOpen = false }
        }
    }
}

/** Перегляд фото: дата вгорі, індикатор завантаження, гортання, подвійний дотик — збільшення. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhotoViewerScreen(screen: Screen.PhotoView, onBack: () -> Unit) {
    val photos = screen.photos
    val pager = rememberPagerState(initialPage = screen.start.coerceIn(0, max(0, photos.lastIndex))) { photos.size }
    var slideshow by remember { mutableStateOf(screen.autoplay) }
    var showUi by remember { mutableStateOf(true) }
    var zoomed by remember { mutableStateOf(false) }
    val dateFormat = remember { SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US) }

    LaunchedEffect(slideshow) {
        while (slideshow && photos.size > 1) {
            delay(3_500)
            pager.animateScrollToPage((pager.currentPage + 1) % photos.size)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        Fadeable(showUi) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlowIcon(Icons.Filled.PhotoCamera, 16.dp)
                Spacer(Modifier.width(8.dp))
                val date = photos.getOrNull(pager.currentPage)?.dateMs ?: 0L
                Text(
                    if (date > 0) dateFormat.format(Date(date)) else "",
                    color = SPalette.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Text("${pager.currentPage + 1}/${photos.size}", color = SPalette.dim, fontSize = 13.sp)
                Spacer(Modifier.width(10.dp))
                GlowIcon(Icons.Filled.Info, 16.dp, alpha = 0.7f)
            }
        }
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            HorizontalPager(
                state = pager,
                userScrollEnabled = !zoomed,
                key = { photos[it].id },
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                ZoomableImage(
                    uri = photos[page].uri,
                    isCurrent = page == pager.currentPage,
                    onZoomChange = { zoomed = it },
                    onTap = { showUi = !showUi },
                )
            }
        }
        Fadeable(showUi) {
            BottomBar(
                listOf(
                    BarItem(if (slideshow) Icons.Filled.Pause else Icons.Filled.Slideshow, "Слайд-шоу") { slideshow = !slideshow },
                    BarItem(Icons.Filled.Undo, "Назад") { onBack() },
                )
            )
        }
    }
}

/** Як [Fade], але не розтягує вміст на весь екран — для панелей у Column. */
@Composable
private fun Fadeable(visible: Boolean, content: @Composable () -> Unit) {
    val a by androidx.compose.animation.core.animateFloatAsState(if (visible) 1f else 0f, tween(200), label = "fadeable")
    Box(Modifier.graphicsLayer { alpha = a }) { content() }
}

@Composable
private fun ZoomableImage(uri: Uri, isCurrent: Boolean, onZoomChange: (Boolean) -> Unit, onTap: () -> Unit) {
    val context = LocalContext.current
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var loading by remember { mutableStateOf(true) }
    val tap by rememberUpdatedState(onTap)
    val zoomChange by rememberUpdatedState(onZoomChange)

    fun clampOffset(o: Offset, s: Float): Offset {
        val mx = boxSize.width * (s - 1f) / 2f
        val my = boxSize.height * (s - 1f) / 2f
        return Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my))
    }

    LaunchedEffect(isCurrent) {
        if (!isCurrent && scale != 1f) {
            scale = 1f
            offset = Offset.Zero
            zoomChange(false)
        }
    }

    val request = remember(uri) { ImageRequest.Builder(context).data(uri).size(2048).build() }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { boxSize = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { tap() },
                    onDoubleTap = { p ->
                        if (scale > 1f) {
                            scale = 1f
                            offset = Offset.Zero
                            zoomChange(false)
                        } else {
                            val s = 2.5f
                            val center = Offset(boxSize.width / 2f, boxSize.height / 2f)
                            scale = s
                            offset = clampOffset((p - center) * (1f - s), s)
                            zoomChange(true)
                        }
                    },
                )
            }
            .then(
                if (scale > 1f) {
                    Modifier.pointerInput(Unit) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            offset = clampOffset(offset + drag, scale)
                        }
                    }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            onLoading = { loading = true },
            onSuccess = { loading = false },
            onError = { loading = false },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )
        if (loading) Spinner()
    }
}

/** Індикатор завантаження — дві стрілки, що обертаються. */
@Composable
private fun Spinner() {
    val angle by rememberInfiniteTransition(label = "spin").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing)),
        label = "angle",
    )
    GlowIcon(
        Icons.Filled.Autorenew,
        48.dp,
        Modifier.graphicsLayer { rotationZ = angle },
    )
}

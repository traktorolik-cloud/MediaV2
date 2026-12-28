package ua.retro.mediaa200.ui

import android.content.Context
import android.content.res.Configuration
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import kotlinx.coroutines.delay
import ua.retro.mediaa200.data.AppSettings
import ua.retro.mediaa200.data.EqPresets
import ua.retro.mediaa200.data.Library
import ua.retro.mediaa200.playback.PlayerConnection
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Плеєр у стилі Satio: ⋮ ліворуч угорі, повтор і «SHUF» праворуч,
 * велика обкладинка з відображенням, назва, прогрес, ⏮ ❚❚ ⏭,
 * нижня панель: черга | гучність | бібліотека | назад.
 */
@Composable
fun PlayerScreen(
    player: PlayerConnection,
    library: Library?,
    settings: AppSettings,
    onLibrary: () -> Unit,
    onBack: () -> Unit,
    onMinimize: () -> Unit,
    onToggleOrientation: () -> Unit,
) {
    val context = LocalContext.current
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val track = library?.track(player.currentMediaId)
    val art = rememberAlbumArt(track, 720)

    var position by remember { mutableLongStateOf(0L) }
    LaunchedEffect(player.controller) {
        while (true) {
            position = player.position()
            delay(250)
        }
    }
    if (settings.shake) ShakeEffect { player.next() }

    var optionsOpen by remember { mutableStateOf(false) }
    var queueOpen by remember { mutableStateOf(false) }
    var eqOpen by remember { mutableStateOf(false) }
    var overlayShown by remember { mutableStateOf(false) }
    BackHandler(enabled = optionsOpen || queueOpen || eqOpen) {
        optionsOpen = false
        queueOpen = false
        eqOpen = false
    }
    LaunchedEffect(overlayShown) {
        if (overlayShown) {
            delay(3_000)
            overlayShown = false
        }
    }

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val duration = player.durationMs
    val fraction = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val landscape = maxWidth > maxHeight
                val artSize: Dp = if (landscape) maxHeight * 0.6f else min(maxWidth.value * 0.78f, maxHeight.value * 0.44f).dp

                TopControls(
                    player = player,
                    onMenu = { optionsOpen = true },
                    modifier = Modifier.align(Alignment.TopCenter),
                )

                if (!player.hasMedia) {
                    Text(
                        "Нічого не відтворюється.\nОберіть трек у «Музиці».",
                        color = SPalette.dim,
                        fontSize = 17.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else if (landscape) {
                    Row(
                        Modifier
                            .fillMaxSize()
                            .padding(top = 40.dp, start = 24.dp, end = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ArtWithReflection(art, artSize, overlayShown, player) { overlayShown = !overlayShown }
                        Spacer(Modifier.width(28.dp))
                        Column(Modifier.weight(1f)) {
                            TrackText(player)
                            Spacer(Modifier.height(12.dp))
                            ProgressLine(fraction, position, duration) { f -> player.seekTo((f * duration).toLong()) }
                            Spacer(Modifier.height(10.dp))
                            Transport(player)
                        }
                    }
                } else {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(top = 52.dp)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ArtWithReflection(art, artSize, overlayShown, player) { overlayShown = !overlayShown }
                        TrackText(player)
                        Spacer(Modifier.height(14.dp))
                        ProgressLine(fraction, position, duration) { f -> player.seekTo((f * duration).toLong()) }
                        Spacer(Modifier.height(12.dp))
                        Transport(player)
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
            BottomBar(
                listOf(
                    BarItem(Icons.Filled.QueueMusic, "Черга", enabled = player.hasMedia) { queueOpen = true },
                    BarItem(Icons.Filled.VolumeUp, "Гучність") {
                        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI)
                    },
                    BarItem(Icons.Filled.LibraryMusic, "Бібліотека") { onLibrary() },
                    BarItem(Icons.Filled.Undo, "Назад") { onBack() },
                )
            )
        }

        Fade(queueOpen) { QueuePanel(player) { queueOpen = false } }
        Fade(eqOpen) { EqPanel(settings) { eqOpen = false } }

        val repeatLabel = when (player.repeatMode) {
            Player.REPEAT_MODE_ONE -> "один"
            Player.REPEAT_MODE_ALL -> "усі"
            else -> "вимк."
        }
        Fade(optionsOpen) {
            OptionsPopup(
                items = listOf(
                    OptionItem("Перемішати: " + if (player.shuffle) "увімк." else "вимк.") { player.toggleShuffle() },
                    OptionItem("Повтор: $repeatLabel") { player.cycleRepeat() },
                    OptionItem("Еквалайзер…") { eqOpen = true },
                    OptionItem("Черга…", enabled = player.hasMedia) { queueOpen = true },
                    OptionItem("Shake control: " + if (settings.shake) "увімк." else "вимк.") { settings.toggleShake() },
                    OptionItem(if (isLandscape) "Портрет" else "Альбомна") { onToggleOrientation() },
                    OptionItem("Згорнути") { onMinimize() },
                ),
                alignment = Alignment.TopStart,
                onDismiss = { optionsOpen = false },
            )
        }
    }
}

@Composable
private fun TopControls(player: PlayerConnection, onMenu: () -> Unit, modifier: Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clickable(onClick = onMenu),
            contentAlignment = Alignment.Center,
        ) {
            GlowIcon(Icons.Filled.MoreVert, 28.dp)
        }
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val repeatOn = player.repeatMode != Player.REPEAT_MODE_OFF
            Box(
                Modifier
                    .size(36.dp)
                    .clickable { player.cycleRepeat() },
                contentAlignment = Alignment.Center,
            ) {
                GlowIcon(
                    if (player.repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                    24.dp,
                    alpha = if (repeatOn) 1f else 0.35f,
                )
            }
            Text(
                "SHUF",
                color = SPalette.text.copy(alpha = if (player.shuffle) 1f else 0.35f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clickable { player.toggleShuffle() }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

/** Обкладинка з дзеркальним відображенням знизу. Дотик — кнопки поверх, свайп — інший трек. */
@Composable
private fun ArtWithReflection(art: ImageBitmap?, size: Dp, overlayShown: Boolean, player: PlayerConnection, onTap: () -> Unit) {
    val tap by rememberUpdatedState(onTap)
    var swipe by remember { mutableFloatStateOf(0f) }
    val overlayAlpha by animateFloatAsState(if (overlayShown) 1f else 0f, tween(200), label = "overlay")
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(size)
                .border(1.dp, Color.White.copy(alpha = 0.35f))
                .pointerInput(Unit) { detectTapGestures { tap() } }
                .pointerInput(player) {
                    detectHorizontalDragGestures(
                        onDragStart = { swipe = 0f },
                        onDragEnd = {
                            if (swipe < -120f) player.next() else if (swipe > 120f) player.previous()
                            swipe = 0f
                        },
                        onDragCancel = { swipe = 0f },
                    ) { change, amount ->
                        change.consume()
                        swipe += amount
                    }
                }
        ) {
            ArtImage(art, Modifier.fillMaxSize())
            if (overlayAlpha > 0.001f) {
                Row(
                    Modifier
                        .fillMaxSize()
                        .alpha(overlayAlpha)
                        .background(Color.Black.copy(alpha = 0.25f))
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OverlayButton(Icons.Filled.ChevronLeft, 40.dp) { player.previous() }
                    OverlayButton(if (player.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, 56.dp) { player.togglePlay() }
                    OverlayButton(Icons.Filled.ChevronRight, 40.dp) { player.next() }
                }
            }
        }
        // відображення
        Box(
            Modifier
                .width(size)
                .height(size * 0.2f)
                .clipToBounds()
        ) {
            ArtImage(
                art,
                Modifier
                    .wrapContentHeight(align = Alignment.Top, unbounded = true)
                    .size(size)
                    .graphicsLayer {
                        scaleY = -1f
                        alpha = 0.4f
                    },
            )
            Box(
                Modifier
                    .matchParentSize()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Black)))
            )
        }
    }
}

@Composable
private fun ArtImage(art: ImageBitmap?, modifier: Modifier) {
    Box(
        modifier.background(Brush.verticalGradient(listOf(Color(0xFF2E3338), Color(0xFF0E1012)))),
        contentAlignment = Alignment.Center,
    ) {
        if (art != null) {
            Image(art, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(Icons.Filled.Album, contentDescription = null, tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.fillMaxSize(0.6f))
        }
    }
}

@Composable
private fun OverlayButton(icon: androidx.compose.ui.graphics.vector.ImageVector, size: Dp, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size + 8.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        GlowIcon(icon, size)
    }
}

@Composable
private fun TrackText(player: PlayerConnection) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            player.title.ifBlank { "—" },
            color = SPalette.text,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(shadow = TextShadow),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            listOf(player.artist, player.album).filter { it.isNotBlank() }.joinToString(" · "),
            color = SPalette.dim,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Тонка лінія прогресу зі світною точкою; тягніть — перемотування. */
@Composable
private fun ProgressLine(fraction: Float, position: Long, duration: Long, onSeek: (Float) -> Unit) {
    val accent = LocalAccent.current.color
    var drag by remember { mutableStateOf<Float?>(null) }
    val seek by rememberUpdatedState(onSeek)
    val shown = drag ?: fraction
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp)
    ) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(24.dp)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { o -> drag = (o.x / size.width).coerceIn(0f, 1f) },
                        onDragEnd = {
                            drag?.let { seek(it) }
                            drag = null
                        },
                        onDragCancel = { drag = null },
                    ) { change, _ ->
                        change.consume()
                        drag = (change.position.x / size.width).coerceIn(0f, 1f)
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { o -> seek((o.x / size.width).coerceIn(0f, 1f)) }
                }
        ) {
            val y = size.height / 2f
            drawLine(Color.White.copy(alpha = 0.25f), Offset(0f, y), Offset(size.width, y), strokeWidth = 2.dp.toPx())
            val x = size.width * shown
            drawLine(Color.White.copy(alpha = 0.9f), Offset(0f, y), Offset(x, y), strokeWidth = 2.dp.toPx())
            val glow = 10.dp.toPx()
            drawCircle(
                Brush.radialGradient(listOf(accent.copy(alpha = 0.8f), accent.copy(alpha = 0f)), center = Offset(x, y), radius = glow),
                radius = glow,
                center = Offset(x, y),
            )
            drawCircle(Color.White, radius = 3.dp.toPx(), center = Offset(x, y))
        }
        Row(Modifier.fillMaxWidth()) {
            val shownMs = drag?.let { (it * duration).toLong() } ?: position
            Text(formatTime(shownMs), color = SPalette.dim, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(formatTime(duration), color = SPalette.dim, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** ⏮ ❚❚ ⏭ */
@Composable
private fun Transport(player: PlayerConnection) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OverlayButton(Icons.Filled.SkipPrevious, 42.dp) { player.previous() }
        OverlayButton(if (player.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, 54.dp) { player.togglePlay() }
        OverlayButton(Icons.Filled.SkipNext, 42.dp) { player.next() }
    }
}

/** Черга відтворення: дотик по треку — грати його. */
@Composable
private fun QueuePanel(player: PlayerConnection, onDismiss: () -> Unit) {
    val accent = LocalAccent.current.color
    val items = remember(player.queueVersion) { player.queue() }
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) {
        if (items.isNotEmpty()) listState.scrollToItem((player.trackIndex - 2).coerceAtLeast(0))
    }
    SatioPanel("Черга відтворення", onDismiss) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 380.dp),
        ) {
            itemsIndexed(items) { i, item ->
                val current = i == player.trackIndex
                Row(
                    Modifier
                        .fillMaxWidth()
                        .then(if (current) Modifier.background(SPalette.selected) else Modifier)
                        .clickable { player.playAt(i) }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.title.ifBlank { "—" },
                            color = SPalette.text,
                            fontSize = 16.sp,
                            fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(item.artist, color = SPalette.dim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (current) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.2f))
        )
        Text(
            "Очистити чергу",
            color = SPalette.text,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    player.clearQueue()
                    onDismiss()
                }
                .padding(vertical = 13.dp),
        )
    }
}

/** Еквалайзер: смуги + пресети. */
@Composable
private fun EqPanel(settings: AppSettings, onDismiss: () -> Unit) {
    SatioPanel("Еквалайзер", onDismiss) {
        EqBars(
            settings.eq,
            Modifier
                .fillMaxWidth()
                .height(80.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Column(
            Modifier
                .heightIn(max = 330.dp)
                .verticalScroll(rememberScrollState())
        ) {
            EqPresets.names.forEachIndexed { i, name ->
                RadioRow(name, selected = settings.eq == i) { settings.selectEq(i) }
            }
        }
    }
}

@Composable
private fun EqBars(preset: Int, modifier: Modifier) {
    val accent = LocalAccent.current.color
    Canvas(modifier) {
        val bars = 12
        val gap = 3.dp.toPx()
        val bw = (size.width - gap * (bars - 1)) / bars
        val seg = 5.dp.toPx()
        val segments = (size.height / seg).toInt()
        for (b in 0 until bars) {
            val hz = 40f * Math.pow(400.0, b / (bars - 1.0)).toFloat()
            val level = ((EqPresets.gainDb(preset, hz) + 6f) / 18f).coerceIn(0.1f, 1f)
            val lit = (segments * level).toInt()
            for (s in 0 until segments) {
                val on = s < lit
                drawRect(
                    color = if (on) Color.White.copy(alpha = 0.55f + 0.45f * s / segments) else accent.copy(alpha = 0.12f),
                    topLeft = Offset(b * (bw + gap), size.height - (s + 1) * seg + 1f),
                    size = Size(bw, seg - 2f),
                )
            }
        }
    }
}

/** Shake control: різкий струс телефона — наступний трек. */
@Composable
private fun ShakeEffect(onShake: () -> Unit) {
    val context = LocalContext.current
    val callback by rememberUpdatedState(onShake)
    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        var lastShake = 0L
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                val gForce = sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
                val now = System.currentTimeMillis()
                if (gForce > 2.6f && now - lastShake > 1200) {
                    lastShake = now
                    callback()
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (sensor != null) sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }
}

package ua.retro.mediaa200.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import ua.retro.mediaa200.data.Album
import ua.retro.mediaa200.data.AppSettings
import ua.retro.mediaa200.data.Artist
import ua.retro.mediaa200.data.EqPresets
import ua.retro.mediaa200.data.Library
import ua.retro.mediaa200.data.PhotoItem
import ua.retro.mediaa200.data.Track
import ua.retro.mediaa200.data.filesLabel
import ua.retro.mediaa200.data.monthGroups
import ua.retro.mediaa200.playback.PlayerConnection
import kotlin.random.Random

@Composable
fun MediaA200App(
    player: PlayerConnection,
    settings: AppSettings,
    library: Library?,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onReload: () -> Unit,
    onExit: () -> Unit,
    onMinimize: () -> Unit,
    onToggleOrientation: () -> Unit,
) {
    val accent = Accents[settings.accent.coerceIn(0, Accents.lastIndex)]
    val nav = remember { Navigator() }
    val sparkle = remember { SparkleState() }
    val lib = library

    val openPlayer: () -> Unit = { if (nav.current != Screen.Player) nav.push(Screen.Player) }
    val back: () -> Unit = { if (!nav.pop()) onExit() }
    val home: () -> Unit = { nav.popToRoot() }

    fun play(tracks: List<Track>, start: Int = 0, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        player.playQueue(tracks, if (shuffle) Random.nextInt(tracks.size) else start, shuffle)
        openPlayer()
    }

    // ---------- Музика: списки ----------
    fun tracksScreen(title: String, tracks: List<Track>, context: ContextInfo?, section: Section): Screen.Menu =
        Screen.Menu(
            title = title,
            kind = MenuKind.STATIC,
            entries = tracks.mapIndexed { i, t ->
                Entry(t.title, icon = Icons.Filled.MusicNote) { play(tracks, i) }
            },
            context = context,
            section = section,
            playAll = tracks,
        )

    fun albumScreen(album: Album, tracks: List<Track>): Screen.Menu =
        tracksScreen(album.title, tracks, ContextInfo(album.title, album.artist, artTrack = album.tracks.first()), Section.ALBUMS)

    fun albumsScreen(title: String, albums: List<Album>, context: ContextInfo?, artist: String?, section: Section): Screen.Menu =
        Screen.Menu(
            title = title,
            kind = MenuKind.STATIC,
            entries = albums.map { al ->
                val tracks = if (artist == null) al.tracks else al.tracks.filter { it.artist == artist }.ifEmpty { al.tracks }
                Entry(al.title, subtitle = if (artist == null) al.artist else null, artTrack = al.tracks.first()) {
                    nav.push(albumScreen(al, tracks))
                }
            },
            context = context,
            section = section,
            playAll = albums.flatMap { it.tracks },
        )

    fun artistScreen(a: Artist): Screen.Menu {
        val base = albumsScreen(a.name, a.albums, ContextInfo(a.name, icon = Icons.Filled.Person), a.name, Section.ARTISTS)
        val all = Entry("Усі треки", "${a.tracks.size} тр.", Icons.Filled.LibraryMusic) {
            nav.push(tracksScreen(a.name, a.tracks, ContextInfo(a.name, "Усі треки", icon = Icons.Filled.Person), Section.ARTISTS))
        }
        return Screen.Menu(a.name, MenuKind.STATIC, listOf(all) + base.entries, base.context, Section.ARTISTS, a.tracks)
    }

    fun artistsScreen(l: Library): Screen.Menu =
        Screen.Menu(
            title = "Виконавці",
            kind = MenuKind.STATIC,
            entries = listOf(
                Entry("Усі", "${l.albums.size} альб.", Icons.Filled.Groups) {
                    nav.push(albumsScreen("Усі альбоми", l.albums, ContextInfo("Усі виконавці", icon = Icons.Filled.Groups), null, Section.ARTISTS))
                }
            ) + l.artists.map { a -> Entry(a.name, icon = Icons.Filled.Person) { nav.push(artistScreen(a)) } },
            section = Section.ARTISTS,
            playAll = l.tracks,
        )

    fun musicTabs(selected: Section): List<HeaderTab> {
        val l = lib ?: return emptyList()
        if (l.tracks.isEmpty()) return emptyList()
        return listOf(
            HeaderTab(Icons.Filled.Person, selected == Section.ARTISTS) { nav.switchTo(artistsScreen(l)) },
            HeaderTab(Icons.Filled.Album, selected == Section.ALBUMS) {
                nav.switchTo(albumsScreen("Альбоми", l.albums, null, null, Section.ALBUMS))
            },
            HeaderTab(Icons.Filled.MusicNote, selected == Section.TRACKS) {
                nav.switchTo(tracksScreen("Треки", l.tracks, null, Section.TRACKS))
            },
        )
    }

    fun needPermission(what: String) =
        Entry("Надати доступ до $what", "Потрібен дозвіл", Icons.Filled.Lock, onClick = onRequestPermission)

    val musicEntries = buildList {
        if (player.hasMedia) {
            add(Entry("Зараз грає", listOf(player.title, player.artist).filter { it.isNotBlank() }.joinToString(" — "), Icons.Filled.PlayCircle, onClick = openPlayer))
        }
        when {
            lib == null -> add(Entry("Завантаження…", icon = Icons.Filled.HourglassEmpty))
            !lib.audioAllowed -> add(needPermission("музики"))
            lib.tracks.isEmpty() -> add(Entry("Музику не знайдено", "Скопіюйте MP3 у пам'ять телефону", Icons.Filled.MusicOff, onClick = onReload))
            else -> {
                add(Entry("Виконавці", icon = Icons.Filled.Person) { nav.push(artistsScreen(lib)) })
                add(Entry("Альбоми", icon = Icons.Filled.Album) { nav.push(albumsScreen("Альбоми", lib.albums, null, null, Section.ALBUMS)) })
                add(Entry("Треки", icon = Icons.Filled.MusicNote) { nav.push(tracksScreen("Треки", lib.tracks, null, Section.TRACKS)) })
                add(Entry("Перемішати все", icon = Icons.Filled.Shuffle) { play(lib.tracks, shuffle = true) })
            }
        }
    }

    // ---------- Фото ----------
    fun timelineScreen(title: String, photos: List<PhotoItem>, icon: androidx.compose.ui.graphics.vector.ImageVector): Screen.Menu {
        val months = monthGroups(photos)
        return Screen.Menu(
            title = title,
            kind = MenuKind.STATIC,
            entries = months.mapIndexed { i, m ->
                Entry(m.label, filesLabel(m.photos.size), imageUri = m.photos.first().uri, bigThumb = true) {
                    nav.push(Screen.PhotoGrid(title, months, i))
                }
            },
            context = ContextInfo(title, filesLabel(photos.size), icon = icon),
        )
    }

    val photoEntries = buildList {
        when {
            lib == null -> add(Entry("Завантаження…", icon = Icons.Filled.HourglassEmpty))
            !lib.imagesAllowed -> add(needPermission("фото"))
            lib.photos.isEmpty() -> add(Entry("Фото не знайдено", icon = Icons.Filled.Image, onClick = onReload))
            else -> {
                add(Entry("Остання фотографія", icon = Icons.Filled.AccountBox) { nav.push(Screen.PhotoView(lib.photos, 0)) })
                add(Entry("Альбом камери", icon = Icons.Filled.PhotoCamera) {
                    nav.push(timelineScreen("Альбом камери", lib.cameraPhotos, Icons.Filled.PhotoCamera))
                })
                add(Entry("Усі зображення", icon = Icons.Filled.Image) {
                    nav.push(timelineScreen("Усі зображення", lib.photos, Icons.Filled.Image))
                })
                add(Entry("Папки", icon = Icons.Filled.Folder) {
                    nav.push(
                        Screen.Menu(
                            title = "Папки",
                            kind = MenuKind.STATIC,
                            entries = lib.photoBuckets.map { (name, list) ->
                                Entry(name, filesLabel(list.size), imageUri = list.first().uri, bigThumb = true) {
                                    nav.push(timelineScreen(name, list, Icons.Filled.Folder))
                                }
                            },
                            context = ContextInfo("Папки", icon = Icons.Filled.Folder),
                        )
                    )
                })
                add(Entry("Слайд-шоу", icon = Icons.Filled.Slideshow) { nav.push(Screen.PhotoView(lib.photos, 0, autoplay = true)) })
            }
        }
    }

    // ---------- Відео ----------
    val videoEntries = buildList {
        when {
            lib == null -> add(Entry("Завантаження…", icon = Icons.Filled.HourglassEmpty))
            !lib.videoAllowed -> add(needPermission("відео"))
            lib.videos.isEmpty() -> add(Entry("Відео не знайдено", icon = Icons.Filled.VideocamOff, onClick = onReload))
            else -> lib.videos.forEach { v ->
                add(Entry(v.title, formatTime(v.durationMs), imageUri = v.uri, bigThumb = true) { nav.push(Screen.Video(v)) })
            }
        }
    }

    // ---------- Налаштування ----------
    val settingsEntries = listOf(
        Entry("Колір іскор", accent.name, Icons.Filled.AutoAwesome) { settings.cycleAccent() },
        Entry("Еквалайзер", EqPresets.names[settings.eq.coerceIn(0, EqPresets.names.lastIndex)], Icons.Filled.Equalizer) { settings.cycleEq() },
        Entry("Shake control", if (settings.shake) "Увімкнено" else "Вимкнено", Icons.Filled.Vibration) { settings.toggleShake() },
        Entry("Орієнтація екрана", "Портрет / альбомна", Icons.Filled.ScreenRotation, onClick = onToggleOrientation),
        Entry("Оновити медіатеку", "Пересканувати пам'ять", Icons.Filled.Refresh, onClick = onReload),
        Entry("Дозволи", "Системні налаштування", Icons.Filled.Lock, onClick = onOpenAppSettings),
        Entry("Про програму", "Медіа v2 — у стилі Sony Ericsson Satio", Icons.Filled.Info),
    )

    val listOptions = listOf(
        OptionItem("Зараз грає", enabled = player.hasMedia) { openPlayer() },
        OptionItem("Перемішати все", enabled = lib?.tracks?.isNotEmpty() == true) { lib?.let { play(it.tracks, shuffle = true) } },
        OptionItem("Налаштування") { nav.push(Screen.Menu("Налаштування", MenuKind.SETTINGS, context = ContextInfo("Налаштування", icon = Icons.Filled.Settings))) },
        OptionItem("Згорнути") { onMinimize() },
    )

    CompositionLocalProvider(LocalAccent provides accent, LocalSparkle provides sparkle) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = accent.color,
                onPrimary = Color.Black,
                background = Color.Black,
                surface = Color(0xFF111315),
            )
        ) {
            BackHandler(enabled = nav.canPop) { nav.pop() }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    // кожен дотик — «феєрверк» іскор, як у Satio (подію не поглинаємо)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            sparkle.burst(down.position)
                        }
                    }
            ) {
                SparkleField(sparkle)
                AnimatedContent(
                    targetState = nav.current,
                    transitionSpec = {
                        val dir = if (nav.forward) -1 else 1
                        fadeIn(tween(160))
                            .togetherWith(slideOutHorizontally(tween(240)) { it * dir / 2 } + fadeOut(tween(220)))
                    },
                    label = "nav",
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding(),
                ) { screen ->
                    val forward = nav.forward
                    when (screen) {
                        Screen.Root -> RootScreen(
                            forward = forward,
                            onPhoto = { nav.push(Screen.Menu("Фото", MenuKind.PHOTO, context = ContextInfo("Фото", icon = Icons.Filled.PhotoCamera))) },
                            onMusic = { nav.push(Screen.Menu("Музика", MenuKind.MUSIC)) },
                            onVideo = { nav.push(Screen.Menu("Відео", MenuKind.VIDEO, context = ContextInfo("Відео", icon = Icons.Filled.Movie))) },
                            onSettings = {
                                nav.push(Screen.Menu("Налаштування", MenuKind.SETTINGS, context = ContextInfo("Налаштування", icon = Icons.Filled.Settings)))
                            },
                            onExit = onExit,
                        )
                        is Screen.Menu -> {
                            val entries = when (screen.kind) {
                                MenuKind.MUSIC -> musicEntries
                                MenuKind.PHOTO -> photoEntries
                                MenuKind.VIDEO -> videoEntries
                                MenuKind.SETTINGS -> settingsEntries
                                MenuKind.STATIC -> screen.entries
                            }
                            val tabs = if (screen.kind == MenuKind.MUSIC || screen.section != Section.NONE) musicTabs(screen.section) else emptyList()
                            val playAll = screen.playAll
                            ListScreen(
                                screen = screen,
                                entries = entries,
                                tabs = tabs,
                                options = listOptions,
                                forward = forward,
                                onHome = home,
                                onBack = back,
                                onPlayAll = if (playAll != null && playAll.isNotEmpty()) ({ play(playAll) }) else null,
                            )
                        }
                        Screen.Player -> PlayerScreen(
                            player = player,
                            library = lib,
                            settings = settings,
                            onLibrary = { nav.popToMenu() },
                            onBack = back,
                            onMinimize = onMinimize,
                            onToggleOrientation = onToggleOrientation,
                        )
                        is Screen.PhotoGrid -> PhotoGridScreen(
                            screen = screen,
                            forward = forward,
                            onHome = home,
                            onBack = back,
                            onOpen = { photos, index, autoplay -> nav.push(Screen.PhotoView(photos, index, autoplay)) },
                        )
                        is Screen.PhotoView -> PhotoViewerScreen(screen, onBack = back)
                        is Screen.Video -> VideoScreen(screen.video, player)
                    }
                }
            }
        }
    }
}

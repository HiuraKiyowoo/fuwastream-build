package com.fuwanime.ui.source

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.fuwanime.data.Anime
import com.fuwanime.data.source.SourceDetail
import com.fuwanime.data.source.SourceEngine
import com.fuwanime.data.source.SourceEpisode
import com.fuwanime.data.source.SourceHome
import com.fuwanime.data.source.SourceItem
import com.fuwanime.data.source.SourcePack
import com.fuwanime.ui.components.ListCardShape
import com.fuwanime.ui.components.NetImage
import com.fuwanime.ui.components.PosterRow
import com.fuwanime.ui.components.SectionHeader
import com.fuwanime.ui.home.HeroPager
import com.fuwanime.ui.home.HomeTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Hasil pemutaran: URL langsung (ExoPlayer) dan/atau halaman web (cadangan). */
private data class Play(
    val url: String?,
    val headers: Map<String, String> = emptyMap(),
    val web: String? = null,
    val judul: String = "",
    /** Alasan stream gagal diambil, ditampilkan di layar pemutar. */
    val catatan: String? = null,
)

/**
 * Beranda + detail + pemutar untuk sumber non-anime (mis. Hentai).
 *
 * Sengaja memakai komponen beranda/detail Anime ([HeroPager], [SectionHeader], [PosterRow],
 * [NetImage], header 280dp + poster 116dp, baris episode 124x70) supaya kategori lain mengikuti
 * standar visual yang sama; yang berbeda hanya nama section dan isi datanya.
 */
@Composable
fun SourceHomeScreen(
    pack: SourcePack,
    switch: SourceSwitchState,
    listState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    onSearch: () -> Unit = {},
    onSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val engine = remember(pack.id) { SourceEngine(pack) }
    val scope = rememberCoroutineScope()

    var home by remember { mutableStateOf<SourceHome?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var bukaSlug by remember { mutableStateOf<String?>(null) }
    var play by remember { mutableStateOf<Play?>(null) }

    LaunchedEffect(pack.id) {
        loading = true
        error = null
        runCatching { withContext(Dispatchers.IO) { engine.home() } }
            .onSuccess { home = it }
            .onFailure { error = it.message ?: "Gagal memuat beranda" }
        loading = false
    }

    // Pemilih sumber: sembunyi saat menurun, muncul saat menaik, selalu muncul di posisi teratas.
    val nested = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    if (available.y < -6f) switch.visible = false
                    else if (available.y > 6f) switch.visible = true
                }
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (i, o) -> if (i == 0 && o <= 4) switch.visible = true }
    }

    val putar: (SourceEpisode, String) -> Unit = { ep, judul ->
        scope.launch {
            val hasil = withContext(Dispatchers.IO) {
                val stream = runCatching { engine.streamUrl(ep.slug) }.getOrNull()
                if (stream != null) {
                    Play(stream.first, stream.second, judul = judul)
                } else {
                    Play(
                        url = null,
                        web = runCatching { engine.playPage(ep.slug) }.getOrNull(),
                        judul = judul,
                        catatan = engine.pesanGagal,
                    )
                }
            }
            play = hasil
        }
    }

    // Tombol back: pemutar -> detail, detail -> beranda. Tidak keluar aplikasi.
    BackHandler(enabled = play != null || bukaSlug != null) {
        if (play != null) play = null else bukaSlug = null
    }

    val layar = when {
        play != null -> "putar"
        bukaSlug != null -> "detail"
        else -> "beranda"
    }

    Crossfade(targetState = layar, animationSpec = tween(220), label = "sumber") { tujuan ->
        Box(modifier.fillMaxSize()) {
            when (tujuan) {
                "putar" -> play?.let { SourcePlayer(it, onBack = { play = null }) }

                "detail" -> bukaSlug?.let { slug ->
                    SourceDetailScreen(
                        engine = engine,
                        pack = pack,
                        slug = slug,
                        onBack = { bukaSlug = null },
                        onPlay = { ep, judul -> putar(ep, judul) },
                        onOpen = { bukaSlug = it },
                        onSearch = onSearch,
                        onSettings = onSettings,
                    )
                }

                else -> Column(Modifier.fillMaxSize()) {
                HomeTopBar(solid = false, syncing = false, onSearch = onSearch, onSettings = onSettings)
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().nestedScroll(nested),
                    contentPadding = PaddingValues(bottom = 96.dp),
                ) {
                    val isi = home
                    if (isi != null && isi.hero.isNotEmpty()) {
                        item("hero") {
                            HeroPager(
                                items = isi.hero.map { it.asAnime() },
                                favoriteIds = emptySet(),
                                onToggleFavorite = {},
                                onOpen = { a -> bukaSlug = a.id },
                            )
                        }
                    }
                    if (loading) {
                        item("muat") {
                            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    isi?.sections?.forEach { section ->
                        item("judul-${section.title}") { SectionHeader(title = section.title) }
                        item("baris-${section.title}") {
                            PosterRow(
                                items = section.items.map { it.asAnime() },
                                loading = false,
                                onClick = { a -> bukaSlug = a.id },
                                origin = "src-" + pack.id + "-" + section.title,
                            )
                        }
                    }
                    if (error != null) {
                        item("galat") {
                            Column(
                                Modifier.fillMaxWidth().padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(error ?: "", style = MaterialTheme.typography.bodyMedium)
                                TextButton(onClick = {
                                    error = null
                                    loading = true
                                    scope.launch {
                                        runCatching { withContext(Dispatchers.IO) { engine.home() } }
                                            .onSuccess { home = it }
                                            .onFailure { error = it.message }
                                        loading = false
                                    }
                                }) { Text("Coba lagi") }
                            }
                        }
                    }
                    if (!loading && error == null && isi?.sections.isNullOrEmpty()) {
                        item("kosong") {
                            Text(
                                "Belum ada yang bisa ditampilkan dari ${pack.name}.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(20.dp),
                            )
                        }
                    }
                }
                }
            }
        }
    }
}

/**
 * Detail bergaya layar Anime: backdrop 280dp, poster 116dp (2:3) menumpuk, judul headline,
 * satu baris meta, sinopsis, lalu daftar episode 124x70. Untuk judul tunggal dipakai satu tombol.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SourceDetailScreen(
    engine: SourceEngine,
    pack: SourcePack,
    slug: String,
    onBack: () -> Unit,
    onPlay: (SourceEpisode, String) -> Unit,
    onOpen: (String) -> Unit,
    onSearch: () -> Unit = {},
    onSettings: () -> Unit = {},
) {
    var detail by remember(slug) { mutableStateOf<SourceDetail?>(null) }
    var loading by remember(slug) { mutableStateOf(true) }
    var error by remember(slug) { mutableStateOf<String?>(null) }

    LaunchedEffect(slug) {
        loading = true
        error = null
        runCatching { withContext(Dispatchers.IO) { engine.detail(slug) } }
            .onSuccess { detail = it }
            .onFailure { error = it.message ?: "Gagal memuat detail" }
        loading = false
    }

    val d = detail
    Column(Modifier.fillMaxSize()) {
        // Bar atas sama seperti layar Anime: merek + cari + setelan, dengan tombol kembali.
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) { Text("‹") }
            Text(
                "Kahoon",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onSearch) {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = "Cari",
                )
            }
            IconButton(onClick = onSettings) {
                Icon(
                    Icons.Rounded.Settings,
                    contentDescription = "Setelan",
                )
            }
        }
    Box(Modifier.fillMaxSize()) {
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            d == null -> Column(Modifier.fillMaxSize().padding(20.dp)) {
                Text(error ?: "Data tidak tersedia", style = MaterialTheme.typography.bodyMedium)
            }

            else -> LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 96.dp),
            ) {
                item("kepala") { DetailHeader(d) }

                if (d.synopsis.isNotBlank()) {
                    item("sinopsis") {
                        Text(
                            d.synopsis,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        )
                    }
                }

                if (d.items.size == 1) {
                    item("putar") {
                        Button(
                            onClick = { onPlay(d.items.first(), d.title) },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                        ) { Text(d.items.first().label) }
                    }
                } else {
                    item("label") { SectionHeader(title = pack.itemLabel) }
                    items(d.items, key = { it.slug }) { ep ->
                        EpisodeRowSource(d, ep) { onPlay(ep, d.title) }
                    }
                }

                if (d.related.isNotEmpty()) {
                    item("terkait-judul") { SectionHeader(title = "Series terkait") }
                    item("terkait-baris") {
                        PosterRow(
                            items = d.related.map { it.asAnime() },
                            loading = false,
                            onClick = { a -> onOpen(a.id) },
                            origin = "src-" + pack.id + "-terkait",
                        )
                    }
                }
            }
        }
    }
    }
}

/** Kepala detail: sama seperti layar Anime (backdrop + poster menumpuk + judul + meta). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailHeader(d: SourceDetail) {
    val bg = MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxWidth()) {
        if (d.poster.isNotBlank()) {
            NetImage(
                d.poster,
                Modifier.fillMaxWidth().height(280.dp),
                d.title,
                ContentScale.Crop,
            )
            Box(
                Modifier
                    .matchParentSize()
                    .background(Brush.verticalGradient(0f to Color.Transparent, 0.75f to bg, 1f to bg)),
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 190.dp, start = 20.dp, end = 20.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            if (d.poster.isNotBlank()) {
                NetImage(
                    d.poster,
                    Modifier
                        .width(116.dp)
                        .aspectRatio(2f / 3f)
                        .shadow(24.dp, MaterialTheme.shapes.medium)
                        .clip(MaterialTheme.shapes.medium),
                    d.title,
                    ContentScale.Crop,
                )
                Spacer(Modifier.width(16.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    d.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    metaBaris(d),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
                if (d.tags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 8.dp),
                    ) {
                        d.tags.forEach { tag ->
                            Text(
                                tag,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Satu baris episode: thumbnail poster beranda (124x70) + judul + subjudul, seperti EpisodeRow Anime. */
@Composable
private fun EpisodeRowSource(d: SourceDetail, ep: SourceEpisode, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(124.dp).height(70.dp).clip(RoundedCornerShape(10.dp))) {
            if (d.poster.isNotBlank()) {
                NetImage(d.poster, Modifier.fillMaxSize(), null, ContentScale.Crop)
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(ep.label, style = MaterialTheme.typography.titleSmall)
            if (d.title.isNotBlank()) {
                Text(
                    d.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text("Putar", style = MaterialTheme.typography.labelMedium)
    }
}

/** Baris meta tunggal: kategori · jumlah episode · rilis. */
private fun metaBaris(d: SourceDetail): String {
    val bagian = ArrayList<String>()
    if (d.tags.isNotEmpty()) bagian += d.tags.take(3).joinToString(" · ")
    d.chips.firstOrNull { it.label == "Status" }?.let { bagian += it.value }
    d.chips.firstOrNull { it.label == "Episode" }?.let { bagian += "${it.value} episode" }
    d.chips.firstOrNull { it.label == "Rilis" }?.let { bagian += it.value }
    return bagian.filter { it.isNotBlank() }.joinToString(" · ")
}

private fun SourceItem.asAnime() = Anime(id = slug, title = title, poster = poster)

/** Pemutar: pengalaman sama dengan Anime (judul + kembali di atas, kontrol bawaan player). */
@Composable
private fun SourcePlayer(play: Play, onBack: () -> Unit) {
    var pakaiWeb by remember(play.url, play.web) { mutableStateOf(play.url == null) }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when {
            pakaiWeb && play.web != null -> WebPlayer(play.web)
            play.url != null -> ExoPlayerBox(play) { if (play.web != null) pakaiWeb = true }
            else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Stream tidak tersedia", color = Color.White)
                    if (!play.catatan.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            play.catatan!!,
                            color = Color.White.copy(alpha = 0.75f),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 24.dp),
                        )
                    }
                }
            }
        }
        // Bar atas bergaya pemutar Anime: gradien + kembali + judul.
        Row(
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)))
                .padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) { Text("‹ Kembali", color = Color.White) }
            Text(
                play.judul,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ExoPlayerBox(play: Play, onGagal: () -> Unit) {
    val ctx = LocalContext.current
    var gagal by remember(play.url) { mutableStateOf(false) }
    val player = remember(play.url) {
        val ds = DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(play.headers)
            .setAllowCrossProtocolRedirects(true)
        ExoPlayer.Builder(ctx)
            .setMediaSourceFactory(DefaultMediaSourceFactory(ds))
            .build()
    }
    LaunchedEffect(play.url) {
        player.setMediaItem(MediaItem.fromUri(play.url!!))
        player.prepare()
        player.playWhenReady = true
    }
    DisposableEffect(Unit) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                gagal = true
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { v ->
                PlayerView(v).apply {
                    this.player = player
                    useController = true
                    controllerShowTimeoutMs = 3500
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        if (gagal) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Pemutar aplikasi ditolak sumber", color = Color.White)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onGagal) { Text("Pakai pemutar web") }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebPlayer(url: String) {
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.userAgentString = "Mozilla/5.0 (Linux; Android 14; SM-A536E) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
                webViewClient = WebViewClient()
                loadUrl(url)
            }
        },
        modifier = Modifier.fillMaxSize(),
    )
}

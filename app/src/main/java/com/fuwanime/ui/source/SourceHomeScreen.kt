package com.fuwanime.ui.source

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.geometry.Offset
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Hasil pemutaran: URL langsung (ExoPlayer) dan/atau halaman web (cadangan). */
private data class Play(
    val url: String?,
    val headers: Map<String, String> = emptyMap(),
    val web: String? = null,
)

/**
 * Beranda sumber (mis. Hentai): hero + section, memakai komponen yang sama dengan beranda anime
 * ([SectionHeader], [PosterRow], [ListCardShape]) supaya bahasanya konsisten.
 */
@Composable
fun SourceHomeScreen(
    pack: SourcePack,
    switch: SourceSwitchState,
    modifier: Modifier = Modifier,
) {
    val engine = remember(pack.id) { SourceEngine(pack) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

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

    val putar: (SourceEpisode) -> Unit = { ep ->
        scope.launch {
            val hasil = withContext(Dispatchers.IO) {
                val stream = runCatching { engine.streamUrl(ep.slug) }.getOrNull()
                if (stream != null) Play(stream.first, stream.second)
                else Play(null, web = runCatching { engine.playPage(ep.slug) }.getOrNull())
            }
            play = hasil
        }
    }

    // Tombol back: dari pemutar ke detail, dari detail ke beranda — bukan keluar aplikasi.
    BackHandler(enabled = play != null || bukaSlug != null) {
        if (play != null) play = null else bukaSlug = null
    }

    Box(modifier.fillMaxSize()) {
        val sekarang = play
        val slug = bukaSlug
        when {
            sekarang != null -> SourcePlayer(sekarang, onBack = { play = null })

            slug != null -> SourceDetailScreen(
                engine = engine,
                pack = pack,
                slug = slug,
                onBack = { bukaSlug = null },
                onPlay = putar,
                onOpen = { bukaSlug = it },
            )

            else -> LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().nestedScroll(nested),
                contentPadding = PaddingValues(bottom = 96.dp),
            ) {
                val isi = home
                if (isi != null && isi.hero.isNotEmpty()) {
                    item("hero") { HeroRow(isi.hero) { bukaSlug = it.slug } }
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

/** Hero 16:9: satu kartu besar per layar, geser mendatar. */
@Composable
private fun HeroRow(items: List<SourceItem>, onClick: (SourceItem) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(items, key = { it.slug }) { item ->
            Box(
                Modifier
                    .width(300.dp)
                    .height(169.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onClick(item) },
            ) {
                // Banner 16:9 memakai poster yang ada: versi penuh sebagai latar, versi kecil sebagai kartu.
                NetImage(item.poster, Modifier.fillMaxSize(), item.title, ContentScale.Crop)
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.15f), Color.Black.copy(alpha = 0.86f)),
                            ),
                        ),
                )
                Row(
                    Modifier.align(Alignment.BottomStart).padding(12.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    if (item.poster.isNotBlank()) {
                        NetImage(
                            item.poster,
                            Modifier.width(46.dp).height(69.dp).clip(RoundedCornerShape(6.dp)),
                            item.title,
                            ContentScale.Crop,
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Column(Modifier.weight(1f, fill = false)) {
                        Text(
                            item.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (item.tags.isNotEmpty()) {
                            Text(
                                item.tags.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.82f),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Layar detail: satu sistem UI untuk semua kategori.
 * Yang berbeda hanya isi chip dan daftar item — seri menampilkan episode, judul tunggal satu tombol.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SourceDetailScreen(
    engine: SourceEngine,
    pack: SourcePack,
    slug: String,
    onBack: () -> Unit,
    onPlay: (SourceEpisode) -> Unit,
    onOpen: (String) -> Unit,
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

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) { Text("‹ Kembali") }
            Text(
                detail?.title ?: pack.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        val d = detail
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
                item("kepala") {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        if (d.poster.isNotBlank()) {
                            NetImage(
                                d.poster,
                                Modifier.width(120.dp).height(180.dp).clip(ListCardShape),
                                d.title,
                                ContentScale.Crop,
                            )
                        }
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(
                                d.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                d.chips.forEach { chip ->
                                    Text(
                                        "${chip.label}: ${chip.value}",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                            if (d.tags.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                            Spacer(Modifier.height(8.dp))
                            Text(
                                pack.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                if (d.synopsis.isNotBlank()) {
                    item("sinopsis") {
                        Text(
                            d.synopsis,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }

                if (d.items.size == 1) {
                    item("putar") {
                        Button(
                            onClick = { onPlay(d.items.first()) },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        ) { Text(d.items.first().label) }
                    }
                } else {
                    item("label") {
                        SectionHeader(title = pack.itemLabel)
                    }
                    items(d.items, key = { it.slug }) { ep ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onPlay(ep) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Poster episode memakai poster beranda (situs tidak menyediakan thumbnail per episode).
                            if (d.poster.isNotBlank()) {
                                NetImage(
                                    d.poster,
                                    Modifier.width(48.dp).height(72.dp).clip(ListCardShape),
                                    ep.label,
                                    ContentScale.Crop,
                                )
                                Spacer(Modifier.width(12.dp))
                            }
                            Text(
                                ep.label,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                            )
                            Text("Putar", style = MaterialTheme.typography.labelMedium)
                        }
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

private fun SourceItem.asAnime() = Anime(id = slug, title = title, poster = poster)

/** Pemutar: HLS langsung; kalau CDN menolak, tawarkan pemutar web (iframe situs). */
@Composable
private fun SourcePlayer(play: Play, onBack: () -> Unit) {
    // URL langsung gagal (CDN menolak) -> tawarkan iframe situs dalam WebView.
    var pakaiWeb by remember(play.url, play.web) { mutableStateOf(play.url == null) }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when {
            pakaiWeb && play.web != null -> WebPlayer(play.web)
            play.url != null -> ExoPlayerBox(play) { if (play.web != null) pakaiWeb = true }
            else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Stream tidak tersedia", color = Color.White)
            }
        }
        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart).padding(8.dp)) {
            Text("‹ Kembali", color = Color.White)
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
            factory = { PlayerView(it).apply { this.player = player } },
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

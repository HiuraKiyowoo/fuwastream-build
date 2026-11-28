package com.fuwanime.ui.source

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.snapshotFlow
import com.fuwanime.data.Anime
import com.fuwanime.data.source.SourceDetail
import com.fuwanime.data.source.SourceEngine
import com.fuwanime.data.source.SourceItem
import com.fuwanime.data.source.SourcePack
import com.fuwanime.ui.components.ListCardShape
import com.fuwanime.ui.components.NetImage
import com.fuwanime.ui.components.PosterRow
import com.fuwanime.ui.components.SectionHeader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.media3.common.MediaItem
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.runtime.DisposableEffect

/**
 * Beranda sumber non-anime (mis. Hentai). Memakai komponen yang sama dengan beranda anime
 * ([SectionHeader], [PosterRow], [ListCardShape]) supaya tampilannya identik; yang berbeda
 * hanya nama section dan datanya. Digerbangi setelan 18+ di pemanggil.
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

    var loading by remember { mutableStateOf(true) }
    var items by remember { mutableStateOf<List<SourceItem>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var detail by remember { mutableStateOf<SourceDetail?>(null) }
    var playing by remember { mutableStateOf<Pair<String, Map<String, String>>?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(pack.id) {
        loading = true; error = null
        runCatching { withContext(Dispatchers.IO) { engine.list(1) } }
            .onSuccess { items = it }
            .onFailure { error = it.message ?: "Gagal memuat" }
        loading = false
    }

    // Sembunyikan pemilih saat menurun, munculkan saat menaik; kembali ke atas = selalu muncul.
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

    Box(modifier.fillMaxSize()) {
        val current = playing
        val open = detail
        when {
            current != null -> SourcePlayer(current.first, current.second, onBack = { playing = null })

            open != null -> Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { detail = null }) { Text("‹ Kembali") }
                    Text(
                        open.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                }
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize().nestedScroll(nested)) {
                    item("info") {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                            if (open.poster.isNotBlank()) {
                                NetImage(
                                    open.poster,
                                    Modifier.width(110.dp).height(165.dp).clip(ListCardShape),
                                    open.title,
                                )
                            }
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(open.synopsis, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    items(open.episodes, key = { it.slug }) { ep ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable {
                                    if (busy) return@clickable
                                    busy = true
                                    // Ambil URL bertanda tangan di luar main thread.
                                    scope.launch {
                                        val url = withContext(Dispatchers.IO) {
                                            runCatching { engine.streamUrl(ep.slug) }.getOrNull()
                                        }
                                        busy = false
                                        if (url != null) playing = url to engine.streamHeaders()
                                    }
                                }
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                        ) {
                            Text(ep.label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }

            else -> LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().nestedScroll(nested),
                contentPadding = PaddingValues(bottom = 96.dp),
            ) {
                item("judul") {
                    SectionHeader(title = pack.name)
                }
                item("baris") {
                    PosterRow(
                        items = items.map { it.asAnime() },
                        loading = loading,
                        onClick = { a ->
                            detail = null; busy = true
                            scope.launch {
                                val d = withContext(Dispatchers.IO) {
                                    runCatching { engine.detail(a.id) }.getOrNull()
                                }
                                busy = false
                                detail = d
                            }
                        },
                        origin = "src-" + pack.id,
                    )
                }
                if (error != null) {
                    item("galat") {
                        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(error ?: "", style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = {
                                error = null; loading = true
                                scope.launch {
                                    runCatching { withContext(Dispatchers.IO) { engine.list(1) } }
                                        .onSuccess { items = it }.onFailure { error = it.message }
                                    loading = false
                                }
                            }) { Text("Coba lagi") }
                        }
                    }
                }
            }
        }
    }
}

private fun SourceItem.asAnime() = Anime(id = slug, title = title, poster = poster)

/** Pemutar minimal dengan header CDN (Referer) — tanpa WebView, langsung HLS. */
@Composable
private fun SourcePlayer(url: String, headers: Map<String, String>, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val player = remember(url) {
        val ds = DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(headers)
            .setAllowCrossProtocolRedirects(true)
        ExoPlayer.Builder(ctx)
            .setMediaSourceFactory(DefaultMediaSourceFactory(ds))
            .build()
    }
    LaunchedEffect(url) {
        player.setMediaItem(MediaItem.fromUri(url))
        player.prepare()
        player.playWhenReady = true
    }
    DisposableEffect(Unit) { onDispose { player.release() } }

    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)) {
        AndroidView(
            factory = { PlayerView(it).apply { this.player = player } },
            modifier = Modifier.fillMaxSize(),
        )
        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart).padding(8.dp)) {
            Text("‹ Kembali", color = androidx.compose.ui.graphics.Color.White)
        }
    }
}
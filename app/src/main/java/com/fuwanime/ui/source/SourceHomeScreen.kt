package com.fuwanime.ui.source

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.FilledTonalIconButton
import com.fuwanime.ui.components.AddToListDialog
import androidx.compose.foundation.BorderStroke
import com.fuwanime.data.source.SourceGenre
import com.fuwanime.data.source.SourceNotice
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton as M3TextButton
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.toArgb
import androidx.palette.graphics.Palette
import com.fuwanime.ui.detail.lighten
import com.fuwanime.ui.detail.onColorFor
import com.fuwanime.ui.detail.posterTint
import com.fuwanime.util.loadBitmap
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.alpha
import com.fuwanime.FuwaApp
import com.fuwanime.data.Episode
import com.fuwanime.data.local.WatchHistoryEntity
import com.fuwanime.util.remainingLabel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.fuwanime.data.source.SourceGateway
import com.fuwanime.data.source.SourceRegistry
import com.fuwanime.data.source.SourceEngine
import com.fuwanime.data.source.SourceEpisode
import com.fuwanime.data.source.SourceHome
import com.fuwanime.data.source.SourceItem
import com.fuwanime.data.source.SourcePack
import com.fuwanime.data.source.SourceSection
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Slider
import com.fuwanime.ui.components.HeroCardShape
import com.fuwanime.ui.components.SkeletonBox
import kotlinx.coroutines.delay
import kotlin.math.abs
import com.fuwanime.ui.components.LocalNavBarPadding
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.windowInsetsTopHeight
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
internal data class Play(
    val url: String?,
    val headers: Map<String, String> = emptyMap(),
    val web: String? = null,
    val judul: String = "",
    /** Alasan stream gagal diambil, ditampilkan di layar pemutar. */
    val catatan: String? = null,
    // Konteks histori: supaya pemutar bisa menyimpan progres dan detail bisa "Lanjut ...".
    val episodeId: String = "",
    val episodeLabel: String = "",
    val seriId: String = "",
    val seriJudul: String = "",
    val poster: String = "",
    /** Label server/CDN yang sedang diputar (ditampilkan di bar atas pemutar). */
    val serverLabel: String = "",
    /** Semua server dari /playback, untuk pemilih kualitas. */
    val varian: List<com.fuwanime.data.source.SourceServer> = emptyList(),
    val lanjutMs: Long = 0,
    val prevId: String? = null,
    val nextId: String? = null,
    val daftarEp: List<Pair<String, String>> = emptyList(),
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
    /** "beranda" | "detail" | "putar" — dipakai induk untuk menyembunyikan switcher. */
    onLayar: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val konteks = LocalContext.current
    val engine: SourceGateway = remember(pack.id) { SourceRegistry(konteks).gerbang(pack) }
    val scope = rememberCoroutineScope()

    var home by remember { mutableStateOf<SourceHome?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var bukaSlug by remember { mutableStateOf<String?>(null) }
    var lihatSemua by remember { mutableStateOf<SourceSection?>(null) }
    var play by remember { mutableStateOf<Play?>(null) }
    var jelajah by remember { mutableStateOf(false) }
    var notifikasi by remember { mutableStateOf<List<SourceNotice>>(emptyList()) }
    var dialogNotif by remember { mutableStateOf(false) }
    LaunchedEffect(pack.id) {
        notifikasi = withContext(Dispatchers.IO) { runCatching { engine.notifications() }.getOrDefault(emptyList()) }
    }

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

    val putar: (SourceEpisode, String, String) -> Unit = { ep, judul, poster ->
        val kunci = ep.id.ifBlank { ep.slug }
        scope.launch {
            val hasil = withContext(Dispatchers.IO) {
                val seriId = "src:" + pack.id + ":" + (bukaSlug ?: "")
                val pb = runCatching { engine.playback(kunci) }.getOrNull()
                if (pb != null && pb.servers.isNotEmpty()) {
                    val utama = pb.servers.first()
                    Play(
                        utama.url, engine.streamHeaders(), judul = judul,
                        episodeId = kunci, episodeLabel = ep.label,
                        seriId = seriId, seriJudul = judul, poster = poster,
                        serverLabel = utama.name.ifBlank { utama.url.substringAfter("://", utama.url).substringBefore('/') },
                        varian = pb.servers,
                        lanjutMs = pb.resumeMs,
                        prevId = pb.prevId,
                        nextId = pb.nextId,
                        daftarEp = pb.episodes,
                    )
                } else {
                    val stream = runCatching { engine.streamUrl(kunci) }.getOrNull()
                    if (stream != null) {
                        Play(
                            stream.first, stream.second, judul = judul,
                            episodeId = kunci, episodeLabel = ep.label,
                            seriId = seriId, seriJudul = judul, poster = poster,
                            serverLabel = stream.first.substringAfter("://", stream.first).substringBefore('/'),
                        )
                    } else {
                        Play(
                            url = null,
                            web = runCatching { engine.playPage(kunci) }.getOrNull(),
                            judul = judul,
                            catatan = engine.pesanGagal,
                            episodeId = kunci, episodeLabel = ep.label,
                            seriId = seriId, seriJudul = judul, poster = poster,
                        )
                    }
                }
            }
            play = hasil
        }
    }

    // Lompat episode dari dalam pemutar: id episode dari /playback, label dicari di daftar.
    val pindahEpisode: (String) -> Unit = { id ->
        val sekarang = play
        if (sekarang != null) {
            val label = sekarang.daftarEp.firstOrNull { it.first == id }?.second ?: sekarang.episodeLabel
            putar(
                SourceEpisode(id = id, slug = id, label = label),
                sekarang.seriJudul.ifBlank { sekarang.judul },
                sekarang.poster,
            )
        }
    }

    // Tombol back: pemutar -> detail, detail -> beranda. Tidak keluar aplikasi.
    BackHandler(enabled = play != null || bukaSlug != null || lihatSemua != null || jelajah) {
        when {
            play != null -> play = null
            bukaSlug != null -> bukaSlug = null
            lihatSemua != null -> lihatSemua = null
            else -> jelajah = false
        }
    }

    val layar = when {
        play != null -> "putar"
        bukaSlug != null -> "detail"
        lihatSemua != null -> "semua"
        jelajah -> "jelajah"
        else -> "beranda"
    }

    LaunchedEffect(layar) { onLayar(layar) }

    // Sama seperti beranda Anime: bar baru jadi tonal setelah hero tergeser sekitar 60%.
    val kepadatan = LocalDensity.current
    val ambangPadat = with(kepadatan) { 260.dp.toPx() * 0.6f }
    val padat by remember(ambangPadat) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > ambangPadat
        }
    }

    Crossfade(targetState = layar, animationSpec = tween(220), label = "sumber") { tujuan ->
        Box(modifier.fillMaxSize()) {
            when (tujuan) {
                "putar" -> {
                    val p = play
                    if (p != null) {
                        val ctxP = LocalContext.current
                        val library = remember { (ctxP.applicationContext as FuwaApp).container.libraryRepository }
                        val simpanScope = rememberCoroutineScope()
                        SourcePlayer(
                            p,
                            onBack = { play = null },
                            onProgress = { pos, dur ->
                                if (p.episodeId.isNotBlank() && dur > 0) {
                                    val a = Anime(
                                        id = p.seriId,
                                        title = p.seriJudul.ifBlank { p.judul },
                                        poster = p.poster,
                                        cover = p.poster,
                                    )
                                    val e = Episode(
                                        id = p.episodeId,
                                        number = p.episodeLabel,
                                        title = p.episodeLabel,
                                        thumbnail = p.poster,
                                    )
                                    simpanScope.launch { library.saveProgress(a, e, pos, dur) }
                                }
                            },
                        )
                    }
                }

                "jelajah" -> SourceExploreScreen(
                    engine = engine,
                    onBack = { jelajah = false },
                    onOpen = { slug -> jelajah = false; bukaSlug = slug },
                    onSearch = onSearch,
                    onSettings = onSettings,
                )

                "semua" -> {
                    val bagian = lihatSemua
                    if (bagian != null)
                    SectionListScreen(
                        judul = bagian.title,
                        items = bagian.items,
                        engine = engine,
                        seksi = bagian,
                        onBack = { lihatSemua = null },
                        onOpen = { bukaSlug = it },
                        onSearch = onSearch,
                        onSettings = onSettings,
                    )
                }

                "detail" -> {
                    val slug = bukaSlug
                    if (slug != null) {
                    val itemKartu = (home?.hero.orEmpty() + home?.sections.orEmpty().flatMap { it.items })
                        .firstOrNull { it.id == slug || it.slug == slug || slug.startsWith(it.slug) }
                    SourceDetailScreen(
                        engine = engine,
                        pack = pack,
                        slug = slug,
                        onBack = { bukaSlug = null },
                        onPlay = { ep, judul, poster -> putar(ep, judul, poster) },
                        onOpen = { bukaSlug = it },
                        onSearch = onSearch,
                        onSettings = onSettings,
                        posterAwal = itemKartu?.poster.orEmpty(),
                        tagKartu = itemKartu?.tags.orEmpty(),
                    )
                    }
                }

                else -> Box(Modifier.fillMaxSize()) {
                if (dialogNotif) {
                    AlertDialog(
                        onDismissRequest = { dialogNotif = false },
                        title = { Text("Notifikasi sumber") },
                        text = {
                            Column(Modifier.verticalScroll(rememberScrollState())) {
                                notifikasi.forEach { n ->
                                    Text(n.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    if (n.body.isNotBlank()) {
                                        Text(
                                            n.body,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
                                        )
                                    }
                                }
                            }
                        },
                        confirmButton = { M3TextButton(onClick = { dialogNotif = false }) { Text("Tutup") } },
                    )
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().nestedScroll(nested),
                    contentPadding = PaddingValues(bottom = 24.dp + LocalNavBarPadding.current),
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
                    } else if (!loading && isi != null) {
                        // Hero kosong tetap menyisakan ruang untuk bar atas (sama seperti Anime).
                        item("ruang-atas") {
                            Spacer(
                                Modifier
                                    .windowInsetsTopHeight(androidx.compose.foundation.layout.WindowInsets.statusBars)
                                    .height(72.dp),
                            )
                        }
                    }
                    item("aksi-jelajah") {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                "Jelajah",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.primary)
                                    .clickable { jelajah = true }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                            Text(
                                "Genre",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .clickable { jelajah = true }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                            if (notifikasi.isNotEmpty()) {
                                Text(
                                    "Notifikasi ${notifikasi.size}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(MaterialTheme.colorScheme.tertiaryContainer)
                                        .clickable { dialogNotif = true }
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                    if (isi == null || (loading && isi.sections.isEmpty())) {
                        // Skeleton seperti beranda Anime: hero + dua baris kartu.
                        item("kerangka-hero") {
                            Column(
                                Modifier.padding(
                                    top = androidx.compose.foundation.layout.WindowInsets.statusBars
                                        .asPaddingValues().calculateTopPadding() + 64.dp,
                                    start = 20.dp,
                                    end = 20.dp,
                                ),
                            ) {
                                SkeletonBox(
                                    Modifier.fillMaxWidth().height(260.dp),
                                    com.fuwanime.ui.components.HeroCardShape,
                                )
                            }
                        }
                        repeat(2) { baris ->
                            item("kerangka-judul-$baris") {
                                Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                                    SkeletonBox(Modifier.fillMaxWidth(0.4f).height(18.dp))
                                }
                            }
                            item("kerangka-baris-$baris") {
                                PosterRow(
                                    items = emptyList(),
                                    loading = true,
                                    onClick = {},
                                    origin = null,
                                )
                            }
                        }
                    }
                    isi?.sections?.forEachIndexed { indeks, section ->
                        // Ritme yang sama dengan Section() di beranda Anime:
                        // 24dp dari section sebelumnya, header, 12dp, lalu baris kartu.
                        val ket = section.items.associate { it.id.ifBlank { it.slug } to keterangan(it) }
                        item("section-$indeks-${section.title}") {
                            Column(Modifier.padding(top = 24.dp)) {
                                SectionHeader(
                                    title = section.title,
                                    subtitle = jumlahKartu(section.items.size),
                                    onSeeAll = { lihatSemua = section },
                                )
                                androidx.compose.foundation.layout.Spacer(Modifier.height(12.dp))
                                val badge = section.items.associate { it.id.ifBlank { it.slug } to labelBadge(it) }
                                val baru = section.items.filter { it.tags.any { t -> t.equals("BARU", true) } }
                                    .map { it.id.ifBlank { it.slug } }.toSet()
                                PosterRow(
                                    items = section.items.map { it.asAnime() },
                                    loading = false,
                                    onClick = { a -> bukaSlug = a.id },
                                    caption = { a -> ket[a.id] },
                                    badge = { a -> badge[a.id] },
                                    isNew = { a -> a.id in baru },
                                    origin = "src-" + pack.id + "-" + section.title,
                                )
                            }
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
                // Bar atas menumpuk di atas daftar; HeroPager sudah punya jarak untuk status bar + bar ini.
                HomeTopBar(solid = padat, syncing = false, onSearch = onSearch, onSettings = onSettings)
                }
            }
        }
    }
}

/** Daftar penuh satu section ("Lihat semua"), tetap memakai bar atas & gaya Anime. */
@Composable
private fun SectionListScreen(
    judul: String,
    items: List<SourceItem>,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    engine: SourceGateway? = null,
    seksi: SourceSection? = null,
) {
    // "Lihat semua" di app asli memakai see_all + see_all_list, mis. /anime?list=latest atau
    // /comic?list=popular — bukan cuma 10 kartu dari beranda. Kalau paket mendukung, halaman
    // berikutnya dimuat saat daftar hampir habis.
    val bisaHalaman = engine != null && seksi != null && seksi.seeAll.isNotBlank()
    var daftar by remember(items) { mutableStateOf(items) }
    var halaman by remember(items) { mutableIntStateOf(1) }
    var memuat by remember(items) { mutableStateOf(false) }
    var habis by remember(items) { mutableStateOf(!bisaHalaman || items.size < 24) }
    val listState = rememberLazyListState()
    LaunchedEffect(seksi?.id) {
        if (!bisaHalaman) return@LaunchedEffect
        memuat = true
        val hasil = withContext(Dispatchers.IO) {
            runCatching { engine!!.catalogList(seksi!!.seeAll, seksi.seeAllList, 1) }.getOrDefault(emptyList())
        }
        if (hasil.isNotEmpty()) {
            daftar = hasil
            habis = hasil.size < 24
        }
        memuat = false
    }
    val dekatAkhir by remember {
        derivedStateOf {
            val terakhir = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            daftar.isNotEmpty() && terakhir >= daftar.size - 6
        }
    }
    LaunchedEffect(dekatAkhir, daftar.size, habis, memuat) {
        if (!bisaHalaman || !dekatAkhir || memuat || habis) return@LaunchedEffect
        memuat = true
        val berikut = halaman + 1
        val hasil = withContext(Dispatchers.IO) {
            runCatching { engine!!.catalogList(seksi!!.seeAll, seksi.seeAllList, berikut) }.getOrDefault(emptyList())
        }
        if (hasil.isNotEmpty()) {
            daftar = (daftar + hasil).distinctBy { it.id.ifBlank { it.slug } }
            halaman = berikut
        }
        habis = hasil.size < 24
        memuat = false
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) { Text("‹") }
            Text(
                judul,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onSearch) { Icon(Icons.Rounded.Search, "Cari") }
            IconButton(onClick = onSettings) { Icon(Icons.Rounded.Settings, "Setelan") }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                bottom = androidx.compose.foundation.layout.WindowInsets.navigationBars
                    .asPaddingValues().calculateBottomPadding() + 24.dp,
            ),
        ) {
            itemsIndexed(daftar) { _, item ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(item.id.ifBlank { item.slug }) }
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(96.dp).height(144.dp).clip(ListCardShape)) {
                        if (item.poster.isNotBlank()) {
                            NetImage(item.poster, Modifier.fillMaxSize(), item.title, ContentScale.Crop)
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val barisKet = listOfNotNull(keterangan(item), sisaBadge(item)).joinToString(" · ")
                        if (barisKet.isNotBlank()) {
                            Text(
                                barisKet,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        labelBadge(item)?.let { b ->
                            Text(
                                b,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.secondaryContainer)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                        if (item.tags.isNotEmpty()) {
                            Text(
                                item.tags.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
 * Detail bergaya layar Anime: backdrop 280dp, poster 116dp (2:3) menumpuk, judul headline,
 * satu baris meta, sinopsis, lalu daftar episode 124x70. Untuk judul tunggal dipakai satu tombol.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SourceDetailScreen(
    engine: SourceGateway,
    pack: SourcePack,
    slug: String,
    onBack: () -> Unit,
    onPlay: (SourceEpisode, String, String) -> Unit,
    onOpen: (String) -> Unit,
    onSearch: () -> Unit = {},
    onSettings: () -> Unit = {},
    /** Poster dari kartu beranda: sumber utama, halaman detail kerap hanya memberi favicon. */
    posterAwal: String = "",
    /** Label kategori dari kartu (Hentai / Sub / JAV / Ongoing). */
    tagKartu: List<String> = emptyList(),
) {
    var detail by remember(slug) { mutableStateOf<SourceDetail?>(null) }
    var loading by remember(slug) { mutableStateOf(true) }
    var error by remember(slug) { mutableStateOf<String?>(null) }

    // Histori tonton dipakai untuk tombol "Lanjut ..." — persis perilaku layar Anime.
    val konteks = LocalContext.current
    val library = remember { (konteks.applicationContext as FuwaApp).container.libraryRepository }
    val koleksiRepo = remember { (konteks.applicationContext as FuwaApp).container.collectionListRepository }
    val daftarKoleksi by koleksiRepo.lists.collectAsState(initial = emptyList())
    val idKoleksi = "src:" + pack.id + ":" + slug
    val keanggotaan by koleksiRepo.memberships("anime", idKoleksi).collectAsState(initial = emptySet())
    var dialogKoleksi by remember { mutableStateOf(false) }
    val scopeKoleksi = rememberCoroutineScope()
    var resumeId by remember(slug) { mutableStateOf<String?>(null) }
    var resumePosisi by remember(slug) { mutableStateOf(0L) }
    var resumeDurasi by remember(slug) { mutableStateOf(0L) }
    LaunchedEffect(slug, detail?.items?.size) {
        val items = detail?.items.orEmpty()
        if (items.isEmpty()) return@LaunchedEffect
        var terbaru: WatchHistoryEntity? = null
        for (ep in items) {
            val h = runCatching { library.historyEntry(ep.id.ifBlank { ep.slug }) }.getOrNull() ?: continue
            if (terbaru == null || h.updatedAt > terbaru.updatedAt) terbaru = h
        }
        val b = terbaru
        resumeId = b?.episodeId
        resumePosisi = b?.positionMs ?: 0L
        resumeDurasi = b?.durationMs ?: 0L
    }

    LaunchedEffect(slug) {
        loading = true
        error = null
        runCatching { withContext(Dispatchers.IO) { engine.detail(slug) } }
            .onSuccess { detail = it }
            .onFailure { error = it.message ?: "Gagal memuat detail" }
        loading = false
    }

    // Warna aksen dari poster, persis layar Anime: dipakai untuk wash header dan tombol utama.
    // Tanpa ini halaman detail sumber terlihat "monokrom hardcore" dibanding detail Anime.
    val posterUrl = posterAwal.ifBlank { detail?.poster.orEmpty() }
    val tint by produceState<Color?>(null, posterUrl) {
        value = if (posterUrl.isBlank()) null else {
            loadBitmap(konteks, posterUrl, 64)?.let { bmp ->
                val p = withContext(Dispatchers.Default) { Palette.from(bmp).generate() }
                posterTint(p.darkVibrantSwatch?.rgb, p.vibrantSwatch?.rgb, p.dominantSwatch?.rgb)?.let { Color(it) }
            }
        }
    }
    val headerTint by animateColorAsState(tint ?: Color.Transparent, label = "srcPosterTint")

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
            loading -> Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
                SkeletonBox(Modifier.fillMaxWidth().height(280.dp), RoundedCornerShape(12.dp))
                Row(Modifier.padding(top = 12.dp)) {
                    SkeletonBox(Modifier.width(116.dp).aspectRatio(2f / 3f))
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        SkeletonBox(Modifier.fillMaxWidth().height(24.dp))
                        Spacer(Modifier.height(8.dp))
                        SkeletonBox(Modifier.fillMaxWidth(0.6f).height(14.dp))
                    }
                }
                repeat(4) {
                    Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        SkeletonBox(Modifier.width(124.dp).height(70.dp), RoundedCornerShape(10.dp))
                        Spacer(Modifier.width(14.dp))
                        SkeletonBox(Modifier.fillMaxWidth(0.5f).height(16.dp))
                    }
                }
            }

            d == null -> Column(Modifier.fillMaxSize().padding(20.dp)) {
                Text(error ?: "Data tidak tersedia", style = MaterialTheme.typography.bodyMedium)
            }

            else -> LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    bottom = androidx.compose.foundation.layout.WindowInsets.navigationBars
                        .asPaddingValues().calculateBottomPadding() + 88.dp,
                ),
            ) {
                item("kepala") { DetailHeader(d, posterAwal.ifBlank { d.poster }, (d.tags + tagKartu).distinct(), headerTint) }

                // Tombol utama tepat di bawah header, mengikuti layar Anime: ikon putar,
                // "Lanjut <episode>" kalau ada progres, plus sisa menit di baris kedua.
                item("cta") {
                    val posterCta = posterAwal.ifBlank { d.poster }
                    val target = d.items.firstOrNull { it.id.ifBlank { it.slug } == resumeId } ?: d.items.first()
                    val lanjut = resumeId != null && resumeDurasi > 0 && resumePosisi > 0
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = { onPlay(target, d.title, posterCta) },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            colors = tint?.let { c ->
                                val container = lighten(c.toArgb())
                                ButtonDefaults.buttonColors(
                                    containerColor = Color(container),
                                    contentColor = Color(onColorFor(container)),
                                )
                            } ?: ButtonDefaults.buttonColors(),
                            modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    if (lanjut) "Lanjut ${target.label}" else "Putar ${target.label}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (lanjut) {
                                    remainingLabel(konteks.resources, resumePosisi, resumeDurasi)?.let { sisa ->
                                        Text(
                                            sisa,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            modifier = Modifier.alpha(0.75f),
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        // Koleksi: sama seperti tombol "tambah ke daftar" di detail Anime.
                        FilledTonalIconButton(
                            onClick = { dialogKoleksi = true },
                            modifier = Modifier
                                .size(52.dp)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(
                                Icons.Rounded.PlaylistAdd,
                                contentDescription = "Tambah ke koleksi",
                                tint = if (keanggotaan.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                val genre = genreList(d, tagKartu)
                if (genre.isNotEmpty()) {
                    item("genre") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        ) {
                            genre.forEach { g ->
                                Text(
                                    g,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }

                if (d.synopsis.isNotBlank()) {
                    item("sinopsis") {
                        var buka by remember(d.slug) { mutableStateOf(false) }
                        val panjang = d.synopsis.length > 180
                        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                            Text(
                                d.synopsis,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = if (buka || !panjang) Int.MAX_VALUE else 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (panjang) {
                                Text(
                                    if (buka) "Ringkas" else "Selengkapnya",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .padding(top = 4.dp)
                                        .clickable { buka = !buka },
                                )
                            }
                        }
                    }
                }

                // Panel info bergaya InfoGrid Anime: Surface tonal + baris label/nilai.
                item("info") { InfoGridSource(d) }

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

                if (d.items.size > 1) {
                    item("label") { SectionHeader(title = pack.itemLabel) }
                    itemsIndexed(d.items) { i, ep ->
                        EpisodeRowSource(posterAwal.ifBlank { d.poster }, ep, d.title) { onPlay(ep, d.title, posterAwal.ifBlank { d.poster }) }
                    }
                }
                if (dialogKoleksi) {
                    item("dialog-koleksi") {
                        AddToListDialog(
                            lists = daftarKoleksi,
                            checkedIds = keanggotaan,
                            onToggle = { listId, add ->
                                scopeKoleksi.launch {
                                    if (add) {
                                        koleksiRepo.addItem(listId, "anime", idKoleksi, d.title, posterAwal.ifBlank { d.poster })
                                    } else {
                                        koleksiRepo.removeItem(listId, "anime", idKoleksi)
                                    }
                                }
                            },
                            onCreate = { nama, emoji ->
                                scopeKoleksi.launch {
                                    val id = koleksiRepo.createList(nama, emoji)
                                    if (id > 0) koleksiRepo.addItem(id, "anime", idKoleksi, d.title, posterAwal.ifBlank { d.poster })
                                }
                            },
                            onDismiss = { dialogKoleksi = false },
                        )
                    }
                }

            }
        }
    }
    }
}

/**
 * Jelajah untuk kategori sumber (Hentai): daftar genre dari paket + katalog grid 3 kolom dengan
 * halaman berikutnya dimuat saat mendekati bawah. Komponen dan ritme mengikuti layar Jelajah Anime.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SourceExploreScreen(
    engine: SourceGateway,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onSearch: () -> Unit = {},
    onSettings: () -> Unit = {},
) {
    var genres by remember { mutableStateOf<List<SourceGenre>>(emptyList()) }
    var pilih by remember { mutableStateOf<SourceGenre?>(null) }
    var items by remember { mutableStateOf<List<SourceItem>>(emptyList()) }
    var halaman by remember { mutableStateOf(1) }
    var memuat by remember { mutableStateOf(false) }
    var habis by remember { mutableStateOf(false) }
    var galat by remember { mutableStateOf<String?>(null) }
    val gridState = rememberLazyGridState()

    LaunchedEffect(Unit) {
        val g = withContext(Dispatchers.IO) { runCatching { engine.genres() }.getOrDefault(emptyList()) }
        genres = g
        if (pilih == null) pilih = g.firstOrNull()
        if (g.isEmpty()) galat = "Sumber ini tidak menyediakan daftar genre"
    }

    suspend fun muat(genre: SourceGenre, page: Int) {
        memuat = true
        val hasil = withContext(Dispatchers.IO) { runCatching { engine.catalog(genre.slug, page) }.getOrDefault(emptyList()) }
        items = if (page == 1) hasil else items + hasil
        halaman = page
        habis = hasil.size < 24
        memuat = false
    }

    LaunchedEffect(pilih) {
        val g = pilih ?: return@LaunchedEffect
        galat = null
        items = emptyList()
        habis = false
        gridState.scrollToItem(0)
        muat(g, 1)
    }

    // Halaman berikutnya: dipicu saat 6 kartu terakhir sudah tampak.
    LaunchedEffect(gridState, items.size, habis, memuat, pilih) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .collect { akhir ->
                val g = pilih ?: return@collect
                if (!memuat && !habis && items.isNotEmpty() && akhir >= items.size - 6) {
                    muat(g, halaman + 1)
                }
            }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) { Text("‹") }
            Text(
                "Jelajah",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onSearch) { Icon(Icons.Rounded.Search, contentDescription = "Cari") }
            IconButton(onClick = onSettings) { Icon(Icons.Rounded.Settings, contentDescription = "Setelan") }
        }

        if (genres.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                genres.forEach { g ->
                    val aktif = g.slug == pilih?.slug
                    Text(
                        g.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (aktif) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (aktif) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable { pilih = g }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }

        when {
            galat != null && items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(galat!!, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            items.isEmpty() && memuat -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                state = gridState,
                contentPadding = PaddingValues(
                    start = 20.dp, end = 20.dp, top = 8.dp,
                    bottom = androidx.compose.foundation.layout.WindowInsets.navigationBars
                        .asPaddingValues().calculateBottomPadding() + 24.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                gridItems(items, key = { it.id.ifBlank { it.slug } }) { item ->
                    Column(Modifier.clickable { onOpen(item.id.ifBlank { item.slug }) }) {
                        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(ListCardShape)) {
                            if (item.poster.isNotBlank()) {
                                NetImage(item.poster, Modifier.fillMaxSize(), item.title, ContentScale.Crop)
                            }
                        }
                        Text(
                            item.title,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
                if (memuat) {
                    item { Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                }
            }
        }
    }
}

/** Kepala detail: sama seperti layar Anime (backdrop + poster menumpuk + judul + meta). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailHeader(
    d: SourceDetail,
    poster: String = d.poster,
    tags: List<String> = d.tags,
    tint: Color = Color.Transparent,
) {
    val bg = MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxWidth()) {
        if (poster.isNotBlank()) {
            NetImage(
                poster,
                Modifier.fillMaxWidth().height(280.dp),
                d.title,
                ContentScale.Crop,
            )
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.62f to tint.copy(alpha = 0.55f),
                            0.82f to bg,
                            1f to bg,
                        ),
                    ),
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 190.dp, start = 20.dp, end = 20.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            if (poster.isNotBlank()) {
                NetImage(
                    poster,
                    Modifier
                        .width(116.dp)
                        .aspectRatio(2f / 3f)
                        .shadow(16.dp, RoundedCornerShape(8.dp))
                        .clip(RoundedCornerShape(8.dp)),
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
                // Baris statistik seperti detail Anime: "113 rb ditonton · 16,3 rb favorit".
                val statistik = listOfNotNull(
                    d.views.takeIf { it > 0 }?.let { ringkasAngka(it) + " ditonton" },
                    d.favorites.takeIf { it > 0 }?.let { ringkasAngka(it) + " favorit" },
                ).joinToString(" · ")
                if (statistik.isNotBlank()) {
                    Text(
                        statistik,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

/** Satu baris episode: thumbnail poster beranda (124x70) + judul + subjudul, seperti EpisodeRow Anime. */
@Composable
private fun EpisodeRowSource(poster: String, ep: SourceEpisode, judulSeri: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(124.dp).height(70.dp).clip(RoundedCornerShape(10.dp))) {
            if (poster.isNotBlank()) {
                NetImage(poster, Modifier.fillMaxSize(), null, ContentScale.Crop)
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(ep.label, style = MaterialTheme.typography.titleSmall)
            if (judulSeri.isNotBlank()) {
                Text(
                    judulSeri,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Baris kecil di bawah poster: episode/chapter + tayangan, seperti caption Anime. */
private fun keterangan(item: SourceItem): String? {
    val bagian = ArrayList<String>()
    if (item.subtitle.isNotBlank()) bagian += item.subtitle
    if (item.views > 0) bagian += ringkasAngka(item.views) + " ×"
    return bagian.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

/** Dua badge pertama jadi pil di kartu (mis. "Hentai · Sub"); sisanya masuk keterangan. */
private fun labelBadge(item: SourceItem): String? =
    item.tags.take(2).takeIf { it.isNotEmpty() }?.joinToString(" · ")

private fun sisaBadge(item: SourceItem): String? =
    item.tags.drop(2).takeIf { it.isNotEmpty() }?.joinToString(" · ")

private fun jumlahKartu(n: Int): String = "$n judul"

/** 141351 -> "141 rb", 1003866 -> "1 jt". */
private fun ringkasAngka(n: Long): String = when {
    n >= 1_000_000 -> String.format("%.1f jt", n / 1_000_000.0).replace(",0", "")
    n >= 1_000 -> "${n / 1000} rb"
    else -> n.toString()
}

/** Genre untuk baris pil: chip Genre + label kartu yang benar-benar kata. */
private fun genreList(d: SourceDetail, tagKartu: List<String>): List<String> =
    (d.chips.filter { it.label == "Genre" }.map { it.value } +
        tagKartu.filter { it.any { c -> c.isLetter() } })
        .map { it.trim() }
        .filter { it.isNotBlank() && it.length < 24 }
        .distinct()
        .take(8)

/** Panel info ringkas bergaya InfoGrid Anime. */
@Composable
private fun InfoGridSource(d: SourceDetail) {
    val baris = ArrayList<Pair<String, String>>()
    d.chips.firstOrNull { it.label == "Status" }?.let { baris += "Status" to it.value }
    d.chips.firstOrNull { it.label == "Episode" }?.let { baris += "Total episode" to "${it.value} EP" }
    d.chips.firstOrNull { it.label == "Rilis" }?.let { baris += "Mulai tayang" to it.value }
    d.studios.firstOrNull()?.let { baris += "Studio" to it }
    if (d.cast.isNotEmpty()) baris += "Pemain" to d.cast.take(3).joinToString(", ")
    if (d.code.isNotBlank()) baris += "Kode" to d.code
    d.chips.firstOrNull { it.label == "Sensor" }?.let { baris += "Sensor" to it.value }
    if (d.durationMin > 0) baris += "Durasi" to "${d.durationMin} mnt"
    d.tags.firstOrNull { it.equals("TV", true) || it.equals("JAV", true) }?.let { baris += "Tipe" to it }
    if (baris.isEmpty()) return
    androidx.compose.material3.Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            baris.forEach { (k, v) ->
                Row {
                    Text(
                        k,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(110.dp),
                    )
                    Text(v, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

/** Baris meta tunggal: kategori · jumlah episode · rilis. */
private fun metaBaris(d: SourceDetail): String {
    val bagian = ArrayList<String>()
    if (d.views > 0) bagian += ringkasAngka(d.views) + " ditonton"
    if (d.tags.isNotEmpty()) bagian += d.tags.take(3).joinToString(" · ")
    d.chips.firstOrNull { it.label == "Status" }?.let { bagian += it.value }
    d.chips.firstOrNull { it.label == "Episode" }?.let { bagian += "${it.value} episode" }
    d.chips.firstOrNull { it.label == "Rilis" }?.let { bagian += it.value }
    return bagian.filter { it.isNotBlank() }.joinToString(" · ")
}

private fun SourceItem.asAnime() = Anime(
    id = id.ifBlank { slug },
    title = title,
    poster = poster,
    // Dipakai HeroPager untuk baris meta kecil (tipe · tahun), sama seperti hero Anime.
    type = tags.firstOrNull { it.length <= 4 } ?: "",
    status = tags.firstOrNull { it.equals("Ongoing", true) || it.equals("Completed", true) } ?: "",
    views = views,
)

/** Pemutar: pengalaman sama dengan Anime (judul + kembali di atas, kontrol bawaan player). */
@Composable
internal fun SourcePlayer(
    play: Play,
    onBack: () -> Unit,
    onProgress: (Long, Long) -> Unit = { _, _ -> },
    onPindah: (String) -> Unit = {},
) {
    var pakaiWeb by remember(play.url, play.web) { mutableStateOf(play.url == null) }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when {
            pakaiWeb && play.web != null -> {
                WebPlayer(play.web)
                TextButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart).padding(8.dp)) {
                    Text("‹ Kembali", color = Color.White)
                }
            }
            play.url != null -> ExoPlayerBox(play, onBack, onProgress, onPindah) { if (play.web != null) pakaiWeb = true }
            else -> Column(
                Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("Stream tidak tersedia", color = Color.White)
                if (!play.catatan.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        play.catatan!!,
                        color = Color.White.copy(alpha = 0.75f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Button(onClick = onBack) { Text("Kembali") }
            }
        }
    }
}

/**
 * Kontrol pemutar yang mengikuti `Controls()` layar Anime: scrim 4 lapis, bar atas 4dp,
 * transport tengah (mundur 10 s · lingkaran 64dp · maju 10 s) jarak 36dp, bawah slider + waktu
 * dengan padding 32/12. Auto-hide 3,5 s, ketuk untuk memunculkan lagi.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ExoPlayerBox(
    play: Play,
    onBack: () -> Unit,
    onProgress: (Long, Long) -> Unit = { _, _ -> },
    onPindah: (String) -> Unit = {},
    onGagal: () -> Unit,
) {
    val ctx = LocalContext.current
    var gagal by remember(play.url) { mutableStateOf(false) }
    var tampil by remember { mutableStateOf(true) }
    var posisi by remember { mutableStateOf(0L) }
    var durasi by remember { mutableStateOf(0L) }
    var sedangMain by remember { mutableStateOf(true) }
    var buffering by remember { mutableStateOf(true) }
    var seret by remember { mutableStateOf<Float?>(null) }
    // Pemilih kualitas: daftar server dari /playback; ganti varian tanpa menutup pemutar.
    var varianAktif by remember(play.url) { mutableStateOf(play.varian.firstOrNull()) }
    var menuKualitas by remember { mutableStateOf(false) }
    var menuEpisode by remember { mutableStateOf(false) }

    val player = remember(play.url) {
        val ds = DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(play.headers)
            .setAllowCrossProtocolRedirects(true)
        ExoPlayer.Builder(ctx)
            .setMediaSourceFactory(DefaultMediaSourceFactory(ds))
            .build()
    }
    LaunchedEffect(play.url, varianAktif?.url) {
        val url = varianAktif?.url ?: play.url!!
        player.setMediaItem(MediaItem.fromUri(url))
        player.prepare()
        // Lanjutkan dari posisi terakhir kalau ada (resume_ms dari /playback).
        if (play.lanjutMs > 0) player.seekTo(play.lanjutMs)
        player.playWhenReady = true
    }
    DisposableEffect(Unit) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                gagal = true
            }

            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING
            }
        }
        player.addListener(listener)
        onDispose {
            val p = player.currentPosition
            val d = player.duration
            if (d > 0 && p > 0) onProgress(p, d)
            player.removeListener(listener)
            player.release()
        }
    }
    var simpanTerakhir by remember { mutableStateOf(-1L) }
    LaunchedEffect(player) {
        while (true) {
            posisi = player.currentPosition.coerceAtLeast(0L)
            durasi = player.duration.coerceAtLeast(0L)
            sedangMain = player.isPlaying
            // Tiap ~5 detik, sama seperti pemutar Anime: cukup rapat untuk "Lanjut", cukup jarang
            // untuk tidak menulis DB tiap 500 ms.
            if (durasi > 0 && kotlin.math.abs(posisi - simpanTerakhir) >= 5_000L) {
                simpanTerakhir = posisi
                onProgress(posisi, durasi)
            }
            delay(500)
        }
    }
    LaunchedEffect(tampil) {
        if (tampil) {
            delay(3500)
            tampil = false
        }
    }

    // Mode jendela (default) sama seperti pemutar Anime: video 16:9 di atas, info di bawah.
    // Layar penuh hanya kalau tombolnya ditekan.
    var penuh by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Box(
            Modifier
                .fillMaxWidth()
                .then(if (penuh) Modifier.weight(1f) else Modifier.aspectRatio(16f / 9f)),
        ) {
        AndroidView(
            factory = { v ->
                PlayerView(v).apply {
                    this.player = player
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                ) { tampil = !tampil },
        )

        if (buffering && !gagal) {
            CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
        }

        if (tampil) {
            // Scrim yang sama dengan pemutar Anime: gelap di atas dan bawah, tipis di tengah.
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.7f),
                        0.3f to Color.Black.copy(alpha = 0.25f),
                        0.7f to Color.Black.copy(alpha = 0.25f),
                        1f to Color.Black.copy(alpha = 0.75f),
                    ),
                ),
            )

            // Bar atas mengikuti Controls() Anime: judul + baris episode/server + ikon kanan.
            Row(
                Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.ArrowBack, "Kembali", tint = Color.White)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        play.seriJudul.ifBlank { play.judul },
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val sub = listOfNotNull(
                        play.episodeLabel.takeIf { it.isNotBlank() },
                        play.serverLabel.takeIf { it.isNotBlank() },
                    ).joinToString(" • ")
                    if (sub.isNotBlank()) {
                        Text(
                            sub,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = { penuh = !penuh }) {
                    Icon(
                        if (penuh) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        if (penuh) "Keluar layar penuh" else "Layar penuh",
                        tint = Color.White,
                    )
                }
                if (play.daftarEp.isNotEmpty()) {
                    Box {
                        IconButton(onClick = { menuEpisode = true }) {
                            Icon(Icons.Rounded.PlaylistPlay, "Daftar episode", tint = Color.White)
                        }
                        DropdownMenu(expanded = menuEpisode, onDismissRequest = { menuEpisode = false }) {
                            play.daftarEp.forEach { (id, label) ->
                                DropdownMenuItem(
                                    text = { Text(if (id == play.episodeId) "▶ $label" else label) },
                                    onClick = {
                                        menuEpisode = false
                                        if (id != play.episodeId) onPindah(id)
                                    },
                                )
                            }
                        }
                    }
                }
                play.prevId?.let { id ->
                    IconButton(onClick = { onPindah(id) }) {
                        Icon(Icons.Rounded.SkipPrevious, "Episode sebelumnya", tint = Color.White)
                    }
                }
                play.nextId?.let { id ->
                    IconButton(onClick = { onPindah(id) }) {
                        Icon(Icons.Rounded.SkipNext, "Episode berikutnya", tint = Color.White)
                    }
                }
                var menuKecepatan by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { menuKecepatan = true }) {
                        Icon(Icons.Rounded.Speed, "Kecepatan", tint = Color.White)
                    }
                    DropdownMenu(expanded = menuKecepatan, onDismissRequest = { menuKecepatan = false }) {
                        listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { k ->
                            DropdownMenuItem(
                                text = { Text(if (k == 1f) "Normal" else "${k}x") },
                                onClick = { player.setPlaybackSpeed(k); menuKecepatan = false },
                            )
                        }
                    }
                }
            }

            // Transport tengah: jarak 36dp, tombol utama lingkaran 64dp (sama seperti Anime).
            Row(
                Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(36.dp),
            ) {
                TransportButton(Icons.Rounded.FastRewind, "Mundur 10 detik") {
                    player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0))
                    tampil = true
                }
                Box(
                    Modifier
                        .size(64.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(Color.White.copy(alpha = 0.18f))
                        .clickable {
                            if (player.isPlaying) player.pause() else {
                                if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
                                player.play()
                            }
                            tampil = true
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (sedangMain) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        if (sedangMain) "Jeda" else "Putar",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp),
                    )
                }
                TransportButton(Icons.Rounded.FastForward, "Maju 10 detik") {
                    player.seekTo(player.currentPosition + 10_000)
                    tampil = true
                }
            }

            // Pemilih kualitas: sama seperti daftar '720p·Direkomendasikan / 480p / 1080p' di Anime.
            if (play.varian.size > 1) {
                Box(Modifier.align(Alignment.BottomEnd).padding(end = 32.dp, bottom = 44.dp)) {
                    Text(
                        varianAktif?.let { if (it.name.isNotBlank()) it.name else it.kind.uppercase() } ?: "Kualitas",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.22f))
                            .clickable { menuKualitas = true }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                    DropdownMenu(expanded = menuKualitas, onDismissRequest = { menuKualitas = false }) {
                        play.varian.forEach { k ->
                            DropdownMenuItem(
                                text = { Text(k.name.ifBlank { k.kind.uppercase() } + if (k.id == varianAktif?.id) "  ✓" else "") },
                                onClick = {
                                    menuKualitas = false
                                    varianAktif = k
                                },
                            )
                        }
                    }
                }
            }

            // Chip kecil di atas slider: sumber/CDN yang sedang diputar (sama seperti label sumber Anime).
            play.serverLabel.takeIf { it.isNotBlank() }?.let { srv ->
                Text(
                    srv,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 32.dp, bottom = 44.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.18f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }

            // Bawah: waktu + slider, padding 32/12 seperti versi layar penuh Anime.
            Row(
                Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 32.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(waktu(posisi), color = Color.White, style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = seret ?: if (durasi > 0) (posisi.toFloat() / durasi).coerceIn(0f, 1f) else 0f,
                    onValueChange = { frac ->
                        seret = frac
                        tampil = true
                    },
                    onValueChangeFinished = {
                        val frac = seret
                        if (frac != null && durasi > 0) player.seekTo((frac * durasi).toLong())
                        seret = null
                    },
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                )
                Text(waktu(durasi), color = Color.White, style = MaterialTheme.typography.labelMedium)
            }
        }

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

        // Panel di bawah video: judul, episode, kualitas, dan tetangga episode — seperti halaman
        // pemutar Anime dalam mode potret.
        if (!penuh) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    play.seriJudul.ifBlank { play.judul },
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val sub = listOfNotNull(
                    play.episodeLabel.takeIf { it.isNotBlank() },
                    play.serverLabel.takeIf { it.isNotBlank() },
                ).joinToString(" • ")
                if (sub.isNotBlank()) {
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    play.prevId?.let { id ->
                        Text(
                            "‹ Sebelumnya",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.16f))
                                .clickable { onPindah(id) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                    play.nextId?.let { id ->
                        Text(
                            "Berikutnya ›",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.16f))
                                .clickable { onPindah(id) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }

                if (play.varian.size > 1) {
                    Text("Kualitas", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f))
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        play.varian.forEach { k ->
                            val aktif = k.id == varianAktif?.id
                            Text(
                                k.name.ifBlank { k.kind.uppercase() },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (aktif) Color.Black else Color.White,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (aktif) Color.White else Color.White.copy(alpha = 0.16f))
                                    .clickable { varianAktif = k }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                if (play.daftarEp.size > 1) {
                    Text("Episode", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f))
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(play.daftarEp) { (id, label) ->
                            val aktif = id == play.episodeId
                            Text(
                                label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (aktif) Color.Black else Color.White,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (aktif) Color.White else Color.White.copy(alpha = 0.16f))
                                    .clickable { if (!aktif) onPindah(id) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransportButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    deskripsi: String,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick) {
        Icon(icon, deskripsi, tint = Color.White, modifier = Modifier.size(30.dp))
    }
}

/** mm:ss (atau h:mm:ss kalau panjang). */
private fun waktu(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val jam = total / 3600
    val menit = (total % 3600) / 60
    val detik = total % 60
    return if (jam > 0) "%d:%02d:%02d".format(jam, menit, detik) else "%02d:%02d".format(menit, detik)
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

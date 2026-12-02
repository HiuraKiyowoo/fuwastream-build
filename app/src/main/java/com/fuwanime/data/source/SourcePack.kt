package com.fuwanime.data.source

import com.squareup.moshi.JsonClass

/**
 * Paket sumber deklaratif: bentuk situs dijelaskan sebagai data, bukan kode.
 *
 * Dua mode:
 *  - API (`apiBase` diisi): endpoint JSON resmi aplikasi sumber.
 *  - HTML (`apiBase` kosong): scraping halaman dengan penanda CSS di bawah.
 */
@JsonClass(generateAdapter = true)
data class SourcePack(
    val schema: Int = 1,
    val id: String = "",
    val name: String = "",
    val nsfw: Boolean = false,
    val base: String = "",
    /** Header yang selalu ikut (UA, Accept, Accept-Language). */
    val headers: Map<String, String> = emptyMap(),

    /** Kalau diisi, sumber memakai API JSON; mis. https://api.chopper.my.id/api/v1 */
    val apiBase: String = "",

    /** Halaman beranda: sumber section (dan hero kalau ada). */
    val homePath: String = "/",
    /** Kelas penanda section di beranda; "" = beranda tidak dipecah section. */
    val sectionMarker: String = "",
    /** Kelas penanda slide hero/carousel; "" = tidak ada hero. */
    val heroMarker: String = "",
    /** Judul/id section yang dipakai sebagai hero carousel (mis. "popular"). */
    val heroSection: String = "",
    /** Kata kunci judul blok "terkait" di halaman detail. */
    val relatedHeading: String = "terkait",

    val listPath: String = "/wp-json/wp/v2/posts?per_page=24&orderby=date&order=desc&page={page}",
    val searchPath: String = "/wp-json/wp/v2/search?search={query}&per_page=20&subtype=post",
    /** "index" = daftar dari kartu beranda, "rest" = dari API WordPress. */
    val listSource: String = "index",

    val detailPath: String = "/{slug}/",
    val episodePath: String = "/{slug}-episode-{n}/",
    val playPath: String = "/play/v/{vid}/?q=1080",
    val vidRegex: String = "/play/v/([a-z0-9]+)",
    val episodeRegex: String = "-episode-(\\d+(?:\\.\\d+)?)",
    val streamRegex: String = "https?://[^\"'\\s<>]+?\\.m3u8[^\"'\\s<>]*",
    val streamReferer: String = "/",

    val itemLabel: String = "Episode",
    val singleLabel: String = "Tonton",
    /** "exo" = HLS langsung; "web" = iframe situs di WebView. */
    val player: String = "exo",
)

/** Satu judul di daftar/kartu. */
data class SourceItem(
    /** Kunci membuka detail: id numerik (mode API) atau slug (mode HTML). */
    val id: String = "",
    val slug: String,
    val title: String,
    val poster: String = "",
    val number: String = "",
    /** Label kecil dari kartu/detail, mis. Hentai / Sub / JAV / Ongoing. */
    val tags: List<String> = emptyList(),
    /** Subjudul dari API, mis. "Episode 6" atau "Chapter 147 End". */
    val subtitle: String = "",
    /** Jumlah tayangan (0 = tidak diketahui). */
    val views: Long = 0,
    /** Jenis asli dari API: "anime" | "jav" | "comic" (menentukan endpoint detail/playback). */
    val family: String = "",
)

/** Satu section beranda (judul + kartu). */
data class SourceSection(
    val title: String,
    val items: List<SourceItem>,
    val id: String = "",
    /** Endpoint jenis untuk "Lihat semua": "anime" | "jav" | "comic". */
    val seeAll: String = "",
    /** Daftar yang diminta: "latest" | "popular" | "format-hentai". */
    val seeAllList: String = "",
)

/** Isi beranda: hero opsional + section berurutan. */
data class SourceHome(
    val hero: List<SourceItem> = emptyList(),
    val sections: List<SourceSection> = emptyList(),
)

/** Chip metadata di layar detail (mis. "Genre" / "Hentai"). */
data class SourceChip(val label: String, val value: String)

/** Detail satu judul; satu bentuk untuk semua kategori. */
data class SourceServer(
    val id: String,
    val name: String,
    val kind: String,
    val url: String,
)

/** Balasan /playback: semua server + subtitel + episode tetangga + posisi lanjut. */
data class SourcePlayback(
    val servers: List<SourceServer> = emptyList(),
    val subtitles: Int = 0,
    val prevId: String? = null,
    val nextId: String? = null,
    val resumeMs: Long = 0,
    val episodes: List<Pair<String, String>> = emptyList(),
)

data class SourceNotice(
    val title: String,
    val body: String = "",
    val date: String = "",
    val unread: Boolean = true,
)

data class SourceGenre(
    val slug: String,
    val name: String,
    val count: Int = 0,
)

data class SourceDetail(
    val slug: String,
    val title: String,
    val poster: String,
    val synopsis: String,
    val chips: List<SourceChip> = emptyList(),
    /** "series" | "single" */
    val kind: String = "series",
    val items: List<SourceEpisode> = emptyList(),
    val tags: List<String> = emptyList(),
    val related: List<SourceItem> = emptyList(),
    val player: String = "exo",
    val views: Long = 0,
    val favorites: Long = 0,
    val studios: List<String> = emptyList(),
    val censorship: String = "",
    /** Pemain (JAV), kode rilis (mis. SNOS-449), tanggal rilis, durasi menit. */
    val cast: List<String> = emptyList(),
    val code: String = "",
    val released: String = "",
    val durationMin: Int = 0,
)

data class SourceEpisode(
    /** id untuk endpoint playback (mode API) atau slug (mode HTML). */
    val id: String = "",
    val slug: String,
    /** Judul baris, mis. "Episode 8". */
    val label: String,
    val number: Float = 0f,
    val direct: Boolean = false,
)

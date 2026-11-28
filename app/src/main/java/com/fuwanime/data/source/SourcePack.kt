package com.fuwanime.data.source

import com.squareup.moshi.JsonClass

/**
 * Paket sumber deklaratif: bentuk situs dijelaskan sebagai data, bukan kode.
 *
 * Semua jalur memakai placeholder:
 *  - `{page}`  nomor halaman
 *  - `{query}` kata pencarian (sudah di-encode)
 *  - `{slug}`  slug judul/episode
 *  - `{vid}`   id video dari halaman player
 *
 * Kalau situs berubah, cukup ubah JSON-nya (lokal di assets, atau dari repo GitHub) tanpa build ulang.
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
    /** Jalur daftar terbaru; balasan harus JSON array (WordPress REST) atau HTML berisi tautan. */
    val listPath: String = "/wp-json/wp/v2/posts?per_page=24&orderby=date&order=desc&page={page}",
    val searchPath: String = "/wp-json/wp/v2/search?search={query}&per_page=20&subtype=post",
    /** Halaman detail: dipakai untuk poster/judul/daftar episode. */
    val detailPath: String = "/{slug}/",
    /** Jalur player; `{vid}` diambil dari [vidRegex] pada halaman detail. */
    val playPath: String = "/play/v/{vid}/?q=1080",
    val vidRegex: String = "/play/v/([a-z0-9]+)",
    val episodeRegex: String = "-episode-(\\d+(?:\\.\\d+)?)",
    val streamRegex: String = "https?://[^\"'\\s<>]+?\\.m3u8\\?[^\"'\\s<>]*",
    /** "rest" = daftar dari API, "index" = daftar dari kartu beranda (judul + poster sekaligus). */
    val listSource: String = "rest",
    /** Halaman yang kartunya memuat poster asli; dipakai untuk indeks slug->poster. */
    val posterIndexPath: String = "/",
    /** Referer yang diminta CDN saat memutar (biasanya akar situs). */
    val streamReferer: String = "/",
)

/** Hasil satu judul dari daftar. */
data class SourceItem(
    val slug: String,
    val title: String,
    val poster: String = "",
    /** Nomor episode bila entri berasal dari daftar episode HTML. */
    val number: String = "",
)

/** Hasil halaman detail. */
data class SourceDetail(
    val title: String,
    val poster: String,
    val synopsis: String,
    val vid: String,
    val episodes: List<SourceEpisode>,
)

data class SourceEpisode(
    val slug: String,
    val label: String,
    val number: Float,
)
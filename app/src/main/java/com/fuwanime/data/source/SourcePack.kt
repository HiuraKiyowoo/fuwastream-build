package com.fuwanime.data.source

import com.squareup.moshi.JsonClass

/**
 * Paket sumber deklaratif: bentuk situs dijelaskan sebagai data, bukan kode.
 *
 * Placeholder yang dikenal: `{page}`, `{query}`, `{slug}`, `{n}`, `{vid}`.
 * Kalau situs berubah, cukup ubah JSON-nya (assets, atau nanti dari repo GitHub) tanpa build ulang.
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

    /** Halaman beranda: sumber section (dan hero kalau ada). */
    val homePath: String = "/",
    /** Kelas penanda section di beranda; "" = beranda tidak dipecah section. */
    val sectionMarker: String = "",
    /** Kelas penanda slide hero/carousel; "" = tidak ada hero. */
    val heroMarker: String = "",
    /** Judul section yang dipakai sebagai hero carousel (mis. "Populer minggu ini"). */
    val heroSection: String = "",
    /** Kata kunci judul blok "terkait" di halaman detail (dicocokkan tanpa peduli huruf besar). */
    val relatedHeading: String = "terkait",

    /** Jalur daftar cadangan (dipakai kalau [listSource] = "rest"). */
    val listPath: String = "/wp-json/wp/v2/posts?per_page=24&orderby=date&order=desc&page={page}",
    val searchPath: String = "/wp-json/wp/v2/search?search={query}&per_page=20&subtype=post",
    /** "index" = daftar diambil dari kartu beranda, "rest" = dari API. */
    val listSource: String = "index",

    /** Halaman seri: poster, sinopsis, jumlah episode. */
    val detailPath: String = "/{slug}/",
    /** Pola halaman episode; `{n}` nomor episode. */
    val episodePath: String = "/{slug}-episode-{n}/",
    /** Jalur player; `{vid}` dari [vidRegex]. */
    val playPath: String = "/play/v/{vid}/?q=1080",
    val vidRegex: String = "/play/v/([a-z0-9]+)",
    val episodeRegex: String = "-episode-(\\d+(?:\\.\\d+)?)",
    val streamRegex: String = "https?://[^\"'\\s<>]+?\\.m3u8[^\"'\\s<>]*",
    /** Referer yang diminta saat memutar. */
    val streamReferer: String = "/",

    /** Label daftar item: "Episode", "Chapter", atau kosong untuk judul tunggal. */
    val itemLabel: String = "Episode",
    /** Label tombol putar untuk judul tanpa episode. */
    val singleLabel: String = "Tonton",
    /** "exo" = HLS langsung; "web" = iframe situs di WebView (kalau CDN menolak aplikasi). */
    val player: String = "exo",
)

/** Satu judul di daftar/kartu. */
data class SourceItem(
    val slug: String,
    val title: String,
    val poster: String = "",
    val number: String = "",
    /** Label kecil dari kartu/detail, mis. Hentai / Sub / JAV / Ongoing. */
    val tags: List<String> = emptyList(),
)

/** Satu section beranda (judul + kartu). */
data class SourceSection(
    val title: String,
    val items: List<SourceItem>,
)

/** Isi beranda: hero opsional + section berurutan. */
data class SourceHome(
    val hero: List<SourceItem> = emptyList(),
    val sections: List<SourceSection> = emptyList(),
)

/** Chip metadata di layar detail (mis. "Genre" / "Hentai"). */
data class SourceChip(val label: String, val value: String)

/**
 * Detail satu judul. Satu bentuk untuk semua kategori; yang berbeda hanya isi
 * [chips] dan [items] (episode untuk seri, chapter untuk komik, satu tombol untuk judul tunggal).
 */
data class SourceDetail(
    val slug: String,
    val title: String,
    val poster: String,
    val synopsis: String,
    val chips: List<SourceChip> = emptyList(),
    /** "series" | "single" | "comic" */
    val kind: String = "series",
    val items: List<SourceEpisode> = emptyList(),
    /** Label kategori dari halaman detail (Hentai, Sub, TV, JAV, Ongoing...). */
    val tags: List<String> = emptyList(),
    /** "Series terkait" di halaman detail. */
    val related: List<SourceItem> = emptyList(),
    val player: String = "exo",
)

data class SourceEpisode(
    val slug: String,
    /** Judul baris, mis. "Episode 8" atau "Tonton". */
    val label: String,
    val number: Float = 0f,
    /** true = baris ini langsung memutar (judul tunggal). */
    val direct: Boolean = false,
)

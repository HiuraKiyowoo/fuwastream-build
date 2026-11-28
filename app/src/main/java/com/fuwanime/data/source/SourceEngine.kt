package com.fuwanime.data.source

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Mesin paket sumber: HTTP + parsing regex/JSON, tanpa dependensi parser HTML.
 * Semua bentuk situs datang dari [SourcePack], jadi sumber baru cukup menambah JSON.
 */
class SourceEngine(
    private val pack: SourcePack,
    cacheDir: java.io.File? = null,
    private val client: OkHttpClient = defaultClient(cacheDir),
) : SourceGateway {

    /** Pesan terakhir saat stream gagal diambil — ditampilkan di layar pemutar. */
    @Volatile
    override var pesanGagal: String? = null
        private set

    private val ua = pack.headers["User-Agent"] ?: USER_AGENT
    private val acceptLanguage = pack.headers["Accept-Language"] ?: "id-ID,id;q=0.9,en;q=0.8"

    // ---------------------------------------------------------------- HTTP

    private fun abs(path: String): String =
        if (path.startsWith("http")) path else pack.base.trimEnd('/') + "/" + path.trimStart('/')

    private fun get(path: String, referer: String? = null, playerHeaders: Boolean = false): String {
        val b = Request.Builder().url(abs(path)).header("User-Agent", ua)
        if (playerHeaders) {
            // Resep yang terbukti: tanpa header ini halaman player membalas 403 "Fake Referer terdeteksi".
            b.header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8")
            b.header("Accept-Language", acceptLanguage)
            b.header("Cache-Control", "no-cache")
            b.header("Pragma", "no-cache")
            b.header("sec-ch-ua", "\"Not_A Brand\";v=\"8\", \"Chromium\";v=\"120\", \"Google Chrome\";v=\"120\"")
            b.header("sec-ch-ua-mobile", "?1")
            b.header("sec-ch-ua-platform", "\"Android\"")
            b.header("Sec-Fetch-Dest", "iframe")
            b.header("Sec-Fetch-Mode", "navigate")
            b.header("Sec-Fetch-Site", "same-origin")
            b.header("Sec-Fetch-User", "?1")
            b.header("Upgrade-Insecure-Requests", "1")
        }
        referer?.let { b.header("Referer", abs(it)) }
        client.newCall(b.build()).execute().use { r ->
            if (!r.isSuccessful) error("Sumber ${pack.name}: HTTP ${r.code} untuk $path")
            return r.body?.string().orEmpty()
        }
    }

    // ------------------------------------------------------------- beranda

    /** Beranda: hero (kalau ada) + section sesuai urutan situs. */
    override fun home(): SourceHome {
        SourceCache.beranda(pack.id)?.let { return it }
        val hasil = homeJaringan()
        if (hasil.sections.isNotEmpty() || hasil.hero.isNotEmpty()) SourceCache.simpanBeranda(pack.id, hasil)
        return hasil
    }

    private fun homeJaringan(): SourceHome {
        val html = decode(get(pack.homePath))
        val hero = if (pack.heroMarker.isBlank()) emptyList() else heroSlides(html, pack.heroMarker)
        if (pack.sectionMarker.isBlank()) {
            return SourceHome(hero, listOf(SourceSection(pack.name, cards(html))))
        }
        val sections = ArrayList<SourceSection>()
        var heroDariSection: List<SourceItem> = emptyList()
        val kunciHero = pack.heroSection.trim().lowercase()
        for (blok in html.split("<section", ignoreCase = true).drop(1)) {
            val kelas = attr(blok, "class")
            if (!kelas.contains(pack.sectionMarker, ignoreCase = true)) continue
            val judul = Regex("<h[12][^>]*>(.*?)</h[12]>", OPSI)
                .find(blok)?.groupValues?.get(1)?.let { decode(stripTags(it)) }.orEmpty()
            val isi = cards(blok)
            if (isi.isEmpty()) continue
            // Section yang diminta jadi hero dipakai sebagai carousel, tidak diulang di daftar.
            if (kunciHero.isNotEmpty() && judul.lowercase().contains(kunciHero)) {
                heroDariSection = isi
                continue
            }
            sections += SourceSection(judul.ifBlank { pack.name }, isi)
        }
        return SourceHome(if (hero.isNotEmpty()) hero else heroDariSection, sections)
    }

    /** Slide hero: satu blok per penanda, ambil tautan + gambar + judul. */
    private fun heroSlides(html: String, penanda: String): List<SourceItem> {
        val out = ArrayList<SourceItem>()
        for (blok in html.split(penanda, ignoreCase = true).drop(1).take(12)) {
            val href = Regex("href=\"(https?://[^\"]+/[^\"#]*/)\"").find(blok)?.groupValues?.get(1) ?: continue
            val img = Regex("<img[^>]*src=\"([^\"]+)\"", RegexOption.IGNORE_CASE)
                .find(blok)?.groupValues?.get(1) ?: continue
            if (img.contains("fav.webp")) continue
            val slug = href.trimEnd('/').substringAfterLast('/')
            val judul = Regex("<h[1-3][^>]*>(.*?)</h[1-3]>", OPSI)
                .find(blok)?.groupValues?.get(1)?.let { decode(stripTags(it)) }.orEmpty()
            out += SourceItem(slug, judul.ifBlank { slug.replace('-', ' ') }, abs(img))
        }
        return out.distinctBy { it.slug }
    }

    /** Label kategori dari badge di kartu/halaman detail, mis. Hentai / Sub / JAV / Ongoing. */
    private fun badges(blok: String): List<String> =
        Regex("<span[^>]*class=\"[^\"]*badge[^\"]*\"[^>]*>(.*?)</span>", OPSI)
            .findAll(blok)
            .map { decode(stripTags(it.groupValues[1])) }
            .filter { it.isNotBlank() && it.length < 24 }
            .distinct()
            .toList()

    /** Kartu `<article>`: slug + poster + judul. Dipakai untuk section mana pun. */
    private fun cards(blok: String): List<SourceItem> {
        val out = LinkedHashMap<String, SourceItem>()
        val reHref = Regex("href=\"(https?://[^\"]+/[^\"#]*/)\"")
        val reImg = Regex("<img[^>]*src=\"([^\"]+)\"", RegexOption.IGNORE_CASE)
        val reJudul = Regex("<h[23][^>]*>(.*?)</h[23]>", OPSI)
        for (kartu in blok.split("<article", ignoreCase = true).drop(1)) {
            // href pertama di kartu adalah ikon svg (#i-eye) -> wajib href absolut.
            val href = reHref.find(kartu)?.groupValues?.get(1) ?: continue
            val img = reImg.find(kartu)?.groupValues?.get(1) ?: continue
            if (img.contains("fav.webp")) continue
            val slug = href.trimEnd('/').substringAfterLast('/')
            if (slug.isBlank() || out.containsKey(slug)) continue
            val judul = reJudul.find(kartu)?.groupValues?.get(1)?.let { decode(stripTags(it)) }
                ?: Regex("alt=\"([^\"]+)\"").find(kartu)?.groupValues?.get(1).orEmpty()
            out[slug] = SourceItem(
                slug = slug,
                title = decode(judul).ifBlank { slug.replace('-', ' ') },
                poster = abs(img),
                tags = badges(kartu),
            )
        }
        return out.values.toList()
    }

    // ------------------------------------------------------ daftar/pencarian

    fun list(page: Int = 1): List<SourceItem> {
        if (pack.listSource == "index" && page <= 1) {
            val semua = runCatching { home().sections.flatMap { it.items } }.getOrDefault(emptyList())
            if (semua.isNotEmpty()) return semua.distinctBy { it.slug }
        }
        return restItems(get(pack.listPath.replace("{page}", page.toString())))
    }

    override fun search(query: String): List<SourceItem> {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val hasil = runCatching { restItems(get(pack.searchPath.replace("{query}", q))) }
            .getOrDefault(emptyList())
            .map { it.copy(slug = seriesSlug(it.slug)) }
            .distinctBy { it.slug }
        if (hasil.isNotEmpty()) return hasil
        // Situs tanpa REST: cari di kartu beranda lalu saring judul.
        val kunci = query.trim().lowercase()
        return runCatching {
            home().sections.flatMap { it.items }
                .filter { it.title.lowercase().contains(kunci) }
                .distinctBy { it.slug }
        }.getOrDefault(emptyList())
    }

    /** `judul-episode-4` -> `judul`, supaya hasil pencarian tidak berisi episode kembar. */
    private fun seriesSlug(slug: String): String = slug.replace(Regex("-episode-\\d+$"), "")

    /** Array JSON REST (judul dari `title.rendered`, slug dari `slug`/`url`). */
    private fun restItems(body: String): List<SourceItem> {
        val arr = runCatching { JSONArray(body) }.getOrNull() ?: return emptyList()
        val out = ArrayList<SourceItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val slug = o.optString("slug").ifBlank { o.optString("url").trimEnd('/').substringAfterLast('/') }
            if (slug.isBlank()) continue
            val judul = stripTags(o.optJSONObject("title")?.optString("rendered").orEmpty())
                .ifBlank { o.optString("title").ifBlank { slug.replace('-', ' ') } }
            out += SourceItem(id = slug, slug = slug, title = decode(judul))
        }
        return out
    }

    // --------------------------------------------------------------- detail

    /**
     * Detail satu judul. Satu bentuk untuk semua kategori:
     * chip metadata + daftar item (episode / chapter / satu tombol putar).
     */
    override fun detail(slug: String): SourceDetail {
        // Kartu "baru ditambahkan" berisi postingan episode (...-episode-8); detail harus memakai slug seri.
        val seri = seriesSlug(slug)
        val kunci = "${pack.id}|$seri"
        SourceCache.detail(kunci)?.let { return it }
        val hasil = detailJaringan(seri)
        SourceCache.simpanDetail(kunci, hasil)
        return hasil
    }

    private fun detailJaringan(slug: String): SourceDetail {
        val html = decode(get(pack.detailPath.replace("{slug}", slug)))
        val ld = jsonLd(html)
        val desc = meta(html, "description").ifBlank { meta(html, "og:description") }

        val title = ld?.optString("name").orEmpty().ifBlank { meta(html, "og:title") }
            .ifBlank { stripTags(judulHalaman(html)) }
            .ifBlank { slug.replace('-', ' ') }

        val poster = ld?.optString("image").orEmpty()
            .ifBlank { meta(html, "og:image") }
            .takeUnless { it.contains("fav.webp") }
            .orEmpty()
            .let { if (it.isBlank() || it.startsWith("http")) it else abs(it) }

        val chips = ArrayList<SourceChip>()
        ld?.optJSONArray("genre")?.let { arr ->
            for (i in 0 until arr.length()) chips += SourceChip("Genre", arr.optString(i))
        }
        Regex("\\b(ongoing|completed|upcoming)\\b", RegexOption.IGNORE_CASE).find(desc)?.let {
            chips += SourceChip("Status", it.groupValues[1].replaceFirstChar { c -> c.uppercase() })
        }
        Regex("(\\d+)\\s*episode", RegexOption.IGNORE_CASE).find(desc)?.let {
            chips += SourceChip(pack.itemLabel, it.groupValues[1])
        }
        // Sebagian halaman tidak menaruh genre di JSON-LD; deskripsi memuat "Genre: A, B, C".
        if (chips.none { it.label == "Genre" }) {
            Regex("Genre\\s*:\\s*([^.|]+)", RegexOption.IGNORE_CASE).find(desc)?.let { m ->
                m.groupValues[1].split(',', '·').map { it.trim() }
                    .filter { it.isNotBlank() && it.length < 24 }
                    .forEach { chips += SourceChip("Genre", it) }
            }
        }
        ld?.optString("datePublished").orEmpty().take(4).takeIf { it.length == 4 }?.let {
            chips += SourceChip("Rilis", it)
        }

        // Nomor episode yang benar-benar disebut di halaman (mis. 1..8) + jumlah dari JSON-LD.
        val dariHalaman = Regex("-episode-(\\d+)").findAll(html)
            .mapNotNull { it.groupValues[1].toIntOrNull() }.toSet()
        val jumlah = maxOf(
            ld?.optInt("numberOfEpisodes", 0) ?: 0,
            dariHalaman.maxOrNull() ?: 0,
            Regex("(\\d+)\\s*episode", RegexOption.IGNORE_CASE).find(desc)?.groupValues?.get(1)?.toIntOrNull() ?: 0,
        )

        val items: List<SourceEpisode> = if (jumlah > 1) {
            (jumlah downTo 1).map { n ->
                SourceEpisode(id = "$slug-episode-$n", slug = "$slug-episode-$n", label = "${pack.itemLabel} $n", number = n.toFloat())
            }
        } else {
            listOf(SourceEpisode(id = slug, slug = slug, label = pack.singleLabel, number = 1f, direct = true))
        }

        return SourceDetail(
            slug = slug,
            title = decode(title),
            poster = poster,
            synopsis = decode(ld?.optString("description").orEmpty().ifBlank { desc }),
            chips = chips.distinct(),
            kind = if (jumlah > 1) "series" else "single",
            items = items,
            tags = badges(html).ifEmpty { chips.map { it.value } }.distinct().take(6),
            related = relatedItems(html),
            player = pack.player,
        )
    }

    /** Kartu di blok "Series terkait" pada halaman detail. */
    private fun relatedItems(html: String): List<SourceItem> {
        val kunci = pack.relatedHeading.trim().lowercase()
        if (kunci.isEmpty()) return emptyList()
        for (h in Regex("<h[1-4][^>]*>(.*?)</h[1-4]>", OPSI).findAll(html)) {
            val judul = decode(stripTags(h.groupValues[1])).lowercase()
            if (!judul.contains(kunci)) continue
            val blok = html.substring(h.range.last, minOf(html.length, h.range.last + 6000))
                .substringBefore("</section>")
            return cards(blok).take(12)
        }
        return emptyList()
    }

    // ---------------------------------------------------------------- putar

    /** URL stream + header untuk pemutar. `null` kalau halaman player tidak memuat stream. */
    override fun streamUrl(episodeSlug: String): Pair<String, Map<String, String>>? {
        pesanGagal = null
        val detailPath = pack.detailPath.replace("{slug}", episodeSlug)
        val halaman = runCatching { decode(get(detailPath)) }.onFailure {
            pesanGagal = "halaman episode: ${it.message}"
        }.getOrNull() ?: return null
        val vid = vidDari(halaman)
        if (vid == null) {
            pesanGagal = "id pemutar tidak ditemukan di halaman episode"
            return null
        }
        val html = runCatching {
            decode(get(pack.playPath.replace("{vid}", vid), referer = detailPath, playerHeaders = true))
        }.onFailure { pesanGagal = "halaman pemutar: ${it.message}" }.getOrNull() ?: return null

        // Entitas HTML (&#038;) wajib sudah didekode; kalau tidak, token ikut rusak dan CDN balas 403.
        val bersih = html.replace("\\/", "/").replace("\u0026", "&")
        val ketat = Regex(pack.streamRegex).find(bersih)?.value
        val longgar = Regex("https?://[^\"'\\s<>]+?\\.m3u8[^\"'\\s<>]*").find(bersih)?.value
        val stream = ketat ?: longgar
        if (stream == null) {
            pesanGagal = "URL m3u8 tidak ada di halaman pemutar (${bersih.length} byte)"
            return null
        }
        return stream to streamHeaders()
    }

    /** Halaman player (mode WebView kalau CDN menolak permintaan aplikasi). */
    override fun playPage(episodeSlug: String): String? {
        val halaman = decode(get(pack.detailPath.replace("{slug}", episodeSlug)))
        val vid = vidDari(halaman) ?: return null
        return abs(pack.playPath.replace("{vid}", vid))
    }

    /** Header yang dibutuhkan CDN saat memutar. */
    override fun streamHeaders(): Map<String, String> = mapOf(
        "User-Agent" to ua,
        "Referer" to abs(pack.streamReferer),
        "Origin" to pack.base.trimEnd('/'),
        "Accept" to "*/*",
        "Accept-Language" to acceptLanguage,
    )

    private fun vidDari(halaman: String): String? =
        Regex(pack.vidRegex).find(halaman)?.groupValues?.get(1)
            ?: Regex("<iframe[^>]+src=\"([^\"]+)\"").find(halaman)?.groupValues?.get(1)
                ?.let { Regex(pack.vidRegex).find(it)?.groupValues?.get(1) }

    // --------------------------------------------------------------- bantu

    private fun attr(blok: String, nama: String): String =
        Regex("$nama=\"([^\"]*)\"").find(blok)?.groupValues?.get(1).orEmpty()

    private fun judulHalaman(html: String): String =
        Regex("<title[^>]*>(.*?)</title>", OPSI).find(html)?.groupValues?.get(1).orEmpty()

    private fun stripTags(s: String): String =
        s.replace(Regex("<[^>]+>", RegexOption.DOT_MATCHES_ALL), " ").replace(Regex("\\s+"), " ").trim()

    /** Isi atribut meta (property atau name), dua urutan atribut didukung. */
    private fun meta(html: String, key: String): String {
        val k = Regex.escape(key)
        Regex("<meta[^>]+(?:property|name)=\"$k\"[^>]*content=\"([^\"]*)\"", RegexOption.IGNORE_CASE)
            .find(html)?.let { return it.groupValues[1] }
        Regex("<meta[^>]+content=\"([^\"]*)\"[^>]*(?:property|name)=\"$k\"", RegexOption.IGNORE_CASE)
            .find(html)?.let { return it.groupValues[1] }
        return ""
    }

    /** Objek JSON-LD pertama yang punya `numberOfEpisodes` atau bertipe Series. */
    private fun jsonLd(html: String): JSONObject? {
        for (m in Regex("<script[^>]+application/ld\\+json[^>]*>(.*?)</script>", OPSI).findAll(html)) {
            val o = runCatching { JSONObject(m.groupValues[1].trim()) }.getOrNull() ?: continue
            val graf = o.optJSONArray("@graph")
            if (graf != null) {
                for (i in 0 until graf.length()) {
                    val g = graf.optJSONObject(i) ?: continue
                    if (g.has("numberOfEpisodes") || g.optString("@type").contains("Series")) return g
                }
            }
            if (o.has("numberOfEpisodes") || o.optString("@type").contains("Series")) return o
        }
        return null
    }

    /** Dekode entitas yang sering muncul; `&#038;` wajib, kalau tidak parameter tanda tangan terpotong. */
    private fun decode(s: String): String = s
        .replace("&#038;", "&").replace("&#38;", "&")
        .replace("&amp;", "&").replace("&#8211;", "–").replace("&#8212;", "—")
        .replace("&#8216;", "‘").replace("&#8217;", "’")
        .replace("&#8220;", "“").replace("&#8221;", "”")
        .replace("&quot;", "\"").replace("&#039;", "'").replace("&nbsp;", " ")
        .replace("\\/", "/")

    private companion object {
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; SM-A536E) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/120.0.0.0 Mobile Safari/537.36"

        val OPSI = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)

        /**
         * Klien dengan cache disk (seperti klien API anime): semua balasan GET disimpan dengan
         * `max-age=0` supaya permintaan normal tetap ke jaringan, tapi entri tetap ada saat offline.
         */
        fun defaultClient(cacheDir: java.io.File? = null): OkHttpClient {
            val dasar = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .followRedirects(true)
            if (cacheDir != null) {
                dasar.cache(okhttp3.Cache(java.io.File(cacheDir, "http"), 24L * 1024 * 1024))
                    .addNetworkInterceptor(object : okhttp3.Interceptor {
                        override fun intercept(chain: okhttp3.Interceptor.Chain): okhttp3.Response {
                            val r = chain.proceed(chain.request())
                            if (!r.isSuccessful) return r
                            return r.newBuilder().header("Cache-Control", "public, max-age=0").build()
                        }
                    })
                    .addInterceptor(object : okhttp3.Interceptor {
                        override fun intercept(chain: okhttp3.Interceptor.Chain): okhttp3.Response {
                            val req = chain.request()
                            if (req.method != "GET") return chain.proceed(req)
                            return try {
                                chain.proceed(req)
                            } catch (e: java.io.IOException) {
                                // Jaringan putus: pakai salinan terakhir kalau ada.
                                chain.proceed(req.newBuilder().cacheControl(okhttp3.CacheControl.FORCE_CACHE).build())
                            }
                        }
                    })
            }
            return dasar.build()
        }
    }
}

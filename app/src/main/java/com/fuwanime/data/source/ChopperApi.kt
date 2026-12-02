package com.fuwanime.data.source

import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Klien API resmi aplikasi sumber (endpoint `/api/v1/...`): beranda bersection, detail per jenis
 * (anime/jav/comic), dan playback yang langsung memberi URL HLS. Jauh lebih stabil daripada
 * scraping HTML, dan menyediakan angka tayangan yang tidak ada di halaman web.
 */
class ChopperApi(
    private val pack: SourcePack,
    cacheDir: java.io.File? = null,
) : SourceGateway {

    private val akar = pack.apiBase.trimEnd('/')
    private val klien: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .apply {
            if (cacheDir != null) cache(okhttp3.Cache(java.io.File(cacheDir, "api"), 24L * 1024 * 1024))
        }
        .build()

    @Volatile
    override var pesanGagal: String? = null
        private set

    private fun get(jalur: String, kueri: String = ""): JSONObject {
        val url = akar + jalur + kueri
        val req = okhttp3.Request.Builder().url(url).get()
            .header("Accept", "application/json")
            .header("User-Agent", pack.headers["User-Agent"] ?: "okhttp/4.12.0")
            .build()
        klien.newCall(req).execute().use { r ->
            val isi = r.body?.string().orEmpty()
            if (!r.isSuccessful) error("Sumber ${pack.name}: HTTP ${r.code} untuk $jalur")
            return JSONObject(isi)
        }
    }

    private fun data(o: JSONObject): JSONObject = o.optJSONObject("data") ?: JSONObject()

    // ------------------------------------------------------------- beranda

    override fun home(): SourceHome {
        SourceCache.beranda(pack.id)?.let { return it }
        val d = data(get("/home"))

        val hero = ArrayList<SourceItem>()
        d.optJSONArray("hero")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { hero += item(it) }
        }

        val sections = ArrayList<SourceSection>()
        var heroDariSection: List<SourceItem> = emptyList()
        val kunciHero = pack.heroSection.trim().lowercase()
        d.optJSONArray("sections")?.let { arr ->
            for (i in 0 until arr.length()) {
                val s = arr.optJSONObject(i) ?: continue
                val judul = s.optString("title").ifBlank { s.optString("id") }
                val items = ArrayList<SourceItem>()
                s.optJSONArray("items")?.let { it2 ->
                    for (j in 0 until it2.length()) it2.optJSONObject(j)?.let { items += item(it) }
                }
                val unik = items.distinctBy { it.id.ifBlank { it.slug } }
                items.clear(); items.addAll(unik)
                if (items.isEmpty()) continue
                val id = s.optString("id")
                // Hero dicocokkan lewat id section ("popular") atau judul yang memuat kata kuncinya.
                val cocokHero = id.equals(pack.heroSection, true) ||
                    id == "popular" ||
                    (kunciHero.isNotEmpty() && judul.lowercase().contains(kunciHero))
                if (hero.isEmpty() && cocokHero) {
                    heroDariSection = items
                    continue
                }
                sections += SourceSection(
                    title = judul,
                    items = items,
                    id = id,
                    seeAll = s.optString("see_all").takeIf { it.isNotBlank() && it != "null" }.orEmpty(),
                    seeAllList = s.optString("see_all_list").takeIf { it.isNotBlank() && it != "null" }.orEmpty(),
                )
            }
        }
        val heroBersih = (if (hero.isNotEmpty()) hero else heroDariSection)
            .distinctBy { it.id.ifBlank { it.slug } }
        val hasil = SourceHome(heroBersih, sections)
        SourceCache.simpanBeranda(pack.id, hasil)
        return hasil
    }

    private fun item(o: JSONObject): SourceItem {
        val badges = ArrayList<String>()
        o.optJSONArray("badges")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.optString("label")?.takeIf { it.isNotBlank() }?.let { badges += it }
            }
        }
        val id = o.optString("id")
        val slug = o.optString("slug")
        val family = o.optString("type")
        // Ingat jenisnya: detail/playback butuh jalur yang benar (/anime, /jav, /comic) dan hanya
        // menerima id numerik — slug selalu 404.
        SourceCache.simpanJenis(id, family)
        SourceCache.simpanJenis(slug, family)
        return SourceItem(
            id = id,
            slug = slug,
            title = o.optString("title"),
            poster = o.optString("poster"),
            subtitle = o.optString("subtitle").let { if (it == "null") "" else it },
            views = o.optString("views").toLongOrNull() ?: o.optLong("views", 0),
            tags = badges.distinct(),
            family = family,
        )
    }

    // --------------------------------------------------------------- detail

    override fun detail(kunci: String): SourceDetail {
        val cacheKey = "${pack.id}|api|$kunci"
        SourceCache.detail(cacheKey)?.let { return it }

        // Jenis diambil dari ingatan (diisi saat kartu/pencarian diparse), lalu dicoba berurutan.
        // Endpoint hanya menerima id numerik; slug selalu 404.
        val (jenis, d) = muatDetail(kunci)

        val judul = d.optString("title").ifBlank { kunci }
        val poster = d.optString("poster").ifBlank { d.optString("cover") }
        val sinopsis = d.optString("synopsis").let { if (it == "null") "" else it }
        val views = d.optString("views").toLongOrNull() ?: 0

        val genre = ArrayList<String>()
        d.optJSONArray("genres")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }?.let { genre += it }
        }
        val cast = ArrayList<String>()
        d.optJSONArray("cast")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }?.let { cast += it }
        }
        val studio = ArrayList<String>()
        d.optJSONArray("studios")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }?.let { studio += it }
        }

        val chips = ArrayList<SourceChip>()
        genre.forEach { chips += SourceChip("Genre", it) }
        d.optString("status").takeIf { it.isNotBlank() && it != "null" }?.let { chips += SourceChip("Status", it) }
        d.optString("format").takeIf { it.isNotBlank() && it != "null" }?.let { chips += SourceChip("Tipe", it) }
        d.optString("censorship").takeIf { it.isNotBlank() && it != "null" }?.let { chips += SourceChip("Sensor", it) }
        d.optString("year").takeIf { it.isNotBlank() && it != "null" }?.let { chips += SourceChip("Rilis", it) }
        studio.firstOrNull()?.let { chips += SourceChip("Studio", it) }

        val items = ArrayList<SourceEpisode>()
        d.optJSONArray("episodes")?.let { arr ->
            for (i in 0 until arr.length()) {
                val e = arr.optJSONObject(i) ?: continue
                val nomor = e.optString("number")
                val epId = e.optString("id")
                SourceCache.simpanJenis(epId, jenis)
                items += SourceEpisode(
                    id = epId,
                    slug = e.optString("slug"),
                    label = "Episode $nomor",
                    number = nomor.toFloatOrNull() ?: 0f,
                )
            }
        }
        d.optJSONArray("chapters")?.let { arr ->
            for (i in 0 until arr.length()) {
                val c = arr.optJSONObject(i) ?: continue
                val nomor = c.optString("number")
                items += SourceEpisode(
                    id = nomor,
                    slug = nomor,
                    label = c.optString("title").ifBlank { nomor },
                    direct = true,
                )
            }
        }

        val selesai = SourceDetail(
            slug = d.optString("slug").ifBlank { kunci },
            title = judul,
            poster = poster,
            synopsis = sinopsis,
            chips = chips.distinct(),
            kind = if (items.size > 1) "series" else "single",
            items = if (items.isEmpty()) listOf(SourceEpisode(id = kunci, slug = kunci, label = pack.singleLabel, direct = true)) else items,
            tags = genre.take(4),
            views = views,
            studios = studio,
            cast = cast,
            code = d.optString("code").let { if (it == "null") "" else it },
            released = d.optString("released_at").takeIf { it.length > 6 }?.let { detikKeTanggal(it) }.orEmpty(),
            durationMin = d.optString("duration_min").toIntOrNull() ?: 0,
            censorship = d.optString("censorship").let { if (it == "null") "" else it },
            player = pack.player,
        )
        SourceCache.simpanDetail(cacheKey, selesai)
        return selesai
    }

    /** 1795777740 -> "2026-11-27" (tanggal rilis dari API berbentuk epoch detik). */
    private fun detikKeTanggal(nilai: String): String {
        val detik = nilai.toLongOrNull() ?: return ""
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        return fmt.format(java.util.Date(detik * 1000))
    }

    /** Jenis konten untuk sebuah id: dari cache beranda, fallback "anime". */
    /**
     * Detail harus memakai jalur jenis yang benar (/anime, /jav, /comic) dan id numerik. Urutan
     * percobaan: jenis yang diingat → tebakan lama dari tag beranda → anime, jav, comic.
     */
    private fun muatDetail(kunci: String): Pair<String, org.json.JSONObject> {
        val kandidat = (listOfNotNull(SourceCache.jenis(kunci), jenisDari(kunci)) + listOf("anime", "jav", "comic"))
            .filter { it.isNotBlank() }
            .distinct()
        for (j in kandidat) {
            val hasil = runCatching { data(get("/$j/$kunci")) }.getOrNull()
            if (hasil != null) {
                SourceCache.simpanJenis(kunci, j)
                return j to hasil
            }
        }
        throw java.io.IOException("Detail tidak ditemukan untuk $kunci")
    }

    private fun jenisDari(kunci: String): String {
        val dariBeranda = SourceCache.beranda(pack.id)?.let { h ->
            (h.hero + h.sections.flatMap { it.items }).firstOrNull { it.id == kunci }?.tags
        }
        val tag = dariBeranda?.firstOrNull { it.equals("JAV", true) || it.equals("Manga", true) || it.equals("Manhwa", true) || it.equals("Hentai", true) }
        return when {
            tag.equals("JAV", true) -> "jav"
            tag.equals("Manga", true) || tag.equals("Manhwa", true) -> "comic"
            else -> "anime"
        }
    }

    // ---------------------------------------------------------------- putar

    /**
     * /playback mengirim lebih dari satu server (HLS + MP4), jumlah subtitel, episode tetangga,
     * posisi lanjut, dan daftar episode — semuanya dipakai pemutar.
     */
    override fun playback(item: String): SourcePlayback? {
        val jenis = SourceCache.jenis(item) ?: jenisDari(item)
        if (jenis == "comic") return null
        val jalur = if (jenis == "jav") "/jav/$item/playback" else "/anime/episode/$item/playback"
        val d = runCatching { data(get(jalur)) }.getOrNull() ?: return null

        val servers = ArrayList<SourceServer>()
        d.optJSONArray("servers")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val url = o.optString("url")
                if (url.isBlank()) continue
                servers += SourceServer(
                    id = o.optString("id"),
                    name = o.optString("name").ifBlank { "Server ${i + 1}" },
                    kind = o.optString("kind"),
                    url = url,
                )
            }
        }
        if (servers.isEmpty()) return null

        val eps = ArrayList<Pair<String, String>>()
        d.optJSONArray("episodes")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                val nomor = o.optString("number")
                eps += id to (o.optString("title").ifBlank { "Episode $nomor" })
            }
        }

        val prev = d.optJSONObject("prev")?.optString("id")?.takeIf { it.isNotBlank() }
        val next = d.optJSONObject("next")?.optString("id")?.takeIf { it.isNotBlank() }

        return SourcePlayback(
            servers = servers,
            subtitles = d.optJSONArray("subtitles")?.length() ?: 0,
            prevId = prev,
            nextId = next,
            resumeMs = d.optString("resume_ms").toLongOrNull() ?: d.optLong("resume_ms", 0),
            episodes = eps,
        )
    }

    override fun streamUrl(item: String): Pair<String, Map<String, String>>? {
        pesanGagal = null
        val jenis = SourceCache.jenis(item) ?: jenisDari(item)
        val jalur = when (jenis) {
            "jav" -> "/jav/$item/playback"
            "comic" -> return null
            else -> "/anime/episode/$item/playback"
        }
        val d = runCatching { data(get(jalur)) }.onFailure {
            pesanGagal = "playback: ${it.message}"
        }.getOrNull() ?: return null

        val servers = d.optJSONArray("servers")
        if (servers == null || servers.length() == 0) {
            pesanGagal = "server tidak tersedia di balasan playback"
            return null
        }
        val pilih = servers.optJSONObject(d.optInt("default_server", 0).coerceIn(0, servers.length() - 1))
            ?: servers.optJSONObject(0)
        val url = pilih?.optString("url").orEmpty()
        if (url.isBlank()) {
            pesanGagal = "URL server kosong"
            return null
        }
        return url to streamHeaders()
    }

    override fun playPage(item: String): String? = null

    override fun streamHeaders(): Map<String, String> = mapOf(
        "User-Agent" to (pack.headers["User-Agent"] ?: "okhttp/4.12.0"),
        "Accept" to "*/*",
        // Tanpa Referer situs, CDN membalas 403 (terbukti: 200 hanya dengan header ini).
        "Referer" to (pack.base.trimEnd('/') + pack.streamReferer),
    )

    override fun search(query: String): List<SourceItem> {
        val q = java.net.URLEncoder.encode(query.trim(), "UTF-8")
        val d = data(get("/search", "?q=$q"))
        val out = ArrayList<SourceItem>()
        d.optJSONArray("items")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { out += item(it) }
        }
        return out
    }

    /** Ambil nilai string pertama yang tidak kosong dari beberapa nama kunci. */
    private fun org.json.JSONObject.firstStr(vararg keys: String): String =
        keys.firstNotNullOfOrNull { k -> optString(k).takeIf { it.isNotBlank() && it != "null" } } ?: ""

    /** /notification → { items: [...], unread: n }. Bentuk item belum terdokumentasi, jadi dibaca defensif. */
    override fun notifications(): List<SourceNotice> {
        val d = runCatching { data(get("/notification")) }.getOrNull() ?: return emptyList()
        val out = ArrayList<SourceNotice>()
        d.optJSONArray("items")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val judul = o.firstStr("title", "subject", "name", "heading")
                val isi = o.firstStr("body", "message", "content", "description")
                if (judul.isBlank() && isi.isBlank()) continue
                out += SourceNotice(
                    title = judul.ifBlank { "Pengumuman" },
                    body = isi,
                    date = o.firstStr("created_at", "date", "published_at", "time"),
                    unread = !o.optBoolean("is_read", false),
                )
            }
        }
        return out
    }

    /** "Lihat semua" memakai /<jenis>?list=<daftar>&page=N (mis. /anime?list=latest, /comic?list=popular). */
    override fun catalogList(jenis: String, list: String, page: Int): List<SourceItem> {
        val cacheKey = "${pack.id}|api|daftar|$jenis|$list|$page"
        SourceCache.daftar(cacheKey)?.let { return it }
        val q = buildString {
            if (list.isNotBlank()) append("?list=").append(java.net.URLEncoder.encode(list, "UTF-8"))
            append(if (list.isNotBlank()) "&" else "?").append("page=").append(page)
        }
        val d = data(get("/$jenis$q"))
        val out = ArrayList<SourceItem>()
        d.optJSONArray("items")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { out += item(it) }
        }
        SourceCache.simpanDaftar(cacheKey, out)
        return out
    }

    /** /genre → 119 genre bertaxonomy "genre" (dipakai layar Jelajah). */
    override fun genres(): List<SourceGenre> {
        val cacheKey = "${pack.id}|api|genres"
        SourceCache.daftarGenre(cacheKey)?.let { return it }
        val d = data(get("/genre"))
        val out = ArrayList<SourceGenre>()
        d.optJSONArray("items")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val slug = o.optString("slug")
                val nama = o.optString("name")
                if (slug.isBlank() || nama.isBlank()) continue
                if (!o.optString("taxonomy").equals("genre", true)) continue
                out += SourceGenre(slug = slug, name = nama, count = o.optInt("count", 0))
            }
        }
        val hasil = out.sortedBy { it.name.lowercase() }
        SourceCache.simpanGenre(cacheKey, hasil)
        return hasil
    }

    /** /anime?genre=<slug>&page=N → 24 kartu per halaman. */
    override fun catalog(genreSlug: String, page: Int): List<SourceItem> {
        val cacheKey = "${pack.id}|api|katalog|$genreSlug|$page"
        SourceCache.daftar(cacheKey)?.let { return it }
        val d = data(get("/anime", "?genre=" + java.net.URLEncoder.encode(genreSlug, "UTF-8") + "&page=$page"))
        val out = ArrayList<SourceItem>()
        d.optJSONArray("items")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { out += item(it) }
        }
        SourceCache.simpanDaftar(cacheKey, out)
        return out
    }
}

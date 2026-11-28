package com.fuwanime.data.source

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.jsoup.Jsoup
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Mesin kecil untuk menjalankan [SourcePack] — semua bentuk situs datang dari paket (data),
 * bukan dari kode. Dipakai untuk sumber yang katalognya WordPress dan player-nya memakai
 * URL bertanda tangan (HLS/MP4) yang harus diambil dari halaman player.
 */
class SourceEngine(
    private val pack: SourcePack,
    private val client: OkHttpClient = defaultClient(),
) {

    private val ua = pack.headers["User-Agent"] ?: USER_AGENT
    private val acceptLanguage = pack.headers["Accept-Language"] ?: "id-ID,id;q=0.9,en;q=0.8"

    private fun abs(path: String): String =
        if (path.startsWith("http")) path else pack.base.trimEnd('/') + "/" + path.trimStart('/')

    private fun get(path: String, referer: String? = null, playerHeaders: Boolean = false): String {
        val b = Request.Builder().url(abs(path)).header("User-Agent", ua)
        if (playerHeaders) {
            // Resep yang terbukti: tanpa header ini halaman player membalas 403 "Fake Referer terdeteksi".
            b.header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            b.header("Accept-Language", acceptLanguage)
            b.header("sec-ch-ua", "\"Chromium\";v=\"120\", \"Not:A-Brand\";v=\"99\"")
            b.header("sec-ch-ua-mobile", "?1")
            b.header("sec-ch-ua-platform", "\"Android\"")
            b.header("Sec-Fetch-Dest", "iframe")
            b.header("Sec-Fetch-Mode", "navigate")
            b.header("Sec-Fetch-Site", "same-origin")
            b.header("Upgrade-Insecure-Requests", "1")
        }
        referer?.let { b.header("Referer", abs(it)) }
        client.newCall(b.build()).execute().use { r ->
            if (!r.isSuccessful) error("Sumber ${pack.name}: HTTP ${r.code} untuk $path")
            return r.body?.string().orEmpty()
        }
    }

    /** Daftar terbaru. WordPress REST (`slug` + `title.rendered`) atau array hasil pencarian (`url`). */
    fun list(page: Int = 1): List<SourceItem> =
        parseItems(get(pack.listPath.replace("{page}", page.toString())))

    fun search(query: String): List<SourceItem> {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        return parseItems(get(pack.searchPath.replace("{query}", q)))
    }

    private fun parseItems(body: String): List<SourceItem> {
        val out = ArrayList<SourceItem>()
        val json = runCatching { JSONArray(body) }.getOrNull()
        if (json != null) {
            for (i in 0 until json.length()) {
                val o = json.optJSONObject(i) ?: continue
                val slug = o.optString("slug").ifBlank {
                    o.optString("url").trimEnd('/').substringAfterLast('/')
                }
                if (slug.isBlank()) continue
                val title = o.optJSONObject("title")?.optString("rendered")
                    ?.replace(Regex("<[^>]+>"), "")?.trim()
                    ?: o.optString("title").ifBlank { slug.replace('-', ' ') }
                // Poster gratis dari request yang sama: yoast_head_json.og_image[0].url
                val poster = o.optJSONObject("yoast_head_json")
                    ?.optJSONArray("og_image")?.optJSONObject(0)?.optString("url")
                    ?: o.optString("jetpack_featured_media_url")
                out += SourceItem(slug = slug, title = title, poster = poster.orEmpty())
            }
            return out
        }
        // Cadangan: HTML dengan tautan episode/seri.
        val doc = Jsoup.parse(body, pack.base)
        doc.select("a[href]").mapNotNullTo(out) { a ->
            val href = a.absUrl("href").ifBlank { a.attr("href") }
            val m = Regex(pack.episodeRegex).find(href) ?: return@mapNotNullTo null
            val slug = href.trimEnd('/').substringAfterLast('/')
            SourceItem(slug = slug, title = a.attr("title").ifBlank { a.text() }.trim(), number = m.groupValues[1])
        }
        return out.distinctBy { it.slug }
    }

    fun detail(slug: String): SourceDetail {
        val path = pack.detailPath.replace("{slug}", slug)
        val html = get(path)
        val doc = Jsoup.parse(html, pack.base)
        val title = doc.selectFirst("meta[property=og:title]")?.attr("content")?.ifBlank { null }
            ?: doc.title()
        val poster = doc.selectFirst("meta[property=og:image]")?.attr("content").orEmpty()
        val synopsis = doc.selectFirst("meta[property=og:description]")?.attr("content")
            ?: doc.selectFirst("meta[name=description]")?.attr("content").orEmpty()
        val vid = Regex(pack.vidRegex).find(html)?.groupValues?.get(1).orEmpty()

        val eps = ArrayList<SourceEpisode>()
        for (a in doc.select("a[href]")) {
            val href = a.absUrl("href").ifBlank { a.attr("href") }
            val m = Regex(pack.episodeRegex).find(href) ?: continue
            val s = href.trimEnd('/').substringAfterLast('/')
            eps += SourceEpisode(
                slug = s,
                label = "Episode ${m.groupValues[1]}",
                number = m.groupValues[1].toFloatOrNull() ?: -1f,
            )
        }
        val unique = eps.distinctBy { it.slug }.sortedBy { it.number }
        return SourceDetail(title = title, poster = poster, synopsis = synopsis, vid = vid, episodes = unique)
    }

    /**
     * URL stream langsung (HLS/MP4 bertanda tangan). Ambil halaman player, dekode entitas HTML
     * (`&#038;` → `&`, kalau tidak parameter tanda tangan ikut terpotong), lalu ekstrak URL-nya.
     */
    fun streamUrl(slug: String): String? {
        val detailPath = pack.detailPath.replace("{slug}", slug)
        val detailHtml = get(detailPath)
        val vid = Regex(pack.vidRegex).find(detailHtml)?.groupValues?.get(1) ?: return null
        val playPath = pack.playPath.replace("{vid}", vid)
        val playerHtml = get(playPath, referer = detailPath, playerHeaders = true)
        val decoded = playerHtml
            .replace("&#038;", "&").replace("&amp;", "&")
            .replace("\\/", "/")
        return Regex(pack.streamRegex).find(decoded)?.value
    }

    /** Header yang dibutuhkan CDN saat memutar. */
    fun streamHeaders(): Map<String, String> = mapOf(
        "User-Agent" to ua,
        "Referer" to abs(pack.streamReferer),
    )

    private companion object {
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; SM-A536E) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/120.0.0.0 Mobile Safari/537.36"

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }
}
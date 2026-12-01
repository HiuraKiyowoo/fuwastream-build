package com.fuwanime.data.source

/**
 * Cache dalam memori untuk beranda/detail sumber: pindah kategori (Anime ↔ Hentai) tidak
 * memicu loading ulang. TTL pendek supaya isi tetap segar; lapisan disk ditangani OkHttp.
 */
object SourceCache {

    private const val TTL_MS = 10 * 60 * 1000L

    private class Entri<T>(val nilai: T, val waktu: Long)

    private val beranda = HashMap<String, Entri<SourceHome>>()
    private val detail = HashMap<String, Entri<SourceDetail>>()
    private val genre = HashMap<String, Entri<List<SourceGenre>>>()
    /** kunci (id atau slug, juga id episode) → "anime" | "jav" | "comic". */
    private val jenis = HashMap<String, String>()
    private val katalog = HashMap<String, Entri<List<SourceItem>>>()

    @Synchronized
    fun beranda(id: String): SourceHome? = beranda[id]?.takeIf { masihSegar(it.waktu) }?.nilai

    @Synchronized
    fun simpanBeranda(id: String, nilai: SourceHome) {
        beranda[id] = Entri(nilai, System.currentTimeMillis())
    }

    @Synchronized
    fun detail(kunci: String): SourceDetail? = detail[kunci]?.takeIf { masihSegar(it.waktu) }?.nilai

    @Synchronized
    fun simpanDetail(kunci: String, nilai: SourceDetail) {
        detail[kunci] = Entri(nilai, System.currentTimeMillis())
    }

    @Synchronized
    fun daftar(kunci: String): List<SourceItem>? = katalog[kunci]?.takeIf { masihSegar(it.waktu) }?.nilai

    @Synchronized
    fun simpanDaftar(kunci: String, nilai: List<SourceItem>) {
        katalog[kunci] = Entri(nilai, System.currentTimeMillis())
    }

    @Synchronized
    fun daftarGenre(kunci: String): List<SourceGenre>? = genre[kunci]?.takeIf { masihSegar(it.waktu) }?.nilai

    @Synchronized
    fun simpanGenre(kunci: String, nilai: List<SourceGenre>) {
        genre[kunci] = Entri(nilai, System.currentTimeMillis())
    }

    @Synchronized
    fun jenis(kunci: String): String? = jenis[kunci]

    @Synchronized
    fun simpanJenis(kunci: String, family: String) {
        if (kunci.isNotBlank() && family.isNotBlank()) jenis[kunci] = family
    }

    /** Buang cache satu sumber (dipakai tombol "Coba lagi"). */
    @Synchronized
    fun bersihkan(id: String) {
        beranda.remove(id)
        detail.keys.filter { it.startsWith("$id|") }.forEach { detail.remove(it) }
    }

    private fun masihSegar(waktu: Long) = System.currentTimeMillis() - waktu < TTL_MS
}

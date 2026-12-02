package com.fuwanime.data.source

/** Kontrak yang dipakai UI, supaya sumber HTML dan sumber API bisa bertukar tanpa mengubah layar. */
interface SourceGateway {
    /** Pesan terakhir saat stream gagal diambil (null kalau tidak ada masalah). */
    val pesanGagal: String?

    fun home(): SourceHome

    /** [kunci] = id numerik (mode API) atau slug (mode HTML). */
    fun detail(kunci: String): SourceDetail

    /** URL stream + header untuk pemutar. */
    fun streamUrl(item: String): Pair<String, Map<String, String>>?

    /** Halaman web pemutar (cadangan kalau CDN menolak permintaan aplikasi). */
    fun playPage(item: String): String?

    fun streamHeaders(): Map<String, String>

    /** Cari judul; dipakai kalau layar pencarian sumber dipakai. */
    fun search(query: String): List<SourceItem>

    /** Semua server + episode tetangga untuk satu episode; null kalau endpoint tidak ada. */
    fun playback(item: String): SourcePlayback? = null

    /** Notifikasi/announcement dari sumber; kosong kalau endpoint tidak ada. */
    fun notifications(): List<SourceNotice> = emptyList()

    /** Genre untuk layar Jelajah; kosong kalau sumber tidak menyediakannya. */
    fun genres(): List<SourceGenre> = emptyList()

    /** "Lihat semua": /<jenis>?list=<daftar>&page=N. Kosong kalau tidak didukung. */
    fun catalogList(jenis: String, list: String, page: Int): List<SourceItem> = emptyList()

    /** Katalog satu genre, satu halaman (24 item). Kosong kalau tidak didukung. */
    fun catalog(genreSlug: String, page: Int): List<SourceItem> = emptyList()
}

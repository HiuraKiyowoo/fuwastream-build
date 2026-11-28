package com.fuwanime.data.source

/**
 * Coba [utama] (API), dan kalau gagal apa pun penyebabnya, pakai [cadangan] (scraping HTML).
 * Tujuannya: satu endpoint bermasalah tidak boleh membuat layar kosong atau aplikasi berhenti.
 */
class GerbangCadangan(
    private val utama: SourceGateway,
    private val cadangan: SourceGateway,
) : SourceGateway {

    override val pesanGagal: String?
        get() = utama.pesanGagal ?: cadangan.pesanGagal

    override fun home(): SourceHome =
        runCatching { utama.home() }
            .getOrElse { runCatching { cadangan.home() }.getOrThrow() }

    override fun detail(kunci: String): SourceDetail =
        runCatching { utama.detail(kunci) }
            .getOrElse { runCatching { cadangan.detail(kunci) }.getOrThrow() }

    override fun streamUrl(item: String): Pair<String, Map<String, String>>? =
        runCatching { utama.streamUrl(item) }.getOrNull()
            ?: runCatching { cadangan.streamUrl(item) }.getOrNull()

    override fun playPage(item: String): String? =
        runCatching { utama.playPage(item) }.getOrNull()
            ?: runCatching { cadangan.playPage(item) }.getOrNull()

    override fun streamHeaders(): Map<String, String> =
        runCatching { utama.streamHeaders() }.getOrDefault(emptyMap())

    override fun search(query: String): List<SourceItem> =
        runCatching { utama.search(query) }
            .getOrElse { runCatching { cadangan.search(query) }.getOrDefault(emptyList()) }
}

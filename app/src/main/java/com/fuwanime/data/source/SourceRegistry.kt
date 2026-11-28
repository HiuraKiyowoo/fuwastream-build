package com.fuwanime.data.source

import android.content.Context
import com.squareup.moshi.Moshi

/** Memuat paket sumber yang dibundel di folder `assets/sources` (nantinya juga dari repo GitHub). */
class SourceRegistry(private val context: Context) {

    private val adapter = Moshi.Builder().build().adapter(SourcePack::class.java)

    fun bundled(): List<SourcePack> {
        val names = runCatching { context.assets.list("sources")?.toList() }.getOrNull().orEmpty()
        return names.filter { it.endsWith(".json") }.mapNotNull { name ->
            runCatching {
                context.assets.open("sources/$name").bufferedReader().use { adapter.fromJson(it.readText()) }
            }.getOrNull()
        }
    }

    fun pack(id: String): SourcePack? = bundled().firstOrNull { it.id == id }

    /** Sumber dengan `apiBase` memakai API JSON; sisanya scraping HTML. */
    fun gerbang(pack: SourcePack): SourceGateway {
        val dir = java.io.File(context.cacheDir, "sumber-${pack.id}")
        val html = SourceEngine(pack, dir)
        // API dulu; kalau bermasalah, scraping HTML jadi jaring pengaman (tidak boleh crash/kosong).
        return if (pack.apiBase.isNotBlank()) GerbangCadangan(ChopperApi(pack, dir), html) else html
    }

    fun engine(id: String): SourceGateway? = pack(id)?.let { gerbang(it) }
}

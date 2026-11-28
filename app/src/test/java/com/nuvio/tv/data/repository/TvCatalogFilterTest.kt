package com.nuvio.tv.data.repository

import com.nuvio.tv.domain.model.CatalogDescriptor
import com.nuvio.tv.domain.model.ContentType
import org.junit.Assert.assertEquals
import org.junit.Test

class TvCatalogFilterTest {

    @Test
    fun `filterLiveTvCatalogs excludes movie and series VOD catalogs while keeping live TV catalogs`() {
        val catalogs = listOf(
            CatalogDescriptor(type = ContentType.MOVIE, rawType = "movie", id = "top_movies", name = "Filmes Populares"),
            CatalogDescriptor(type = ContentType.SERIES, rawType = "series", id = "top_series", name = "Séries em Alta"),
            CatalogDescriptor(type = ContentType.TV, rawType = "tv", id = "br_channels", name = "Canais Abertos"),
            CatalogDescriptor(type = ContentType.UNKNOWN, rawType = "events", id = "live_sports", name = "Esportes Ao Vivo")
        )

        val filtered = TvChannelsRepository.filterLiveTvCatalogs(catalogs)

        assertEquals(listOf("br_channels", "live_sports"), filtered.map { it.id })
    }
}

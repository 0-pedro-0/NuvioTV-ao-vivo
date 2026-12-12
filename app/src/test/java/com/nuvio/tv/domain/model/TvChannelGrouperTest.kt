package com.nuvio.tv.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class TvChannelGrouperTest {

    private fun ch(id: String, name: String, addon: String = "Iracemaflix", cat: String = "TV ao vivo") = TvChannelItem(
        id = id,
        type = "tv",
        name = name,
        addonName = addon,
        addonManifestUrl = "https://addon.example",
        catalogId = "tv",
        catalogName = cat
    )

    @Test
    fun `groups quality variants of same channel while keeping distinct numbered channels separate`() {
        val input = listOf(
            ch("1", "ESPN 2 4K"),
            ch("2", "ESPN 2 FHD"),
            ch("3", "ESPN 2 FHD [H265]"),
            ch("4", "ESPN 2 HD"),
            ch("5", "ESPN 2 SD"),
            ch("6", "ESPN HD"),
            ch("7", "Globo SP HD"),
            ch("8", "Globo RJ HD")
        )

        val grouped = TvChannelGrouper.groupChannels(input)

        assertEquals(4, grouped.size)
        val espn2 = grouped.first { it.name == "ESPN 2" }
        assertEquals(5, espn2.variants.size)
        assertEquals(listOf("FHD", "FHD H265", "4K", "HD", "SD"), espn2.variants.map { it.qualityLabel })

        val espn = grouped.first { it.name == "ESPN" }
        assertEquals(1, espn.variants.size)
        assertEquals("HD", espn.variants.first().qualityLabel)

        val globoSp = grouped.first { it.name == "Globo SP" }
        val globoRj = grouped.first { it.name == "Globo RJ" }
        assertNotEquals(globoSp.stableKey(), globoRj.stableKey())
    }

    @Test
    fun `deduplicates repeated addon prefix in source subtitle`() {
        assertEquals(
            "Iracemaflix • TV ao vivo",
            TvChannelGrouper.formatSourceSubtitle("Iracemaflix", "Iracemaflix • TV ao vivo")
        )
        assertEquals(
            "Iracemaflix • Esportes",
            TvChannelGrouper.formatSourceSubtitle("Iracemaflix", "Esportes")
        )
        assertEquals(
            "Iracemaflix",
            TvChannelGrouper.formatSourceSubtitle("Iracemaflix", "Iracemaflix")
        )
    }
}

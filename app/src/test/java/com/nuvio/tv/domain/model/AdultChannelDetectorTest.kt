package com.nuvio.tv.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdultChannelDetectorTest {

    @Test
    fun `detects adult brands and +18 tags while whitelisting Adult Swim`() {
        val adultBrand = TvChannelItem(
            id = "ch1",
            type = "tv",
            name = "Sexy Hot HD",
            addonName = "IPTV",
            addonManifestUrl = "https://example.com",
            catalogId = "canais",
            catalogName = "Canais"
        )
        val adultGenre = TvChannelItem(
            id = "ch2",
            type = "tv",
            name = "Canal Noturno",
            genres = listOf("Canais +18"),
            addonName = "IPTV",
            addonManifestUrl = "https://example.com",
            catalogId = "canais",
            catalogName = "Canais"
        )
        val adultSwim = TvChannelItem(
            id = "ch3",
            type = "tv",
            name = "Adult Swim HD",
            genres = listOf("Desenhos"),
            addonName = "IPTV",
            addonManifestUrl = "https://example.com",
            catalogId = "canais",
            catalogName = "Canais"
        )

        assertTrue(AdultChannelDetector.isAdult(adultBrand))
        assertTrue(AdultChannelDetector.isAdult(adultGenre))
        assertFalse(AdultChannelDetector.isAdult(adultSwim))
    }
}

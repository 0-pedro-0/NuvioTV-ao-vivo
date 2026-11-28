package com.nuvio.tv.data.repository.epg

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.StringReader

class XmlTvParserStreamingTest {

    @Test
    fun `parseStream parses multiline channels and programmes across chunk boundaries`() {
        val refEpoch = XmlTvParser.parseXmlTvDate("20261128140000 +0000")!!
        val xml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8"?><tv>""")
            // Pad to cross internal buffer chunks
            append("<!-- ").append("x".repeat(9000)).append(" -->")
            append(
                """
                <channel id="Globo.br">
                    <display-name>Globo HD</display-name>
                    <display-name>TV Globo</display-name>
                    <icon src="https://img.example/globo.png" />
                </channel>
                <programme start="20261128133000 +0000" stop="20261128143000 +0000" channel="Globo.br">
                    <title lang="pt">Jornal Hoje &amp; Ao Vivo</title>
                    <desc lang="pt">Notícias do dia</desc>
                    <category>Jornalismo</category>
                </programme>
                <programme start="20261128050000 +0000" stop="20261128060000 +0000" channel="Globo.br">
                    <title lang="pt">Programa Muito Antigo Fora da Janela</title>
                </programme>
                <programme start="20261130180000 +0000" stop="20261130190000 +0000" channel="Globo.br">
                    <title lang="pt">Programa Daqui 2 Dias Fora da Janela</title>
                </programme>
                </tv>
                """.trimIndent()
            )
        }

        val result = XmlTvParser.parseStream(
            reader = StringReader(xml),
            referenceEpochMs = refEpoch,
            windowPastHours = 3L,
            windowFutureHours = 24L
        )

        assertTrue(result.channels.containsKey("Globo.br"))
        assertEquals(listOf("Globo HD", "TV Globo"), result.channels["Globo.br"]?.displayNames)
        assertEquals("https://img.example/globo.png", result.channels["Globo.br"]?.iconUrl)

        val globoProgs = result.programsByChannelId["Globo.br"].orEmpty()
        assertEquals(1, globoProgs.size)
        assertEquals("Jornal Hoje & Ao Vivo", globoProgs.first().title)
        assertEquals("Notícias do dia", globoProgs.first().description)
        assertFalse(globoProgs.any { it.title.contains("Fora da Janela") })
    }
}

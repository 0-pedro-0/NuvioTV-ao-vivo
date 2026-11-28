package com.nuvio.tv.data.repository.epg

import java.io.Reader
import java.io.StringReader

data class XmlTvChannel(
    val id: String,
    val displayNames: List<String> = emptyList(),
    val iconUrl: String? = null,
)

data class XmlTvParseResult(
    val channels: Map<String, XmlTvChannel>,
    val programsByChannelId: Map<String, List<EpgProgram>>,
    val totalProgramsParsed: Int,
)

object XmlTvParser {

    fun parse(
        xmlContent: String,
        referenceEpochMs: Long = System.currentTimeMillis(),
        windowPastHours: Long = 3L,
        windowFutureHours: Long = 24L,
    ): XmlTvParseResult {
        return parseStream(
            reader = StringReader(xmlContent),
            referenceEpochMs = referenceEpochMs,
            windowPastHours = windowPastHours,
            windowFutureHours = windowFutureHours
        )
    }

    /**
     * Faz o parse de um fluxo XMLTV em pequenos blocos (streaming), evitando alocar
     * dezenas de megabytes de String na RAM limitada de dispositivos como Mi TV Stick 4K (2GB).
     */
    fun parseStream(
        reader: Reader,
        referenceEpochMs: Long = System.currentTimeMillis(),
        windowPastHours: Long = 3L,
        windowFutureHours: Long = 24L,
        maxProgramsPerChannel: Int = 60,
    ): XmlTvParseResult {
        val minEpoch = referenceEpochMs - (windowPastHours * 3600_000L)
        val maxEpoch = referenceEpochMs + (windowFutureHours * 3600_000L)

        val channels = mutableMapOf<String, XmlTvChannel>()
        val programsMap = mutableMapOf<String, MutableList<EpgProgram>>()
        var totalParsed = 0

        val buf = StringBuilder(16 * 1024)
        val chunk = CharArray(8 * 1024)
        var eof = false

        fun fillBuffer(minNeeded: Int): Boolean {
            while (!eof && buf.length < minNeeded) {
                val read = reader.read(chunk)
                if (read == -1) {
                    eof = true
                } else if (read > 0) {
                    buf.append(chunk, 0, read)
                }
            }
            return buf.isNotEmpty()
        }

        while (true) {
            if (!fillBuffer(32) && buf.isEmpty()) break

            val chIdx = findTagStart(buf, "<channel")
            val prIdx = findTagStart(buf, "<programme")

            val nextIdx = when {
                chIdx == -1 && prIdx == -1 -> -1
                chIdx == -1 -> prIdx
                prIdx == -1 -> chIdx
                else -> minOf(chIdx, prIdx)
            }

            if (nextIdx == -1) {
                if (eof) break
                val keep = minOf(16, buf.length)
                buf.delete(0, buf.length - keep)
                val read = reader.read(chunk)
                if (read == -1) {
                    eof = true
                    break
                } else if (read > 0) {
                    buf.append(chunk, 0, read)
                }
                continue
            }

            if (nextIdx > 0) {
                buf.delete(0, nextIdx)
            }

            val isChannelTag = buf.startsWith("<channel")
            val closeToken = if (isChannelTag) "</channel>" else "</programme>"

            // Ensure header '>' is available
            while (!eof && buf.indexOf(">") == -1 && buf.length < 65_536) {
                val read = reader.read(chunk)
                if (read == -1) eof = true else if (read > 0) buf.append(chunk, 0, read)
            }

            val tagClose = buf.indexOf(">")
            if (tagClose == -1) break

            val isSelfClosing = tagClose > 0 && buf[tagClose - 1] == '/'
            var blockEnd: Int
            if (isSelfClosing) {
                blockEnd = tagClose + 1
            } else {
                var closeIdx = buf.indexOf(closeToken, tagClose + 1)
                while (!eof && closeIdx == -1 && buf.length < 65_536) {
                    val read = reader.read(chunk)
                    if (read == -1) {
                        eof = true
                    } else if (read > 0) {
                        buf.append(chunk, 0, read)
                        closeIdx = buf.indexOf(closeToken, tagClose + 1)
                    }
                }
                if (closeIdx == -1) {
                    // Tag malformada ou truncada no fim do arquivo: avança além de '>'
                    buf.delete(0, tagClose + 1)
                    continue
                }
                blockEnd = closeIdx + closeToken.length
            }

            val header = buf.substring(0, tagClose)
            val body = if (isSelfClosing) "" else buf.substring(tagClose + 1, blockEnd - closeToken.length)
            buf.delete(0, blockEnd)

            if (isChannelTag) {
                val channelId = extractAttribute(header, "id")
                if (!channelId.isNullOrBlank()) {
                    val names = mutableListOf<String>()
                    var iconUrl: String? = null
                    if (body.isNotEmpty()) {
                        var nameCursor = 0
                        while (nameCursor < body.length) {
                            val nStart = body.indexOf("<display-name", nameCursor)
                            if (nStart == -1) break
                            val nClose = body.indexOf('>', nStart)
                            if (nClose == -1) break
                            val nEnd = body.indexOf("</display-name>", nClose)
                            if (nEnd == -1) break
                            val nameText = body.substring(nClose + 1, nEnd).decodeXml().trim()
                            if (nameText.isNotBlank()) names.add(nameText)
                            nameCursor = nEnd + 15
                        }
                        val iconStart = body.indexOf("<icon", 0)
                        if (iconStart != -1) {
                            val iconClose = body.indexOf('>', iconStart)
                            if (iconClose != -1) {
                                iconUrl = extractAttribute(body.substring(iconStart, iconClose), "src")
                            }
                        }
                    }
                    channels[channelId] = XmlTvChannel(
                        id = channelId,
                        displayNames = names,
                        iconUrl = iconUrl
                    )
                }
            } else {
                val channelId = extractAttribute(header, "channel")
                val startStr = extractAttribute(header, "start")
                val stopStr = extractAttribute(header, "stop")
                if (!channelId.isNullOrBlank() && !startStr.isNullOrBlank() && !stopStr.isNullOrBlank()) {
                    val startEpoch = parseXmlTvDate(startStr)
                    val stopEpoch = parseXmlTvDate(stopStr)
                    if (startEpoch != null && stopEpoch != null && stopEpoch > startEpoch &&
                        stopEpoch >= minEpoch && startEpoch <= maxEpoch
                    ) {
                        var title: String? = null
                        var desc: String? = null
                        var category: String? = null
                        var iconUrl: String? = null

                        if (body.isNotEmpty()) {
                            title = extractTagText(body, "<title", "</title>")
                            desc = extractTagText(body, "<desc", "</desc>")
                            category = extractTagText(body, "<category", "</category>")
                            val iStart = body.indexOf("<icon", 0)
                            if (iStart != -1) {
                                val iClose = body.indexOf('>', iStart)
                                if (iClose != -1) {
                                    iconUrl = extractAttribute(body.substring(iStart, iClose), "src")
                                }
                            }
                        }

                        if (!title.isNullOrBlank()) {
                            val list = programsMap.getOrPut(channelId) { mutableListOf() }
                            if (list.size < maxProgramsPerChannel * 2) {
                                list.add(
                                    EpgProgram(
                                        id = "$channelId:$startEpoch",
                                        channelId = channelId,
                                        title = title,
                                        description = desc,
                                        startEpochMs = startEpoch,
                                        endEpochMs = stopEpoch,
                                        category = category,
                                        iconUrl = iconUrl
                                    )
                                )
                                totalParsed++
                            }
                        }
                    }
                }
            }
        }

        var retainedCount = 0
        val sortedPrograms = programsMap.mapValues { (_, list) ->
            val sorted = list.sortedBy { it.startEpochMs }.take(maxProgramsPerChannel)
            retainedCount += sorted.size
            sorted
        }

        return XmlTvParseResult(
            channels = channels,
            programsByChannelId = sortedPrograms,
            totalProgramsParsed = if (retainedCount > 0) retainedCount else totalParsed,
        )
    }

    private fun findTagStart(buf: StringBuilder, tagPrefix: String): Int {
        var from = 0
        val plen = tagPrefix.length
        while (from <= buf.length - plen) {
            val idx = buf.indexOf(tagPrefix, from)
            if (idx == -1) return -1
            val afterIdx = idx + plen
            if (afterIdx >= buf.length) {
                // Pode estar cortado na borda do chunk; trate como candidato para carregar mais bytes
                return idx
            }
            val nextCh = buf[afterIdx]
            if (nextCh == ' ' || nextCh == '>' || nextCh == '/' || nextCh == '\t' || nextCh == '\n' || nextCh == '\r') {
                return idx
            }
            from = idx + 1
        }
        return -1
    }

    private fun extractTagText(body: String, openPrefix: String, closeTag: String): String? {
        val start = body.indexOf(openPrefix, 0)
        if (start == -1) return null
        val close = body.indexOf('>', start)
        if (close == -1) return null
        val end = body.indexOf(closeTag, close + 1)
        if (end == -1) return null
        return body.substring(close + 1, end).decodeXml().trim()
    }

    fun extractAttribute(header: String, attrName: String): String? {
        val patternDouble = "$attrName=\""
        val idxD = header.indexOf(patternDouble)
        if (idxD != -1) {
            val vStart = idxD + patternDouble.length
            val vEnd = header.indexOf('"', vStart)
            if (vEnd != -1) {
                return header.substring(vStart, vEnd).trim()
            }
        }

        val patternSingle = "$attrName='"
        val idxS = header.indexOf(patternSingle)
        if (idxS != -1) {
            val vStart = idxS + patternSingle.length
            val vEnd = header.indexOf('\'', vStart)
            if (vEnd != -1) {
                return header.substring(vStart, vEnd).trim()
            }
        }

        return null
    }

    fun String.decodeXml(): String {
        if (!this.contains('&')) return this
        return this
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&#34;", "\"")
            .replace("&#x26;", "&")
            .replace("&#x27;", "'")
    }

    fun parseXmlTvDate(dateStr: String): Long? {
        val trimmed = dateStr.trim()
        if (trimmed.length < 14) return null

        return runCatching {
            val year = trimmed.substring(0, 4).toInt()
            val month = trimmed.substring(4, 6).toInt()
            val day = trimmed.substring(6, 8).toInt()
            val hour = trimmed.substring(8, 10).toInt()
            val minute = trimmed.substring(10, 12).toInt()
            val second = trimmed.substring(12, 14).toInt()

            var tzOffsetMinutes = 0
            if (trimmed.length >= 19) {
                val tzPart = trimmed.substring(14).trim()
                if (tzPart.isNotEmpty()) {
                    val sign = if (tzPart.startsWith("-")) -1 else 1
                    val tzDigits = tzPart.removePrefix("+").removePrefix("-").trim()
                    if (tzDigits.length >= 4) {
                        val tzHours = tzDigits.substring(0, 2).toIntOrNull() ?: 0
                        val tzMins = tzDigits.substring(2, 4).toIntOrNull() ?: 0
                        tzOffsetMinutes = sign * (tzHours * 60 + tzMins)
                    }
                }
            }

            val epochDays = daysFromCivil(year, month, day)
            val totalSeconds = (epochDays * 86400L) + (hour * 3600L) + (minute * 60L) + second - (tzOffsetMinutes * 60L)
            totalSeconds * 1000L
        }.getOrNull()
    }

    private fun daysFromCivil(year: Int, month: Int, day: Int): Long {
        var y = year
        val m = month
        val d = day
        y -= if (m <= 2) 1 else 0
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = y - era * 400
        val doy = (153 * (if (m > 2) m - 3 else m + 9) + 2) / 5 + d - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097L + doe - 719468L
    }
}

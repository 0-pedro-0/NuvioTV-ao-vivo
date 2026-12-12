package com.nuvio.tv.domain.model

import java.text.Normalizer

object TvChannelGrouper {

    private val BRACKET_TAG_REGEX = Regex("""[\[\(\{]\s*(4k|uhd|fhd|full\s*hd|1080p?|720p?|480p?|hd|sd|h\.?265|hevc|h\.?264|avc|60\s*fps|50\s*fps|alt|backup|bkp|op[çc][aã]o\s*\d*|link\s*\d*|server\s*\d*|s\d+)\s*[\]\)\}]""", RegexOption.IGNORE_CASE)
    private val TRAILING_TOKEN_REGEX = Regex("""(?i)(?:[\s\-|:/]+(?:4k|uhd|fhd|full\s*hd|1080p?|720p?|480p?|hd|sd|h\.?265|hevc|h\.?264|avc|60\s*fps|50\s*fps|alt|backup|bkp|op[çc][aã]o\s*\d*))+\s*$""")
    private val MULTISPACE_REGEX = Regex("""\s+""")
    private val NON_ALNUM_REGEX = Regex("""[^a-z0-9]""")

    /**
     * Extrai um selo limpo de qualidade/codec a partir do nome do canal (ex: "4K", "FHD H265", "FHD", "HD", "SD").
     */
    fun extractQualityLabel(channelName: String): String {
        val lower = channelName.lowercase()
        val hasH265 = Regex("""(?i)(?:\b|[\[\(\s\-_])(h\.?265|hevc)(?:\b|[\]\)\s\-_])""").containsMatchIn(lower)
        val res = when {
            Regex("""(?i)(?:\b|[\[\(\s\-_])(4k|uhd|2160p?)(?:\b|[\]\)\s\-_])""").containsMatchIn(lower) -> "4K"
            Regex("""(?i)(?:\b|[\[\(\s\-_])(fhd|full\s*hd|1080p?)(?:\b|[\]\)\s\-_])""").containsMatchIn(lower) -> "FHD"
            Regex("""(?i)(?:\b|[\[\(\s\-_])(hd|720p?)(?:\b|[\]\)\s\-_])""").containsMatchIn(lower) -> "HD"
            Regex("""(?i)(?:\b|[\[\(\s\-_])(sd|480p?)(?:\b|[\]\)\s\-_])""").containsMatchIn(lower) -> "SD"
            else -> ""
        }
        return when {
            res.isNotEmpty() && hasH265 -> "$res H265"
            res.isNotEmpty() -> res
            hasH265 -> "H265"
            else -> "Padrão"
        }
    }

    /**
     * Remove apenas sufixos técnicos de qualidade/codec preservando números do canal (ex: "ESPN 2 4K" -> "ESPN 2").
     */
    fun stripQualityTokens(channelName: String): String {
        var cleaned = channelName.trim()
        cleaned = BRACKET_TAG_REGEX.replace(cleaned, " ")
        cleaned = TRAILING_TOKEN_REGEX.replace(cleaned, "")
        cleaned = cleaned.replace(Regex("""[\[\(\{]\s*[\]\)\}]"""), " ")
        cleaned = MULTISPACE_REGEX.replace(cleaned, " ").trim().trimEnd('-', '|', ':', '/')
        return cleaned.ifBlank { channelName.trim() }
    }

    private fun normalizeGroupKey(cleanBaseName: String): String {
        val decomposed = Normalizer.normalize(cleanBaseName.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("""\p{InCombiningDiacriticalMarks}+"""), "")
        return NON_ALNUM_REGEX.replace(decomposed, "")
    }

    private fun qualitySortOrder(label: String): Int = when (label.uppercase()) {
        "FHD" -> 0
        "FHD H265" -> 1
        "4K" -> 2
        "4K H265" -> 3
        "HD" -> 4
        "HD H265" -> 5
        "H265" -> 6
        "SD" -> 7
        "SD H265" -> 8
        else -> 9
    }

    /**
     * Consolida variantes de resolução/codec do mesmo canal em um único TvChannelItem com lista ordenada de variantes.
     */
    fun groupChannels(channels: List<TvChannelItem>): List<TvChannelItem> {
        if (channels.isEmpty()) return emptyList()

        val groups = LinkedHashMap<String, MutableList<TvChannelItem>>()
        for (channel in channels) {
            val cleanBase = stripQualityTokens(channel.name)
            val normKey = normalizeGroupKey(cleanBase).ifBlank { channel.stableKey() }
            groups.getOrPut(normKey) { mutableListOf() }.add(channel)
        }

        val result = ArrayList<TvChannelItem>(groups.size)
        for ((_, members) in groups) {
            val sortedMembers = members.sortedWith(
                compareBy<TvChannelItem> { qualitySortOrder(extractQualityLabel(it.name)) }
                    .thenBy { it.name.length }
            )

            val primary = sortedMembers.first()
            val displayName = stripQualityTokens(primary.name)
            val seenVariantKeys = HashSet<String>()
            val variants = mutableListOf<TvChannelVariant>()

            for (m in sortedMembers) {
                val vKey = m.stableKey()
                if (!seenVariantKeys.add(vKey)) continue
                val baseLabel = extractQualityLabel(m.name)
                val duplicateCount = variants.count { it.qualityLabel == baseLabel || it.qualityLabel.startsWith("$baseLabel #") }
                val finalLabel = if (duplicateCount == 0) {
                    baseLabel
                } else {
                    "$baseLabel #${duplicateCount + 1}"
                }
                variants.add(
                    TvChannelVariant(
                        id = m.id,
                        type = m.type,
                        name = m.name,
                        qualityLabel = finalLabel,
                        addonName = m.addonName,
                        addonManifestUrl = m.addonManifestUrl,
                        addonLogo = m.addonLogo,
                        catalogId = m.catalogId,
                        catalogName = m.catalogName
                    )
                )
            }

            val mergedGenres = sortedMembers.flatMap { it.genres }.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            val bestLogo = sortedMembers.firstNotNullOfOrNull { it.logo?.takeIf(String::isNotBlank) }
            val bestPoster = sortedMembers.firstNotNullOfOrNull { it.poster?.takeIf(String::isNotBlank) }
            val bestDescription = sortedMembers.firstNotNullOfOrNull { it.description?.takeIf(String::isNotBlank) }
            val bestEpg = sortedMembers.firstNotNullOfOrNull { it.epgInfo?.takeIf { epg -> epg.nowProgram != null } }
                ?: sortedMembers.firstNotNullOfOrNull { it.epgInfo }
            val anyFav = sortedMembers.any { it.isFavorite }

            val distinctQualityTags = variants
                .map { it.qualityLabel.substringBefore(" #") }
                .filter { it != "Padrão" }
                .distinct()

            result.add(
                primary.copy(
                    name = displayName,
                    logo = bestLogo ?: primary.logo,
                    poster = bestPoster ?: primary.poster,
                    genres = mergedGenres.ifEmpty { primary.genres },
                    description = bestDescription ?: primary.description,
                    isFavorite = anyFav,
                    epgInfo = bestEpg ?: primary.epgInfo,
                    variants = variants,
                    qualityTags = distinctQualityTags
                )
            )
        }
        return result
    }

    /**
     * Evita repetição visual como "Iracemaflix • Iracemaflix • TV ao vivo".
     */
    fun formatSourceSubtitle(addonName: String, catalogName: String): String {
        val addon = addonName.trim()
        val catalog = catalogName.trim()
        if (addon.isBlank()) return catalog
        if (catalog.isBlank()) return addon
        if (catalog.equals(addon, ignoreCase = true)) return addon
        if (catalog.startsWith(addon, ignoreCase = true)) return catalog
        return "$addon • $catalog"
    }
}

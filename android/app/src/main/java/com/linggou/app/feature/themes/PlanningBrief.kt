package com.linggou.app.feature.themes

import com.linggou.app.core.network.AiThemeProposalDto

// Keep a snapshot of the concept under the existing server's 300-character limit.
internal fun AiThemeProposalDto.planningBrief(generatedKeywords: String): String {
    fun String.fit(limit: Int) = trim().replace(Regex("""\s+"""), " ").let {
        if (it.length <= limit) it else it.take(limit - 1).dropLastWhile(Char::isHighSurrogate) + "…"
    }
    return listOfNotNull(
        subtitle.fit(66).ifBlank { null },
        generatedKeywords.takeIf { it.isNotBlank() }?.let { "灵感来源　" + it.fit(61) },
        highlights.filter(String::isNotBlank).take(3).takeIf { it.isNotEmpty() }
            ?.joinToString("、", "首版功能　") { it.fit(30) },
        pitfalls.takeIf { it.isNotBlank() }?.let { "注意　" + it.fit(56) },
    ).joinToString("\n")
}

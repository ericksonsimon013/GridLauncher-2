package com.teelee.gridlaunch.os

import kotlin.math.min

/**
 * Lightweight fuzzy string matcher (normalization + Levenshtein edit distance)
 * designed for fast offline app, contact, and UI matching.
 */
object FuzzyStringMatcher {

    private val FILLER_REGEX = Regex("\\b(please|can you|could you|would you|for me|kindly|um|uh|actually)\\b")
    private val PUNCT_REGEX = Regex("[.,!?;:\"'`~()\\[\\]{}]")

    fun normalizeSpeech(raw: String): String {
        val cleaned = raw.lowercase()
            .replace("what's app", "whatsapp")
            .replace("what'sapp", "whatsapp")
            .replace("whats app", "whatsapp")
            .replace("you tube", "youtube")
            .replace("face book", "facebook")
            .replace("insta gram", "instagram")
            .replace("tik tok", "tiktok")
            .replace("'", "")
            .replace("’", "")
            .replace(PUNCT_REGEX, " ")
            .replace(FILLER_REGEX, " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned
    }

    fun stripLeadingArticles(phrase: String): String =
        phrase.trim()
            .removePrefix("the ")
            .removePrefix("a ")
            .removePrefix("an ")
            .trim()

    fun scoreCandidate(queryRaw: String, candidateRaw: String): Int? {
        val q = stripLeadingArticles(normalizeSpeech(queryRaw))
        val c = stripLeadingArticles(normalizeSpeech(candidateRaw))
        if (q.isBlank() || c.isBlank()) return null

        if (c == q) return 0

        val qCompact = q.replace(" ", "")
        val cCompact = c.replace(" ", "")
        if (cCompact == qCompact) return 1

        if (c.startsWith(q) || cCompact.startsWith(qCompact)) return 5

        val cTokens = c.split(" ")
        if (cTokens.any { it == q || it == qCompact }) return 10

        if (c.contains(q) || cCompact.contains(qCompact)) return 18

        // Generous fuzzy edit distance against full candidate or individual tokens
        val fullThreshold = (qCompact.length / 2).coerceIn(1, 5)
        val fullDist = levenshtein(qCompact, cCompact)
        if (fullDist <= fullThreshold) {
            return 25 + fullDist
        }

        val tokenThreshold = (qCompact.length / 3).coerceIn(1, 4)
        val bestTokenDist = cTokens.minOfOrNull { tok ->
            if (kotlin.math.abs(tok.length - qCompact.length) <= tokenThreshold) {
                levenshtein(qCompact, tok)
            } else {
                99
            }
        } ?: 99
        if (bestTokenDist <= tokenThreshold) {
            return 30 + bestTokenDist
        }
        return null
    }

    fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length

        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(
                    min(curr[j - 1] + 1, prev[j] + 1),
                    prev[j - 1] + cost
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }
}

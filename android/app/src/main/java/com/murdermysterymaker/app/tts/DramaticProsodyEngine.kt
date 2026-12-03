package com.murdermysterymaker.app.tts

import java.util.Locale
import kotlin.math.max
import kotlin.math.min

enum class SynthesisQuality(val id: String, val numSteps: Int) {
    FAST("fast", 6),
    BALANCED("balanced", 10),
    EXPRESSIVE("expressive", 12);

    companion object {
        fun fromId(raw: String?): SynthesisQuality {
            return when (raw?.trim()?.lowercase(Locale.ROOT)) {
                "fast", "6" -> FAST
                "expressive", "high", "12" -> EXPRESSIVE
                else -> BALANCED
            }
        }
    }
}

enum class ActingProfile(val id: String) {
    NARRATOR("narrator"),
    DRAMATIC("dramatic"),
    WHISPER("whisper"),
    INTENSE("intense"),
    NEUTRAL("neutral"),
}

data class ProsodySegment(
    val text: String,
    val speed: Float,
    val silenceScale: Float,
    val pauseAfterMs: Int,
    val gainMultiplier: Float,
)

/**
 * Splits Korean dramatic script text into prosody-aware clauses with mood-driven speed curves,
 * ellipsis/punctuation pauses, and explicit `[pause:MS]` timing directives.
 */
object DramaticProsodyEngine {
    private val PAUSE_TAG_REGEX = Regex("""\[(?:pause|휴지)\s*:\s*(\d{2,4})\s*]""", RegexOption.IGNORE_CASE)
    private val CLAUSE_SPLIT_REGEX = Regex("""(?<=[.!?。！？…])\s+|\r?\n+""")

    fun resolveProfile(mood: String): ActingProfile {
        val m = mood.trim().lowercase(Locale.ROOT)
        return when {
            listOf("은밀", "속삭", "밀담", "조용", "비밀").any { it in m } -> ActingProfile.WHISPER
            listOf("긴장", "다급", "당황", "분노", "억울", "격앙", "추궁", "공포").any { it in m } -> ActingProfile.INTENSE
            listOf("극적", "반전", "충격", "선고", "엔딩").any { it in m } -> ActingProfile.DRAMATIC
            listOf("엄숙", "비장", "침착", "내레이션", "도입", "진지").any { it in m } -> ActingProfile.NARRATOR
            else -> ActingProfile.NEUTRAL
        }
    }

    fun stripDirectives(text: String): String {
        return PAUSE_TAG_REGEX.replace(text, " ").replace(Regex("""\s{2,}"""), " ").trim()
    }

    fun planSegments(
        rawText: String,
        baseSpeed: Float,
        mood: String,
    ): List<ProsodySegment> {
        val normalized = rawText.trim()
        if (normalized.isEmpty()) return emptyList()

        val profile = resolveProfile(mood)
        val rawTokens = mutableListOf<Pair<String, Int>>() // (clauseText, explicitPauseMsAfter)

        // First split by explicit [pause:MS] markers so pause durations attach accurately.
        val matches = PAUSE_TAG_REGEX.findAll(normalized).toList()
        var cursor = 0
        for (match in matches) {
            val chunk = normalized.substring(cursor, match.range.first).trim()
            val pauseMs = (match.groupValues[1].toIntOrNull() ?: 400).coerceIn(100, 3500)
            if (chunk.isNotEmpty()) {
                val subClauses = splitClauses(chunk)
                subClauses.forEachIndexed { idx, sub ->
                    val extraPause = if (idx == subClauses.lastIndex) pauseMs else 0
                    rawTokens.add(sub to extraPause)
                }
            } else if (rawTokens.isNotEmpty()) {
                val prev = rawTokens.removeAt(rawTokens.lastIndex)
                rawTokens.add(prev.first to min(3500, prev.second + pauseMs))
            }
            cursor = match.range.last + 1
        }
        val tail = normalized.substring(cursor).trim()
        if (tail.isNotEmpty()) {
            for (sub in splitClauses(tail)) {
                rawTokens.add(sub to 0)
            }
        }

        if (rawTokens.isEmpty()) {
            val fallback = stripDirectives(normalized)
            if (fallback.isNotEmpty()) {
                rawTokens.add(fallback to 0)
            }
        }

        val total = rawTokens.size
        return rawTokens.mapIndexed { idx, (clause, explicitPause) ->
            val isLast = idx == total - 1
            val progress = if (total <= 1) 0.5f else idx.toFloat() / (total - 1).toFloat()
            val hasEllipsis = clause.endsWith("...") || clause.endsWith("…")
            val hasExclamation = clause.endsWith("!") || clause.endsWith("！")
            val hasQuestion = clause.endsWith("?") || clause.endsWith("？")

            val (profileSpeedDelta, silenceScale, basePauseMs, baseGain) = when (profile) {
                ActingProfile.NARRATOR -> Quad(-0.07f, 0.28f, 320, 1.0f)
                ActingProfile.DRAMATIC -> Quad(-0.09f, 0.32f, 380, 1.03f)
                ActingProfile.WHISPER -> Quad(-0.11f, 0.30f, 340, 0.90f)
                ActingProfile.INTENSE -> Quad(0.06f, 0.16f, 180, 1.06f)
                ActingProfile.NEUTRAL -> Quad(0.0f, 0.22f, 240, 1.0f)
            }

            // Dynamic phrasing curve across sentences inside one cue
            val curveDelta = when (profile) {
                ActingProfile.INTENSE -> (progress - 0.3f) * 0.08f + if (hasExclamation) 0.04f else 0f
                ActingProfile.NARRATOR, ActingProfile.DRAMATIC -> if (isLast) -0.05f else 0.01f
                ActingProfile.WHISPER -> if (hasEllipsis) -0.04f else 0f
                ActingProfile.NEUTRAL -> 0f
            }

            val punctuationPause = when {
                explicitPause > 0 -> explicitPause
                isLast -> 0
                hasEllipsis -> max(basePauseMs + 240, 520)
                hasQuestion -> basePauseMs + 120
                hasExclamation -> max(160, basePauseMs + 60)
                else -> basePauseMs
            }

            val finalSpeed = (baseSpeed + profileSpeedDelta + curveDelta).coerceIn(0.68f, 1.42f)
            val cleanedClause = clause
                .replace("…", "...")
                .replace(Regex("""\.{3,}"""), "...")
                .trim()

            ProsodySegment(
                text = cleanedClause,
                speed = finalSpeed,
                silenceScale = silenceScale,
                pauseAfterMs = punctuationPause,
                gainMultiplier = baseGain,
            )
        }.filter { it.text.isNotEmpty() }
    }

    private fun splitClauses(text: String): List<String> {
        val primary = CLAUSE_SPLIT_REGEX.split(text)
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        // Further split overly long clauses (>85 chars) on commas or ellipses so ONNX stays expressive
        val result = mutableListOf<String>()
        for (part in primary) {
            if (part.length <= 85) {
                result.add(part)
                continue
            }
            val subParts = part.split(Regex("""(?<=[,，]|(?:\.\.\.))\s+"""))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (subParts.size <= 1) {
                result.add(part)
            } else {
                var acc = StringBuilder()
                for (sub in subParts) {
                    if (acc.isNotEmpty() && acc.length + sub.length > 70) {
                        result.add(acc.toString().trim())
                        acc = StringBuilder()
                    }
                    if (acc.isNotEmpty()) acc.append(' ')
                    acc.append(sub)
                }
                if (acc.isNotEmpty()) result.add(acc.toString().trim())
            }
        }
        return result
    }

    private data class Quad(
        val speedDelta: Float,
        val silenceScale: Float,
        val basePauseMs: Int,
        val gain: Float,
    )
}

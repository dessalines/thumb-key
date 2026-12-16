package com.dessalines.thumbkey.prediction

import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow

enum class PredictionMode {
    // Word list, spelling matches and the word pairs learned from your typing
    LIGHT,

    // Adds the small on-device next-word model
    AI,
}

enum class SuggestionKind {
    // The letters as typed, to keep them instead of a correction
    TYPED,
    WORD,
    SHORTCUT,
}

data class Suggestion(
    val text: String,
    val kind: SuggestionKind,
    // The word a space would put in place of the typed one
    val autoCorrect: Boolean = false,
)

/**
 * Ranks completions, corrections and next words. Plain Kotlin: the keyboard feeds it the text
 * before the cursor and shows what it returns.
 */
class PredictionEngine(
    private val dict: WordDictionary,
    val personal: PersonalDictionary,
    // Words typed without their apostrophe, like "dont"
    private val apostrophes: Map<String, String>,
    // US spellings and their Australian ones
    private val usToAu: Map<String, String>,
) {
    var mode = PredictionMode.LIGHT

    // Loaded only while AI mode is on
    var neural: NeuralPredictor? = null

    var australian = true

    fun isKnown(word: String): Boolean =
        dict.indexOf(word) >= 0 ||
            personal.count(word) >= KNOWN_COUNT ||
            (australian && usToAu.containsValue(word.lowercase()))

    /** Suggestions for the bar, the best first. */
    fun suggest(
        ctx: TextContext,
        max: Int = 3,
    ): List<Suggestion> {
        if (!ctx.usable) return emptyList()
        if (ctx.typed.isEmpty()) return nextWords(ctx, max)

        val typed = ctx.typed
        val scores = HashMap<String, Pair<String, Float>>()

        fun offer(
            word: String,
            score: Float,
        ) {
            val key = word.lowercase()
            val old = scores[key]
            if (old == null || old.second < score) scores[key] = word to score
        }

        dict.completions(typed, 12).forEach { i ->
            val w = dict.word(i)
            var s = score(ctx, w, i)
            if (w.length == typed.length) s += EXACT_BONUS else s -= 0.12f * (w.length - typed.length)
            offer(w, s)
        }
        personal.completions(typed, 6).forEach { e ->
            if (e.count < KNOWN_COUNT && !e.word.equals(typed, true)) return@forEach
            val i = dict.indexOf(e.word)
            var s = score(ctx, e.word, i)
            if (e.word.length == typed.length) s += EXACT_BONUS else s -= 0.12f * (e.word.length - typed.length)
            offer(e.word, s)
        }
        if (typed.length >= 2) {
            nearScores(ctx, typed).forEach { (w, s) -> offer(w, s) }
        }
        val correction = correctionFor(ctx)
        val shortcut = shortcutFor(typed)

        val ranked =
            scores.values
                .sortedByDescending { it.second }
                .map { applyCase(typed, it.first) }
                .distinct()
                .toMutableList()
        val out = ArrayList<Suggestion>(max)
        if (shortcut != null) out.add(Suggestion(shortcut, SuggestionKind.SHORTCUT, autoCorrect = true))
        if (correction != null && shortcut == null) {
            ranked.remove(correction)
            out.add(Suggestion(correction, SuggestionKind.WORD, autoCorrect = true))
            out.add(Suggestion(typed, SuggestionKind.TYPED))
            ranked.remove(typed)
        } else if (!isKnown(typed) && ranked.firstOrNull() != typed) {
            // An unknown word: show it, so a tap keeps and learns it
            ranked.remove(typed)
            out.add(Suggestion(typed, SuggestionKind.TYPED))
        }
        for (w in ranked) {
            if (out.size >= max) break
            if (out.none { it.text == w }) out.add(Suggestion(w, SuggestionKind.WORD))
        }
        return out.take(max)
    }

    /**
     * What a space or punctuation mark would put in place of the typed word, or null to keep it:
     * a text shortcut, an Australian spelling, a missing apostrophe or a typo fix.
     */
    fun correctionFor(ctx: TextContext): String? {
        if (!ctx.usable) return null
        val typed = ctx.typed
        if (typed.isEmpty()) return null
        shortcutFor(typed)?.let { return it }
        if (typed == "i") return "I"
        if (typed.length < 2) return null
        val lower = typed.lowercase()
        if (australian) usToAu[lower]?.let { return applyCase(typed, it) }
        if (personal.count(typed) >= KNOWN_COUNT) return null
        apostrophes[lower]?.let { return applyCase(typed, it) }
        if (dict.indexOf(typed) >= 0) return if (mode == PredictionMode.AI) confusionFix(ctx) else null
        // Names in the middle of a sentence, and words like "iPhone", stay as typed
        if (typed[0].isUpperCase() && !ctx.sentenceStart && !isAllCaps(typed)) return null
        if (typed.length > 1 && typed.substring(1).any { it.isUpperCase() } && !isAllCaps(typed)) return null

        val ranked = nearScores(ctx, typed).sortedByDescending { it.second }
        val best = ranked.firstOrNull() ?: return null
        val bestIndex = dict.indexOf(best.first)
        val common = (bestIndex >= 0 && dict.zipf(bestIndex) >= MIN_CORRECTION_ZIPF) || personal.count(best.first) >= KNOWN_COUNT
        if (!common) return null
        val second = ranked.getOrNull(1)
        if (second != null && best.second - second.second < MIN_MARGIN) return null
        return applyCase(typed, best.first)
    }

    /** The dictionary's spelling of a word, like "Sydney" for "sydney", or null. */
    fun canonical(word: String): String? {
        val i = dict.indexOf(word)
        return if (i >= 0) dict.word(i) else null
    }

    /** Forgets a learned word, as when it's held down in the bar. */
    fun forget(word: String) = personal.forget(word)

    fun isLearned(word: String): Boolean = personal.count(word) > 0 && dict.indexOf(word) < 0

    fun shortcutFor(typed: String): String? = personal.shortcuts[typed] ?: personal.shortcuts[typed.lowercase()]

    // Typo matches and their scores
    private fun nearScores(
        ctx: TextContext,
        typed: String,
    ): List<Pair<String, Float>> {
        val maxDistance = if (typed.length <= 4) 1 else 2
        return dict
            .nearMatches(typed, maxDistance)
            .filter { it.second > 0 }
            .map { (i, d) ->
                val w = dict.word(i)
                var s = score(ctx, w, i) - DISTANCE_PENALTY * d
                if (w[0].lowercaseChar() != typed[0].lowercaseChar()) s -= FIRST_LETTER_PENALTY
                w to s
            }
    }

    private fun score(
        ctx: TextContext,
        word: String,
        dictIndex: Int,
    ): Float {
        val z = if (dictIndex >= 0) dict.zipf(dictIndex) else UNLISTED_ZIPF
        var s = blendedZipf(z, personal.count(word))
        val prev = previousKey(ctx)
        if (prev != null) {
            val pairs = personal.pairCount(prev, word)
            if (pairs > 0) s += PAIR_BONUS + PAIR_WEIGHT * log10(1f + pairs)
        }
        val nn = neural
        if (mode == PredictionMode.AI && nn != null) {
            val i = nn.indexOf(word)
            if (i >= 0) {
                val lp10 = nn.logProbs(modelContext(ctx))[i] / LN10
                s += (AI_WEIGHT * (lp10 - (z - 9f))).coerceIn(-1.5f, 2.5f)
            }
        }
        return s
    }

    // Mixes the general frequency with how often you type the word. Your own counts weigh more
    // the more you've typed, up to PERSONAL_SHARE, so your most used words come first.
    private fun blendedZipf(
        z: Float,
        count: Int,
    ): Float {
        val total = personal.total
        if (count <= 0 || total <= 0) return z + log10(1f - personalShare(total))
        val share = personalShare(total)
        val p = (1f - share) * 10f.pow(z - 9f) + share * count.toFloat() / total
        return log10(p) + 9f
    }

    private fun personalShare(total: Long): Float = (total.toFloat() / (total + PERSONAL_RAMP)).coerceAtMost(PERSONAL_SHARE)

    private fun nextWords(
        ctx: TextContext,
        max: Int,
    ): List<Suggestion> {
        val scores = HashMap<String, Pair<String, Float>>()
        val prev = previousKey(ctx)
        if (prev != null) {
            personal.following(prev, 8).forEach { (w, c) ->
                val s = 3f + PAIR_WEIGHT * log10(1f + c) + 0.3f * log10(1f + personal.count(w))
                scores[w.lowercase()] = w to s
            }
        }
        val nn = neural
        if (mode == PredictionMode.AI && nn != null) {
            nn.top(modelContext(ctx), 12).forEach { (w, lp) ->
                val key = w.lowercase()
                val i = dict.indexOf(w)
                val display = if (i >= 0) dict.word(i) else w
                var s = 3f + lp / LN10 + 0.6f * log10(1f + personal.count(w))
                scores[key]?.let { s += it.second - 3f }
                scores[key] = display to s
            }
        }
        return scores.values
            .sortedByDescending { it.second }
            .take(max)
            .map { (w, _) ->
                Suggestion(if (ctx.sentenceStart) w.replaceFirstChar { it.uppercaseChar() } else w, SuggestionKind.WORD)
            }
    }

    // Their, there and they're: in AI mode the model picks the one that fits the words before
    private fun confusionFix(ctx: TextContext): String? {
        val nn = neural ?: return null
        if (ctx.previous.isEmpty()) return null
        val lower = ctx.typed.lowercase()
        val set = CONFUSIONS.firstOrNull { lower in it } ?: return null
        val lp = nn.logProbs(modelContext(ctx))
        val own = nn.indexOf(lower)
        if (own < 0) return null
        var best: String? = null
        var bestLp = lp[own] + ln(CONFUSION_RATIO)
        for (alt in set) {
            if (alt == lower) continue
            val i = nn.indexOf(alt)
            if (i >= 0 && lp[i] > bestLp) {
                best = alt
                bestLp = lp[i]
            }
        }
        return best?.let { applyCase(ctx.typed, it) }
    }

    // The words the model sees: an empty string stands for a sentence start
    private fun modelContext(ctx: TextContext): List<String> = if (ctx.previous.size < 3 && ctx.sentenceStart) listOf("") + ctx.previous else ctx.previous

    /** The key word pairs are learned under: the word before, or a sentence start. */
    fun previousKey(ctx: TextContext): String? = ctx.previous.lastOrNull() ?: if (ctx.sentenceStart) SENTENCE_START else null

    companion object {
        const val KNOWN_COUNT = 2
        const val SENTENCE_START = "\u0002"
        private const val UNLISTED_ZIPF = 2.5f
        private const val PERSONAL_SHARE = 0.6f
        private const val PERSONAL_RAMP = 200f
        private const val PAIR_BONUS = 0.5f
        private const val PAIR_WEIGHT = 1.5f
        private const val AI_WEIGHT = 0.6f
        private const val EXACT_BONUS = 1.0f
        private const val DISTANCE_PENALTY = 1.6f
        private const val FIRST_LETTER_PENALTY = 0.7f
        private const val MIN_CORRECTION_ZIPF = 2.8f
        private const val MIN_MARGIN = 0.2f
        private const val CONFUSION_RATIO = 30f
        private val LN10 = ln(10f)

        private val CONFUSIONS =
            listOf(
                setOf("their", "there", "they're"),
                setOf("your", "you're"),
                setOf("its", "it's"),
                setOf("then", "than"),
                setOf("were", "where", "we're"),
                setOf("whose", "who's"),
                setOf("lose", "loose"),
                setOf("weather", "whether"),
                setOf("quite", "quiet"),
                setOf("accept", "except"),
                setOf("affect", "effect"),
            )

        private fun isAllCaps(s: String) = s.length > 1 && s.all { !it.isLetter() || it.isUpperCase() }

        /** Writes `word` in the case of `typed`: "Teh" becomes "The", "TEH" becomes "THE". */
        fun applyCase(
            typed: String,
            word: String,
        ): String =
            when {
                isAllCaps(typed) -> word.uppercase()
                typed.isNotEmpty() && typed[0].isUpperCase() -> word.replaceFirstChar { it.uppercaseChar() }
                else -> word
            }

        /** Reads lines of `from<TAB>to`, skipping lines that start with #. */
        fun readPairs(text: String): Map<String, String> {
            val m = HashMap<String, String>()
            text.lineSequence().forEach { line ->
                if (line.isEmpty() || line[0] == '#') return@forEach
                val tab = line.indexOf('\t')
                if (tab > 0) m[line.substring(0, tab)] = line.substring(tab + 1)
            }
            return m
        }
    }
}

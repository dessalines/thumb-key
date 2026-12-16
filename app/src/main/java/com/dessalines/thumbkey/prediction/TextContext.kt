package com.dessalines.thumbkey.prediction

/**
 * What's before the cursor, as the predictions need it: the word being typed, and up to three
 * words before it in the same sentence.
 */
data class TextContext(
    // Words before the one being typed, oldest first, in the same sentence
    val previous: List<String>,
    // The letters typed so far of the current word, or empty right after a space
    val typed: String,
    // Whether a new sentence starts at the current word
    val sentenceStart: Boolean,
    // False inside something that isn't a word, like a number, address or code
    val usable: Boolean = true,
) {
    companion object {
        private val TYPED = Regex("\\p{L}[\\p{L}']*$")
        private val TOKEN = Regex("\\p{L}[\\p{L}']*|[.!?\\n]|[^\\s\\p{L}]")

        /**
         * `before` is the text before the cursor. `complete` says whether it reaches the start of
         * the text field, rather than being cut off.
         */
        fun parse(
            before: CharSequence,
            complete: Boolean,
        ): TextContext {
            val s = before.toString()
            val m = TYPED.find(s)
            var typed = m?.value ?: ""
            // A leading apostrophe is a quote mark, not part of the word
            typed = typed.trimStart('\'')
            val restEnd = s.length - typed.length
            val charBefore = if (restEnd > 0) s[restEnd - 1] else null
            if (charBefore != null && (charBefore.isLetterOrDigit() || charBefore in "_@#/\\&=+%$")) {
                // Typing after digits or inside an address: nothing to suggest
                return TextContext(emptyList(), typed, false, usable = false)
            }
            val rest = s.substring(0, restEnd)
            val tokens = TOKEN.findAll(rest).map { it.value }.toList()
            val previous = ArrayList<String>(3)
            var boundary = false
            for (i in tokens.indices.reversed()) {
                val t = tokens[i]
                if (t[0].isLetter()) {
                    if (previous.size < 3) previous.add(0, t) else break
                } else if (t == "." || t == "!" || t == "?" || t == "\n") {
                    boundary = true
                    break
                }
            }
            val reachedStart = !boundary && previous.size < 3
            val sentenceStart = previous.isEmpty() && (boundary || (reachedStart && complete))
            return TextContext(previous, typed, sentenceStart)
        }
    }
}

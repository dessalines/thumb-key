package com.dessalines.thumbkey.prediction

/**
 * The words and word pairs this phone's owner types, with how often. It stays on the phone: it's
 * saved to the app's own files and leaves only through the export the user starts.
 *
 * Keys are lowercase. Each word keeps the spelling it was last learned with, like "Raymond".
 */
class PersonalDictionary {
    class Entry(
        var word: String,
        var count: Int,
    )

    private val unigrams = HashMap<String, Entry>()
    private val bigrams = HashMap<String, HashMap<String, Int>>()

    // Text shortcuts: what's typed, then what it becomes
    val shortcuts = LinkedHashMap<String, String>()

    var total: Long = 0
        private set

    // Changes since the last save
    var unsaved: Int = 0
        private set

    val wordCount: Int get() = unigrams.size

    fun count(word: String): Int = unigrams[word.lowercase()]?.count ?: 0

    fun entry(word: String): Entry? = unigrams[word.lowercase()]

    fun pairCount(
        previous: String,
        word: String,
    ): Int = bigrams[previous.lowercase()]?.get(word.lowercase()) ?: 0

    /** Counts one use of `word`, after `previous` if it followed one in the same sentence. */
    fun learn(
        previous: String?,
        word: String,
        times: Int = 1,
    ) {
        val key = word.lowercase()
        val e = unigrams.getOrPut(key) { Entry(word, 0) }
        e.word = word
        e.count += times
        total += times
        if (previous != null) {
            val m = bigrams.getOrPut(previous.lowercase()) { HashMap() }
            m[key] = (m[key] ?: 0) + times
        }
        unsaved++
        if (unigrams.size > MAX_WORDS) prune()
    }

    /** Takes back one use, as when a correction is undone. */
    fun unlearn(
        previous: String?,
        word: String,
    ) {
        val key = word.lowercase()
        val e = unigrams[key] ?: return
        e.count--
        total--
        if (e.count <= 0) unigrams.remove(key)
        if (previous != null) {
            val m = bigrams[previous.lowercase()]
            val c = m?.get(key)
            if (m != null && c != null) {
                if (c <= 1) m.remove(key) else m[key] = c - 1
            }
        }
        unsaved++
    }

    /** Forgets a word and the pairs it's in. */
    fun forget(word: String) {
        val key = word.lowercase()
        unigrams.remove(key)?.let { total -= it.count }
        bigrams.remove(key)
        bigrams.values.forEach { it.remove(key) }
        unsaved++
    }

    /** Adds or changes a text shortcut. A blank `key` or `value` removes it. */
    fun setShortcut(
        key: String,
        value: String,
        oldKey: String? = null,
    ) {
        if (oldKey != null) shortcuts.remove(oldKey)
        val k = key.trim().lowercase()
        if (k.isEmpty() || value.isEmpty()) {
            shortcuts.remove(k)
        } else {
            shortcuts[k] = value
        }
        unsaved++
    }

    /** Clears the learned words and pairs. The shortcuts stay. */
    fun clear() {
        unigrams.clear()
        bigrams.clear()
        total = 0
        unsaved++
    }

    /** Learned words that start with `prefix`, most used first. */
    fun completions(
        prefix: String,
        max: Int,
    ): List<Entry> {
        val p = prefix.lowercase()
        return unigrams
            .filter { (k, _) -> k.startsWith(p) }
            .values
            .sortedByDescending { it.count }
            .take(max)
    }

    /** Words that followed `previous`, most often first, with how often. */
    fun following(
        previous: String,
        max: Int,
    ): List<Pair<String, Int>> {
        val m = bigrams[previous.lowercase()] ?: return emptyList()
        return m.entries
            .sortedByDescending { it.value }
            .take(max)
            .map { (k, v) -> (unigrams[k]?.word ?: k) to v }
    }

    fun markSaved() {
        unsaved = 0
    }

    // Keeps the most used words and pairs when the lists grow past their limits
    private fun prune() {
        val keep =
            unigrams.entries
                .sortedByDescending { it.value.count }
                .take(MAX_WORDS * 9 / 10)
                .map { it.key }
                .toHashSet()
        unigrams.keys.retainAll(keep)
        bigrams.keys.retainAll(keep)
        bigrams.values.forEach { it.keys.retainAll(keep) }
        total = unigrams.values.sumOf { it.count.toLong() }
    }

    /** The whole dictionary as text, the same format as the export file. */
    fun serialize(): String {
        val sb = StringBuilder()
        sb.append(HEADER).append('\n')
        unigrams.values.sortedByDescending { it.count }.forEach {
            sb.append("w\t").append(escape(it.word)).append('\t').append(it.count).append('\n')
        }
        bigrams.forEach { (prev, m) ->
            m.forEach { (w, c) ->
                sb.append("p\t").append(escape(prev)).append('\t').append(escape(w)).append('\t').append(c).append('\n')
            }
        }
        shortcuts.forEach { (k, v) ->
            sb.append("s\t").append(escape(k)).append('\t').append(escape(v)).append('\n')
        }
        return sb.toString()
    }

    /**
     * Adds what `text` holds, in the format of `serialize`. With `merge`, counts add to the ones
     * here, as when importing. Returns the number of words read, or -1 if it isn't such a file.
     */
    fun load(
        text: String,
        merge: Boolean,
    ): Int {
        val lines = text.lineSequence().iterator()
        if (!lines.hasNext() || !lines.next().startsWith(HEADER_START)) return -1
        if (!merge) {
            unigrams.clear()
            bigrams.clear()
            shortcuts.clear()
            total = 0
        }
        var words = 0
        for (line in lines) {
            val f = line.split('\t')
            when {
                f.size == 3 && f[0] == "w" -> {
                    val c = f[2].toIntOrNull() ?: continue
                    val w = unescape(f[1])
                    if (w.isEmpty() || c <= 0) continue
                    val e = unigrams.getOrPut(w.lowercase()) { Entry(w, 0) }
                    e.count += c
                    total += c
                    words++
                }

                f.size == 4 && f[0] == "p" -> {
                    val c = f[3].toIntOrNull() ?: continue
                    val m = bigrams.getOrPut(unescape(f[1]).lowercase()) { HashMap() }
                    val k = unescape(f[2]).lowercase()
                    m[k] = (m[k] ?: 0) + c
                }

                f.size == 3 && f[0] == "s" -> {
                    val k = unescape(f[1])
                    if (k.isNotEmpty()) shortcuts[k.lowercase()] = unescape(f[2])
                }
            }
        }
        if (unigrams.size > MAX_WORDS) prune()
        // Loading the saved file needs no save; an import merged into it does
        unsaved = if (merge) 1 else 0
        return words
    }

    companion object {
        const val MAX_WORDS = 20000
        private const val HEADER_START = "# Thumbkey learned words"
        private const val HEADER = "$HEADER_START v1"

        private fun escape(s: String) = s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n")

        private fun unescape(s: String): String {
            val sb = StringBuilder(s.length)
            var i = 0
            while (i < s.length) {
                val ch = s[i]
                if (ch == '\\' && i + 1 < s.length) {
                    when (s[i + 1]) {
                        't' -> sb.append('\t')
                        'n' -> sb.append('\n')
                        else -> sb.append(s[i + 1])
                    }
                    i += 2
                } else {
                    sb.append(ch)
                    i++
                }
            }
            return sb.toString()
        }
    }
}

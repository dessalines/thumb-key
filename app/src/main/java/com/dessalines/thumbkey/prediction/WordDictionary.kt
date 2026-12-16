package com.dessalines.thumbkey.prediction

import java.io.BufferedReader
import java.util.PriorityQueue

/**
 * The bundled word list, in a compact trie keyed by lowercase letters. Words are numbered by
 * frequency, most frequent first, so a smaller index means a more common word.
 *
 * Plain Kotlin, so it loads once and answers each keystroke without allocating much.
 */
class WordDictionary private constructor(
    // The word as it's written, like "I", "Sydney" or "don't"
    private val words: Array<String>,
    // Zipf frequency times 100: 700 is "the", 300 a rare word
    private val zipf: ShortArray,
    private val nodeChar: CharArray,
    private val firstChild: IntArray,
    private val nextSibling: IntArray,
    // The word that ends at a node, or -1
    private val nodeWord: IntArray,
    // The most frequent word at or below a node, or Int.MAX_VALUE
    private val bestBelow: IntArray,
) {
    val size: Int get() = words.size

    fun word(index: Int): String = words[index]

    /** Zipf frequency: about 7 for "the", 3 for a rare word. */
    fun zipf(index: Int): Float = zipf[index] / 100f

    /** The index of a word, whatever its case, or -1. */
    fun indexOf(word: String): Int {
        val node = find(word.lowercase())
        return if (node < 0) -1 else nodeWord[node]
    }

    /** The most frequent words that start with `prefix`, the prefix itself included. */
    fun completions(
        prefix: String,
        max: Int,
    ): List<Int> {
        val start = find(prefix.lowercase())
        if (start < 0) return emptyList()
        val out = ArrayList<Int>(max)
        // Best-first search: each entry is a word, or a subtree keyed by its best word
        val queue = PriorityQueue<Long>()
        queue.add(entry(bestBelow[start], start, false))
        while (queue.isNotEmpty() && out.size < max) {
            val e = queue.poll()!!
            val node = (e shr 1 and 0x7fffffff).toInt()
            if (e and 1L == 1L) {
                out.add(nodeWord[node])
                continue
            }
            if (nodeWord[node] >= 0) queue.add(entry(nodeWord[node], node, true))
            var c = firstChild[node]
            while (c >= 0) {
                if (bestBelow[c] != Int.MAX_VALUE) queue.add(entry(bestBelow[c], c, false))
                c = nextSibling[c]
            }
        }
        return out
    }

    /**
     * Words within `maxDistance` edits of `typed`, counting a swap of two neighbouring letters
     * as one edit. Returns pairs of word index and distance.
     */
    fun nearMatches(
        typed: String,
        maxDistance: Int,
    ): List<Pair<Int, Int>> {
        val target = typed.lowercase()
        val n = target.length
        if (n == 0) return emptyList()
        val out = ArrayList<Pair<Int, Int>>()
        val firstRow = IntArray(n + 1) { it }
        // Rows of the edit-distance table, one per trie depth
        val rows = ArrayList<IntArray>()
        rows.add(firstRow)
        val path = StringBuilder()

        fun visit(
            node: Int,
            depth: Int,
        ) {
            val ch = nodeChar[node]
            val prev = rows[depth - 1]
            val prevPrev = if (depth >= 2) rows[depth - 2] else null
            val row = if (rows.size > depth) rows[depth] else IntArray(n + 1).also { rows.add(it) }
            row[0] = depth
            var rowMin = row[0]
            for (i in 1..n) {
                val cost = if (target[i - 1] == ch) 0 else 1
                var v = minOf(row[i - 1] + 1, prev[i] + 1, prev[i - 1] + cost)
                if (prevPrev != null && i >= 2 && target[i - 1] == path[depth - 2] && target[i - 2] == ch) {
                    v = minOf(v, prevPrev[i - 2] + 1)
                }
                row[i] = v
                if (v < rowMin) rowMin = v
            }
            if (row[n] <= maxDistance && nodeWord[node] >= 0) out.add(nodeWord[node] to row[n])
            if (rowMin > maxDistance) return
            path.append(ch)
            var c = firstChild[node]
            while (c >= 0) {
                visit(c, depth + 1)
                c = nextSibling[c]
            }
            path.setLength(path.length - 1)
        }
        var c = firstChild[ROOT]
        while (c >= 0) {
            visit(c, 1)
            c = nextSibling[c]
        }
        return out
    }

    private fun find(key: String): Int {
        var node = ROOT
        for (ch in key) {
            var c = firstChild[node]
            while (c >= 0 && nodeChar[c] != ch) c = nextSibling[c]
            if (c < 0) return -1
            node = c
        }
        return node
    }

    private fun entry(
        key: Int,
        node: Int,
        isWord: Boolean,
    ): Long = (key.toLong() shl 32) or (node.toLong() shl 1) or (if (isWord) 1L else 0L)

    companion object {
        private const val ROOT = 0

        /** Reads lines of `word<TAB>zipf*100`, most frequent first. Lines starting with # are skipped. */
        fun load(reader: BufferedReader): WordDictionary {
            val words = ArrayList<String>(60000)
            val freqs = ArrayList<Short>(60000)
            val seen = HashSet<String>()
            reader.forEachLine { line ->
                if (line.isEmpty() || line[0] == '#') return@forEachLine
                val tab = line.indexOf('\t')
                if (tab <= 0) return@forEachLine
                val w = line.substring(0, tab)
                // One spelling per lowercase key, the more frequent one
                if (seen.add(w.lowercase())) {
                    words.add(w)
                    freqs.add(line.substring(tab + 1).trim().toShort())
                }
            }
            return build(words, freqs)
        }

        fun build(
            words: List<String>,
            freqs: List<Short>,
        ): WordDictionary {
            var cap = words.sumOf { it.length } / 2 + 16
            var chars = CharArray(cap)
            var first = IntArray(cap)
            var next = IntArray(cap)
            var endWord = IntArray(cap)
            var count = 1
            first[0] = -1
            next[0] = -1
            endWord[0] = -1

            fun grow() {
                cap *= 2
                chars = chars.copyOf(cap)
                first = first.copyOf(cap)
                next = next.copyOf(cap)
                endWord = endWord.copyOf(cap)
            }
            words.forEachIndexed { index, word ->
                var node = ROOT
                for (ch in word.lowercase()) {
                    var c = first[node]
                    var last = -1
                    while (c >= 0 && chars[c] != ch) {
                        last = c
                        c = next[c]
                    }
                    if (c < 0) {
                        if (count == cap) grow()
                        c = count++
                        chars[c] = ch
                        first[c] = -1
                        next[c] = -1
                        endWord[c] = -1
                        if (last < 0) first[node] = c else next[last] = c
                    }
                    node = c
                }
                if (endWord[node] < 0) endWord[node] = index
            }
            val best = IntArray(count) { Int.MAX_VALUE }

            // Children always have higher node numbers than their parents
            for (node in count - 1 downTo 0) {
                var b = if (endWord[node] >= 0) endWord[node] else Int.MAX_VALUE
                var c = first[node]
                while (c >= 0) {
                    if (best[c] < b) b = best[c]
                    c = next[c]
                }
                best[node] = b
            }
            return WordDictionary(
                words.toTypedArray(),
                freqs.toShortArray(),
                chars.copyOf(count),
                first.copyOf(count),
                next.copyOf(count),
                endWord.copyOf(count),
                best,
            )
        }
    }
}

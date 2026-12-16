package com.dessalines.thumbkey.prediction

import java.io.DataInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.tanh

/**
 * AI mode's small next-word model: the previous three words go through a word embedding and one
 * hidden layer, and come out as a probability for each of its 6,000 words. It was trained on
 * public-domain Project Gutenberg books, and its weights are stored as 8-bit numbers.
 *
 * It runs on the phone, only while AI mode is on, once per word boundary.
 */
class NeuralPredictor private constructor(
    private val vocab: Array<String>,
    private val dim: Int,
    private val context: Int,
    private val hidden: Int,
    // Word embeddings, also the output weights: vocab x dim
    private val emb: FloatArray,
    // hidden x (context * dim)
    private val w1: FloatArray,
    private val b1: FloatArray,
    // dim x hidden
    private val w2: FloatArray,
    private val b2: FloatArray,
    private val bOut: FloatArray,
) {
    private val index = HashMap<String, Int>(vocab.size * 2).apply { vocab.forEachIndexed { i, w -> put(w.lowercase(), i) } }

    private var lastKey: String? = null
    private var lastLogProbs: FloatArray? = null

    val vocabSize: Int get() = vocab.size

    fun word(i: Int): String = vocab[i]

    fun indexOf(word: String): Int = index[word.lowercase()] ?: -1

    /**
     * Natural-log probabilities of each word coming next. `previous` holds the words before,
     * oldest first; an empty string marks a sentence start.
     */
    fun logProbs(previous: List<String>): FloatArray {
        val ctx = ArrayList<Int>(context)
        val tail = previous.takeLast(context)
        repeat(context - tail.size) { ctx.add(START) }
        tail.forEach { w -> ctx.add(if (w.isEmpty()) START else index[w.lowercase()] ?: UNKNOWN) }
        val key = ctx.joinToString(",")
        if (key == lastKey) lastLogProbs?.let { return it }

        val x = FloatArray(context * dim)
        ctx.forEachIndexed { c, id -> System.arraycopy(emb, id * dim, x, c * dim, dim) }
        val h = FloatArray(hidden)
        for (j in 0 until hidden) {
            var s = b1[j]
            val off = j * x.size
            for (k in x.indices) s += w1[off + k] * x[k]
            h[j] = tanh(s)
        }
        val y = FloatArray(dim)
        for (d in 0 until dim) {
            var s = b2[d]
            val off = d * hidden
            for (j in 0 until hidden) s += w2[off + j] * h[j]
            y[d] = s
        }
        val out = FloatArray(vocab.size)
        var max = Float.NEGATIVE_INFINITY
        for (v in vocab.indices) {
            var s = bOut[v]
            val off = v * dim
            for (d in 0 until dim) s += emb[off + d] * y[d]
            out[v] = s
            if (s > max) max = s
        }
        // The two markers are never suggested
        out[START] = Float.NEGATIVE_INFINITY
        out[UNKNOWN] = Float.NEGATIVE_INFINITY
        var sum = 0.0
        for (v in out.indices) sum += exp((out[v] - max).toDouble())
        val logZ = max + ln(sum).toFloat()
        for (v in out.indices) out[v] -= logZ
        lastKey = key
        lastLogProbs = out
        return out
    }

    /** The `max` likeliest next words, with their natural-log probabilities. */
    fun top(
        previous: List<String>,
        max: Int,
    ): List<Pair<String, Float>> {
        val lp = logProbs(previous)
        val best = IntArray(max) { -1 }
        for (v in lp.indices) {
            if (lp[v] == Float.NEGATIVE_INFINITY) continue
            var pos = max
            while (pos > 0 && (best[pos - 1] < 0 || lp[best[pos - 1]] < lp[v])) pos--
            if (pos < max) {
                System.arraycopy(best, pos, best, pos + 1, max - pos - 1)
                best[pos] = v
            }
        }
        return best.filter { it >= 0 }.map { vocab[it] to lp[it] }
    }

    companion object {
        private const val START = 0
        private const val UNKNOWN = 1

        fun load(input: InputStream): NeuralPredictor {
            val bytes = DataInputStream(input).use { it.readBytes() }
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val magic = ByteArray(4).also { buf.get(it) }
            require(String(magic, Charsets.US_ASCII) == "TKNN") { "Not a Thumbkey model" }
            val version = buf.int
            require(version == 1) { "Unknown model version $version" }
            val v = buf.int
            val d = buf.int
            val ctx = buf.int
            val h = buf.int
            val vocab =
                Array(v) {
                    val len = buf.short.toInt() and 0xffff
                    val b = ByteArray(len).also { buf.get(it) }
                    String(b, Charsets.UTF_8)
                }

            fun matrix(
                rows: Int,
                cols: Int,
            ): FloatArray {
                val scales = FloatArray(rows) { buf.float }
                val m = FloatArray(rows * cols)
                for (r in 0 until rows) {
                    val s = scales[r]
                    for (c in 0 until cols) m[r * cols + c] = buf.get() * s
                }
                return m
            }

            fun vector(n: Int) = FloatArray(n) { buf.float }
            val emb = matrix(v, d)
            val w1 = matrix(h, ctx * d)
            val w2 = matrix(d, h)
            return NeuralPredictor(vocab, d, ctx, h, emb, w1, vector(h), w2, vector(d), vector(v))
        }
    }
}

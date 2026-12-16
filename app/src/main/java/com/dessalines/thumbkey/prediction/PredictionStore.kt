package com.dessalines.thumbkey.prediction

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.dessalines.thumbkey.utils.TAG
import java.io.File
import java.util.concurrent.Executors

/**
 * Holds the one prediction engine of the app's process, shared by the keyboard and the settings.
 * The word list loads once, on a background thread, the first time it's needed. The AI model
 * loads only while AI mode is on. Learned words are saved in batches, never while idle.
 *
 * The engine is only used on the main thread; the background thread reads and writes files.
 */
object PredictionStore {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    var engine: PredictionEngine? = null
        private set

    private var loading = false
    private var neuralLoading = false
    private val waiting = ArrayList<() -> Unit>()

    private const val ASSETS = "predictions"
    private const val LEARNED_FILE = "learned_words.txt"

    /** Saves after this many new words, and whenever the keyboard closes. */
    const val SAVE_EVERY = 25

    /** Loads the engine if needed, then runs `onReady` on the main thread. */
    fun ensureLoaded(
        context: Context,
        onReady: () -> Unit = {},
    ) {
        val app = context.applicationContext
        val settings = PredictionSettings(app)
        engine?.let {
            configure(app, it, settings)
            onReady()
            return
        }
        waiting.add(onReady)
        if (loading) return
        loading = true
        worker.execute {
            try {
                val assets = app.assets
                val dict = assets.open("$ASSETS/words_en_au.txt").bufferedReader().use { WordDictionary.load(it) }
                val apostrophes = PredictionEngine.readPairs(assets.open("$ASSETS/auto_replace.txt").bufferedReader().use { it.readText() })
                val usToAu = PredictionEngine.readPairs(assets.open("$ASSETS/us_to_au.txt").bufferedReader().use { it.readText() })
                val personal = PersonalDictionary()
                val file = File(app.filesDir, LEARNED_FILE)
                if (file.exists()) personal.load(file.readText(), merge = false)
                val e = PredictionEngine(dict, personal, apostrophes, usToAu)
                main.post {
                    engine = e
                    loading = false
                    configure(app, e, PredictionSettings(app))
                    val callbacks = waiting.toList()
                    waiting.clear()
                    callbacks.forEach { it() }
                }
            } catch (ex: Exception) {
                Log.e(TAG, "Couldn't load the word list", ex)
                main.post {
                    loading = false
                    waiting.clear()
                }
            }
        }
    }

    /** Applies the settings: the spelling, and loads or drops the AI model. */
    fun configure(
        context: Context,
        e: PredictionEngine,
        settings: PredictionSettings,
    ) {
        e.australian = settings.australian
        e.mode = settings.mode
        if (settings.mode == PredictionMode.AI) {
            if (e.neural == null && !neuralLoading) {
                neuralLoading = true
                val app = context.applicationContext
                worker.execute {
                    val model =
                        try {
                            app.assets.open("$ASSETS/nextword.bin").use { NeuralPredictor.load(it) }
                        } catch (ex: Exception) {
                            Log.e(TAG, "Couldn't load the AI model", ex)
                            null
                        }
                    main.post {
                        neuralLoading = false
                        if (e.mode == PredictionMode.AI) e.neural = model
                    }
                }
            }
        } else {
            // Frees the model's memory in light mode
            e.neural = null
        }
    }

    /** Saves the learned words in the background, if anything changed. */
    fun saveIfNeeded(context: Context) {
        val e = engine ?: return
        if (e.personal.unsaved == 0) return
        val text = e.personal.serialize()
        e.personal.markSaved()
        val dir = context.applicationContext.filesDir
        worker.execute {
            try {
                val tmp = File(dir, "$LEARNED_FILE.tmp")
                tmp.writeText(text)
                if (!tmp.renameTo(File(dir, LEARNED_FILE))) Log.e(TAG, "Couldn't save the learned words")
            } catch (ex: Exception) {
                Log.e(TAG, "Couldn't save the learned words", ex)
            }
        }
    }
}

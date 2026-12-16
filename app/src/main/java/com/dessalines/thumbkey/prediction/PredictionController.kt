package com.dessalines.thumbkey.prediction

import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.dessalines.thumbkey.IMEService

/**
 * Connects the prediction engine to the keyboard: reads the text before the cursor, fills the
 * suggestion bar, corrects the word when a space or punctuation mark is typed, puts the typed
 * word back on the backspace right after, and learns the words typed.
 *
 * It does nothing while the keyboard is hidden.
 */
class PredictionController(
    private val ime: IMEService,
) {
    // What the bar shows, the best first
    var suggestions by mutableStateOf<List<Suggestion>>(emptyList())
        private set

    // Whether this text field gets a suggestion bar
    var barVisible by mutableStateOf(false)
        private set

    private var active = false
    private var autocorrectHere = false
    private var learnHere = false

    // Words kept by undoing their correction, where nothing is learned
    private val keptThisSession = HashSet<String>()

    private class Correction(
        val original: String,
        val replacement: String,
        val separator: String,
        val previousKey: String?,
        val learned: Boolean,
    )

    private var lastCorrection: Correction? = null

    fun onStartInputView(info: EditorInfo?) {
        val settings = PredictionSettings(ime)
        // Layouts that build characters as they're typed, like Hangul, keep their own composing text
        val composes = ime.currentKeyboardDefinition?.settings?.textProcessor != null
        active = settings.enabled && !composes && info != null && isTextField(info)
        autocorrectHere = active && settings.autocorrect && info != null && allowsAutocorrect(info)
        learnHere = active && settings.learning && info != null && !isPrivate(info)
        barVisible = active
        lastCorrection = null
        keptThisSession.clear()
        suggestions = emptyList()
        if (active) PredictionStore.ensureLoaded(ime) { refresh() }
    }

    fun onFinishInputView() {
        suggestions = emptyList()
        lastCorrection = null
        PredictionStore.saveIfNeeded(ime)
    }

    fun onSelectionChanged(
        selStart: Int,
        selEnd: Int,
    ) {
        if (!active) return
        if (selStart != selEnd) {
            suggestions = emptyList()
            return
        }
        refresh()
    }

    /** Fills the bar for the text before the cursor. */
    fun refresh() {
        val e = PredictionStore.engine
        if (!active || e == null || ime.isInputRedirected) {
            suggestions = emptyList()
            return
        }
        val ctx = readContext() ?: return
        val list = e.suggest(ctx)
        suggestions = if (autocorrectHere && ctx.typed.lowercase() !in keptThisSession) list else list.map { it.copy(autoCorrect = false) }
    }

    /**
     * Called before the keyboard types `text`. A space or punctuation mark after a word may
     * correct or expand it first, and the word is learned.
     */
    fun beforeCommit(text: String) {
        if (!active || ime.isInputRedirected || text.isEmpty()) return
        val e = PredictionStore.engine ?: return
        val startsWithSeparator = text[0] in SEPARATORS
        if (!startsWithSeparator) {
            lastCorrection = null
            return
        }
        val ic = ime.appConnectionOrNull() ?: return
        val ctx = readContext(ic) ?: return
        lastCorrection = null
        if (ctx.typed.isEmpty() || !ctx.usable) return

        val shortcut = e.shortcutFor(ctx.typed)
        val fix =
            when {
                shortcut != null -> shortcut
                autocorrectHere && ctx.typed.lowercase() !in keptThisSession -> e.correctionFor(ctx)
                else -> null
            }
        var learned = false
        if (fix != null && fix != ctx.typed) {
            ic.beginBatchEdit()
            ic.deleteSurroundingText(ctx.typed.length, 0)
            ic.commitText(fix, 1)
            ic.endBatchEdit()
            // Shortcuts aren't learned as words
            if (shortcut == null) learned = learn(e, ctx, fix)
            lastCorrection = Correction(ctx.typed, fix, text, e.previousKey(ctx), learned)
        } else {
            learn(e, ctx, ctx.typed)
        }
    }

    /** Called before a backspace. Returns true if it put back a corrected word instead. */
    fun undoCorrection(): Boolean {
        val c = lastCorrection ?: return false
        lastCorrection = null
        if (!active || ime.isInputRedirected) return false
        val ic = ime.appConnectionOrNull() ?: return false
        val expected = c.replacement + c.separator
        val before = ic.getTextBeforeCursor(expected.length, 0)?.toString() ?: return false
        if (before != expected) return false
        ic.beginBatchEdit()
        ic.deleteSurroundingText(expected.length, 0)
        ic.commitText(c.original, 1)
        ic.endBatchEdit()
        val e = PredictionStore.engine
        if (e != null && c.learned) e.personal.unlearn(c.previousKey, c.replacement)
        // Keep the word from now on: learned where learning is on, for this field otherwise
        if (e != null && learnHere) {
            e.personal.learn(null, c.original, PredictionEngine.KNOWN_COUNT)
        } else {
            keptThisSession.add(c.original.lowercase())
        }
        return true
    }

    /** Puts a tapped suggestion in place of the word being typed, followed by a space. */
    fun pick(s: Suggestion) {
        if (!active || ime.isInputRedirected) return
        val e = PredictionStore.engine ?: return
        val ic = ime.appConnectionOrNull() ?: return
        val ctx = readContext(ic) ?: return
        lastCorrection = null
        ic.beginBatchEdit()
        if (ctx.typed.isNotEmpty()) ic.deleteSurroundingText(ctx.typed.length, 0)
        ic.commitText(s.text + " ", 1)
        ic.endBatchEdit()
        when (s.kind) {
            SuggestionKind.SHORTCUT -> {}

            // Tapping the word as typed keeps it, so it's learned straight away
            SuggestionKind.TYPED -> {
                if (learnHere) {
                    learn(e, ctx, s.text, PredictionEngine.KNOWN_COUNT)
                } else {
                    keptThisSession.add(s.text.lowercase())
                }
            }

            SuggestionKind.WORD -> learn(e, ctx, s.text)
        }
    }

    /** Whether holding a suggestion can forget it: only words learned from typing. */
    fun canForget(s: Suggestion): Boolean = s.kind == SuggestionKind.WORD && PredictionStore.engine?.isLearned(s.text) == true

    fun forget(s: Suggestion) {
        PredictionStore.engine?.forget(s.text)
        refresh()
    }

    // Counts a word. Returns whether it was counted.
    private fun learn(
        e: PredictionEngine,
        ctx: TextContext,
        word: String,
        times: Int = 1,
    ): Boolean {
        if (!learnHere || word.length > MAX_WORD_LENGTH || word.any { it.isDigit() }) return false
        // The dictionary's spelling, or the one learned before when a sentence start capitalised it
        val display =
            e.canonical(word)
                ?: if (ctx.sentenceStart) e.personal.entry(word)?.word ?: word else word
        e.personal.learn(e.previousKey(ctx), display, times)
        if (e.personal.unsaved >= PredictionStore.SAVE_EVERY) PredictionStore.saveIfNeeded(ime)
        return true
    }

    private fun readContext(ic: InputConnection? = ime.appConnectionOrNull()): TextContext? {
        val before = ic?.getTextBeforeCursor(CONTEXT_CHARS, 0) ?: return null
        return TextContext.parse(before, before.length < CONTEXT_CHARS)
    }

    companion object {
        private const val CONTEXT_CHARS = 80
        private const val MAX_WORD_LENGTH = 40
        private const val SEPARATORS = " .,!?;:)\"\n"

        private fun variation(info: EditorInfo) = info.inputType and InputType.TYPE_MASK_VARIATION

        // Plain text fields; not numbers, phones, dates or raw terminals
        private fun isTextField(info: EditorInfo): Boolean {
            if (info.inputType and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_TEXT) return false
            if (info.inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0) return false
            return variation(info) !in
                listOf(
                    InputType.TYPE_TEXT_VARIATION_PASSWORD,
                    InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
                    InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                    InputType.TYPE_TEXT_VARIATION_URI,
                    InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                    InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
                    InputType.TYPE_TEXT_VARIATION_FILTER,
                )
        }

        // Names keep their spelling
        private fun allowsAutocorrect(info: EditorInfo): Boolean = variation(info) != InputType.TYPE_TEXT_VARIATION_PERSON_NAME

        // Password boxes and incognito tabs, or any app that asks for no personalised learning
        private fun isPrivate(info: EditorInfo): Boolean =
            info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0 ||
                variation(info) in
                listOf(
                    InputType.TYPE_TEXT_VARIATION_PASSWORD,
                    InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
                    InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                )
    }
}

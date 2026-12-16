package com.dessalines.thumbkey.prediction

import android.content.Context

/**
 * The suggestion settings. They're kept apart from the app's settings database, so settings
 * backups from Thumbkey still import unchanged.
 */
class PredictionSettings(
    context: Context,
) {
    private val prefs = context.applicationContext.getSharedPreferences("predictions", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, true)
        set(v) = prefs.edit().putBoolean(KEY_ENABLED, v).apply()

    var autocorrect: Boolean
        get() = prefs.getBoolean(KEY_AUTOCORRECT, true)
        set(v) = prefs.edit().putBoolean(KEY_AUTOCORRECT, v).apply()

    var mode: PredictionMode
        get() = if (prefs.getString(KEY_MODE, null) == PredictionMode.AI.name) PredictionMode.AI else PredictionMode.LIGHT
        set(v) = prefs.edit().putString(KEY_MODE, v.name).apply()

    var australian: Boolean
        get() = prefs.getBoolean(KEY_AUSTRALIAN, true)
        set(v) = prefs.edit().putBoolean(KEY_AUSTRALIAN, v).apply()

    var learning: Boolean
        get() = prefs.getBoolean(KEY_LEARNING, true)
        set(v) = prefs.edit().putBoolean(KEY_LEARNING, v).apply()

    companion object {
        private const val KEY_ENABLED = "enabled"
        private const val KEY_AUTOCORRECT = "autocorrect"
        private const val KEY_MODE = "mode"
        private const val KEY_AUSTRALIAN = "australian"
        private const val KEY_LEARNING = "learning"
    }
}

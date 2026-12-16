package com.dessalines.thumbkey.ui.components.settings.suggestions

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ShortText
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.navigation.NavController
import com.dessalines.thumbkey.R
import com.dessalines.thumbkey.prediction.PredictionMode
import com.dessalines.thumbkey.prediction.PredictionSettings
import com.dessalines.thumbkey.prediction.PredictionStore
import com.dessalines.thumbkey.utils.SimpleTopAppBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.zhanghai.compose.preference.ListPreference
import me.zhanghai.compose.preference.ListPreferenceType
import me.zhanghai.compose.preference.Preference
import me.zhanghai.compose.preference.ProvidePreferenceTheme
import me.zhanghai.compose.preference.SwitchPreference
import java.time.LocalDate

// A shortcut being added (key null) or changed
private data class ShortcutEdit(
    val key: String?,
    val value: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuggestionsSettingsScreen(navController: NavController) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { PredictionSettings(ctx) }

    var enabled by remember { mutableStateOf(prefs.enabled) }
    var autocorrect by remember { mutableStateOf(prefs.autocorrect) }
    var mode by remember { mutableStateOf(prefs.mode) }
    var australian by remember { mutableStateOf(prefs.australian) }
    var learning by remember { mutableStateOf(prefs.learning) }

    // Bumped whenever the learned words or shortcuts change, to show them again
    var version by remember { mutableIntStateOf(0) }
    var ready by remember { mutableStateOf(PredictionStore.engine != null) }
    LaunchedEffect(Unit) {
        PredictionStore.ensureLoaded(ctx) {
            ready = true
            version++
        }
    }

    fun applySettings() {
        PredictionStore.engine?.let { PredictionStore.configure(ctx, it, prefs) }
    }

    fun changed() {
        version++
        PredictionStore.saveIfNeeded(ctx)
    }

    var showClearDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ShortcutEdit?>(null) }

    val exportedMsg = stringResource(R.string.suggestions_exported)
    val importFailedMsg = stringResource(R.string.suggestions_import_failed)
    val importedTemplate = stringResource(R.string.suggestions_imported)

    val exportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
            val e = PredictionStore.engine
            if (uri != null && e != null) {
                val text = e.personal.serialize()
                scope.launch {
                    val ok =
                        withContext(Dispatchers.IO) {
                            runCatching {
                                ctx.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                            }.isSuccess
                        }
                    if (ok) Toast.makeText(ctx, exportedMsg, Toast.LENGTH_SHORT).show()
                }
            }
        }

    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            val e = PredictionStore.engine
            if (uri != null && e != null) {
                scope.launch {
                    val text =
                        withContext(Dispatchers.IO) {
                            runCatching {
                                ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
                            }.getOrNull()
                        }
                    val words = if (text == null) -1 else e.personal.load(text, merge = true)
                    if (words < 0) {
                        Toast.makeText(ctx, importFailedMsg, Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(ctx, importedTemplate.format(words), Toast.LENGTH_SHORT).show()
                        changed()
                    }
                }
            }
        }

    Scaffold(
        topBar = {
            SimpleTopAppBar(
                text = stringResource(R.string.suggestions_settings),
                navController = navController,
            )
        },
        content = { padding ->
            Column(
                modifier =
                    Modifier
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .background(color = MaterialTheme.colorScheme.surface)
                        .imePadding(),
            ) {
                ProvidePreferenceTheme {
                    SwitchPreference(
                        value = enabled,
                        onValueChange = {
                            enabled = it
                            prefs.enabled = it
                        },
                        title = { Text(stringResource(R.string.suggestions_show)) },
                        summary = { Text(stringResource(R.string.suggestions_show_description)) },
                        icon = { Icon(Icons.AutoMirrored.Outlined.ShortText, contentDescription = null) },
                    )
                    SwitchPreference(
                        value = autocorrect,
                        enabled = enabled,
                        onValueChange = {
                            autocorrect = it
                            prefs.autocorrect = it
                        },
                        title = { Text(stringResource(R.string.suggestions_autocorrect)) },
                        summary = { Text(stringResource(R.string.suggestions_autocorrect_description)) },
                        icon = { Icon(Icons.Outlined.Spellcheck, contentDescription = null) },
                    )
                    ListPreference(
                        type = ListPreferenceType.DROPDOWN_MENU,
                        value = mode,
                        enabled = enabled,
                        onValueChange = {
                            mode = it
                            prefs.mode = it
                            applySettings()
                        },
                        values = PredictionMode.entries,
                        valueToText = { AnnotatedString(ctx.getString(modeText(it))) },
                        title = { Text(stringResource(R.string.suggestions_mode)) },
                        summary = { Text(stringResource(modeText(mode))) },
                        icon = { Icon(Icons.Outlined.Psychology, contentDescription = null) },
                    )
                    SwitchPreference(
                        value = australian,
                        enabled = enabled,
                        onValueChange = {
                            australian = it
                            prefs.australian = it
                            applySettings()
                        },
                        title = { Text(stringResource(R.string.suggestions_australian)) },
                        summary = { Text(stringResource(R.string.suggestions_australian_description)) },
                        icon = { Icon(Icons.Outlined.Language, contentDescription = null) },
                    )
                    SwitchPreference(
                        value = learning,
                        enabled = enabled,
                        onValueChange = {
                            learning = it
                            prefs.learning = it
                        },
                        title = { Text(stringResource(R.string.suggestions_learning)) },
                        summary = { Text(stringResource(R.string.suggestions_learning_description)) },
                        icon = { Icon(Icons.Outlined.School, contentDescription = null) },
                    )

                    val engine = PredictionStore.engine
                    if (!ready || engine == null) {
                        Preference(title = { Text(stringResource(R.string.suggestions_loading)) })
                    } else {
                        // Reads `version` so this part shows changes
                        val shortcuts = version.let { engine.personal.shortcuts.toList() }
                        val wordCount = version.let { engine.personal.wordCount }

                        Preference(
                            title = { Text(stringResource(R.string.suggestions_shortcuts)) },
                            summary = { Text(stringResource(R.string.suggestions_shortcuts_description)) },
                            icon = { Icon(Icons.Outlined.AutoFixHigh, contentDescription = null) },
                        )
                        shortcuts.forEach { (key, value) ->
                            Preference(
                                title = { Text(key) },
                                summary = { Text(value, maxLines = 2) },
                                onClick = { editing = ShortcutEdit(key, value) },
                            )
                        }
                        Preference(
                            title = { Text(stringResource(R.string.suggestions_add_shortcut)) },
                            icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                            onClick = { editing = ShortcutEdit(null, "") },
                        )

                        Preference(
                            title = { Text(stringResource(R.string.suggestions_learned_words, wordCount)) },
                        )
                        Preference(
                            title = { Text(stringResource(R.string.suggestions_export)) },
                            icon = { Icon(Icons.Outlined.FileUpload, contentDescription = null) },
                            onClick = { exportLauncher.launch("thumbkey-learned-words-${LocalDate.now()}.txt") },
                        )
                        Preference(
                            title = { Text(stringResource(R.string.suggestions_import)) },
                            icon = { Icon(Icons.Outlined.FileDownload, contentDescription = null) },
                            onClick = { importLauncher.launch(arrayOf("text/plain", "application/octet-stream")) },
                        )
                        Preference(
                            title = { Text(stringResource(R.string.suggestions_clear)) },
                            icon = { Icon(Icons.Outlined.DeleteForever, contentDescription = null) },
                            onClick = { showClearDialog = true },
                        )
                    }
                }
            }
        },
    )

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            text = { Text(stringResource(R.string.suggestions_clear_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    PredictionStore.engine?.personal?.clear()
                    showClearDialog = false
                    changed()
                }) { Text(stringResource(R.string.suggestions_clear)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text(stringResource(R.string.suggestions_cancel)) }
            },
        )
    }

    editing?.let { edit ->
        ShortcutDialog(
            edit = edit,
            onDismiss = { editing = null },
            onSave = { key, value ->
                PredictionStore.engine?.personal?.setShortcut(key, value, oldKey = edit.key)
                editing = null
                changed()
            },
            onDelete = {
                edit.key?.let { PredictionStore.engine?.personal?.setShortcut(it, "", oldKey = it) }
                editing = null
                changed()
            },
        )
    }
}

private fun modeText(mode: PredictionMode): Int =
    when (mode) {
        PredictionMode.LIGHT -> R.string.suggestions_mode_light
        PredictionMode.AI -> R.string.suggestions_mode_ai
    }

// Shortcuts are typed as one word, so they're letters only
private val SHORTCUT_KEY = Regex("^\\p{L}+$")

@Composable
private fun ShortcutDialog(
    edit: ShortcutEdit,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
    onDelete: () -> Unit,
) {
    var key by remember { mutableStateOf(edit.key ?: "") }
    var value by remember { mutableStateOf(edit.value) }
    val keyOk = SHORTCUT_KEY.matches(key.trim())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (edit.key == null) R.string.suggestions_add_shortcut else R.string.suggestions_shortcuts)) },
        text = {
            Column {
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = { Text(stringResource(R.string.suggestions_shortcut)) },
                    supportingText = { Text(stringResource(R.string.suggestions_shortcut_letters_only)) },
                    isError = key.isNotEmpty() && !keyOk,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text(stringResource(R.string.suggestions_shortcut_text)) },
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = keyOk && value.isNotEmpty(),
                onClick = { onSave(key.trim(), value) },
            ) { Text(stringResource(R.string.suggestions_save)) }
        },
        dismissButton = {
            if (edit.key != null) {
                TextButton(onClick = onDelete) { Text(stringResource(R.string.suggestions_delete)) }
            } else {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.suggestions_cancel)) }
            }
        },
    )
}

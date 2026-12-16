package com.dessalines.thumbkey.ui.components.keyboard

import android.content.Context
import android.media.AudioManager
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnection.CURSOR_UPDATE_MONITOR
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.emoji2.emojipicker.EmojiPickerView
import com.dessalines.thumbkey.IMEService
import com.dessalines.thumbkey.R
import com.dessalines.thumbkey.db.AppSettings
import com.dessalines.thumbkey.db.ClipboardRepository
import com.dessalines.thumbkey.db.DEFAULT_ANIMATION_HELPER_SPEED
import com.dessalines.thumbkey.db.DEFAULT_ANIMATION_SPEED
import com.dessalines.thumbkey.db.DEFAULT_AUTO_CAPITALIZE
import com.dessalines.thumbkey.db.DEFAULT_AUTO_SIZE_KEYS
import com.dessalines.thumbkey.db.DEFAULT_BACKDROP_ENABLED
import com.dessalines.thumbkey.db.DEFAULT_CIRCULAR_DRAG_ENABLED
import com.dessalines.thumbkey.db.DEFAULT_CLIPBOARD_HISTORY_ENABLED
import com.dessalines.thumbkey.db.DEFAULT_CLOCKWISE_DRAG_ACTION
import com.dessalines.thumbkey.db.DEFAULT_COUNTERCLOCKWISE_DRAG_ACTION
import com.dessalines.thumbkey.db.DEFAULT_DRAG_RETURN_ENABLED
import com.dessalines.thumbkey.db.DEFAULT_FLOATING_HANDLE_POSITION
import com.dessalines.thumbkey.db.DEFAULT_FLOATING_X_FRACTION
import com.dessalines.thumbkey.db.DEFAULT_FLOATING_Y_FRACTION
import com.dessalines.thumbkey.db.DEFAULT_GHOST_KEYS_ENABLED
import com.dessalines.thumbkey.db.DEFAULT_HIDE_LETTERS
import com.dessalines.thumbkey.db.DEFAULT_HIDE_SYMBOLS
import com.dessalines.thumbkey.db.DEFAULT_IGNORE_BOTTOM_PADDING
import com.dessalines.thumbkey.db.DEFAULT_KEYBOARD_LAYOUT
import com.dessalines.thumbkey.db.DEFAULT_KEYBOARD_OPACITY
import com.dessalines.thumbkey.db.DEFAULT_KEY_ANIMATION_TYPE
import com.dessalines.thumbkey.db.DEFAULT_KEY_BORDER_WIDTH
import com.dessalines.thumbkey.db.DEFAULT_KEY_HEIGHT
import com.dessalines.thumbkey.db.DEFAULT_KEY_PADDING
import com.dessalines.thumbkey.db.DEFAULT_KEY_RADIUS
import com.dessalines.thumbkey.db.DEFAULT_KEY_WIDTH
import com.dessalines.thumbkey.db.DEFAULT_MIN_SWIPE_LENGTH
import com.dessalines.thumbkey.db.DEFAULT_NON_SQUARE_KEYS
import com.dessalines.thumbkey.db.DEFAULT_POSITION
import com.dessalines.thumbkey.db.DEFAULT_POSITION_PADDING
import com.dessalines.thumbkey.db.DEFAULT_PUSHUP_SIZE
import com.dessalines.thumbkey.db.DEFAULT_SLIDE_BACKSPACE_DEADZONE_ENABLED
import com.dessalines.thumbkey.db.DEFAULT_SLIDE_CURSOR_MOVEMENT_MODE
import com.dessalines.thumbkey.db.DEFAULT_SLIDE_ENABLED
import com.dessalines.thumbkey.db.DEFAULT_SLIDE_HOLD_ENABLED
import com.dessalines.thumbkey.db.DEFAULT_SLIDE_SENSITIVITY
import com.dessalines.thumbkey.db.DEFAULT_SLIDE_SPACEBAR_DEADZONE_ENABLED
import com.dessalines.thumbkey.db.DEFAULT_SOUND_ON_TAP
import com.dessalines.thumbkey.db.DEFAULT_SPACEBAR_MULTITAPS
import com.dessalines.thumbkey.db.DEFAULT_SWIPE_TRAIL_ENABLED
import com.dessalines.thumbkey.db.DEFAULT_SWITCH_TO_LETTERS_AFTER_SPACE
import com.dessalines.thumbkey.db.DEFAULT_VIBRATE_ON_SLIDE
import com.dessalines.thumbkey.db.DEFAULT_VIBRATE_ON_TAP
import com.dessalines.thumbkey.db.MAX_KEYBOARD_OPACITY
import com.dessalines.thumbkey.db.MIN_KEYBOARD_OPACITY
import com.dessalines.thumbkey.keyboards.BACKSPACE_KEY_ITEM
import com.dessalines.thumbkey.keyboards.EMOJI_BACK_KEY_ITEM
import com.dessalines.thumbkey.keyboards.KB_EN_THUMBKEY_MAIN
import com.dessalines.thumbkey.keyboards.NUMERIC_KEY_ITEM
import com.dessalines.thumbkey.keyboards.RETURN_KEY_ITEM
import com.dessalines.thumbkey.utils.CircularDragAction
import com.dessalines.thumbkey.utils.ColorVariant
import com.dessalines.thumbkey.utils.FloatingHandlePosition
import com.dessalines.thumbkey.utils.KeyAction
import com.dessalines.thumbkey.utils.KeyAnimationType
import com.dessalines.thumbkey.utils.KeyboardLayout
import com.dessalines.thumbkey.utils.KeyboardMode
import com.dessalines.thumbkey.utils.KeyboardPosition
import com.dessalines.thumbkey.utils.SlideType
import com.dessalines.thumbkey.utils.TAG
import com.dessalines.thumbkey.utils.getAutoKeyWidth
import com.dessalines.thumbkey.utils.getCurrentLayoutGridColumns
import com.dessalines.thumbkey.utils.getKeyboardMode
import com.dessalines.thumbkey.utils.getModifiedKeyboardDefinition
import com.dessalines.thumbkey.utils.isLeftHandedLayout
import com.dessalines.thumbkey.utils.isPasswordField
import com.dessalines.thumbkey.utils.keyboardPositionToAlignment
import com.dessalines.thumbkey.utils.resolveKeyboardDefinition
import com.dessalines.thumbkey.utils.toBool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.collections.sortedBy
import kotlin.time.TimeMark

@Composable
fun KeyboardScreen(
    settings: AppSettings?,
    clipboardRepository: ClipboardRepository,
    onSwitchLanguage: () -> Unit,
    onChangePosition: ((old: KeyboardPosition) -> KeyboardPosition) -> Unit,
    onToggleHideLetters: () -> Unit,
    onFloatingMoved: (xFraction: Float, yFraction: Float) -> Unit,
    onFloatingBounds: (IntRect) -> Unit,
    onGoToClipboardSettings: () -> Unit,
) {
    val ctx = LocalContext.current as IMEService

    val layout =
        KeyboardLayout.entries.sortedBy { it.ordinal }[
            settings?.keyboardLayout
                ?: DEFAULT_KEYBOARD_LAYOUT,
        ]

    val keyMods = settings?.keyModifications
    val keyboardDefinition = resolveKeyboardDefinition(layout, keyMods)

    var mode by remember {
        val startMode =
            getKeyboardMode(
                ime = ctx,
                autoCapitalize = settings?.autoCapitalize?.toBool() == true && keyboardDefinition.settings.autoShift,
            )

        mutableStateOf(startMode)
    }

    var capsLock by remember {
        mutableStateOf(false)
    }

    // Sketch mode's drawing and candidates, kept while its search uses the letter keys, and
    // while the keyboard is closed
    val sketch = ctx.sketchState

    // The emoji, clipboard and sketch mode searches, typed with the layout's letter keys. Their
    // queries are kept while the keyboard is closed, like sketch mode's drawing.
    val search = ctx.searchState
    LaunchedEffect(mode, search.target) {
        // Opening the emoji picker, the clipboard history or sketch mode closes any search
        if (mode == KeyboardMode.EMOJI || mode == KeyboardMode.CLIPBOARD || mode == KeyboardMode.SKETCH) {
            search.target = null
        }
        // A query filters its screen until that screen and its search are both left
        if (search.target == null) {
            search.clearQueriesExcept(
                when (mode) {
                    KeyboardMode.EMOJI -> KeyboardSearchTarget.EMOJI
                    KeyboardMode.CLIPBOARD -> KeyboardSearchTarget.CLIPBOARD
                    KeyboardMode.SKETCH -> KeyboardSearchTarget.SKETCH
                    else -> null
                },
            )
        }
        // Leaving sketch mode closes its list, so coming back shows the pad. Its search, typed
        // outside sketch mode, keeps the list open.
        if (mode != KeyboardMode.SKETCH && search.target != KeyboardSearchTarget.SKETCH) {
            sketch.list = null
        }
    }

    // A search's back buttons, and the system's Back, leave it for the main keyboard. Sketch
    // mode's list closes with its search, so sketch mode opens on the pad next time.
    val closeSearch = {
        if (search.target == KeyboardSearchTarget.SKETCH) sketch.list = null
        search.target = null
        mode = KeyboardMode.MAIN
    }

    // Enter in a search goes back to the screen it searches, filtered by its query
    val returnFromSearch: () -> Unit = {
        search.target?.let { target ->
            search.target = null
            mode =
                when (target) {
                    KeyboardSearchTarget.EMOJI -> KeyboardMode.EMOJI
                    KeyboardSearchTarget.CLIPBOARD -> KeyboardMode.CLIPBOARD
                    KeyboardSearchTarget.SKETCH -> KeyboardMode.SKETCH
                }
        }
    }

    // The system's Back reaches IMEService, not this screen, but only this screen can close a
    // search. So hand the service closeSearch for it to call on Back during a search, and take
    // it back when this screen leaves, so the service never calls into a screen that's gone.
    // Keyed on the service, so this runs once: closeSearch only touches state that lives as
    // long as this screen, so the first one stays valid.
    DisposableEffect(ctx) {
        ctx.backFromSearch = closeSearch
        onDispose { ctx.backFromSearch = null }
    }

    // Take Back over only while a search is open. Otherwise Back must keep hiding the keyboard.
    // Keyed on whether one is open, not on which, so going from one search to another doesn't
    // run it again. See IMEService.setBackLeavesSearch.
    LaunchedEffect(search.target != null) { ctx.setBackLeavesSearch(search.target != null) }

    // TODO get rid of this crap
    val lastAction = remember { mutableStateOf<Pair<KeyAction, TimeMark>?>(null) }

    val clipboardItems by clipboardRepository.allClipboardItems.observeAsState(initial = emptyList())

    val keyboard =
        when (mode) {
            KeyboardMode.MAIN -> {
                keyboardDefinition.modes.main
            }

            KeyboardMode.SHIFTED -> {
                keyboardDefinition.modes.shifted
            }

            KeyboardMode.NUMERIC -> {
                keyboardDefinition.modes.numeric
            }

            KeyboardMode.CTRLED -> {
                keyboardDefinition.modes.ctrled ?: run {
                    val text = stringResource(R.string.warning_invalid_mode, mode, keyboardDefinition.title)
                    Toast.makeText(ctx, text, Toast.LENGTH_SHORT).show()
                    Log.d(TAG, text)

                    mode = KeyboardMode.MAIN
                    keyboardDefinition.modes.main
                }
            }

            KeyboardMode.ALTED -> {
                keyboardDefinition.modes.alted ?: run {
                    val text = stringResource(R.string.warning_invalid_mode, mode, keyboardDefinition.title)
                    Toast.makeText(ctx, text, Toast.LENGTH_SHORT).show()
                    Log.d(TAG, text)

                    mode = KeyboardMode.MAIN
                    keyboardDefinition.modes.main
                }
            }

            else -> {
                // Emoji and Clipboard modes use their own rendering, which does not depend on this value
                KB_EN_THUMBKEY_MAIN
            }
        }

    val position =
        KeyboardPosition.entries.getOrElse(
            settings?.position ?: DEFAULT_POSITION,
        ) { KeyboardPosition.Center }
    val floatingMode = position == KeyboardPosition.Floating

    val positionPadding = settings?.positionPadding ?: DEFAULT_POSITION_PADDING

    val pushupSizeDp = (settings?.pushupSize ?: DEFAULT_PUSHUP_SIZE).dp
    val ignoreBottomPadding = (settings?.ignoreBottomPadding ?: DEFAULT_IGNORE_BOTTOM_PADDING).toBool()

    val autoCapitalize = (settings?.autoCapitalize ?: DEFAULT_AUTO_CAPITALIZE).toBool()
    val spacebarMultiTaps = (settings?.spacebarMultiTaps ?: DEFAULT_SPACEBAR_MULTITAPS).toBool()
    val switchToLettersAfterSpace =
        (settings?.switchToLettersAfterSpace ?: DEFAULT_SWITCH_TO_LETTERS_AFTER_SPACE).toBool()
    val slideEnabled = (settings?.slideEnabled ?: DEFAULT_SLIDE_ENABLED).toBool()
    val slideCursorMovementMode = (settings?.slideCursorMovementMode ?: DEFAULT_SLIDE_CURSOR_MOVEMENT_MODE)
    val slideSpacebarDeadzoneEnabled = (settings?.slideSpacebarDeadzoneEnabled ?: DEFAULT_SLIDE_SPACEBAR_DEADZONE_ENABLED).toBool()
    val slideBackspaceDeadzoneEnabled = (settings?.slideBackspaceDeadzoneEnabled ?: DEFAULT_SLIDE_BACKSPACE_DEADZONE_ENABLED).toBool()
    val keyBorderWidth = (settings?.keyBorderWidth ?: DEFAULT_KEY_BORDER_WIDTH)
    val vibrateOnTap = (settings?.vibrateOnTap ?: DEFAULT_VIBRATE_ON_TAP).toBool()
    val vibrateOnSlide = (settings?.vibrateOnSlide ?: DEFAULT_VIBRATE_ON_SLIDE).toBool()
    val soundOnTap = (settings?.soundOnTap ?: DEFAULT_SOUND_ON_TAP).toBool()
    val hideLetters = (settings?.hideLetters ?: DEFAULT_HIDE_LETTERS).toBool()
    val hideSymbols = (settings?.hideSymbols ?: DEFAULT_HIDE_SYMBOLS).toBool()
    val backdropEnabled = (settings?.backdropEnabled ?: DEFAULT_BACKDROP_ENABLED).toBool() && !floatingMode
    val backdropColor = MaterialTheme.colorScheme.background
    val backdropPadding = 6.dp
    val keyPadding = settings?.keyPadding ?: DEFAULT_KEY_PADDING
    val autoSizeKeys = (settings?.autoSizeKeys ?: DEFAULT_AUTO_SIZE_KEYS).toBool()
    val effectiveAutoSizeKeys = autoSizeKeys && !floatingMode
    val nonSquareKeys = (settings?.nonSquareKeys ?: DEFAULT_NON_SQUARE_KEYS).toBool()
    val keyboardLayoutIndex = settings?.keyboardLayout ?: DEFAULT_KEYBOARD_LAYOUT
    val legendWidth =
        if (effectiveAutoSizeKeys) {
            getAutoKeyWidth(keyboardLayoutIndex, keyPadding, position, ctx)
        } else {
            settings?.keyWidth ?: DEFAULT_KEY_WIDTH
        }
    val legendHeight =
        if (!nonSquareKeys) {
            legendWidth
        } else {
            settings?.keyHeight ?: DEFAULT_KEY_HEIGHT
        }
    val keyRadius = settings?.keyRadius ?: DEFAULT_KEY_RADIUS
    val dragReturnEnabled = (settings?.dragReturnEnabled ?: DEFAULT_DRAG_RETURN_ENABLED).toBool()
    val circularDragEnabled = (settings?.circularDragEnabled ?: DEFAULT_CIRCULAR_DRAG_ENABLED).toBool()
    val clockwiseDragAction = CircularDragAction.entries[settings?.clockwiseDragAction ?: DEFAULT_CLOCKWISE_DRAG_ACTION]
    val counterclockwiseDragAction =
        CircularDragAction.entries[settings?.counterclockwiseDragAction ?: DEFAULT_COUNTERCLOCKWISE_DRAG_ACTION]
    val ghostKeysEnabled = (settings?.ghostKeysEnabled ?: DEFAULT_GHOST_KEYS_ENABLED).toBool()
    val slideHoldEnabled = (settings?.slideHoldEnabled ?: DEFAULT_SLIDE_HOLD_ENABLED).toBool()

    val keyboardOpacity = (settings?.keyboardOpacity ?: DEFAULT_KEYBOARD_OPACITY).coerceIn(MIN_KEYBOARD_OPACITY, MAX_KEYBOARD_OPACITY)
    val floatingHandlePosition =
        FloatingHandlePosition.entries.getOrElse(
            settings?.floatingHandlePosition ?: DEFAULT_FLOATING_HANDLE_POSITION,
        ) { FloatingHandlePosition.Bottom }
    val floatingXFraction = settings?.floatingXFraction ?: DEFAULT_FLOATING_X_FRACTION
    val floatingYFraction = settings?.floatingYFraction ?: DEFAULT_FLOATING_Y_FRACTION
    val keyAnimationType =
        KeyAnimationType.entries.getOrElse(
            settings?.keyAnimationType ?: DEFAULT_KEY_ANIMATION_TYPE,
        ) { KeyAnimationType.SlideFromTop }
    val swipeTrailEnabled = (settings?.swipeTrailEnabled ?: DEFAULT_SWIPE_TRAIL_ENABLED).toBool()
    val isPassword = remember(ctx) { isPasswordField(ctx) }
    val effectiveSwipeTrailEnabled = swipeTrailEnabled && !isPassword
    val swipeTrailState = rememberSwipeTrailState()

    LaunchedEffect(effectiveSwipeTrailEnabled, mode) {
        if (
            !effectiveSwipeTrailEnabled ||
            mode == KeyboardMode.EMOJI ||
            mode == KeyboardMode.CLIPBOARD ||
            mode == KeyboardMode.SKETCH
        ) {
            swipeTrailState.clear()
        }
    }

    val keyBorderWidthFloat = keyBorderWidth / 10.0f
    val keyBorderColour = MaterialTheme.colorScheme.outline
    val keyHeight = legendHeight.toFloat()
    val keyWidth = legendWidth.toFloat()

    val renderKeyboardContent = @Composable { effectiveKeyWidth: Float, effectiveKeyHeight: Float, isFloating: Boolean ->
        val effectiveLegendWidth = effectiveKeyWidth.toInt()
        val effectiveLegendHeight = effectiveKeyHeight.toInt()
        val cornerRadius = (keyRadius / 100.0f) * ((effectiveKeyWidth + effectiveKeyHeight) / 4.0f)
        val safeInsetsAndPushupModifier =
            if (isFloating) {
                Modifier
            } else {
                Modifier
                    .then(if (!ignoreBottomPadding) Modifier.safeDrawingPadding() else Modifier)
                    .padding(bottom = pushupSizeDp)
            }

        if (mode == KeyboardMode.EMOJI) {
            // Dynamically determine number of rows based on keyboard structure
            val rowCount = keyboardDefinition.modes.main.arr.size
            val controllerKeys =
                if (rowCount <= 3) {
                    listOf(EMOJI_BACK_KEY_ITEM, BACKSPACE_KEY_ITEM, RETURN_KEY_ITEM)
                } else {
                    listOf(EMOJI_BACK_KEY_ITEM, NUMERIC_KEY_ITEM, BACKSPACE_KEY_ITEM, RETURN_KEY_ITEM)
                }
            val keyboardHeight = Dp((effectiveKeyHeight * controllerKeys.size) - (keyPadding * 2))

            // Null while no text field is bound, which a recomposition can hit
            val ic: InputConnection? = ctx.currentInputConnection
            ic?.requestCursorUpdates(0)

            // The emoji picker's search query, which filters it after Enter in the search
            val emojiQuery = search.queryOf(KeyboardSearchTarget.EMOJI)

            // The search above the emoji picker is typed with the layout's letter keys
            val openEmojiSearch = {
                search.target = KeyboardSearchTarget.EMOJI
                mode = KeyboardMode.MAIN
            }

            Box(
                modifier =
                    Modifier
                        .then(
                            if (backdropEnabled) {
                                Modifier.background(backdropColor)
                            } else {
                                Modifier
                            },
                        ),
            ) {
                // adds a pretty line if you're using the backdrop
                if (backdropEnabled) {
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(color = MaterialTheme.colorScheme.surfaceVariant),
                    )
                }
                val emojiModeLayout = keyboardDefinition.modes.emoji
                if (emojiModeLayout != null) {
                    // Custom Emoji layout provides its own functional row at the bottom
                    Column(
                        modifier =
                            Modifier
                                .then(safeInsetsAndPushupModifier)
                                .fillMaxWidth()
                                .then(
                                    if (backdropEnabled) {
                                        Modifier.padding(top = backdropPadding)
                                    } else {
                                        Modifier
                                    },
                                ),
                    ) {
                        val emojiPickerHeight = Dp((effectiveKeyHeight * (emojiModeLayout.arr.size - 1)) - (keyPadding * 2))
                        // The picker, or its search results, under the search field
                        val emojiListHeight = emojiPickerHeight - SEARCH_ENTRY_FIELD_HEIGHT
                        Box(
                            modifier =
                                Modifier
                                    .padding(keyPadding.dp)
                                    .clip(RoundedCornerShape(cornerRadius.dp))
                                    .then(
                                        if (keyBorderWidthFloat > 0.0) {
                                            Modifier.border(
                                                keyBorderWidthFloat.dp,
                                                keyBorderColour,
                                                shape = RoundedCornerShape(cornerRadius.dp),
                                            )
                                        } else {
                                            Modifier
                                        },
                                    ).background(MaterialTheme.colorScheme.surface),
                        ) {
                            val view = LocalView.current
                            val audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                            Column {
                                SearchEntryField(
                                    hint = stringResource(R.string.emoji_search_hint),
                                    onClick = openEmojiSearch,
                                    text = emojiQuery,
                                    compact = true,
                                )
                                if (emojiQuery.isEmpty()) {
                                    AndroidView(
                                        factory = { context ->
                                            val emojiPicker = EmojiPickerView(context)
                                            emojiPicker.setOnEmojiPickedListener {
                                                if (vibrateOnTap) {
                                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                                }
                                                if (soundOnTap) {
                                                    audioManager.playSoundEffect(AudioManager.FX_KEY_CLICK, .1f)
                                                }
                                                ctx.currentInputConnection.commitText(it.emoji, 1)
                                            }
                                            emojiPicker
                                        },
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .height(emojiListHeight),
                                    )
                                } else {
                                    // Filtered by the search's query, kept after Enter in the search
                                    EmojiSearchResults(
                                        query = emojiQuery,
                                        height = emojiListHeight,
                                        vibrateOnTap = vibrateOnTap,
                                        soundOnTap = soundOnTap,
                                        onPick = { ctx.currentInputConnection.commitText(it, 1) },
                                    )
                                }
                            }
                        }
                        Row {
                            val bottomRow = emojiModeLayout.arr.last()
                            bottomRow.forEach { key ->
                                Column {
                                    KeyboardKey(
                                        key = key,
                                        lastAction = lastAction,
                                        legendHeight = effectiveLegendHeight,
                                        legendWidth = effectiveLegendWidth,
                                        keyHeight = effectiveKeyHeight,
                                        keyWidth = effectiveKeyWidth,
                                        keyPadding = keyPadding,
                                        keyBorderWidth = keyBorderWidthFloat,
                                        keyRadius = cornerRadius,
                                        autoCapitalize = autoCapitalize,
                                        keyboardSettings = keyboardDefinition.settings,
                                        spacebarMultiTaps = spacebarMultiTaps,
                                        vibrateOnTap = vibrateOnTap,
                                        vibrateOnSlide = vibrateOnSlide,
                                        soundOnTap = soundOnTap,
                                        hideLetters = hideLetters,
                                        hideSymbols = hideSymbols,
                                        capsLock = capsLock,
                                        animationSpeed = settings?.animationSpeed ?: DEFAULT_ANIMATION_SPEED,
                                        animationHelperSpeed = settings?.animationHelperSpeed ?: DEFAULT_ANIMATION_HELPER_SPEED,
                                        keyAnimationType = keyAnimationType,
                                        minSwipeLength = settings?.minSwipeLength ?: DEFAULT_MIN_SWIPE_LENGTH,
                                        slideSensitivity = settings?.slideSensitivity ?: DEFAULT_SLIDE_SENSITIVITY,
                                        slideEnabled = slideEnabled,
                                        slideCursorMovementMode = slideCursorMovementMode,
                                        slideSpacebarDeadzoneEnabled = slideSpacebarDeadzoneEnabled,
                                        slideBackspaceDeadzoneEnabled = slideBackspaceDeadzoneEnabled,
                                        onToggleShiftMode = { enable ->
                                            mode =
                                                if (enable) {
                                                    KeyboardMode.SHIFTED
                                                } else {
                                                    capsLock = false
                                                    KeyboardMode.MAIN
                                                }
                                        },
                                        onToggleCtrlMode = { enable ->
                                            mode =
                                                if (enable) {
                                                    KeyboardMode.CTRLED
                                                } else {
                                                    KeyboardMode.MAIN
                                                }
                                        },
                                        onToggleAltMode = { enable ->
                                            mode =
                                                if (enable) {
                                                    KeyboardMode.ALTED
                                                } else {
                                                    KeyboardMode.MAIN
                                                }
                                        },
                                        onToggleNumericMode = { enable ->
                                            mode =
                                                if (enable) {
                                                    KeyboardMode.NUMERIC
                                                } else {
                                                    capsLock = false
                                                    KeyboardMode.MAIN
                                                }
                                        },
                                        onToggleEmojiMode = { enable ->
                                            mode =
                                                if (enable) {
                                                    KeyboardMode.EMOJI
                                                } else {
                                                    KeyboardMode.MAIN
                                                }
                                        },
                                        onToggleClipboardMode = { enable ->
                                            mode =
                                                if (enable) {
                                                    KeyboardMode.CLIPBOARD
                                                } else {
                                                    KeyboardMode.MAIN
                                                }
                                        },
                                        onToggleSketchMode = { enable ->
                                            // Not while typing sketch mode's own search
                                            if (search.target != KeyboardSearchTarget.SKETCH) {
                                                mode =
                                                    if (enable) {
                                                        KeyboardMode.SKETCH
                                                    } else {
                                                        KeyboardMode.MAIN
                                                    }
                                            }
                                        },
                                        onToggleCapsLock = {
                                            capsLock = !capsLock
                                            if (capsLock) {
                                                mode = KeyboardMode.SHIFTED
                                            }
                                        },
                                        onToggleHideLetters = onToggleHideLetters,
                                        onAutoCapitalize = { enable ->
                                            if (mode !== KeyboardMode.NUMERIC) {
                                                if (enable) {
                                                    mode = KeyboardMode.SHIFTED
                                                } else if (!capsLock) {
                                                    mode = KeyboardMode.MAIN
                                                }
                                            }
                                        },
                                        onSwitchLanguage = {
                                            onSwitchLanguage()
                                            mode = KeyboardMode.MAIN
                                        },
                                        onChangePosition = onChangePosition,
                                        onKeyEvent = { action ->
                                            when (mode) {
                                                KeyboardMode.CTRLED, KeyboardMode.ALTED -> {
                                                    if (action is KeyAction.SendEvent) {
                                                        mode = KeyboardMode.MAIN
                                                    }
                                                }

                                                KeyboardMode.NUMERIC -> {
                                                    if (
                                                        switchToLettersAfterSpace &&
                                                        action is KeyAction.CommitText &&
                                                        action.text == " "
                                                    ) {
                                                        capsLock = false
                                                        mode = KeyboardMode.MAIN
                                                    }
                                                }

                                                else -> {}
                                            }
                                        },
                                        dragReturnEnabled = dragReturnEnabled,
                                        circularDragEnabled = circularDragEnabled,
                                        clockwiseDragAction = clockwiseDragAction,
                                        counterclockwiseDragAction = counterclockwiseDragAction,
                                        slideHoldEnabled = slideHoldEnabled,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // The picker, or its search results, under the search field
                    val emojiListHeight = keyboardHeight - SEARCH_ENTRY_FIELD_HEIGHT
                    Row(
                        modifier =
                            Modifier
                                .then(safeInsetsAndPushupModifier)
                                .fillMaxWidth()
                                .then(
                                    if (backdropEnabled) {
                                        Modifier.padding(top = backdropPadding)
                                    } else {
                                        Modifier
                                    },
                                ),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .weight(1f) // Take up available space equally
                                    .padding(keyPadding.dp)
                                    .clip(RoundedCornerShape(cornerRadius.dp))
                                    .then(
                                        if (keyBorderWidthFloat > 0.0) {
                                            Modifier.border(
                                                keyBorderWidthFloat.dp,
                                                keyBorderColour,
                                                shape = RoundedCornerShape(cornerRadius.dp),
                                            )
                                        } else {
                                            Modifier
                                        },
                                    ).background(MaterialTheme.colorScheme.surface),
                        ) {
                            val view = LocalView.current
                            val audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                            Column {
                                SearchEntryField(
                                    hint = stringResource(R.string.emoji_search_hint),
                                    onClick = openEmojiSearch,
                                    text = emojiQuery,
                                    compact = true,
                                )
                                if (emojiQuery.isEmpty()) {
                                    AndroidView(
                                        // Write the emoji to our text box when we tap one.
                                        factory = { context ->
                                            val emojiPicker = EmojiPickerView(context)
                                            emojiPicker.setOnEmojiPickedListener {
                                                if (vibrateOnTap) {
                                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                                }
                                                if (soundOnTap) {
                                                    audioManager.playSoundEffect(AudioManager.FX_KEY_CLICK, .1f)
                                                }
                                                ctx.currentInputConnection.commitText(
                                                    it.emoji,
                                                    1,
                                                )
                                            }
                                            emojiPicker
                                        },
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .height(emojiListHeight),
                                    )
                                } else {
                                    // Filtered by the search's query, kept after Enter in the search
                                    EmojiSearchResults(
                                        query = emojiQuery,
                                        height = emojiListHeight,
                                        vibrateOnTap = vibrateOnTap,
                                        soundOnTap = soundOnTap,
                                        onPick = { ctx.currentInputConnection.commitText(it, 1) },
                                    )
                                }
                            }
                        }
                        Column {
                            controllerKeys.forEach { key ->
                                Column {
                                    KeyboardKey(
                                        key = key,
                                        lastAction = lastAction,
                                        legendHeight = effectiveLegendHeight,
                                        legendWidth = effectiveLegendWidth,
                                        keyHeight = effectiveKeyHeight,
                                        keyWidth = effectiveKeyWidth,
                                        keyPadding = keyPadding,
                                        keyBorderWidth = keyBorderWidthFloat,
                                        keyRadius = cornerRadius,
                                        autoCapitalize = autoCapitalize,
                                        keyboardSettings = keyboardDefinition.settings,
                                        spacebarMultiTaps = spacebarMultiTaps,
                                        vibrateOnTap = vibrateOnTap,
                                        vibrateOnSlide = vibrateOnSlide,
                                        soundOnTap = soundOnTap,
                                        hideLetters = hideLetters,
                                        hideSymbols = hideSymbols,
                                        capsLock = capsLock,
                                        animationSpeed =
                                            settings?.animationSpeed
                                                ?: DEFAULT_ANIMATION_SPEED,
                                        animationHelperSpeed =
                                            settings?.animationHelperSpeed
                                                ?: DEFAULT_ANIMATION_HELPER_SPEED,
                                        keyAnimationType = keyAnimationType,
                                        minSwipeLength = settings?.minSwipeLength ?: DEFAULT_MIN_SWIPE_LENGTH,
                                        slideSensitivity = settings?.slideSensitivity ?: DEFAULT_SLIDE_SENSITIVITY,
                                        slideEnabled = slideEnabled,
                                        slideCursorMovementMode = slideCursorMovementMode,
                                        slideSpacebarDeadzoneEnabled = slideSpacebarDeadzoneEnabled,
                                        slideBackspaceDeadzoneEnabled = slideBackspaceDeadzoneEnabled,
                                        onToggleShiftMode = { enable ->
                                            mode =
                                                if (enable) {
                                                    KeyboardMode.SHIFTED
                                                } else {
                                                    capsLock = false
                                                    KeyboardMode.MAIN
                                                }
                                        },
                                        onToggleCtrlMode = { enable ->
                                            mode =
                                                if (enable) {
                                                    KeyboardMode.CTRLED
                                                } else {
                                                    KeyboardMode.MAIN
                                                }
                                        },
                                        onToggleAltMode = { enable ->
                                            mode =
                                                if (enable) {
                                                    KeyboardMode.ALTED
                                                } else {
                                                    KeyboardMode.MAIN
                                                }
                                        },
                                        onToggleNumericMode = { enable ->
                                            mode =
                                                if (enable) {
                                                    KeyboardMode.NUMERIC
                                                } else {
                                                    capsLock = false
                                                    KeyboardMode.MAIN
                                                }
                                        },
                                        onToggleEmojiMode = { enable ->
                                            mode =
                                                if (enable) {
                                                    KeyboardMode.EMOJI
                                                } else {
                                                    KeyboardMode.MAIN
                                                }
                                        },
                                        onToggleClipboardMode = { enable ->
                                            mode =
                                                if (enable) {
                                                    KeyboardMode.CLIPBOARD
                                                } else {
                                                    KeyboardMode.MAIN
                                                }
                                        },
                                        onToggleSketchMode = { enable ->
                                            // Not while typing sketch mode's own search
                                            if (search.target != KeyboardSearchTarget.SKETCH) {
                                                mode =
                                                    if (enable) {
                                                        KeyboardMode.SKETCH
                                                    } else {
                                                        KeyboardMode.MAIN
                                                    }
                                            }
                                        },
                                        onToggleCapsLock = {
                                            capsLock = !capsLock

                                            // Change to shifted mode in case it isn't already shifted
                                            if (capsLock) {
                                                mode = KeyboardMode.SHIFTED
                                            }
                                        },
                                        onToggleHideLetters = onToggleHideLetters,
                                        onAutoCapitalize = { enable ->
                                            if (mode !== KeyboardMode.NUMERIC) {
                                                if (enable) {
                                                    mode = KeyboardMode.SHIFTED
                                                } else if (!capsLock) {
                                                    mode = KeyboardMode.MAIN
                                                }
                                            }
                                        },
                                        onSwitchLanguage = {
                                            onSwitchLanguage()
                                            mode = KeyboardMode.MAIN
                                        },
                                        onChangePosition = onChangePosition,
                                        onKeyEvent = { action ->
                                            when (mode) {
                                                KeyboardMode.CTRLED, KeyboardMode.ALTED -> {
                                                    if (action is KeyAction.SendEvent) {
                                                        mode = KeyboardMode.MAIN
                                                    }
                                                }

                                                KeyboardMode.NUMERIC -> {
                                                    if (
                                                        switchToLettersAfterSpace &&
                                                        action is KeyAction.CommitText &&
                                                        action.text == " "
                                                    ) {
                                                        capsLock = false
                                                        mode = KeyboardMode.MAIN
                                                    }
                                                }

                                                else -> {}
                                            }
                                        },
                                        dragReturnEnabled = dragReturnEnabled,
                                        circularDragEnabled = circularDragEnabled,
                                        clockwiseDragAction = clockwiseDragAction,
                                        counterclockwiseDragAction = counterclockwiseDragAction,
                                        slideHoldEnabled = slideHoldEnabled,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else if (mode == KeyboardMode.CLIPBOARD) {
            // Clipboard history view
            val scope = CoroutineScope(Dispatchers.IO)
            val clipboardHistoryEnabled =
                (settings?.clipboardHistoryEnabled ?: DEFAULT_CLIPBOARD_HISTORY_ENABLED).toBool()

            // Calculate keyboard height based on number of rows
            val rowCount = keyboardDefinition.modes.main.arr.size
            val keyboardHeight = Dp(effectiveKeyHeight * rowCount)

            // Perform auto-cleanup when entering clipboard view, and clear all if disabled
            LaunchedEffect(Unit) {
                if (clipboardHistoryEnabled) {
                    clipboardRepository.clearExpired()
                } else {
                    clipboardRepository.clearAll()
                }
            }

            Box(
                modifier =
                    Modifier
                        .then(
                            if (backdropEnabled) {
                                Modifier.background(backdropColor)
                            } else {
                                Modifier
                            },
                        ),
            ) {
                // adds a pretty line if you're using the backdrop
                if (backdropEnabled) {
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(color = MaterialTheme.colorScheme.surfaceVariant),
                    )
                }
                Box(
                    modifier =
                        Modifier
                            .then(safeInsetsAndPushupModifier)
                            .fillMaxWidth()
                            .height(keyboardHeight)
                            .then(
                                if (backdropEnabled) {
                                    Modifier.padding(top = backdropPadding)
                                } else {
                                    Modifier
                                },
                            ),
                ) {
                    ClipboardHistoryScreen(
                        clipboardItems = clipboardItems,
                        isEnabled = clipboardHistoryEnabled,
                        onItemClick = { item ->
                            // Paste and return to keyboard. The pasted clip becomes the most recent.
                            ctx.currentInputConnection.commitText(item.text, 1)
                            scope.launch { clipboardRepository.updateTimestampToNow(item) }
                            mode = KeyboardMode.MAIN
                        },
                        onItemPaste = { item ->
                            // Paste WITHOUT returning to keyboard
                            ctx.currentInputConnection.commitText(item.text, 1)
                            scope.launch { clipboardRepository.updateTimestampToNow(item) }
                        },
                        onItemDelete = { item ->
                            scope.launch {
                                clipboardRepository.deleteItem(item)
                            }
                        },
                        onItemTogglePin = { item ->
                            scope.launch {
                                clipboardRepository.togglePin(item)
                            }
                        },
                        onBack = {
                            mode = KeyboardMode.MAIN
                        },
                        onClearAll = {
                            scope.launch {
                                clipboardRepository.clearUnpinned()
                            }
                        },
                        onGoToClipboardSettings = onGoToClipboardSettings,
                        onSearch = {
                            // Typed with the layout's letter keys
                            search.target = KeyboardSearchTarget.CLIPBOARD
                            mode = KeyboardMode.MAIN
                        },
                        query = search.queryOf(KeyboardSearchTarget.CLIPBOARD),
                        keyHeight = effectiveKeyHeight,
                        keyPadding = keyPadding,
                        cornerRadius = cornerRadius,
                        vibrateOnTap = vibrateOnTap,
                    )
                }
            }
        } else if (mode == KeyboardMode.SKETCH) {
            val rowCount = keyboardDefinition.modes.main.arr.size

            Box(
                modifier =
                    Modifier
                        .then(
                            if (backdropEnabled) {
                                Modifier.background(backdropColor)
                            } else {
                                Modifier
                            },
                        ),
            ) {
                // adds a pretty line if you're using the backdrop
                if (backdropEnabled) {
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(color = MaterialTheme.colorScheme.surfaceVariant),
                    )
                }
                Box(
                    contentAlignment = if (isFloating) Alignment.BottomStart else keyboardPositionToAlignment(position),
                    modifier =
                        Modifier
                            .then(safeInsetsAndPushupModifier)
                            .fillMaxWidth()
                            .then(
                                if (backdropEnabled) {
                                    Modifier.padding(top = backdropPadding)
                                } else {
                                    Modifier
                                },
                            ),
                ) {
                    SketchScreen(
                        state = sketch,
                        rowCount = rowCount,
                        leftHanded = isLeftHandedLayout(layout.name),
                        keyWidth = effectiveKeyWidth,
                        keyHeight = effectiveKeyHeight,
                        keyPadding = keyPadding,
                        keyBorderWidth = keyBorderWidthFloat,
                        cornerRadius = cornerRadius,
                        vibrateOnTap = vibrateOnTap,
                        soundOnTap = soundOnTap,
                        onCommit = { text ->
                            // Straight to the text field: the layout's text processor and
                            // auto-capitalization don't apply to a drawn character.
                            ctx.ignoreNextCursorMove()
                            ctx.appInputConnection.commitText(text, 1)
                        },
                        onSearch = {
                            search.target = KeyboardSearchTarget.SKETCH
                            mode = KeyboardMode.MAIN
                        },
                    ) { key, onSketchAction ->
                        KeyboardKey(
                            key = key,
                            lastAction = lastAction,
                            legendHeight = effectiveLegendHeight,
                            legendWidth = effectiveLegendWidth,
                            keyHeight = effectiveKeyHeight,
                            keyWidth = effectiveKeyWidth,
                            keyPadding = keyPadding,
                            keyBorderWidth = keyBorderWidthFloat,
                            keyRadius = cornerRadius,
                            autoCapitalize = autoCapitalize,
                            keyboardSettings = keyboardDefinition.settings,
                            spacebarMultiTaps = spacebarMultiTaps,
                            vibrateOnTap = vibrateOnTap,
                            vibrateOnSlide = vibrateOnSlide,
                            soundOnTap = soundOnTap,
                            // Candidates are always shown
                            hideLetters = false,
                            hideSymbols = false,
                            capsLock = false,
                            animationSpeed = settings?.animationSpeed ?: DEFAULT_ANIMATION_SPEED,
                            animationHelperSpeed = settings?.animationHelperSpeed ?: DEFAULT_ANIMATION_HELPER_SPEED,
                            keyAnimationType = keyAnimationType,
                            minSwipeLength = settings?.minSwipeLength ?: DEFAULT_MIN_SWIPE_LENGTH,
                            slideSensitivity = settings?.slideSensitivity ?: DEFAULT_SLIDE_SENSITIVITY,
                            slideEnabled = slideEnabled,
                            slideCursorMovementMode = slideCursorMovementMode,
                            slideSpacebarDeadzoneEnabled = slideSpacebarDeadzoneEnabled,
                            slideBackspaceDeadzoneEnabled = slideBackspaceDeadzoneEnabled,
                            onToggleShiftMode = {},
                            onToggleCtrlMode = {},
                            onToggleAltMode = {},
                            onToggleNumericMode = {},
                            onToggleEmojiMode = {},
                            onToggleClipboardMode = {},
                            onToggleSketchMode = { enable ->
                                if (!enable) mode = KeyboardMode.MAIN
                            },
                            onToggleCapsLock = {},
                            onToggleHideLetters = onToggleHideLetters,
                            // Stay in sketch mode after typing a space
                            onAutoCapitalize = {},
                            onSwitchLanguage = {
                                onSwitchLanguage()
                                mode = KeyboardMode.MAIN
                            },
                            onChangePosition = onChangePosition,
                            onKeyEvent = {},
                            dragReturnEnabled = dragReturnEnabled,
                            circularDragEnabled = circularDragEnabled,
                            clockwiseDragAction = clockwiseDragAction,
                            counterclockwiseDragAction = counterclockwiseDragAction,
                            slideHoldEnabled = slideHoldEnabled,
                            onSketchAction = onSketchAction,
                        )
                    }
                }
            }
        } else {
            // NOTE, this should use or CURSOR_UPDATE_FILTER_INSERTION_MARKER , but it doesn't work on
            // non-compose textfields.
            // This also requires jetpack compose >= 1.6
            // See https://github.com/dessalines/thumb-key/issues/242
            // Null while no text field is bound, which a recomposition can hit
            val ic: InputConnection? = ctx.currentInputConnection
            if (ic?.requestCursorUpdates(CURSOR_UPDATE_MONITOR) == true) {
                Log.d(TAG, "request for cursor updates succeeded, cursor updates will be provided")
            } else {
                Log.d(TAG, "request for cursor updates failed, cursor updates will not be provided")
            }

            val drawKeyboard = @Composable { alignment: Alignment, drawBackdrop: Boolean, posPadding: Int ->
                val modifierPositionPadding =
                    if (posPadding > 0) {
                        Modifier.padding(start = posPadding.dp)
                    } else {
                        Modifier.padding(end = -posPadding.dp)
                    }
                Box(
                    contentAlignment = alignment,
                    modifier =
                        Modifier
                            .then(if (!isFloating) Modifier.fillMaxWidth() else Modifier)
                            .then(if (drawBackdrop) Modifier.background(backdropColor) else (Modifier))
                            .then(safeInsetsAndPushupModifier)
                            .then(
                                if (backdropEnabled) {
                                    Modifier.padding(top = backdropPadding)
                                } else {
                                    Modifier
                                },
                            ),
                ) {
                    // adds a pretty line if you're using the backdrop
                    if (drawBackdrop) {
                        Box(
                            modifier =
                                Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(color = MaterialTheme.colorScheme.surfaceVariant),
                        )
                    }
                    Column(
                        modifier = modifierPositionPadding.captureSwipeTrail(swipeTrailState, effectiveSwipeTrailEnabled),
                    ) {
                        // Word suggestions, while typing in the app's text field
                        if (ctx.predictions.barVisible && search.target == null) {
                            SuggestionBar(
                                suggestions = ctx.predictions.suggestions,
                                width = (effectiveKeyWidth * keyboard.arr.maxOf { row -> row.sumOf { it.widthMultiplier } }).dp,
                                height = (effectiveKeyHeight * 0.55f).coerceIn(32f, 48f).dp,
                                onPick = { suggestion ->
                                    ctx.predictions.pick(suggestion)
                                    // The next word may start a sentence
                                    if (!capsLock && (mode == KeyboardMode.MAIN || mode == KeyboardMode.SHIFTED)) {
                                        mode =
                                            getKeyboardMode(
                                                ime = ctx,
                                                autoCapitalize = autoCapitalize && keyboardDefinition.settings.autoShift,
                                            )
                                    }
                                },
                                onForget = { ctx.predictions.forget(it) },
                                canForget = { ctx.predictions.canForget(it) },
                            )
                        }
                        keyboard.arr.forEachIndexed { i, row ->
                            Row {
                                row.forEachIndexed { j, key ->
                                    Column {
                                        val ghostKey =
                                            if (ghostKeysEnabled) {
                                                when (mode) {
                                                    KeyboardMode.MAIN, KeyboardMode.SHIFTED, KeyboardMode.CTRLED, KeyboardMode.ALTED -> {
                                                        keyboardDefinition.modes.numeric
                                                    }

                                                    else -> {
                                                        null
                                                    }
                                                }?.arr?.getOrNull(i)?.getOrNull(j)
                                            } else {
                                                null
                                            }
                                        KeyboardKey(
                                            key = key,
                                            ghostKey = ghostKey,
                                            lastAction = lastAction,
                                            legendHeight = effectiveLegendHeight,
                                            legendWidth = effectiveLegendWidth,
                                            keyHeight = effectiveKeyHeight,
                                            keyWidth = effectiveKeyWidth,
                                            keyPadding = keyPadding,
                                            keyBorderWidth = keyBorderWidthFloat,
                                            keyRadius = cornerRadius,
                                            autoCapitalize = autoCapitalize,
                                            keyboardSettings = keyboardDefinition.settings,
                                            spacebarMultiTaps = spacebarMultiTaps,
                                            vibrateOnTap = vibrateOnTap,
                                            vibrateOnSlide = vibrateOnSlide,
                                            soundOnTap = soundOnTap,
                                            hideLetters = hideLetters,
                                            hideSymbols = hideSymbols,
                                            capsLock = capsLock,
                                            animationSpeed =
                                                settings?.animationSpeed
                                                    ?: DEFAULT_ANIMATION_SPEED,
                                            animationHelperSpeed =
                                                settings?.animationHelperSpeed
                                                    ?: DEFAULT_ANIMATION_HELPER_SPEED,
                                            keyAnimationType = keyAnimationType,
                                            minSwipeLength =
                                                settings?.minSwipeLength
                                                    ?: DEFAULT_MIN_SWIPE_LENGTH,
                                            slideSensitivity =
                                                settings?.slideSensitivity
                                                    ?: DEFAULT_SLIDE_SENSITIVITY,
                                            slideEnabled = slideEnabled,
                                            slideCursorMovementMode = slideCursorMovementMode,
                                            slideSpacebarDeadzoneEnabled = slideSpacebarDeadzoneEnabled,
                                            slideBackspaceDeadzoneEnabled = slideBackspaceDeadzoneEnabled,
                                            onToggleShiftMode = { enable ->
                                                mode =
                                                    if (enable) {
                                                        KeyboardMode.SHIFTED
                                                    } else {
                                                        capsLock = false
                                                        KeyboardMode.MAIN
                                                    }
                                            },
                                            onToggleCtrlMode = { enable ->
                                                mode =
                                                    if (enable) {
                                                        KeyboardMode.CTRLED
                                                    } else {
                                                        KeyboardMode.MAIN
                                                    }
                                            },
                                            onToggleAltMode = { enable ->
                                                mode =
                                                    if (enable) {
                                                        KeyboardMode.ALTED
                                                    } else {
                                                        KeyboardMode.MAIN
                                                    }
                                            },
                                            onToggleNumericMode = { enable ->
                                                mode =
                                                    if (enable) {
                                                        KeyboardMode.NUMERIC
                                                    } else {
                                                        capsLock = false
                                                        KeyboardMode.MAIN
                                                    }
                                            },
                                            onToggleEmojiMode = { enable ->
                                                mode =
                                                    if (enable) {
                                                        KeyboardMode.EMOJI
                                                    } else {
                                                        KeyboardMode.MAIN
                                                    }
                                            },
                                            onToggleClipboardMode = { enable ->
                                                mode =
                                                    if (enable) {
                                                        KeyboardMode.CLIPBOARD
                                                    } else {
                                                        KeyboardMode.MAIN
                                                    }
                                            },
                                            onToggleSketchMode = { enable ->
                                                // Not while typing sketch mode's own search
                                                if (search.target != KeyboardSearchTarget.SKETCH) {
                                                    mode =
                                                        if (enable) {
                                                            KeyboardMode.SKETCH
                                                        } else {
                                                            KeyboardMode.MAIN
                                                        }
                                                }
                                            },
                                            onToggleCapsLock = {
                                                capsLock = !capsLock

                                                // Change to shifted mode in case it isn't already shifted
                                                if (capsLock) {
                                                    mode = KeyboardMode.SHIFTED
                                                }
                                            },
                                            onToggleHideLetters = onToggleHideLetters,
                                            onKeyEvent = { action ->
                                                when (mode) {
                                                    KeyboardMode.CTRLED, KeyboardMode.ALTED -> {
                                                        if (action is KeyAction.SendEvent) {
                                                            mode = KeyboardMode.MAIN
                                                        }
                                                    }

                                                    KeyboardMode.NUMERIC -> {
                                                        if (
                                                            switchToLettersAfterSpace &&
                                                            action is KeyAction.CommitText &&
                                                            action.text == " "
                                                        ) {
                                                            capsLock = false
                                                            mode = KeyboardMode.MAIN
                                                        }
                                                    }

                                                    else -> {}
                                                }
                                            },
                                            onAutoCapitalize = { enable ->
                                                if (mode !== KeyboardMode.NUMERIC) {
                                                    if (enable) {
                                                        mode = KeyboardMode.SHIFTED
                                                    } else if (!capsLock) {
                                                        mode = KeyboardMode.MAIN
                                                    }
                                                }
                                            },
                                            onSwitchLanguage = {
                                                onSwitchLanguage()
                                                mode = KeyboardMode.MAIN
                                            },
                                            onChangePosition = onChangePosition,
                                            oppositeCaseKey =
                                                when (mode) {
                                                    KeyboardMode.MAIN -> keyboardDefinition.modes.shifted
                                                    KeyboardMode.SHIFTED -> keyboardDefinition.modes.main
                                                    else -> null
                                                }?.arr?.getOrNull(i)?.getOrNull(j),
                                            numericKey =
                                                when (mode) {
                                                    KeyboardMode.MAIN, KeyboardMode.SHIFTED, KeyboardMode.CTRLED, KeyboardMode.ALTED -> {
                                                        keyboardDefinition.modes.numeric.arr
                                                            .getOrNull(i)
                                                            ?.getOrNull(j)
                                                    }

                                                    else -> {
                                                        null
                                                    }
                                                },
                                            dragReturnEnabled = dragReturnEnabled,
                                            circularDragEnabled = circularDragEnabled,
                                            clockwiseDragAction = clockwiseDragAction,
                                            counterclockwiseDragAction = counterclockwiseDragAction,
                                            slideHoldEnabled = slideHoldEnabled,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val drawKeyboards = @Composable {
                if (isFloating) {
                    drawKeyboard(Alignment.BottomStart, false, 0)
                } else {
                    drawKeyboard(keyboardPositionToAlignment(position), backdropEnabled, positionPadding)
                    if (position == KeyboardPosition.Dual) {
                        drawKeyboard(keyboardPositionToAlignment(KeyboardPosition.Right), false, positionPadding)
                    }
                }
            }

            // A search's results, above the search bar and the keys
            val searchResultsHeight = Dp(effectiveKeyHeight * 2)

            if (search.target == KeyboardSearchTarget.SKETCH) {
                // Sketch mode's search, typed with the layout's keys below it
                Column {
                    SketchSearch(
                        state = sketch,
                        search = search,
                        height = searchResultsHeight,
                        vibrateOnTap = vibrateOnTap,
                        soundOnTap = soundOnTap,
                        onPick = { text ->
                            // Stop typing into the search first, so the character goes to the app
                            search.target = null
                            sketch.list = null
                            ctx.setInputRedirect(null)
                            ctx.ignoreNextCursorMove()
                            ctx.appInputConnection.commitText(text, 1)
                            mode = KeyboardMode.SKETCH
                        },
                        onEnter = returnFromSearch,
                        onClose = closeSearch,
                    )
                    Box { drawKeyboards() }
                }
            } else if (search.target == KeyboardSearchTarget.EMOJI) {
                // The emoji picker's search, typed with the layout's keys below it
                Column {
                    EmojiSearch(
                        state = search,
                        height = searchResultsHeight,
                        vibrateOnTap = vibrateOnTap,
                        soundOnTap = soundOnTap,
                        onPick = { emoji ->
                            // Straight to the app's field, past the search the keys type into.
                            // The search stays open, to pick more.
                            ctx.ignoreNextCursorMove()
                            ctx.appInputConnection.commitText(emoji, 1)
                        },
                        onEnter = returnFromSearch,
                        onClose = closeSearch,
                    )
                    Box { drawKeyboards() }
                }
            } else if (search.target == KeyboardSearchTarget.CLIPBOARD) {
                // The clipboard history's search, typed with the layout's keys below it
                val scope = CoroutineScope(Dispatchers.IO)
                Column {
                    ClipboardSearch(
                        state = search,
                        clipboardItems = clipboardItems,
                        height = searchResultsHeight,
                        keyPadding = keyPadding,
                        cornerRadius = cornerRadius,
                        vibrateOnTap = vibrateOnTap,
                        onItemClick = { item ->
                            // Paste and return to the keyboard, like the clipboard history. Stop
                            // typing into the search first, so the text goes to the app.
                            search.target = null
                            ctx.setInputRedirect(null)
                            ctx.ignoreNextCursorMove()
                            ctx.appInputConnection.commitText(item.text, 1)
                            scope.launch { clipboardRepository.updateTimestampToNow(item) }
                        },
                        onItemPaste = { item ->
                            // Paste without closing the search
                            ctx.ignoreNextCursorMove()
                            ctx.appInputConnection.commitText(item.text, 1)
                            scope.launch { clipboardRepository.updateTimestampToNow(item) }
                        },
                        onItemDelete = { item ->
                            scope.launch { clipboardRepository.deleteItem(item) }
                        },
                        onItemTogglePin = { item ->
                            scope.launch { clipboardRepository.togglePin(item) }
                        },
                        onEnter = returnFromSearch,
                        onClose = closeSearch,
                    )
                    Box { drawKeyboards() }
                }
            } else {
                drawKeyboards()
            }
        }
    }

    if (floatingMode) {
        FloatingKeyboardFrame(
            keyWidth = keyWidth,
            keyHeight = keyHeight,
            columns = getCurrentLayoutGridColumns(keyboardLayoutIndex),
            keyboardOpacity = keyboardOpacity,
            handlePosition = floatingHandlePosition,
            floatingXFraction = floatingXFraction,
            floatingYFraction = floatingYFraction,
            vibrateOnTap = vibrateOnTap,
            onMoved = onFloatingMoved,
            onBounds = onFloatingBounds,
            overlay = {
                if (effectiveSwipeTrailEnabled) {
                    SwipeTrailOverlay(
                        state = swipeTrailState,
                        modifier = Modifier.matchParentSize(),
                    )
                }
            },
        ) { floatingKeyWidth, floatingKeyHeight ->
            renderKeyboardContent(floatingKeyWidth, floatingKeyHeight, true)
        }
    } else {
        val dockedOpacityModifier =
            if (keyboardOpacity < MAX_KEYBOARD_OPACITY) {
                Modifier.graphicsLayer {
                    alpha = (keyboardOpacity / 100f).coerceIn(MIN_KEYBOARD_OPACITY / 100f, 1f)
                    compositingStrategy = CompositingStrategy.Offscreen
                }
            } else {
                Modifier
            }
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .then(dockedOpacityModifier),
            ) {
                renderKeyboardContent(keyWidth, keyHeight, false)
            }
            if (effectiveSwipeTrailEnabled) {
                SwipeTrailOverlay(
                    state = swipeTrailState,
                    modifier = Modifier.matchParentSize(),
                )
            }
        }
    }
}

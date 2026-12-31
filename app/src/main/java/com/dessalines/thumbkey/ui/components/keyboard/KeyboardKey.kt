package com.dessalines.thumbkey.ui.components.keyboard
import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.dessalines.thumbkey.IMEService
import com.dessalines.thumbkey.db.DEFAULT_RELATED_SYMBOLS_HOLD_DELAY_MS
import com.dessalines.thumbkey.utils.CircularDirection
import com.dessalines.thumbkey.utils.CircularDragAction
import com.dessalines.thumbkey.utils.FontSizeVariant
import com.dessalines.thumbkey.utils.KeyAction
import com.dessalines.thumbkey.utils.KeyAnimationType
import com.dessalines.thumbkey.utils.KeyC
import com.dessalines.thumbkey.utils.KeyDisplay
import com.dessalines.thumbkey.utils.KeyItemC
import com.dessalines.thumbkey.utils.KeyboardDefinitionSettings
import com.dessalines.thumbkey.utils.KeyboardPosition
import com.dessalines.thumbkey.utils.ReleasedKeyFeedback
import com.dessalines.thumbkey.utils.Selection
import com.dessalines.thumbkey.utils.SlideType
import com.dessalines.thumbkey.utils.SwipeDirection
import com.dessalines.thumbkey.utils.SwipeNWay
import com.dessalines.thumbkey.utils.TAG
import com.dessalines.thumbkey.utils.buildTapActions
import com.dessalines.thumbkey.utils.circularDirection
import com.dessalines.thumbkey.utils.colorVariantToColor
import com.dessalines.thumbkey.utils.deleteWordBeforeCursor
import com.dessalines.thumbkey.utils.doneKeyAction
import com.dessalines.thumbkey.utils.findRelatedSymbols
import com.dessalines.thumbkey.utils.fontSizeVariantToFontSize
import com.dessalines.thumbkey.utils.isPasswordField
import com.dessalines.thumbkey.utils.nextWordAfterCursor
import com.dessalines.thumbkey.utils.performKeyAction
import com.dessalines.thumbkey.utils.previousWordBeforeCursor
import com.dessalines.thumbkey.utils.pxToSp
import com.dessalines.thumbkey.utils.sendDownUpKeyEvent
import com.dessalines.thumbkey.utils.slideCursorDistance
import com.dessalines.thumbkey.utils.startSelection
import com.dessalines.thumbkey.utils.swipeDirection
import com.dessalines.thumbkey.utils.toPx
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

// magic number found from trial and error
private const val DRAG_RETURN_THRESHOLD_FACTOR = 0.71f

private const val SLIDE_HOLD_SLOW_TICK_THRESHOLD = 4 // number of ticks at the slow rate
private const val SLIDE_HOLD_SLOW_TICK_DELAY_MS = 300L // ms between ticks during slow phase
private const val SLIDE_HOLD_FAST_TICK_DELAY_MS = 100L // ms between ticks during fast phase

private const val LONG_PRESS_REPEAT_INITIAL_DELAY_MS = 600L // ms from the long press to its first repeat
private const val LONG_PRESS_REPEAT_DELAY_MS = 100L // ms between the repeats after that

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KeyboardKey(
    key: KeyItemC,
    // Hidden background key to detect swipes for. When a swipe isn't captured by the key, the ghost
    // key will attempt to capture it instead. This is derived automatically from the keyboard
    // layout, and should not be set directly in the keyboard definition.
    ghostKey: KeyItemC? = null,
    lastAction: MutableState<Pair<KeyAction, TimeMark>?>,
    animationHelperSpeed: Int,
    animationSpeed: Int,
    keyAnimationType: KeyAnimationType = KeyAnimationType.SlideFromTop,
    autoCapitalize: Boolean,
    keyboardSettings: KeyboardDefinitionSettings,
    spacebarMultiTaps: Boolean,
    vibrateOnTap: Boolean,
    vibrateOnSlide: Boolean,
    soundOnTap: Boolean,
    hideLetters: Boolean,
    hideSymbols: Boolean,
    capsLock: Boolean,
    legendHeight: Int,
    legendWidth: Int,
    keyPadding: Int,
    keyHeight: Float,
    keyWidth: Float,
    keyBorderWidth: Float,
    keyRadius: Float,
    minSwipeLength: Int,
    slideSensitivity: Int,
    slideEnabled: Boolean,
    slideCursorMovementMode: Int,
    slideSpacebarDeadzoneEnabled: Boolean,
    slideBackspaceDeadzoneEnabled: Boolean,
    onToggleShiftMode: (enable: Boolean) -> Unit,
    onToggleCtrlMode: (enable: Boolean) -> Unit,
    onToggleAltMode: (enable: Boolean) -> Unit,
    onToggleNumericMode: (enable: Boolean) -> Unit,
    onToggleEmojiMode: (enable: Boolean) -> Unit,
    onToggleClipboardMode: (enable: Boolean) -> Unit,
    onToggleSketchMode: (enable: Boolean) -> Unit,
    onToggleCapsLock: () -> Unit,
    onToggleHideLetters: () -> Unit,
    onAutoCapitalize: (enable: Boolean) -> Unit,
    onSwitchLanguage: () -> Unit,
    onChangePosition: ((old: KeyboardPosition) -> KeyboardPosition) -> Unit,
    onKeyEvent: (action: KeyAction) -> Unit,
    oppositeCaseKey: KeyItemC? = null,
    numericKey: KeyItemC? = null,
    dragReturnEnabled: Boolean,
    circularDragEnabled: Boolean,
    clockwiseDragAction: CircularDragAction,
    counterclockwiseDragAction: CircularDragAction,
    slideHoldEnabled: Boolean,
    backspaceHoldRepeatEnabled: Boolean,
    relatedSymbolsEnabled: Boolean = false,
    relatedSymbolsHoldDelayMs: Int = DEFAULT_RELATED_SYMBOLS_HOLD_DELAY_MS,
    onSketchAction: (action: KeyAction.Sketch) -> Unit = {},
) {
    SoundEffectOnInteraction(enabled = false) {
        // Necessary for swipe settings to get updated correctly
        val id =
            key.toString() + ghostKey.toString() + animationHelperSpeed + animationSpeed + autoCapitalize +
                vibrateOnTap + vibrateOnSlide + soundOnTap + legendHeight + legendWidth + minSwipeLength +
                slideSensitivity + slideEnabled + slideCursorMovementMode + slideSpacebarDeadzoneEnabled +
                slideBackspaceDeadzoneEnabled + dragReturnEnabled + circularDragEnabled +
                clockwiseDragAction.ordinal + counterclockwiseDragAction.ordinal +
                slideHoldEnabled

        val ctx = LocalContext.current
        val ime = ctx as IMEService
        val scope = rememberCoroutineScope()

        // Don't show animations for password fields
        val isPasswordField by remember { mutableStateOf(isPasswordField(ime)) }

        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()

        val isDragged = remember { mutableStateOf(false) }
        val releasedFeedback = remember { mutableStateOf<ReleasedKeyFeedback?>(null) }

        var tapCount by remember { mutableIntStateOf(0) }
        val tapActions =
            if (spacebarMultiTaps) {
                buildTapActions(key)
            } else {
                listOf(key.center.action)
            }

        var offsetX by remember { mutableFloatStateOf(0f) }
        var offsetY by remember { mutableFloatStateOf(0f) }
        var hasSlideMoveCursorTriggered by remember { mutableStateOf(false) }
        var timeOfLastAccelerationInput by remember { mutableLongStateOf(0L) }
        var positions by remember { mutableStateOf(listOf<Offset>()) }
        var maxOffset by remember { mutableStateOf(Offset(0f, 0f)) }

        var selection by remember { mutableStateOf(Selection()) }

        // Slide-hold states
        var slideHoldDirection by remember { mutableStateOf<SwipeDirection?>(null) }
        var slideHoldReturnDetected by remember { mutableStateOf(false) }
        var slideHoldTickCount by remember { mutableIntStateOf(0) }
        var slideHoldRepeatJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

        // Repeats the long press while the key is held. Not null from the long press to the release.
        var longPressRepeatJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

        // The related symbols popup, and the direction of the swipe being held
        var relatedSymbols by remember { mutableStateOf<List<String>?>(null) }
        var heldSwipe by remember { mutableStateOf<SwipeDirection?>(null) }

        val backgroundColor =
            if (!(isDragged.value || isPressed)) {
                colorVariantToColor(colorVariant = key.backgroundColor)
            } else {
                MaterialTheme.colorScheme.inversePrimary
            }

        val keyBorderColour = MaterialTheme.colorScheme.outline
        val keySize = (keyHeight + keyWidth) / 2.0
        val view = LocalView.current
        val audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager

        /**
         * The type of haptic feedback to use when moving the cursor with slide
         * gestures, based on the device's supported API.
         */
        val slideHapticConstant =
            if (Build.VERSION.SDK_INT >= 27) {
                HapticFeedbackConstants.TEXT_HANDLE_MOVE
            } else {
                // Compatible with API 24, but vibration will not distinguish between tap and slide
                HapticFeedbackConstants.KEYBOARD_TAP
            }

        LaunchedEffect(key1 = isPressed) {
            if (isPressed) {
                if (vibrateOnTap) {
                    // This is a workaround for only having LongPress
                    // https://stackoverflow.com/questions/68333741/how-to-perform-a-haptic-feedback-in-jetpack-compose
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                }
                if (soundOnTap) {
                    audioManager.playSoundEffect(AudioManager.FX_KEY_CLICK, .1f)
                }
            } else {
                longPressRepeatJob?.cancel()
                longPressRepeatJob = null
            }
        }

        LaunchedEffect(isPressed, isDragged.value, heldSwipe) {
            if (!relatedSymbolsEnabled || !(isPressed || isDragged.value)) return@LaunchedEffect
            val swipe = heldSwipe
            val action =
                when {
                    swipe != null -> key.getSwipe(swipe)?.action ?: ghostKey?.getSwipe(swipe)?.action
                    key.longPress == null -> key.center.action
                    else -> null
                }
            val symbols = action?.let { findRelatedSymbols(it) } ?: return@LaunchedEffect
            delay(relatedSymbolsHoldDelayMs.toLong())
            relatedSymbols = symbols
            if (vibrateOnTap) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
        }

        suspend fun repeatCursorMovement(dir: SwipeDirection) {
            var tickCount = 0
            while (currentCoroutineContext().isActive) {
                val delayMs =
                    if (tickCount < SLIDE_HOLD_SLOW_TICK_THRESHOLD) {
                        SLIDE_HOLD_SLOW_TICK_DELAY_MS
                    } else {
                        SLIDE_HOLD_FAST_TICK_DELAY_MS
                    }
                delay(delayMs)
                val keyCode =
                    when (dir) {
                        SwipeDirection.LEFT -> {
                            KeyEvent.KEYCODE_DPAD_LEFT
                        }

                        SwipeDirection.RIGHT -> {
                            KeyEvent.KEYCODE_DPAD_RIGHT
                        }

                        else -> {
                            // This should never happen)
                            Log.d(TAG, "ERROR: Invalid swipe direction: $dir")
                        }
                    }
                if (slideHoldReturnDetected) {
                    if (dir == SwipeDirection.RIGHT) {
                        nextWordAfterCursor(ime)
                    } else {
                        previousWordBeforeCursor(
                            ime,
                        )
                    }
                } else {
                    sendDownUpKeyEvent(ime.currentInputConnection, keyCode)
                }
                tickCount++
                slideHoldTickCount = tickCount
                if (vibrateOnSlide) view.performHapticFeedback(slideHapticConstant)
            }
        }

        suspend fun repeatDeleteAction() {
            var tickCount = 0
            while (currentCoroutineContext().isActive) {
                val delayMs =
                    if (tickCount < SLIDE_HOLD_SLOW_TICK_THRESHOLD) {
                        SLIDE_HOLD_SLOW_TICK_DELAY_MS
                    } else {
                        SLIDE_HOLD_FAST_TICK_DELAY_MS
                    }
                delay(delayMs)
                if (slideHoldReturnDetected) {
                    deleteWordBeforeCursor(ime)
                } else {
                    sendDownUpKeyEvent(ime.currentInputConnection, KeyEvent.KEYCODE_DEL)
                }
                tickCount++
                slideHoldTickCount = tickCount
                if (vibrateOnSlide) view.performHapticFeedback(slideHapticConstant)
            }
        }

        /**
         * Resets all state variables associated with the slide-hold gesture.
         *
         * @return The number of ticks that occurred during the slide-hold before it was reset.
         */
        fun resetSlideHoldVariables(): Int {
            // Always clean up slide-hold at drag end. Capture ticks before clearing
            // so the branch below can decide whether the hold actually fired.
            val slideHoldTicks = slideHoldTickCount
            slideHoldRepeatJob?.cancel()
            slideHoldRepeatJob = null
            slideHoldDirection = null
            slideHoldReturnDetected = false
            slideHoldTickCount = 0
            return slideHoldTicks
        }

        fun handleSlideHold() {
            // Slide-hold: detect swipe direction, then
            // repeat cursor movement (spacebar) or deletion (backspace) while held
            val returnThreshold = minSwipeLength * DRAG_RETURN_THRESHOLD_FACTOR

            if (slideHoldDirection != null) {
                // Direction already detected; check for return gesture.
                if (!slideHoldReturnDetected && maxOffset.getDistance() >= minSwipeLength) {
                    // Mirrors the drag-return detection in onDragEnd: the gesture qualifies as "slide-and-return" if either
                    // (a) it's close enough to the origin, or
                    // (b) it moved into a different cardinal direction from the max-offset direction.
                    val currentOffset = positions.lastOrNull() ?: Offset(offsetX, offsetY)
                    val closeEnough = currentOffset.getDistance() <= returnThreshold
                    val currentSwipeDirection =
                        swipeDirection(
                            currentOffset.x,
                            currentOffset.y,
                            minSwipeLength,
                            SwipeNWay.FOUR_WAY_CROSS,
                        )
                    val maxSwipeDirection =
                        swipeDirection(
                            maxOffset.x,
                            maxOffset.y,
                            minSwipeLength,
                            SwipeNWay.FOUR_WAY_CROSS,
                        )
                    val oppositeDirection = currentSwipeDirection != maxSwipeDirection
                    if (closeEnough || oppositeDirection) {
                        slideHoldReturnDetected = true
                    }
                }
            } else {
                // Try to detect cardinal swipe direction
                val dir =
                    swipeDirection(
                        offsetX,
                        offsetY,
                        minSwipeLength,
                        SwipeNWay.FOUR_WAY_CROSS,
                    )
                if (dir == null) {
                    return
                }

                slideHoldDirection = dir
                when (key.slideType) {
                    SlideType.MOVE_CURSOR -> {
                        if (dir == SwipeDirection.LEFT || dir == SwipeDirection.RIGHT) {
                            // Launch repeating cursor movement coroutine
                            slideHoldRepeatJob = scope.launch { repeatCursorMovement(dir) }
                        }
                    }

                    SlideType.DELETE -> {
                        // Backspace: only left-swipe is supported
                        if (dir == SwipeDirection.LEFT) {
                            slideHoldRepeatJob = scope.launch { repeatDeleteAction() }
                        }
                    }

                    SlideType.NONE -> {}
                }
            }
        }

        val keyboardKeyModifier =
            Modifier
                .height(keyHeight.dp)
                .width(keyWidth.dp * key.widthMultiplier)
                // Note: pointerInput has a delay when switching keyboards, so you must use this
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    hapticFeedbackEnabled = false, // We manually trigger haptics instead
                    onClick = {
                        // This is the release of a hold that opened the popup
                        if (relatedSymbols != null) return@combinedClickable

                        // Set the last key info, and the tap count
                        val cAction = key.center.action
                        lastAction.value?.let { (lastAction, time) ->
                            if (time.elapsedNow() < 1.seconds && lastAction == cAction && !ime.didCursorMove()) {
                                tapCount += 1
                            } else {
                                tapCount = 0
                            }
                        }
                        lastAction.value = Pair(cAction, TimeSource.Monotonic.markNow())

                        // Set the correct action
                        val action = tapActions[tapCount % tapActions.size]
                        performKeyAction(
                            action = action,
                            ime = ime,
                            autoCapitalize = autoCapitalize,
                            keyboardSettings = keyboardSettings,
                            onToggleShiftMode = onToggleShiftMode,
                            onToggleCtrlMode = onToggleCtrlMode,
                            onToggleAltMode = onToggleAltMode,
                            onToggleNumericMode = onToggleNumericMode,
                            onToggleEmojiMode = onToggleEmojiMode,
                            onToggleClipboardMode = onToggleClipboardMode,
                            onToggleSketchMode = onToggleSketchMode,
                            onToggleCapsLock = onToggleCapsLock,
                            onToggleHideLetters = onToggleHideLetters,
                            onAutoCapitalize = onAutoCapitalize,
                            onSwitchLanguage = onSwitchLanguage,
                            onChangePosition = onChangePosition,
                            onKeyEvent = onKeyEvent,
                            onSketchAction = onSketchAction,
                        )
                        doneKeyAction(action, isDragged, releasedFeedback)
                    },
                    onLongClick = {
                        key.longPress?.let { action ->
                            fun performLongPress() {
                                performKeyAction(
                                    action = action,
                                    ime = ime,
                                    autoCapitalize = autoCapitalize,
                                    keyboardSettings = keyboardSettings,
                                    onToggleShiftMode = onToggleShiftMode,
                                    onToggleCtrlMode = onToggleCtrlMode,
                                    onToggleAltMode = onToggleAltMode,
                                    onToggleNumericMode = onToggleNumericMode,
                                    onToggleEmojiMode = onToggleEmojiMode,
                                    onToggleClipboardMode = onToggleClipboardMode,
                                    onToggleSketchMode = onToggleSketchMode,
                                    onToggleCapsLock = onToggleCapsLock,
                                    onToggleHideLetters = onToggleHideLetters,
                                    onAutoCapitalize = onAutoCapitalize,
                                    onSwitchLanguage = onSwitchLanguage,
                                    onChangePosition = onChangePosition,
                                    onKeyEvent = onKeyEvent,
                                    onSketchAction = onSketchAction,
                                )
                                doneKeyAction(action, isDragged, releasedFeedback)
                                if (vibrateOnTap) {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                }
                                if (soundOnTap) {
                                    audioManager.playSoundEffect(AudioManager.FX_KEY_CLICK, .1f)
                                }
                            }

                            performLongPress()
                            if (key.repeatLongPress && backspaceHoldRepeatEnabled) {
                                longPressRepeatJob?.cancel()
                                longPressRepeatJob =
                                    scope.launch {
                                        // A longer first wait leaves time to let go after one word
                                        delay(LONG_PRESS_REPEAT_INITIAL_DELAY_MS)
                                        while (currentCoroutineContext().isActive) {
                                            // Checked here too, as the cancel on release waits for a recomposition
                                            if (!isPressed) break
                                            performLongPress()
                                            delay(LONG_PRESS_REPEAT_DELAY_MS)
                                        }
                                    }
                            }
                        }
                    },
                )
                // The key1 is necessary, otherwise new swipes wont work
                .pointerInput(key1 = id) {
                    detectDragGestures(
                        onDragStart = {
                            isDragged.value = true
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            // The finger drifted during a repeating hold: keep repeating, don't slide
                            if (longPressRepeatJob != null) return@detectDragGestures
                            if (relatedSymbols != null) return@detectDragGestures

                            val (x, y) = dragAmount
                            offsetX += x
                            offsetY += y
                            val offset = Offset(offsetX, offsetY)
                            positions += offset
                            if (offset.getDistanceSquared() > maxOffset.getDistanceSquared()) {
                                maxOffset =
                                    offset
                            }

                            if (key.slideType == SlideType.NONE) {
                                heldSwipe =
                                    swipeDirection(
                                        offsetX,
                                        offsetY,
                                        minSwipeLength,
                                        if (ghostKey == null) key.swipeType else SwipeNWay.EIGHT_WAY,
                                    )
                            }

                            // First detection is large enough to preserve swipe actions.
                            val slideOffsetTrigger = (keySize.dp.toPx() * 0.75) + minSwipeLength

                            // These keys have a lot of functionality.
                            // We can tap; swipe; slide the cursor left/right; select and delete text
                            // Spacebar:
                            //      Swipe up/down/left/right
                            //      Slide gesture
                            //          With slide gesture deadzone to allow normal swipes
                            //          Without deadzone
                            //      Slide up to enter selection mode.
                            // Backspace key:
                            //      Swipe left and right to delete whole word
                            //      Slide gesture delete
                            //          Wtih slide gesture deadzone to allow normal swipes
                            //          Without deadzone
                            if ((key.slideType == SlideType.MOVE_CURSOR || key.slideType == SlideType.DELETE) && slideHoldEnabled) {
                                handleSlideHold()
                            } else if (key.slideType == SlideType.MOVE_CURSOR && slideEnabled) {
                                val slideSelectionOffsetTrigger =
                                    (keySize.dp.toPx() * 1.25) + minSwipeLength
                                if (abs(offsetY) > slideSelectionOffsetTrigger) {
                                    // If user slides upwards, enable selection
                                    hasSlideMoveCursorTriggered = true
                                    if (!selection.active) {
                                        // Activate selection
                                        selection = startSelection(ime)
                                    }

                                    if (selection.active) {
                                        val cursorMovement =
                                            slideCursorDistance(
                                                offsetX,
                                                timeOfLastAccelerationInput,
                                                slideCursorMovementMode,
                                                slideSensitivity,
                                            )
                                        timeOfLastAccelerationInput = System.currentTimeMillis()
                                        if (cursorMovement >= 1 || cursorMovement <= -1) {
                                            if (cursorMovement < 0.00) {
                                                selection.left(abs(cursorMovement))
                                            } else {
                                                selection.right(abs(cursorMovement))
                                            }
                                            ime.currentInputConnection.setSelection(
                                                selection.selectionStart,
                                                selection.selectionEnd,
                                            )
                                            // reset offsetX, do not reset offsetY when sliding, it will break selecting
                                            offsetX = 0f
                                            // selection has changed; give feedback
                                            if (vibrateOnSlide) {
                                                view.performHapticFeedback(
                                                    slideHapticConstant,
                                                )
                                            }
                                        }
                                    }
                                } else if ((
                                        slideSpacebarDeadzoneEnabled &&
                                            (abs(offsetX) > slideOffsetTrigger) &&
                                            // if we've gone past the deadzone
                                            (!hasSlideMoveCursorTriggered)
                                    ) ||
                                    // OR we don't use the deadzone
                                    ((!hasSlideMoveCursorTriggered) && (!slideSpacebarDeadzoneEnabled)) ||
                                    // OR we have already started slide gesture mode.
                                    hasSlideMoveCursorTriggered
                                ) {
                                    // If user slides horizontally only, move cursor

                                    // The first time we enter this, reset offsetX, because of the slideOffsetTrigger
                                    if (!hasSlideMoveCursorTriggered) {
                                        // reset offsetX, do not reset offsetY when sliding, it will break selecting
                                        offsetX = 0f
                                        hasSlideMoveCursorTriggered = true
                                    }

                                    var lengthOfSelectedText = 0
                                    if (selection.active) {
                                        // Move the cursor to the beginning or end of the selection and exit selection.
                                        val location =
                                            if (offsetX < 0) {
                                                min(selection.start, selection.end)
                                            } else {
                                                max(selection.start, selection.end)
                                            }

                                        selection = Selection(location, location, false)
                                        ime.currentInputConnection.setSelection(
                                            selection.selectionStart,
                                            selection.selectionEnd,
                                        )
                                    } else {
                                        // Check if any text has been selected, but the selection wasn't done by this keyboard.
                                        val selectedText =
                                            ime.currentInputConnection.getSelectedText(0)
                                        if ((!selectedText.isNullOrEmpty()) && selectedText.isNotEmpty()) {
                                            lengthOfSelectedText = selectedText.length
                                        }
                                    }

                                    var cursorMovement =
                                        slideCursorDistance(
                                            offsetX,
                                            timeOfLastAccelerationInput,
                                            slideCursorMovementMode,
                                            slideSensitivity,
                                        )
                                    timeOfLastAccelerationInput = System.currentTimeMillis()
                                    if (cursorMovement > 0) {
                                        // Increment distance by one, because a value of 2 moves the cursor by 1 character.
                                        cursorMovement += 1
                                    }

                                    // Move the cursor
                                    // For some reason, '2' moves the cursor to the right by 1 character.
                                    //                 '-1' moves the cursor to the left  by 1 character.
                                    if (cursorMovement >= 2 || cursorMovement <= -1) {
                                        if (lengthOfSelectedText > 0) {
                                            // Deselect text that has been selected, but the selection wasn't done by this keyboard.
                                            selection = startSelection(ime)
                                            if (selection.active) {
                                                ime.currentInputConnection.setSelection(
                                                    selection.selectionStart,
                                                    selection.selectionEnd,
                                                )
                                            }
                                            // Reset the selection
                                            selection = Selection()

                                            // Move the cursor to the end of the selection if we swipe right.
                                            if (cursorMovement >= 2) {
                                                cursorMovement += lengthOfSelectedText
                                            }
                                        }
                                        ime.currentInputConnection.commitText("", cursorMovement)
                                        // reset offsetX, do not reset offsetY when sliding, it will break selecting
                                        offsetX = 0f
                                        // selection has changed; give feedback
                                        if (vibrateOnSlide) {
                                            view.performHapticFeedback(
                                                slideHapticConstant,
                                            )
                                        }
                                    }
                                }
                            } else if (key.slideType == SlideType.DELETE && slideEnabled) {
                                if (!selection.active) {
                                    timeOfLastAccelerationInput = System.currentTimeMillis()
                                    // Activate selection, first detection is large enough to preserve swipe actions.
                                    if ((
                                            slideBackspaceDeadzoneEnabled &&
                                                (abs(offsetX) > slideOffsetTrigger)
                                        ) ||
                                        !slideBackspaceDeadzoneEnabled
                                    ) {
                                        // reset offsetX, do not reset offsetY when sliding, it will break selecting
                                        offsetX = 0f
                                        selection = startSelection(ime)
                                    }
                                } else {
                                    val cursorMovement =
                                        slideCursorDistance(
                                            offsetX,
                                            timeOfLastAccelerationInput,
                                            slideCursorMovementMode,
                                            slideSensitivity,
                                        )
                                    timeOfLastAccelerationInput = System.currentTimeMillis()
                                    if (cursorMovement >= 1 || cursorMovement <= -1) {
                                        if (cursorMovement < 0.00) {
                                            selection.left(abs(cursorMovement))
                                        } else {
                                            selection.right(abs(cursorMovement))
                                        }
                                        ime.currentInputConnection.setSelection(
                                            selection.selectionStart,
                                            selection.selectionEnd,
                                        )
                                        // reset offsetX, do not reset offsetY when sliding, it will break selecting
                                        offsetX = 0f
                                        // selection has changed; give feedback
                                        if (vibrateOnSlide) {
                                            view.performHapticFeedback(
                                                slideHapticConstant,
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        onDragCancel = {
                            isDragged.value = false
                            heldSwipe = null
                        },
                        onDragEnd = {
                            heldSwipe = null

                            // The hold already did its actions, so its release isn't a swipe
                            if (longPressRepeatJob != null) {
                                longPressRepeatJob?.cancel()
                                longPressRepeatJob = null
                                isDragged.value = false
                                return@detectDragGestures
                            }

                            // Same for a hold that opened the related symbols popup
                            if (relatedSymbols != null) {
                                isDragged.value = false
                                offsetX = 0f
                                offsetY = 0f
                                maxOffset = Offset(0f, 0f)
                                positions = listOf()
                                return@detectDragGestures
                            }

                            lateinit var action: KeyAction

                            val slideHoldTicks = resetSlideHoldVariables()

                            if ((key.slideType == SlideType.MOVE_CURSOR || key.slideType == SlideType.DELETE) &&
                                slideHoldEnabled && slideHoldTicks > 0
                            ) {
                                // The repeat coroutine already handled all movement/deletion; nothing more to do.
                                action = KeyAction.Noop
                                doneKeyAction(action, isDragged, releasedFeedback)
                            } else if (key.slideType == SlideType.NONE ||
                                !slideEnabled ||
                                ((key.slideType == SlideType.DELETE) && !selection.active) ||
                                ((key.slideType == SlideType.MOVE_CURSOR) && !hasSlideMoveCursorTriggered)
                            ) {
                                hasSlideMoveCursorTriggered = false

                                // offset where we recognize if the swipe is back to the initial key
                                // this offset needs to take the minSwipeLength into consideration. Otherwise
                                // just a little (1px) swipe back would trigger the DragReturn action
                                val finalOffsetThreshold =
                                    minSwipeLength * DRAG_RETURN_THRESHOLD_FACTOR

                                // offset needed, at which the swipe qualifies for DragReturn or Circular
                                // depending on minSwipeLength setting to have consistent swipe lengths or circle sizes
                                val maxOffsetThreshold = minSwipeLength

                                val finalOffset = positions.last()
                                // we also consider the final offset small enough if it's kinda big, but
                                // in a different direction than the max offset. This ensures better
                                // swipe-and-return recognition
                                val finalOffsetSmallEnough =
                                    finalOffset.getDistance() <= finalOffsetThreshold ||
                                        (
                                            swipeDirection(
                                                finalOffset.x,
                                                finalOffset.y,
                                                minSwipeLength,
                                                key.swipeType,
                                            )?.equals(
                                                swipeDirection(
                                                    maxOffset.x,
                                                    maxOffset.y,
                                                    minSwipeLength,
                                                    key.swipeType,
                                                ),
                                            ) != true
                                        )

                                val maxOffsetDistance = maxOffset.getDistance().toDouble()
                                val maxOffsetBigEnough = maxOffsetDistance >= maxOffsetThreshold
                                val (resolvedAction, originDirection) =
                                    (
                                        if (maxOffsetBigEnough && finalOffsetSmallEnough) {
                                            (
                                                if (circularDragEnabled) {
                                                    val circularDragActions =
                                                        mapOf(
                                                            CircularDragAction.OppositeCase to oppositeCaseKey?.center?.action,
                                                            CircularDragAction.Numeric to numericKey?.center?.action,
                                                        )
                                                    circularDirection(
                                                        positions,
                                                        finalOffsetThreshold,
                                                        minSwipeLength,
                                                    )?.let {
                                                        when (it) {
                                                            CircularDirection.Clockwise -> {
                                                                circularDragActions[clockwiseDragAction]
                                                            }

                                                            CircularDirection.Counterclockwise -> {
                                                                circularDragActions[counterclockwiseDragAction]
                                                            }
                                                        }
                                                    }?.let { it to null }
                                                } else {
                                                    null
                                                }
                                            ) ?: (
                                                if (dragReturnEnabled) {
                                                    val swipeDir =
                                                        swipeDirection(
                                                            maxOffset.x,
                                                            maxOffset.y,
                                                            minSwipeLength,
                                                            if (ghostKey == null) key.swipeType else SwipeNWay.EIGHT_WAY,
                                                        )
                                                    (
                                                        key.getSwipe(swipeDir)?.swipeReturnAction
                                                            ?: oppositeCaseKey
                                                                ?.getSwipe(
                                                                    swipeDir,
                                                                )?.action
                                                            ?: ghostKey
                                                                ?.getSwipe(
                                                                    swipeDir,
                                                                )?.swipeReturnAction
                                                    )?.let { it to swipeDir }
                                                } else {
                                                    null
                                                }
                                            )
                                        } else {
                                            val swipeDir =
                                                swipeDirection(
                                                    offsetX,
                                                    offsetY,
                                                    minSwipeLength,
                                                    if (ghostKey == null) key.swipeType else SwipeNWay.EIGHT_WAY,
                                                )
                                            (
                                                key.getSwipe(swipeDir)?.action
                                                    ?: ghostKey?.getSwipe(swipeDir)?.action
                                            )?.let { it to swipeDir }
                                        }
                                    ) ?: (key.center.action to null)
                                action = resolvedAction

                                performKeyAction(
                                    action = action,
                                    ime = ime,
                                    autoCapitalize = autoCapitalize,
                                    keyboardSettings = keyboardSettings,
                                    onToggleShiftMode = onToggleShiftMode,
                                    onToggleCtrlMode = onToggleCtrlMode,
                                    onToggleAltMode = onToggleAltMode,
                                    onToggleNumericMode = onToggleNumericMode,
                                    onToggleEmojiMode = onToggleEmojiMode,
                                    onToggleClipboardMode = onToggleClipboardMode,
                                    onToggleSketchMode = onToggleSketchMode,
                                    onToggleCapsLock = onToggleCapsLock,
                                    onToggleHideLetters = onToggleHideLetters,
                                    onAutoCapitalize = onAutoCapitalize,
                                    onSwitchLanguage = onSwitchLanguage,
                                    onChangePosition = onChangePosition,
                                    onKeyEvent = onKeyEvent,
                                    onSketchAction = onSketchAction,
                                )
                                doneKeyAction(
                                    action = action,
                                    pressed = isDragged,
                                    releasedFeedback = releasedFeedback,
                                    originDirection = originDirection,
                                )
                            } else if (key.slideType == SlideType.DELETE) {
                                action =
                                    KeyAction.SendEvent(
                                        KeyEvent(
                                            KeyEvent.ACTION_DOWN,
                                            KeyEvent
                                                .KEYCODE_DEL,
                                        ),
                                    )
                                // only delete if valid selection
                                val sel = ime.currentInputConnection.getSelectedText(0)
                                sel?.let {
                                    if (it.isNotEmpty()) {
                                        performKeyAction(
                                            action = action,
                                            ime = ime,
                                            autoCapitalize = autoCapitalize,
                                            keyboardSettings = keyboardSettings,
                                            onToggleShiftMode = onToggleShiftMode,
                                            onToggleCtrlMode = onToggleCtrlMode,
                                            onToggleAltMode = onToggleAltMode,
                                            onToggleNumericMode = onToggleNumericMode,
                                            onToggleEmojiMode = onToggleEmojiMode,
                                            onToggleClipboardMode = onToggleClipboardMode,
                                            onToggleSketchMode = onToggleSketchMode,
                                            onToggleCapsLock = onToggleCapsLock,
                                            onToggleHideLetters = onToggleHideLetters,
                                            onAutoCapitalize = onAutoCapitalize,
                                            onSwitchLanguage = onSwitchLanguage,
                                            onChangePosition = onChangePosition,
                                            onKeyEvent = onKeyEvent,
                                            onSketchAction = onSketchAction,
                                        )
                                    }
                                    // Play an extra haptic effect on supported devices when slide deleting text
                                    if (vibrateOnSlide && Build.VERSION.SDK_INT >= 30) {
                                        view.performHapticFeedback(HapticFeedbackConstants.REJECT)
                                    }
                                }
                                doneKeyAction(action, isDragged, releasedFeedback)
                            } else {
                                hasSlideMoveCursorTriggered = false
                                action =
                                    KeyAction.SendEvent(
                                        KeyEvent(
                                            KeyEvent.ACTION_UP,
                                            KeyEvent.KEYCODE_DPAD_RIGHT,
                                        ),
                                    )
                                doneKeyAction(action, isDragged, releasedFeedback)
                            }

                            // Set tapCount and lastAction to avoid issues with multitap after slide
                            tapCount = 0
                            lastAction.value = Pair(action, TimeSource.Monotonic.markNow())

                            // Reset the drags
                            offsetX = 0f
                            offsetY = 0f
                            maxOffset = Offset(0f, 0f)
                            positions = listOf()

                            // Reset selection
                            selection = Selection()
                        },
                    )
                }.padding(keyPadding.dp)
                .clip(RoundedCornerShape(keyRadius.dp))
                .then(
                    if (keyBorderWidth > 0.0) {
                        Modifier.border(
                            keyBorderWidth.dp,
                            keyBorderColour,
                            shape = RoundedCornerShape(keyRadius.dp),
                        )
                    } else {
                        (Modifier)
                    },
                ).background(color = backgroundColor)

        // a 3x3 grid
        // Use box so they can overlap
        // Some magic padding numbers so that large radii don't obscure the legends
        val radiusPercent = keyRadius / 100F
        val keyRadiusAdd = 20.dp
        val xPadding = (2 + keyBorderWidth).dp
        val yPadding = (0 + keyBorderWidth).dp

        val diagonalXPadding =
            lerp(
                xPadding,
                xPadding +
                    keyRadiusAdd,
                radiusPercent,
            )
        val diagonalYPadding =
            lerp(
                yPadding,
                yPadding + keyRadiusAdd,
                radiusPercent,
            )

        Box(
            modifier = keyboardKeyModifier,
        ) {
            Box(
                contentAlignment = Alignment.TopStart,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(
                            horizontal = diagonalXPadding,
                            vertical = diagonalYPadding,
                        ),
            ) {
                key.getSwipe(SwipeDirection.TOP_LEFT)?.let {
                    KeyText(it, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock)
                }
            }
            Box(
                contentAlignment = Alignment.TopCenter,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(vertical = yPadding),
            ) {
                key.getSwipe(SwipeDirection.TOP)?.let {
                    KeyText(it, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock)
                }
            }
            Box(
                contentAlignment = Alignment.TopEnd,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(
                            horizontal = diagonalXPadding,
                            vertical = diagonalYPadding,
                        ),
            ) {
                key.getSwipe(SwipeDirection.TOP_RIGHT)?.let {
                    KeyText(it, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock)
                }
            }
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = xPadding),
            ) {
                key.getSwipe(SwipeDirection.LEFT)?.let {
                    KeyText(it, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock)
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .fillMaxSize(),
            ) {
                KeyText(
                    key.center,
                    (keySize - keyBorderWidth).dp,
                    hideLetters,
                    hideSymbols,
                    capsLock,
                )
            }

            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = xPadding),
            ) {
                key.getSwipe(SwipeDirection.RIGHT)?.let {
                    KeyText(it, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock)
                }
            }
            Box(
                contentAlignment = Alignment.BottomStart,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(
                            horizontal = diagonalXPadding,
                            vertical = diagonalYPadding,
                        ),
            ) {
                key.getSwipe(SwipeDirection.BOTTOM_LEFT)?.let {
                    KeyText(it, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock)
                }
            }
            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(vertical = yPadding),
            ) {
                key.getSwipe(SwipeDirection.BOTTOM)?.let {
                    KeyText(it, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock)
                }
            }
            Box(
                contentAlignment = Alignment.BottomEnd,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(
                            horizontal = diagonalXPadding,
                            vertical = diagonalYPadding,
                        ),
            ) {
                key.getSwipe(SwipeDirection.BOTTOM_RIGHT)?.let {
                    KeyText(it, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock)
                }
            }

            relatedSymbols?.let { symbols ->
                RelatedSymbolsPopup(
                    symbols = symbols,
                    keyRadius = keyRadius,
                    keyBorderWidth = keyBorderWidth,
                    onDismiss = { relatedSymbols = null },
                    onSelectSymbol = { symbol ->
                        val action = KeyAction.CommitText(symbol)
                        performKeyAction(
                            action = action,
                            ime = ime,
                            autoCapitalize = autoCapitalize,
                            keyboardSettings = keyboardSettings,
                            onToggleShiftMode = onToggleShiftMode,
                            onToggleCtrlMode = onToggleCtrlMode,
                            onToggleAltMode = onToggleAltMode,
                            onToggleNumericMode = onToggleNumericMode,
                            onToggleEmojiMode = onToggleEmojiMode,
                            onToggleClipboardMode = onToggleClipboardMode,
                            onToggleSketchMode = onToggleSketchMode,
                            onToggleCapsLock = onToggleCapsLock,
                            onToggleHideLetters = onToggleHideLetters,
                            onAutoCapitalize = onAutoCapitalize,
                            onSwitchLanguage = onSwitchLanguage,
                            onChangePosition = onChangePosition,
                            onKeyEvent = onKeyEvent,
                            onSketchAction = onSketchAction,
                        )
                        doneKeyAction(action, isDragged, releasedFeedback)
                        lastAction.value = Pair(action, TimeSource.Monotonic.markNow())
                    },
                )
            }

            if (!isPasswordField) {
                KeyPressFeedbackOverlay(
                    feedback = releasedFeedback.value,
                    keyAnimationType = keyAnimationType,
                    animationSpeed = animationSpeed,
                    animationHelperSpeed = animationHelperSpeed,
                    keySize = keySize,
                )
            }
        }
    }
}

private fun KeyAnimationType.initialTranslationFraction(originDirection: SwipeDirection?): Offset =
    when (this) {
        KeyAnimationType.SlideFromTop -> Offset(0f, -0.5f)
        KeyAnimationType.SlideFromBottom -> Offset(0f, 0.5f)
        KeyAnimationType.SlideFromLeft -> Offset(-0.5f, 0f)
        KeyAnimationType.SlideFromRight -> Offset(0.5f, 0f)
        KeyAnimationType.Fade -> Offset.Zero
        KeyAnimationType.FromOrigin -> originDirection?.originTranslationFraction() ?: Offset.Zero
    }

private fun SwipeDirection.originTranslationFraction(): Offset =
    when (this) {
        SwipeDirection.TOP -> Offset(0f, -0.45f)
        SwipeDirection.BOTTOM -> Offset(0f, 0.45f)
        SwipeDirection.LEFT -> Offset(-0.45f, 0f)
        SwipeDirection.RIGHT -> Offset(0.45f, 0f)
        SwipeDirection.TOP_LEFT -> Offset(-0.42f, -0.42f)
        SwipeDirection.TOP_RIGHT -> Offset(0.42f, -0.42f)
        SwipeDirection.BOTTOM_LEFT -> Offset(-0.42f, 0.42f)
        SwipeDirection.BOTTOM_RIGHT -> Offset(0.42f, 0.42f)
    }

@Composable
private fun KeyPressFeedbackOverlay(
    feedback: ReleasedKeyFeedback?,
    keyAnimationType: KeyAnimationType,
    animationSpeed: Int,
    animationHelperSpeed: Int,
    keySize: Double,
) {
    var activeFeedback by remember { mutableStateOf<ReleasedKeyFeedback?>(null) }
    val enterProgress = remember { Animatable(1f) }
    val exitAlpha = remember { Animatable(0f) }

    LaunchedEffect(feedback?.id) {
        val current = feedback ?: return@LaunchedEffect
        if (animationSpeed <= 0 && animationHelperSpeed <= 0) {
            activeFeedback = null
            return@LaunchedEffect
        }
        activeFeedback = current
        enterProgress.snapTo(if (animationSpeed <= 0) 1f else 0f)
        exitAlpha.snapTo(1f)
        val enterJob =
            if (animationSpeed > 0) {
                launch {
                    enterProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = animationSpeed, easing = FastOutSlowInEasing),
                    )
                }
            } else {
                null
            }
        delay(animationHelperSpeed.coerceAtLeast(0).toLong())
        if (animationSpeed > 0) {
            exitAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = animationSpeed),
            )
        }
        enterJob?.cancel()
        activeFeedback = null
    }

    val current = activeFeedback ?: return
    val useFadeIn = keyAnimationType == KeyAnimationType.Fade || keyAnimationType == KeyAnimationType.FromOrigin
    val originFraction = keyAnimationType.initialTranslationFraction(current.originDirection)
    val spSize =
        fontSizeVariantToFontSize(
            fontSizeVariant = FontSizeVariant.LARGE,
            keySize = keySize.dp,
            isUpperCase = false,
        ).toPx.pxToSp

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val fadeInFactor = if (useFadeIn) enterProgress.value else 1f
                    alpha = (fadeInFactor * exitAlpha.value).coerceIn(0f, 1f)
                    compositingStrategy = CompositingStrategy.Offscreen
                }.background(color = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val remaining = 1f - enterProgress.value
                        translationX = size.width * originFraction.x * remaining
                        translationY = size.height * originFraction.y * remaining
                    },
        ) {
            Text(
                text = current.text,
                fontWeight = FontWeight.Bold,
                fontSize = spSize,
                lineHeight = spSize,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }
    }
}

@Composable
fun KeyText(
    key: KeyC,
    keySize: Dp,
    hideLetters: Boolean,
    hideSymbols: Boolean,
    capsLock: Boolean,
) {
    val color = colorVariantToColor(colorVariant = key.color)
    val isUpperCase =
        when (key.display) {
            is KeyDisplay.TextDisplay -> {
                key.display.text
                    .firstOrNull()
                    ?.isUpperCase() == true
            }

            else -> {
                false
            }
        }
    val fontSize =
        fontSizeVariantToFontSize(
            fontSizeVariant = key.size,
            keySize = keySize,
            isUpperCase = isUpperCase,
        )

    val display =
        if (capsLock) {
            key.capsModeDisplay ?: key.display
        } else {
            key.display
        }

    when (display) {
        is KeyDisplay.IconDisplay -> {
            Icon(
                imageVector = display.icon,
                contentDescription = display.icon.name,
                tint = color,
                modifier = Modifier.size(fontSize),
            )
        }

        is KeyDisplay.TextDisplay -> {
            // Only  hide the letters for text, not symbols
            val containsLetters = display.text.any { it.isLetter() }
            val containsNumbers = display.text.any { it.isDigit() }

            // If its a letter key, use the hide letter setting
            val hideKey =
                if (containsLetters) {
                    hideLetters
                } else {
                    if (containsNumbers) {
                        false
                    } else {
                        hideSymbols
                    }
                }
            if (!hideKey) {
                val spSize = fontSize.toPx.pxToSp
                Text(
                    text = display.text,
                    fontWeight = FontWeight.Bold,
                    fontFamily = display.fontFamily,
                    fontSize = spSize,
                    lineHeight = spSize,
                    color = color,
                )
            }
        }

        null -> {}
    }
}

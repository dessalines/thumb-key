package com.dessalines.thumbkey

import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Region
import android.graphics.drawable.ColorDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.text.InputType
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.inputmethod.CursorAnchorInfo
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethod
import android.widget.LinearLayout
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.compose.ui.unit.IntRect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.dessalines.thumbkey.db.DEFAULT_CLIPBOARD_HISTORY_ENABLED
import com.dessalines.thumbkey.db.DEFAULT_DISABLE_FULLSCREEN_EDITOR
import com.dessalines.thumbkey.db.DEFAULT_POSITION
import com.dessalines.thumbkey.db.DEFAULT_SHOW_ON_SCREEN_KEYBOARD
import com.dessalines.thumbkey.db.DEFAULT_SWITCH_IME_MODE
import com.dessalines.thumbkey.db.DEFAULT_USE_PRIVATE_CLIPBOARD
import com.dessalines.thumbkey.prediction.PredictionController
import com.dessalines.thumbkey.ui.components.keyboard.KeyboardSearchState
import com.dessalines.thumbkey.ui.components.keyboard.SketchState
import com.dessalines.thumbkey.utils.ImeSwitchMode
import com.dessalines.thumbkey.utils.KeyboardDefinition
import com.dessalines.thumbkey.utils.KeyboardLayout
import com.dessalines.thumbkey.utils.KeyboardPosition
import com.dessalines.thumbkey.utils.TAG
import com.dessalines.thumbkey.utils.ThumbKeyClipboardManager
import com.dessalines.thumbkey.utils.resolveKeyboardDefinition
import com.dessalines.thumbkey.utils.toBool

class IMEService :
    InputMethodService(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {
    private fun setupView(): ComposeKeyboardView {
        val app = application as ThumbkeyApplication
        val settingsRepo = app.appSettingsRepository
        val clipboardRepo = app.clipboardRepository

        val appSettings = settingsRepo.appSettings.value
        val layoutIndex = appSettings?.keyboardLayout
        if (layoutIndex != null) {
            currentKeyboardDefinition =
                resolveKeyboardDefinition(KeyboardLayout.entries[layoutIndex], appSettings.keyModifications)
        }

        val view = ComposeKeyboardView(this, settingsRepo, clipboardRepo)
        window?.window?.decorView?.let { decorView ->
            decorView.setViewTreeLifecycleOwner(this)
            decorView.setViewTreeViewModelStoreOwner(this)
            decorView.setViewTreeSavedStateRegistryOwner(this)
        }
        view.let {
            view.setViewTreeLifecycleOwner(this)
            view.setViewTreeViewModelStoreOwner(this)
            view.setViewTreeSavedStateRegistryOwner(this)
        }
        return view
    }

    var currentKeyboardDefinition: KeyboardDefinition? = null

    // While set, the keys type into this field of the keyboard's own, like sketch mode's
    // search, instead of the app's
    private var inputRedirect: InputConnection? = null

    fun setInputRedirect(connection: InputConnection?) {
        inputRedirect = connection
    }

    // The framework's connection is null while no text field is bound, and the framework itself
    // calls this. Kotlin would check a platform value returned as non-null and throw, so pass it
    // through unchecked, as the Java method does. Nullable would break every caller.
    override fun getCurrentInputConnection(): InputConnection = inputRedirect ?: unchecked(super.getCurrentInputConnection())

    /** The app's text field, even while the keys type into the keyboard's own field. */
    val appInputConnection: InputConnection get() = super.getCurrentInputConnection()

    /** The app's text field, or null while none is bound. */
    fun appConnectionOrNull(): InputConnection? = super.getCurrentInputConnection()

    /** Whether the keys type into the keyboard's own field, like a search, instead of the app's. */
    val isInputRedirected: Boolean get() = inputRedirect != null

    // Suggestions and autocorrect
    val predictions by lazy { PredictionController(this) }

    // The emoji, clipboard and sketch mode searches' queries, kept while the keyboard is closed
    // and opened again
    val searchState = KeyboardSearchState()

    // Sketch mode's drawing, kept while the keyboard is closed and opened again
    val sketchState = SketchState(searchState)
    private var clipboardManager: ThumbKeyClipboardManager? = null
    private var isFloatingMode: Boolean = false
    private var floatingPanelBounds: Rect? = null
    private var imeNavBarBottomPx: Int = 0

    private fun isFloatingPosition(position: Int?): Boolean = (position ?: DEFAULT_POSITION) == KeyboardPosition.Floating.ordinal

    fun onFloatingBounds(bounds: IntRect) {
        val rect = Rect(bounds.left, bounds.top, bounds.right, bounds.bottom)
        if (rect != floatingPanelBounds) {
            floatingPanelBounds = rect
            window?.window?.decorView?.requestLayout()
        }
    }

    fun onNavBarBottomInsetChanged(bottomPx: Int) {
        if (bottomPx != imeNavBarBottomPx) {
            imeNavBarBottomPx = bottomPx
            if (isFloatingMode) {
                window?.window?.decorView?.requestLayout()
            }
        }
    }

    private fun applyFloatingWindowLayout(
        win: Window,
        isFullscreen: Boolean = isFullscreenMode,
        isCandidatesOnly: Boolean = false,
    ) {
        win.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        try {
            val inputArea = win.decorView.findViewById<View>(android.R.id.inputArea)
            if (isFloatingMode && !isFullscreen && !isCandidatesOnly) {
                if (inputArea != null) {
                    val lp = inputArea.layoutParams
                    if (lp != null && lp.height != ViewGroup.LayoutParams.MATCH_PARENT) {
                        lp.height = ViewGroup.LayoutParams.MATCH_PARENT
                        inputArea.layoutParams = lp
                    }
                    val panel = inputArea.parent as? LinearLayout
                    if (panel != null &&
                        panel.orientation == LinearLayout.VERTICAL &&
                        (panel.gravity and Gravity.VERTICAL_GRAVITY_MASK) != Gravity.BOTTOM
                    ) {
                        panel.gravity = Gravity.BOTTOM
                    }
                }
                if (win.attributes.height != ViewGroup.LayoutParams.MATCH_PARENT) {
                    win.setLayout(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            } else {
                if (inputArea != null) {
                    val lp = inputArea.layoutParams
                    if (lp != null && lp.height != ViewGroup.LayoutParams.WRAP_CONTENT) {
                        lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
                        inputArea.layoutParams = lp
                    }
                }
                val targetHeight =
                    if (isFullscreen) {
                        ViewGroup.LayoutParams.MATCH_PARENT
                    } else {
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    }
                if (win.attributes.height != targetHeight) {
                    win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, targetHeight)
                }
            }
        } catch (detached: IllegalArgumentException) {
            Log.d(TAG, "IME window not attached while sizing it: ${detached.message}")
        }
    }

    // Leaves the open search for the main keyboard. The system's Back calls it while a search is
    // open, instead of hiding the keyboard. Only KeyboardScreen can change its own state, so it
    // sets this while it's shown.
    var backFromSearch: (() -> Unit)? = null

    // Android 13+ sends the back gesture, and Back, to this callback while it's registered.
    // Older versions send Back to onKeyDown and onKeyUp.
    private val searchBackCallback by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            OnBackInvokedCallback { backFromSearch?.invoke() }
        } else {
            null
        }
    }

    // Whether the system's Back went down while a search was open, so its release leaves it
    private var backLeavesSearch = false

    /**
     * Makes the system's Back leave the search while one is open. KeyboardScreen calls this
     * whenever a search opens or closes. While `searchBackCallback` is registered, it gets Back
     * instead of the keyboard's default handler, which hides the keyboard, so it's registered
     * only during a search. Below Android 13 there's nothing to register: onKeyDown and onKeyUp
     * check for an open search themselves.
     */
    fun setBackLeavesSearch(searchOpen: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val dispatcher = window?.window?.onBackInvokedDispatcher ?: return
        val callback = searchBackCallback as OnBackInvokedCallback
        if (searchOpen) {
            // Registered after the keyboard's own, so it comes first
            dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback)
        } else {
            dispatcher.unregisterOnBackInvokedCallback(callback)
        }
    }

    override fun onKeyDown(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && searchState.target != null && backFromSearch != null) {
            backLeavesSearch = true
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && backLeavesSearch) {
            backLeavesSearch = false
            if (!event.isCanceled) backFromSearch?.invoke()
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    /**
     * This is called every time the keyboard is brought up.
     * You can't use onCreate, because that can't pick up new numeric inputs
     */
    override fun onStartInput(
        attribute: EditorInfo?,
        restarting: Boolean,
    ) {
        super.onStartInput(attribute, restarting)
        setInputRedirect(null)
        // A new keyboard opens on the letters: close the searches and sketch mode's list, but
        // keep its drawing
        sketchState.list = null
        searchState.target = null
        val app = application as ThumbkeyApplication
        isFloatingMode =
            isFloatingPosition(
                app.appSettingsRepository.appSettings.value
                    ?.position,
            )
        if (!isFloatingMode) {
            floatingPanelBounds = null
        }
        val view = this.setupView()
        this.setInputView(view)
        window?.window?.let { applyFloatingWindowLayout(it) }
    }

    // Lifecycle Methods
    private var lifecycleRegistry: LifecycleRegistry = LifecycleRegistry(this)

    private fun handleLifecycleEvent(event: Lifecycle.Event) = lifecycleRegistry.handleLifecycleEvent(event)

    override val lifecycle = lifecycleRegistry

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        val app = application as ThumbkeyApplication
        isFloatingMode =
            isFloatingPosition(
                app.appSettingsRepository.appSettings.value
                    ?.position,
            )
        app.appSettingsRepository.appSettings.observe(this) { settings ->
            val nextFloating = isFloatingPosition(settings?.position)
            if (nextFloating != isFloatingMode) {
                isFloatingMode = nextFloating
                if (!nextFloating) {
                    floatingPanelBounds = null
                }
                window?.window?.let { applyFloatingWindowLayout(it) }
                updateFullscreenMode()
                window?.window?.decorView?.let { decorView ->
                    decorView.requestApplyInsets()
                    decorView.requestLayout()
                }
            }
        }

        // Initialize clipboard manager
        clipboardManager = ThumbKeyClipboardManager(this, app.clipboardRepository)
        clipboardManager?.startListening()
        clipboardManager?.clearExpired()
    }

    override fun onConfigureWindow(
        win: Window,
        isFullscreen: Boolean,
        isCandidatesOnly: Boolean,
    ) {
        super.onConfigureWindow(win, isFullscreen, isCandidatesOnly)
        applyFloatingWindowLayout(win, isFullscreen, isCandidatesOnly)
    }

    // The framework only shows its copy of the text field, the extract view, in fullscreen mode,
    // so a watch uses that mode when showTypedText says so. Elsewhere the framework decides, as
    // before. A floating keyboard is never fullscreen.
    override fun onEvaluateFullscreenMode(): Boolean =
        when {
            isFloatingMode -> false
            watch -> showTypedText(currentInputEditorInfo)
            else -> super.onEvaluateFullscreenMode()
        }

    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        if (!isFloatingMode) return
        val decorView = window?.window?.decorView ?: return
        val decorHeight = decorView.height
        if (decorHeight <= 0) return
        val band = imeNavBarBottomPx.coerceIn(0, decorHeight)
        val top = decorHeight - band
        outInsets.contentTopInsets = top
        outInsets.visibleTopInsets = top
        val bounds = floatingPanelBounds
        if (bounds != null) {
            outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
            outInsets.touchableRegion.setEmpty()
            outInsets.touchableRegion.set(bounds)
            if (band > 0) {
                outInsets.touchableRegion.op(0, top, decorView.width, decorHeight, Region.Op.UNION)
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        floatingPanelBounds = null
        window?.window?.let { applyFloatingWindowLayout(it) }
        window?.window?.decorView?.let { decorView ->
            decorView.requestApplyInsets()
            decorView.requestLayout()
        }
    }

    override fun onDestroy() {
        clipboardManager?.stopListening()
        clipboardManager = null
        super.onDestroy()
        handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    }

    // Cursor update Methods
    override fun onUpdateCursorAnchorInfo(cursorAnchorInfo: CursorAnchorInfo) {
        super.onUpdateCursorAnchorInfo(cursorAnchorInfo)

        cursorMoved =
            if (ignoreCursorMove) {
                ignoreCursorMove = false
                false
            } else {
                Log.d(TAG, "cursor moved")
                cursorAnchorInfo.selectionStart != selectionStart ||
                    cursorAnchorInfo.selectionEnd != selectionEnd
            }

        currentKeyboardDefinition?.settings?.textProcessor?.handleCursorUpdate(
            this,
            selectionStart,
            selectionEnd,
            cursorAnchorInfo.selectionStart,
            cursorAnchorInfo.selectionEnd,
        )

        selectionStart = cursorAnchorInfo.selectionStart
        selectionEnd = cursorAnchorInfo.selectionEnd
    }

    override fun onEvaluateInputViewShown(): Boolean {
        val settingsRepo = (application as ThumbkeyApplication).appSettingsRepository
        val settings = settingsRepo.appSettings.getValue()
        val showOnScreenKeyboard =
            (settings?.showOnScreenKeyboard ?: DEFAULT_SHOW_ON_SCREEN_KEYBOARD).toBool()

        // Always call super implementation because Android docs says:
        // "If you override this method you must call through to the superclass implementation."
        // https://developer.android.com/reference/android/inputmethodservice/InputMethodService#onEvaluateInputViewShown()
        return super.onEvaluateInputViewShown() ||
            showOnScreenKeyboard
    }

    private val watch by lazy { packageManager.hasSystemFeature(PackageManager.FEATURE_WATCH) }

    // Wear's text input screen doesn't show what you type, it leaves that to the keyboard. Show a
    // copy of it above the keys, even when the app asks for no fullscreen or no extract UI, unless
    // the user turned off the fullscreen editor. A text field of type null has no text to show.
    private fun showTypedText(ei: EditorInfo?): Boolean =
        watch &&
            ei != null &&
            ei.inputType != InputType.TYPE_NULL &&
            !fullscreenEditorDisabled()

    private fun fullscreenEditorDisabled(): Boolean {
        val settings = (application as ThumbkeyApplication).appSettingsRepository.appSettings.value
        return (settings?.disableFullscreenEditor ?: DEFAULT_DISABLE_FULLSCREEN_EDITOR).toBool()
    }

    // The framework only opens a fullscreen keyboard when the user asks for it. On a watch every
    // request to open counts as the user's, which also lifts the rule against opening by itself
    // while a hardware keyboard is connected. Phones keep both rules. Since API 36 every request
    // already counts as the user's and SHOW_EXPLICIT is deprecated since API 37, but older versions
    // check it.
    @Suppress("DEPRECATION")
    override fun onShowInputRequested(
        flags: Int,
        configChange: Boolean,
    ): Boolean = super.onShowInputRequested(if (watch) flags or InputMethod.SHOW_EXPLICIT else flags, configChange)

    override fun onStartInputView(
        editorInfo: EditorInfo?,
        restarting: Boolean,
    ) {
        super.onStartInputView(editorInfo, restarting)
        // The framework only checks for fullscreen mode when the keyboard opens, not when it moves
        // to another text field
        if (watch) updateFullscreenMode()
        predictions.onStartInputView(editorInfo)
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int,
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        predictions.onSelectionChanged(newSelStart, newSelEnd)
    }

    // Disable the fullscreen text editor if set by the user. On a watch the typed text is shown
    // even when the app asks for no extract UI.
    override fun onUpdateExtractingVisibility(ei: EditorInfo) {
        if (showTypedText(ei)) {
            setExtractViewShown(true)
            return
        }
        if (fullscreenEditorDisabled()) {
            ei.imeOptions =
                ei.imeOptions or EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN
        }
        super.onUpdateExtractingVisibility(ei)
    }

    // Leave out the action button next to the typed text on a round screen, where it takes width
    // the text needs, unless the keyboard's return key can't do the same. Android still shows it
    // when the app gives the action its own label.
    override fun onUpdateExtractingViews(ei: EditorInfo) {
        if (watch &&
            resources.configuration.isScreenRound &&
            (ei.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) == 0
        ) {
            ei.imeOptions = ei.imeOptions or EditorInfo.IME_FLAG_NO_ACCESSORY_ACTION
        }
        super.onUpdateExtractingViews(ei)
    }

    fun didCursorMove(): Boolean = cursorMoved

    fun ignoreNextCursorMove() {
        // This gets reset on the next call to `onUpdateCursorAnchorInfo`
        ignoreCursorMove = true
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        // Must run before super, which commits any composing text as it stands.
        // Running after it would let the processor write its pending text a second time.
        currentKeyboardDefinition?.settings?.textProcessor?.handleFinishInput(this)
        super.onFinishInputView(finishingInput)
        // Hiding the keyboard closes any search, so it opens on the keys next time
        setInputRedirect(null)
        searchState.target = null
        setBackLeavesSearch(false)
        predictions.onFinishInputView()
    }

    private var ignoreCursorMove: Boolean = false
    private var cursorMoved: Boolean = false
    private var selectionStart: Int = 0
    private var selectionEnd: Int = 0

    // ViewModelStore Methods
    override val viewModelStore = ViewModelStore()

    // SaveStateRegistry Methods
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry =
        savedStateRegistryController.savedStateRegistry

    fun clipboardUsePrivate(): Boolean {
        val settingsRepo = (application as ThumbkeyApplication).appSettingsRepository
        val settings = settingsRepo.appSettings.getValue()
        val clipboardHistoryEnabled = (settings?.clipboardHistoryEnabled ?: DEFAULT_CLIPBOARD_HISTORY_ENABLED).toBool()
        val usePrivateClipboard = (settings?.usePrivateClipboard ?: DEFAULT_USE_PRIVATE_CLIPBOARD).toBool()
        return clipboardHistoryEnabled && usePrivateClipboard
    }

    fun switchImeMode(): ImeSwitchMode {
        val settingsRepo = (application as ThumbkeyApplication).appSettingsRepository
        val settings = settingsRepo.appSettings.getValue()
        return ImeSwitchMode.entries[settings?.switchImeMode ?: DEFAULT_SWITCH_IME_MODE]
    }

    fun clipboardAddPrivateClip(text: String): Unit? = clipboardManager?.addPrivateClip(text)

    fun clipboardWasLastCopyDoneViaSystem(): Boolean = clipboardManager?.wasLastCopyOperationDoneViaSystem() ?: true

    fun clipboardGetLastClip(): String? = clipboardManager?.getLastClip()
}

// Returns `value` without Kotlin's null check, for a platform value that may be null
@Suppress("UNCHECKED_CAST")
private fun <T> unchecked(value: T?): T = value as T

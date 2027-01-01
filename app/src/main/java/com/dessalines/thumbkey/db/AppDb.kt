package com.dessalines.thumbkey.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase.CONFLICT_IGNORE
import android.util.Log
import androidx.annotation.WorkerThread
import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteDatabase
import com.dessalines.thumbkey.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

const val DEFAULT_AUTO_SIZE_KEYS = 1
const val DEFAULT_NON_SQUARE_KEYS = 0
const val DEFAULT_KEY_WIDTH = 64
const val DEFAULT_KEY_HEIGHT = DEFAULT_KEY_WIDTH
const val DEFAULT_ANIMATION_SPEED = 250
const val DEFAULT_ANIMATION_HELPER_SPEED = 250
const val DEFAULT_POSITION = 0
const val DEFAULT_POSITION_PADDING = 0
const val DEFAULT_AUTO_CAPITALIZE = 1
const val DEFAULT_KEYBOARD_LAYOUT = 0
const val DEFAULT_THEME = 0
const val DEFAULT_THEME_COLOR = 0
const val DEFAULT_VIBRATE_ON_TAP = 1
const val DEFAULT_VIBRATE_ON_SLIDE = 1
const val DEFAULT_SOUND_ON_TAP = 0
const val DEFAULT_MIN_SWIPE_LENGTH = 40
const val DEFAULT_PUSHUP_SIZE = 0
const val DEFAULT_HIDE_LETTERS = 0
const val DEFAULT_HIDE_SYMBOLS = 0
const val DEFAULT_KEY_BORDERS = 1
const val DEFAULT_SPACEBAR_MULTITAPS = 1
const val DEFAULT_SWITCH_TO_LETTERS_AFTER_SPACE = 0
const val DEFAULT_SLIDE_SENSITIVITY = 9
const val DEFAULT_SLIDE_ENABLED = 0
const val DEFAULT_SLIDE_CURSOR_MOVEMENT_MODE = 0
const val DEFAULT_SLIDE_SPACEBAR_DEADZONE_ENABLED = 1
const val DEFAULT_SLIDE_BACKSPACE_DEADZONE_ENABLED = 1
const val DEFAULT_BACKDROP_ENABLED = 0
const val DEFAULT_KEY_PADDING = 0
const val DEFAULT_KEY_BORDER_WIDTH = 1
const val DEFAULT_KEY_RADIUS = 0
const val DEFAULT_DRAG_RETURN_ENABLED = 1
const val DEFAULT_CIRCULAR_DRAG_ENABLED = 1
const val DEFAULT_CLOCKWISE_DRAG_ACTION = 0
const val DEFAULT_COUNTERCLOCKWISE_DRAG_ACTION = 1
const val DEFAULT_GHOST_KEYS_ENABLED = 0
const val DEFAULT_RELATED_SYMBOLS_ENABLED = 0
const val DEFAULT_RELATED_SYMBOLS_HOLD_DELAY_MS = 600
const val DEFAULT_SLIDE_HOLD_ENABLED = 0
const val DEFAULT_BACKSPACE_HOLD_REPEAT_ENABLED = 0
const val DEFAULT_KEY_MODIFICATIONS = ""
const val DEFAULT_IGNORE_BOTTOM_PADDING = 0
const val DEFAULT_SHOW_TOAST_ON_LAYOUT_SWITCH = 1
const val DEFAULT_DISABLE_FULLSCREEN_EDITOR = 0
const val DEFAULT_CLIPBOARD_HISTORY_ENABLED = 0
const val DEFAULT_CLIPBOARD_AUTO_CLEANUP_ENABLED = 1
const val DEFAULT_CLIPBOARD_CLEANUP_AFTER_MINUTES = 120
const val DEFAULT_CLIPBOARD_SIZE_LIMIT_ENABLED = 1
const val DEFAULT_CLIPBOARD_MAX_SIZE = 20
const val MIN_CLIPBOARD_MAX_SIZE = 2
const val MAX_CLIPBOARD_MAX_SIZE = 100
const val DEFAULT_USE_PRIVATE_CLIPBOARD = 0
const val DEFAULT_SHOW_ON_SCREEN_KEYBOARD = 0
const val DEFAULT_SWITCH_IME_MODE = 0
const val DEFAULT_KEYBOARD_OPACITY = 100
const val MIN_KEYBOARD_OPACITY = 15
const val MAX_KEYBOARD_OPACITY = 100
const val DEFAULT_FLOATING_HANDLE_POSITION = 0
const val DEFAULT_FLOATING_X_FRACTION = 0.5f
const val DEFAULT_FLOATING_Y_FRACTION = 1.0f
const val DEFAULT_KEY_ANIMATION_TYPE = 0
const val DEFAULT_SWIPE_TRAIL_ENABLED = 0

@Entity
data class AppSettings(
    @PrimaryKey(autoGenerate = true) val id: Int,
    // These columns exist in the database schema because we can't drop them without recreating tables.
    // They still have to be handled nearly identically to active columns, but they are actually defunct.
    @ColumnInfo(
        name = "key_size_defunct",
        defaultValue = DEFAULT_KEY_WIDTH.toString(),
    )
    val keySizeDefunct: Int = DEFAULT_KEY_WIDTH,
    @ColumnInfo(
        name = "key_width_defunct",
    )
    val keyWidthDefunct: Int? = null,
    @ColumnInfo(
        name = "animation_speed",
        defaultValue = DEFAULT_ANIMATION_SPEED.toString(),
    )
    val animationSpeed: Int,
    @ColumnInfo(
        name = "animation_helper_speed",
        defaultValue = DEFAULT_ANIMATION_HELPER_SPEED.toString(),
    )
    val animationHelperSpeed: Int,
    @ColumnInfo(
        name = "position",
        defaultValue = DEFAULT_POSITION.toString(),
    )
    val position: Int,
    @ColumnInfo(
        name = "auto_capitalize",
        defaultValue = DEFAULT_AUTO_CAPITALIZE.toString(),
    )
    val autoCapitalize: Int,
    @ColumnInfo(
        name = "keyboard_layout",
        defaultValue = DEFAULT_KEYBOARD_LAYOUT.toString(),
    )
    val keyboardLayout: Int,
    @ColumnInfo(
        name = "vibrate_on_tap",
        defaultValue = DEFAULT_VIBRATE_ON_TAP.toString(),
    )
    val vibrateOnTap: Int,
    @ColumnInfo(
        name = "slide_enabled",
        defaultValue = DEFAULT_SLIDE_ENABLED.toString(),
    )
    val slideEnabled: Int,
    @ColumnInfo(
        name = "slide_cursor_movement_mode",
        defaultValue = DEFAULT_SLIDE_CURSOR_MOVEMENT_MODE.toString(),
    )
    val slideCursorMovementMode: Int,
    @ColumnInfo(
        name = "slide_spacebar_deadzone_enabled",
        defaultValue = DEFAULT_SLIDE_SPACEBAR_DEADZONE_ENABLED.toString(),
    )
    val slideSpacebarDeadzoneEnabled: Int,
    @ColumnInfo(
        name = "slide_backspace_deadzone_enabled",
        defaultValue = DEFAULT_SLIDE_BACKSPACE_DEADZONE_ENABLED.toString(),
    )
    val slideBackspaceDeadzoneEnabled: Int,
    @ColumnInfo(
        name = "sound_on_tap",
        defaultValue = DEFAULT_SOUND_ON_TAP.toString(),
    )
    val soundOnTap: Int,
    @ColumnInfo(
        name = "theme",
        defaultValue = DEFAULT_THEME.toString(),
    )
    val theme: Int,
    @ColumnInfo(
        name = "theme_color",
        defaultValue = DEFAULT_THEME_COLOR.toString(),
    )
    val themeColor: Int,
    // TODO get rid of this column next time you regenerate the app
    @ColumnInfo(
        name = "viewed_changelog",
        defaultValue = "0",
    )
    val viewedChangelog: Int,
    @ColumnInfo(
        name = "min_swipe_length",
        defaultValue = DEFAULT_MIN_SWIPE_LENGTH.toString(),
    )
    val minSwipeLength: Int,
    @ColumnInfo(
        name = "slide_sensitivity",
        defaultValue = DEFAULT_SLIDE_SENSITIVITY.toString(),
    )
    val slideSensitivity: Int,
    @ColumnInfo(
        name = "pushup_size",
        defaultValue = DEFAULT_PUSHUP_SIZE.toString(),
    )
    val pushupSize: Int,
    @ColumnInfo(
        name = "hide_letters",
        defaultValue = DEFAULT_HIDE_LETTERS.toString(),
    )
    val hideLetters: Int,
    @ColumnInfo(
        name = "keyboard_layouts",
        defaultValue = "$DEFAULT_KEYBOARD_LAYOUT",
    )
    val keyboardLayouts: String,
    // TODO this needs to be gotten rid of in the next DB update
    @ColumnInfo(
        name = "key_borders",
        defaultValue = DEFAULT_KEY_BORDERS.toString(),
    )
    val keyBorders: Int,
    @ColumnInfo(
        name = "spacebar_multitaps",
        defaultValue = DEFAULT_SPACEBAR_MULTITAPS.toString(),
    )
    val spacebarMultiTaps: Int,
    @ColumnInfo(
        name = "hide_symbols",
        defaultValue = DEFAULT_HIDE_SYMBOLS.toString(),
    )
    val hideSymbols: Int,
    @ColumnInfo(
        name = "last_version_code_viewed",
        defaultValue = "0",
    )
    val lastVersionCodeViewed: Int,
    @ColumnInfo(
        name = "backdrop_enabled",
        defaultValue = DEFAULT_BACKDROP_ENABLED.toString(),
    )
    val backdropEnabled: Int,
    @ColumnInfo(
        name = "key_padding",
        defaultValue = DEFAULT_KEY_PADDING.toString(),
    )
    val keyPadding: Int,
    @ColumnInfo(
        name = "key_border_width",
        defaultValue = DEFAULT_KEY_BORDER_WIDTH.toString(),
    )
    val keyBorderWidth: Int,
    @ColumnInfo(
        name = "key_radius",
        defaultValue = DEFAULT_KEY_RADIUS.toString(),
    )
    val keyRadius: Int,
    @ColumnInfo(
        name = "drag_return_enabled",
        defaultValue = DEFAULT_DRAG_RETURN_ENABLED.toString(),
    )
    val dragReturnEnabled: Int,
    @ColumnInfo(
        name = "circular_drag_enabled",
        defaultValue = DEFAULT_CIRCULAR_DRAG_ENABLED.toString(),
    )
    val circularDragEnabled: Int,
    @ColumnInfo(
        name = "clockwise_drag_action",
        defaultValue = DEFAULT_CLOCKWISE_DRAG_ACTION.toString(),
    )
    val clockwiseDragAction: Int,
    @ColumnInfo(
        name = "counterclockwise_drag_action",
        defaultValue = DEFAULT_COUNTERCLOCKWISE_DRAG_ACTION.toString(),
    )
    val counterclockwiseDragAction: Int,
    @ColumnInfo(
        name = "ghost_keys_enabled",
        defaultValue = DEFAULT_GHOST_KEYS_ENABLED.toString(),
    )
    val ghostKeysEnabled: Int,
    @ColumnInfo(
        name = "related_symbols_enabled",
        defaultValue = DEFAULT_RELATED_SYMBOLS_ENABLED.toString(),
    )
    val relatedSymbolsEnabled: Int,
    @ColumnInfo(
        name = "related_symbols_hold_delay_ms",
        defaultValue = DEFAULT_RELATED_SYMBOLS_HOLD_DELAY_MS.toString(),
    )
    val relatedSymbolsHoldDelayMs: Int,
    @ColumnInfo(
        name = "slide_hold_enabled",
        defaultValue = DEFAULT_SLIDE_HOLD_ENABLED.toString(),
    )
    val slideHoldEnabled: Int,
    @ColumnInfo(
        name = "backspace_hold_repeat_enabled",
        defaultValue = DEFAULT_BACKSPACE_HOLD_REPEAT_ENABLED.toString(),
    )
    val backspaceHoldRepeatEnabled: Int,
    @ColumnInfo(
        name = "key_modifications",
        defaultValue = "",
    )
    val keyModifications: String,
    @ColumnInfo(
        name = "auto_size_keys",
        defaultValue = DEFAULT_AUTO_SIZE_KEYS.toString(),
    )
    val autoSizeKeys: Int,
    @ColumnInfo(
        name = "non_square_keys",
        defaultValue = DEFAULT_NON_SQUARE_KEYS.toString(),
    )
    val nonSquareKeys: Int,
    @ColumnInfo(
        name = "key_width_v18",
        defaultValue = DEFAULT_KEY_WIDTH.toString(),
    )
    val keyWidth: Int,
    @ColumnInfo(
        name = "key_height_v18",
        defaultValue = DEFAULT_KEY_HEIGHT.toString(),
    )
    val keyHeight: Int,
    @ColumnInfo(
        name = "ignore_bottom_padding",
        defaultValue = DEFAULT_IGNORE_BOTTOM_PADDING.toString(),
    )
    val ignoreBottomPadding: Int,
    @ColumnInfo(
        name = "show_toast_on_layout_switch",
        defaultValue = DEFAULT_SHOW_TOAST_ON_LAYOUT_SWITCH.toString(),
    )
    val showToastOnLayoutSwitch: Int,
    @ColumnInfo(
        name = "disable_fullscreen_editor",
        defaultValue = DEFAULT_DISABLE_FULLSCREEN_EDITOR.toString(),
    )
    val disableFullscreenEditor: Int,
    @ColumnInfo(
        name = "vibrate_on_slide",
        defaultValue = DEFAULT_VIBRATE_ON_SLIDE.toString(),
    )
    val vibrateOnSlide: Int,
    @ColumnInfo(
        name = "clipboard_history_enabled",
        defaultValue = DEFAULT_CLIPBOARD_HISTORY_ENABLED.toString(),
    )
    val clipboardHistoryEnabled: Int,
    @ColumnInfo(
        name = "clipboard_auto_cleanup_enabled",
        defaultValue = DEFAULT_CLIPBOARD_AUTO_CLEANUP_ENABLED.toString(),
    )
    val clipboardAutoCleanupEnabled: Int,
    @ColumnInfo(
        name = "clipboard_cleanup_after_minutes",
        defaultValue = DEFAULT_CLIPBOARD_CLEANUP_AFTER_MINUTES.toString(),
    )
    val clipboardCleanupAfterMinutes: Int,
    @ColumnInfo(
        name = "clipboard_size_limit_enabled",
        defaultValue = DEFAULT_CLIPBOARD_SIZE_LIMIT_ENABLED.toString(),
    )
    val clipboardSizeLimitEnabled: Int,
    @ColumnInfo(
        name = "clipboard_max_size",
        defaultValue = DEFAULT_CLIPBOARD_MAX_SIZE.toString(),
    )
    val clipboardMaxSize: Int,
    @ColumnInfo(
        name = "position_padding",
        defaultValue = DEFAULT_POSITION_PADDING.toString(),
    )
    val positionPadding: Int,
    @ColumnInfo(
        name = "use_private_clipboard",
        defaultValue = DEFAULT_USE_PRIVATE_CLIPBOARD.toString(),
    )
    val usePrivateClipboard: Int,
    @ColumnInfo(
        name = "show_on_screen_keyboard",
        defaultValue = DEFAULT_SHOW_ON_SCREEN_KEYBOARD.toString(),
    )
    val showOnScreenKeyboard: Int,
    @ColumnInfo(
        name = "switch_to_letters_after_space",
        defaultValue = DEFAULT_SWITCH_TO_LETTERS_AFTER_SPACE.toString(),
    )
    val switchToLettersAfterSpace: Int = DEFAULT_SWITCH_TO_LETTERS_AFTER_SPACE,
    @ColumnInfo(
        name = "switch_ime_mode",
        defaultValue = DEFAULT_SWITCH_IME_MODE.toString(),
    )
    val switchImeMode: Int = DEFAULT_SWITCH_IME_MODE,
    @ColumnInfo(
        name = "keyboard_opacity",
        defaultValue = DEFAULT_KEYBOARD_OPACITY.toString(),
    )
    val keyboardOpacity: Int = DEFAULT_KEYBOARD_OPACITY,
    @ColumnInfo(
        name = "floating_handle_position",
        defaultValue = DEFAULT_FLOATING_HANDLE_POSITION.toString(),
    )
    val floatingHandlePosition: Int = DEFAULT_FLOATING_HANDLE_POSITION,
    @ColumnInfo(
        name = "floating_x_fraction",
        defaultValue = DEFAULT_FLOATING_X_FRACTION.toString(),
    )
    val floatingXFraction: Float = DEFAULT_FLOATING_X_FRACTION,
    @ColumnInfo(
        name = "floating_y_fraction",
        defaultValue = DEFAULT_FLOATING_Y_FRACTION.toString(),
    )
    val floatingYFraction: Float = DEFAULT_FLOATING_Y_FRACTION,
    @ColumnInfo(
        name = "key_animation_type",
        defaultValue = DEFAULT_KEY_ANIMATION_TYPE.toString(),
    )
    val keyAnimationType: Int = DEFAULT_KEY_ANIMATION_TYPE,
    @ColumnInfo(
        name = "swipe_trail_enabled",
        defaultValue = DEFAULT_SWIPE_TRAIL_ENABLED.toString(),
    )
    val swipeTrailEnabled: Int = DEFAULT_SWIPE_TRAIL_ENABLED,
)

data class LayoutsUpdate(
    val id: Int,
    @ColumnInfo(
        name = "keyboard_layout",
    )
    val keyboardLayout: Int,
    @ColumnInfo(
        name = "keyboard_layouts",
    )
    val keyboardLayouts: String,
)

data class LookAndFeelUpdate(
    val id: Int,
    @ColumnInfo(
        name = "animation_speed",
    )
    val animationSpeed: Int,
    @ColumnInfo(
        name = "animation_helper_speed",
    )
    val animationHelperSpeed: Int,
    @ColumnInfo(
        name = "position",
    )
    val position: Int,
    @ColumnInfo(
        name = "vibrate_on_tap",
    )
    val vibrateOnTap: Int,
    @ColumnInfo(
        name = "sound_on_tap",
    )
    val soundOnTap: Int,
    @ColumnInfo(
        name = "theme",
    )
    val theme: Int,
    @ColumnInfo(
        name = "theme_color",
    )
    val themeColor: Int,
    @ColumnInfo(
        name = "pushup_size",
    )
    val pushupSize: Int,
    @ColumnInfo(
        name = "hide_letters",
    )
    val hideLetters: Int,
    @ColumnInfo(
        name = "hide_symbols",
    )
    val hideSymbols: Int,
    @ColumnInfo(
        name = "backdrop_enabled",
    )
    val backdropEnabled: Int,
    @ColumnInfo(
        name = "key_padding",
    )
    val keyPadding: Int,
    @ColumnInfo(
        name = "key_border_width",
    )
    val keyBorderWidth: Int,
    @ColumnInfo(
        name = "key_radius",
    )
    val keyRadius: Int,
    @ColumnInfo(
        name = "auto_size_keys",
    )
    val autoSizeKeys: Int,
    @ColumnInfo(
        name = "non_square_keys",
    )
    val nonSquareKeys: Int,
    @ColumnInfo(
        name = "key_width_v18",
    )
    val keyWidth: Int,
    @ColumnInfo(
        name = "key_height_v18",
    )
    val keyHeight: Int,
    @ColumnInfo(
        name = "ignore_bottom_padding",
    )
    val ignoreBottomPadding: Int,
    @ColumnInfo(
        name = "show_toast_on_layout_switch",
    )
    val showToastOnLayoutSwitch: Int,
    @ColumnInfo(
        name = "disable_fullscreen_editor",
    )
    val disableFullscreenEditor: Int,
    @ColumnInfo(
        name = "vibrate_on_slide",
    )
    val vibrateOnSlide: Int,
    @ColumnInfo(
        name = "position_padding",
    )
    val positionPadding: Int,
    @ColumnInfo(
        name = "keyboard_opacity",
    )
    val keyboardOpacity: Int,
    @ColumnInfo(
        name = "floating_handle_position",
    )
    val floatingHandlePosition: Int,
    @ColumnInfo(
        name = "key_animation_type",
    )
    val keyAnimationType: Int,
    @ColumnInfo(
        name = "swipe_trail_enabled",
    )
    val swipeTrailEnabled: Int,
)

data class FloatingPositionUpdate(
    val id: Int,
    @ColumnInfo(
        name = "floating_x_fraction",
    )
    val floatingXFraction: Float,
    @ColumnInfo(
        name = "floating_y_fraction",
    )
    val floatingYFraction: Float,
)

data class BehaviorUpdate(
    val id: Int,
    @ColumnInfo(name = "min_swipe_length")
    val minSwipeLength: Int,
    @ColumnInfo(name = "slide_sensitivity")
    val slideSensitivity: Int,
    @ColumnInfo(name = "slide_enabled")
    val slideEnabled: Int,
    @ColumnInfo(name = "slide_cursor_movement_mode")
    val slideCursorMovementMode: Int,
    @ColumnInfo(name = "slide_spacebar_deadzone_enabled")
    val slideSpacebarDeadzoneEnabled: Int,
    @ColumnInfo(name = "slide_backspace_deadzone_enabled")
    val slideBackspaceDeadzoneEnabled: Int,
    @ColumnInfo(name = "auto_capitalize")
    val autoCapitalize: Int,
    @ColumnInfo(name = "spacebar_multitaps")
    val spacebarMultiTaps: Int,
    @ColumnInfo(name = "switch_to_letters_after_space")
    val switchToLettersAfterSpace: Int = DEFAULT_SWITCH_TO_LETTERS_AFTER_SPACE,
    @ColumnInfo(name = "drag_return_enabled")
    val dragReturnEnabled: Int,
    @ColumnInfo(name = "circular_drag_enabled")
    val circularDragEnabled: Int,
    @ColumnInfo(name = "clockwise_drag_action")
    val clockwiseDragAction: Int,
    @ColumnInfo(name = "counterclockwise_drag_action")
    val counterclockwiseDragAction: Int,
    @ColumnInfo(name = "ghost_keys_enabled")
    val ghostKeysEnabled: Int,
    @ColumnInfo(name = "related_symbols_enabled")
    val relatedSymbolsEnabled: Int,
    @ColumnInfo(name = "related_symbols_hold_delay_ms")
    val relatedSymbolsHoldDelayMs: Int,
    @ColumnInfo(name = "slide_hold_enabled")
    val slideHoldEnabled: Int,
    @ColumnInfo(name = "backspace_hold_repeat_enabled")
    val backspaceHoldRepeatEnabled: Int,
    @ColumnInfo(name = "switch_ime_mode")
    val switchImeMode: Int = DEFAULT_SWITCH_IME_MODE,
)

data class KeyModificationsUpdate(
    val id: Int,
    @ColumnInfo(
        name = "key_modifications",
    )
    val keyModifications: String,
)

data class ClipboardSettingsUpdate(
    val id: Int,
    @ColumnInfo(name = "clipboard_history_enabled")
    val clipboardHistoryEnabled: Int,
    @ColumnInfo(name = "clipboard_auto_cleanup_enabled")
    val clipboardAutoCleanupEnabled: Int,
    @ColumnInfo(name = "clipboard_cleanup_after_minutes")
    val clipboardCleanupAfterMinutes: Int,
    @ColumnInfo(name = "clipboard_size_limit_enabled")
    val clipboardSizeLimitEnabled: Int,
    @ColumnInfo(name = "clipboard_max_size")
    val clipboardMaxSize: Int,
    @ColumnInfo(
        name = "use_private_clipboard",
    )
    val usePrivateClipboard: Int,
)

data class OtherSettingsUpdate(
    val id: Int,
    @ColumnInfo(name = "show_on_screen_keyboard")
    val showOnScreenKeyboard: Int,
)

@Dao
interface AppSettingsDao {
    @Query("SELECT * FROM AppSettings limit 1")
    fun getSettings(): LiveData<AppSettings>

    @Query("SELECT * FROM AppSettings limit 1")
    fun getSettingsSync(): AppSettings?

    @Update
    suspend fun updateAppSettings(appSettings: AppSettings)

    @Update(entity = AppSettings::class)
    fun updateLayouts(layouts: LayoutsUpdate)

    @Update(entity = AppSettings::class)
    fun updateLookAndFeel(lookAndFeel: LookAndFeelUpdate)

    @Update(entity = AppSettings::class)
    suspend fun updateFloatingPosition(floatingPosition: FloatingPositionUpdate)

    @Update(entity = AppSettings::class)
    fun updateBehavior(behavior: BehaviorUpdate)

    @Update(entity = AppSettings::class)
    fun updateKeyModifications(behavior: KeyModificationsUpdate)

    @Update(entity = AppSettings::class)
    fun updateClipboardSettings(clipboardSettings: ClipboardSettingsUpdate)

    @Update(entity = AppSettings::class)
    fun updateOtherSettings(otherSettings: OtherSettingsUpdate)

    @Query("UPDATE AppSettings SET last_version_code_viewed = :versionCode")
    suspend fun updateLastVersionCode(versionCode: Int)
}

// Declares the DAO as a private property in the constructor. Pass in the DAO
// instead of the whole database, because you only need access to the DAO
class AppSettingsRepository(
    private val appSettingsDao: AppSettingsDao,
) {
    private val _changelog = MutableStateFlow("")
    val changelog = _changelog.asStateFlow()

    // Room executes all queries on a separate thread.
    // Observed Flow will notify the observer when the data has changed.
    val appSettings = appSettingsDao.getSettings()

    @WorkerThread
    suspend fun update(appSettings: AppSettings) {
        appSettingsDao.updateAppSettings(appSettings)
    }

    @WorkerThread
    fun updateLayouts(layouts: LayoutsUpdate) {
        appSettingsDao.updateLayouts(layouts)
    }

    @WorkerThread
    fun updateLookAndFeel(lookAndFeel: LookAndFeelUpdate) {
        appSettingsDao.updateLookAndFeel(lookAndFeel)
    }

    @WorkerThread
    suspend fun updateFloatingPosition(floatingPosition: FloatingPositionUpdate) {
        appSettingsDao.updateFloatingPosition(floatingPosition)
    }

    @WorkerThread
    fun updateBehavior(behavior: BehaviorUpdate) {
        appSettingsDao.updateBehavior(behavior)
    }

    @WorkerThread
    fun updateKeyModifications(behavior: KeyModificationsUpdate) {
        appSettingsDao.updateKeyModifications(behavior)
    }

    @WorkerThread
    fun updateClipboardSettings(clipboardSettings: ClipboardSettingsUpdate) {
        appSettingsDao.updateClipboardSettings(clipboardSettings)
    }

    @WorkerThread
    fun updateOtherSettings(otherSettings: OtherSettingsUpdate) {
        appSettingsDao.updateOtherSettings(otherSettings)
    }

    @WorkerThread
    suspend fun updateLastVersionCodeViewed(versionCode: Int) {
        appSettingsDao.updateLastVersionCode(versionCode)
    }

    @WorkerThread
    suspend fun updateChangelog(ctx: Context) {
        withContext(Dispatchers.IO) {
            try {
                val releasesStr =
                    ctx.assets
                        .open("RELEASES.md")
                        .bufferedReader()
                        .use { it.readText() }
                _changelog.value = releasesStr
            } catch (e: Exception) {
                Log.e("thumb-key", "Failed to load changelog: $e")
            }
        }
    }
}

@Database(
    version = 33,
    entities = [AppSettings::class],
    exportSchema = true,
)
abstract class AppDB : RoomDatabase() {
    abstract fun appSettingsDao(): AppSettingsDao

    companion object {
        @Volatile
        private var instance: AppDB? = null

        fun getDatabase(context: Context): AppDB {
            // if the INSTANCE is not null, then return it,
            // if it is, then create the database
            return instance ?: synchronized(this) {
                val i =
                    Room
                        .databaseBuilder(
                            context.applicationContext,
                            AppDB::class.java,
                            "thumbkey",
                        ).allowMainThreadQueries()
                        .addMigrations(
                            MIGRATION_1_2,
                            MIGRATION_2_3,
                            MIGRATION_3_4,
                            MIGRATION_4_5,
                            MIGRATION_5_6,
                            MIGRATION_6_7,
                            MIGRATION_7_8,
                            MIGRATION_8_9,
                            MIGRATION_9_10,
                            MIGRATION_10_11,
                            MIGRATION_11_12,
                            MIGRATION_12_13,
                            MIGRATION_13_14,
                            MIGRATION_14_15,
                            MIGRATION_15_16,
                            MIGRATION_16_17,
                            MIGRATION_17_18,
                            MIGRATION_18_19,
                            MIGRATION_19_20,
                            MIGRATION_20_21,
                            MIGRATION_21_22,
                            MIGRATION_22_23,
                            MIGRATION_23_24,
                            MIGRATION_24_25,
                            MIGRATION_25_26,
                            MIGRATION_26_27,
                            MIGRATION_27_28,
                            MIGRATION_28_29,
                            MIGRATION_29_30,
                            MIGRATION_30_31,
                            MIGRATION_31_32,
                            MIGRATION_32_33,
                        )
                        // Necessary because it can't insert data on creation
                        .addCallback(
                            object : Callback() {
                                override fun onOpen(db: SupportSQLiteDatabase) {
                                    super.onCreate(db)
                                    Executors.newSingleThreadExecutor().execute {
                                        db.insert(
                                            "AppSettings",
                                            // Ensures it won't overwrite the existing data
                                            CONFLICT_IGNORE,
                                            ContentValues(2).apply {
                                                put("id", 1)
                                                put(
                                                    "show_on_screen_keyboard",
                                                    if (BuildConfig.DEBUG) 1 else DEFAULT_SHOW_ON_SCREEN_KEYBOARD,
                                                )
                                            },
                                        )
                                    }
                                }
                            },
                        ).build()
                instance = i
                // return instance
                i
            }
        }
    }
}

class AppSettingsViewModel(
    private val repository: AppSettingsRepository,
) : ViewModel() {
    val appSettings = repository.appSettings
    val changelog = repository.changelog

    fun update(appSettings: AppSettings) =
        viewModelScope.launch {
            repository.update(appSettings)
        }

    fun updateLayouts(layouts: LayoutsUpdate) =
        viewModelScope.launch {
            repository.updateLayouts(layouts)
        }

    fun updateLookAndFeel(lookAndFeel: LookAndFeelUpdate) =
        viewModelScope.launch {
            repository.updateLookAndFeel(lookAndFeel)
        }

    fun updateBehavior(behavior: BehaviorUpdate) =
        viewModelScope.launch {
            repository.updateBehavior(behavior)
        }

    fun updateKeyModifications(behavior: KeyModificationsUpdate) =
        viewModelScope.launch {
            repository.updateKeyModifications(behavior)
        }

    fun updateClipboardSettings(clipboardSettings: ClipboardSettingsUpdate) =
        viewModelScope.launch {
            repository.updateClipboardSettings(clipboardSettings)
        }

    fun updateOtherSettings(otherSettings: OtherSettingsUpdate) =
        viewModelScope.launch {
            repository.updateOtherSettings(otherSettings)
        }

    fun updateLastVersionCodeViewed(versionCode: Int) =
        viewModelScope.launch {
            repository.updateLastVersionCodeViewed(versionCode)
        }

    fun updateChangelog(ctx: Context) =
        viewModelScope.launch {
            repository.updateChangelog(ctx)
        }
}

class AppSettingsViewModelFactory(
    private val repository: AppSettingsRepository,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AppSettingsViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AppSettingsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}

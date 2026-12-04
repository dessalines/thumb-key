package com.dessalines.thumbkey.ui.components.keyboard

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.dessalines.thumbkey.R
import com.dessalines.thumbkey.db.ClipboardItem

val spacing = 16.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClipboardHistoryScreen(
    clipboardItems: List<ClipboardItem>,
    isEnabled: Boolean,
    onItemClick: (ClipboardItem) -> Unit,
    onItemPaste: (ClipboardItem) -> Unit,
    onItemDelete: (ClipboardItem) -> Unit,
    onItemTogglePin: (ClipboardItem) -> Unit,
    onBack: () -> Unit,
    onClearAll: () -> Unit,
    onGoToClipboardSettings: () -> Unit,
    onSearch: () -> Unit,
    // The search's query, kept after Enter in the search, which filters the clips
    query: String,
    keyHeight: Float,
    keyPadding: Int,
    cornerRadius: Float,
    vibrateOnTap: Boolean,
    modifier: Modifier = Modifier,
) {
    val headerHeight = (keyHeight * 0.6f).dp
    val backdropColor = MaterialTheme.colorScheme.surfaceContainerLow

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(backdropColor),
    ) {
        // Header row
        ClipboardHeader(
            onBack = onBack,
            onClearAll = onClearAll,
            showClearAll = isEnabled,
            height = headerHeight,
            keyPadding = keyPadding,
            cornerRadius = cornerRadius,
        )

        // Show disabled state
        if (!isEnabled) {
            ClipboardDisabledView(
                onGoToClipboardSettings = onGoToClipboardSettings,
                cornerRadius = cornerRadius,
            )
        } else if (clipboardItems.isEmpty()) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(spacing),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.clipboard_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            // Typed with the keyboard's own keys: see [ClipboardSearch] in KeyboardSearch.kt
            SearchEntryField(
                hint = stringResource(R.string.clipboard_search_hint),
                onClick = onSearch,
                text = query,
            )

            val shownItems = remember(clipboardItems, query) { searchClipboardItems(clipboardItems, query) }
            val pinnedItems = shownItems.filter { it.isPinned }
            val unpinnedItems = shownItems.filter { !it.isPinned }
            if (shownItems.isEmpty()) NoMatches(stringResource(R.string.clipboard_search_no_matches))

            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = keyPadding.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // Pinned section
                if (pinnedItems.isNotEmpty()) {
                    items(pinnedItems, key = { it.id }) { item ->
                        ClipboardItemRow(
                            item = item,
                            onClick = { onItemClick(item) },
                            onPaste = { onItemPaste(item) },
                            onDelete = { onItemDelete(item) },
                            onTogglePin = { onItemTogglePin(item) },
                            cornerRadius = cornerRadius,
                            vibrateOnTap = vibrateOnTap,
                        )
                    }
                }

                // Unpinned section
                if (unpinnedItems.isNotEmpty()) {
                    items(unpinnedItems, key = { it.id }) { item ->
                        ClipboardItemRow(
                            item = item,
                            onClick = { onItemClick(item) },
                            onPaste = { onItemPaste(item) },
                            onDelete = { onItemDelete(item) },
                            onTogglePin = { onItemTogglePin(item) },
                            cornerRadius = cornerRadius,
                            vibrateOnTap = vibrateOnTap,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClipboardDisabledView(
    onGoToClipboardSettings: () -> Unit,
    cornerRadius: Float,
) {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(spacing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) {
            Text(
                text = stringResource(R.string.clipboard_disabled),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onGoToClipboardSettings,
                shape = RoundedCornerShape(cornerRadius.dp),
            ) {
                Text(stringResource(R.string.clipboard_go_to_settings))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClipboardHeader(
    onBack: () -> Unit,
    onClearAll: () -> Unit,
    showClearAll: Boolean,
    height: Dp,
    keyPadding: Int,
    cornerRadius: Float,
) {
    val backTooltipState = rememberTooltipState()
    val clearTooltipState = rememberTooltipState()
    val backRightTooltipState = rememberTooltipState()

    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(height)
                .padding(keyPadding.dp)
                .clip(RoundedCornerShape(cornerRadius.dp)),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Back button with tooltip (left side)
            TooltipBox(
                positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                tooltip = {
                    PlainTooltip {
                        Text(stringResource(R.string.clipboard_back))
                    }
                },
                state = backTooltipState,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.clipboard_back),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Text(
                text = stringResource(R.string.clipboard_history),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // Right side buttons
            Row {
                // Clear all button with tooltip (only show when enabled)
                if (showClearAll) {
                    TooltipBox(
                        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                        tooltip = {
                            PlainTooltip {
                                Text(stringResource(R.string.clipboard_clear_all))
                            }
                        },
                        state = clearTooltipState,
                    ) {
                        IconButton(onClick = onClearAll) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteSweep,
                                contentDescription = stringResource(R.string.clipboard_clear_all),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                // Back button (right side for right-handed users)
                TooltipBox(
                    positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                    tooltip = {
                        PlainTooltip {
                            Text(stringResource(R.string.clipboard_back))
                        }
                    },
                    state = backRightTooltipState,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.clipboard_back),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

private fun formatTimestamp(timestamp: Long): String =
    android.text.format.DateUtils
        .getRelativeTimeSpanString(
            timestamp,
            System.currentTimeMillis(),
            android.text.format.DateUtils.SECOND_IN_MILLIS,
            android.text.format.DateUtils.FORMAT_ABBREV_RELATIVE,
        ).toString()

@Composable
internal fun ClipboardItemRow(
    item: ClipboardItem,
    onClick: () -> Unit,
    onPaste: () -> Unit,
    onDelete: () -> Unit,
    onTogglePin: () -> Unit,
    cornerRadius: Float,
    vibrateOnTap: Boolean,
) {
    var showContextMenu by remember { mutableStateOf(false) }
    // Track the press location for context menu positioning
    var pressOffset by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val view = LocalView.current

    Box {
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(cornerRadius.dp))
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { onClick() },
                            onLongPress = { offset ->
                                pressOffset = offset
                                showContextMenu = true
                                if (vibrateOnTap) {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                }
                            },
                        )
                    },
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (item.isPinned) {
                    Icon(
                        imageVector = Icons.Outlined.PushPin,
                        contentDescription = null,
                        modifier = Modifier.size(spacing),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }

                Text(
                    text = item.text.replace("\n", " ").replace("\r", ""),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                    modifier = Modifier.weight(1f),
                )

                Column(
                    horizontalAlignment = Alignment.End,
                ) {
                    Text(
                        text = formatTimestamp(item.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Text(
                        text = stringResource(R.string.clipboard_characters, item.text.length),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Context menu positioned at the long-press location
        val menuOffset =
            with(density) {
                DpOffset(pressOffset.x.toDp(), pressOffset.y.toDp())
            }
        DropdownMenu(
            expanded = showContextMenu,
            onDismissRequest = { showContextMenu = false },
            offset = menuOffset,
            properties = PopupProperties(focusable = false),
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.clipboard_paste)) },
                onClick = {
                    showContextMenu = false
                    onPaste()
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.ContentPaste,
                        contentDescription = null,
                    )
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.clipboard_delete)) },
                onClick = {
                    showContextMenu = false
                    onDelete()
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = null,
                    )
                },
            )
            DropdownMenuItem(
                text = {
                    Text(
                        if (item.isPinned) {
                            stringResource(R.string.clipboard_unpin)
                        } else {
                            stringResource(R.string.clipboard_pin)
                        },
                    )
                },
                onClick = {
                    showContextMenu = false
                    onTogglePin()
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.PushPin,
                        contentDescription = null,
                    )
                },
            )
        }
    }
}

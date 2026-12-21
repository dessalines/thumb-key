package com.dessalines.thumbkey.ui.components.keyboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

@Composable
fun RelatedSymbolsPopup(
    symbols: List<String>,
    keyRadius: Float,
    keyBorderWidth: Float,
    onDismiss: () -> Unit,
    onSelectSymbol: (String) -> Unit,
) {
    var height by remember { mutableIntStateOf(0) }
    Popup(
        alignment = Alignment.TopCenter,
        offset = IntOffset(0, -height),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false, dismissOnClickOutside = true),
    ) {
        Surface(
            modifier = Modifier.onSizeChanged { height = it.height },
            shape = RoundedCornerShape(keyRadius.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = if (keyBorderWidth > 0f) BorderStroke(keyBorderWidth.dp, MaterialTheme.colorScheme.outline) else null,
        ) {
            FlowRow(modifier = Modifier.padding(4.dp), maxItemsInEachRow = 6) {
                for (symbol in symbols) {
                    Box(
                        modifier =
                            Modifier
                                .size(44.dp)
                                .clickable {
                                    onSelectSymbol(symbol)
                                    onDismiss()
                                },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(symbol, style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }
    }
}

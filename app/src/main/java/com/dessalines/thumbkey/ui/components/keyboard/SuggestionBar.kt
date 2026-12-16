package com.dessalines.thumbkey.ui.components.keyboard

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dessalines.thumbkey.prediction.Suggestion
import com.dessalines.thumbkey.prediction.SuggestionKind

/**
 * The row of word suggestions above the keys, like Gboard's: the best in the middle, the next
 * on the left and the third on the right. The one that a space would put in is bold. Tapping a
 * suggestion types it; holding a learned word forgets it.
 */
@Composable
fun SuggestionBar(
    suggestions: List<Suggestion>,
    width: Dp,
    height: Dp,
    onPick: (Suggestion) -> Unit,
    onForget: (Suggestion) -> Unit,
    canForget: (Suggestion) -> Boolean,
) {
    // The best goes in the middle
    val slots = listOf(suggestions.getOrNull(1), suggestions.getOrNull(0), suggestions.getOrNull(2))
    Row(
        modifier = Modifier.width(width).height(height),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        slots.forEachIndexed { i, s ->
            if (i > 0) {
                VerticalDivider(
                    modifier = Modifier.fillMaxHeight(0.5f),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(
                            if (s != null) {
                                Modifier
                                    .semantics { role = Role.Button }
                                    .pointerInput(s) {
                                        detectTapGestures(
                                            onTap = { onPick(s) },
                                            onLongPress = { if (canForget(s)) onForget(s) },
                                        )
                                    }
                            } else {
                                Modifier
                            },
                        ),
            ) {
                if (s != null) {
                    Text(
                        text = if (s.kind == SuggestionKind.TYPED) "“${s.text}”" else s.text,
                        fontSize = 16.sp,
                        fontWeight = if (s.autoCorrect) FontWeight.Bold else FontWeight.Normal,
                        color =
                            if (s.autoCorrect) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }
}

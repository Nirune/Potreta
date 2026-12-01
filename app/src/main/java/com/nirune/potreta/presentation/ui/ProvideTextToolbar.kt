package com.nirune.potreta.presentation.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import com.nirune.potreta.R
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

/**
 * Replaces the platform floating text toolbar inside a window that swallows touches
 * outside its own bounds (a ModalBottomSheet), where the system toolbar never appears.
 * The menu is a non-focusable Popup, so it never steals focus from the text field.
 */
@Composable
fun ProvideTextToolbar(content: @Composable () -> Unit) {
    val toolbar = remember { PopupTextToolbar() }
    CompositionLocalProvider(LocalTextToolbar provides toolbar) {
        content()
        toolbar.menu?.let { menu ->
            TextToolbarPopup(menu = menu, onDismiss = toolbar::hide)
        }
    }
}

private class PopupTextToolbar : TextToolbar {

    var menu by mutableStateOf<TextToolbarMenu?>(null)
        private set

    override val status: TextToolbarStatus
        get() = if (menu == null) TextToolbarStatus.Hidden else TextToolbarStatus.Shown

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?
    ) {
        menu = TextToolbarMenu(rect, onCopyRequested, onPasteRequested, onCutRequested, onSelectAllRequested)
    }

    override fun hide() {
        menu = null
    }
}

private data class TextToolbarMenu(
    val rect: Rect,
    val onCopyRequested: (() -> Unit)?,
    val onPasteRequested: (() -> Unit)?,
    val onCutRequested: (() -> Unit)?,
    val onSelectAllRequested: (() -> Unit)?
)

/**
 * Places the menu just above the selection, clamped inside the window, and drops it
 * below the selection when there is no room above. Coordinates are window-relative,
 * which matches the rect Compose reports for the selection.
 */
private class TextToolbarPositionProvider(
    private val anchor: Rect,
    private val marginPx: Int,
    private val gapPx: Int
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val width = popupContentSize.width
        val height = popupContentSize.height
        val maxX = (windowSize.width - width - marginPx).coerceAtLeast(marginPx)
        val x = anchor.left.toInt().coerceIn(marginPx, maxX)
        val above = anchor.top.toInt() - height - gapPx
        val y = if (above >= marginPx) above else anchor.bottom.toInt() + gapPx
        return IntOffset(x, y)
    }
}

@Composable
private fun TextToolbarPopup(menu: TextToolbarMenu, onDismiss: () -> Unit) {
    val density = LocalDensity.current
    val marginPx = with(density) { 8.dp.roundToPx() }
    val gapPx = with(density) { 8.dp.roundToPx() }
    val provider = remember(menu.rect, marginPx, gapPx) {
        TextToolbarPositionProvider(menu.rect, marginPx, gapPx)
    }
    val actions = listOfNotNull(
        menu.onCutRequested?.let { stringResource(R.string.toolbar_cut) to it },
        menu.onCopyRequested?.let { stringResource(R.string.toolbar_copy) to it },
        menu.onPasteRequested?.let { stringResource(R.string.toolbar_paste) to it },
        menu.onSelectAllRequested?.let { stringResource(R.string.toolbar_select_all) to it }
    )
    if (actions.isEmpty()) return
    Popup(
        popupPositionProvider = provider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceVariant,
            shadowElevation = 6.dp,
            tonalElevation = 3.dp
        ) {
            Row(modifier = Modifier.padding(horizontal = 4.dp)) {
                actions.forEach { (label, action) ->
                    TextButton(onClick = {
                        action()
                        onDismiss()
                    }) {
                        Text(text = label, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

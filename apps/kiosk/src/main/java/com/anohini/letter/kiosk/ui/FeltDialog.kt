package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.anohini.letter.designsystem.FeltDialogAction
import com.anohini.letter.designsystem.FeltInk

/**
 * A dialog cut from the room's stitched ivory felt (the shared
 * [com.anohini.letter.designsystem.FeltDialog] in the room's type and pills): a title,
 * [content], and the [actions] as felt pills at the end (they wrap at large font scales;
 * none: no action row, [content] places its own, as "Add a person" does). [wide] uses
 * the screen's width rather than the platform's narrower dialog on a phone.
 * Tapping outside or Back calls [onDismiss].
 */
@Composable
internal fun FeltDialog(
    title: String,
    onDismiss: () -> Unit,
    actions: List<FeltDialogAction>,
    wide: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    com.anohini.letter.designsystem.FeltDialog(
        title = title,
        onDismiss = onDismiss,
        actions = actions,
        titleStyle = RoomType.title,
        pillSize = REGULAR_PILL,
        wide = wide,
        content = content
    )
}

/** Body text in a felt dialog. */
@Composable
internal fun FeltBodyText(text: String) {
    Text(text = text, style = RoomType.body, color = FeltInk)
}

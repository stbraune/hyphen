package com.denser.hyphen.ui.checkbox

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.state.HyphenTextState

/**
 * The checkbox of a checklist line, drawn as an overlay over the placeholder characters that
 * replaced its Markdown prefix.
 *
 * **Geometry contract with the host** ([com.denser.hyphen.ui.internal.CheckboxOverlayGeometry]):
 * this composable reports one layout box, and everything visible in it — the Material checkbox and
 * the tap area — is CENTRED in that box (`contentAlignment = Alignment.Center`). The host places
 * the box so that its centre lands on the midpoint between the marker glyph and the label, which is
 * what makes the two gaps equal without anybody guessing a dp value: the rule only needs ONE number
 * from here (the centre) and works for any visible square width.
 *
 * It used to be `Alignment.TopStart` (the default), i.e. the invisible 24 dp tap area hung in the
 * top-left corner of the Material target while the square was drawn in its middle — the tappable
 * part covered only the left half of what the owner sees. Centring keeps the SAME 24 dp (the touch
 * target does not shrink) and puts it on the box.
 *
 * `Modifier.scale` is a drawing transform, not a layout one: it shrinks the square around its own
 * centre and leaves the reported size — and therefore the host's arithmetic — untouched.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InlineCheckbox(
    style: MarkupStyle,
    startIndex: Int,
    state: HyphenTextState,
    textStyle: TextStyle,
) {
    val fontSize = textStyle.fontSize.takeIf { it.isSp } ?: 16.sp
    val ratio = fontSize.value / 16f

    CompositionLocalProvider(
        LocalRippleConfiguration provides null
    ) {
        Box(modifier = Modifier.scale(0.85f * ratio), contentAlignment = Alignment.Center) {
            Checkbox(
                checked = style is MarkupStyle.CheckboxChecked,
                onCheckedChange = null,
                enabled = true
            )

            Box(
                modifier = Modifier
                    .size(24.dp)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { state.toggleCheckbox(startIndex) }
                    )
            )
        }
    }
}
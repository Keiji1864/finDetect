package com.ghostteam.findetect.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.domain.model.EMAIL_CODE_LENGTH

/** Renders one editable field as six cells so the full code can be pasted or edited together. */
@Composable
internal fun FinEmailCodeInput(
    code: String,
    label: String,
    onCodeChange: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isError: Boolean = false,
    cellAspectRatio: Float = 0.8f,
) {
    val colors = FinTheme.colors
    val minCellHeight = with(LocalDensity.current) { FinTheme.typography.heading.lineHeight.toDp() }
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        value = code,
        onValueChange = { value -> onCodeChange(value.filter { it in '0'..'9' }.take(EMAIL_CODE_LENGTH)) },
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier.fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = label },
        decorationBox = { innerTextField ->
            Box {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(FinSpacing.s),
                    modifier = Modifier.clearAndSetSemantics {},
                ) {
                    repeat(EMAIL_CODE_LENGTH) { index ->
                        val active = enabled && focused && index == code.length.coerceAtMost(EMAIL_CODE_LENGTH - 1)
                        val borderColor = when {
                            isError -> colors.red
                            active -> colors.yellow
                            else -> colors.line
                        }
                        val borderWidth = if (active || isError) 2.dp else FinDimens.borderWidth
                        val shape = FinTheme.shapes.r12
                        Box(
                            modifier = Modifier.weight(1f).heightIn(min = minCellHeight).aspectRatio(cellAspectRatio).clip(shape)
                                .background(colors.white).border(borderWidth, borderColor, shape),
                            contentAlignment = Alignment.Center,
                        ) {
                            val digit = code.getOrNull(index)
                            if (digit != null) {
                                Text(digit.toString(), style = FinTheme.typography.heading, color = colors.navy)
                            } else {
                                Box(Modifier.size(6.dp).clip(CircleShape).background(colors.navy))
                            }
                        }
                    }
                }
                Box(Modifier.matchParentSize().alpha(0f), contentAlignment = Alignment.CenterStart) {
                    innerTextField()
                }
            }
        },
    )
}

@Preview(showBackground = true, widthDp = 360)
@Preview(showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FinEmailCodeInputPreview() {
    FinDetectTheme {
        FinEmailCodeInput("0482", stringResource(R.string.registration_code), {}, {})
    }
}

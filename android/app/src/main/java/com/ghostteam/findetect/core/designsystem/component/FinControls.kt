package com.ghostteam.findetect.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinTheme

/** Тумблер 52 x 32 (DESIGN.md 5.7). Без обработчика служит индикатором состояния. */
@Composable
fun FinSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val c = FinTheme.colors
    val track by animateColorAsState(if (checked) c.yellow else c.line, label = "switchTrack")
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) FinDimens.toggleWidth - FinDimens.toggleThumb - 4.dp else 4.dp,
        label = "switchThumb",
    )
    val toggleModifier = if (onCheckedChange != null) {
        Modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onValueChange = onCheckedChange,
        )
    } else Modifier
    Box(
        modifier = modifier
            .size(FinDimens.toggleWidth, FinDimens.toggleHeight)
            .clip(FinTheme.shapes.round)
            .background(track)
            .then(toggleModifier),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(FinDimens.toggleThumb)
                .shadow(2.dp, FinTheme.shapes.round)
                .background(c.white, FinTheme.shapes.round),
        )
    }
}

/** Радио 24 dp (DESIGN.md 5.8). ВКЛ: кольцо navy + точка 12 dp. ВЫКЛ: кольцо slate. */
@Composable
fun FinRadio(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val c = FinTheme.colors
    val ring = if (selected) c.navy else c.slate
    val base = modifier
        .size(FinDimens.radioSize)
        .border(2.dp, ring, FinTheme.shapes.round)
    Box(
        modifier = if (onClick != null) {
            base.selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
        } else base,
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(Modifier.size(12.dp).background(c.navy, FinTheme.shapes.round))
        }
    }
}

/**
 * Переключатель между равными сегментами (DESIGN.md 5.15).
 * [slideIndicator] перемещает общий фон к выбранному сегменту.
 * [compact] уменьшает высоту переключателя для пресетов периода.
 */
@Composable
fun <T> FinSegmentedSwitch(
    options: List<Pair<T, String>>,
    selected: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    slideIndicator: Boolean = false,
    compact: Boolean = false,
) {
    val c = FinTheme.colors
    val segmentGap = 4.dp
    val selectedIndex = options.indexOfFirst { it.first == selected }
    val indicator = if (slideIndicator && selectedIndex >= 0) {
        val position by animateFloatAsState(
            targetValue = selectedIndex.toFloat(),
            animationSpec = tween(durationMillis = 250),
            label = "segmentIndicatorPosition",
        )
        val shape = FinTheme.shapes.segment
        Modifier.drawWithCache {
            val gap = segmentGap.roundToPx()
            val segmentWidth = ((size.width - gap * (options.size - 1)) / options.size)
                .coerceAtLeast(0f)
            val outline = shape.createOutline(Size(segmentWidth, size.height), layoutDirection, this)
            onDrawBehind {
                val distanceFromStart = position * (segmentWidth + gap)
                val left = if (layoutDirection == LayoutDirection.Ltr) {
                    distanceFromStart
                } else {
                    size.width - segmentWidth - distanceFromStart
                }
                translate(left = left) { drawOutline(outline, c.yellow) }
            }
        }
    } else Modifier
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(FinTheme.shapes.r12)
            .background(if (compact) c.line.copy(alpha = 0.45f) else c.paper)
            .then(if (compact) Modifier else Modifier.border(FinDimens.borderWidth, c.line, FinTheme.shapes.r12))
            .padding(segmentGap)
            .then(indicator),
        horizontalArrangement = Arrangement.spacedBy(segmentGap),
        verticalAlignment = if (slideIndicator) Alignment.CenterVertically else Alignment.Top,
    ) {
        options.forEach { (key, title) ->
            Segment(title, active = key == selected, paintBackground = !slideIndicator, compact = compact) { onSelect(key) }
        }
    }
}

@Composable
private fun RowScope.Segment(title: String, active: Boolean, paintBackground: Boolean, compact: Boolean, onClick: () -> Unit) {
    val c = FinTheme.colors
    val background = if (paintBackground) {
        val color by animateColorAsState(
            targetValue = if (active) c.yellow else c.yellow.copy(alpha = 0f),
            label = "segmentBackground",
        )
        Modifier.background(color)
    } else Modifier
    val textColor by animateColorAsState(if (active) c.navy else c.muted, label = "segmentText")
    Box(
        modifier = Modifier
            .weight(1f)
            .clip(FinTheme.shapes.segment)
            .then(background)
            .selectable(selected = active, role = Role.Tab, onClick = onClick)
            .then(if (FinTheme.largeTextLayout) Modifier.heightIn(min = FinDimens.buttonHeight) else Modifier)
            .padding(vertical = if (compact) 6.dp else 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title,
            style = if (compact) FinTheme.typography.caption else FinTheme.typography.label,
            color = textColor,
            textAlign = TextAlign.Center,
        )
    }
}

@Preview(showBackground = true, widthDp = 360)
@Preview(showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SlidingSegmentedSwitchPreview() {
    FinDetectTheme {
        var isIncome by remember { mutableStateOf(false) }
        FinSegmentedSwitch(
            options = listOf(false to stringResource(R.string.ui_expenses), true to stringResource(R.string.ui_income)),
            selected = isIncome,
            onSelect = { isIncome = it },
            slideIndicator = true,
            compact = true,
        )
    }
}

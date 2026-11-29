package com.ghostteam.findetect.feature.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinButton
import com.ghostteam.findetect.core.designsystem.component.FinButtonStyle
import com.ghostteam.findetect.core.designsystem.component.FinCard
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme

/** Пустой отчёт за текущий период для расходов или доходов. */
@Composable
internal fun AnalyticsEmptyState(isIncome: Boolean, onOpenPeriod: () -> Unit) {
    val colors = FinTheme.colors
    val type = FinTheme.typography
    FinCard {
        Column(
            Modifier.fillMaxWidth().padding(vertical = FinSpacing.s),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FinSpacing.m),
        ) {
            if (isIncome) EmptyIncomeCalendar() else EmptyExpenseChart()
            Text(
                stringResource(if (isIncome) R.string.analytics_empty_income else R.string.analytics_empty_expenses),
                style = type.subheading,
                color = colors.navy,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(if (isIncome) R.string.analytics_empty_income_hint else R.string.analytics_empty_expenses_hint),
                Modifier.widthIn(max = 276.dp),
                style = type.label,
                color = colors.muted,
                textAlign = TextAlign.Center,
            )
            FinButton(
                stringResource(R.string.analytics_empty_choose_period),
                onOpenPeriod,
                modifier = Modifier.widthIn(max = 244.dp),
                style = FinButtonStyle.Secondary,
            )
        }
    }
}

@Composable
private fun EmptyExpenseChart() {
    val colors = FinTheme.colors
    val shapes = FinTheme.shapes
    Box(Modifier.size(168.dp, 112.dp).background(colors.cream, shapes.r16), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(FinSpacing.l)) {
            val thickness = FinDimens.borderWidth.toPx()
            for (row in 1..4) {
                val y = size.height * row / 4
                drawLine(colors.slate, Offset(0f, y), Offset(size.width, y), thickness)
            }
            drawLine(colors.slate, Offset.Zero, Offset(0f, size.height), thickness)
        }
        Box(
            Modifier.size(56.dp).background(colors.white, shapes.round)
                .border(FinDimens.borderWidth, colors.line, shapes.round),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_chart),
                contentDescription = null,
                modifier = Modifier.size(30.dp),
                tint = colors.navy,
            )
        }
    }
}

@Composable
private fun EmptyIncomeCalendar() {
    val colors = FinTheme.colors
    val shapes = FinTheme.shapes
    Box(
        Modifier.size(168.dp, 112.dp).background(colors.green.copy(alpha = 0.10f), shapes.r16),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(106.dp, 82.dp).background(colors.white, shapes.r12)
                .border(FinDimens.borderWidth, colors.green, shapes.r12),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_calendar),
                contentDescription = null,
                modifier = Modifier.size(42.dp),
                tint = colors.navy,
            )
        }
        Box(
            Modifier.align(Alignment.BottomEnd).padding(end = FinSpacing.l, bottom = FinSpacing.s)
                .size(36.dp).background(colors.green, shapes.round)
                .border(FinDimens.borderWidth, colors.white, shapes.round),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_income), null, Modifier.size(22.dp), tint = colors.white)
        }
    }
}

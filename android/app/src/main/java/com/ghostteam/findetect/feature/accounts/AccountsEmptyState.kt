package com.ghostteam.findetect.feature.accounts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme

/** Пустой список счетов выбранной валюты. Кнопка добавления находится внизу экрана. */
@Composable
internal fun AccountsEmptyState() {
    val colors = FinTheme.colors
    val type = FinTheme.typography
    Column(
        Modifier.fillMaxWidth().padding(vertical = FinSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(FinSpacing.m),
    ) {
        EmptyAccountsIllustration()
        Text(
            stringResource(R.string.accounts_empty),
            style = type.heading,
            color = colors.navy,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.accounts_empty_hint),
            Modifier.widthIn(max = 280.dp),
            style = type.label,
            color = colors.muted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun EmptyAccountsIllustration() {
    val colors = FinTheme.colors
    val shapes = FinTheme.shapes
    Box(Modifier.size(176.dp, 144.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(144.dp).background(colors.cream, shapes.round))
        Box(
            Modifier.absoluteOffset((-9).dp, (-8).dp).rotate(-12f)
                .size(106.dp, 69.dp)
                .background(colors.yellow, shapes.r12)
                .border(FinDimens.borderWidth, colors.navy, shapes.r12),
        )
        Row(
            Modifier.absoluteOffset(7.dp, 9.dp).size(112.dp, 73.dp)
                .background(colors.white, shapes.r12)
                .border(FinDimens.borderWidth, colors.navy, shapes.r12)
                .padding(FinSpacing.m),
            horizontalArrangement = Arrangement.spacedBy(FinSpacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(R.drawable.ic_wallet),
                contentDescription = null,
                modifier = Modifier.size(FinDimens.iconSize),
                tint = colors.navy,
            )
            Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
                Box(Modifier.size(42.dp, 5.dp).background(colors.line, shapes.tiny))
                Box(Modifier.size(30.dp, 5.dp).background(colors.line, shapes.tiny))
            }
        }
    }
}

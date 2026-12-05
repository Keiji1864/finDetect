package com.ghostteam.findetect.feature.analytics

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinNotice

/** Сообщение под лентой, когда в видимом периоде нет операций. */
@Composable
internal fun AnalyticsEmptyState(isIncome: Boolean) {
    FinNotice(stringResource(if (isIncome) R.string.analytics_empty_income else R.string.analytics_empty_expenses),
        text = stringResource(R.string.analytics_empty_hint))
}

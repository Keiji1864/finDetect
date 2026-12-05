package com.ghostteam.findetect.feature.home

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.*
import com.ghostteam.findetect.core.designsystem.theme.*
import com.ghostteam.findetect.core.navigation.Destination
import com.ghostteam.findetect.core.util.formatDate
import com.ghostteam.findetect.domain.model.AppCurrency
import com.ghostteam.findetect.domain.model.HomeFinanceSummary
import com.ghostteam.findetect.domain.model.DayActivity
import com.ghostteam.findetect.feature.activity.DayActivityUiState
import com.ghostteam.findetect.feature.activity.NoSpendingSection
import com.ghostteam.findetect.feature.achievements.AchievementsPreviewCard
import com.ghostteam.findetect.feature.achievements.AchievementsUiState
import com.ghostteam.findetect.feature.achievements.achievementsPreviewProgress
import com.ghostteam.findetect.feature.forecast.ForecastState
import com.ghostteam.findetect.feature.gamification.XpProgressUiState
import com.ghostteam.findetect.domain.usecase.CalculateXpProgressUseCase
import com.ghostteam.findetect.feature.streak.messageRes
import com.ghostteam.findetect.feature.streak.streakPreviewProgress
import com.ghostteam.findetect.feature.prototype.*
import com.ghostteam.findetect.feature.transaction.FirstTransactionEmptyState
import com.ghostteam.findetect.feature.transaction.TransactionRow
import com.ghostteam.findetect.feature.transaction.transactionsPreviewSummary
import java.math.BigDecimal
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

@Composable
fun HomeScreen(
    state: HomeUiState,
    userName: String,
    forecast: ForecastState,
    onOpenForecast: () -> Unit = {},
    onRetryForecast: () -> Unit = {},
    onRefresh: () -> Unit = {},
    onAddTransaction: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onOpenStreak: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenAnalytics: () -> Unit = {},
    onRetry: () -> Unit = {},
    onConfirmNoSpending: () -> Unit = {},
    onOpenAchievements: () -> Unit = {},
) {
    val locale = LocalConfiguration.current.locales[0]
    val finance = state.finance
    val showGame = state.gameElementsEnabled == true
    val clueForecast = forecast.resultFor(state.day, state.currency).takeIf { forecast.tips && !forecast.failed }

    PrototypeScreen(
        R.string.ui_home,
        showLogo = true,
        onSettings = onOpenSettings,
        onAnalytics = onOpenAnalytics,
        onRefresh = onRefresh,
        isRefreshing = forecast.refreshing,
        headerAction = {
            if (showGame) {
                HomeStreakChip(
                    count = state.streak?.currentStreak?.takeUnless { state.streakLoading || state.streakError },
                    failed = state.streakError,
                    onOpen = onOpenStreak,
                )
            }
        },
        action = {
            FinButton(
                stringResource(R.string.ui_add_transaction),
                onAddTransaction,
            )
        },
    ) {
        item(key = "profile") {
            HomeProfileCard(
                userName = userName,
                xp = state.xp.takeIf { showGame },
                onOpen = onOpenProfile,
                onRetry = onRetry,
            )
        }

        item(key = "budget") {
            HomeBudgetCard(state, forecast, onOpenForecast, onRetryForecast)
        }

        clueForecast?.growth?.let { clue ->
            item(key = "clue") { HomeClueCard(clue, clueForecast.currency) }
        }

        if (showGame) {
            val event = state.streak?.event?.messageRes()
            if (state.streakError) {
                item(key = "streak_error") { HomeReadError(R.string.streak_read_error, onRetry) }
            } else if (event != null && !state.streakLoading) {
                item(key = "streak_event") { FinNotice(stringResource(event)) }
            }
        }

        if (state.gameElementsEnabled == false) {
            item(key = "no_spending") {
                NoSpendingSection(state.dayStatus, onConfirmNoSpending, onRetry)
            }
        }

        if (state.error) {
            item(key = "finance_error") { HomeReadError(R.string.home_finance_read_error, onRetry) }
        }

        if (showGame) {
            item(key = "achievements") {
                AchievementsPreviewCard(
                    state.achievements,
                    onOpenAchievements,
                    onRetry,
                )
            }
        }

        item(key = "recent_title") {
            Text(
                stringResource(R.string.ui_recent),
                style = FinTheme.typography.sectionTitle,
                color = FinTheme.colors.navy,
            )
        }

        if (finance != null && finance.recentTransactions.isEmpty() && !state.loading && !state.error) {
            item(key = "recent_empty") {
                if (state.hasTransactionHistory == false) {
                    FirstTransactionEmptyState(
                        title = stringResource(R.string.transactions_clean_case),
                        message = stringResource(R.string.home_first_transaction_hint),
                        compact = true,
                    )
                } else {
                    FinNotice(
                        stringResource(R.string.home_no_transactions),
                        text = stringResource(R.string.home_no_transactions_hint),
                    )
                }
            }
        }

        items(
            finance?.recentTransactions.orEmpty(),
            key = { "recent-${it.transaction.id}" },
        ) { details ->
            val date = details.transaction.transactionDate
                .toLocalDateTime(state.day.zone)
                .date
                .formatDate(locale)

            val comment = details.transaction.comment?.takeUnless {
                it.isBlank()
            }

            val subtitle = if (comment == null) {
                date
            } else {
                stringResource(
                    R.string.home_transaction_subtitle,
                    comment,
                    date,
                )
            }

            TransactionRow(
                details,
                compact = true,
                subtitle = subtitle,
            )
        }
    }
}

@Composable
private fun HomeReadError(@StringRes message: Int, onRetry: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.s)) {
        Text(stringResource(message), style = FinTheme.typography.caption, color = FinTheme.colors.red)
        FinButton(stringResource(R.string.finance_retry), onRetry, style = FinButtonStyle.Secondary)
    }
}

@Preview(
    showBackground = true,
    showSystemUi = true,
    widthDp = 412,
    heightDp = 892,
)
@Preview(
    showBackground = true,
    widthDp = 360,
    heightDp = 740,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Preview(showBackground = true, widthDp = 320, heightDp = 740, fontScale = 1.5f)
@Composable
private fun HomePreview() = HomePreviewContent(gameElementsEnabled = true)

@Preview(showBackground = true, widthDp = 360, heightDp = 740)
@Composable
private fun HomeWithoutGamificationPreview() = HomePreviewContent(gameElementsEnabled = false)

@Composable
private fun HomePreviewContent(gameElementsEnabled: Boolean) {
    val progress = streakPreviewProgress()
    val day = HomeFinanceDay(progress.today, TimeZone.UTC)
    val forecast = homeBudgetPreviewForecast(day)
    val transactions = transactionsPreviewSummary().days.first().transactions +
            transactionsPreviewSummary(isIncome = true)
                .days.first().transactions.map { details ->
                    details.copy(
                        transaction = details.transaction.copy(
                            id = "preview-income",
                        ),
                    )
                }

    MainScreenPreview(Destination.Home.route) {
        HomeScreen(
            state = HomeUiState(
                day = day,
                currency = AppCurrency.RUB,
                finance = HomeFinanceSummary(
                    BigDecimal("1270"),
                    BigDecimal("970"),
                    transactions,
                ),
                loading = false,
                gameElementsEnabled = gameElementsEnabled,
                dayStatus = DayActivityUiState(
                    day,
                    DayActivity(),
                    loading = false,
                ),
                streak = progress,
                streakLoading = false,
                xp = XpProgressUiState(
                    CalculateXpProgressUseCase()(700L),
                    loading = false,
                ),
                achievements = AchievementsUiState(
                    achievementsPreviewProgress(),
                    loading = false,
                ),
            ),
            userName = "Вилена",
            forecast = forecast.copy(result = forecast.result?.copy(growth = homeCluePreviewGrowth(day.date))),
        )
    }
}

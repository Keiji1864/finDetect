package com.ghostteam.findetect.domain.usecase

import com.ghostteam.findetect.domain.model.AchievementCode
import com.ghostteam.findetect.domain.model.TransactionFilter
import com.ghostteam.findetect.domain.repository.AchievementRepository
import com.ghostteam.findetect.domain.repository.TransactionRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onStart

/** The first-transaction achievement continues to prove history after all entries are deleted. */
class ObserveTransactionHistoryUseCase @Inject constructor(
    private val transactions: TransactionRepository,
    private val achievements: AchievementRepository,
) {
    operator fun invoke(): Flow<Boolean?> = combine(
        transactions.observeDetails(TransactionFilter(), limit = 1),
        achievements.observeEarned(),
    ) { recent, earned ->
        val hasHistory: Boolean? = recent.isNotEmpty() || earned.any { it.code == AchievementCode.FIRST_CLUE }
        hasHistory
    }.onStart { emit(null) }.catch { emit(null) }.distinctUntilChanged()
}

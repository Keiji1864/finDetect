package com.ghostteam.findetect.domain.repository

import com.ghostteam.findetect.domain.model.AccountBalance
import kotlinx.coroutines.flow.Flow

interface BalanceRepository {
    /** Includes deleted accounts; null only when the ID does not exist. */
    fun observeAccount(accountId: String): Flow<AccountBalance?>

    /** Active accounts, optionally limited to a currency. Includes accounts excluded from forecasts. */
    fun observeAccounts(currency: String? = null): Flow<List<AccountBalance>>
}

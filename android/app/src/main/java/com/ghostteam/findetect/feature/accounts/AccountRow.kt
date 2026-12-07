package com.ghostteam.findetect.feature.accounts

import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinIconTile
import com.ghostteam.findetect.core.designsystem.component.FinRow
import com.ghostteam.findetect.core.designsystem.drawableResource
import com.ghostteam.findetect.core.designsystem.financeIcon
import com.ghostteam.findetect.core.designsystem.nameResource
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.core.util.formatMoney
import com.ghostteam.findetect.domain.model.Account
import com.ghostteam.findetect.domain.model.AccountBalance
import com.ghostteam.findetect.domain.model.AppCurrency
import java.math.BigDecimal
import kotlinx.datetime.Instant

@Composable
fun AccountRow(
    balance: AccountBalance,
    onEdit: () -> Unit,
    onBalance: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    primaryCurrency: Boolean = true,
) {
    val account = balance.account
    val locale = LocalConfiguration.current.locales[0]
    val amount = formatMoney(balance.balance, account.currency, locale)
    val action = stringResource(R.string.account_balance_action, account.name, amount)
    val interactions = remember(account.id) { MutableInteractionSource() }
    val currency = AppCurrency.entries.firstOrNull { it.name == account.currency }
    val colors = FinTheme.colors
    val ink by animateColorAsState(if (primaryCurrency) colors.navy else lerp(colors.navy, colors.muted, 0.65f))
    val container by animateColorAsState(if (primaryCurrency) colors.white else lerp(colors.white, colors.line, 0.55f))
    val tile by animateColorAsState(if (primaryCurrency) colors.cream else colors.line)
    FinRow(
        title = account.name,
        modifier = modifier,
        subtitle = currency?.let { stringResource(it.nameResource) } ?: account.currency,
        onClick = if (enabled) onEdit else null,
        containerColor = container,
        titleColor = ink,
        trailingBelow = FinTheme.largeTextLayout,
        leading = {
            FinIconTile(background = tile) {
                Icon(painterResource(financeIcon(account.iconId).drawableResource), null,
                    tint = ink, modifier = Modifier.size(24.dp))
            }
        },
        trailing = {
            Box(
                modifier = Modifier.heightIn(min = 48.dp)
                    .semantics { contentDescription = action }
                    .clickable(
                        enabled = enabled,
                        interactionSource = interactions,
                        indication = null,
                        role = Role.Button,
                        onClick = onBalance,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(amount, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    style = FinTheme.typography.label, color = ink)
            }
        },
    )
}

@Preview(showBackground = true, widthDp = 364)
@Preview(showBackground = true, widthDp = 364, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AccountRowPreview() {
    val account = Account("preview-account", "Наличные", "wallet", "RUB", BigDecimal("1000.00"),
        Instant.parse("2026-11-14T12:00:00Z"))
    FinDetectTheme {
        AccountRow(AccountBalance(account, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO), {}, {})
    }
}

package com.ghostteam.findetect.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.drawableResource
import com.ghostteam.findetect.core.designsystem.labelResource
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.domain.model.FinanceIcon

/** Выбор иконки счёта или категории с подтверждением. Черновик хранит вызывающий экран. */
@Composable
internal fun FinFinanceIconPicker(
    title: String,
    selected: String,
    onSelect: (FinanceIcon) -> Unit,
    onConfirm: () -> Unit,
    onClose: () -> Unit,
    enabled: Boolean = true,
) {
    val colors = FinTheme.colors
    val shape = FinTheme.shapes.r12
    Text(title, style = FinTheme.typography.sheetTitle, color = colors.navy)
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(FinDimens.blockGap)) {
        FinanceIcon.entries.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FinSpacing.s)) {
                row.forEach { icon ->
                    val active = selected == icon.key
                    Box(
                        modifier = Modifier.weight(1f).height(64.dp).clip(shape)
                            .background(if (active) colors.cream else colors.paper)
                            .selectable(active, enabled = enabled, role = Role.RadioButton, onClick = { onSelect(icon) }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painterResource(icon.drawableResource),
                            contentDescription = stringResource(icon.labelResource),
                            tint = colors.navy,
                            modifier = Modifier.size(FinDimens.iconSize),
                        )
                    }
                }
            }
        }
    }
    FinButton(stringResource(R.string.accounts_icon_choose), onConfirm, enabled = enabled)
    FinButton(stringResource(R.string.ui_close), onClose, style = FinButtonStyle.Secondary, enabled = enabled)
}

@Preview(showBackground = true, widthDp = 364)
@Preview(showBackground = true, widthDp = 364, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FinFinanceIconPickerPreview() {
    FinDetectTheme {
        Column(verticalArrangement = Arrangement.spacedBy(FinDimens.blockGap)) {
            FinFinanceIconPicker(stringResource(R.string.accounts_icon_title), FinanceIcon.WALLET.key, {}, {}, {})
        }
    }
}

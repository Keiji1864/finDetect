package com.ghostteam.findetect.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinButton
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinTheme

private val PinOfferShape = RoundedCornerShape(28.dp)

/** Предложение включить PIN-код (Figma 73:1334): после входа и после регистрации. */
@Composable
internal fun PinOfferDialog(onEnable: () -> Unit, onLater: () -> Unit) {
    val colors = FinTheme.colors
    val type = FinTheme.typography
    Dialog(
        onDismissRequest = onLater,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp).widthIn(max = 364.dp)
                    .clip(PinOfferShape).background(colors.paper)
                    .padding(start = 24.dp, top = 24.dp, end = 24.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    stringResource(R.string.pin_offer_title), Modifier.semantics { heading() },
                    style = type.heading, color = colors.navy,
                )
                Text(stringResource(R.string.pin_offer_message), style = type.body, color = colors.navy)
                Column(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    FinButton(stringResource(R.string.pin_enable), onEnable)
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(FinTheme.shapes.r12)
                            .clickable(role = Role.Button, onClick = onLater)
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(R.string.pin_offer_later), style = type.label, color = colors.navy)
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun PinOfferDialogPreview() {
    FinDetectTheme { PinOfferDialog(onEnable = {}, onLater = {}) }
}
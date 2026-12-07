package com.ghostteam.findetect.core.designsystem.component

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import com.ghostteam.findetect.BuildConfig
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.theme.FinTheme

@Composable
internal fun PrivacyPolicyLink(@StringRes label: Int = R.string.privacy_policy) {
    val url = BuildConfig.PRIVACY_POLICY_URL
    if (url.isBlank()) return

    val handler = LocalUriHandler.current
    val context = LocalContext.current
    TextButton(onClick = {
        try {
            handler.openUri(url)
        } catch (_: IllegalArgumentException) {
            Toast.makeText(context, R.string.privacy_link_error, Toast.LENGTH_SHORT).show()
        }
    }) {
        Text(stringResource(label), color = FinTheme.colors.navy)
    }
}

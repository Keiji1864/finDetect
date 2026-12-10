package com.ghostteam.findetect.core.designsystem.component

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.ghostteam.findetect.BuildConfig
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.theme.FinTheme

@Composable
internal fun PrivacyPolicyLink() {
    val url = BuildConfig.PRIVACY_POLICY_URL
    if (url.isBlank()) return

    TextButton(onClick = rememberOpenDocumentLink(url)) {
        Text(stringResource(R.string.privacy_policy), color = FinTheme.colors.navy)
    }
}

@Composable
internal fun rememberOpenDocumentLink(url: String): () -> Unit {
    val context = LocalContext.current
    return remember(url, context) {
        {
            if (url.isBlank()) {
                Toast.makeText(context, R.string.document_link_unavailable, Toast.LENGTH_SHORT).show()
            } else {
                try {
                    CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, url.toUri())
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(context, R.string.document_link_error, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}

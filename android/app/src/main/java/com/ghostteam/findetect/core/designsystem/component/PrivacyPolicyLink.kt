package com.ghostteam.findetect.core.designsystem.component

import android.widget.Toast
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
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
    val handler = LocalUriHandler.current
    val context = LocalContext.current
    return remember(url, handler, context) {
        {
            if (url.isBlank()) {
                Toast.makeText(context, R.string.document_link_unavailable, Toast.LENGTH_SHORT).show()
            } else {
                try {
                    handler.openUri(url)
                } catch (_: IllegalArgumentException) {
                    Toast.makeText(context, R.string.document_link_error, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}

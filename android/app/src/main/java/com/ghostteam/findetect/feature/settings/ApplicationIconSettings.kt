package com.ghostteam.findetect.feature.settings

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinCard
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.core.util.ApplicationIcon
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun ApplicationIconSettings() {
    val context = LocalContext.current
    val preview = LocalInspectionMode.current
    val scope = rememberCoroutineScope()
    var expanded by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf(if (preview) ApplicationIcon.DEFAULT else null) }
    var busy by remember { mutableStateOf(!preview) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(context, preview) {
        if (!preview) {
            selected = readIcon(context)
            failed = selected == null
            busy = false
        }
    }

    ApplicationIconCard(
        selected = selected,
        expanded = expanded,
        enabled = !busy,
        failed = failed,
        onExpand = { expanded = !expanded },
        onSelect = { icon ->
            if (preview) {
                selected = icon
            } else if (!busy) {
                busy = true
                failed = false
                scope.launch {
                    try {
                        ApplicationIcon.select(context, icon)
                        selected = icon
                    } catch (error: RuntimeException) {
                        if (error is CancellationException) throw error
                        failed = true
                        selected = readIcon(context)
                    } finally {
                        busy = false
                    }
                }
            }
        },
    )
}

private suspend fun readIcon(context: Context): ApplicationIcon? = try {
    ApplicationIcon.current(context)
} catch (error: RuntimeException) {
    if (error is CancellationException) throw error
    null
}

@Composable
private fun ApplicationIconCard(
    selected: ApplicationIcon?,
    expanded: Boolean,
    enabled: Boolean,
    failed: Boolean,
    onExpand: () -> Unit,
    onSelect: (ApplicationIcon) -> Unit,
) {
    val colors = FinTheme.colors
    val shapes = FinTheme.shapes
    val typography = FinTheme.typography
    val arrowAngle by animateFloatAsState(if (expanded) 90f else -90f, label = "appIconChevron")

    FinCard(borderColor = colors.line) {
        Column {
            Row(
                Modifier.fillMaxWidth().heightIn(min = FinDimens.rowIconTile)
                    .clip(shapes.r12).clickable(role = Role.Button, onClick = onExpand),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinSpacing.m),
            ) {
                ApplicationIconImage(selected ?: ApplicationIcon.DEFAULT, Modifier.size(FinDimens.rowIconTile))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
                    Text(stringResource(R.string.app_icon_title), style = typography.label, color = colors.navy)
                    Text(stringResource(R.string.app_icon_choose_another), style = typography.caption, color = colors.muted)
                }
                Icon(
                    painterResource(R.drawable.ic_back),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp).rotate(arrowAngle),
                    tint = colors.navy,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(Modifier.padding(top = FinSpacing.m), verticalArrangement = Arrangement.spacedBy(FinSpacing.s)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(FinSpacing.xs),
                    ) {
                        ApplicationIcon.entries.forEach { icon ->
                            val active = icon == selected
                            Box(
                                Modifier.weight(1f).aspectRatio(1f).clip(shapes.r12)
                                    .selectable(
                                        selected = active,
                                        enabled = enabled,
                                        role = Role.RadioButton,
                                        onClick = { onSelect(icon) },
                                    )
                                    .border(
                                        if (active) 2.dp else FinDimens.borderWidth,
                                        if (active) colors.yellow else colors.line,
                                        shapes.r12,
                                    ),
                            ) {
                                ApplicationIconImage(icon, Modifier.matchParentSize().padding(FinSpacing.xs))
                            }
                        }
                    }
                    Text(stringResource(R.string.app_icon_launcher_hint), style = typography.caption, color = colors.muted)
                    if (failed) {
                        Text(stringResource(R.string.app_icon_change_error), style = typography.caption, color = colors.red)
                    }
                }
            }
        }
    }
}

@Composable
private fun ApplicationIconImage(icon: ApplicationIcon, modifier: Modifier) {
    val context = LocalContext.current
    val bitmap = remember(context, icon) {
        requireNotNull(context.getDrawable(icon.imageRes)).toBitmap().asImageBitmap()
    }
    Image(bitmap, stringResource(icon.titleRes), modifier.clip(FinTheme.shapes.r12))
}
